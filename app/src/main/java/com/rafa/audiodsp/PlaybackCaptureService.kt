package com.rafa.audiodsp

import android.Manifest
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Menangkap SALINAN audio playback sistem lewat AudioPlaybackCapture (Android 10+)
 * HANYA untuk feed spectrum analyzer. Tidak ada AudioTrack/output suara, sehingga
 * tidak terjadi audio ganda; audio asli aplikasi lain tetap diputar seperti biasa.
 */
class PlaybackCaptureService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var mediaProjection: MediaProjection? = null
    private var projectionCallback: MediaProjection.Callback? = null
    private var captureThread: Thread? = null
    @Volatile
    private var audioRecord: AudioRecord? = null
    @Volatile
    private var running = false
    @Volatile
    private var stopping = false

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                finishCapture(error = null)
                return START_NOT_STICKY
            }
            ACTION_START -> {
                startForegroundCompat(buildNotification("Menyiapkan capture analyzer..."))
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, -1)
                val data = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_RESULT_DATA)
                }
                if (resultCode != Activity.RESULT_OK || data == null) {
                    fail("Data izin capture analyzer tidak valid")
                    return START_NOT_STICKY
                }
                beginCapture(resultCode, data)
                return START_NOT_STICKY
            }
            else -> {
                startForegroundCompat(buildNotification("Analyzer capture siaga"))
                return START_NOT_STICKY
            }
        }
    }

    private fun beginCapture(resultCode: Int, data: Intent) {
        stopping = false
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            fail("Izin RECORD_AUDIO diperlukan untuk capture analyzer")
            return
        }
        try {
            val manager = getSystemService(MediaProjectionManager::class.java)
            val projection = manager.getMediaProjection(resultCode, data)
            if (projection == null) {
                fail("MediaProjection tidak tersedia")
                return
            }
            mediaProjection = projection
            val callback = object : MediaProjection.Callback() {
                override fun onStop() {
                    mainHandler.post {
                        if (!stopping) finishCapture(error = "Sesi capture analyzer dihentikan")
                    }
                }
            }
            projectionCallback = callback
            projection.registerCallback(callback, mainHandler)
            startForegroundCompat(buildNotification("Capture analyzer aktif (tanpa output suara)"))
            startCaptureThread(projection)
        } catch (e: RuntimeException) {
            fail("Gagal memulai capture analyzer: ${e.message ?: "tidak diketahui"}")
        }
    }

    private fun startCaptureThread(projection: MediaProjection) {
        captureThread?.let { old ->
            running = false
            old.interrupt()
        }
        running = true
        val thread = Thread({
            var record: AudioRecord? = null
            try {
                val config = AudioPlaybackCaptureConfiguration.Builder(projection)
                    .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                    .addMatchingUsage(AudioAttributes.USAGE_GAME)
                    .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                    .build()
                val sampleRate = pickSampleRate()
                val format = AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_IN_STEREO)
                    .build()
                val minBuffer = AudioRecord.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_IN_STEREO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                val bufferBytes = maxOf(minBuffer, 4096) * 2
                record = AudioRecord.Builder()
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(bufferBytes)
                    .setAudioPlaybackCaptureConfig(config)
                    .build()
                audioRecord = record
                if (record.state != AudioRecord.STATE_INITIALIZED) {
                    throw IllegalStateException("AudioRecord tidak terinisialisasi")
                }
                record.startRecording()
                val readBuffer = ShortArray(maxOf(1024, bufferBytes / 4))
                val monoFrame = FloatArray(PcmSpectrum.FFT_SIZE)
                var framePos = 0
                while (running) {
                    val read = record.read(readBuffer, 0, readBuffer.size, AudioRecord.READ_BLOCKING)
                    if (read <= 0) {
                        if (read < 0 && running) throw IllegalStateException("AudioRecord read error $read")
                        continue
                    }
                    var index = 0
                    while (index + 1 < read) {
                        val left = readBuffer[index] / 32768f
                        val right = readBuffer[index + 1] / 32768f
                        monoFrame[framePos++] = (left + right) * 0.5f
                        index += 2
                        if (framePos >= monoFrame.size) {
                            SpectrumAnalyzer.shared.pushPcm(monoFrame, sampleRate)
                            framePos = 0
                        }
                    }
                }
            } catch (e: RuntimeException) {
                if (running) {
                    mainHandler.post { finishCapture(error = "Capture analyzer gagal: ${e.message ?: "error"}") }
                }
            } catch (_: InterruptedException) {
                // Thread dihentikan saat service dimatikan.
            } finally {
                if (audioRecord === record) audioRecord = null
                runCatching { record?.stop() }
                runCatching { record?.release() }
            }
        }, "RafaDspPlaybackCapture")
        thread.isDaemon = true
        captureThread = thread
        thread.start()
    }

    private fun pickSampleRate(): Int {
        val candidates = intArrayOf(48_000, 44_100)
        for (rate in candidates) {
            val min = AudioRecord.getMinBufferSize(
                rate,
                AudioFormat.CHANNEL_IN_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (min > 0) return rate
        }
        return 48_000
    }

    private fun fail(message: String) {
        finishCapture(error = message)
    }

    private fun finishCapture(error: String?) {
        stopping = true
        running = false
        runCatching { audioRecord?.stop() }
        captureThread?.interrupt()
        captureThread = null
        val projection = mediaProjection
        mediaProjection = null
        projectionCallback?.let { cb ->
            runCatching { projection?.unregisterCallback(cb) }
        }
        projectionCallback = null
        runCatching { projection?.stop() }
        SpectrumAnalyzer.shared.onCaptureStopped()
        _state.value = CaptureState(active = false, error = error)
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        stopSelf()
    }

    override fun onDestroy() {
        stopping = true
        running = false
        runCatching { audioRecord?.stop() }
        captureThread?.interrupt()
        captureThread = null
        runCatching { mediaProjection?.stop() }
        mediaProjection = null
        SpectrumAnalyzer.shared.onCaptureStopped()
        if (_state.value.active) {
            _state.value = CaptureState(active = false, error = null)
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "RafaDSP Analyzer Capture",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Capture audio sistem untuk spectrum analyzer (tanpa output suara)"
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        if (_state.value.active) return
        _state.value = CaptureState(active = true, error = null)
    }

    private fun buildNotification(text: String): Notification {
        val stopIntent = Intent(this, PlaybackCaptureService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            10,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("RafaDSP Analyzer Capture")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setOngoing(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopPending)
            .build()
    }

    data class CaptureState(
        val active: Boolean = false,
        val error: String? = null
    )

    companion object {
        private const val CHANNEL_ID = "rafadsp_analyzer_capture"
        private const val NOTIFICATION_ID = 1002
        private const val ACTION_START = "com.rafa.audiodsp.ACTION_START_ANALYZER_CAPTURE"
        private const val ACTION_STOP = "com.rafa.audiodsp.ACTION_STOP_ANALYZER_CAPTURE"
        private const val EXTRA_RESULT_CODE = "result_code"
        private const val EXTRA_RESULT_DATA = "result_data"

        private val _state = MutableStateFlow(CaptureState())
        val state: StateFlow<CaptureState> = _state

        fun start(context: Context, resultCode: Int, resultData: Intent) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
            val intent = Intent(context, PlaybackCaptureService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, resultData)
            }
            ContextCompat.startForegroundService(context.applicationContext, intent)
        }

        fun stop(context: Context) {
            val app = context.applicationContext
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching {
                    app.stopService(Intent(app, PlaybackCaptureService::class.java))
                }
            }
            _state.value = CaptureState(active = false, error = null)
        }
    }
}

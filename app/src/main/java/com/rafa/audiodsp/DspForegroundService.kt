package com.rafa.audiodsp

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat

/**
 * Foreground Service (mediaPlayback) untuk menjaga engine DSP global tetap aktif
 * saat aplikasi diminimalkan atau layar mati.
 */
class DspForegroundService : Service() {

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_APPLY_PRESET) {
            val presetId = intent.getStringExtra(EXTRA_PRESET_ID)
            val library = EqPresets.builtIn + PresetRepository(this).loadUserPresets()
            val preset = library.firstOrNull { it.id == presetId }?.sanitized()
            android.util.Log.i("RafaDSP", "ACTION_APPLY_PRESET id=$presetId found=${preset != null} library=${library.size}")
            if (preset != null) {
                val engine = DspAudioEngine.getInstance()
                val base = engine.settingsSnapshot()
                engine.apply(
                    base.copy(
                        eq = base.eq.copy(gains = preset.gains, preampDb = preset.preampDb, bypass = false),
                        fx = base.fx.copy(
                            bassBoost = preset.bassBoost,
                            virtualizer = preset.virtualizer,
                            balance = preset.balance
                        ),
                        masterVolumeDb = preset.masterVolumeDb ?: base.masterVolumeDb,
                        mbc = preset.mbc ?: base.mbc,
                        limiter = preset.limiter ?: base.limiter,
                        punchyDynamics = preset.punchyDynamics ?: base.punchyDynamics
                    )
                )
                engine.notifyExternalApply()
                DspForegroundService.updateNotification(this)
            }
            return START_STICKY
        }
        if (intent?.action == ACTION_STOP) {
            DspAudioEngine.getInstance().setEnabled(false)
            stopForegroundCompat()
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_TOGGLE_MASTER) {
            val engine = DspAudioEngine.getInstance()
            engine.setEnabled(!engine.state.value.isEnabled)
            updateNotification(this)
            return START_STICKY
        }

        val engine = DspAudioEngine.getInstance()
        if (!engine.state.value.initialized) {
            engine.initialize(this)
        }

        val license = LicenseManager.getInstance(this).refresh()
        if (!license.dspAllowed) {
            engine.setEnabled(false)
        }

        val notification = buildNotification(
            context = this,
            dspAllowed = license.dspAllowed,
            dspEnabled = engine.state.value.isEnabled
        )

        startForegroundCompat(notification)
        return START_STICKY
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "RafaDSP Foreground Service",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Menjaga DSP global tetap berjalan di latar belakang"
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun stopForegroundCompat() {
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "rafadsp_service_channel"
        private const val NOTIFICATION_ID = 1001
        private const val ACTION_STOP = "com.rafa.audiodsp.ACTION_STOP_DSP"
        private const val ACTION_APPLY_PRESET = "com.rafa.audiodsp.ACTION_APPLY_PRESET"
        private const val ACTION_TOGGLE_MASTER = "com.rafa.audiodsp.ACTION_TOGGLE_MASTER"
        private const val EXTRA_PRESET_ID = "preset_id"
        internal val QUICK_PRESETS = listOf(EqPresets.HOREG_ID to "Horeg", EqPresets.GLER_ID to "Gler")

        fun start(context: Context) {
            val intent = Intent(context, DspForegroundService::class.java)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, DspForegroundService::class.java))
        }

        /** Memperbarui teks notifikasi tanpa memicu startForegroundService dari background. */
        fun updateNotification(context: Context) {
            val appContext = context.applicationContext
            val manager = appContext.getSystemService(NotificationManager::class.java) ?: return
            val license = LicenseManager.getInstance(appContext).currentState()
            val dspEnabled = DspAudioEngine.getInstance().state.value.isEnabled
            val notification = buildNotification(
                context = appContext,
                dspAllowed = license.dspAllowed,
                dspEnabled = dspEnabled
            )
            runCatching { manager.notify(NOTIFICATION_ID, notification) }
        }

        private fun buildNotification(
            context: Context,
            dspAllowed: Boolean,
            dspEnabled: Boolean
        ): Notification {
            val toggleIntent = Intent(context, DspForegroundService::class.java).apply {
                action = ACTION_TOGGLE_MASTER
            }
            val togglePendingIntent = PendingIntent.getService(
                context,
                1,
                toggleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val toggleLabel = if (dspEnabled) "Bypass EQ" else "Master ON"
            val toggleIcon = if (dspEnabled) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
            val stopIntent = Intent(context, DspForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            val stopPendingIntent = PendingIntent.getService(
                context,
                0,
                stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val contentText = when {
                !dspAllowed -> "Trial habis • aktivasi diperlukan di aplikasi"
                dspEnabled -> "Global Audio DSP Engine aktif (Session 0)"
                else -> "Global Audio DSP Engine siaga (OFF)"
            }
            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setContentTitle("RafaDSP 2.0")
                .setContentText(contentText)
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setOngoing(true)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
                .addAction(toggleIcon, toggleLabel, togglePendingIntent)
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop DSP", stopPendingIntent)
            QUICK_PRESETS.forEachIndexed { index, (presetId, label) ->
                val presetIntent = Intent(context, DspForegroundService::class.java).apply {
                    action = ACTION_APPLY_PRESET
                    putExtra(EXTRA_PRESET_ID, presetId)
                }
                val presetPendingIntent = PendingIntent.getService(
                    context,
                    index + 2,
                    presetIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                builder.addAction(android.R.drawable.ic_media_play, label, presetPendingIntent)
            }
            return builder.build()
        }
    }
}

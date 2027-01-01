package com.rafa.audiodsp

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

@SuppressLint("ClickableViewAccessibility")
class FloatingOverlayService : Service(), LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
    private lateinit var windowManager: WindowManager
    private lateinit var wrapperView: android.widget.FrameLayout
    private lateinit var floatingView: ComposeView
    private val params = WindowManager.LayoutParams()
    
    private val lifecycleRegistry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle = lifecycleRegistry

    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry = savedStateRegistryController.savedStateRegistry

    override val viewModelStore = ViewModelStore()

    private val CHANNEL_ID = "rafadsp_overlay_channel"
    private val NOTIFICATION_ID = 1002

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        
        // Setup Foreground
        val channel = NotificationChannel(CHANNEL_ID, "Floating Controller", NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("RafaDSP Controller")
            .setContentText("Overlay aktif")
            .setSmallIcon(android.R.drawable.ic_menu_edit)
            .setOngoing(true)
            .build()
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        
        // Pengecekan Izin Overlay
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !android.provider.Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        
        wrapperView = android.widget.FrameLayout(this)
        wrapperView.setViewTreeLifecycleOwner(this@FloatingOverlayService)
        wrapperView.setViewTreeSavedStateRegistryOwner(this@FloatingOverlayService)
        wrapperView.setViewTreeViewModelStoreOwner(this@FloatingOverlayService)
        
        floatingView = ComposeView(this).apply {
            setContent { FloatingOverlayContent() }
        }
        wrapperView.addView(floatingView)

        params.apply {
            width = WindowManager.LayoutParams.WRAP_CONTENT
            height = WindowManager.LayoutParams.WRAP_CONTENT
            type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            format = PixelFormat.TRANSLUCENT
            gravity = Gravity.TOP or Gravity.START
            x = 100
            y = 100
        }

        wrapperView.setOnTouchListener(object : View.OnTouchListener {
            private var initialX = 0
            private var initialY = 0
            private var initialTouchX = 0f
            private var initialTouchY = 0f
            private var isMoving = false

        // Gunakan handler untuk Auto-Transparency
        private val handler = android.os.Handler(android.os.Looper.getMainLooper())
        private val transparencyRunnable = Runnable {
            params.alpha = 0.5f // Set transparan
            windowManager.updateViewLayout(wrapperView, params)
        }

        private fun resetTransparency() {
            params.alpha = 1.0f // Set opaque
            windowManager.updateViewLayout(wrapperView, params)
            
            // Hapus callback lama dan jadwalkan yang baru
            handler.removeCallbacks(transparencyRunnable)
            handler.postDelayed(transparencyRunnable, 3000) // 3 detik tidak disentuh
        }

            override fun onTouch(v: View, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        resetTransparency() // Reset ke opaque saat disentuh
                        initialX = params.x
                        initialY = params.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        isMoving = false
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = event.rawX - initialTouchX
                        val dy = event.rawY - initialTouchY
                        if (Math.abs(dx) > 10 || Math.abs(dy) > 10) {
                            isMoving = true
                        }
                        params.x = initialX + dx.toInt()
                        params.y = initialY + dy.toInt()
                        windowManager.updateViewLayout(wrapperView, params)
                        return true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (isMoving) {
                            val displayMetrics = android.content.res.Resources.getSystem().displayMetrics
                            val screenWidth = displayMetrics.widthPixels
                            if (params.x > screenWidth / 2) {
                                params.x = screenWidth - wrapperView.width
                            } else {
                                params.x = 0
                            }
                            windowManager.updateViewLayout(wrapperView, params)
                            resetTransparency() // Jadwalkan transparan setelah dilepas
                            return true
                        }
                    }
                }
                return false
            }
        })

        windowManager.addView(wrapperView, params)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
    }

    @Composable
    private fun FloatingOverlayContent() {
        val engineState by DspAudioEngine.getInstance().state.collectAsState()
        val isActive = engineState.isEnabled
        
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(CircleShape)
                .background(if (isActive) Color(0xFF00F3FF) else Color(0xFF2A3442))
                .clickable {
                    val engine = DspAudioEngine.getInstance()
                    engine.setEnabled(!engine.state.value.isEnabled)
                    DspForegroundService.updateNotification(this@FloatingOverlayService)
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "DSP",
                color = Color.Black,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
    }

    override fun onDestroy() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        windowManager.removeView(wrapperView)
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

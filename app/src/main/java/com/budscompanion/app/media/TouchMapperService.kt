package com.budscompanion.app.media

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import android.view.KeyEvent
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.media.session.MediaButtonReceiver
import com.budscompanion.app.BudsApplication
import com.budscompanion.app.MainActivity
import com.budscompanion.app.R
import com.budscompanion.app.data.TouchAction
import com.budscompanion.app.data.TouchEventLog
import com.budscompanion.app.data.TouchGesture
import com.budscompanion.app.data.TouchMappingConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Holds an active MediaSessionCompat so Bluetooth earbud media button events route here.
 * Remaps single/double/triple/long presses to the user's configured actions.
 */
class TouchMapperService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var mediaSession: MediaSessionCompat
    private lateinit var audioManager: AudioManager
    private lateinit var gestureDetector: TouchGestureDetector

    private var currentConfig = TouchMappingConfig()
    private var isDispatchingSyntheticKey = false
    private var lastRawKeyCode: Int? = null
    private var lastRawKeyName: String? = null

    override fun onCreate() {
        super.onCreate()
        val app = application as BudsApplication
        audioManager = getSystemService(AudioManager::class.java)

        gestureDetector = TouchGestureDetector { gesture ->
            handleGesture(
                gesture = gesture,
                source = "Earbud Media Button",
                rawKeyCode = lastRawKeyCode,
                rawKeyName = lastRawKeyName
            )
        }

        mediaSession = MediaSessionCompat(this, "BudsCompanionTouchMapper").apply {
            setFlags(
                MediaSessionCompat.FLAG_HANDLES_MEDIA_BUTTONS or
                    MediaSessionCompat.FLAG_HANDLES_TRANSPORT_CONTROLS
            )
            setPlaybackState(
                PlaybackStateCompat.Builder()
                    .setActions(
                        PlaybackStateCompat.ACTION_PLAY_PAUSE or
                            PlaybackStateCompat.ACTION_PLAY or
                            PlaybackStateCompat.ACTION_PAUSE or
                            PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
                            PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS
                    )
                    .setState(PlaybackStateCompat.STATE_PLAYING, 0L, 1f, SystemClock.elapsedRealtime())
                    .build()
            )
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onMediaButtonEvent(mediaButtonIntent: Intent): Boolean {
                    if (!currentConfig.enabled || isDispatchingSyntheticKey) {
                        return super.onMediaButtonEvent(mediaButtonIntent)
                    }
                    val event = extractKeyEvent(mediaButtonIntent) ?: return false
                    return interceptKeyEvent(event)
                }
            })
            isActive = true
        }

        serviceScope.launch {
            app.preferences.touchConfig.collectLatest { config ->
                currentConfig = config
            }
        }

        startForeground(NOTIFICATION_ID, buildNotification())
        app.setTouchServiceRunning(true)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_SIMULATE_GESTURE) {
            val gestureName = intent.getStringExtra(EXTRA_GESTURE)
            val gesture = runCatching { TouchGesture.valueOf(gestureName.orEmpty()) }.getOrNull()
            if (gesture != null) {
                handleGesture(gesture, source = "In-App Test")
            }
            return START_STICKY
        }
        if (intent != null) {
            MediaButtonReceiver.handleIntent(mediaSession, intent)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        gestureDetector.cancel()
        mediaSession.isActive = false
        mediaSession.release()
        (application as? BudsApplication)?.setTouchServiceRunning(false)
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun interceptKeyEvent(event: KeyEvent): Boolean {
        val keyName = KeyEvent.keyCodeToString(event.keyCode)
        return when (event.keyCode) {
            KeyEvent.KEYCODE_HEADSETHOOK,
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_MEDIA_PLAY,
            KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                if (event.action == KeyEvent.ACTION_DOWN) {
                    lastRawKeyCode = event.keyCode
                    lastRawKeyName = keyName
                    gestureDetector.onKeyDown(event.repeatCount)
                } else if (event.action == KeyEvent.ACTION_UP) {
                    lastRawKeyCode = event.keyCode
                    lastRawKeyName = keyName
                    gestureDetector.onKeyUp()
                }
                true
            }
            // Many replica earbuds emit NEXT/PREV directly from firmware on double/triple tap
            KeyEvent.KEYCODE_MEDIA_NEXT -> {
                if (event.action == KeyEvent.ACTION_UP) {
                    handleGesture(
                        gesture = TouchGesture.DOUBLE_PRESS,
                        source = "AVRCP Next Key",
                        rawKeyCode = event.keyCode,
                        rawKeyName = keyName
                    )
                }
                true
            }
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                if (event.action == KeyEvent.ACTION_UP) {
                    handleGesture(
                        gesture = TouchGesture.TRIPLE_PRESS,
                        source = "AVRCP Previous Key",
                        rawKeyCode = event.keyCode,
                        rawKeyName = keyName
                    )
                }
                true
            }
            else -> false
        }
    }

    private fun handleGesture(
        gesture: TouchGesture,
        source: String,
        rawKeyCode: Int? = null,
        rawKeyName: String? = null
    ) {
        val action = currentConfig.actionFor(gesture)
        executeAction(action)
        (application as? BudsApplication)?.emitTouchEvent(
            TouchEventLog(
                gesture = gesture,
                action = action,
                timestampMillis = System.currentTimeMillis(),
                source = source,
                rawKeyCode = rawKeyCode,
                rawKeyName = rawKeyName
            )
        )
    }

    private fun executeAction(action: TouchAction) {
        when (action) {
            TouchAction.PLAY_PAUSE -> dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            TouchAction.NEXT_TRACK -> dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
            TouchAction.PREVIOUS_TRACK -> dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            TouchAction.VOLUME_UP -> audioManager.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                AudioManager.ADJUST_RAISE,
                AudioManager.FLAG_SHOW_UI
            )
            TouchAction.VOLUME_DOWN -> audioManager.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                AudioManager.ADJUST_LOWER,
                AudioManager.FLAG_SHOW_UI
            )
            TouchAction.VOICE_ASSISTANT -> launchVoiceAssistant()
            TouchAction.DISABLED -> Unit
        }
    }

    private fun dispatchMediaKey(keyCode: Int) {
        isDispatchingSyntheticKey = true
        try {
            val now = SystemClock.uptimeMillis()
            val down = KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0)
            val up = KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0)
            audioManager.dispatchMediaKeyEvent(down)
            audioManager.dispatchMediaKeyEvent(up)
        } finally {
            isDispatchingSyntheticKey = false
        }
    }

    private fun launchVoiceAssistant() {
        val assistIntent = Intent(Intent.ACTION_VOICE_COMMAND).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val fallbackIntent = Intent(Intent.ACTION_ASSIST).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        runCatching { startActivity(assistIntent) }
            .onFailure { runCatching { startActivity(fallbackIntent) } }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingOpen = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, TouchMapperService::class.java).apply { action = ACTION_STOP }
        val pendingStop = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, BudsApplication.CHANNEL_TOUCH_MAPPER)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Touch control mapper active")
            .setContentText("Listening for earbud single, double, triple & long taps")
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(pendingOpen)
            .addAction(0, "Stop", pendingStop)
            .build()
    }

    private fun extractKeyEvent(intent: Intent): KeyEvent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT)
        }
    }

    companion object {
        const val ACTION_START = "com.budscompanion.app.action.START_TOUCH_MAPPER"
        const val ACTION_STOP = "com.budscompanion.app.action.STOP_TOUCH_MAPPER"
        const val ACTION_SIMULATE_GESTURE = "com.budscompanion.app.action.SIMULATE_GESTURE"
        const val EXTRA_GESTURE = "extra_gesture"
        private const val NOTIFICATION_ID = 2001

        fun start(context: Context) {
            val intent = Intent(context, TouchMapperService::class.java).apply { action = ACTION_START }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, TouchMapperService::class.java).apply { action = ACTION_STOP }
            context.startService(intent)
        }

        fun simulateGesture(context: Context, gesture: TouchGesture) {
            val intent = Intent(context, TouchMapperService::class.java).apply {
                action = ACTION_SIMULATE_GESTURE
                putExtra(EXTRA_GESTURE, gesture.name)
            }
            ContextCompat.startForegroundService(context, intent)
        }
    }
}

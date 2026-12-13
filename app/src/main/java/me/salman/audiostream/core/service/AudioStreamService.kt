package me.salman.audiostream.core.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import me.salman.audiostream.MainActivity
import me.salman.audiostream.R
import me.salman.audiostream.core.AppContainer
import me.salman.audiostream.model.ConnectionMode
import me.salman.audiostream.model.ConnectionState

class AudioStreamService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observerJob: Job? = null

    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var audioManager: AudioManager? = null
    private var focusRequest: AudioFocusRequest? = null
    private var hasAudioFocus = false
    private var preDuckVolume: Float? = null

    private data class ServiceSnapshot(
        val state: ConnectionState,
        val mode: ConnectionMode,
        val serverName: String
    )

    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                val currentVol = AppContainer.settingsRepository.settings.value.volume
                if (preDuckVolume == null) {
                    preDuckVolume = currentVol
                }
                AppContainer.playbackWorker.setVolume((currentVol * 0.25f).coerceIn(0f, 100f))
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                preDuckVolume?.let { restored ->
                    AppContainer.playbackWorker.setVolume(restored)
                    preDuckVolume = null
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        AppContainer.initialize(filesDir, applicationContext)
        audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_DISCONNECT) {
            AppContainer.connectionManager.disconnect()
            stopSelfCleanly()
            return START_NOT_STICKY
        }

        val currentSnapshot = ServiceSnapshot(
            state = AppContainer.connectionManager.connectionState.value,
            mode = AppContainer.connectionManager.connectionMode.value,
            serverName = AppContainer.connectionManager.serverInfo.value.serverName
        )
        startForegroundCompat(buildNotification(currentSnapshot))
        startObservingConnection()

        return START_NOT_STICKY
    }

    private fun startObservingConnection() {
        if (observerJob != null) return
        observerJob = serviceScope.launch {
            combine(
                AppContainer.connectionManager.connectionState,
                AppContainer.connectionManager.connectionMode,
                AppContainer.connectionManager.serverInfo
            ) { state, mode, info ->
                ServiceSnapshot(state, mode, info.serverName)
            }.distinctUntilChanged().collect { snapshot ->
                when (snapshot.state) {
                    ConnectionState.SEARCHING,
                    ConnectionState.CONNECTING,
                    ConnectionState.CONNECTED,
                    ConnectionState.STREAMING,
                    ConnectionState.RECONNECTING -> {
                        acquireStreamLocks(snapshot.mode)
                        requestMediaAudioFocus()
                        updateNotification(snapshot)
                    }
                    ConnectionState.DISCONNECTED,
                    ConnectionState.FAILED,
                    ConnectionState.CONNECTION_LOST -> {
                        stopSelfCleanly()
                    }
                }
            }
        }
    }

    private fun acquireStreamLocks(mode: ConnectionMode) {
        if (wakeLock == null) {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
            wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "AudioStream::StreamingWakeLock")?.apply {
                setReferenceCounted(false)
            }
        }
        if (wakeLock?.isHeld == false) {
            try {
                wakeLock?.acquire(4 * 60 * 60 * 1000L) // 4h safety cap, released immediately on disconnect
            } catch (_: Exception) {}
        }

        if (mode == ConnectionMode.WI_FI_UDP) {
            if (wifiLock == null) {
                val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                val lockMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                } else {
                    @Suppress("DEPRECATION")
                    WifiManager.WIFI_MODE_FULL_HIGH_PERF
                }
                wifiLock = wm?.createWifiLock(lockMode, "AudioStream::WifiStreamLock")?.apply {
                    setReferenceCounted(false)
                }
            }
            if (wifiLock?.isHeld == false) {
                try {
                    wifiLock?.acquire()
                } catch (_: Exception) {}
            }
        } else {
            // Release Wi-Fi lock in USB Direct mode to save battery
            releaseWifiLock()
        }
    }

    private fun releaseWifiLock() {
        try {
            if (wifiLock?.isHeld == true) {
                wifiLock?.release()
            }
        } catch (_: Exception) {}
    }

    private fun releaseAllLocks() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (_: Exception) {}
        releaseWifiLock()
    }

    private fun requestMediaAudioFocus() {
        if (hasAudioFocus) return
        val am = audioManager ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(attrs)
                    .setOnAudioFocusChangeListener(audioFocusListener)
                    .build()
                focusRequest = req
                hasAudioFocus = (am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
            } else {
                @Suppress("DEPRECATION")
                hasAudioFocus = (am.requestAudioFocus(
                    audioFocusListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN
                ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
            }
        } catch (_: Exception) {}
    }

    private fun abandonMediaAudioFocus() {
        if (!hasAudioFocus) return
        val am = audioManager ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { am.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(audioFocusListener)
            }
        } catch (_: Exception) {}
        hasAudioFocus = false
        preDuckVolume = null
    }

    private fun stopSelfCleanly() {
        observerJob?.cancel()
        observerJob = null
        releaseAllLocks()
        abandonMediaAudioFocus()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(snapshot: ServiceSnapshot) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.notify(NOTIFICATION_ID, buildNotification(snapshot))
    }

    private fun buildNotification(snapshot: ServiceSnapshot): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val disconnectIntent = Intent(this, AudioStreamService::class.java).apply {
            action = ACTION_DISCONNECT
        }
        val disconnectPendingIntent = PendingIntent.getService(
            this,
            1,
            disconnectIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val modeLabel = if (snapshot.mode == ConnectionMode.USB_DIRECT) "USB Direct" else "Wi-Fi UDP"
        val statusText = when (snapshot.state) {
            ConnectionState.STREAMING, ConnectionState.CONNECTED ->
                "$modeLabel • Streaming from ${snapshot.serverName}"
            ConnectionState.CONNECTING, ConnectionState.SEARCHING ->
                "$modeLabel • Connecting to ${snapshot.serverName}..."
            ConnectionState.RECONNECTING ->
                "$modeLabel • Reconnecting..."
            else -> "$modeLabel • Active"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("AudioStream Active")
            .setContentText(statusText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openPendingIntent)
            .addAction(0, "Disconnect", disconnectPendingIntent)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "AudioStream Playback",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps low-latency audio streaming active in the background"
                setShowBadge(false)
                setSound(null, null)
                enableVibration(false)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.createNotificationChannel(channel)
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        AppContainer.connectionManager.disconnect()
        stopSelfCleanly()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        observerJob?.cancel()
        releaseAllLocks()
        abandonMediaAudioFocus()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "audiostream_playback_channel"
        private const val NOTIFICATION_ID = 101
        private const val ACTION_DISCONNECT = "me.salman.audiostream.action.DISCONNECT"

        fun start(context: Context) {
            try {
                val intent = Intent(context, AudioStreamService::class.java)
                ContextCompat.startForegroundService(context, intent)
            } catch (_: Exception) {}
        }

        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, AudioStreamService::class.java))
            } catch (_: Exception) {}
        }
    }
}

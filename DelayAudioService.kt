package com.digitaldelay.max

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

object EngineHolder {
    val engine = DigitalDelayEngine()
    @Volatile var backgroundModeEnabled = true
    @Volatile var appMasterEnabled = true
    @Volatile var isServiceRunning = false
}

class DelayAudioService : Service() {

    companion object {
        const val CHANNEL_ID = "digital_delay_max_bg_audio"
        const val NOTIFICATION_ID = 1001

        const val ACTION_START = "com.digitaldelay.max.ACTION_START"
        const val ACTION_TOGGLE_PLAY = "com.digitaldelay.max.ACTION_TOGGLE_PLAY"
        const val ACTION_TOGGLE_BYPASS = "com.digitaldelay.max.ACTION_TOGGLE_BYPASS"
        const val ACTION_UPDATE = "com.digitaldelay.max.ACTION_UPDATE"
        const val ACTION_STOP = "com.digitaldelay.max.ACTION_STOP"

        fun startOrUpdate(context: Context) {
            if (!EngineHolder.backgroundModeEnabled) return
            val intent = Intent(context, DelayAudioService::class.java).apply {
                action = if (EngineHolder.isServiceRunning) ACTION_UPDATE else ACTION_START
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    ContextCompat.startForegroundService(context, intent)
                } else {
                    context.startService(intent)
                }
            } catch (_: Throwable) {}
        }

        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, DelayAudioService::class.java))
            } catch (_: Throwable) {}
        }
    }

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        GlobalAudioBooster.register(this)
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
            wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "DigitalDelayMAX::AudioDSP")?.apply {
                setReferenceCounted(false)
                acquire(4 * 60 * 60 * 1000L) // 4 hours max safety timeout
            }
        } catch (_: Throwable) {}
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val engine = EngineHolder.engine
        when (intent?.action) {
            ACTION_STOP -> {
                engine.isFilePlaying = false
                engine.micEnabled = false
                engine.stopAll(this)
                EngineHolder.isServiceRunning = false
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_PLAY -> {
                if (engine.fileTotalSamples > 0L) {
                    engine.ensureStarted(this)
                    engine.isFilePlaying = !engine.isFilePlaying
                    if (engine.isFilePlaying) engine.isBypassed = false
                } else {
                    engine.isBypassed = !engine.isBypassed
                }
            }
            ACTION_TOGGLE_BYPASS -> {
                engine.isBypassed = !engine.isBypassed
            }
        }

        engine.ensureStarted(this)
        EngineHolder.isServiceRunning = true
        promoteToForeground()
        return START_STICKY
    }

    private fun promoteToForeground() {
        val notification = buildNotification()
        val hasMicPerm = ContextCompat.checkSelfPermission(
            this, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            var types = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && hasMicPerm && EngineHolder.engine.micEnabled) {
                types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            }
            types
        } else {
            0
        }

        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgType)
        } catch (_: Throwable) {
            try {
                startForeground(NOTIFICATION_ID, notification)
            } catch (_: Throwable) {}
        }
    }

    private fun stopForegroundCompat() {
        try {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        } catch (_: Throwable) {}
    }

    private fun buildNotification(): Notification {
        val engine = EngineHolder.engine
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            this, 0, openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val playPausePi = PendingIntent.getService(
            this, 1,
            Intent(this, DelayAudioService::class.java).setAction(ACTION_TOGGLE_PLAY),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val bypassPi = PendingIntent.getService(
            this, 2,
            Intent(this, DelayAudioService::class.java).setAction(ACTION_TOGGLE_BYPASS),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopPi = PendingIntent.getService(
            this, 3,
            Intent(this, DelayAudioService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val statusParts = mutableListOf<String>()
        if (engine.micEnabled) statusParts.add("Mic ON")
        if (engine.isFilePlaying) statusParts.add("Deck Playing")
        if (statusParts.isEmpty()) statusParts.add("Standby")
        statusParts.add(if (engine.isBypassed) "Bypassed" else "Echo ${engine.delayMs.toInt()}ms")

        val playLabel = if (engine.isFilePlaying) "Pause" else "Play"
        val bypassLabel = if (engine.isBypassed) "Effect ON" else "Bypass"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Digital Delay MAX • Background Audio")
            .setContentText(statusParts.joinToString(" • "))
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(contentPi)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, playLabel, playPausePi)
            .addAction(0, bypassLabel, bypassPi)
            .addAction(0, "Stop", stopPi)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Background Audio & Delay FX",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps live mic and audio deck delay effects running in the background"
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!EngineHolder.backgroundModeEnabled) {
            EngineHolder.engine.stopAll(this)
            EngineHolder.isServiceRunning = false
            stopForegroundCompat()
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        EngineHolder.isServiceRunning = false
        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        } catch (_: Throwable) {}
        super.onDestroy()
    }
}

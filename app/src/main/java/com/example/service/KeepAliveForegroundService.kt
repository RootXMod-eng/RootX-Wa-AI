package com.example.service

import android.app.AlarmManager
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
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val TAG = "KeepAliveShield"
private const val CHANNEL_ID = "rootx_keep_alive_shield"
private const val NOTIFICATION_ID = 4201
private const val WATCHDOG_INTERVAL_MS = 60_000L
const val ACTION_STOP_SHIELD = "com.example.action.STOP_KEEP_ALIVE_SHIELD"
const val ACTION_REBIND_NOW = "com.example.action.REBIND_LISTENER_NOW"
const val ACTION_RESTART_KEEP_ALIVE = "com.example.action.RESTART_KEEP_ALIVE"

/**
 * Quiet Foreground Service Shield that keeps the app process alive when swiped
 * from recents or when the phone locks, and runs a 60s watchdog to automatically
 * rebind WhatsAppNotificationListenerService if Android ever unbinds it.
 */
class KeepAliveForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var watchdogJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_SHIELD -> {
                ServiceRuntimeState.setKeepAliveRunning(false)
                watchdogJob?.cancel()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_REBIND_NOW -> {
                SystemStatusHelper.requestListenerRebind(this)
            }
        }

        val notification = buildShieldNotification(ServiceRuntimeState.isListenerConnected.value)
        startForegroundSafely(notification)
        ServiceRuntimeState.setKeepAliveRunning(true)
        startWatchdog()
        return START_STICKY
    }

    private fun startForegroundSafely(notification: Notification) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Unable to enter foreground shield mode", e)
        }
    }

    private fun startWatchdog() {
        if (watchdogJob?.isActive == true) return
        watchdogJob = serviceScope.launch {
            while (isActive) {
                val accessEnabled = SystemStatusHelper.isNotificationListenerEnabled(applicationContext)
                val connected = ServiceRuntimeState.isListenerConnected.value
                if (accessEnabled && !connected) {
                    Log.d(TAG, "Watchdog detected unbound listener; requesting automatic rebind")
                    SystemStatusHelper.requestListenerRebind(applicationContext)
                }
                updateNotification(connected)
                delay(WATCHDOG_INTERVAL_MS)
            }
        }
    }

    private fun updateNotification(connected: Boolean) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        runCatching {
            nm.notify(NOTIFICATION_ID, buildShieldNotification(connected))
        }
    }

    private fun buildShieldNotification(connected: Boolean): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            101,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val rebindIntent = Intent(this, KeepAliveForegroundService::class.java).apply {
            action = ACTION_REBIND_NOW
        }
        val rebindPending = PendingIntent.getService(
            this,
            102,
            rebindIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val statusText = if (connected) {
            "Shield Active · WA & WA Biz LIVE"
        } else {
            "Shield Active · Auto-reconnecting listener..."
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("ROOTX WA AI")
            .setContentText(statusText)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openPending)
            .addAction(0, "Reconnect", rebindPending)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Background Auto-Reply Shield",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps WhatsApp & WA Business auto-reply active when screen is locked or app is closed."
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        Log.d(TAG, "Task swiped from recents; scheduling shield restart & listener rebind")
        scheduleRestart(applicationContext)
        SystemStatusHelper.requestListenerRebind(applicationContext)
    }

    override fun onDestroy() {
        ServiceRuntimeState.setKeepAliveRunning(false)
        watchdogJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        fun start(context: Context) {
            val intent = Intent(context, KeepAliveForegroundService::class.java)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }.onFailure {
                Log.w(TAG, "Could not start keep-alive shield from current state", it)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, KeepAliveForegroundService::class.java).apply {
                action = ACTION_STOP_SHIELD
            }
            runCatching {
                context.startService(intent)
            }.onFailure {
                runCatching { context.stopService(Intent(context, KeepAliveForegroundService::class.java)) }
            }
        }

        fun scheduleRestart(context: Context, delayMs: Long = 1_500L) {
            runCatching {
                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
                val restartIntent = Intent(context, KeepAliveRestartReceiver::class.java).apply {
                    action = ACTION_RESTART_KEEP_ALIVE
                }
                val pending = PendingIntent.getBroadcast(
                    context,
                    201,
                    restartIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                alarmManager.set(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    SystemClock.elapsedRealtime() + delayMs,
                    pending
                )
            }
        }
    }
}

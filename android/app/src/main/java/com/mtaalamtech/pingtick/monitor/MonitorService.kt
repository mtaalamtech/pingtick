package com.mtaalamtech.pingtick.monitor

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.mtaalamtech.pingtick.PingTickApp
import com.mtaalamtech.pingtick.R
import com.mtaalamtech.pingtick.data.Status
import com.mtaalamtech.pingtick.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Keeps monitoring while the app is closed, the way the PC app keeps running
 * in the tray. Android requires the ongoing notification for this.
 */
class MonitorService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var app: PingTickApp

    override fun onCreate() {
        super.onCreate()
        app = application as PingTickApp
        startInForeground(summary(0, 0, 0))
        app.monitor.acquire()
        scope.launch {
            app.monitor.targets
                .map { list -> Triple(list.size, list.count { it.status == Status.ONLINE }, list.count { it.status == Status.OFFLINE }) }
                .distinctUntilChanged()
                .collect { (total, online, offline) -> startInForeground(summary(total, online, offline)) }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            app.settings.backgroundMonitoring = false
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        app.monitor.release()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun summary(total: Int, online: Int, offline: Int): String = when {
        total == 0 -> "No targets yet"
        offline > 0 -> "$offline offline, $online online of $total"
        else -> "All $total online"
    }

    private fun startInForeground(text: String) {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, MonitorService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_MONITORING)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("PingTick is monitoring")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(open)
            .addAction(0, "Stop", stop)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
    }

    companion object {
        private const val NOTIFICATION_ID = 1000
        private const val ACTION_STOP = "com.mtaalamtech.pingtick.STOP"

        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(context, Intent(context, MonitorService::class.java))
            } catch (e: IllegalStateException) {
                // Android may refuse a start from the background; the app starts it next time it opens.
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, MonitorService::class.java))
        }
    }
}

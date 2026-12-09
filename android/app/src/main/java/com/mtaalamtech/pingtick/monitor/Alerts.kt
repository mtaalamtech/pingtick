package com.mtaalamtech.pingtick.monitor

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.mtaalamtech.pingtick.R
import com.mtaalamtech.pingtick.data.Target
import com.mtaalamtech.pingtick.data.formatMeasurement
import com.mtaalamtech.pingtick.ui.MainActivity

const val CHANNEL_ALERTS = "alerts"
const val CHANNEL_MONITORING = "monitoring"
const val EXTRA_TARGET_ID = "target_id"

class Alerts(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun createChannels() {
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ALERTS, "Alerts", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "A target goes down, comes back, or its certificate is about to expire."
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_MONITORING, "Background monitoring", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shown while PingTick keeps checking with the app closed."
                setShowBadge(false)
            }
        )
    }

    fun canNotify(): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun send(target: Target, event: AlertEvent) {
        if (!canNotify()) return
        val where = if (target.name != target.host) " (${target.host})" else ""
        val (title, text) = when (event) {
            is AlertEvent.Down ->
                "${target.name} is offline" to "${event.failures} checks in a row failed$where."
            AlertEvent.Recovered ->
                "${target.name} is back online" to "Answering again$where: ${formatMeasurement(target.type, target.latency)}."
            is AlertEvent.CertExpiring ->
                "Certificate for ${target.name} expires soon" to
                    "${target.host}: ${formatMeasurement(target.type, event.daysLeft)}. Renew it before it runs out."
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_ERROR)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setColor(if (event is AlertEvent.Recovered) 0xFF10B981.toInt() else 0xFFEF4444.toInt())
            .setContentIntent(openTarget(target.id))
            .setAutoCancel(true)
            .build()
        try {
            // One notification per target, so recovery replaces the down alert.
            manager.notify(target.id, NOTIFY_TARGET, notification)
        } catch (e: SecurityException) {
            // Permission was revoked between the check and now.
        }
    }

    fun cancelFor(targetId: String) = manager.cancel(targetId, NOTIFY_TARGET)

    private fun openTarget(targetId: String): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .putExtra(EXTRA_TARGET_ID, targetId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(
            context, targetId.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        private const val NOTIFY_TARGET = 1
    }
}

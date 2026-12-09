package com.mtaalamtech.pingtick.monitor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.mtaalamtech.pingtick.PingTickApp

/** Restarts background monitoring after a reboot or an app update. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val app = context.applicationContext as PingTickApp
        if (app.settings.backgroundMonitoring && app.db.targets().isNotEmpty()) {
            MonitorService.start(context)
        }
    }
}

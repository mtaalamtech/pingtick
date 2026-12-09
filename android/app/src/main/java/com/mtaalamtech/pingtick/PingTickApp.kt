package com.mtaalamtech.pingtick

import android.app.Application
import com.mtaalamtech.pingtick.data.Database
import com.mtaalamtech.pingtick.data.Settings
import com.mtaalamtech.pingtick.monitor.Alerts
import com.mtaalamtech.pingtick.monitor.Monitor

class PingTickApp : Application() {
    lateinit var db: Database
        private set
    lateinit var settings: Settings
        private set
    lateinit var alerts: Alerts
        private set
    lateinit var monitor: Monitor
        private set

    override fun onCreate() {
        super.onCreate()
        db = Database(this)
        settings = Settings(this)
        alerts = Alerts(this).also { it.createChannels() }
        monitor = Monitor(db, settings, alerts)
    }
}

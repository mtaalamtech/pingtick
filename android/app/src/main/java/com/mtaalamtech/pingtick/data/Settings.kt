package com.mtaalamtech.pingtick.data

import android.content.Context

/** Small preferences that only this phone needs. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** Checks that must fail in a row before an alert, as in the PC app. */
    var failureThreshold: Int
        get() = prefs.getInt("failure_threshold", 3)
        set(value) = prefs.edit().putInt("failure_threshold", value.coerceIn(1, 10)).apply()

    /** Keep checking with a notification when the app is closed. */
    var backgroundMonitoring: Boolean
        get() = prefs.getBoolean("background_monitoring", true)
        set(value) = prefs.edit().putBoolean("background_monitoring", value).apply()

    var alertsEnabled: Boolean
        get() = prefs.getBoolean("alerts_enabled", true)
        set(value) = prefs.edit().putBoolean("alerts_enabled", value).apply()

    var historyDays: Int
        get() = prefs.getInt("history_days", 7)
        set(value) = prefs.edit().putInt("history_days", value.coerceIn(1, 90)).apply()

    var sortOrder: SortOrder
        get() = SortOrder.fromKey(prefs.getString("sort_order", null))
        set(value) = prefs.edit().putString("sort_order", value.key).apply()
}

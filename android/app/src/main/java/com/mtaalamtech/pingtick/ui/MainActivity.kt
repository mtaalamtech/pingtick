package com.mtaalamtech.pingtick.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.mtaalamtech.pingtick.PingTickApp
import com.mtaalamtech.pingtick.monitor.EXTRA_TARGET_ID
import com.mtaalamtech.pingtick.monitor.MonitorService

class MainActivity : ComponentActivity() {
    private val app get() = application as PingTickApp
    private val openTarget = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) openTarget.value = intent.getStringExtra(EXTRA_TARGET_ID)
        setContent {
            PingTickTheme {
                AppRoot(app, openTarget, onMonitoringChanged = ::syncService)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(EXTRA_TARGET_ID)?.let { openTarget.value = it }
    }

    override fun onStart() {
        super.onStart()
        app.monitor.acquire()
        syncService()
    }

    override fun onStop() {
        app.monitor.release()
        super.onStop()
    }

    /** Runs the background service only when it's switched on and there is something to watch. */
    private fun syncService() {
        if (app.settings.backgroundMonitoring && app.monitor.targets.value.isNotEmpty()) {
            MonitorService.start(this)
        } else {
            MonitorService.stop(this)
        }
    }
}

@Composable
private fun AppRoot(app: PingTickApp, openTarget: MutableState<String?>, onMonitoringChanged: () -> Unit) {
    var insightsId by rememberSaveable { mutableStateOf<String?>(null) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(openTarget.value) {
        openTarget.value?.let {
            insightsId = it
            showSettings = false
            openTarget.value = null
        }
    }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        val prefs = app.getSharedPreferences("settings", 0)
        if (Build.VERSION.SDK_INT >= 33 && !app.alerts.canNotify() && !prefs.getBoolean("asked_notifications", false)) {
            prefs.edit().putBoolean("asked_notifications", true).apply()
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val currentInsights = insightsId
    when {
        showSettings -> {
            BackHandler { showSettings = false }
            SettingsScreen(app, onBack = { showSettings = false }, onMonitoringChanged = onMonitoringChanged)
        }
        currentInsights != null -> {
            BackHandler { insightsId = null }
            InsightsScreen(app, currentInsights, onBack = { insightsId = null })
        }
        else -> TargetsScreen(
            app,
            onOpen = { insightsId = it },
            onSettings = { showSettings = true },
            onTargetsChanged = onMonitoringChanged,
        )
    }
}

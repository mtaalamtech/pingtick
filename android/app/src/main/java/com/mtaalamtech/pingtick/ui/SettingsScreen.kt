package com.mtaalamtech.pingtick.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.mtaalamtech.pingtick.BuildConfig
import com.mtaalamtech.pingtick.PingTickApp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(app: PingTickApp, onBack: () -> Unit, onMonitoringChanged: () -> Unit) {
    val settings = app.settings
    val context = LocalContext.current
    var background by remember { mutableStateOf(settings.backgroundMonitoring) }
    var alertsOn by remember { mutableStateOf(settings.alertsEnabled) }
    var threshold by remember { mutableIntStateOf(settings.failureThreshold) }
    var historyDays by remember { mutableIntStateOf(settings.historyDays) }
    var canNotify by remember { mutableStateOf(app.alerts.canNotify()) }

    // Pick up a permission change made in system settings.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) canNotify = app.alerts.canNotify()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        canNotify = granted
        if (!granted) {
            context.startActivity(
                Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName)
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Section("Monitoring") {
                SwitchRow(
                    title = "Keep monitoring when closed",
                    detail = "Shows a small ongoing notification, like the PC app's tray icon. Without it, checks only run while PingTick is open.",
                    checked = background,
                ) {
                    background = it
                    settings.backgroundMonitoring = it
                    onMonitoringChanged()
                }
                Text(
                    "Some phones still pause apps to save battery. If checks stop with the screen off, let PingTick run unrestricted.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(onClick = {
                    context.startActivity(Intent(AndroidSettings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                }) { Text("Battery settings") }
            }

            Section("Alerts") {
                SwitchRow(
                    title = "Notify me",
                    detail = "When a target goes down, comes back, or its certificate has 30, 14, 7 or 1 days left.",
                    checked = alertsOn,
                ) {
                    alertsOn = it
                    settings.alertsEnabled = it
                }
                if (alertsOn && !canNotify) {
                    Text(
                        "Notifications are turned off for PingTick, so alerts can't reach you.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalStatusColors.current.offline,
                    )
                    FilledTonalButton(onClick = {
                        if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else context.startActivity(
                            Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName)
                        )
                    }) { Text("Allow notifications") }
                }
                Text("Alert after this many failed checks in a row", style = MaterialTheme.typography.bodyMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { threshold = (threshold - 1).coerceAtLeast(1); settings.failureThreshold = threshold }, enabled = threshold > 1) { Text("−") }
                    Text("$threshold", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 20.dp))
                    OutlinedButton(onClick = { threshold = (threshold + 1).coerceAtMost(10); settings.failureThreshold = threshold }, enabled = threshold < 10) { Text("+") }
                }
            }

            Section("History") {
                Text("Keep check history for", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 7, 30, 90).forEach { days ->
                        FilterChip(
                            selected = historyDays == days,
                            onClick = { historyDays = days; settings.historyDays = days },
                            label = { Text(if (days == 1) "1 day" else "$days days") },
                        )
                    }
                }
            }

            Section("About") {
                Text("PingTick ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    "Free and open source (MIT). No account, ads, analytics or tracking: PingTick only contacts the hosts you add. Your targets and history stay on this phone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row {
                    OutlinedButton(onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://mtaalamtech.github.io/pingtick/")))
                    }) { Text("Website") }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/mtaalamtech/pingtick")))
                    }) { Text("Source code") }
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
private fun SwitchRow(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable(role = Role.Switch) { onChange(!checked) },
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

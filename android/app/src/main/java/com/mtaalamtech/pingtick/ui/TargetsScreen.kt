package com.mtaalamtech.pingtick.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mtaalamtech.pingtick.PingTickApp
import com.mtaalamtech.pingtick.data.CheckType
import com.mtaalamtech.pingtick.data.SortOrder
import com.mtaalamtech.pingtick.data.Status
import com.mtaalamtech.pingtick.data.Target
import com.mtaalamtech.pingtick.data.certExpiringSoon
import com.mtaalamtech.pingtick.data.formatAgo
import com.mtaalamtech.pingtick.data.formatFailed
import com.mtaalamtech.pingtick.data.formatResult
import com.mtaalamtech.pingtick.data.sortTargets
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TargetsScreen(
    app: PingTickApp,
    onOpen: (String) -> Unit,
    onSettings: () -> Unit,
    onTargetsChanged: () -> Unit,
) {
    val targets by app.monitor.targets.collectAsState()
    var sortOrder by remember { mutableStateOf(app.settings.sortOrder) }
    var showSortMenu by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<TargetDraft?>(null) }
    var deleting by remember { mutableStateOf<Target?>(null) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            now = System.currentTimeMillis()
        }
    }
    LaunchedEffect(targets.isNotEmpty()) { onTargetsChanged() }

    val sorted = remember(targets, sortOrder) { sortTargets(targets, sortOrder) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("PingTick", fontWeight = FontWeight.Bold) },
                actions = {
                    Box {
                        IconButton(onClick = { showSortMenu = true }) {
                            Icon(Icons.AutoMirrored.Filled.List, contentDescription = "Sort by")
                        }
                        DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                            Text(
                                "Sort by",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                            SortOrder.entries.forEach { order ->
                                DropdownMenuItem(
                                    text = { Text(order.label) },
                                    leadingIcon = {
                                        if (order == sortOrder) Icon(Icons.Default.Check, contentDescription = "Selected")
                                        else Spacer(Modifier.size(24.dp))
                                    },
                                    onClick = {
                                        sortOrder = order
                                        app.settings.sortOrder = order
                                        showSortMenu = false
                                    },
                                )
                            }
                        }
                    }
                    IconButton(onClick = onSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { editing = TargetDraft() },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Add target") },
            )
        },
    ) { padding ->
        if (targets.isEmpty()) {
            EmptyState(Modifier.padding(padding))
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp, end = 16.dp,
                    top = padding.calculateTopPadding() + 4.dp,
                    bottom = padding.calculateBottomPadding() + 96.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item { SummaryRow(targets) }
                items(sorted, key = { it.id }) { target ->
                    TargetRow(
                        target = target,
                        now = now,
                        onClick = { onOpen(target.id) },
                        onEdit = { editing = TargetDraft.from(target) },
                        onClone = { editing = TargetDraft.from(target).copy(id = null, name = target.name + " (copy)") },
                        onCheckNow = { app.monitor.checkNow(target.id) },
                        onDelete = { deleting = target },
                    )
                }
            }
        }
    }

    editing?.let { draft ->
        EditTargetDialog(
            draft = draft,
            existing = targets,
            onDismiss = { editing = null },
            onSave = { saved ->
                val id = saved.id
                if (id == null) {
                    app.monitor.add(saved.name, saved.host, saved.type, saved.interval, saved.tag)
                } else {
                    app.monitor.edit(id, saved.name, saved.host, saved.type, saved.interval, saved.tag)
                }
                editing = null
            },
        )
    }

    deleting?.let { target ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Stop monitoring ${target.name}?") },
            text = { Text("Its history will be deleted.") },
            confirmButton = {
                TextButton(onClick = {
                    app.monitor.delete(target.id)
                    deleting = null
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun EmptyState(modifier: Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Nothing monitored yet", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(
            "Tap Add target and enter an IP address or hostname, such as 192.168.1.1, example.com, or server:3306 for a TCP port.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SummaryRow(targets: List<Target>) {
    val status = LocalStatusColors.current
    val online = targets.count { it.status == Status.ONLINE }
    val offline = targets.count { it.status == Status.OFFLINE }
    val timed = targets.filter { it.status == Status.ONLINE && it.type != CheckType.SSL }
    val average = if (timed.isEmpty()) "–" else "${timed.sumOf { it.latency } / timed.size} ms"
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
        StatTile("Targets", targets.size.toString(), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
        StatTile("Online", online.toString(), status.online, Modifier.weight(1f))
        StatTile("Offline", offline.toString(), if (offline > 0) status.offline else MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
        StatTile("Average", average, MaterialTheme.colorScheme.primary, Modifier.weight(1.2f))
    }
}

@Composable
private fun StatTile(label: String, value: String, color: Color, modifier: Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier,
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = color, maxLines = 1)
        }
    }
}

@Composable
fun statusColor(target: Target): Color {
    val colors = LocalStatusColors.current
    return when {
        target.status == Status.OFFLINE -> colors.offline
        target.status == Status.UNKNOWN -> colors.unknown
        certExpiringSoon(target) -> colors.expiring
        else -> colors.online
    }
}

@Composable
private fun TargetRow(
    target: Target,
    now: Long,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onClone: () -> Unit,
    onCheckNow: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = LocalStatusColors.current
    var menu by remember { mutableStateOf(false) }
    val background = when {
        target.status == Status.OFFLINE -> colors.offlineRow
        certExpiringSoon(target) -> colors.expiringRow
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val color = statusColor(target)
    val statusLabel = when (target.status) {
        Status.ONLINE -> "Online"
        Status.OFFLINE -> "Offline"
        Status.UNKNOWN -> "Pending"
    }

    Surface(
        color = background,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClickLabel = "Open Insights", onClick = onClick)
            .semantics { contentDescription = "${target.name}, $statusLabel, ${formatResult(target)}" },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp)) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        target.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (target.tag.isNotBlank()) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            target.tag,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                Text(
                    "${target.host} · ${target.type.label}",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "${formatFailed(target)} · ${formatAgo(target.lastCheck, now)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(formatResult(target), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color, maxLines = 1)
                Text(statusLabel, style = MaterialTheme.typography.labelSmall, color = color)
            }
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "More for ${target.name}")
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Insights") }, onClick = { menu = false; onClick() })
                    DropdownMenuItem(text = { Text("Check now") }, onClick = { menu = false; onCheckNow() })
                    DropdownMenuItem(text = { Text("Edit") }, onClick = { menu = false; onEdit() })
                    DropdownMenuItem(text = { Text("Clone") }, onClick = { menu = false; onClone() })
                    DropdownMenuItem(
                        text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                        onClick = { menu = false; onDelete() },
                    )
                }
            }
        }
    }
}

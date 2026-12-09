package com.mtaalamtech.pingtick.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.mtaalamtech.pingtick.PingTickApp
import com.mtaalamtech.pingtick.data.CheckRecord
import com.mtaalamtech.pingtick.data.CheckType
import com.mtaalamtech.pingtick.data.Status
import com.mtaalamtech.pingtick.data.Target
import com.mtaalamtech.pingtick.data.formatMeasurement
import com.mtaalamtech.pingtick.data.formatResult
import com.mtaalamtech.pingtick.data.historyCsv
import com.mtaalamtech.pingtick.data.niceScaleMax
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsightsScreen(app: PingTickApp, targetId: String, onBack: () -> Unit) {
    val targets by app.monitor.targets.collectAsState()
    val target = targets.firstOrNull { it.id == targetId }
    var records by remember { mutableStateOf<List<CheckRecord>?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(targetId, target?.lastCheck) {
        records = withContext(Dispatchers.IO) { app.db.history(targetId) }
    }

    if (target == null) {
        // Deleted while open.
        LaunchedEffect(Unit) { if (targets.isNotEmpty() || records != null) onBack() }
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(target.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                        Text("Insights", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    IconButton(onClick = { app.monitor.checkNow(target.id) }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Check now")
                    }
                    IconButton(
                        enabled = !records.isNullOrEmpty(),
                        onClick = {
                            val current = records ?: return@IconButton
                            scope.launch { shareCsv(context, target, current) }
                        },
                    ) { Icon(Icons.Default.Share, contentDescription = "Export CSV") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        val list = records.orEmpty()
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item { HeaderCard(target, list) }
            item { ChartCard(target, list) }
            item {
                Text(
                    if (list.isEmpty()) "No checks yet" else "Last ${list.size} checks",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            items(list.asReversed()) { record -> RecordRow(target.type, record) }
        }
    }
}

/** The same summary as the PC app's Insights window. */
fun summarize(target: Target, records: List<CheckRecord>): String {
    if (records.isEmpty()) return "Waiting for the first check."
    val failed = records.count { it.status != Status.ONLINE }
    val percent = failed * 100.0 / records.size
    val base = String.format(Locale.US, "Last %d checks: %d failed (%.1f%%).", records.size, failed, percent)
    val ok = records.filter { it.status == Status.ONLINE }
    if (ok.isEmpty()) return base
    return if (target.type == CheckType.SSL) {
        "$base Certificate: ${formatMeasurement(CheckType.SSL, ok.last().latency)}."
    } else {
        val avg = ok.sumOf { it.latency } / ok.size
        "$base Average ${avg} ms, min ${ok.minOf { it.latency }} ms, max ${ok.maxOf { it.latency }} ms."
    }
}

@Composable
private fun HeaderCard(target: Target, records: List<CheckRecord>) {
    val color = statusColor(target)
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text(formatResult(target), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = color)
                Text(
                    "  ${target.host}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(summarize(target, records), style = MaterialTheme.typography.bodyMedium)
            val facts = buildList {
                add("Check" to target.type.label)
                add("Every" to "${target.intervalSeconds}s")
                if (target.replyIp.isNotEmpty()) add("Reply IP" to target.replyIp)
                if (target.ttl > 0) add("TTL" to target.ttl.toString())
                if (target.type != CheckType.SSL && target.succeedCount > 0) add("Min / max" to "${target.minLatency} / ${target.maxLatency} ms")
                add("Sent / failed" to "${target.totalSent} / ${target.failedCount}")
            }
            facts.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth()) {
                    pair.forEach { (label, value) ->
                        Column(Modifier.weight(1f)) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(value, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (pair.size == 1) Column(Modifier.weight(1f)) {}
                }
            }
        }
    }
}

@Composable
private fun ChartCard(target: Target, records: List<CheckRecord>) {
    val points = records.takeLast(120)
    val line = MaterialTheme.colorScheme.primary
    val fail = LocalStatusColors.current.offline
    val grid = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val measurer = rememberTextMeasurer()
    val unit = if (target.type == CheckType.SSL) " d" else " ms"
    val highest = points.filter { it.status == Status.ONLINE }.maxOfOrNull { it.latency }
    // Round the scale up to 2, 5 or 10 × 10^n so the 0 / half / top labels are always distinct whole numbers.
    val maxValue = niceScaleMax(highest ?: 0L)
    val failures = points.count { it.status != Status.ONLINE }

    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(if (target.type == CheckType.SSL) "Days left on certificate" else "Latency", style = MaterialTheme.typography.titleSmall)
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .padding(top = 12.dp)
                    .semantics {
                        contentDescription = "Chart of the last ${points.size} checks, highest $maxValue$unit, $failures failed"
                    },
            ) {
                val labelStyle = TextStyle(fontSize = 10.sp, color = labelColor)
                val left = 44.dp.toPx()
                val bottom = size.height - 10.dp.toPx()
                val width = size.width - left
                listOf(0f, 0.5f, 1f).forEach { fraction ->
                    val y = bottom - bottom * fraction * 0.9f
                    drawLine(grid, Offset(left, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                    if (highest == null) return@forEach // nothing answered, so a latency scale would mean nothing
                    val text = "${(maxValue * fraction).toLong()}$unit"
                    val measured = measurer.measure(text, labelStyle)
                    drawText(measured, topLeft = Offset(left - measured.size.width - 6.dp.toPx(), y - measured.size.height / 2f))
                }
                if (points.isEmpty()) return@Canvas
                val step = if (points.size > 1) width / (points.size - 1) else 0f
                fun x(i: Int) = left + i * step
                val path = Path()
                var drawing = false
                points.forEachIndexed { i, r ->
                    if (r.status == Status.ONLINE) {
                        val y = bottom - bottom * 0.9f * (r.latency.toFloat() / maxValue)
                        if (drawing) path.lineTo(x(i), y) else path.moveTo(x(i), y)
                        drawing = true
                    } else {
                        drawing = false
                        drawLine(fail, Offset(x(i), bottom), Offset(x(i), bottom - 14.dp.toPx()), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                    }
                }
                drawPath(path, line, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            if (failures > 0) {
                Text(
                    if (highest == null) "No replies yet. Red marks are failed checks." else "Red marks are failed checks.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

private val rowTime = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
private val rowDate = SimpleDateFormat("d MMM", Locale.getDefault())

@Composable
private fun RecordRow(type: CheckType, record: CheckRecord) {
    val colors = LocalStatusColors.current
    val ok = record.status == Status.ONLINE
    Column {
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(rowTime.format(Date(record.timestamp)), style = MaterialTheme.typography.bodyMedium)
                Text(rowDate.format(Date(record.timestamp)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                record.replyIp.ifEmpty { "–" } + if (record.ttl > 0) "  TTL ${record.ttl}" else "",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1.4f),
            )
            Text(
                if (ok) formatMeasurement(type, record.latency) else "Failed",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (ok) MaterialTheme.colorScheme.onSurface else colors.offline,
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

private suspend fun shareCsv(context: Context, target: Target, records: List<CheckRecord>) {
    val file = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val safe = target.name.map { if (it.isLetterOrDigit() || it == '.' || it == '_') it else '-' }.joinToString("")
        File(dir, "pingtick-$safe-$stamp.csv").apply { writeText(historyCsv(target, records)) }
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/csv")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .putExtra(Intent.EXTRA_SUBJECT, "PingTick history for ${target.name}")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(send, "Export CSV"))
}

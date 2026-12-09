package com.mtaalamtech.pingtick.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatResult(target: Target): String {
    if (target.status != Status.ONLINE) return if (target.status == Status.OFFLINE) "Failed" else "Pending"
    return formatMeasurement(target.type, target.latency)
}

fun formatMeasurement(type: CheckType, value: Long): String = when (type) {
    CheckType.SSL -> if (value == 1L) "1 day left" else "$value days left"
    else -> "$value ms"
}

fun formatFailed(target: Target): String =
    if (target.totalSent == 0L) "No checks yet"
    else String.format(Locale.US, "%.1f%% failed of %d", target.failedPercent, target.totalSent)

fun formatAgo(timestamp: Long, now: Long): String {
    if (timestamp <= 0) return "Pending"
    val seconds = ((now - timestamp) / 1000).coerceAtLeast(0)
    return when {
        seconds < 5 -> "just now"
        seconds < 60 -> "${seconds}s ago"
        seconds < 3600 -> "${seconds / 60}m ago"
        seconds < 86_400 -> "${seconds / 3600}h ago"
        else -> "${seconds / 86_400}d ago"
    }
}

fun certExpiringSoon(target: Target): Boolean =
    target.type == CheckType.SSL && target.status == Status.ONLINE && target.latency <= 30

/**
 * Quotes a CSV field, and stops spreadsheet apps treating text that starts
 * with = + - @ as a formula (the same rule as the PC app's exports).
 */
fun csvField(value: String): String {
    var text = value
    if (text.isNotEmpty() && text[0] in "=+-@\t\r") text = "'$text"
    return if (text.any { it == ',' || it == '"' || it == '\n' || it == '\r' } || text != value) {
        "\"" + text.replace("\"", "\"\"") + "\""
    } else text
}

fun historyCsv(target: Target, records: List<CheckRecord>): String {
    val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
    val unit = if (target.type == CheckType.SSL) "Days Left" else "Latency (ms)"
    return buildString {
        append("Time,Target,Host,Type,Status,$unit,Reply IP,TTL\r\n")
        for (r in records) {
            append(listOf(
                time.format(Date(r.timestamp)), target.name, target.host, target.type.key,
                if (r.status == Status.ONLINE) "Succeeded" else "Failed",
                r.latency.toString(), r.replyIp, if (r.ttl > 0) r.ttl.toString() else "",
            ).joinToString(",") { csvField(it) })
            append("\r\n")
        }
    }
}

/** Smallest of 2, 5 or 10 × 10^n that is at least [value], so a chart's 0 / half / top labels are distinct whole numbers. */
fun niceScaleMax(value: Long): Long {
    var magnitude = 1L
    while (true) {
        for (step in longArrayOf(2, 5, 10)) if (step * magnitude >= value) return step * magnitude
        magnitude *= 10
    }
}

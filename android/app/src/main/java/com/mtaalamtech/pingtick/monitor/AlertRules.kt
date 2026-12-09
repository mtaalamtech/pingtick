package com.mtaalamtech.pingtick.monitor

import com.mtaalamtech.pingtick.data.CheckType
import com.mtaalamtech.pingtick.data.Status
import com.mtaalamtech.pingtick.data.Target

/** What a finished check means for alerts. */
sealed interface AlertEvent {
    data class Down(val failures: Int) : AlertEvent
    data object Recovered : AlertEvent
    data class CertExpiring(val daysLeft: Long) : AlertEvent
}

/** The result of one check, before it's applied to the target. */
data class CheckOutcome(
    val online: Boolean,
    val latency: Long,
    val replyIp: String = "",
    val ttl: Int = 0,
)

val certWarningDays = listOf(30, 14, 7, 1)

/**
 * Applies a check to a target, the same way as the PC app: an alert goes out
 * when [threshold] checks in a row fail, a recovery message when it answers
 * again after that, and certificate warnings at 30, 14, 7 and 1 days.
 */
fun applyOutcome(target: Target, outcome: CheckOutcome, threshold: Int, now: Long): Pair<Target, List<AlertEvent>> {
    val events = mutableListOf<AlertEvent>()
    val sent = target.totalSent + 1
    var updated = target.copy(totalSent = sent, lastCheck = now)

    if (outcome.online) {
        val firstSuccess = target.succeedCount == 0L
        val measuresTime = target.type == CheckType.PING || target.type == CheckType.PORT || target.type == CheckType.DNS
        updated = updated.copy(
            status = Status.ONLINE,
            latency = outcome.latency,
            replyIp = outcome.replyIp,
            ttl = outcome.ttl,
            succeedCount = target.succeedCount + 1,
            consecutiveFailures = 0,
            alerted = false,
            minLatency = if (!measuresTime) 0 else if (firstSuccess) outcome.latency else minOf(target.minLatency, outcome.latency),
            maxLatency = if (!measuresTime) 0 else if (firstSuccess) outcome.latency else maxOf(target.maxLatency, outcome.latency),
        )
        if (target.alerted) events += AlertEvent.Recovered

        if (target.type == CheckType.SSL) {
            val days = outcome.latency
            val due = certWarningDays.filter { days <= it }.minOrNull()
            if (due != null && (target.certWarnedDays == 0 || due < target.certWarnedDays)) {
                events += AlertEvent.CertExpiring(days)
                updated = updated.copy(certWarnedDays = due)
            } else if (due == null && target.certWarnedDays != 0) {
                // Renewed: warn again next time it gets close.
                updated = updated.copy(certWarnedDays = 0)
            }
        }
    } else {
        val failures = target.consecutiveFailures + 1
        updated = updated.copy(
            status = Status.OFFLINE,
            latency = 0,
            replyIp = outcome.replyIp,
            ttl = 0,
            failedCount = target.failedCount + 1,
            consecutiveFailures = failures,
        )
        if (!target.alerted && failures >= threshold) {
            events += AlertEvent.Down(failures)
            updated = updated.copy(alerted = true)
        }
    }
    return updated to events
}

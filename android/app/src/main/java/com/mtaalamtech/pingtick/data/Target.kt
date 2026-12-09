package com.mtaalamtech.pingtick.data

enum class CheckType(val key: String, val label: String) {
    PING("ping", "Ping"),
    PORT("port", "TCP port"),
    SSL("ssl", "SSL certificate"),
    DNS("dns", "DNS lookup");

    companion object {
        fun fromKey(key: String): CheckType = entries.firstOrNull { it.key == key } ?: PING
    }
}

enum class Status(val key: String) {
    UNKNOWN("unknown"), ONLINE("online"), OFFLINE("offline");

    companion object {
        fun fromKey(key: String): Status = entries.firstOrNull { it.key == key } ?: UNKNOWN
    }
}

/**
 * One monitored host. [host] is what the user typed: a name or IP, with
 * ":port" for TCP checks and optionally for SSL checks (443 otherwise).
 * For SSL checks, [latency] holds the days left on the certificate.
 */
data class Target(
    val id: String,
    val name: String,
    val host: String,
    val type: CheckType,
    val intervalSeconds: Int = 10,
    val tag: String = "",
    val status: Status = Status.UNKNOWN,
    val latency: Long = 0,
    val minLatency: Long = 0,
    val maxLatency: Long = 0,
    val totalSent: Long = 0,
    val failedCount: Long = 0,
    val succeedCount: Long = 0,
    val lastCheck: Long = 0,
    val replyIp: String = "",
    val ttl: Int = 0,
    val consecutiveFailures: Int = 0,
    val alerted: Boolean = false,
    /** Smallest certificate warning already sent (30, 14, 7 or 1), or 0 for none. */
    val certWarnedDays: Int = 0,
    val createdAt: Long = 0,
) {
    val failedPercent: Double
        get() = if (totalSent == 0L) -1.0 else failedCount * 100.0 / totalSent
}

/** One stored check, as shown in Insights and exported to CSV. */
data class CheckRecord(
    val timestamp: Long,
    val status: Status,
    val latency: Long,
    val replyIp: String,
    val ttl: Int,
)

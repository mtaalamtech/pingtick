package com.mtaalamtech.pingtick.data

enum class SortOrder(val key: String, val label: String) {
    STATUS("status", "Status (offline first)"),
    NAME("name", "Name"),
    HOST("host", "Host"),
    RESULT("result", "Result (fastest first)"),
    FAILED("failed", "% failed (worst first)"),
    ADDED("added", "Date added");

    companion object {
        fun fromKey(key: String?): SortOrder = entries.firstOrNull { it.key == key } ?: STATUS
    }
}

private fun statusRank(status: Status) = when (status) {
    Status.OFFLINE -> 0
    Status.UNKNOWN -> 1
    Status.ONLINE -> 2
}

private fun ipv4Number(value: String): Long? =
    if (isIpv4(value)) value.split('.').fold(0L) { acc, part -> acc * 256 + part.toLong() } else null

/** IPv4 addresses in numeric order (10.0.0.9 before 10.0.0.10), then names. */
fun compareHosts(a: String, b: String): Int {
    val hostA = parseHost(a)?.host ?: a
    val hostB = parseHost(b)?.host ?: b
    val ipA = ipv4Number(hostA)
    val ipB = ipv4Number(hostB)
    return when {
        ipA != null && ipB != null -> ipA.compareTo(ipB).takeIf { it != 0 } ?: a.compareTo(b)
        ipA != null -> -1
        ipB != null -> 1
        else -> a.compareTo(b, ignoreCase = true)
    }
}

private val byName = compareBy<Target, String>(String.CASE_INSENSITIVE_ORDER) { it.name }

fun sortTargets(targets: List<Target>, order: SortOrder): List<Target> {
    val primary: Comparator<Target> = when (order) {
        SortOrder.STATUS -> compareBy { statusRank(it.status) }
        SortOrder.NAME -> byName
        SortOrder.HOST -> Comparator { a, b -> compareHosts(a.host, b.host) }
        // Latencies first, then certificates (days left is not a latency, fewest days first), then rows without a result.
        SortOrder.RESULT -> compareBy<Target> {
            when {
                it.status != Status.ONLINE -> 2
                it.type == CheckType.SSL -> 1
                else -> 0
            }
        }.thenBy { it.latency }
        SortOrder.FAILED -> compareByDescending { it.failedPercent }
        SortOrder.ADDED -> compareBy { it.createdAt }
    }
    return targets.sortedWith(primary.then(byName))
}

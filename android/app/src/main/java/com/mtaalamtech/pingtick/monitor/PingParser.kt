package com.mtaalamtech.pingtick.monitor

import kotlin.math.roundToLong

data class PingReply(val latencyMs: Long, val ttl: Int, val replyIp: String)

private val timePattern = Regex("time[=<]\\s*([0-9.]+)\\s*ms")
private val ttlPattern = Regex("ttl=(\\d+)", RegexOption.IGNORE_CASE)
private val fromPattern = Regex("bytes from ([^\\s:]+(?::[0-9a-fA-F:]+)?)(?: \\(([^)]+)\\))?:?")

/**
 * Reads the reply line from Android's ping/ping6 output, for example
 * "64 bytes from 1.1.1.1: icmp_seq=1 ttl=57 time=12.4 ms".
 * Returns null when there was no reply.
 */
fun parsePingOutput(output: String): PingReply? {
    val line = output.lineSequence().firstOrNull { it.contains("bytes from") && timePattern.containsMatchIn(it) }
        ?: return null
    val time = timePattern.find(line)!!.groupValues[1].toDoubleOrNull() ?: return null
    val ttl = ttlPattern.find(line)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    val from = fromPattern.find(line)
    // "bytes from host (1.2.3.4):" puts the address in brackets.
    val ip = from?.let { it.groupValues[2].ifEmpty { it.groupValues[1] } }?.trimEnd(':') ?: ""
    return PingReply(latencyMs = maxOf(time.roundToLong(), if (time > 0) 1 else 0), ttl = ttl, replyIp = ip)
}

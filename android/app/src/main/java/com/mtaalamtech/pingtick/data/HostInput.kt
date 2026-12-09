package com.mtaalamtech.pingtick.data

/** A host split into the name or address and an optional port. */
data class HostAndPort(val host: String, val port: Int?)

private val hostPattern = Regex("^[A-Za-z0-9]([A-Za-z0-9-]{0,62})?(\\.[A-Za-z0-9]([A-Za-z0-9-]{0,62})?)*\\.?$")
private val ipv4Pattern = Regex("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$")

fun isIpv4(value: String): Boolean =
    ipv4Pattern.matchEntire(value)?.groupValues?.drop(1)?.all { it.toInt() in 0..255 } ?: false

fun isIpv6(value: String): Boolean =
    value.contains(':') && value.all { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' || it == ':' || it == '.' } &&
        value.count { it == ':' } >= 2

/**
 * Splits "host", "host:port", "[v6]:port" or a bare IPv6 address.
 * Returns null when it isn't a usable host.
 */
fun parseHost(input: String): HostAndPort? {
    val text = input.trim()
    if (text.isEmpty() || text.any { it.isWhitespace() } || text.contains('/')) return null

    if (text.startsWith("[")) {
        val end = text.indexOf(']')
        if (end < 0) return null
        val address = text.substring(1, end)
        if (!isIpv6(address)) return null
        val rest = text.substring(end + 1)
        if (rest.isEmpty()) return HostAndPort(address, null)
        if (!rest.startsWith(":")) return null
        val port = rest.drop(1).toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
        return HostAndPort(address, port)
    }
    if (isIpv6(text)) return HostAndPort(text, null)

    val colon = text.lastIndexOf(':')
    val host = if (colon >= 0) text.substring(0, colon) else text
    val port = if (colon >= 0) text.substring(colon + 1).toIntOrNull()?.takeIf { it in 1..65535 } ?: return null else null
    if (!isIpv4(host) && !hostPattern.matches(host)) return null
    if (host.all { it.isDigit() || it == '.' } && !isIpv4(host)) return null
    return HostAndPort(host, port)
}

/** Checks the host suits the check type and explains what's wrong if not. */
fun validateHost(input: String, type: CheckType): String? {
    val parsed = parseHost(input) ?: return "Enter one IP address or hostname, for example 192.168.1.1 or example.com."
    return when (type) {
        CheckType.PORT -> if (parsed.port == null) "Add the port to check, for example server:3306." else null
        CheckType.PING, CheckType.DNS -> if (parsed.port != null) "Remove the port; it's only used for TCP and SSL checks." else null
        CheckType.SSL -> null
    }
}

/** The quick-add rule from the PC app: host:port is a TCP check, anything else is a ping. */
fun typeForQuickAdd(input: String): CheckType =
    if (parseHost(input)?.port != null) CheckType.PORT else CheckType.PING

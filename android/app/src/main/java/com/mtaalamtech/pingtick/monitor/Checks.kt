package com.mtaalamtech.pingtick.monitor

import com.mtaalamtech.pingtick.data.CheckType
import com.mtaalamtech.pingtick.data.Target
import com.mtaalamtech.pingtick.data.isIpv6
import com.mtaalamtech.pingtick.data.parseHost
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import kotlin.math.floor

private const val TIMEOUT_MS = 3000

/** Runs one check. It blocks, so call it from a background thread. */
fun runCheck(target: Target): CheckOutcome = try {
    when (target.type) {
        CheckType.PING -> ping(target.host)
        CheckType.PORT -> tcpConnect(target.host)
        CheckType.SSL -> sslExpiry(target.host)
        CheckType.DNS -> dnsLookup(target.host)
    }
} catch (e: Exception) {
    CheckOutcome(online = false, latency = 0)
}

private fun elapsedMs(startNanos: Long): Long =
    maxOf(1, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos))

/**
 * ICMP ping through Android's own ping tool, which apps may run without root.
 * If a phone doesn't have it, falls back to InetAddress.isReachable.
 */
private fun ping(host: String): CheckOutcome {
    val address = parseHost(host)?.host ?: return CheckOutcome(false, 0)
    val tool = if (isIpv6(address)) "/system/bin/ping6" else "/system/bin/ping"
    if (File(tool).exists()) {
        val process = ProcessBuilder(tool, "-c", "1", "-W", (TIMEOUT_MS / 1000).toString(), address)
            .redirectErrorStream(true)
            .start()
        try {
            if (!process.waitFor(TIMEOUT_MS + 2000L, TimeUnit.MILLISECONDS)) {
                return CheckOutcome(false, 0)
            }
            val output = process.inputStream.bufferedReader().readText()
            val reply = parsePingOutput(output)
            if (process.exitValue() == 0 && reply != null) {
                return CheckOutcome(true, reply.latencyMs, reply.replyIp, reply.ttl)
            }
            return CheckOutcome(false, 0)
        } finally {
            process.destroy()
        }
    }
    val resolved = InetAddress.getByName(address)
    val start = System.nanoTime()
    return if (resolved.isReachable(TIMEOUT_MS)) {
        CheckOutcome(true, elapsedMs(start), resolved.hostAddress ?: "")
    } else CheckOutcome(false, 0)
}

private fun tcpConnect(host: String): CheckOutcome {
    val parsed = parseHost(host) ?: return CheckOutcome(false, 0)
    val port = parsed.port ?: return CheckOutcome(false, 0)
    val address = InetAddress.getByName(parsed.host)
    Socket().use { socket ->
        val start = System.nanoTime()
        socket.connect(InetSocketAddress(address, port), TIMEOUT_MS)
        return CheckOutcome(true, elapsedMs(start), address.hostAddress ?: "")
    }
}

/**
 * Connects with TLS, checks the certificate chain and hostname the normal
 * way, and reports the days left. An invalid or expired certificate fails.
 */
private fun sslExpiry(host: String): CheckOutcome {
    val parsed = parseHost(host) ?: return CheckOutcome(false, 0)
    val port = parsed.port ?: 443
    val address = InetAddress.getByName(parsed.host)
    val plain = Socket()
    plain.connect(InetSocketAddress(address, port), TIMEOUT_MS)
    plain.soTimeout = TIMEOUT_MS
    val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
    (factory.createSocket(plain, parsed.host, port, true) as SSLSocket).use { socket ->
        socket.startHandshake()
        val session = socket.session
        if (!HttpsURLConnection.getDefaultHostnameVerifier().verify(parsed.host, session)) {
            return CheckOutcome(false, 0, address.hostAddress ?: "")
        }
        val cert = session.peerCertificates.firstOrNull() as? X509Certificate
            ?: return CheckOutcome(false, 0, address.hostAddress ?: "")
        val msLeft = cert.notAfter.time - System.currentTimeMillis()
        if (msLeft <= 0) return CheckOutcome(false, 0, address.hostAddress ?: "")
        val days = floor(msLeft / 86_400_000.0).toLong()
        return CheckOutcome(true, days, address.hostAddress ?: "")
    }
}

private fun dnsLookup(host: String): CheckOutcome {
    val name = parseHost(host)?.host ?: return CheckOutcome(false, 0)
    val start = System.nanoTime()
    val addresses = InetAddress.getAllByName(name)
    val elapsed = elapsedMs(start)
    return CheckOutcome(addresses.isNotEmpty(), elapsed, addresses.firstOrNull()?.hostAddress ?: "")
}

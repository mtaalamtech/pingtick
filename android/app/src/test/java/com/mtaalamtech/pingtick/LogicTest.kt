package com.mtaalamtech.pingtick

import com.mtaalamtech.pingtick.data.CheckType
import com.mtaalamtech.pingtick.data.HostAndPort
import com.mtaalamtech.pingtick.data.SortOrder
import com.mtaalamtech.pingtick.data.Status
import com.mtaalamtech.pingtick.data.Target
import com.mtaalamtech.pingtick.data.csvField
import com.mtaalamtech.pingtick.data.niceScaleMax
import com.mtaalamtech.pingtick.data.parseHost
import com.mtaalamtech.pingtick.data.sortTargets
import com.mtaalamtech.pingtick.data.typeForQuickAdd
import com.mtaalamtech.pingtick.data.validateHost
import com.mtaalamtech.pingtick.monitor.AlertEvent
import com.mtaalamtech.pingtick.monitor.CheckOutcome
import com.mtaalamtech.pingtick.monitor.applyOutcome
import com.mtaalamtech.pingtick.monitor.parsePingOutput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HostInputTest {
    @Test
    fun parsesHostsAndPorts() {
        assertEquals(HostAndPort("192.168.1.1", null), parseHost(" 192.168.1.1 "))
        assertEquals(HostAndPort("server", 3306), parseHost("server:3306"))
        assertEquals(HostAndPort("example.com", null), parseHost("example.com"))
        assertEquals(HostAndPort("2606:4700::1111", null), parseHost("2606:4700::1111"))
        assertEquals(HostAndPort("2606:4700::1111", 443), parseHost("[2606:4700::1111]:443"))
    }

    @Test
    fun rejectsBadInput() {
        listOf("", "two words", "http://x.com/", "999.1.1.1", "host:0", "host:70000", "-bad.com", "a..b").forEach {
            assertNull("should reject '$it'", parseHost(it))
        }
    }

    @Test
    fun validatesAgainstCheckType() {
        assertNull(validateHost("db:5432", CheckType.PORT))
        assertNotNull(validateHost("db", CheckType.PORT))
        assertNotNull(validateHost("1.1.1.1:53", CheckType.PING))
        assertNull(validateHost("example.com:8443", CheckType.SSL))
        assertEquals(CheckType.PORT, typeForQuickAdd("db:5432"))
        assertEquals(CheckType.PING, typeForQuickAdd("db"))
    }
}

class PingParserTest {
    @Test
    fun readsReplyLine() {
        val out = """
            PING 1.1.1.1 (1.1.1.1) 56(84) bytes of data.
            64 bytes from 1.1.1.1: icmp_seq=1 ttl=57 time=12.6 ms

            --- 1.1.1.1 ping statistics ---
            1 packets transmitted, 1 received, 0% packet loss, time 0ms
        """.trimIndent()
        val reply = parsePingOutput(out)!!
        assertEquals(13, reply.latencyMs)
        assertEquals(57, reply.ttl)
        assertEquals("1.1.1.1", reply.replyIp)
    }

    @Test
    fun readsNamedHostAndIpv6() {
        assertEquals("8.8.8.8", parsePingOutput("64 bytes from dns.google (8.8.8.8): icmp_seq=1 ttl=117 time=20.1 ms")!!.replyIp)
        val v6 = parsePingOutput("64 bytes from 2606:4700::1111: icmp_seq=1 ttl=58 time=0.4 ms")!!
        assertEquals("2606:4700::1111", v6.replyIp)
        assertEquals(1, v6.latencyMs) // under 1 ms still shows as 1 ms, not 0
    }

    @Test
    fun noReplyIsNull() {
        assertNull(parsePingOutput("PING 10.255.255.1 (10.255.255.1) 56(84) bytes of data.\n\n--- statistics ---\n1 packets transmitted, 0 received, 100% packet loss"))
    }
}

class AlertRulesTest {
    private val base = Target(id = "t", name = "NAS", host = "10.0.0.5", type = CheckType.PING)
    private val down = CheckOutcome(online = false, latency = 0)
    private val up = CheckOutcome(online = true, latency = 4, replyIp = "10.0.0.5", ttl = 64)

    @Test
    fun alertsOnceAfterThresholdThenRecovers() {
        var t = base
        val events = mutableListOf<AlertEvent>()
        repeat(5) { applyOutcome(t, down, threshold = 3, now = it.toLong()).let { (n, e) -> t = n; events += e } }
        assertEquals(listOf(AlertEvent.Down(3)), events)
        assertEquals(5, t.failedCount)
        assertEquals(Status.OFFLINE, t.status)

        val (back, recovered) = applyOutcome(t, up, 3, 10)
        assertEquals(listOf(AlertEvent.Recovered), recovered)
        assertEquals(0, back.consecutiveFailures)
        assertEquals(4, back.minLatency)
        assertEquals(4, back.maxLatency)
    }

    @Test
    fun singleDropDoesNotAlert() {
        val (t1, e1) = applyOutcome(base, down, 3, 1)
        val (t2, e2) = applyOutcome(t1, up, 3, 2)
        assertTrue(e1.isEmpty() && e2.isEmpty())
        assertEquals(2, t2.totalSent)
    }

    @Test
    fun certificateWarningsStepDownAndResetOnRenewal() {
        var t = base.copy(type = CheckType.SSL, host = "example.com")
        val seen = mutableListOf<AlertEvent>()
        for (days in listOf(40L, 30L, 29L, 14L, 13L, 6L, 1L)) {
            applyOutcome(t, CheckOutcome(true, days), 3, days).let { (n, e) -> t = n; seen += e }
        }
        assertEquals(
            listOf(AlertEvent.CertExpiring(30), AlertEvent.CertExpiring(14), AlertEvent.CertExpiring(6), AlertEvent.CertExpiring(1)),
            seen,
        )
        val (renewed, _) = applyOutcome(t, CheckOutcome(true, 90), 3, 0)
        assertEquals(0, renewed.certWarnedDays)
        assertEquals(0, renewed.minLatency) // SSL rows don't track min/max latency
    }
}

class SortingAndCsvTest {
    @Test
    fun statusSortPutsOfflineFirstThenName() {
        val list = listOf(
            Target("1", "web", "10.0.0.10", CheckType.PING, status = Status.ONLINE),
            Target("2", "nas", "10.0.0.9", CheckType.PING, status = Status.OFFLINE),
            Target("3", "cam", "10.0.0.2", CheckType.PING, status = Status.OFFLINE),
            Target("4", "new", "a.example", CheckType.PING, status = Status.UNKNOWN),
        )
        assertEquals(listOf("cam", "nas", "new", "web"), sortTargets(list, SortOrder.STATUS).map { it.name })
        assertEquals(listOf("cam", "nas", "web", "new"), sortTargets(list, SortOrder.HOST).map { it.name })
    }

    @Test
    fun resultSortKeepsCertificateDaysAfterLatencies() {
        val list = listOf(
            Target("1", "cert", "example.com", CheckType.SSL, status = Status.ONLINE, latency = 5),
            Target("2", "slow", "10.0.0.2", CheckType.PING, status = Status.ONLINE, latency = 90),
            Target("3", "down", "10.0.0.3", CheckType.PING, status = Status.OFFLINE),
            Target("4", "fast", "10.0.0.4", CheckType.PING, status = Status.ONLINE, latency = 3),
        )
        assertEquals(listOf("fast", "slow", "cert", "down"), sortTargets(list, SortOrder.RESULT).map { it.name })
    }

    @Test
    fun csvQuotesAndGuardsFormulas() {
        assertEquals("plain", csvField("plain"))
        assertEquals("\"a,b\"", csvField("a,b"))
        assertEquals("\"say \"\"hi\"\"\"", csvField("say \"hi\""))
        assertEquals("\"'=HYPERLINK(1)\"", csvField("=HYPERLINK(1)"))
    }

    @Test
    fun chartScaleRoundsUpToNiceSteps() {
        assertEquals(listOf(2L, 2L, 2L, 5L, 10L, 20L, 50L, 100L, 200L),
            listOf(0L, 1L, 2L, 3L, 7L, 17L, 39L, 96L, 101L).map { niceScaleMax(it) })
    }
}

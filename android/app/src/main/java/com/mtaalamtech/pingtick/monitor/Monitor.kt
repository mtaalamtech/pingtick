package com.mtaalamtech.pingtick.monitor

import com.mtaalamtech.pingtick.data.CheckRecord
import com.mtaalamtech.pingtick.data.CheckType
import com.mtaalamtech.pingtick.data.Database
import com.mtaalamtech.pingtick.data.Settings
import com.mtaalamtech.pingtick.data.Target
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.ConcurrentHashMap

/**
 * Runs every target's checks on its own interval. It runs while something
 * holds it: the app on screen, or the background service.
 */
class Monitor(
    private val db: Database,
    private val settings: Settings,
    private val alerts: Alerts,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val checksInFlight = ConcurrentHashMap.newKeySet<String>()
    private val limit = Semaphore(16)
    private var loop: Job? = null
    private var holders = 0

    private val _targets = MutableStateFlow<List<Target>>(emptyList())
    val targets: StateFlow<List<Target>> = _targets.asStateFlow()

    init {
        scope.launch { reload() }
    }

    @Synchronized
    fun acquire() {
        holders++
        if (loop?.isActive != true) loop = scope.launch { run() }
    }

    @Synchronized
    fun release() {
        holders = (holders - 1).coerceAtLeast(0)
        if (holders == 0) {
            loop?.cancel()
            loop = null
        }
    }

    fun reload() {
        _targets.value = db.targets()
    }

    fun add(name: String, host: String, type: CheckType, interval: Int, tag: String) = scope.launch {
        db.addTarget(name, host, type, interval, tag)
        reload()
    }

    fun edit(id: String, name: String, host: String, type: CheckType, interval: Int, tag: String) = scope.launch {
        db.editTarget(id, name, host, type, interval, tag)
        reload()
    }

    fun delete(id: String) = scope.launch {
        db.deleteTarget(id)
        alerts.cancelFor(id)
        reload()
    }

    /** Checks one target now, for the "check now" action. */
    fun checkNow(id: String) = scope.launch {
        val target = _targets.value.firstOrNull { it.id == id } ?: return@launch
        if (!checksInFlight.add(id)) return@launch
        try {
            check(target)
        } finally {
            checksInFlight.remove(id)
        }
    }

    private suspend fun run() {
        var lastCleanup = 0L
        while (scope.isActive) {
            val now = System.currentTimeMillis()
            for (target in _targets.value) {
                val due = target.lastCheck + target.intervalSeconds * 1000L <= now
                if (due && checksInFlight.add(target.id)) {
                    scope.launch {
                        try {
                            limit.withPermit { check(target) }
                        } finally {
                            checksInFlight.remove(target.id)
                        }
                    }
                }
            }
            if (now - lastCleanup > 3_600_000) {
                lastCleanup = now
                db.deleteHistoryBefore(now - settings.historyDays * 86_400_000L)
            }
            delay(1000)
        }
    }

    private fun check(target: Target) {
        val outcome = runCheck(target)
        val now = System.currentTimeMillis()
        // Re-read so a concurrent edit or the last check's counters aren't lost.
        val current = db.target(target.id) ?: return
        if (current.host != target.host || current.type != target.type) return
        val (updated, events) = applyOutcome(current, outcome, settings.failureThreshold, now)
        db.recordCheck(
            updated,
            CheckRecord(now, updated.status, outcome.latency, outcome.replyIp, outcome.ttl),
        )
        _targets.value = _targets.value.map { if (it.id == updated.id) updated else it }
        if (settings.alertsEnabled) events.forEach { alerts.send(updated, it) }
    }
}

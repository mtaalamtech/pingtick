package com.mtaalamtech.pingtick.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.util.UUID

/** Targets and their check history, in plain SQLite to keep the app small. */
class Database(context: Context) : SQLiteOpenHelper(context, "pingtick.db", null, 1) {

    override fun onConfigure(db: SQLiteDatabase) {
        db.enableWriteAheadLogging()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE targets (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                host TEXT NOT NULL,
                type TEXT NOT NULL,
                interval_seconds INTEGER NOT NULL,
                tag TEXT NOT NULL DEFAULT '',
                status TEXT NOT NULL DEFAULT 'unknown',
                latency INTEGER NOT NULL DEFAULT 0,
                min_latency INTEGER NOT NULL DEFAULT 0,
                max_latency INTEGER NOT NULL DEFAULT 0,
                total_sent INTEGER NOT NULL DEFAULT 0,
                failed_count INTEGER NOT NULL DEFAULT 0,
                succeed_count INTEGER NOT NULL DEFAULT 0,
                last_check INTEGER NOT NULL DEFAULT 0,
                reply_ip TEXT NOT NULL DEFAULT '',
                ttl INTEGER NOT NULL DEFAULT 0,
                consecutive_failures INTEGER NOT NULL DEFAULT 0,
                alerted INTEGER NOT NULL DEFAULT 0,
                cert_warned_days INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE history (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                target_id TEXT NOT NULL REFERENCES targets(id) ON DELETE CASCADE,
                timestamp INTEGER NOT NULL,
                status TEXT NOT NULL,
                latency INTEGER NOT NULL,
                reply_ip TEXT NOT NULL,
                ttl INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX history_target_time ON history(target_id, timestamp)")
    }

    override fun onOpen(db: SQLiteDatabase) {
        super.onOpen(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun targets(): List<Target> =
        readableDatabase.rawQuery("SELECT * FROM targets ORDER BY created_at", null).use { c ->
            buildList { while (c.moveToNext()) add(c.toTarget()) }
        }

    fun target(id: String): Target? =
        readableDatabase.rawQuery("SELECT * FROM targets WHERE id = ?", arrayOf(id)).use { c ->
            if (c.moveToFirst()) c.toTarget() else null
        }

    fun addTarget(name: String, host: String, type: CheckType, intervalSeconds: Int, tag: String): Target {
        val target = Target(
            id = UUID.randomUUID().toString(),
            name = name, host = host, type = type,
            intervalSeconds = intervalSeconds, tag = tag,
            createdAt = System.currentTimeMillis(),
        )
        writableDatabase.insertOrThrow("targets", null, target.toValues())
        return target
    }

    /**
     * Saves edited settings. Changing the host or check type starts the
     * statistics again, because the old numbers describe something else.
     */
    fun editTarget(id: String, name: String, host: String, type: CheckType, intervalSeconds: Int, tag: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val old = target(id) ?: return
            val reset = old.host != host || old.type != type
            val updated = if (reset) {
                Target(id = id, name = name, host = host, type = type, intervalSeconds = intervalSeconds, tag = tag, createdAt = old.createdAt)
            } else {
                old.copy(name = name, intervalSeconds = intervalSeconds, tag = tag)
            }
            db.update("targets", updated.toValues(), "id = ?", arrayOf(id))
            if (reset) db.delete("history", "target_id = ?", arrayOf(id))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun deleteTarget(id: String) {
        writableDatabase.delete("targets", "id = ?", arrayOf(id))
    }

    /** Stores a finished check and the target's new state together. */
    fun recordCheck(updated: Target, record: CheckRecord) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            // The target may have been deleted or edited while the check ran.
            val rows = db.update(
                "targets", updated.toStatsValues(), "id = ? AND host = ? AND type = ?",
                arrayOf(updated.id, updated.host, updated.type.key),
            )
            if (rows > 0) {
                db.insert("history", null, ContentValues().apply {
                    put("target_id", updated.id)
                    put("timestamp", record.timestamp)
                    put("status", record.status.key)
                    put("latency", record.latency)
                    put("reply_ip", record.replyIp)
                    put("ttl", record.ttl)
                })
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** The most recent checks, oldest first. */
    fun history(targetId: String, limit: Int = 500): List<CheckRecord> =
        readableDatabase.rawQuery(
            "SELECT timestamp, status, latency, reply_ip, ttl FROM history WHERE target_id = ? ORDER BY timestamp DESC LIMIT ?",
            arrayOf(targetId, limit.toString()),
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(CheckRecord(c.getLong(0), Status.fromKey(c.getString(1)), c.getLong(2), c.getString(3), c.getInt(4)))
                }
            }.asReversed()
        }

    fun deleteHistoryBefore(timestamp: Long) {
        writableDatabase.delete("history", "timestamp < ?", arrayOf(timestamp.toString()))
    }

    private fun Target.toValues() = toStatsValues().apply {
        put("id", id)
        put("name", name)
        put("host", host)
        put("type", type.key)
        put("interval_seconds", intervalSeconds)
        put("tag", tag)
        put("created_at", createdAt)
    }

    private fun Target.toStatsValues() = ContentValues().apply {
        put("status", status.key)
        put("latency", latency)
        put("min_latency", minLatency)
        put("max_latency", maxLatency)
        put("total_sent", totalSent)
        put("failed_count", failedCount)
        put("succeed_count", succeedCount)
        put("last_check", lastCheck)
        put("reply_ip", replyIp)
        put("ttl", ttl)
        put("consecutive_failures", consecutiveFailures)
        put("alerted", if (alerted) 1 else 0)
        put("cert_warned_days", certWarnedDays)
    }

    private fun Cursor.toTarget(): Target {
        fun str(name: String) = getString(getColumnIndexOrThrow(name))
        fun long(name: String) = getLong(getColumnIndexOrThrow(name))
        fun int(name: String) = getInt(getColumnIndexOrThrow(name))
        return Target(
            id = str("id"), name = str("name"), host = str("host"),
            type = CheckType.fromKey(str("type")),
            intervalSeconds = int("interval_seconds"), tag = str("tag"),
            status = Status.fromKey(str("status")),
            latency = long("latency"), minLatency = long("min_latency"), maxLatency = long("max_latency"),
            totalSent = long("total_sent"), failedCount = long("failed_count"), succeedCount = long("succeed_count"),
            lastCheck = long("last_check"), replyIp = str("reply_ip"), ttl = int("ttl"),
            consecutiveFailures = int("consecutive_failures"), alerted = int("alerted") != 0,
            certWarnedDays = int("cert_warned_days"), createdAt = long("created_at"),
        )
    }
}

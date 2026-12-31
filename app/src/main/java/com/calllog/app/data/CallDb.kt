package com.calllog.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * The app's own copy of the call history. Rows are append-only: triggers reject every
 * update and delete, so a mistake elsewhere in the code can't change the log.
 */
class CallDb(context: Context) : SQLiteOpenHelper(context, "calls.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE calls (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                started_at INTEGER NOT NULL,
                type INTEGER NOT NULL,
                number TEXT NOT NULL,
                own_number TEXT NOT NULL,
                name TEXT,
                duration_seconds INTEGER NOT NULL,
                UNIQUE (started_at, number, type) ON CONFLICT IGNORE
            )
            """,
        )
        for (action in listOf("UPDATE", "DELETE")) {
            db.execSQL(
                "CREATE TRIGGER calls_no_$action BEFORE $action ON calls " +
                    "BEGIN SELECT RAISE(ABORT, 'the call log is append-only'); END",
            )
        }
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun contains(call: CallEntry): Boolean = readableDatabase.rawQuery(
        "SELECT 1 FROM calls WHERE started_at = ? AND number = ? AND type = ?",
        arrayOf(call.startedAt.toString(), call.number, call.type.toString()),
    ).use { it.moveToFirst() }

    /** Adds the calls that aren't stored yet, and returns how many were new. */
    fun insertAll(calls: List<CallEntry>): Int {
        val db = writableDatabase
        var added = 0
        db.beginTransaction()
        try {
            for (call in calls) {
                val values = ContentValues().apply {
                    put("started_at", call.startedAt)
                    put("type", call.type)
                    put("number", call.number)
                    put("own_number", call.ownNumber)
                    put("name", call.name)
                    put("duration_seconds", call.durationSeconds)
                }
                if (db.insertWithOnConflict("calls", null, values, SQLiteDatabase.CONFLICT_IGNORE) != -1L) added++
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return added
    }

    /** A page of calls under [filter] and [sort], skipping [offset] rows. */
    fun page(filter: CallFilter, sort: CallSort, offset: Int, limit: Int): List<CallEntry> {
        val where = filter.where?.let { "WHERE $it" } ?: ""
        return readableDatabase.rawQuery(
            "SELECT id, started_at, type, number, own_number, name, duration_seconds " +
                "FROM calls $where ORDER BY ${sort.orderBy} LIMIT $limit OFFSET $offset",
            null,
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        CallEntry(
                            id = c.getLong(0),
                            startedAt = c.getLong(1),
                            type = c.getInt(2),
                            number = c.getString(3),
                            ownNumber = c.getString(4),
                            name = c.getString(5),
                            durationSeconds = c.getLong(6),
                        ),
                    )
                }
            }
        }
    }

    /** How many calls match [filter]. */
    fun count(filter: CallFilter): Int = readableDatabase.rawQuery(
        "SELECT COUNT(*) FROM calls" + (filter.where?.let { " WHERE $it" } ?: ""),
        null,
    ).use { if (it.moveToFirst()) it.getInt(0) else 0 }

    /** Oldest first, for calls started in [start, endExclusive). */
    fun between(start: Long, endExclusive: Long): List<CallEntry> = readableDatabase.rawQuery(
        "SELECT id, started_at, type, number, own_number, name, duration_seconds " +
            "FROM calls WHERE started_at >= ? AND started_at < ? ORDER BY started_at ASC, id ASC",
        arrayOf(start.toString(), endExclusive.toString()),
    ).use { c ->
        buildList {
            while (c.moveToNext()) {
                add(
                    CallEntry(
                        id = c.getLong(0),
                        startedAt = c.getLong(1),
                        type = c.getInt(2),
                        number = c.getString(3),
                        ownNumber = c.getString(4),
                        name = c.getString(5),
                        durationSeconds = c.getLong(6),
                    ),
                )
            }
        }
    }
}

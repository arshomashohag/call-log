package com.calllog.app.data

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd")
private val TIME = DateTimeFormatter.ofPattern("HH:mm:ss")

private val CallEntry.directionLabel
    get() = when (direction) {
        Direction.INCOMING -> "Incoming"
        Direction.OUTGOING -> "Outgoing"
        Direction.MISSED -> "Missed"
    }

/** A spreadsheet-ready CSV of [calls], one row each, with a header. Times are in [zone]. */
fun buildCsv(calls: List<CallEntry>, zone: ZoneId): String {
    val rows = StringBuilder()
    rows.append("Date,Time,Direction,Name,Number,From,To,Duration (seconds)\r\n")
    for (call in calls) {
        val at = Instant.ofEpochMilli(call.startedAt).atZone(zone)
        val fields = listOf(
            at.format(DATE),
            at.format(TIME),
            call.directionLabel,
            call.name.orEmpty(),
            call.number.ifEmpty { "Private number" },
            call.from,
            call.to,
            call.durationSeconds.toString(),
        )
        rows.append(fields.joinToString(",", transform = ::escape)).append("\r\n")
    }
    return rows.toString()
}

/** Quotes a field when it holds a comma, quote or line break, as CSV requires. */
private fun escape(field: String): String =
    if (field.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
        "\"" + field.replace("\"", "\"\"") + "\""
    } else {
        field
    }

package com.calllog.app.ui

import android.provider.CallLog.Calls
import com.calllog.app.data.CallEntry
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

fun CallEntry.day(zone: ZoneId): LocalDate = Instant.ofEpochMilli(startedAt).atZone(zone).toLocalDate()

fun dayLabel(day: LocalDate, today: LocalDate, locale: Locale): String = when (day) {
    today -> "Today"
    today.minusDays(1) -> "Yesterday"
    else -> day.format(DateTimeFormatter.ofPattern(if (day.year == today.year) "EEEE d MMMM" else "EEEE d MMMM yyyy", locale))
}

fun durationLabel(seconds: Long): String {
    val h = seconds / 3600
    val m = seconds / 60 % 60
    val s = seconds % 60
    return when {
        h > 0 -> "${h}h ${m}m ${s}s"
        m > 0 -> "${m}m ${s}s"
        else -> "${s}s"
    }
}

/** A compact talk-time label, e.g. "14h 20m", "52m" or "40s". */
fun talkLabel(seconds: Long): String {
    val h = seconds / 3600
    val m = seconds % 3600 / 60
    return when {
        h > 0 -> "${h}h ${m}m"
        m > 0 -> "${m}m"
        else -> "${seconds}s"
    }
}

/** The duration, or what happened when nobody talked. */
val CallEntry.outcome: String
    get() = when (type) {
        Calls.MISSED_TYPE -> "Missed"
        Calls.REJECTED_TYPE -> "Declined"
        Calls.BLOCKED_TYPE -> "Blocked"
        Calls.VOICEMAIL_TYPE -> "Voicemail"
        Calls.OUTGOING_TYPE -> if (durationSeconds == 0L) "No answer" else durationLabel(durationSeconds)
        Calls.INCOMING_TYPE, Calls.ANSWERED_EXTERNALLY_TYPE -> durationLabel(durationSeconds)
        else -> "Missed"
    }

val CallEntry.kind: String
    get() = when (type) {
        Calls.OUTGOING_TYPE -> if (durationSeconds == 0L) "Outgoing call, not answered" else "Outgoing call"
        Calls.INCOMING_TYPE -> "Incoming call"
        Calls.ANSWERED_EXTERNALLY_TYPE -> "Incoming call, answered on another device"
        Calls.REJECTED_TYPE -> "Declined call"
        Calls.BLOCKED_TYPE -> "Blocked call"
        Calls.VOICEMAIL_TYPE -> "Voicemail"
        else -> "Missed call"
    }

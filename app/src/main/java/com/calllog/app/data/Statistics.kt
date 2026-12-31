package com.calllog.app.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class NumberStat(val label: String, val known: Boolean, val calls: Int, val talkSeconds: Long)
data class DayBar(val date: LocalDate, val count: Int)
data class Bucket(val label: String, val count: Int)

/** Everything the statistics screen shows for one date range. */
data class Stats(
    val totalCalls: Int,
    val totalTalkSeconds: Long,
    val answeredCalls: Int,
    val incoming: Int,
    val outgoing: Int,
    val missed: Int,
    val perDay: List<DayBar>,
    val perHour: List<Int>,
    val mostCalled: List<NumberStat>,
    val mostTalked: List<NumberStat>,
    val unknownNumbers: Int,
    val unknownCalls: Int,
    val unknownTop: List<NumberStat>,
    val buckets: List<Bucket>,
) {
    val isEmpty get() = totalCalls == 0
    val missedRate get() = if (totalCalls == 0) 0.0 else missed.toDouble() / totalCalls
    val avgAnsweredSeconds get() = if (answeredCalls == 0) 0L else totalTalkSeconds / answeredCalls
}

private val BUCKETS = listOf(
    "Under 1 min" to 0L..59L,
    "1–5 min" to 60L..299L,
    "5–15 min" to 300L..899L,
    "Over 15 min" to 900L..Long.MAX_VALUE,
)

/** Computes the statistics for [calls] over the inclusive day range [from]..[to]. */
fun statisticsOf(
    calls: List<CallEntry>,
    zone: ZoneId,
    from: LocalDate,
    to: LocalDate,
    topN: Int = 5,
): Stats {
    val answered = calls.filter { it.durationSeconds > 0 }

    val perHour = IntArray(24)
    val byDay = HashMap<LocalDate, Int>()
    for (call in calls) {
        val at = Instant.ofEpochMilli(call.startedAt).atZone(zone)
        perHour[at.hour]++
        val day = at.toLocalDate()
        byDay[day] = (byDay[day] ?: 0) + 1
    }
    // One bar per day across the range, so quiet days still show as gaps, capped for long ranges.
    val days = generateSequence(from) { if (it < to) it.plusDays(1) else null }.toList()
    val perDay = if (days.size <= MAX_BARS) {
        days.map { DayBar(it, byDay[it] ?: 0) }
    } else {
        val size = (days.size + MAX_BARS - 1) / MAX_BARS
        days.chunked(size).map { chunk -> DayBar(chunk.first(), chunk.sumOf { byDay[it] ?: 0 }) }
    }

    data class Agg(var label: String, var known: Boolean, var calls: Int, var talk: Long)
    val byParty = LinkedHashMap<String, Agg>()
    for (call in calls) {
        val agg = byParty.getOrPut(call.number) { Agg(call.otherParty, false, 0, 0) }
        agg.calls++
        agg.talk += call.durationSeconds
        if (call.isKnown) {
            agg.known = true
            agg.label = call.name!!
        }
    }
    val parties = byParty.values.map { NumberStat(it.label, it.known, it.calls, it.talk) }
    val unknown = parties.filterNot { it.known }

    return Stats(
        totalCalls = calls.size,
        totalTalkSeconds = answered.sumOf { it.durationSeconds },
        answeredCalls = answered.size,
        incoming = calls.count { it.direction == Direction.INCOMING },
        outgoing = calls.count { it.direction == Direction.OUTGOING },
        missed = calls.count { it.direction == Direction.MISSED },
        perDay = perDay,
        perHour = perHour.toList(),
        mostCalled = parties.sortedByDescending { it.calls }.take(topN),
        mostTalked = parties.filter { it.talkSeconds > 0 }.sortedByDescending { it.talkSeconds }.take(topN),
        unknownNumbers = unknown.size,
        unknownCalls = unknown.sumOf { it.calls },
        unknownTop = unknown.sortedByDescending { it.calls }.take(4),
        buckets = BUCKETS.map { (label, range) -> Bucket(label, answered.count { it.durationSeconds in range }) },
    )
}

private const val MAX_BARS = 45

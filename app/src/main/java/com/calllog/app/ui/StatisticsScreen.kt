package com.calllog.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import com.calllog.app.data.Bucket
import com.calllog.app.data.NumberStat
import com.calllog.app.data.Stats
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private enum class Preset(val label: String) { WEEK("7 days"), MONTH("30 days"), THIS_MONTH("This month"), CUSTOM("Custom") }

private data class Range(val from: LocalDate, val to: LocalDate)

private fun Preset.range(today: LocalDate, custom: Range): Range = when (this) {
    Preset.WEEK -> Range(today.minusDays(6), today)
    Preset.MONTH -> Range(today.minusDays(29), today)
    Preset.THIS_MONTH -> Range(today.withDayOfMonth(1), today)
    Preset.CUSTOM -> custom
}

@Composable
fun StatisticsScreen(load: suspend (LocalDate, LocalDate) -> Stats, onBack: () -> Unit) {
    val today = remember { LocalDate.now() }
    var preset by remember { mutableStateOf(Preset.THIS_MONTH) }
    var custom by remember { mutableStateOf(Range(today.minusDays(29), today)) }
    val range = preset.range(today, custom)
    val valid = !range.from.isAfter(range.to)

    Column(Modifier.fillMaxSize()) {
        TopBar("Statistics", onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            StatCard {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Calendar, null, Modifier.size(20.dp), tint = Palette.Muted)
                    Text(rangeText(range.from, range.to), fontSize = 16.sp, fontWeight = FontWeight.Medium)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (value in Preset.entries) {
                        Pill(value.label, value == preset) { preset = value }
                    }
                }
                if (preset == Preset.CUSTOM) {
                    DatePickerField("Start date", custom.from) { custom = custom.copy(from = it) }
                    DatePickerField("End date", custom.to) { custom = custom.copy(to = it) }
                    if (!valid) {
                        Text("The start date is after the end date.", color = Palette.Missed, fontSize = 14.sp, lineHeight = 20.sp)
                    }
                }
            }

            if (!valid) return@Column
            val stats by produceState<Stats?>(null, range) { value = load(range.from, range.to) }
            when (val s = stats) {
                null -> Body("Loading…", Modifier.padding(8.dp))
                else -> if (s.isEmpty) {
                    StatCard { Body("No calls in this range.") }
                } else {
                    StatsBody(s)
                }
            }
        }
    }
}

@Composable
private fun StatsBody(s: Stats) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Tile(Modifier.weight(1f), s.totalCalls.toString(), "Total calls")
        Tile(Modifier.weight(1f), talkLabel(s.totalTalkSeconds), "Total talk time")
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Tile(Modifier.weight(1f), s.missed.toString(), "Missed · ${(s.missedRate * 100).toInt()}%", Palette.Missed)
        Tile(Modifier.weight(1f), durationLabel(s.avgAnsweredSeconds), "Average length")
    }

    StatCard {
        CardTitle("Calls by type")
        Donut(s)
        Legend(Palette.Accent, "Incoming", s.incoming, s.totalCalls)
        Legend(Palette.Outgoing, "Outgoing", s.outgoing, s.totalCalls)
        Legend(Palette.Missed, "Missed", s.missed, s.totalCalls)
    }

    StatCard {
        CardTitle("Calls per day")
        val labels = s.perDay.let { listOf(it.first().date, it[it.size / 2].date, it.last().date) }
            .map { it.format(DateTimeFormatter.ofPattern("d MMM")) }
        VBars(s.perDay.map { it.count }, labels)
    }

    StatCard {
        CardTitle("Busiest hours")
        VBars(s.perHour, listOf("12a", "6a", "12p", "6p", "11p"))
    }

    StatCard {
        CardTitle("Most-called numbers", "By number of calls")
        HBars(s.mostCalled, labelWidth = 132) { it.calls.toString() }
    }

    StatCard {
        CardTitle("Most-talked numbers", "By total talk time")
        HBars(s.mostTalked, labelWidth = 128, weight = { it.talkSeconds }) { talkLabel(it.talkSeconds) }
    }

    StatCard {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(Palette.AccentTint), contentAlignment = Alignment.Center) {
                Icon(Icons.Unknown, null, Modifier.size(22.dp), tint = Palette.Accent)
            }
            Column {
                Text("${s.unknownNumbers} ${if (s.unknownNumbers == 1) "number" else "numbers"}", fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.Medium)
                Small("not in your contacts · ${s.unknownCalls} calls")
            }
        }
        s.unknownTop.forEachIndexed { i, u ->
            if (i > 0) HorizontalDivider(color = Palette.Line)
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(u.label, fontSize = 14.sp, color = Palette.Ink)
                Small("${u.calls} ${if (u.calls == 1) "call" else "calls"}")
            }
        }
    }

    StatCard {
        CardTitle("Call length")
        HBars(s.buckets.map { NumberStat(it.label, true, it.count, 0) }, labelWidth = 100) { it.calls.toString() }
    }
}

@Composable
private fun StatCard(content: @Composable () -> Unit) = Column(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White)
        .border(1.dp, Palette.CardBorder, RoundedCornerShape(16.dp)).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    content = { content() },
)

@Composable
private fun Tile(modifier: Modifier, value: String, label: String, ink: Color = Palette.Ink) = Column(
    modifier.clip(RoundedCornerShape(16.dp)).background(Color.White)
        .border(1.dp, Palette.CardBorder, RoundedCornerShape(16.dp)).padding(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(2.dp),
) {
    Text(value, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Medium, color = ink, maxLines = 1)
    Small(label)
}

@Composable
private fun CardTitle(title: String, sub: String? = null) = Column {
    Text(title, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium)
    if (sub != null) Small(sub)
}

@Composable
private fun Pill(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    val base = Modifier.clip(shape).heightIn(min = 36.dp)
    val styled = if (selected) base.background(Palette.Accent) else base.background(Color.White).border(1.dp, Palette.Line, shape)
    Box(styled.clickable(onClick = onClick).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
        Text(label, color = if (selected) Color.White else Palette.Muted, fontSize = 14.sp, fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal, maxLines = 1)
    }
}

@Composable
private fun Donut(s: Stats) {
    val segments = listOf(s.incoming to Palette.Accent, s.outgoing to Palette.Outgoing, s.missed to Palette.Missed)
    val total = s.totalCalls.coerceAtLeast(1)
    Box(Modifier.fillMaxWidth().padding(top = 4.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(156.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val w = 26.dp.toPx()
                val d = size.minDimension - w
                val topLeft = Offset((size.width - d) / 2, (size.height - d) / 2)
                var start = -90f
                for ((count, color) in segments) {
                    if (count == 0) continue
                    val sweep = count.toFloat() / total * 360f
                    drawArc(color, start, sweep, false, topLeft, Size(d, d), style = Stroke(w))
                    start += sweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(s.totalCalls.toString(), fontSize = 28.sp, lineHeight = 30.sp, fontWeight = FontWeight.Medium)
                Small("calls")
            }
        }
    }
}

@Composable
private fun Legend(color: Color, label: String, count: Int, total: Int) = Row(
    Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(color))
    Text(label, Modifier.weight(1f), fontSize = 14.sp, color = Palette.Ink)
    Text(count.toString(), fontSize = 14.sp, fontWeight = FontWeight.Medium)
    Text(
        "${if (total == 0) 0 else count * 100 / total}%",
        Modifier.width(42.dp),
        color = Palette.Muted,
        fontSize = 13.sp,
        textAlign = androidx.compose.ui.text.style.TextAlign.End,
    )
}

@Composable
private fun VBars(values: List<Int>, labels: List<String>) {
    val max = (values.maxOrNull() ?: 0).coerceAtLeast(1)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth().height(130.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            for (v in values) {
                val frac = if (v == 0) 0f else (v.toFloat() / max).coerceAtLeast(0.03f)
                Box(
                    Modifier.weight(1f).fillMaxHeight(frac)
                        .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)).background(Palette.Accent),
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            for (l in labels) Small(l)
        }
    }
}

@Composable
private fun HBars(
    items: List<NumberStat>,
    labelWidth: Int,
    weight: (NumberStat) -> Long = { it.calls.toLong() },
    value: (NumberStat) -> String,
) {
    val max = (items.maxOfOrNull { weight(it) } ?: 0).coerceAtLeast(1)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        for (item in items) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    item.label,
                    Modifier.width(labelWidth.dp),
                    fontSize = 13.sp,
                    color = if (item.known) Palette.Ink else Palette.Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(Modifier.weight(1f).height(18.dp).clip(RoundedCornerShape(9.dp)).background(Palette.AccentTint)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth((weight(item).toFloat() / max).coerceIn(0.03f, 1f)).clip(RoundedCornerShape(9.dp)).background(Palette.Accent))
                }
                Text(value(item), Modifier.widthIn(min = 30.dp), fontSize = 13.sp, fontWeight = FontWeight.Medium, textAlign = androidx.compose.ui.text.style.TextAlign.End)
            }
        }
    }
}

private fun rangeText(from: LocalDate, to: LocalDate): String {
    val full = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
    return if (from == to) from.format(full) else "${from.format(DateTimeFormatter.ofPattern("d MMM"))} – ${to.format(full)}"
}

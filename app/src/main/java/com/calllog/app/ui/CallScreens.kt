package com.calllog.app.ui

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.calllog.app.data.CallEntry
import com.calllog.app.data.CallFilter
import com.calllog.app.data.CallSort
import com.calllog.app.data.Direction
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Date

@Composable
fun HomeScreen(
    calls: List<CallEntry>,
    endReached: Boolean,
    filter: CallFilter,
    sort: CallSort,
    filteredCount: Int,
    onFilter: (CallFilter) -> Unit,
    onSort: (CallSort) -> Unit,
    listState: LazyListState,
    onLoadMore: () -> Unit,
    onOpen: (CallEntry) -> Unit,
    onSettings: () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val grouped = sort.grouped
    val days = remember(calls, grouped) { if (grouped) calls.groupBy { it.day(zone) } else emptyMap() }

    val nearEnd by remember(listState) {
        derivedStateOf {
            val info = listState.layoutInfo
            (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - 5
        }
    }
    LaunchedEffect(nearEnd, calls.size, endReached) {
        if (nearEnd && !endReached && calls.isNotEmpty()) onLoadMore()
    }

    // The list keeps its place when rows are added above. At the top, show the new rows instead.
    remember(calls) {
        Snapshot.withoutReadObservation {
            if (listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0) {
                listState.requestScrollToItem(0)
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Title("Call log")
            IconButton(onSettings) { Icon(Icons.Settings, "Settings") }
        }
        CallLogToolbar(filter, sort, filteredCount, onFilter, onSort)
        LazyColumn(Modifier.fillMaxSize(), listState) {
            if (grouped) {
                days.forEach { (day, dayCalls) ->
                    stickyHeader(key = day.toString()) {
                        SectionLabel(
                            dayLabel(day, today, locale),
                            Modifier.fillMaxWidth().background(Palette.Background)
                                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 8.dp),
                        )
                    }
                    items(dayCalls, key = { it.id }) { CallRow(it, showDate = false) { onOpen(it) } }
                }
            } else {
                items(calls, key = { it.id }) { CallRow(it, showDate = true) { onOpen(it) } }
            }
            item(key = "end") {
                Small(
                    when {
                        !endReached -> "Loading calls…"
                        calls.isNotEmpty() -> if (grouped) "No older calls" else "That’s every call"
                        filter != CallFilter.ALL -> "No ${filter.label.lowercase(locale)} calls in your log."
                        else -> "No calls yet. New calls will show up here."
                    },
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 28.dp),
                    TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun CallLogToolbar(
    filter: CallFilter,
    sort: CallSort,
    count: Int,
    onFilter: (CallFilter) -> Unit,
    onSort: (CallSort) -> Unit,
) = Column {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (value in CallFilter.entries) {
            FilterChip(value.label, value == filter) { onFilter(value) }
        }
    }
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 20.dp, top = 8.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SortMenu(sort, onSort)
        Text(
            "$count ${if (count == 1) "call" else "calls"}",
            color = Palette.Muted, fontSize = 13.sp, lineHeight = 20.sp,
        )
    }
    HorizontalDivider(color = Palette.Line)
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(17.dp)
    val base = Modifier.clip(shape).heightIn(min = 34.dp)
    val styled = if (selected) base.background(Palette.Accent) else base.background(Color.White).border(1.dp, Palette.Line, shape)
    Box(
        styled.clickable(onClick = onClick).semantics { contentDescription = "Filter: $label" }.padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (selected) Color.White else Palette.Muted,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            maxLines = 1,
        )
    }
}

@Composable
private fun SortMenu(sort: CallSort, onSort: (CallSort) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.clip(RoundedCornerShape(8.dp)).clickable { open = true }.padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Sort: ", color = Palette.Muted, fontSize = 14.sp)
            Text(sort.label, color = Palette.Ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Icon(Icons.ChevronDown, null, Modifier.size(18.dp), tint = Palette.Muted)
        }
        DropdownMenu(open, onDismissRequest = { open = false }) {
            for (value in CallSort.entries) {
                DropdownMenuItem(
                    text = { Text(value.label) },
                    onClick = { onSort(value); open = false },
                    trailingIcon = if (value == sort) {
                        { Icon(Icons.Check, null, Modifier.size(18.dp), tint = Palette.Accent) }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

@Composable
private fun CallRow(call: CallEntry, showDate: Boolean, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 68.dp).padding(horizontal = 20.dp, vertical = 10.dp),
    horizontalArrangement = Arrangement.spacedBy(14.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    CallBadge(call, 40.dp, call.kind)
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            call.title, fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Text(
            "${call.from} → ${call.to}",
            Modifier.semantics { contentDescription = "From ${call.from} to ${call.to}" },
            color = Palette.Muted, fontSize = 13.sp, lineHeight = 20.sp,
        )
    }
    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (showDate) {
            Text(shortDate(call), color = Palette.Muted, fontSize = 11.sp, lineHeight = 16.sp)
        }
        Text(timeOf(call), color = Palette.Muted, fontSize = 13.sp, lineHeight = 20.sp)
        Text(
            call.outcome, fontSize = 13.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium,
            color = if (call.direction == Direction.MISSED) Palette.Missed else Palette.Ink,
        )
    }
}

@Composable
private fun shortDate(call: CallEntry): String {
    val locale = LocalConfiguration.current.locales[0]
    return call.day(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM", locale))
}

@Composable
private fun CallBadge(call: CallEntry, size: Dp, description: String?) = when (call.direction) {
    Direction.INCOMING -> Badge(Icons.Incoming, Palette.AccentTint, Palette.Accent, size, description)
    Direction.OUTGOING -> Badge(Icons.Outgoing, Palette.OutgoingTint, Palette.Outgoing, size, description)
    Direction.MISSED -> Badge(Icons.Missed, Palette.MissedTint, Palette.Missed, size, description)
}

/** Follows the phone's 12- or 24-hour setting. */
@Composable
private fun timeOf(call: CallEntry): String = DateFormat.getTimeFormat(LocalContext.current).format(Date(call.startedAt))

@Composable
fun DetailsScreen(call: CallEntry, onBack: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(Modifier.padding(start = 4.dp, top = 8.dp)) { BackButton(onBack) }
        Column(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CallBadge(call, 64.dp, null)
            Text(call.title, fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
            Body(call.kind)
        }
        Column(Modifier.padding(horizontal = 24.dp)) {
            DetailRow("From", call.from)
            DetailRow("To", call.to)
            DetailRow(
                "Date",
                call.day(ZoneId.systemDefault()).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale)),
            )
            DetailRow("Time", timeOf(call))
            DetailRow("Duration", durationLabel(call.durationSeconds))
            HorizontalDivider(color = Palette.Line)
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    HorizontalDivider(color = Palette.Line)
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Body(label)
        Text(
            value, Modifier.weight(1f), fontSize = 16.sp, lineHeight = 24.sp,
            fontWeight = FontWeight.Medium, textAlign = TextAlign.End,
        )
    }
}

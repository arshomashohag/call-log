package com.calllog.app.data

import android.provider.CallLog.Calls

private const val INCOMING = "type IN (${Calls.INCOMING_TYPE}, ${Calls.ANSWERED_EXTERNALLY_TYPE})"

/** Which calls the log shows. */
enum class CallFilter(val label: String, val where: String?) {
    ALL("All", null),
    INCOMING_ONLY("Incoming", INCOMING),
    OUTGOING("Outgoing", "type = ${Calls.OUTGOING_TYPE}"),
    MISSED("Missed", "type NOT IN (${Calls.INCOMING_TYPE}, ${Calls.ANSWERED_EXTERNALLY_TYPE}, ${Calls.OUTGOING_TYPE})"),
}

/** How the log is ordered. [grouped] screens are shown under day headings. */
enum class CallSort(val label: String, val orderBy: String, val grouped: Boolean) {
    NEWEST("Newest first", "started_at DESC, id DESC", true),
    OLDEST("Oldest first", "started_at ASC, id ASC", true),
    LONGEST("Longest first", "duration_seconds DESC, started_at DESC, id DESC", false),
    SHORTEST("Shortest first", "duration_seconds ASC, started_at DESC, id DESC", false),
}

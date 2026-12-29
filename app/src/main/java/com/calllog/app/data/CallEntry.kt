package com.calllog.app.data

import android.provider.CallLog.Calls

enum class Direction { INCOMING, OUTGOING, MISSED }

/** One logged call. [type] is one of the constants in [Calls]. */
data class CallEntry(
    val id: Long = 0,
    val startedAt: Long,
    val type: Int,
    /** Empty when the caller hid their number. */
    val number: String,
    /** The user's own number, or a label such as "SIM 1" when Android doesn't know it. */
    val ownNumber: String,
    val name: String?,
    val durationSeconds: Long,
) {
    private val otherNumber get() = number.ifEmpty { "Private number" }

    val title get() = name ?: otherNumber

    val direction
        get() = when (type) {
            Calls.OUTGOING_TYPE -> Direction.OUTGOING
            Calls.INCOMING_TYPE, Calls.ANSWERED_EXTERNALLY_TYPE -> Direction.INCOMING
            else -> Direction.MISSED
        }

    val from get() = if (direction == Direction.OUTGOING) ownNumber else otherNumber
    val to get() = if (direction == Direction.OUTGOING) otherNumber else ownNumber
}

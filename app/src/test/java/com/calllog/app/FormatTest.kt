package com.calllog.app

import android.provider.CallLog.Calls
import com.calllog.app.data.CallEntry
import com.calllog.app.ui.dayLabel
import com.calllog.app.ui.durationLabel
import com.calllog.app.ui.newPasswordProblems
import com.calllog.app.ui.outcome
import java.time.LocalDate
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class FormatTest {
    private fun call(type: Int, seconds: Long = 0, number: String = "111") =
        CallEntry(startedAt = 0, type = type, number = number, ownNumber = "me", name = null, durationSeconds = seconds)

    @Test
    fun days() {
        val today = LocalDate.of(2027, 1, 1)
        assertEquals("Today", dayLabel(today, today, Locale.UK))
        assertEquals("Yesterday", dayLabel(LocalDate.of(2026, 12, 31), today, Locale.UK))
        assertEquals("Wednesday 30 December 2026", dayLabel(LocalDate.of(2026, 12, 30), today, Locale.UK))
        assertEquals("Friday 1 January", dayLabel(today, LocalDate.of(2027, 3, 1), Locale.UK))
    }

    @Test
    fun durations() {
        assertEquals("0s", durationLabel(0))
        assertEquals("1m 0s", durationLabel(60))
        assertEquals("1h 0m 5s", durationLabel(3605))
    }

    @Test
    fun fromAndToFollowTheDirection() {
        call(Calls.INCOMING_TYPE).run { assertEquals("111" to "me", from to to) }
        call(Calls.MISSED_TYPE).run { assertEquals("111" to "me", from to to) }
        call(Calls.OUTGOING_TYPE).run { assertEquals("me" to "111", from to to) }
        assertEquals("Private number", call(Calls.INCOMING_TYPE, number = "").title)
    }

    @Test
    fun outcomes() {
        assertEquals("No answer", call(Calls.OUTGOING_TYPE).outcome)
        assertEquals("5s", call(Calls.OUTGOING_TYPE, 5).outcome)
        assertEquals("Missed", call(Calls.MISSED_TYPE).outcome)
        assertEquals("Declined", call(Calls.REJECTED_TYPE).outcome)
    }

    @Test
    fun newPasswords() {
        assertEquals(listOf("Use at least 6 characters.", null), newPasswordProblems("12345", ""))
        assertEquals(listOf(null, "The passwords don’t match."), newPasswordProblems("123456", "123457"))
        assertEquals(listOf(null, null), newPasswordProblems("123456", "123456"))
    }
}

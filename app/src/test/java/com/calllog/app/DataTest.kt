package com.calllog.app

import android.Manifest.permission.READ_PHONE_NUMBERS
import android.Manifest.permission.READ_PHONE_STATE
import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.database.sqlite.SQLiteException
import android.provider.CallLog.Calls
import android.telecom.PhoneAccount
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.test.core.app.ApplicationProvider
import com.calllog.app.data.CallDb
import com.calllog.app.data.CallFilter
import com.calllog.app.data.CallSort
import com.calllog.app.data.CallEntry
import com.calllog.app.data.CallRepository
import com.calllog.app.data.buildCsv
import com.calllog.app.data.statisticsOf
import java.time.ZoneId
import com.calllog.app.data.PasswordStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowSubscriptionManager.SubscriptionInfoBuilder

@RunWith(RobolectricTestRunner::class)
class DataTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    // Pin the install time so tests choose which calls are new, independent of the cutoff.
    private fun repository(installedAt: Long = 0) = CallRepository(app, installedAt)

    private fun row(date: Long, number: String? = "111", type: Int = Calls.INCOMING_TYPE) =
        FakeCallLog.Row(date, type, number, "Maya", 30)

    @Test
    fun syncAddsEachCallOnceAndKeepsCallsClearedFromThePhone() {
        val phone = FakeCallLog.install(app)
        val repository = repository()
        phone.rows += listOf(row(1), row(2))
        repository.sync()
        repository.sync()
        assertEquals(listOf(2L, 1L), repository.page(CallFilter.ALL, CallSort.NEWEST, 0, 20).map { it.startedAt })
        assertEquals(1, repository.version.value)

        phone.rows.clear()
        phone.rows += row(3)
        repository.sync()
        assertEquals(listOf(3L, 2L, 1L), repository.page(CallFilter.ALL, CallSort.NEWEST, 0, 20).map { it.startedAt })
    }

    @Test
    fun ownNumberComesFromTheSimThatWasUsed() {
        shadowOf(app).grantPermissions(READ_PHONE_STATE, READ_PHONE_NUMBERS)
        val telecom = app.getSystemService(TelecomManager::class.java)
        val telephony = app.getSystemService(TelephonyManager::class.java)
        val subscriptions = shadowOf(app.getSystemService(SubscriptionManager::class.java))
        subscriptions.setActiveSubscriptionInfoList(
            listOf(7, 8).mapIndexed { slot, id ->
                SubscriptionInfoBuilder.newBuilder().setId(id).setSimSlotIndex(slot).buildSubscriptionInfo()
            },
        )
        subscriptions.setPhoneNumber(7, "+12025550100")
        listOf("first" to 7, "second" to 8).forEach { (account, id) ->
            val handle = PhoneAccountHandle(ComponentName("com.android.phone", "Telephony"), account)
            telecom.registerPhoneAccount(
                PhoneAccount.builder(handle, account).setCapabilities(PhoneAccount.CAPABILITY_CALL_PROVIDER).build(),
            )
            shadowOf(telecom).enablePhoneAccount(handle, true)
            shadowOf(telephony).setPhoneAccountHandleSubscriptionId(handle, id)
        }
        val phone = FakeCallLog.install(app)
        phone.rows += listOf("first", "second", "removed").mapIndexed { i, account ->
            FakeCallLog.Row(3L - i, Calls.INCOMING_TYPE, "111", null, 1, account)
        }
        val repository = repository()
        repository.sync()
        assertEquals(listOf("+12025550100", "SIM 2", "This phone"), repository.page(CallFilter.ALL, CallSort.NEWEST, 0, 20).map { it.to })
    }

    @Test
    fun hiddenNumbersAreStoredEmpty() {
        val phone = FakeCallLog.install(app)
        phone.rows += listOf(row(1, null), row(2, "-2"))
        val repository = repository()
        repository.sync()
        repository.sync()
        assertEquals(listOf("", ""), repository.page(CallFilter.ALL, CallSort.NEWEST, 0, 20).map { it.number })
    }

    @Test
    fun pagesCoverEveryCallOnceEvenWhenTimesTie() {
        val db = CallDb(app)
        db.insertAll((0 until 45).map { CallEntry(0, it / 3L, Calls.INCOMING_TYPE, "$it", "me", null, 1) })
        val pages = generateSequence(0) { it + 20 }.map { db.page(CallFilter.ALL, CallSort.NEWEST, 0 + it, 20) }
            .takeWhile { it.isNotEmpty() }.toList()
        assertEquals(listOf(20, 20, 5), pages.map { it.size })
        assertEquals(45, pages.flatten().distinctBy { it.id }.size)
        assertEquals(db.page(CallFilter.ALL, CallSort.NEWEST, 0, 100), pages.flatten())
    }

    @Test
    fun storedCallsCannotBeChangedOrDeleted() {
        val db = CallDb(app)
        db.insertAll(listOf(CallEntry(0, 1, Calls.INCOMING_TYPE, "111", "me", null, 1)))
        assertThrows(SQLiteException::class.java) { db.writableDatabase.execSQL("DELETE FROM calls") }
        assertThrows(SQLiteException::class.java) { db.writableDatabase.execSQL("UPDATE calls SET number = '2'") }
        assertEquals(1, db.page(CallFilter.ALL, CallSort.NEWEST, 0, 20).size)
    }

    @Test
    fun syncIgnoresCallsFromBeforeTheAppWasInstalled() {
        val phone = FakeCallLog.install(app)
        phone.rows += listOf(row(100), row(200), row(300))
        val repository = repository(installedAt = 200)
        repository.sync()
        assertEquals(listOf(300L, 200L), repository.page(CallFilter.ALL, CallSort.NEWEST, 0, 20).map { it.startedAt })
    }

    @Test
    fun betweenReturnsOneDayOldestFirst() {
        val db = CallDb(app)
        db.insertAll(listOf(80L, 100L, 150L, 200L).map { CallEntry(0, it, Calls.INCOMING_TYPE, "1", "me", null, 1) })
        assertEquals(listOf(100L, 150L), db.between(100, 200).map { it.startedAt })
    }

    @Test
    fun csvHasAHeaderAndEscapesSpecialCharacters() {
        val calls = listOf(
            CallEntry(0, 0, Calls.OUTGOING_TYPE, "111", "me", "Reed, Daniel", 90),
            CallEntry(0, 0, Calls.INCOMING_TYPE, "", "me", null, 0),
        )
        val lines = buildCsv(calls, ZoneId.of("UTC")).trim().split("\r\n")
        assertEquals("Date,Time,Direction,Name,Number,From,To,Duration (seconds)", lines[0])
        assertEquals("1970-01-01,00:00:00,Outgoing,\"Reed, Daniel\",111,me,111,90", lines[1])
        assertTrue(lines[2].contains("Private number"))
    }

    @Test
    fun filterAndSortSelectAndOrderCalls() {
        val db = CallDb(app)
        db.insertAll(
            listOf(
                CallEntry(0, 10, Calls.INCOMING_TYPE, "a", "me", null, 30),
                CallEntry(0, 20, Calls.OUTGOING_TYPE, "b", "me", null, 600),
                CallEntry(0, 30, Calls.MISSED_TYPE, "c", "me", null, 0),
                CallEntry(0, 40, Calls.INCOMING_TYPE, "d", "me", null, 90),
            ),
        )
        assertEquals(listOf("d", "a"), db.page(CallFilter.INCOMING_ONLY, CallSort.NEWEST, 0, 20).map { it.number })
        assertEquals(listOf("c"), db.page(CallFilter.MISSED, CallSort.NEWEST, 0, 20).map { it.number })
        assertEquals(listOf("b", "d", "a", "c"), db.page(CallFilter.ALL, CallSort.LONGEST, 0, 20).map { it.number })
        assertEquals(listOf("a", "b"), db.page(CallFilter.ALL, CallSort.OLDEST, 0, 2).map { it.number })
        assertEquals(4, db.count(CallFilter.ALL))
        assertEquals(1, db.count(CallFilter.MISSED))
        assertEquals(2, db.count(CallFilter.INCOMING_ONLY))
    }

    @Test
    fun statisticsSummariseTheCalls() {
        val zone = java.time.ZoneId.of("UTC")
        val day = java.time.LocalDate.of(2026, 12, 20)
        fun at(h: Int) = day.atTime(h, 0).atZone(zone).toInstant().toEpochMilli()
        val calls = listOf(
            CallEntry(1, at(9), Calls.INCOMING_TYPE, "111", "me", "Maya", 120),
            CallEntry(2, at(9), Calls.OUTGOING_TYPE, "111", "me", "Maya", 600),
            CallEntry(3, at(18), Calls.MISSED_TYPE, "111", "me", "Maya", 0),
            CallEntry(4, at(18), Calls.INCOMING_TYPE, "222", "me", null, 30),
        )
        val s = statisticsOf(calls, zone, day, day)
        assertEquals(4, s.totalCalls)
        assertEquals(2, s.incoming)
        assertEquals(1, s.outgoing)
        assertEquals(1, s.missed)
        assertEquals(750L, s.totalTalkSeconds)
        assertEquals(250L, s.avgAnsweredSeconds)
        assertEquals("Maya", s.mostCalled.first().label)
        assertEquals(3, s.mostCalled.first().calls)
        assertEquals(1, s.unknownNumbers)
        assertEquals(1, s.unknownCalls)
        assertEquals(1, s.perDay.size)
        assertEquals(4, s.perDay.first().count)
        assertEquals(2, s.perHour[9])
        assertEquals(listOf(1, 1, 1, 0), s.buckets.map { it.count })
    }

    @Test
    fun passwordIsHashedAndCanBeChanged() {
        val store = PasswordStore(app)
        assertFalse(store.isSet)
        assertFalse(store.matches(""))
        assertTrue(store.set("first-password"))
        assertTrue(PasswordStore(app).matches("first-password"))
        assertFalse(store.matches("First-password"))
        val saved = app.getSharedPreferences("lock", Context.MODE_PRIVATE).all.values
        assertFalse(saved.any { "first-password" in it.toString() })

        store.set("second-password")
        assertFalse(store.matches("first-password"))
        assertTrue(store.matches("second-password"))
    }
}

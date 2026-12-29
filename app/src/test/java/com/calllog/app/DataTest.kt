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
import com.calllog.app.data.CallEntry
import com.calllog.app.data.CallRepository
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

    private fun row(date: Long, number: String? = "111", type: Int = Calls.INCOMING_TYPE) =
        FakeCallLog.Row(date, type, number, "Maya", 30)

    @Test
    fun syncAddsEachCallOnceAndKeepsCallsClearedFromThePhone() {
        val phone = FakeCallLog.install(app)
        val repository = CallRepository(app)
        phone.rows += listOf(row(1), row(2))
        repository.sync()
        repository.sync()
        assertEquals(listOf(2L, 1L), repository.page(null, 20).map { it.startedAt })
        assertEquals(1, repository.version.value)

        phone.rows.clear()
        phone.rows += row(3)
        repository.sync()
        assertEquals(listOf(3L, 2L, 1L), repository.page(null, 20).map { it.startedAt })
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
        val repository = CallRepository(app)
        repository.sync()
        assertEquals(listOf("+12025550100", "SIM 2", "This phone"), repository.page(null, 20).map { it.to })
    }

    @Test
    fun hiddenNumbersAreStoredEmpty() {
        val phone = FakeCallLog.install(app)
        phone.rows += listOf(row(1, null), row(2, "-2"))
        val repository = CallRepository(app)
        repository.sync()
        repository.sync()
        assertEquals(listOf("", ""), repository.page(null, 20).map { it.number })
    }

    @Test
    fun pagesCoverEveryCallOnceEvenWhenTimesTie() {
        val db = CallDb(app)
        db.insertAll((0 until 45).map { CallEntry(0, it / 3L, Calls.INCOMING_TYPE, "$it", "me", null, 1) })
        val pages = generateSequence(db.page(null, 20)) { page -> page.lastOrNull()?.let { db.page(it, 20) } }
            .takeWhile { it.isNotEmpty() }.toList()
        assertEquals(listOf(20, 20, 5), pages.map { it.size })
        assertEquals(45, pages.flatten().distinctBy { it.id }.size)
        assertEquals(db.page(null, 100), pages.flatten())
    }

    @Test
    fun storedCallsCannotBeChangedOrDeleted() {
        val db = CallDb(app)
        db.insertAll(listOf(CallEntry(0, 1, Calls.INCOMING_TYPE, "111", "me", null, 1)))
        assertThrows(SQLiteException::class.java) { db.writableDatabase.execSQL("DELETE FROM calls") }
        assertThrows(SQLiteException::class.java) { db.writableDatabase.execSQL("UPDATE calls SET number = '2'") }
        assertEquals(1, db.page(null, 20).size)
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

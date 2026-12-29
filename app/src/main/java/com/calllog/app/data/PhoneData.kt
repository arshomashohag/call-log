package com.calllog.app.data

import android.Manifest.permission.READ_CALL_LOG
import android.Manifest.permission.READ_CONTACTS
import android.Manifest.permission.READ_PHONE_STATE
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.net.Uri
import android.os.Build
import android.provider.CallLog.Calls
import android.provider.ContactsContract.PhoneLookup
import android.telecom.TelecomManager
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager

fun Context.isGranted(permission: String) = checkSelfPermission(permission) == PERMISSION_GRANTED

fun Context.canReadCalls() = isGranted(READ_CALL_LOG)

/** Reads calls, contact names and SIM numbers from Android. */
class PhoneData(private val context: Context) {

    fun systemCalls(): List<CallEntry> {
        if (!context.canReadCalls()) return emptyList()
        val ownNumbers = OwnNumbers()
        val columns = arrayOf(
            Calls.DATE, Calls.TYPE, Calls.NUMBER, Calls.CACHED_NAME, Calls.DURATION, Calls.PHONE_ACCOUNT_ID,
        )
        return context.contentResolver.query(Calls.CONTENT_URI, columns, null, null, "${Calls.DATE} ASC")?.use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        CallEntry(
                            startedAt = c.getLong(0),
                            type = c.getInt(1),
                            // Android 9 and older use negative numbers for hidden callers.
                            number = c.getString(2).orEmpty().takeUnless { it in HIDDEN_NUMBERS }.orEmpty(),
                            ownNumber = ownNumbers.forAccount(c.getString(5)),
                            name = c.getString(3)?.ifBlank { null },
                            durationSeconds = c.getLong(4),
                        ),
                    )
                }
            }
        }.orEmpty()
    }

    fun contactName(number: String): String? {
        if (number.isEmpty() || !context.isGranted(READ_CONTACTS)) return null
        val uri = Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
        return context.contentResolver.query(uri, arrayOf(PhoneLookup.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0)?.ifBlank { null } else null }
    }

    /** Works out which of the user's numbers a call used, from the call's phone account. */
    @SuppressLint("MissingPermission", "HardwareIds")
    private inner class OwnNumbers {
        private val sims: List<SubscriptionInfo> =
            if (context.isGranted(READ_PHONE_STATE)) {
                runCatching {
                    context.getSystemService(SubscriptionManager::class.java)?.activeSubscriptionInfoList
                }.getOrNull().orEmpty()
            } else {
                emptyList()
            }

        private val simIdByAccount: Map<String, Int> =
            if (Build.VERSION.SDK_INT >= 30 && sims.isNotEmpty()) {
                runCatching {
                    val telephony = context.getSystemService(TelephonyManager::class.java)
                    context.getSystemService(TelecomManager::class.java).callCapablePhoneAccounts
                        .associate { it.id to telephony.getSubscriptionId(it) }
                }.getOrDefault(emptyMap())
            } else {
                emptyMap()
            }

        private val cache = HashMap<String?, String>()

        fun forAccount(account: String?): String = cache.getOrPut(account) {
            val sim = sims.find { it.subscriptionId == simIdByAccount[account] }
                ?: sims.find { !account.isNullOrBlank() && (account == it.iccId || account == "${it.subscriptionId}") }
                // With one SIM there is nothing to tell apart, unless the call names another account.
                ?: sims.singleOrNull()?.takeIf { account.isNullOrBlank() || Build.VERSION.SDK_INT < 30 }
            sim?.let { numberOf(it) ?: "SIM ${it.simSlotIndex + 1}" } ?: "This phone"
        }

        @Suppress("DEPRECATION")
        private fun numberOf(sim: SubscriptionInfo): String? = runCatching {
            if (Build.VERSION.SDK_INT >= 33) {
                context.getSystemService(SubscriptionManager::class.java).getPhoneNumber(sim.subscriptionId)
            } else {
                sim.number
            }
        }.getOrNull()?.ifBlank { null }
    }

    private companion object {
        val HIDDEN_NUMBERS = setOf("-1", "-2", "-3")
    }
}

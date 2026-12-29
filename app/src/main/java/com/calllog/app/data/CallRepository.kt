package com.calllog.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** All functions here block, so call them off the main thread. */
class CallRepository(
    context: Context,
    /**
     * Calls from before this time are ignored, so the log starts at install and never
     * imports the history that was on the phone beforehand. Read from the package by default;
     * a test can pass its own cutoff.
     */
    private val installedAt: Long =
        context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime,
) {
    private val db = CallDb(context)
    private val phone = PhoneData(context)

    private val _version = MutableStateFlow(0)

    /** Changes whenever new calls are stored. */
    val version: StateFlow<Int> = _version

    /** Copies calls that aren't stored yet from Android's call history. */
    @Synchronized
    fun sync() {
        val names = HashMap<String, String?>()
        val new = phone.systemCalls()
            .filter { it.startedAt >= installedAt }
            .filterNot(db::contains)
            .map { call ->
                if (call.name != null) call
                else call.copy(name = names.getOrPut(call.number) { phone.contactName(call.number) })
            }
        if (new.isNotEmpty() && db.insertAll(new) > 0) _version.update { it + 1 }
    }

    /** Shows today's contact names, and the stored name if the contact is gone. */
    fun page(after: CallEntry?, limit: Int): List<CallEntry> {
        val names = HashMap<String, String?>()
        return db.page(after, limit).map { call ->
            call.copy(name = names.getOrPut(call.number) { phone.contactName(call.number) } ?: call.name)
        }
    }

    /** Stored calls started within [start] (inclusive) and [endExclusive], oldest first, for export. */
    fun between(start: Long, endExclusive: Long): List<CallEntry> {
        val names = HashMap<String, String?>()
        return db.between(start, endExclusive).map { call ->
            call.copy(name = names.getOrPut(call.number) { phone.contactName(call.number) } ?: call.name)
        }
    }
}

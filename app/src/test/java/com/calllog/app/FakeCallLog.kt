package com.calllog.app

import android.Manifest.permission.READ_CALL_LOG
import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.database.MatrixCursor
import android.net.Uri
import android.provider.CallLog.Calls
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf

/** Stands in for Android's call history. */
class FakeCallLog : ContentProvider() {
    class Row(val date: Long, val type: Int, val number: String?, val name: String?, val duration: Long, val account: String? = null)

    val rows = mutableListOf<Row>()

    override fun query(uri: Uri, columns: Array<String>?, s: String?, a: Array<String>?, o: String?) =
        MatrixCursor(columns!!).apply {
            rows.forEach { row ->
                addRow(
                    columns.map {
                        when (it) {
                            Calls.DATE -> row.date
                            Calls.TYPE -> row.type
                            Calls.NUMBER -> row.number
                            Calls.CACHED_NAME -> row.name
                            Calls.DURATION -> row.duration
                            Calls.PHONE_ACCOUNT_ID -> row.account
                            else -> null
                        }
                    },
                )
            }
        }

    override fun onCreate() = true
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, a: Array<String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, s: String?, a: Array<String>?) = 0

    companion object {
        fun install(app: Application): FakeCallLog {
            shadowOf(app).grantPermissions(READ_CALL_LOG)
            return Robolectric.buildContentProvider(FakeCallLog::class.java).create("call_log").get()
        }
    }
}

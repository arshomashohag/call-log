package com.calllog.app

import android.app.Application
import com.calllog.app.data.CallRepository

class CallLogApp : Application() {
    val calls by lazy { CallRepository(this) }

    override fun onCreate() {
        super.onCreate()
        CallSyncJob.schedule(this)
    }
}

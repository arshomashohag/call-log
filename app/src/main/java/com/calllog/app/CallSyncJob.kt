package com.calllog.app

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.CallLog.Calls
import com.calllog.app.data.canReadCalls
import kotlin.concurrent.thread

/** Android runs this shortly after its call history changes, even when the app is closed. */
class CallSyncJob : JobService() {

    override fun onStartJob(params: JobParameters): Boolean {
        thread {
            try {
                (application as CallLogApp).calls.sync()
            } finally {
                // This kind of job runs once. Queue the next before finishing, so no change is missed.
                enqueue(this)
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters) = true

    companion object {
        private const val JOB_ID = 1

        fun schedule(context: Context) {
            if (!context.canReadCalls()) return
            // Queueing again would stop a run in progress.
            if (context.getSystemService(JobScheduler::class.java).getPendingJob(JOB_ID) == null) enqueue(context)
        }

        private fun enqueue(context: Context) {
            val trigger = JobInfo.TriggerContentUri(
                Calls.CONTENT_URI,
                JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS,
            )
            context.getSystemService(JobScheduler::class.java).schedule(
                JobInfo.Builder(JOB_ID, ComponentName(context, CallSyncJob::class.java))
                    .addTriggerContentUri(trigger)
                    .setTriggerContentUpdateDelay(1_000)
                    .setTriggerContentMaxDelay(10_000)
                    .build(),
            )
        }
    }
}

/** The job doesn't survive a restart, so queue it again. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = CallSyncJob.schedule(context)
}

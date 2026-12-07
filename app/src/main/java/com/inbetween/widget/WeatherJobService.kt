package com.inbetween.widget

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import kotlin.concurrent.thread

/**
 * Fetches the weather once, only when the phone has a network connection, then redraws the
 * widgets. JobScheduler batches it with other apps' work, which keeps battery use low.
 */
class WeatherJobService : JobService() {

    override fun onStartJob(params: JobParameters): Boolean {
        thread {
            WeatherStore.fetch(applicationContext)
            CoupleWidgetProvider.updateAll(applicationContext)
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters) = true

    companion object {
        private const val JOB_ID = 3001

        fun schedule(context: Context) {
            val snap = WeatherStore.load(context)
            if (!snap.enabled || snap.lat == null) return
            val job = JobInfo.Builder(JOB_ID, ComponentName(context, WeatherJobService::class.java))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .build()
            context.getSystemService(JobScheduler::class.java).schedule(job)
        }
    }
}

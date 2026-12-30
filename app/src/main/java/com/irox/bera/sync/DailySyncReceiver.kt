package com.irox.bera.sync

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager

class DailySyncReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != DailySyncScheduler.ACTION_DAILY && action != DailySyncScheduler.ACTION_RETRY) {
            return
        }
        val request = OneTimeWorkRequestBuilder<DailySyncWorker>().build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            DailySyncWorker.UNIQUE_WORK,
            ExistingWorkPolicy.REPLACE,
            request,
        )
        if (action == DailySyncScheduler.ACTION_DAILY) {
            DailySyncScheduler.scheduleNextDaily(context)
        }
    }
}

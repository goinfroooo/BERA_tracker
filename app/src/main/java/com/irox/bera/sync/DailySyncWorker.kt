package com.irox.bera.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.irox.bera.data.BeraRepository
import com.irox.bera.data.NetworkMonitor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

class DailySyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val repository = BeraRepository(applicationContext)
        repository.purgeOlderThan(7)

        if (!NetworkMonitor.isOnline(applicationContext)) {
            DailySyncScheduler.scheduleRetryInOneHour(applicationContext)
            return@withContext Result.success()
        }

        return@withContext try {
            val today = LocalDate.now(ZoneId.of("Europe/Paris"))
            val result = repository.downloadFrancePack(today)
            val afterSix = java.time.LocalTime.now(ZoneId.of("Europe/Paris")).hour >= 18
            if (afterSix && !result.tomorrowAvailable) {
                DailySyncScheduler.scheduleRetryInOneHour(applicationContext)
            } else {
                DailySyncScheduler.cancelRetry(applicationContext)
            }
            DailySyncScheduler.scheduleNextDaily(applicationContext)
            Result.success()
        } catch (_: Exception) {
            DailySyncScheduler.scheduleRetryInOneHour(applicationContext)
            Result.success()
        }
    }

    companion object {
        const val UNIQUE_WORK = "bera-daily-sync"
    }
}

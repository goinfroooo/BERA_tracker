package com.irox.bera.sync

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.time.ZoneId
import java.time.ZonedDateTime

object DailySyncScheduler {
    const val ACTION_DAILY = "com.irox.bera.DAILY_SYNC"
    const val ACTION_RETRY = "com.irox.bera.RETRY_SYNC"
    private const val REQ_DAILY = 1800
    private const val REQ_RETRY = 1801
    private val paris: ZoneId = ZoneId.of("Europe/Paris")

    fun ensureScheduled(context: Context) {
        scheduleNextDaily(context)
    }

    fun scheduleNextDaily(context: Context) {
        val now = ZonedDateTime.now(paris)
        var next = now.withHour(18).withMinute(0).withSecond(0).withNano(0)
        if (!next.isAfter(now)) {
            next = next.plusDays(1)
        }
        setAlarm(context, next.toInstant().toEpochMilli(), ACTION_DAILY, REQ_DAILY)
    }

    fun scheduleRetryInOneHour(context: Context) {
        val triggerAt = System.currentTimeMillis() + 60 * 60 * 1000
        setAlarm(context, triggerAt, ACTION_RETRY, REQ_RETRY)
    }

    fun cancelRetry(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(pendingIntent(context, ACTION_RETRY, REQ_RETRY))
    }

    private fun setAlarm(context: Context, triggerAtMillis: Long, action: String, requestCode: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = pendingIntent(context, action, requestCode)
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
        }
    }

    private fun pendingIntent(context: Context, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, DailySyncReceiver::class.java).setAction(action)
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

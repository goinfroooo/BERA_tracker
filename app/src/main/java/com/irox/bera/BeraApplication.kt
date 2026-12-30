package com.irox.bera

import android.app.Application
import com.irox.bera.data.BeraRepository
import com.irox.bera.sync.DailySyncScheduler

class BeraApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        BeraRepository(this).purgeOlderThan(7)
        DailySyncScheduler.ensureScheduled(this)
    }
}

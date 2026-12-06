package com.ammeal.widget

import android.app.Application
import com.ammeal.widget.di.AppContainer
import com.ammeal.widget.worker.MealSyncWorker

class AmmealApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        MealSyncWorker.schedulePeriodicSync(this)
    }
}

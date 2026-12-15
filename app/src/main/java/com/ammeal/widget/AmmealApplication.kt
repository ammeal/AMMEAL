package com.ammeal.widget

import android.app.Application
import com.ammeal.widget.di.AppContainer
import com.ammeal.widget.worker.MealSyncWorker
import com.ammeal.widget.worker.WidgetScheduleReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AmmealApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        MealSyncWorker.schedulePeriodicSync(this)
        CoroutineScope(Dispatchers.IO).launch {
            val settings = container.dataStore.getAppSettings()
            MealSyncWorker.schedulePeriodicSync(
                this@AmmealApplication,
                intervalHours = settings.syncIntervalHours,
                replaceExisting = false
            )
            WidgetScheduleReceiver.scheduleNextUpdate(this@AmmealApplication, settings)
        }
    }
}

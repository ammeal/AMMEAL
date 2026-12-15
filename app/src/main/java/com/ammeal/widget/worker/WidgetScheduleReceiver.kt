package com.ammeal.widget.worker

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import com.ammeal.widget.AmmealApplication
import com.ammeal.widget.data.model.AppSettings
import com.ammeal.widget.ui.widget.AmmealGlanceWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class WidgetScheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val app = context.applicationContext as AmmealApplication

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = app.container.dataStore.getAppSettings()
                val manager = GlanceAppWidgetManager(context)
                val glanceIds = manager.getGlanceIds(AmmealGlanceWidget::class.java)
                val todayStr = LocalDate.now().toString()

                // Clear manual meal tab on scheduled transitions or date changes so auto-switch applies
                for (id in glanceIds) {
                    val key = id.toString()
                    val config = app.container.dataStore.getWidgetConfig(key)
                    val shouldResetDate = config.selectedDateSetOn != todayStr
                    if (config.selectedMealTab != null || shouldResetDate) {
                        app.container.dataStore.saveWidgetConfig(
                            key,
                            config.copy(
                                selectedDate = if (shouldResetDate) todayStr else config.selectedDate,
                                selectedDateSetOn = if (shouldResetDate) todayStr else config.selectedDateSetOn,
                                selectedMealTab = null,
                                selectedMealTabDate = null
                            )
                        )
                    }
                }

                AmmealGlanceWidget().updateAll(context)
                scheduleNextUpdate(context, settings)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_SCHEDULED_WIDGET_UPDATE = "com.ammeal.widget.ACTION_SCHEDULED_WIDGET_UPDATE"
        private const val REQUEST_CODE = 4102

        fun scheduleNextUpdate(context: Context, settings: AppSettings) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val nextTriggerMillis = computeNextTriggerMillis(settings)

            val intent = Intent(context, WidgetScheduleReceiver::class.java).apply {
                action = ACTION_SCHEDULED_WIDGET_UPDATE
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                nextTriggerMillis,
                pendingIntent
            )
        }

        private fun computeNextTriggerMillis(
            settings: AppSettings,
            now: LocalDateTime = LocalDateTime.now()
        ): Long {
            val today = now.toLocalDate()
            val breakfastSwitch = LocalTime.of(
                (settings.breakfastEndMinutes / 60).coerceIn(0, 23),
                (settings.breakfastEndMinutes % 60).coerceIn(0, 59)
            ).plusMinutes(1)
            val lunchSwitch = LocalTime.of(
                (settings.lunchEndMinutes / 60).coerceIn(0, 23),
                (settings.lunchEndMinutes % 60).coerceIn(0, 59)
            ).plusMinutes(1)

            val candidates = listOf(
                today.atTime(breakfastSwitch),
                today.atTime(lunchSwitch),
                today.plusDays(1).atStartOfDay()
            )
            val next = candidates.firstOrNull { it.isAfter(now) } ?: today.plusDays(1).atStartOfDay()
            return next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        }
    }
}

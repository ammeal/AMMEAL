package com.ammeal.widget.ui.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.updateAll
import com.ammeal.widget.AmmealApplication
import com.ammeal.widget.data.local.WidgetDisplayMode
import com.ammeal.widget.data.model.MealType
import java.time.LocalDate

val PARAM_MEAL_TYPE = ActionParameters.Key<String>("meal_type")

class RefreshAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val app = context.applicationContext as AmmealApplication
        val key = glanceId.toString()
        val config = app.container.dataStore.getWidgetConfig(key)
        val todayStr = LocalDate.now().toString()
        if (config.selectedMealTab != null && config.selectedMealTabDate != todayStr) {
            app.container.dataStore.saveWidgetConfig(
                key,
                config.copy(selectedMealTab = null, selectedMealTabDate = null)
            )
        }
        val targetDate = if (config.mode == WidgetDisplayMode.WEEKLY && !config.selectedDate.isNullOrBlank()) {
            runCatching { LocalDate.parse(config.selectedDate) }.getOrDefault(LocalDate.now())
        } else {
            LocalDate.now()
        }
        app.container.mealRepository.refreshWeekForDate(targetDate)
        AmmealGlanceWidget().updateAll(context)
    }
}

class PrevDayAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        shiftSelectedDate(context, glanceId, -1)
    }
}

class NextDayAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        shiftSelectedDate(context, glanceId, +1)
    }
}

class TodayAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val app = context.applicationContext as AmmealApplication
        val key = glanceId.toString()
        val current = app.container.dataStore.getWidgetConfig(key)
        val today = LocalDate.now()
        val todayStr = today.toString()
        app.container.dataStore.saveWidgetConfig(
            key,
            current.copy(
                selectedDate = todayStr,
                selectedDateSetOn = todayStr,
                selectedMealTab = null,
                selectedMealTabDate = null
            )
        )
        AmmealGlanceWidget().update(context, glanceId)

        val cache = app.container.mealRepository.getCached()
        if (!cache.menusByDate.containsKey(today.toString())) {
            app.container.mealRepository.refreshWeekForDate(today)
            AmmealGlanceWidget().update(context, glanceId)
        }
    }
}

class SelectMealTabAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val rawMeal = parameters[PARAM_MEAL_TYPE] ?: return
        val mealType = runCatching { MealType.valueOf(rawMeal) }.getOrNull() ?: return
        val app = context.applicationContext as AmmealApplication
        val key = glanceId.toString()
        val current = app.container.dataStore.getWidgetConfig(key)
        app.container.dataStore.saveWidgetConfig(
            key,
            current.copy(
                selectedMealTab = mealType,
                selectedMealTabDate = LocalDate.now().toString()
            )
        )
        AmmealGlanceWidget().update(context, glanceId)
    }
}

class CycleMealTabAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val app = context.applicationContext as AmmealApplication
        val key = glanceId.toString()
        val current = app.container.dataStore.getWidgetConfig(key)
        val settings = app.container.dataStore.getAppSettings()
        val todayStr = LocalDate.now().toString()
        val effective = if (current.selectedMealTabDate == todayStr && current.selectedMealTab != null) {
            current.selectedMealTab
        } else {
            defaultMealForCurrentTime(settings = settings)
        }
        val next = when (effective) {
            MealType.BREAKFAST -> MealType.LUNCH
            MealType.LUNCH -> MealType.DINNER
            MealType.DINNER -> MealType.BREAKFAST
        }
        app.container.dataStore.saveWidgetConfig(
            key,
            current.copy(selectedMealTab = next, selectedMealTabDate = todayStr)
        )
        AmmealGlanceWidget().update(context, glanceId)
    }
}

private suspend fun shiftSelectedDate(
    context: Context,
    glanceId: GlanceId,
    deltaDays: Long
) {
    val app = context.applicationContext as AmmealApplication
    val key = glanceId.toString()
    val current = app.container.dataStore.getWidgetConfig(key)
    val today = LocalDate.now()
    val todayStr = today.toString()
    val baseDate = if (current.selectedDateSetOn == todayStr && !current.selectedDate.isNullOrBlank()) {
        runCatching { LocalDate.parse(current.selectedDate) }.getOrDefault(today)
    } else {
        today
    }
    val nextDate = baseDate.plusDays(deltaDays)

    app.container.dataStore.saveWidgetConfig(
        key,
        current.copy(
            mode = WidgetDisplayMode.WEEKLY,
            selectedDate = nextDate.toString(),
            selectedDateSetOn = todayStr
        )
    )
    // Update UI immediately before network fetch
    AmmealGlanceWidget().update(context, glanceId)

    val cache = app.container.mealRepository.getCached()
    if (!cache.menusByDate.containsKey(nextDate.toString())) {
        app.container.mealRepository.refreshWeekForDate(nextDate)
        AmmealGlanceWidget().update(context, glanceId)
    }
}

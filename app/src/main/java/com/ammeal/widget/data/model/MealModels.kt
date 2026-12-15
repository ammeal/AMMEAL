package com.ammeal.widget.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class MealType(val label: String) {
    BREAKFAST("아침"),
    LUNCH("점심"),
    DINNER("저녁")
}

@Serializable
enum class ThemeMode(val label: String) {
    SYSTEM("시스템 설정"),
    LIGHT("라이트"),
    DARK("다크")
}

@Serializable
enum class WidgetTextScale(val label: String, val deltaSp: Float) {
    SMALL("작게", -1f),
    NORMAL("보통", 0f),
    LARGE("크게", 1.5f)
}

@Serializable
enum class WidgetBackgroundAlpha(val label: String, val alpha: Float) {
    SOLID("불투명", 1.0f),
    SOFT("약간 투명", 0.88f),
    TRANSLUCENT("반투명", 0.72f)
}

@Serializable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val breakfastEndMinutes: Int = 8 * 60 + 50,
    val lunchEndMinutes: Int = 14 * 60,
    val syncIntervalHours: Int = 6,
    val textScale: WidgetTextScale = WidgetTextScale.NORMAL,
    val backgroundAlpha: WidgetBackgroundAlpha = WidgetBackgroundAlpha.SOLID,
    val highlightKeywords: String = ""
)

@Serializable
data class MealCourse(
    val items: List<String>
) {
    fun cleanedItems(): List<String> = items
        .map { it.replace("*", " ").replace(Regex("\\s+"), " ").trim() }
        .filter { it.isNotEmpty() }

    fun formattedText(): String = cleanedItems().joinToString("\n")
}

@Serializable
data class DailyMenu(
    val date: String, // YYYY-MM-DD
    val dayOfWeekLabel: String, // 월, 화, 수, 목, 금, 토, 일
    val breakfast: List<MealCourse> = emptyList(),
    val lunch: List<MealCourse> = emptyList(),
    val dinner: List<MealCourse> = emptyList(),
    val notice: String? = null
) {
    fun coursesFor(type: MealType): List<MealCourse> = when (type) {
        MealType.BREAKFAST -> breakfast
        MealType.LUNCH -> lunch
        MealType.DINNER -> dinner
    }

    fun hasAnyMeal(): Boolean =
        breakfast.isNotEmpty() || lunch.isNotEmpty() || dinner.isNotEmpty()
}

@Serializable
data class WeeklyMenuResult(
    val weekStart: String,
    val weekEnd: String,
    val days: List<DailyMenu>
)

@Serializable
data class MealCache(
    val menusByDate: Map<String, DailyMenu> = emptyMap(),
    val lastSuccessEpochMillis: Long? = null,
    val lastAttemptEpochMillis: Long? = null,
    val lastError: String? = null
)

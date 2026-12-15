package com.ammeal.widget.data.remote

import com.ammeal.widget.data.model.DailyMenu
import com.ammeal.widget.data.model.MealCourse
import com.ammeal.widget.data.model.MealType
import com.ammeal.widget.data.model.WeeklyMenuResult
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.time.DayOfWeek
import java.time.LocalDate

class YonamMenuParser {

    fun parse(html: String): WeeklyMenuResult {
        val doc = Jsoup.parse(html)
        val (weekStart, weekEnd) = extractWeekRange(doc)
        val menuBlocks = doc.select("div.restaurant_menu")

        if (menuBlocks.isEmpty()) {
            return WeeklyMenuResult(
                weekStart = weekStart.toString(),
                weekEnd = weekEnd.toString(),
                days = emptyList()
            )
        }

        val days = menuBlocks.mapNotNull { block ->
            parseDayBlock(block, weekStart, weekEnd)
        }

        return WeeklyMenuResult(
            weekStart = weekStart.toString(),
            weekEnd = weekEnd.toString(),
            days = days
        )
    }

    private fun extractWeekRange(doc: Document): Pair<LocalDate, LocalDate> {
        val firstInput = doc.selectFirst("input#firstWeekDay")?.attr("value")?.trim()
        val lastInput = doc.selectFirst("input#lastWeekDay")?.attr("value")?.trim()
        if (!firstInput.isNullOrBlank() && !lastInput.isNullOrBlank()) {
            return LocalDate.parse(firstInput) to LocalDate.parse(lastInput)
        }

        val dateSpan = doc.selectFirst("div.scheControl span.date")?.text()?.trim()
        if (!dateSpan.isNullOrBlank() && dateSpan.contains("~")) {
            val parts = dateSpan.split("~").map { it.trim() }
            if (parts.size == 2) {
                return LocalDate.parse(parts[0]) to LocalDate.parse(parts[1])
            }
        }

        throw IllegalStateException("주간 날짜 범위를 찾을 수 없습니다.")
    }

    private fun parseDayBlock(
        block: Element,
        weekStart: LocalDate,
        weekEnd: LocalDate
    ): DailyMenu? {
        val rows = block.select("table tr")
        if (rows.isEmpty()) return null

        val resolvedDate = resolveDateFromRows(rows, weekStart, weekEnd) ?: return null
        val dayLabel = koreanDayLabel(resolvedDate.dayOfWeek)

        val breakfast = mutableListOf<MealCourse>()
        val lunch = mutableListOf<MealCourse>()
        val dinner = mutableListOf<MealCourse>()
        val notices = mutableListOf<String>()

        var currentMeal: MealType? = null
        var remainingRows = 0

        for (row in rows) {
            val mealHeader = findMealHeader(row)
            if (mealHeader != null) {
                currentMeal = mealHeader.first
                remainingRows = mealHeader.second
            } else if (remainingRows <= 0) {
                currentMeal = null
            }

            if (currentMeal != null && remainingRows > 0) {
                val menuText = row.selectFirst("td.left")
                    ?.text()
                    ?.replace('\u00A0', ' ')
                    ?.trim()
                    .orEmpty()

                if (menuText.isNotBlank() && !isOriginRow(menuText)) {
                    val items = menuText.split(",")
                        .map { it.replace("*", " ").replace(Regex("\\s+"), " ").trim() }
                        .filter { it.isNotEmpty() }
                    if (items.isNotEmpty()) {
                        val course = MealCourse(items)
                        when (currentMeal) {
                            MealType.BREAKFAST -> breakfast += course
                            MealType.LUNCH -> lunch += course
                            MealType.DINNER -> dinner += course
                        }
                    }
                }
                remainingRows--
            } else {
                val extraText = row.selectFirst("td.left")
                    ?.text()
                    ?.replace('\u00A0', ' ')
                    ?.trim()
                    .orEmpty()
                if (extraText.isNotBlank() && !isOriginRow(extraText)) {
                    notices += extraText
                }
            }
        }

        return DailyMenu(
            date = resolvedDate.toString(),
            dayOfWeekLabel = dayLabel,
            breakfast = breakfast,
            lunch = lunch,
            dinner = dinner,
            notice = notices.joinToString(" · ").takeIf { it.isNotBlank() }
        )
    }

    private fun resolveDateFromRows(
        rows: List<Element>,
        weekStart: LocalDate,
        weekEnd: LocalDate
    ): LocalDate? {
        val firstThText = rows.firstOrNull()?.selectFirst("th")?.text().orEmpty()
        val match = MONTH_DAY_REGEX.find(firstThText) ?: return null
        val month = match.groupValues[1].toIntOrNull() ?: return null
        val day = match.groupValues[2].toIntOrNull() ?: return null

        var cursor = weekStart
        while (!cursor.isAfter(weekEnd)) {
            if (cursor.monthValue == month && cursor.dayOfMonth == day) {
                return cursor
            }
            cursor = cursor.plusDays(1)
        }
        return null
    }

    private fun findMealHeader(row: Element): Pair<MealType, Int>? {
        val ths = row.select("th")
        for (th in ths) {
            val text = th.text().replace('\u00A0', ' ').trim()
            val mealType = when {
                text.contains("조식") -> MealType.BREAKFAST
                text.contains("중식") -> MealType.LUNCH
                text.contains("석식") -> MealType.DINNER
                else -> null
            }
            if (mealType != null) {
                val rowspan = th.attr("rowspan").toIntOrNull()?.coerceAtLeast(1) ?: 1
                return mealType to rowspan
            }
        }
        return null
    }

    private fun isOriginRow(text: String): Boolean {
        return text.startsWith("쌀:") ||
            text.startsWith("쌀 :") ||
            text.startsWith("배추김치(") ||
            text.startsWith("두부류")
    }

    private fun koreanDayLabel(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
        DayOfWeek.MONDAY -> "월"
        DayOfWeek.TUESDAY -> "화"
        DayOfWeek.WEDNESDAY -> "수"
        DayOfWeek.THURSDAY -> "목"
        DayOfWeek.FRIDAY -> "금"
        DayOfWeek.SATURDAY -> "토"
        DayOfWeek.SUNDAY -> "일"
    }

    companion object {
        private val MONTH_DAY_REGEX = Regex("(\\d{1,2})\\s*/\\s*(\\d{1,2})")
    }
}

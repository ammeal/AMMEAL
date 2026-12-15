package com.ammeal.widget.ui.widget

import com.ammeal.widget.data.model.AppSettings
import com.ammeal.widget.data.model.MealCourse
import com.ammeal.widget.data.model.MealType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime

class WidgetScheduleTest {

    @Test
    fun `defaultMealForCurrentTime follows custom thresholds`() {
        val settings = AppSettings(
            breakfastEndMinutes = 8 * 60 + 50,
            lunchEndMinutes = 14 * 60
        )

        assertEquals(MealType.BREAKFAST, defaultMealForCurrentTime(LocalTime.of(8, 50), settings))
        assertEquals(MealType.LUNCH, defaultMealForCurrentTime(LocalTime.of(8, 51), settings))
        assertEquals(MealType.LUNCH, defaultMealForCurrentTime(LocalTime.of(14, 0), settings))
        assertEquals(MealType.DINNER, defaultMealForCurrentTime(LocalTime.of(14, 1), settings))
    }

    @Test
    fun `cleanedItems strips asterisks and extra spaces`() {
        val course = MealCourse(listOf("교자만두찜*양념장", "  쌀밥 ", "돌나물*초고추장"))
        assertEquals(listOf("교자만두찜 양념장", "쌀밥", "돌나물 초고추장"), course.cleanedItems())
    }
}

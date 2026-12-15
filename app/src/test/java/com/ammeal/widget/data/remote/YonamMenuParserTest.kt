package com.ammeal.widget.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YonamMenuParserTest {

    private val parser = YonamMenuParser()

    private fun readResource(name: String): String {
        return javaClass.classLoader!!.getResourceAsStream(name)!!
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
    }

    @Test
    fun `parses current week with weekday 2 courses and weekend 1 course`() {
        val html = readResource("yonam_meal.html")
        val result = parser.parse(html)

        assertEquals("2026-11-30", result.weekStart)
        assertEquals("2026-12-06", result.weekEnd)
        assertEquals(7, result.days.size)

        // 2026-12-02 (수): 조식 첫 행이 <div>/<p> 없이 <td> 직접 텍스트인 케이스
        val wed = result.days.first { it.date == "2026-12-02" }
        assertEquals("수", wed.dayOfWeekLabel)
        assertEquals(2, wed.breakfast.size)
        assertTrue(wed.breakfast[0].items.contains("부추스크램블에그"))
        assertTrue(wed.breakfast[1].items.contains("카우페스트리"))
        assertEquals(2, wed.lunch.size)
        assertTrue(wed.lunch[0].items.contains("백순대닭갈비"))
        assertTrue(wed.lunch[1].items.contains("블랙돈까스"))
        assertEquals(2, wed.dinner.size)
        assertTrue(wed.dinner[0].items.contains("소고기미역무밥"))
        assertTrue(wed.dinner[1].items.contains("가라이라멘"))

        // 2026-12-06 (일): 주말 1코스 + 하단 원산지/공지 행이 섞이지 않아야 함
        val sun = result.days.first { it.date == "2026-12-06" }
        assertEquals("일", sun.dayOfWeekLabel)
        assertEquals(1, sun.breakfast.size)
        assertEquals(1, sun.lunch.size)
        assertEquals(1, sun.dinner.size)
        assertFalse(sun.dinner.flatten().any { it.contains("쌀:국내산") || it.contains("치즈떡볶이") })
        assertEquals("금주 치즈떡볶이 제공됩니다 드시러 오세요 :)", sun.notice)
    }

    @Test
    fun `parses previous week including direct text td rows`() {
        val html = readResource("yonam_prev.html")
        val result = parser.parse(html)

        assertEquals("2026-11-23", result.weekStart)
        assertEquals("2026-11-29", result.weekEnd)
        assertEquals(7, result.days.size)

        val fri = result.days.first { it.date == "2026-11-27" }
        assertEquals("금", fri.dayOfWeekLabel)
        assertEquals(2, fri.breakfast.size)
        assertTrue(fri.breakfast[0].items.contains("순대강정"))
        assertEquals(2, fri.dinner.size)
        assertTrue(fri.dinner[0].items.contains("치즈포크볼조림"))
    }

    @Test
    fun `returns empty days list when week has no registered meals`() {
        val html = readResource("yonam_next.html")
        val result = parser.parse(html)

        assertEquals("2026-12-07", result.weekStart)
        assertEquals("2026-12-13", result.weekEnd)
        assertTrue(result.days.isEmpty())
    }

    private fun List<com.ammeal.widget.data.model.MealCourse>.flatten(): List<String> =
        flatMap { it.items }
}

package com.ammeal.widget.data.repository

import com.ammeal.widget.data.local.MealDataStore
import com.ammeal.widget.data.model.DailyMenu
import com.ammeal.widget.data.model.MealCache
import com.ammeal.widget.data.remote.YonamMealService
import com.ammeal.widget.data.remote.YonamMenuParser
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

sealed class SyncResult {
    data class Success(val cache: MealCache) : SyncResult()
    data class Failure(val cache: MealCache, val message: String) : SyncResult()
}

class MealRepository(
    private val service: YonamMealService,
    private val parser: YonamMenuParser,
    private val dataStore: MealDataStore
) {
    private val syncMutex = Mutex()

    suspend fun getCached(): MealCache = dataStore.getMealCache()

    suspend fun refreshCurrentWeek(): SyncResult = refreshWeekForDate(LocalDate.now())

    suspend fun refreshWeekForDate(targetDate: LocalDate): SyncResult = syncMutex.withLock {
        val nowMillis = System.currentTimeMillis()
        val existing = dataStore.getMealCache()

        return try {
            val today = LocalDate.now()
            val html = if (isSameWeek(targetDate, today)) {
                service.fetchCurrentWeekHtml()
            } else {
                service.fetchWeekHtmlForDate(targetDate)
            }
            val parsed = parser.parse(html)

            val updatedMap = existing.menusByDate.toMutableMap()
            val weekStart = LocalDate.parse(parsed.weekStart)
            val weekEnd = LocalDate.parse(parsed.weekEnd)

            // Replace entries within the fetched week range (preserving empty days as empty DailyMenu)
            val parsedByDate = parsed.days.associateBy { it.date }
            var cursor = weekStart
            while (!cursor.isAfter(weekEnd)) {
                val key = cursor.toString()
                updatedMap[key] = parsedByDate[key] ?: DailyMenu(
                    date = key,
                    dayOfWeekLabel = koreanDayLabel(cursor.dayOfWeek)
                )
                cursor = cursor.plusDays(1)
            }

            // Keep only +/- 21 days around today to bound cache size
            val minKeep = today.minusDays(21).toString()
            val maxKeep = today.plusDays(21).toString()
            val trimmedMap = updatedMap.filterKeys { it in minKeep..maxKeep }

            val newCache = MealCache(
                menusByDate = trimmedMap,
                lastSuccessEpochMillis = nowMillis,
                lastAttemptEpochMillis = nowMillis,
                lastError = null
            )
            dataStore.saveMealCache(newCache)
            SyncResult.Success(newCache)
        } catch (e: Exception) {
            val message = when (e) {
                is UnknownHostException,
                is ConnectException,
                is SocketTimeoutException -> "인터넷 연결이 불안정합니다. 연결 확인 후 새로고침해 주세요."
                else -> e.message?.takeIf { it.isNotBlank() } ?: "식단 정보를 불러오지 못했습니다."
            }
            val failedCache = existing.copy(
                lastAttemptEpochMillis = nowMillis,
                lastError = message
            )
            dataStore.saveMealCache(failedCache)
            SyncResult.Failure(failedCache, message)
        }
    }

    private fun isSameWeek(a: LocalDate, b: LocalDate): Boolean {
        val mondayA = a.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val mondayB = b.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return mondayA == mondayB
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
}

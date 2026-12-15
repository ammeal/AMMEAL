package com.ammeal.widget.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.util.concurrent.TimeUnit

class YonamMealService(
    private val client: OkHttpClient = defaultClient()
) {
    suspend fun fetchCurrentWeekHtml(): String {
        return fetchUrl(BASE_URL)
    }

    suspend fun fetchWeekHtmlForDate(targetDate: LocalDate): String {
        val monday = targetDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val sunday = monday.plusDays(6)
        return fetchWeekHtml(monday.toString(), sunday.toString())
    }

    suspend fun fetchWeekHtml(firstWeekDay: String, lastWeekDay: String): String {
        val url = "https://www.yonam.ac.kr/user/restaurantMenList.do".toHttpUrl()
            .newBuilder()
            .addQueryParameter("siteId", "kr")
            .addQueryParameter("configIdx", "418593")
            .addQueryParameter("firstWeekDay", firstWeekDay)
            .addQueryParameter("lastWeekDay", lastWeekDay)
            .addQueryParameter("id", "kr_050501000000")
            .build()
            .toString()
        return fetchUrl(url)
    }

    private suspend fun fetchUrl(url: String): String = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Android; AMMEAL Widget)")
            .get()
            .build()

        var lastException: IOException? = null
        repeat(2) { attempt ->
            try {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException("식단 페이지를 불러오지 못했습니다 (HTTP ${response.code})")
                    }
                    return@withContext response.body?.string()
                        ?: throw IOException("식단 페이지 응답이 비어 있습니다")
                }
            } catch (e: IOException) {
                lastException = e
                if (attempt == 0) {
                    kotlinx.coroutines.delay(1500)
                }
            }
        }
        throw lastException ?: IOException("식단 페이지를 불러오지 못했습니다.")
    }

    companion object {
        const val BASE_URL =
            "https://www.yonam.ac.kr/user/restaurantMenList.do?handle=418593&siteId=kr&id=kr_050501000000"

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }
}

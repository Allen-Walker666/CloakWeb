package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BingWallpaperItem(
    val startDate: String,
    val title: String,
    val copyright: String,
    val fullUrl: String
)

object WallpaperService {

    private const val BING_ARCHIVE_ENDPOINT =
        "https://www.bing.com/HPImageArchive.aspx?format=js&idx=0&n=8&mkt=ru-RU"
    private const val BING_HOST = "https://www.bing.com"
    private const val PICSUM_BASE_URL = "https://picsum.photos/1080/1920"

    fun todayDayKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun buildRandomPicsumUrl(seed: Long = System.currentTimeMillis()): String =
        "$PICSUM_BASE_URL?random=$seed"

    suspend fun fetchBingWallpapers(): Result<List<BingWallpaperItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(BING_ARCHIVE_ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }
            try {
                if (conn.responseCode !in 200..299) {
                    error("HTTP ${conn.responseCode}")
                }
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val root = JSONObject(body)
                val images = root.optJSONArray("images") ?: error("Нет данных Bing")
                val parsed = buildList {
                    for (i in 0 until images.length()) {
                        val obj = images.optJSONObject(i) ?: continue
                        val rawUrl = obj.optString("url", "").trim()
                        if (rawUrl.isEmpty()) continue
                        val fullUrl = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) {
                            rawUrl
                        } else {
                            BING_HOST + rawUrl
                        }
                        val title = obj.optString("title", "").trim()
                        val copyright = obj.optString("copyright", "").trim()
                        val startDate = obj.optString("startdate", "").trim()
                        add(
                            BingWallpaperItem(
                                startDate = startDate,
                                title = title.ifBlank { copyright.substringBefore("(").trim().ifBlank { "Фото дня Bing" } },
                                copyright = copyright,
                                fullUrl = fullUrl
                            )
                        )
                    }
                }
                if (parsed.isEmpty()) error("Список обоев Bing пуст")
                parsed
            } finally {
                conn.disconnect()
            }
        }
    }
}

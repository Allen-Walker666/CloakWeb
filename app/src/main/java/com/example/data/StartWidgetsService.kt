package com.example.data

import android.net.Uri
import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

enum class WeatherConditionKind {
    CLEAR,
    PARTLY_CLOUDY,
    CLOUDY,
    FOG,
    RAIN,
    SNOW,
    THUNDERSTORM
}

data class WeatherSnapshot(
    val city: String,
    val temperatureC: Int,
    val apparentTemperatureC: Int,
    val windSpeedKmh: Int,
    val weatherCode: Int,
    val conditionLabel: String,
    val kind: WeatherConditionKind,
    val detectedIp: String? = null
)

data class RssNewsItem(
    val id: String,
    val title: String,
    val link: String,
    val source: String,
    val pubDate: String
)

object StartWidgetsService {

    private const val IP_GEO_URL = "https://ipwho.is/"
    private const val OPEN_METEO_GEO_BASE = "https://geocoding-api.open-meteo.com/v1/search"
    private const val OPEN_METEO_FORECAST_BASE = "https://api.open-meteo.com/v1/forecast"
    private const val WIDGET_TOTAL_TIMEOUT_MS = 5_000L
    private const val HTTP_CONNECT_TIMEOUT_MS = 4_000
    private const val HTTP_READ_TIMEOUT_MS = 4_000

    private data class ResolvedCoords(
        val latitude: Double,
        val longitude: Double,
        val city: String,
        val ip: String? = null
    )

    suspend fun fetchWeather(cityOverride: String): Result<WeatherSnapshot> = withContext(Dispatchers.IO) {
        try {
            withTimeout(WIDGET_TOTAL_TIMEOUT_MS) {
                runCatching {
                    val coords = if (cityOverride.trim().isNotEmpty()) {
                        geocodeCity(cityOverride.trim()) ?: resolveCoordsByIp()
                    } else {
                        resolveCoordsByIp()
                    } ?: error("Не удалось определить локацию для погоды")

                    val url = "$OPEN_METEO_FORECAST_BASE?latitude=${coords.latitude}&longitude=${coords.longitude}" +
                        "&current=temperature_2m,apparent_temperature,weather_code,wind_speed_10m&timezone=auto"
                    val body = httpGetString(url) ?: error("Open-Meteo недоступен")
                    val root = JSONObject(body)
                    val current = root.optJSONObject("current") ?: error("Нет данных о погоде")
                    val temp = current.optDouble("temperature_2m", 0.0).roundToInt()
                    val feels = current.optDouble("apparent_temperature", temp.toDouble()).roundToInt()
                    val wind = current.optDouble("wind_speed_10m", 0.0).roundToInt()
                    val code = current.optInt("weather_code", 0)
                    val (label, kind) = describeWmoCode(code)

                    WeatherSnapshot(
                        city = coords.city,
                        temperatureC = temp,
                        apparentTemperatureC = feels,
                        windSpeedKmh = wind,
                        weatherCode = code,
                        conditionLabel = label,
                        kind = kind,
                        detectedIp = coords.ip
                    )
                }
            }
        } catch (_: TimeoutCancellationException) {
            Result.failure(IllegalStateException("Превышено время ожидания (5 сек)"))
        }
    }

    suspend fun fetchRssNews(rawRssUrl: String, maxItems: Int = 8): Result<List<RssNewsItem>> =
        withContext(Dispatchers.IO) {
            try {
                withTimeout(WIDGET_TOTAL_TIMEOUT_MS) {
                    runCatching {
                        val safeUrl = normalizeRssUrl(rawRssUrl)
                            ?: StartWidgetsConfig.DEFAULT_NEWS_RSS_URL
                        val xmlBody = httpGetString(safeUrl) ?: error("Не удалось загрузить RSS-ленту")
                        val parsed = parseRssOrAtom(xmlBody, maxItems)
                        if (parsed.isEmpty()) error("RSS-лента не содержит новостей")
                        parsed
                    }
                }
            } catch (_: TimeoutCancellationException) {
                Result.failure(IllegalStateException("Превышено время ожидания (5 сек)"))
            }
        }

    fun normalizeRssUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return StartWidgetsConfig.DEFAULT_NEWS_RSS_URL
        if (trimmed.contains('\n') || trimmed.contains('\r') || trimmed.contains(' ')) return null
        val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return null
        if (uri.host.isNullOrBlank()) return null
        return trimmed
    }

    private fun geocodeCity(city: String): ResolvedCoords? = runCatching {
        val url = "$OPEN_METEO_GEO_BASE?name=${Uri.encode(city)}&count=1&language=ru&format=json"
        val body = httpGetString(url) ?: return null
        val results = JSONObject(body).optJSONArray("results") ?: return null
        if (results.length() == 0) return null
        val first = results.getJSONObject(0)
        ResolvedCoords(
            latitude = first.getDouble("latitude"),
            longitude = first.getDouble("longitude"),
            city = first.optString("name", city).ifBlank { city }
        )
    }.getOrNull()

    private fun resolveCoordsByIp(): ResolvedCoords? = runCatching {
        val body = httpGetString(IP_GEO_URL) ?: return null
        val root = JSONObject(body)
        if (!root.optBoolean("success", true)) return null
        val lat = root.optDouble("latitude", Double.NaN)
        val lon = root.optDouble("longitude", Double.NaN)
        if (lat.isNaN() || lon.isNaN()) return null
        val city = root.optString("city", "").ifBlank {
            root.optString("country", "По IP")
        }
        val ip = root.optString("ip", "").ifBlank { null }
        ResolvedCoords(latitude = lat, longitude = lon, city = city, ip = ip)
    }.getOrNull()

    private fun httpGetString(urlStr: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = HTTP_CONNECT_TIMEOUT_MS
                readTimeout = HTTP_READ_TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Mozilla/5.0 (Android; Mobile) CloakWeb/1.0")
                setRequestProperty("Accept", "application/rss+xml, application/xml, application/json, text/xml, */*")
            }
            if (conn.responseCode !in 200..299) return null
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (_: Throwable) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun parseRssOrAtom(xml: String, maxItems: Int): List<RssNewsItem> {
        val items = mutableListOf<RssNewsItem>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xml))

        var insideEntry = false
        var currentTitle = ""
        var currentLink = ""
        var currentSource = ""
        var currentPubDate = ""
        var currentTag = ""

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT && items.size < maxItems) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name?.lowercase().orEmpty()
                    currentTag = tag
                    if (tag == "item" || tag == "entry") {
                        insideEntry = true
                        currentTitle = ""
                        currentLink = ""
                        currentSource = ""
                        currentPubDate = ""
                    } else if (insideEntry && tag == "link") {
                        val href = parser.getAttributeValue(null, "href")
                        if (!href.isNullOrBlank()) {
                            currentLink = href.trim()
                        }
                    }
                }

                XmlPullParser.TEXT -> {
                    if (insideEntry) {
                        val text = parser.text.orEmpty()
                        when (currentTag) {
                            "title" -> currentTitle += text
                            "link" -> if (currentLink.isBlank()) currentLink += text
                            "source" -> currentSource += text
                            "pubdate", "updated", "published" -> currentPubDate += text
                        }
                    }
                }

                XmlPullParser.END_TAG -> {
                    val tag = parser.name?.lowercase().orEmpty()
                    if ((tag == "item" || tag == "entry") && insideEntry) {
                        insideEntry = false
                        val cleanLink = currentLink.trim()
                        val cleanTitle = cleanHeadline(currentTitle.trim())
                        if (cleanTitle.isNotBlank() && (cleanLink.startsWith("http://") || cleanLink.startsWith("https://"))) {
                            val sourceName = currentSource.trim().ifBlank {
                                runCatching { Uri.parse(cleanLink).host?.removePrefix("www.") }.getOrNull().orEmpty()
                            }
                            items.add(
                                RssNewsItem(
                                    id = "${items.size}_${cleanLink.hashCode()}",
                                    title = cleanTitle,
                                    link = cleanLink,
                                    source = sourceName,
                                    pubDate = formatShortPubDate(currentPubDate.trim())
                                )
                            )
                        }
                    }
                    currentTag = ""
                }
            }
            eventType = parser.next()
        }
        return items
    }

    private fun cleanHeadline(raw: String): String = raw
        .replace(Regex("<[^>]+>"), " ")
        .replace("&quot;", "\"")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&#39;", "'")
        .replace("&nbsp;", " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    private fun formatShortPubDate(raw: String): String {
        if (raw.isBlank()) return ""
        val timeMatch = Regex("\\b(\\d{2}:\\d{2})\\b").find(raw)
        return timeMatch?.groupValues?.getOrNull(1) ?: raw.take(16)
    }

    private fun describeWmoCode(code: Int): Pair<String, WeatherConditionKind> = when (code) {
        0 -> "Ясно" to WeatherConditionKind.CLEAR
        1, 2 -> "Переменная облачность" to WeatherConditionKind.PARTLY_CLOUDY
        3 -> "Пасмурно" to WeatherConditionKind.CLOUDY
        45, 48 -> "Туман" to WeatherConditionKind.FOG
        51, 53, 55, 56, 57 -> "Морось" to WeatherConditionKind.RAIN
        61, 63, 65, 66, 67, 80, 81, 82 -> "Дождь" to WeatherConditionKind.RAIN
        71, 73, 75, 77, 85, 86 -> "Снег" to WeatherConditionKind.SNOW
        95, 96, 99 -> "Гроза" to WeatherConditionKind.THUNDERSTORM
        else -> "Облачно" to WeatherConditionKind.PARTLY_CLOUDY
    }
}

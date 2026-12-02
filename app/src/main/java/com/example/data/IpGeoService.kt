package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

data class IpGeoResult(
    val ip: String,
    val countryCode: String,
    val countryNameEn: String,
    val timezoneId: String,
    val jsTimezoneOffsetMinutes: Int,
    val city: String = "",
    val isp: String = "",
    val flagEmoji: String = ""
)

object IpGeoService {
    private const val ENDPOINT = "https://ipwho.is/"

    private fun countryCodeToFlag(code: String): String {
        val clean = code.trim().uppercase()
        if (clean.length != 2 || !clean[0].isLetter() || !clean[1].isLetter()) return "🌐"
        val first = Character.codePointAt(clean, 0) - 0x41 + 0x1F1E6
        val second = Character.codePointAt(clean, 1) - 0x41 + 0x1F1E6
        return String(Character.toChars(first)) + String(Character.toChars(second))
    }

    suspend fun fetchCurrentGeo(): Result<IpGeoResult> = withContext(Dispatchers.IO) {
        runCatching {
            val connection = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "CloakWeb/1.0")
            }
            try {
                val statusCode = connection.responseCode
                val stream = if (statusCode in 200..299) {
                    connection.inputStream
                } else {
                    connection.errorStream
                } ?: error("Пустой ответ от сервера ($statusCode)")

                val body = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
                if (statusCode !in 200..299) {
                    error("HTTP $statusCode")
                }

                val json = JSONObject(body)
                if (!json.optBoolean("success", true)) {
                    val msg = json.optString("message", "Не удалось определить IP")
                    error(msg)
                }

                val ip = json.optString("ip", "").trim()
                val countryCode = json.optString("country_code", "").trim().uppercase()
                val countryNameEn = json.optString("country", "").trim()
                val city = json.optString("city", "").trim()
                val connectionObj = json.optJSONObject("connection")
                val isp = connectionObj?.optString("isp", "")?.trim()
                    ?.ifBlank { connectionObj.optString("org", "").trim() }
                    .orEmpty()
                val flagObj = json.optJSONObject("flag")
                val flagEmoji = flagObj?.optString("emoji", "")?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?: countryCodeToFlag(countryCode)

                val tzObj = json.optJSONObject("timezone")
                val timezoneId = tzObj?.optString("id", "")?.trim().orEmpty()
                val offsetSeconds = tzObj?.optInt("offset", 0) ?: 0
                // JS Date.prototype.getTimezoneOffset() uses inverted sign in minutes (UTC+1 => -60)
                val jsOffsetMinutes = -(offsetSeconds / 60)

                if (ip.isEmpty() || countryCode.length != 2) {
                    error("Некорректный формат ответа ipwho.is")
                }

                IpGeoResult(
                    ip = ip,
                    countryCode = countryCode,
                    countryNameEn = countryNameEn.ifBlank { countryCode },
                    timezoneId = timezoneId.ifBlank { "UTC" },
                    jsTimezoneOffsetMinutes = jsOffsetMinutes,
                    city = city,
                    isp = isp,
                    flagEmoji = flagEmoji
                )
            } finally {
                connection.disconnect()
            }
        }
    }
}

package com.example.data

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

data class AiChatMessage(
    val id: String = java.util.UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String
)

sealed interface GeminiResult {
    data class Success(val text: String) : GeminiResult
    data object MissingApiKey : GeminiResult
    data class RegionBlocked403(val detail: String) : GeminiResult
    data class InvalidKey(val detail: String) : GeminiResult
    data class Failure(val code: Int?, val message: String) : GeminiResult
}

object GeminiApiClient {
    private const val CONNECT_TIMEOUT_MS = 20_000
    private const val READ_TIMEOUT_MS = 90_000
    private const val MAX_PAGE_TEXT_CHARS = 24_000

    fun isYouTubeUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return false
        val host = uri.host?.lowercase() ?: return false
        return host == "youtube.com" ||
            host.endsWith(".youtube.com") ||
            host == "youtu.be" ||
            host.endsWith(".youtu.be")
    }

    fun normalizeBaseUrl(raw: String): String? {
        val cleaned = raw.trim().trimEnd('/')
        if (cleaned.isEmpty()) return AiModelOption.DEFAULT_BASE_URL
        if (cleaned.contains('\n') || cleaned.contains('\r') || cleaned.contains(' ')) return null
        val uri = runCatching { Uri.parse(cleaned) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase()
        if (scheme != "https" && scheme != "http") return null
        if (uri.host.isNullOrBlank()) return null
        return cleaned
    }

    suspend fun summarizePage(
        apiKey: String,
        model: String,
        baseUrl: String,
        pageTitle: String,
        pageUrl: String,
        pageText: String
    ): GeminiResult {
        val trimmedText = pageText.trim().take(MAX_PAGE_TEXT_CHARS)
        val prompt = buildString {
            append("Ты — встроенный ИИ-помощник мобильного браузера CloakWeb. ")
            append("Сделай краткую, понятную и хорошо структурированную выжимку следующей веб-страницы тезисами на русском языке. ")
            append("Выдели главную мысль и 4–7 ключевых пунктов.\n\n")
            if (pageTitle.isNotBlank()) append("Заголовок: ").append(pageTitle).append("\n")
            if (pageUrl.isNotBlank()) append("URL: ").append(pageUrl).append("\n\n")
            append("Текст страницы:\n")
            append(trimmedText)
        }
        val payload = JSONObject().apply {
            put("contents", JSONArray().put(
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))
            ))
        }
        return executeGenerateContent(apiKey, model, baseUrl, payload)
    }

    suspend fun summarizeYouTubeVideo(
        apiKey: String,
        model: String,
        baseUrl: String,
        youtubeUrl: String
    ): GeminiResult {
        val fileDataPart = JSONObject().put(
            "fileData",
            JSONObject().apply {
                put("mimeType", "video/mp4")
                put("fileUri", youtubeUrl)
            }
        )
        val textPart = JSONObject().put(
            "text",
            "Сделай подробный и структурированный пересказ этого видео на русском языке. " +
                "Добавь краткое вступление, ключевые тезисы с таймкодами в формате MM:SS и короткий вывод в конце."
        )
        val parts = JSONArray().put(fileDataPart).put(textPart)
        val payload = JSONObject().apply {
            put("contents", JSONArray().put(JSONObject().put("parts", parts)))
        }
        return executeGenerateContent(apiKey, model, baseUrl, payload)
    }

    suspend fun translatePageToRussian(
        apiKey: String,
        model: String,
        baseUrl: String,
        pageTitle: String,
        pageText: String
    ): GeminiResult {
        val trimmedText = pageText.trim().take(MAX_PAGE_TEXT_CHARS)
        val prompt = buildString {
            append("Переведи основной текст этой веб-страницы на естественный, грамотный русский язык. ")
            append("Сохраняй структуру абзацев и списков, пропусти навигационный мусор и рекламу.\n\n")
            if (pageTitle.isNotBlank()) append("Заголовок: ").append(pageTitle).append("\n\n")
            append(trimmedText)
        }
        val payload = JSONObject().apply {
            put("contents", JSONArray().put(
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))
            ))
        }
        return executeGenerateContent(apiKey, model, baseUrl, payload)
    }

    suspend fun askAboutPage(
        apiKey: String,
        model: String,
        baseUrl: String,
        pageTitle: String,
        pageUrl: String,
        pageText: String,
        history: List<AiChatMessage>,
        question: String
    ): GeminiResult {
        val contents = JSONArray()
        val isYouTube = isYouTubeUrl(pageUrl)

        val contextParts = JSONArray()
        if (isYouTube) {
            contextParts.put(
                JSONObject().put(
                    "fileData",
                    JSONObject().apply {
                        put("mimeType", "video/mp4")
                        put("fileUri", pageUrl)
                    }
                )
            )
            contextParts.put(
                JSONObject().put(
                    "text",
                    "Ты — ИИ-помощник CloakWeb. Отвечай на русском языке по содержимому этого YouTube-видео " +
                        "и открытой страницы ($pageTitle). Если полезно, указывай таймкоды MM:SS."
                )
            )
        } else {
            val trimmedText = pageText.trim().take(MAX_PAGE_TEXT_CHARS)
            contextParts.put(
                JSONObject().put(
                    "text",
                    "Ты — ИИ-помощник CloakWeb. Отвечай на русском языке, опираясь на содержимое текущей вкладки.\n" +
                        "Заголовок: $pageTitle\nURL: $pageUrl\n\nСодержимое страницы:\n$trimmedText"
                )
            )
        }

        contents.put(
            JSONObject().apply {
                put("role", "user")
                put("parts", contextParts)
            }
        )
        contents.put(
            JSONObject().apply {
                put("role", "model")
                put(
                    "parts",
                    JSONArray().put(
                        JSONObject().put("text", "Понял, я изучил содержимое страницы и готов отвечать на вопросы.")
                    )
                )
            }
        )

        // Include recent conversation turns for natural follow-up questions
        history.takeLast(8).forEach { msg ->
            contents.put(
                JSONObject().apply {
                    put("role", if (msg.isUser) "user" else "model")
                    put("parts", JSONArray().put(JSONObject().put("text", msg.text)))
                }
            )
        }

        contents.put(
            JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().put(JSONObject().put("text", question.trim())))
            }
        )

        val payload = JSONObject().put("contents", contents)
        return executeGenerateContent(apiKey, model, baseUrl, payload)
    }

    private suspend fun executeGenerateContent(
        apiKey: String,
        model: String,
        baseUrl: String,
        payload: JSONObject
    ): GeminiResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext GeminiResult.MissingApiKey
        }

        val normalizedBase = normalizeBaseUrl(baseUrl)
            ?: return@withContext GeminiResult.Failure(
                code = null,
                message = "Некорректный Custom Base URL. Проверьте адрес в Настройках."
            )

        val safeModel = model.trim().ifBlank { AiModelOption.GEMINI_3_5_FLASH_LITE.id }
            .replace(Regex("[^A-Za-z0-9._-]"), "")
        val endpoint = "$normalizedBase/v1beta/models/$safeModel:generateContent"

        var connection: HttpURLConnection? = null
        try {
            connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                doInput = true
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("x-goog-api-key", cleanKey)
            }

            OutputStreamWriter(connection.outputStream, StandardCharsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }

            val statusCode = connection.responseCode
            val stream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.let { input ->
                BufferedReader(InputStreamReader(input, StandardCharsets.UTF_8)).use { it.readText() }
            }.orEmpty()

            if (statusCode in 200..299) {
                val parsedText = extractCandidateText(body)
                if (parsedText.isNullOrBlank()) {
                    GeminiResult.Failure(statusCode, "ИИ вернул пустой ответ. Попробуйте переформулировать запрос.")
                } else {
                    GeminiResult.Success(parsedText)
                }
            } else {
                val errorMessage = extractApiErrorMessage(body)
                val lowerBody = (body + " " + errorMessage).lowercase()
                when {
                    statusCode == 403 ||
                        lowerBody.contains("user location is not supported") ||
                        lowerBody.contains("location is not supported") ||
                        lowerBody.contains("region") -> {
                        GeminiResult.RegionBlocked403(errorMessage.ifBlank { "HTTP 403" })
                    }

                    statusCode == 401 ||
                        lowerBody.contains("api_key_invalid") ||
                        lowerBody.contains("api key not valid") -> {
                        GeminiResult.InvalidKey(errorMessage.ifBlank { "HTTP $statusCode" })
                    }

                    else -> {
                        GeminiResult.Failure(
                            code = statusCode,
                            message = errorMessage.ifBlank { "Ошибка сервера Gemini (HTTP $statusCode)" }
                        )
                    }
                }
            }
        } catch (e: Exception) {
            GeminiResult.Failure(
                code = null,
                message = e.localizedMessage?.take(180) ?: "Сетевая ошибка при подключении к Gemini API"
            )
        } finally {
            connection?.disconnect()
        }
    }

    private fun extractCandidateText(responseBody: String): String? = runCatching {
        val root = JSONObject(responseBody)
        val candidates = root.optJSONArray("candidates") ?: return null
        if (candidates.length() == 0) return null
        val content = candidates.getJSONObject(0).optJSONObject("content") ?: return null
        val parts = content.optJSONArray("parts") ?: return null
        buildString {
            for (i in 0 until parts.length()) {
                val t = parts.optJSONObject(i)?.optString("text", "").orEmpty()
                if (t.isNotEmpty()) {
                    if (isNotEmpty()) append("\n")
                    append(t)
                }
            }
        }.trim()
    }.getOrNull()

    private fun extractApiErrorMessage(responseBody: String): String = runCatching {
        val root = JSONObject(responseBody)
        val err = root.optJSONObject("error")
        err?.optString("message", "").orEmpty().trim()
    }.getOrDefault("")
}

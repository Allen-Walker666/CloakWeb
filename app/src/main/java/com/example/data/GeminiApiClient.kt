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
    val text: String,
    val suggestedQueries: List<String> = emptyList()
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
    private const val MAX_PAGE_TEXT_CHARS = 18_000
    private const val POLLINATIONS_OPENAI_URL = "https://text.pollinations.ai/openai"
    private const val POLLINATIONS_FALLBACK_BASE = "https://text.pollinations.ai/"

    val CLOAKWEB_SETTINGS_SYSTEM_PROMPT = """
        Ты — встроенный эксперт-помощник по настройкам приватного мобильного браузера CloakWeb на движке Mozilla GeckoView.
        Твоя задача — кратко, конкретно и по шагам объяснять пользователю, какие настройки и функции CloakWeb включить под его задачу.
        Что умеет CloakWeb:
        1. Движок Mozilla GeckoView с нативной защитой от отслеживания (ContentBlocking Anti-Tracking) и изоляцией сторонних cookies.
        2. Изолированные контейнеры профилей (раздел «Профили»): каждый профиль имеет свой contextId (отдельные cookies, кэш и localStorage), User-Agent (Телефон / ПК, Chrome / Safari / Firefox / Edge), язык и часовой пояс. Переключение профиля не стирает другие контейнеры.
        3. Автосинхронизация с IP/VPN («Авто по IP / VPN» в Профилях и опция «Автоматически определять страну при запуске» в Настройках): подстраивает регион, язык и часовой пояс под текущий VPN-сервер.
        4. Нативный режим ПК («Версия для ПК» в меню страницы или Настройках): включает десктопный viewport и User-Agent.
        5. Поддержка about:config и privacy.resistFingerprinting (слои антидетекта WebGL, Canvas, WebRTC в «Расширенных настройках антидетекта»).
        6. Вкладки «Инкогнито (Призрак)» на базе нативного Private Browsing в GeckoView — не пишут историю и изолированы от обычных вкладок.
        7. Защита приложения: PIN-код + биометрия и «Скрывать экран в списке приложений» (FLAG_SECURE).
        8. Кастомизация: Галерея фонов (Фото дня Bing с автообновлением, случайные HD Picsum, фото из галереи, AMOLED/градиенты, затемнение и Glassmorphism), Конструктор виджетов (Часы, Погода Open-Meteo, RSS-новости, Табло закладок), адресная строка снизу и настройка кнопок панели.
        9. ИИ-помощник с 3 провайдерами: Бесплатный встроенный без ключа (Pollinations), Google Gemini API и OpenAI-совместимые провайдеры (Groq / OpenRouter / свой сервер).
        Отвечай структурированно на русском языке (3–6 коротких шагов или пунктов).
    """.trimIndent()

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

    fun providerDisplayLabel(settings: BrowserSettings): String = when (settings.aiProvider) {
        AiProvider.POLLINATIONS_FREE -> "Бесплатный ИИ (Pollinations)"
        AiProvider.GEMINI -> "Gemini • ${settings.aiModel}"
        AiProvider.OPENAI_COMPATIBLE -> "OpenAI • ${settings.openAiModel.ifBlank { AiModelOption.DEFAULT_OPENAI_MODEL }}"
    }

    fun providerRequiresKey(settings: BrowserSettings): Boolean = when (settings.aiProvider) {
        AiProvider.POLLINATIONS_FREE -> false
        AiProvider.GEMINI -> settings.geminiApiKey.isBlank()
        AiProvider.OPENAI_COMPATIBLE -> settings.openAiApiKey.isBlank()
    }

    // ---- Mode 1: AI Search & Quick Answer ----
    suspend fun aiSearchAndAnswer(
        settings: BrowserSettings,
        history: List<AiChatMessage>,
        query: String
    ): GeminiResult {
        val systemPrompt = """
            Ты — умный ИИ-поисковик браузера CloakWeb.
            Дай чёткий, точный и полезный ответ на вопрос пользователя на русском языке (коротко и по делу).
            В самом конце ответа ОБЯЗАТЕЛЬНО добавь блок с 3 короткими поисковыми запросами для углубления темы строго в формате:
            [ПОИСК]: запрос 1 | запрос 2 | запрос 3
        """.trimIndent()
        return dispatchWithProvider(
            settings = settings,
            systemPrompt = systemPrompt,
            history = history,
            userPrompt = query.trim()
        )
    }

    fun parseSuggestedQueries(rawResponse: String): Pair<String, List<String>> {
        val regex = Regex("\\[ПОИСК\\]\\s*:\\s*(.+)$", setOf(RegexOption.MULTILINE, RegexOption.IGNORE_CASE))
        val match = regex.find(rawResponse) ?: return rawResponse.trim() to emptyList()
        val queries = match.groupValues.getOrNull(1)
            ?.split('|')
            ?.map { it.trim().trim('"', '«', '»', '.') }
            ?.filter { it.length >= 2 }
            ?.take(4)
            .orEmpty()
        val cleanText = rawResponse.removeRange(match.range).trim()
        return cleanText to queries
    }

    // ---- Mode 2: CloakWeb Settings Helper ----
    suspend fun askCloakWebHelper(
        settings: BrowserSettings,
        activeProfile: DeviceProfile?,
        history: List<AiChatMessage>,
        question: String
    ): GeminiResult {
        val stateContext = buildString {
            appendLine("Текущее состояние CloakWeb пользователя:")
            appendLine("- Профиль/контейнер: ${activeProfile?.label ?: "не выбран"} (${activeProfile?.locale?.countryName ?: ""})")
            appendLine("- Режим ПК: ${if (settings.desktopMode) "Включён" else "Выключен"}")
            appendLine("- Блокировка трекеров (Anti-Tracking): ${if (settings.adBlockEnabled) "Вкл" else "Выкл"}")
            appendLine("- Блокировка сторонних cookies: ${if (settings.blockThirdPartyCookies) "Вкл" else "Выкл"}")
            appendLine("- Защита WebRTC: ${if (activeProfile?.layers?.webRtcProtection == true) "Вкл" else "Выкл"}")
            appendLine("- Принудительная тёмная тема сайтов: ${if (settings.forceDarkWebPages) "Вкл" else "Выкл"}")
            appendLine("- Блокировка PIN: ${if (settings.appLockEnabled) "Вкл" else "Выкл"}")
        }
        return dispatchWithProvider(
            settings = settings,
            systemPrompt = "$CLOAKWEB_SETTINGS_SYSTEM_PROMPT\n\n$stateContext",
            history = history,
            userPrompt = question.trim()
        )
    }

    // ---- Mode 3: Page Summary, Translation & Chat ----
    suspend fun summarizePageWithProvider(
        settings: BrowserSettings,
        pageTitle: String,
        pageUrl: String,
        pageText: String
    ): GeminiResult {
        val trimmedText = pageText.trim().take(MAX_PAGE_TEXT_CHARS)
        val prompt = buildString {
            append("Сделай краткую, понятную и хорошо структурированную выжимку следующей веб-страницы тезисами на русском языке. ")
            append("Выдели главную мысль и 4–7 ключевых пунктов.\n\n")
            if (pageTitle.isNotBlank()) append("Заголовок: ").append(pageTitle).append("\n")
            if (pageUrl.isNotBlank()) append("URL: ").append(pageUrl).append("\n\n")
            append("Текст страницы:\n")
            append(trimmedText)
        }
        return dispatchWithProvider(
            settings = settings,
            systemPrompt = "Ты — встроенный ИИ-помощник мобильного браузера CloakWeb. Отвечай чётко на русском языке.",
            history = emptyList(),
            userPrompt = prompt
        )
    }

    suspend fun translatePageWithProvider(
        settings: BrowserSettings,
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
        return dispatchWithProvider(
            settings = settings,
            systemPrompt = "Ты — профессиональный переводчик браузера CloakWeb. Переводи точно и естественно на русский язык.",
            history = emptyList(),
            userPrompt = prompt
        )
    }

    /**
     * Translates a batch of DOM text-node strings into Russian using the currently connected AI
     * provider (Pollinations, Gemini, or OpenAI-compatible). Returns a list matching [batch].size,
     * or null if the provider is unconfigured, failed, or returned malformed output.
     */
    suspend fun translateBatchWithProvider(
        settings: BrowserSettings,
        batch: List<String>
    ): List<String>? {
        if (batch.isEmpty()) return emptyList()
        if (providerRequiresKey(settings)) return null
        val inputArray = JSONArray().apply { batch.forEach { put(it) } }
        val prompt = buildString {
            appendLine("Переведи каждый элемент JSON-массива на естественный, грамотный русский язык.")
            appendLine("Верни ТОЛЬКО валидный JSON-массив строк ровно той же длины (${batch.size}), в том же порядке, без комментариев и markdown.")
            appendLine("Если строка уже на русском языке, имя бренда или технический код — оставь её без изменений.")
            append(inputArray.toString())
        }
        val result = dispatchWithProvider(
            settings = settings,
            systemPrompt = "Ты — точный движок перевода веб-интерфейсов на русский язык. Отвечай строго валидным JSON-массивом строк той же длины.",
            history = emptyList(),
            userPrompt = prompt
        )
        val raw = (result as? GeminiResult.Success)?.text?.trim() ?: return null
        val cleaned = raw
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val jsonSlice = run {
            val start = cleaned.indexOf('[')
            val end = cleaned.lastIndexOf(']')
            if (start >= 0 && end > start) cleaned.substring(start, end + 1) else cleaned
        }
        return runCatching {
            val arr = JSONArray(jsonSlice)
            if (arr.length() != batch.size) return@runCatching null
            List(arr.length()) { idx -> arr.optString(idx, batch[idx]).ifBlank { batch[idx] } }
        }.getOrNull()
    }

    suspend fun askAboutPageWithProvider(
        settings: BrowserSettings,
        pageTitle: String,
        pageUrl: String,
        pageText: String,
        history: List<AiChatMessage>,
        question: String
    ): GeminiResult {
        if (settings.aiProvider == AiProvider.GEMINI) {
            return askAboutPage(
                apiKey = settings.geminiApiKey,
                model = settings.aiModel,
                baseUrl = settings.aiBaseUrl,
                pageTitle = pageTitle,
                pageUrl = pageUrl,
                pageText = pageText,
                history = history,
                question = question
            )
        }
        val trimmedText = pageText.trim().take(MAX_PAGE_TEXT_CHARS)
        val systemPrompt = buildString {
            appendLine("Ты — ИИ-помощник CloakWeb. Отвечай на русском языке, опираясь на содержимое текущей веб-страницы.")
            if (pageTitle.isNotBlank()) appendLine("Заголовок: $pageTitle")
            if (pageUrl.isNotBlank()) appendLine("URL: $pageUrl")
            if (trimmedText.isNotBlank()) {
                appendLine()
                appendLine("Текст страницы:")
                append(trimmedText)
            }
        }
        return dispatchWithProvider(
            settings = settings,
            systemPrompt = systemPrompt,
            history = history,
            userPrompt = question.trim()
        )
    }

    // ---- Mode 4: YouTube Video Summary ----
    suspend fun summarizeYouTubeWithProvider(
        settings: BrowserSettings,
        youtubeUrl: String,
        fallbackPageTitle: String = ""
    ): GeminiResult {
        if (settings.aiProvider == AiProvider.GEMINI && settings.geminiApiKey.isNotBlank()) {
            return summarizeYouTubeVideo(
                apiKey = settings.geminiApiKey,
                model = settings.aiModel,
                baseUrl = settings.aiBaseUrl,
                youtubeUrl = youtubeUrl
            )
        }
        val meta = fetchYouTubeMetadata(youtubeUrl)
        val prompt = buildString {
            appendLine("Сделай подробный и структурированный конспект этого YouTube-видео на русском языке.")
            appendLine("Выдели главную тему, ключевые разделы и тезисы (с таймкодами, если они есть в описании) и короткий вывод.")
            appendLine()
            appendLine("Ссылка на видео: $youtubeUrl")
            val effectiveTitle = meta?.title?.ifBlank { fallbackPageTitle } ?: fallbackPageTitle
            if (effectiveTitle.isNotBlank()) appendLine("Название: $effectiveTitle")
            if (!meta?.author.isNullOrBlank()) appendLine("Канал: ${meta?.author}")
            if (!meta?.description.isNullOrBlank()) {
                appendLine()
                appendLine("Описание и главы видео:")
                appendLine(meta?.description?.take(6000))
            }
        }
        return dispatchWithProvider(
            settings = settings,
            systemPrompt = "Ты — ИИ-аналитик видео в браузере CloakWeb. Делай структурированные конспекты видео на русском языке.",
            history = emptyList(),
            userPrompt = prompt
        )
    }

    private data class YouTubeMeta(
        val title: String,
        val author: String,
        val description: String
    )

    private suspend fun fetchYouTubeMetadata(youtubeUrl: String): YouTubeMeta? = withContext(Dispatchers.IO) {
        runCatching {
            var title = ""
            var author = ""
            var description = ""

            // 1. Fast oEmbed lookup (reliable title + channel author)
            runCatching {
                val oembedUrl = "https://www.youtube.com/oembed?url=${Uri.encode(youtubeUrl)}&format=json"
                val conn = (URL(oembedUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 6_000
                    readTimeout = 8_000
                    setRequestProperty("User-Agent", "Mozilla/5.0")
                }
                try {
                    if (conn.responseCode in 200..299) {
                        val json = JSONObject(conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
                        title = json.optString("title", "").trim()
                        author = json.optString("author_name", "").trim()
                    }
                } finally {
                    conn.disconnect()
                }
            }

            // 2. Try extracting shortDescription / chapters from YouTube watch page HTML
            runCatching {
                val conn = (URL(youtubeUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 7_000
                    readTimeout = 9_000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)")
                    setRequestProperty("Accept-Language", "ru-RU,ru;q=0.9,en;q=0.8")
                }
                try {
                    if (conn.responseCode in 200..299) {
                        val html = conn.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                            val buf = CharArray(180_000)
                            val n = reader.read(buf)
                            if (n > 0) String(buf, 0, n) else ""
                        }
                        val shortDescMatch = Regex("\"shortDescription\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").find(html)
                        if (shortDescMatch != null) {
                            val rawEscaped = shortDescMatch.groupValues[1]
                            description = runCatching {
                                JSONObject("{\"d\":\"$rawEscaped\"}").getString("d")
                            }.getOrDefault(rawEscaped.replace("\\n", "\n"))
                        } else {
                            val metaMatch = Regex(
                                "<meta\\s+name=\"description\"\\s+content=\"([^\"]+)\"",
                                RegexOption.IGNORE_CASE
                            ).find(html)
                            if (metaMatch != null) {
                                description = metaMatch.groupValues[1]
                            }
                        }
                    }
                } finally {
                    conn.disconnect()
                }
            }

            if (title.isBlank() && description.isBlank()) null
            else YouTubeMeta(title = title, author = author, description = description)
        }.getOrNull()
    }

    // ---- Multi-Provider Dispatcher ----
    private suspend fun dispatchWithProvider(
        settings: BrowserSettings,
        systemPrompt: String,
        history: List<AiChatMessage>,
        userPrompt: String
    ): GeminiResult = when (settings.aiProvider) {
        AiProvider.POLLINATIONS_FREE -> executePollinationsWithFallback(
            systemPrompt = systemPrompt,
            history = history,
            userPrompt = userPrompt
        )

        AiProvider.GEMINI -> executeGeminiChat(
            apiKey = settings.geminiApiKey,
            model = settings.aiModel,
            baseUrl = settings.aiBaseUrl,
            systemPrompt = systemPrompt,
            history = history,
            userPrompt = userPrompt
        )

        AiProvider.OPENAI_COMPATIBLE -> executeOpenAiCompatible(
            baseUrl = settings.openAiBaseUrl,
            apiKey = settings.openAiApiKey,
            model = settings.openAiModel,
            systemPrompt = systemPrompt,
            history = history,
            userPrompt = userPrompt
        )
    }

    private suspend fun executePollinationsWithFallback(
        systemPrompt: String,
        history: List<AiChatMessage>,
        userPrompt: String
    ): GeminiResult = withContext(Dispatchers.IO) {
        // Primary: POST https://text.pollinations.ai/openai (OpenAI-compatible JSON)
        val messagesArr = buildOpenAiMessagesArray(systemPrompt, history, userPrompt)
        val payload = JSONObject().apply {
            put("model", "openai")
            put("messages", messagesArr)
            put("temperature", 0.5)
        }

        val primaryResult = postOpenAiJson(
            endpoint = POLLINATIONS_OPENAI_URL,
            apiKey = null,
            payload = payload
        )
        if (primaryResult is GeminiResult.Success) {
            return@withContext primaryResult
        }

        // Automatic fallback: GET https://text.pollinations.ai/<prompt>
        val compactPrompt = buildString {
            if (systemPrompt.isNotBlank()) {
                append(systemPrompt.take(1200))
                append("\n\n")
            }
            history.takeLast(4).forEach { msg ->
                append(if (msg.isUser) "Пользователь: " else "ИИ: ")
                appendLine(msg.text.take(400))
            }
            append("Пользователь: ")
            append(userPrompt.take(3200))
        }
        var fallbackConn: HttpURLConnection? = null
        try {
            val encoded = Uri.encode(compactPrompt)
            val fallbackUrl = "$POLLINATIONS_FALLBACK_BASE$encoded?model=openai"
            fallbackConn = (URL(fallbackUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "text/plain, */*")
                setRequestProperty("User-Agent", "CloakWeb/1.0")
            }
            val code = fallbackConn.responseCode
            val stream = if (code in 200..299) fallbackConn.inputStream else fallbackConn.errorStream
            val text = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty().trim()
            if (code in 200..299 && text.isNotBlank()) {
                GeminiResult.Success(text)
            } else {
                primaryResult
            }
        } catch (e: Exception) {
            if (primaryResult is GeminiResult.Failure) primaryResult
            else GeminiResult.Failure(null, e.localizedMessage?.take(180) ?: "Не удалось связаться с бесплатным ИИ-шлюзом")
        } finally {
            fallbackConn?.disconnect()
        }
    }

    private suspend fun executeOpenAiCompatible(
        baseUrl: String,
        apiKey: String,
        model: String,
        systemPrompt: String,
        history: List<AiChatMessage>,
        userPrompt: String
    ): GeminiResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext GeminiResult.MissingApiKey
        }
        val normalizedBase = normalizeBaseUrl(baseUrl)
            ?: return@withContext GeminiResult.Failure(
                code = null,
                message = "Некорректный Base URL OpenAI-провайдера. Проверьте Настройки."
            )
        val endpoint = if (normalizedBase.endsWith("/chat/completions", ignoreCase = true)) {
            normalizedBase
        } else {
            "$normalizedBase/chat/completions"
        }
        val safeModel = model.trim().ifBlank { AiModelOption.DEFAULT_OPENAI_MODEL }
        val payload = JSONObject().apply {
            put("model", safeModel)
            put("messages", buildOpenAiMessagesArray(systemPrompt, history, userPrompt))
            put("temperature", 0.5)
        }
        postOpenAiJson(endpoint = endpoint, apiKey = cleanKey, payload = payload)
    }

    private fun buildOpenAiMessagesArray(
        systemPrompt: String,
        history: List<AiChatMessage>,
        userPrompt: String
    ): JSONArray {
        val arr = JSONArray()
        if (systemPrompt.isNotBlank()) {
            arr.put(JSONObject().apply {
                put("role", "system")
                put("content", systemPrompt)
            })
        }
        history.takeLast(8).forEach { msg ->
            arr.put(JSONObject().apply {
                put("role", if (msg.isUser) "user" else "assistant")
                put("content", msg.text)
            })
        }
        arr.put(JSONObject().apply {
            put("role", "user")
            put("content", userPrompt)
        })
        return arr
    }

    private fun postOpenAiJson(
        endpoint: String,
        apiKey: String?,
        payload: JSONObject
    ): GeminiResult {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                doInput = true
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Accept", "application/json, text/plain")
                setRequestProperty("User-Agent", "CloakWeb/1.0")
                if (!apiKey.isNullOrBlank()) {
                    setRequestProperty("Authorization", "Bearer $apiKey")
                }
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
                val parsed = extractOpenAiChoiceText(body) ?: body.trim().takeIf {
                    it.isNotBlank() && !it.startsWith("{")
                }
                if (parsed.isNullOrBlank()) {
                    GeminiResult.Failure(statusCode, "ИИ вернул пустой ответ. Попробуйте ещё раз.")
                } else {
                    GeminiResult.Success(parsed)
                }
            } else {
                val errMsg = extractApiErrorMessage(body)
                when (statusCode) {
                    401 -> GeminiResult.InvalidKey(errMsg.ifBlank { "HTTP 401" })
                    403 -> GeminiResult.RegionBlocked403(errMsg.ifBlank { "HTTP 403" })
                    else -> GeminiResult.Failure(
                        code = statusCode,
                        message = errMsg.ifBlank { "Ошибка ИИ-сервера (HTTP $statusCode)" }
                    )
                }
            }
        } catch (e: Exception) {
            GeminiResult.Failure(
                code = null,
                message = e.localizedMessage?.take(180) ?: "Сетевая ошибка при подключении к ИИ"
            )
        } finally {
            connection?.disconnect()
        }
    }

    private fun extractOpenAiChoiceText(body: String): String? = runCatching {
        val root = JSONObject(body)
        val choices = root.optJSONArray("choices") ?: return null
        if (choices.length() == 0) return null
        val first = choices.getJSONObject(0)
        val message = first.optJSONObject("message")
        message?.optString("content", "")?.trim()?.ifBlank { null }
            ?: first.optString("text", "").trim().ifBlank { null }
    }.getOrNull()

    private suspend fun executeGeminiChat(
        apiKey: String,
        model: String,
        baseUrl: String,
        systemPrompt: String,
        history: List<AiChatMessage>,
        userPrompt: String
    ): GeminiResult {
        val contents = JSONArray()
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
                put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
            }
        )
        val payload = JSONObject().apply {
            if (systemPrompt.isNotBlank()) {
                put(
                    "systemInstruction",
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
                )
            }
            put("contents", contents)
        }
        return executeGenerateContent(apiKey, model, baseUrl, payload)
    }

    // ---- Legacy / Direct Gemini Methods (kept for PageTranslatorEngine & Gemini YouTube native support) ----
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

package com.example.data

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.security.SecureRandom
import java.util.Locale
import java.util.UUID

data class TempAccountRecord(
    val id: String = UUID.randomUUID().toString(),
    val siteDomain: String = "",
    val email: String,
    val password: String,
    val firstName: String,
    val lastName: String,
    val username: String,
    val containerProfileId: String,
    val mailTmAccountId: String = "",
    val mailTmToken: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    val fullName: String
        get() = listOf(firstName, lastName).filter { it.isNotBlank() }.joinToString(" ")

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("siteDomain", siteDomain)
        put("email", email)
        put("password", password)
        put("firstName", firstName)
        put("lastName", lastName)
        put("username", username)
        put("containerProfileId", containerProfileId)
        put("mailTmAccountId", mailTmAccountId)
        put("mailTmToken", mailTmToken)
        put("createdAtMillis", createdAtMillis)
    }

    companion object {
        fun fromJson(obj: JSONObject): TempAccountRecord? = runCatching {
            val email = obj.optString("email", "").trim()
            val password = obj.optString("password", "")
            val containerId = obj.optString("containerProfileId", "").trim()
            if (email.isBlank() || password.isBlank() || containerId.isBlank()) return@runCatching null
            TempAccountRecord(
                id = obj.optString("id", UUID.randomUUID().toString()).ifBlank { UUID.randomUUID().toString() },
                siteDomain = obj.optString("siteDomain", "").trim(),
                email = email,
                password = password,
                firstName = obj.optString("firstName", "Alex").ifBlank { "Alex" },
                lastName = obj.optString("lastName", "Mercer").ifBlank { "Mercer" },
                username = obj.optString("username", email.substringBefore("@")).ifBlank { email.substringBefore("@") },
                containerProfileId = containerId,
                mailTmAccountId = obj.optString("mailTmAccountId", ""),
                mailTmToken = obj.optString("mailTmToken", ""),
                createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis())
            )
        }.getOrNull()
    }
}

data class TempMailMessage(
    val id: String,
    val fromAddress: String,
    val fromName: String,
    val subject: String,
    val intro: String,
    val bodyText: String,
    val createdAt: String,
    val verificationCode: String?,
    val confirmationUrl: String?
)

data class GeneratedIdentity(
    val firstName: String,
    val lastName: String,
    val username: String,
    val password: String
)

data class MailTmSession(
    val accountId: String,
    val email: String,
    val token: String
)

object TempIdentityGenerator {
    private val secureRandom = SecureRandom()

    private val firstNames = listOf(
        "Alex", "Daniel", "Liam", "Noah", "Lucas", "Oliver", "Ethan", "Max",
        "Elena", "Sofia", "Maya", "Clara", "Nora", "Emma", "Chloe", "Hanna",
        "Anton", "Denis", "Mark", "Roman", "Alina", "Daria", "Mila", "Eva"
    )

    private val lastNames = listOf(
        "Miller", "Vance", "Keller", "Novak", "Mercer", "Weber", "Lind", "Frost",
        "Brooks", "Hayes", "Berger", "Sokolov", "Morozov", "Orlov", "Volkov", "Kovacs",
        "Bennett", "Parker", "Walker", "Turner", "Fischer", "Richter", "Bauer", "Stein"
    )

    private const val LOWER = "abcdefghijkmnopqrstuvwxyz"
    private const val UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val DIGITS = "23456789"
    private const val SYMBOLS = "!@#$%&*"
    private const val ALL_PW_CHARS = LOWER + UPPER + DIGITS + SYMBOLS

    fun generate(): GeneratedIdentity {
        val first = firstNames[secureRandom.nextInt(firstNames.size)]
        val last = lastNames[secureRandom.nextInt(lastNames.size)]
        val suffix = 100 + secureRandom.nextInt(9000)
        val cleanFirst = first.lowercase(Locale.US).filter { it in 'a'..'z' }
        val cleanLast = last.lowercase(Locale.US).filter { it in 'a'..'z' }.take(4)
        val username = "${cleanFirst}_${cleanLast}$suffix"
        val password = generateStrongPassword(length = 14)
        return GeneratedIdentity(
            firstName = first,
            lastName = last,
            username = username,
            password = password
        )
    }

    fun generateStrongPassword(length: Int = 14): String {
        val targetLen = length.coerceIn(12, 24)
        val chars = CharArray(targetLen)
        // Guarantee at least 2 of each character class
        chars[0] = UPPER[secureRandom.nextInt(UPPER.length)]
        chars[1] = UPPER[secureRandom.nextInt(UPPER.length)]
        chars[2] = LOWER[secureRandom.nextInt(LOWER.length)]
        chars[3] = LOWER[secureRandom.nextInt(LOWER.length)]
        chars[4] = DIGITS[secureRandom.nextInt(DIGITS.length)]
        chars[5] = DIGITS[secureRandom.nextInt(DIGITS.length)]
        chars[6] = SYMBOLS[secureRandom.nextInt(SYMBOLS.length)]
        chars[7] = SYMBOLS[secureRandom.nextInt(SYMBOLS.length)]
        for (i in 8 until targetLen) {
            chars[i] = ALL_PW_CHARS[secureRandom.nextInt(ALL_PW_CHARS.length)]
        }
        // Fisher-Yates shuffle with SecureRandom
        for (i in chars.lastIndex downTo 1) {
            val j = secureRandom.nextInt(i + 1)
            val tmp = chars[i]
            chars[i] = chars[j]
            chars[j] = tmp
        }
        return String(chars)
    }

    fun randomMailboxSuffix(length: Int = 4): String {
        val alphabet = "abcdefghijklmnopqrstuvwxyz0123456789"
        return buildString(length) {
            repeat(length) {
                append(alphabet[secureRandom.nextInt(alphabet.length)])
            }
        }
    }
}

class MailTmUnauthorizedException(message: String) : Exception(message)

/**
 * REST API client for Mail.tm (https://api.mail.tm):
 * - GET /domains
 * - POST /accounts
 * - POST /token
 * - GET /messages
 * - GET /messages/{id}
 */
object TempMailManager {
    private const val BASE_URL = "https://api.mail.tm"
    private const val CONNECT_TIMEOUT_MS = 9_000
    private const val READ_TIMEOUT_MS = 12_000
    private const val MAX_RESPONSE_CHARS = 250_000

    private val SAFE_MESSAGE_ID_REGEX = Regex("^[A-Za-z0-9_-]{1,128}$")
    private val KEYWORD_CODE_REGEX = Regex(
        "(?:code|otp|pin|verification|verify|confirm|passcode|token|код|подтверж\\S*|парол\\S*)\\D{0,24}\\b(\\d{4,8})\\b",
        RegexOption.IGNORE_CASE
    )
    private val STANDALONE_CODE_REGEX = Regex("(?<![\\d.#/-])\\b(\\d{4,8})\\b(?![\\d%])")
    private val URL_REGEX = Regex("https?://[^\\s<>\"'\\)\\]]+", RegexOption.IGNORE_CASE)
    private val HREF_REGEX = Regex("href\\s*=\\s*[\"'](https?://[^\"'\\s<>]+)[\"']", RegexOption.IGNORE_CASE)
    private val HTML_TAG_REGEX = Regex("<[^>]+>")

    private val CONFIRM_URL_KEYWORDS = listOf(
        "verify", "confirm", "activate", "activation", "auth", "token",
        "magic", "validate", "signup", "register", "email", "accept", "check", "login"
    )
    private val SKIP_URL_KEYWORDS = listOf(
        "unsubscribe", "privacy", "terms", "policy", "support", "help",
        "facebook.com", "twitter.com", "x.com", "instagram.com", "linkedin.com",
        "youtube.com", "w3.org", "schema.org", ".png", ".jpg", ".jpeg", ".gif", ".svg", ".css", ".ico"
    )

    suspend fun fetchAvailableDomains(): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val (code, body) = executeRequest(method = "GET", path = "/domains?page=1")
            if (code !in 200..299) {
                throw IllegalStateException("Mail.tm /domains вернул HTTP $code")
            }
            val domains = parseDomainList(body)
            if (domains.isEmpty()) {
                throw IllegalStateException("Нет доступных доменов Mail.tm")
            }
            domains
        }
    }

    suspend fun registerMailbox(
        preferredLocalPart: String,
        password: String
    ): Result<MailTmSession> = withContext(Dispatchers.IO) {
        runCatching {
            val domains = fetchAvailableDomains().getOrThrow()
            val domain = domains.first()
            val baseLocal = preferredLocalPart
                .lowercase(Locale.US)
                .replace(Regex("[^a-z0-9._-]"), "")
                .trim('.', '_', '-')
                .ifBlank { "cloakuser" }
                .take(18)

            var createdEmail = ""
            var accountId = ""
            var lastError = "Ошибка создания ящика"

            for (attempt in 0..2) {
                val suffix = TempIdentityGenerator.randomMailboxSuffix(4)
                val candidateEmail = "${baseLocal}.${suffix}@$domain"
                val payload = JSONObject().apply {
                    put("address", candidateEmail)
                    put("password", password)
                }
                val (status, resp) = executeRequest(
                    method = "POST",
                    path = "/accounts",
                    jsonBody = payload.toString()
                )
                if (status in 200..299) {
                    val obj = runCatching { JSONObject(resp) }.getOrNull()
                    accountId = obj?.optString("id", "").orEmpty()
                    createdEmail = obj?.optString("address", candidateEmail).orEmpty().ifBlank { candidateEmail }
                    break
                } else if (status == 422 && attempt < 2) {
                    lastError = "Адрес занят, повтор…"
                    continue
                } else {
                    lastError = extractApiError(resp, "Mail.tm /accounts HTTP $status")
                    if (attempt >= 2) break
                }
            }

            if (createdEmail.isBlank()) {
                throw IllegalStateException(lastError)
            }

            val token = requestTokenInternal(createdEmail, password)
            MailTmSession(
                accountId = accountId,
                email = createdEmail,
                token = token
            )
        }
    }

    suspend fun refreshToken(email: String, password: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            requestTokenInternal(email, password)
        }
    }

    suspend fun fetchMessages(token: String, maxMessages: Int = 8): Result<List<TempMailMessage>> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (token.isBlank()) {
                    throw MailTmUnauthorizedException("Токен Mail.tm отсутствует")
                }
                val (code, body) = executeRequest(
                    method = "GET",
                    path = "/messages?page=1",
                    bearerToken = token
                )
                if (code == 401) {
                    throw MailTmUnauthorizedException("Сессия Mail.tm истекла")
                }
                if (code !in 200..299) {
                    throw IllegalStateException("Mail.tm /messages HTTP $code")
                }

                val members = parseMembersArray(body)
                val result = mutableListOf<TempMailMessage>()
                val count = minOf(members.length(), maxMessages)
                for (i in 0 until count) {
                    val item = members.optJSONObject(i) ?: continue
                    val id = item.optString("id", "").trim()
                    if (!SAFE_MESSAGE_ID_REGEX.matches(id)) continue

                    val fromObj = item.optJSONObject("from")
                    val fromAddress = fromObj?.optString("address", "").orEmpty()
                    val fromName = fromObj?.optString("name", "").orEmpty()
                    val subject = item.optString("subject", "").trim()
                    val intro = item.optString("intro", "").trim()
                    val createdAt = item.optString("createdAt", "")

                    // Fetch full message body via GET /messages/{id}
                    val detail = fetchMessageDetailInternal(id, token)
                    val plainBody = detail?.first.orEmpty().ifBlank { intro }
                    val rawHtml = detail?.second.orEmpty()
                    val combinedText = listOf(subject, plainBody, stripHtmlTags(rawHtml))
                        .filter { it.isNotBlank() }
                        .joinToString("\n")

                    val verificationCode = extractVerificationCode(combinedText)
                    val confirmationUrl = extractConfirmationUrl(plainBody, rawHtml)

                    result.add(
                        TempMailMessage(
                            id = id,
                            fromAddress = fromAddress,
                            fromName = fromName,
                            subject = subject,
                            intro = intro,
                            bodyText = plainBody.take(1500),
                            createdAt = createdAt,
                            verificationCode = verificationCode,
                            confirmationUrl = confirmationUrl
                        )
                    )
                }
                result
            }
        }

    private fun fetchMessageDetailInternal(messageId: String, token: String): Pair<String, String>? {
        if (!SAFE_MESSAGE_ID_REGEX.matches(messageId)) return null
        return runCatching {
            val (code, body) = executeRequest(
                method = "GET",
                path = "/messages/$messageId",
                bearerToken = token
            )
            if (code !in 200..299) return@runCatching null
            val obj = JSONObject(body)
            val text = obj.optString("text", "").trim()
            val htmlArr = obj.optJSONArray("html")
            val htmlJoined = buildString {
                if (htmlArr != null) {
                    for (idx in 0 until htmlArr.length()) {
                        append(htmlArr.optString(idx, ""))
                        append('\n')
                    }
                } else {
                    append(obj.optString("html", ""))
                }
            }.trim()
            val cleanText = text.ifBlank { stripHtmlTags(htmlJoined) }
            cleanText to htmlJoined
        }.getOrNull()
    }

    private fun requestTokenInternal(email: String, password: String): String {
        val payload = JSONObject().apply {
            put("address", email)
            put("password", password)
        }
        val (status, resp) = executeRequest(
            method = "POST",
            path = "/token",
            jsonBody = payload.toString()
        )
        if (status !in 200..299) {
            throw IllegalStateException(extractApiError(resp, "Mail.tm /token HTTP $status"))
        }
        val token = JSONObject(resp).optString("token", "").trim()
        if (token.isBlank()) {
            throw IllegalStateException("Mail.tm не вернул токен авторизации")
        }
        return token
    }

    private fun executeRequest(
        method: String,
        path: String,
        jsonBody: String? = null,
        bearerToken: String? = null
    ): Pair<Int, String> {
        val url = URL("$BASE_URL$path")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/ld+json, application/json")
            if (!bearerToken.isNullOrBlank()) {
                setRequestProperty("Authorization", "Bearer $bearerToken")
            }
            if (jsonBody != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        return try {
            if (jsonBody != null) {
                conn.outputStream.use { os ->
                    os.write(jsonBody.toByteArray(Charsets.UTF_8))
                }
            }
            val code = conn.responseCode
            val stream = if (code in 200..399) conn.inputStream else conn.errorStream
            val body = if (stream != null) {
                BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
                    val sb = StringBuilder()
                    val buf = CharArray(4096)
                    var read: Int
                    while (reader.read(buf).also { read = it } != -1 && sb.length < MAX_RESPONSE_CHARS) {
                        sb.append(buf, 0, read)
                    }
                    sb.toString()
                }
            } else {
                ""
            }
            code to body
        } finally {
            conn.disconnect()
        }
    }

    private fun parseDomainList(body: String): List<String> {
        val members = parseMembersArray(body)
        val out = mutableListOf<String>()
        for (i in 0 until members.length()) {
            val obj = members.optJSONObject(i) ?: continue
            val isActive = obj.optBoolean("isActive", true)
            val isPrivate = obj.optBoolean("isPrivate", false)
            val domain = obj.optString("domain", "").trim().lowercase(Locale.US)
            if (isActive && !isPrivate && domain.contains('.') && !domain.contains(' ')) {
                out.add(domain)
            }
        }
        return out
    }

    private fun parseMembersArray(body: String): JSONArray {
        val trimmed = body.trim()
        if (trimmed.startsWith("[")) {
            return JSONArray(trimmed)
        }
        val root = JSONObject(trimmed)
        return root.optJSONArray("hydra:member")
            ?: root.optJSONArray("member")
            ?: JSONArray()
    }

    private fun extractApiError(body: String, fallback: String): String = runCatching {
        val obj = JSONObject(body)
        obj.optString("hydra:description", "")
            .ifBlank { obj.optString("detail", "") }
            .ifBlank { obj.optString("message", "") }
            .ifBlank { fallback }
    }.getOrDefault(fallback)

    internal fun extractVerificationCode(text: String): String? {
        if (text.isBlank()) return null
        KEYWORD_CODE_REGEX.find(text)?.groupValues?.getOrNull(1)?.let { candidate ->
            if (!isLikelyYear(candidate)) return candidate
        }
        for (match in STANDALONE_CODE_REGEX.findAll(text)) {
            val candidate = match.groupValues[1]
            if (!isLikelyYear(candidate)) {
                return candidate
            }
        }
        return null
    }

    private fun isLikelyYear(digits: String): Boolean {
        if (digits.length != 4) return false
        val num = digits.toIntOrNull() ?: return false
        return num in 1990..2035
    }

    internal fun extractConfirmationUrl(plainText: String, rawHtml: String): String? {
        val candidates = linkedSetOf<String>()
        HREF_REGEX.findAll(rawHtml).forEach { m ->
            val raw = decodeBasicHtmlEntities(m.groupValues[1]).trimEnd('.', ',', ';', ')')
            if (isSafeExternalHttpUrl(raw)) candidates.add(raw)
        }
        URL_REGEX.findAll(plainText).forEach { m ->
            val raw = m.value.trimEnd('.', ',', ';', ')', '>')
            if (isSafeExternalHttpUrl(raw)) candidates.add(raw)
        }
        if (candidates.isEmpty()) return null

        val filtered = candidates.filterNot { url ->
            val lower = url.lowercase(Locale.US)
            SKIP_URL_KEYWORDS.any { skip -> lower.contains(skip) }
        }
        val pool = filtered.ifEmpty { candidates.toList() }

        // Prefer links containing explicit confirmation / verification / magic-login keywords
        return pool.firstOrNull { url ->
            val lower = url.lowercase(Locale.US)
            CONFIRM_URL_KEYWORDS.any { kw -> lower.contains(kw) }
        } ?: pool.firstOrNull()
    }

    internal fun isSafeExternalHttpUrl(rawUrl: String): Boolean {
        val parsed = runCatching { Uri.parse(rawUrl) }.getOrNull() ?: return false
        val scheme = parsed.scheme?.lowercase(Locale.US) ?: return false
        if (scheme != "https" && scheme != "http") return false
        val host = parsed.host?.lowercase(Locale.US)?.trim() ?: return false
        if (host.isBlank() || !host.contains('.')) return false
        if (host == "localhost" || host == "127.0.0.1" || host == "0.0.0.0" ||
            host.startsWith("10.") || host.startsWith("192.168.") || host.startsWith("169.254.")
        ) {
            return false
        }
        return true
    }

    private fun stripHtmlTags(html: String): String {
        if (html.isBlank()) return ""
        val cleaned = HTML_TAG_REGEX.replace(html, " ")
        return decodeBasicHtmlEntities(cleaned).replace(Regex("\\s+"), " ").trim()
    }

    private fun decodeBasicHtmlEntities(input: String): String = input
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&nbsp;", " ")
}

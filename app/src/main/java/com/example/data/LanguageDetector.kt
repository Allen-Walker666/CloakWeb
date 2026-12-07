package com.example.data

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

object LanguageDetector {

    private val GENERIC_LANG_CODES = setOf("und", "zxx", "mul", "mis", "auto", "unknown", "none")

    /**
     * Fast synchronous two-letter ISO language detection using htmlLang and/or visible sample text.
     * Returns null when uncertain so caller can optionally fall back to online detection.
     */
    fun detectLanguageLocal(htmlLang: String?, textSample: String?): String? {
        val text = textSample?.trim().orEmpty()

        // 1. Check htmlLang first if it's a valid, non-generic language tag
        val cleanHtml = LanguagePreferences.normalizeLangCode(htmlLang)
            .takeIf { it.length == 2 && it !in GENERIC_LANG_CODES && it.all { ch -> ch in 'a'..'z' } }

        // Even when htmlLang says "en" (common default on non-English templates), verify script isn't strongly Cyrillic/CJK
        val scriptLang = detectByScript(text)
        if (scriptLang != null) {
            // If page body is clearly Cyrillic / CJK / Arabic / Hangul / Japanese, trust actual text over default htmlLang="en"
            if (cleanHtml == null || cleanHtml == "en") {
                return scriptLang
            }
            // Distinguish uk vs ru if htmlLang is missing or matches Cyrillic family
            if (cleanHtml in setOf("ru", "uk", "be") && scriptLang in setOf("ru", "uk", "be")) {
                return cleanHtml
            }
            return scriptLang
        }

        if (cleanHtml != null) {
            return cleanHtml
        }

        // 2. Fallback to Latin-script stopword heuristic
        return detectLatinLanguageByWords(text)
    }

    /**
     * Full language detection prioritizing Google Translate's `translate_a/single` detected source code
     * (root JSON array index 2, e.g. "cs", "de", "en") so the translate offer banner always displays
     * the real page language rather than defaulting to English.
     */
    suspend fun detectLanguage(
        htmlLang: String?,
        textSample: String?,
        targetLang: String = "ru"
    ): String? {
        val text = textSample?.trim().orEmpty()
        val cleanTarget = LanguagePreferences.normalizeLangCode(targetLang).ifBlank { "ru" }
        val cleanHtml = LanguagePreferences.normalizeLangCode(htmlLang)
            .takeIf { it.length in 2..3 && it !in GENERIC_LANG_CODES && it.all { ch -> ch in 'a'..'z' } }

        if (text.length < 12) {
            return cleanHtml ?: detectByScript(text)
        }

        // Fast-path: if page text is purely in the user's target Cyrillic script with minimal foreign text,
        // skip the network call.
        val scriptLang = detectByScript(text)
        if (scriptLang != null && scriptLang.equals(cleanTarget, ignoreCase = true)) {
            val latinChars = text.count { it in 'A'..'Z' || it in 'a'..'z' || it in '\u00C0'..'\u024F' }
            val otherForeign = text.count {
                it in '\u4E00'..'\u9FFF' || it in '\u3040'..'\u30FF' ||
                    it in '\uAC00'..'\uD7AF' || it in '\u0600'..'\u06FF' ||
                    it in '\u0590'..'\u05FF' || it in '\u0370'..'\u03FF'
            }
            if (latinChars < 30 && otherForeign < 10) {
                return scriptLang
            }
        }

        // Authoritative detection via Google Translate translate_a/single (root array index 2)
        val online = detectLanguageOnline(text, cleanTarget)
        if (!online.isNullOrBlank()) {
            return online
        }

        return detectLanguageLocal(htmlLang, text)
    }

    private fun detectByScript(text: String): String? {
        if (text.length < 4) return null

        val cjkCount = text.count { it in '\u4E00'..'\u9FFF' }
        val kanaCount = text.count { it in '\u3040'..'\u30FF' }
        val hangulCount = text.count { it in '\uAC00'..'\uD7AF' }
        val cyrillicCount = text.count { it in '\u0400'..'\u04FF' }
        val arabicCount = text.count { it in '\u0600'..'\u06FF' }
        val hebrewCount = text.count { it in '\u0590'..'\u05FF' }
        val greekCount = text.count { it in '\u0370'..'\u03FF' }
        val latinCount = text.count { it in 'A'..'Z' || it in 'a'..'z' || it in '\u00C0'..'\u024F' }

        if (hangulCount >= 4) return "ko"
        if (kanaCount >= 3) return "ja"
        if (cjkCount >= 6) return "zh"
        if (arabicCount >= 6 && arabicCount > latinCount) return "ar"
        if (hebrewCount >= 6 && hebrewCount > latinCount) return "he"
        if (greekCount >= 6 && greekCount > latinCount) return "el"

        if (cyrillicCount >= 8 && cyrillicCount >= latinCount) {
            val ukChars = text.count { it in "іїєґІЇЄҐ" }
            if (ukChars >= 1) return "uk"
            val beChars = text.count { it in "ўЎ" }
            if (beChars >= 1) return "be"

            val lowerWords = text.lowercase().split(Regex("[^\\p{L}]+"))
            val ukStopWords = setOf("та", "що", "це", "від", "який", "яка", "було", "року", "також", "після")
            if (lowerWords.count { it in ukStopWords } >= 2) return "uk"
            return "ru"
        }
        return null
    }

    private fun detectLatinLanguageByWords(text: String): String? {
        if (text.length < 12) return null
        val words = text.lowercase().split(Regex("[^\\p{L}]+")).filter { it.length >= 2 }
        if (words.size < 3) return null

        val csChars = text.count { it in "ěščřžýůĚŠČŘŽÝŮ" }
        val csWords = setOf("je", "se", "na", "že", "pro", "jsou", "jako", "ale", "tak", "který", "která", "nebo", "při", "podle", "více", "vše")
        val deWords = setOf("und", "der", "die", "das", "nicht", "ist", "sie", "für", "mit", "eine", "einer", "einem", "auch", "sind", "werden")
        val frWords = setOf("les", "des", "dans", "pour", "une", "avec", "est", "sur", "qui", "que", "cette", "mais", "vous", "nous", "pas")
        val esWords = setOf("los", "las", "para", "como", "con", "una", "del", "por", "que", "este", "esta", "más", "pero", "sobre", "entre")
        val itWords = setOf("della", "delle", "degli", "questo", "questa", "sono", "anche", "nella", "come", "tutto", "più")
        val ptWords = setOf("para", "como", "uma", "dos", "das", "não", "mais", "você", "pelo", "pela", "sobre", "também")
        val plWords = setOf("jest", "nie", "się", "oraz", "przez", "jako", "tylko", "które", "który", "wszystkie")
        val enWords = setOf("the", "and", "that", "have", "for", "not", "with", "you", "this", "but", "from", "they", "been", "are", "was", "your")

        val csScore = words.count { it in csWords } + if (csChars >= 2) 2 else 0
        val scores = listOf(
            "cs" to csScore,
            "de" to words.count { it in deWords },
            "fr" to words.count { it in frWords },
            "es" to words.count { it in esWords },
            "it" to words.count { it in itWords },
            "pt" to words.count { it in ptWords },
            "pl" to words.count { it in plWords },
            "en" to words.count { it in enWords }
        )
        val best = scores.maxByOrNull { it.second } ?: return null
        return if (best.second >= 2) best.first else null
    }

    /**
     * Parses the detected source language ISO code from Google Translate's `translate_a/single` JSON response
     * (element at index 2 of the root JSON array, e.g. `"cs"`, `"en"`, `"de"`, `"zh-CN"` -> `"zh"`).
     */
    fun parseDetectedLanguageFromGoogleJson(body: String): String? {
        if (body.isBlank()) return null
        return runCatching {
            val root = JSONArray(body)
            val raw = root.optString(2, "")
            val detected = LanguagePreferences.normalizeLangCode(raw)
            if (detected.length in 2..3 && detected !in GENERIC_LANG_CODES && detected.all { it in 'a'..'z' }) {
                detected
            } else {
                null
            }
        }.getOrNull()
    }

    suspend fun detectLanguageOnline(textSample: String, targetLang: String = "ru"): String? = withContext(Dispatchers.IO) {
        val sample = textSample.take(220).trim()
        if (sample.isBlank()) return@withContext null
        val tl = LanguagePreferences.normalizeLangCode(targetLang).ifBlank { "ru" }
        runCatching {
            val urlStr = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=${Uri.encode(tl)}&dt=t&q=${Uri.encode(sample)}"
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 3500
                readTimeout = 4000
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }
            try {
                if (conn.responseCode in 200..299) {
                    val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    return@withContext parseDetectedLanguageFromGoogleJson(body)
                }
                null
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }
}

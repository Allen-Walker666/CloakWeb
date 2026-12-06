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
     * Full language detection combining local heuristics and a lightweight Google Translate detection call if needed.
     */
    suspend fun detectLanguage(htmlLang: String?, textSample: String?): String? {
        val local = detectLanguageLocal(htmlLang, textSample)
        if (local != null) return local

        val text = textSample?.trim().orEmpty()
        if (text.length < 15) return null
        return detectLanguageOnline(text)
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
        val latinCount = text.count { it in 'A'..'Z' || it in 'a'..'z' }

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

        val deWords = setOf("und", "der", "die", "das", "nicht", "ist", "sie", "für", "mit", "eine", "einer", "einem", "auch", "sind", "werden")
        val frWords = setOf("les", "des", "dans", "pour", "une", "avec", "est", "sur", "qui", "que", "cette", "mais", "vous", "nous", "pas")
        val esWords = setOf("los", "las", "para", "como", "con", "una", "del", "por", "que", "este", "esta", "más", "pero", "sobre", "entre")
        val itWords = setOf("della", "delle", "degli", "questo", "questa", "sono", "anche", "nella", "come", "degli", "tutto", "più")
        val ptWords = setOf("para", "como", "uma", "dos", "das", "não", "mais", "você", "pelo", "pela", "sobre", "também")
        val plWords = setOf("jest", "nie", "się", "oraz", "przez", "jako", "tylko", "które", "który", "wszystkie")
        val enWords = setOf("the", "and", "that", "have", "for", "not", "with", "you", "this", "but", "from", "they", "been", "are", "was", "your")

        val scores = listOf(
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

    suspend fun detectLanguageOnline(textSample: String): String? = withContext(Dispatchers.IO) {
        val sample = textSample.take(180).trim()
        if (sample.isBlank()) return@withContext null
        runCatching {
            val urlStr = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=en&dt=t&q=${Uri.encode(sample)}"
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 3000
                readTimeout = 3500
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }
            try {
                if (conn.responseCode in 200..299) {
                    val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val root = JSONArray(body)
                    val detected = LanguagePreferences.normalizeLangCode(root.optString(2, ""))
                    if (detected.length == 2) return@withContext detected
                }
                null
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }
}

package com.example.data

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

data class TextNodeSegment(
    val index: Int,
    val text: String,
    val frameId: Int = 0
)

/**
 * High-speed batch translator using Google Translate endpoint with "\n|||\n" delimiter,
 * exactly matching Chrome's fast in-page translation architecture.
 */
object PageTranslatorEngine {

    private const val GOOGLE_TRANSLATE_DELIMITER = "\n|||\n"
    private const val BATCH_SIZE = 28

    private data class BatchTranslationResult(
        val translations: List<String>,
        val detectedSourceLang: String? = null
    )

    /**
     * Translates segments across multiple frames (main page + iframes) into the target language
     * in parallel batches, routing each ready batch strictly to its originating [frameId].
     */
    suspend fun translateSegmentsByFrame(
        segments: List<TextNodeSegment>,
        targetLang: String = "ru",
        onSourceLanguageDetected: ((String) -> Unit)? = null,
        onFrameBatchReady: (suspend (frameId: Int, translations: Map<Int, String>) -> Unit)? = null
    ): Map<Int, Map<Int, String>> = withContext(Dispatchers.IO) {
        if (segments.isEmpty()) return@withContext emptyMap()

        val resolvedTargetLang = targetLang.trim().lowercase().ifBlank { "ru" }

        // Deduplicate identical strings across all frames while preserving (frameId, index) targets
        val uniqueTexts = LinkedHashMap<String, MutableList<Pair<Int, Int>>>()
        for (seg in segments) {
            val trimmed = seg.text.trim()
            if (trimmed.isNotBlank()) {
                uniqueTexts.getOrPut(trimmed) { mutableListOf() }.add(seg.frameId to seg.index)
            }
        }
        val textList = uniqueTexts.keys.toList()
        if (textList.isEmpty()) return@withContext emptyMap()

        val batches = textList.chunked(BATCH_SIZE)
        val translatedBySource = java.util.concurrent.ConcurrentHashMap<String, String>()
        val sourceLangReported = java.util.concurrent.atomic.AtomicBoolean(false)

        coroutineScope {
            val deferredList = batches.map { batch ->
                async {
                    val batchResult = translateGoogleBatch(batch, resolvedTargetLang)
                    val detected = batchResult.detectedSourceLang
                    if (!detected.isNullOrBlank() && onSourceLanguageDetected != null &&
                        sourceLangReported.compareAndSet(false, true)
                    ) {
                        onSourceLanguageDetected(detected)
                    }

                    val readyByFrame = LinkedHashMap<Int, MutableMap<Int, String>>()
                    batch.forEachIndexed { idx, src ->
                        val trans = batchResult.translations.getOrNull(idx)?.trim().orEmpty()
                        if (trans.isNotBlank()) {
                            translatedBySource[src] = trans
                            uniqueTexts[src]?.forEach { (frameId, nodeIndex) ->
                                readyByFrame.getOrPut(frameId) { mutableMapOf() }[nodeIndex] = trans
                            }
                        }
                    }
                    if (readyByFrame.isNotEmpty() && onFrameBatchReady != null) {
                        readyByFrame.forEach { (frameId, frameMap) ->
                            if (frameMap.isNotEmpty()) {
                                onFrameBatchReady(frameId, frameMap)
                            }
                        }
                    }
                }
            }
            deferredList.awaitAll()
        }

        val fullByFrame = LinkedHashMap<Int, MutableMap<Int, String>>()
        uniqueTexts.forEach { (src, targets) ->
            val trans = translatedBySource[src]
            if (!trans.isNullOrBlank()) {
                targets.forEach { (frameId, nodeIndex) ->
                    fullByFrame.getOrPut(frameId) { mutableMapOf() }[nodeIndex] = trans
                }
            }
        }
        fullByFrame
    }

    /**
     * Translates segments into the selected target language in parallel 25..30 item batches via Google Translate endpoint.
     */
    suspend fun translateSegmentsFast(
        segments: List<TextNodeSegment>,
        targetLang: String = "ru",
        onBatchReady: (suspend (Map<Int, String>) -> Unit)? = null
    ): Map<Int, String> = withContext(Dispatchers.IO) {
        if (segments.isEmpty()) return@withContext emptyMap()

        val resolvedTargetLang = targetLang.trim().lowercase().ifBlank { "ru" }

        // Deduplicate identical strings (menus, common UI buttons like Code, Issues, PRs)
        val uniqueTexts = LinkedHashMap<String, MutableList<Int>>()
        for (seg in segments) {
            val trimmed = seg.text.trim()
            if (trimmed.isNotBlank()) {
                uniqueTexts.getOrPut(trimmed) { mutableListOf() }.add(seg.index)
            }
        }
        val textList = uniqueTexts.keys.toList()
        if (textList.isEmpty()) return@withContext emptyMap()

        // Batch by 25..30 items
        val batches = textList.chunked(BATCH_SIZE)
        val translatedBySource = java.util.concurrent.ConcurrentHashMap<String, String>()

        coroutineScope {
            val deferredList = batches.map { batch ->
                async {
                    val batchTranslations = translateGoogleBatch(batch, resolvedTargetLang).translations
                    val readyMap = mutableMapOf<Int, String>()
                    batch.forEachIndexed { idx, src ->
                        val trans = batchTranslations.getOrNull(idx)?.trim().orEmpty()
                        if (trans.isNotBlank()) {
                            translatedBySource[src] = trans
                            uniqueTexts[src]?.forEach { id ->
                                readyMap[id] = trans
                            }
                        }
                    }
                    if (readyMap.isNotEmpty() && onBatchReady != null) {
                        onBatchReady(readyMap)
                    }
                }
            }
            deferredList.awaitAll()
        }

        val fullMap = mutableMapOf<Int, String>()
        uniqueTexts.forEach { (src, ids) ->
            val trans = translatedBySource[src]
            if (!trans.isNullOrBlank()) {
                ids.forEach { id -> fullMap[id] = trans }
            }
        }
        fullMap
    }

    private fun translateGoogleBatch(batch: List<String>, targetLang: String = "ru"): BatchTranslationResult {
        if (batch.isEmpty()) return BatchTranslationResult(emptyList())
        if (batch.size == 1) {
            val (single, detected) = translateSingleViaGoogleEndpoint(batch[0], targetLang)
            return BatchTranslationResult(listOf(single ?: batch[0]), detected)
        }

        val joined = batch.joinToString(GOOGLE_TRANSLATE_DELIMITER)
        val urlStr = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=${Uri.encode(targetLang)}&dt=t&q=${Uri.encode(joined)}"
        return runCatching {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 7000
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }
            try {
                if (conn.responseCode !in 200..299) {
                    return@runCatching fallbackTranslateBatchIndividually(batch, targetLang)
                }
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val root = JSONArray(body)
                val detectedLang = LanguageDetector.parseDetectedLanguageFromGoogleJson(body)
                val sentences = root.optJSONArray(0)
                    ?: return@runCatching fallbackTranslateBatchIndividually(batch, targetLang)
                val sb = StringBuilder()
                for (i in 0 until sentences.length()) {
                    sb.append(sentences.optJSONArray(i)?.optString(0, "") ?: "")
                }
                val translatedText = sb.toString()
                // Split by ||| delimiter allowing any surrounding whitespace/newlines
                val split = translatedText.split(Regex("\\s*\\|\\|\\|\\s*"))
                if (split.size == batch.size) {
                    BatchTranslationResult(split.map { it.trim() }, detectedLang)
                } else {
                    // Fallback to single translate if delimiter was altered
                    val fallback = fallbackTranslateBatchIndividually(batch, targetLang)
                    fallback.copy(detectedSourceLang = detectedLang ?: fallback.detectedSourceLang)
                }
            } finally {
                conn.disconnect()
            }
        }.getOrElse {
            fallbackTranslateBatchIndividually(batch, targetLang)
        }
    }

    private fun fallbackTranslateBatchIndividually(batch: List<String>, targetLang: String): BatchTranslationResult {
        var detected: String? = null
        val list = batch.map { item ->
            val (translated, lang) = translateSingleViaGoogleEndpoint(item, targetLang)
            if (detected == null && !lang.isNullOrBlank()) {
                detected = lang
            }
            translated ?: item
        }
        return BatchTranslationResult(list, detected)
    }

    private fun translateSingleViaGoogleEndpoint(text: String, targetLang: String = "ru"): Pair<String?, String?> = runCatching {
        val urlStr = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=${Uri.encode(targetLang)}&dt=t&q=${Uri.encode(text)}"
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 4000
            readTimeout = 5000
            setRequestProperty("User-Agent", "Mozilla/5.0")
        }
        try {
            if (conn.responseCode !in 200..299) return@runCatching null to null
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val detectedLang = LanguageDetector.parseDetectedLanguageFromGoogleJson(body)
            val sentences = JSONArray(body).optJSONArray(0) ?: return@runCatching null to detectedLang
            val translated = buildString {
                for (i in 0 until sentences.length()) {
                    append(sentences.optJSONArray(i)?.optString(0, "") ?: "")
                }
            }.trim().ifEmpty { null }
            translated to detectedLang
        } finally {
            conn.disconnect()
        }
    }.getOrDefault(null to null)

    suspend fun translateSegmentsToRussian(
        segments: List<TextNodeSegment>,
        settings: BrowserSettings? = null,
        onBatchReady: (suspend (Map<Int, String>) -> Unit)? = null
    ): Result<Map<Int, String>> = withContext(Dispatchers.IO) {
        if (segments.isEmpty()) return@withContext Result.success(emptyMap())
        val map = translateSegmentsFast(segments, "ru", onBatchReady)
        if (map.isEmpty()) {
            Result.failure(IllegalStateException("Не удалось перевести текст страницы"))
        } else {
            Result.success(map)
        }
    }
}

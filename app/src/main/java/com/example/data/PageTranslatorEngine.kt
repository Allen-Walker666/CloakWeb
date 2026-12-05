package com.example.data

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class TextNodeSegment(
    val index: Int,
    val text: String
)

/**
 * DOM-safe in-page translator that walks only Text nodes via NodeFilter.SHOW_TEXT
 * without inserting, removing, or wrapping HTML elements. This keeps React/Next.js
 * virtual DOM trees 100% intact and supports instant toggle back to original text.
 */
object PageTranslatorEngine {

    private const val CHUNK_SEPARATOR = "\n⟦CW_SEG⟧\n"
    private const val MAX_BATCH_CHARS = 1600
    private const val MAX_NODES = 220

    /**
     * JS script that collects visible text nodes using TreeWalker(NodeFilter.SHOW_TEXT),
     * saves each node + original value in window.__cloakTextTransNodes, and returns
     * a JSON array of { i, t } items to translate.
     */
    fun buildExtractTextNodesJs(): String = """
        (function() {
          try {
            if (!document.body) return '[]';
            var skipTags = {
              SCRIPT: true, STYLE: true, NOSCRIPT: true, CODE: true, PRE: true,
              TEXTAREA: true, INPUT: true, SELECT: true, OPTION: true, SVG: true,
              MATH: true, IFRAME: true, CANVAS: true
            };
            var nodes = [];
            var payload = [];
            var walker = document.createTreeWalker(
              document.body,
              NodeFilter.SHOW_TEXT,
              {
                acceptNode: function(node) {
                  try {
                    if (!node || !node.nodeValue) return NodeFilter.FILTER_REJECT;
                    var raw = node.nodeValue;
                    var trimmed = raw.trim();
                    if (trimmed.length < 2) return NodeFilter.FILTER_REJECT;
                    if (/^[\d\s.,:;!?@#$%^&*()_+\-=\[\]{}|/\\<>~`'"]+$/.test(trimmed)) {
                      return NodeFilter.FILTER_REJECT;
                    }
                    var parent = node.parentElement;
                    if (!parent) return NodeFilter.FILTER_REJECT;
                    if (skipTags[parent.tagName]) return NodeFilter.FILTER_REJECT;
                    if (parent.isContentEditable) return NodeFilter.FILTER_REJECT;
                    if (parent.closest && parent.closest('[translate="no"], .notranslate, code, pre')) {
                      return NodeFilter.FILTER_REJECT;
                    }
                    return NodeFilter.FILTER_ACCEPT;
                  } catch (e) {
                    return NodeFilter.FILTER_REJECT;
                  }
                }
              }
            );
            var current;
            var idx = 0;
            while ((current = walker.nextNode()) && idx < $MAX_NODES) {
              var orig = current.nodeValue;
              nodes.push({ node: current, orig: orig });
              payload.push({ i: idx, t: orig });
              idx++;
            }
            window.__cloakTextTransNodes = nodes;
            window.__cloakTextTransActive = false;
            return JSON.stringify(payload);
          } catch (e) {
            return '[]';
          }
        })();
    """.trimIndent()

    /**
     * JS script that applies translated text strings directly to node.nodeValue
     * while preserving leading/trailing whitespace and leaving HTML tags untouched.
     */
    fun buildApplyTranslationsJs(translations: Map<Int, String>): String {
        val obj = JSONObject()
        translations.forEach { (idx, translated) ->
            obj.put(idx.toString(), translated)
        }
        val safeJson = obj.toString()
            .replace("</", "<\\/")
            .replace("\u2028", "\\u2028")
            .replace("\u2029", "\\u2029")
        return """
            (function() {
              try {
                var nodes = window.__cloakTextTransNodes;
                if (!Array.isArray(nodes)) return '0';
                var map = $safeJson;
                var count = 0;
                for (var i = 0; i < nodes.length; i++) {
                  var key = String(i);
                  if (Object.prototype.hasOwnProperty.call(map, key)) {
                    var entry = nodes[i];
                    if (entry && entry.node && entry.node.isConnected) {
                      var orig = entry.orig || '';
                      var leadMatch = orig.match(/^\s*/);
                      var trailMatch = orig.match(/\s*$/);
                      var lead = leadMatch ? leadMatch[0] : '';
                      var trail = trailMatch ? trailMatch[0] : '';
                      entry.node.nodeValue = lead + String(map[key]).trim() + trail;
                      count++;
                    }
                  }
                }
                window.__cloakTextTransActive = count > 0;
                return String(count);
              } catch (e) {
                return '0';
              }
            })();
        """.trimIndent()
    }

    /**
     * JS script that instantly restores every translated Text node to its exact original text.
     */
    fun buildRestoreOriginalJs(): String = """
        (function() {
          try {
            var nodes = window.__cloakTextTransNodes;
            if (!Array.isArray(nodes) || nodes.length === 0) return 'reload';
            var restored = 0;
            for (var i = 0; i < nodes.length; i++) {
              var entry = nodes[i];
              if (entry && entry.node && entry.node.isConnected) {
                entry.node.nodeValue = entry.orig;
                restored++;
              }
            }
            window.__cloakTextTransActive = false;
            return restored > 0 ? 'restored' : 'reload';
          } catch (e) {
            return 'reload';
          }
        })();
    """.trimIndent()

    fun parseExtractedSegments(rawJson: String): List<TextNodeSegment> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(rawJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val idx = item.optInt("i", -1)
                    val text = item.optString("t", "").trim()
                    if (idx >= 0 && text.isNotEmpty()) {
                        add(TextNodeSegment(index = idx, text = text))
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    /**
     * Translates extracted DOM text-node segments into Russian in parallel batches.
     * Prioritizes the connected AI provider ([GeminiApiClient.translateBatchWithProvider]) with
     * automatic fallback to the lightweight HTTPS translation endpoint if the provider is
     * unavailable or returns malformed output.
     */
    suspend fun translateSegmentsToRussian(
        segments: List<TextNodeSegment>,
        settings: BrowserSettings,
        onBatchReady: (suspend (Map<Int, String>) -> Unit)? = null
    ): Result<Map<Int, String>> = withContext(Dispatchers.IO) {
        if (segments.isEmpty()) return@withContext Result.success(emptyMap())

        // Deduplicate identical strings (menus, repeated labels) to minimize network traffic
        val uniqueTexts = LinkedHashMap<String, MutableList<Int>>()
        for (seg in segments) {
            uniqueTexts.getOrPut(seg.text) { mutableListOf() }.add(seg.index)
        }
        val textList = uniqueTexts.keys.toList()

        // Group into compact batches under MAX_BATCH_CHARS
        val batches = mutableListOf<List<String>>()
        var currentBatch = mutableListOf<String>()
        var currentLen = 0
        for (t in textList) {
            val addLen = t.length + CHUNK_SEPARATOR.length
            if (currentBatch.isNotEmpty() && (currentLen + addLen > MAX_BATCH_CHARS || currentBatch.size >= 20)) {
                batches.add(currentBatch)
                currentBatch = mutableListOf()
                currentLen = 0
            }
            currentBatch.add(t)
            currentLen += addLen
        }
        if (currentBatch.isNotEmpty()) {
            batches.add(currentBatch)
        }

        val translatedBySource = java.util.concurrent.ConcurrentHashMap<String, String>()
        val anySuccess = java.util.concurrent.atomic.AtomicBoolean(false)

        coroutineScope {
            val deferred = batches.map { batch ->
                async {
                    val aiResult = if (settings.aiEnabled && !GeminiApiClient.providerRequiresKey(settings)) {
                        GeminiApiClient.translateBatchWithProvider(settings, batch)
                    } else if (settings.aiEnabled && settings.geminiApiKey.isNotBlank()) {
                        translateBatchViaGeminiIfConfigured(batch, settings)
                    } else {
                        null
                    }
                    val result = aiResult
                        ?: translateBatchViaTranslateEndpoint(batch)

                    if (result != null && result.size == batch.size) {
                        anySuccess.set(true)
                        val batchIndexMap = mutableMapOf<Int, String>()
                        batch.forEachIndexed { i, src ->
                            val translated = result[i]
                            if (translated.isNotBlank()) {
                                translatedBySource[src] = translated
                                uniqueTexts[src]?.forEach { idx ->
                                    batchIndexMap[idx] = translated
                                }
                            }
                        }
                        if (batchIndexMap.isNotEmpty() && onBatchReady != null) {
                            onBatchReady(batchIndexMap)
                        }
                    }
                }
            }
            deferred.awaitAll()
        }

        if (!anySuccess.get()) {
            return@withContext Result.failure(IllegalStateException("Не удалось перевести текст страницы"))
        }

        val indexMap = mutableMapOf<Int, String>()
        uniqueTexts.forEach { (src, indices) ->
            val translated = translatedBySource[src]
            if (!translated.isNullOrBlank()) {
                indices.forEach { idx -> indexMap[idx] = translated }
            }
        }
        Result.success(indexMap)
    }

    private fun translateBatchViaTranslateEndpoint(batch: List<String>): List<String>? {
        val joined = batch.joinToString(CHUNK_SEPARATOR)
        return runCatching {
            val urlStr = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=ru&dt=t&q=${Uri.encode(joined)}"
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6000
                readTimeout = 8000
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val root = JSONArray(body)
                val sentences = root.optJSONArray(0) ?: return@runCatching null
                val sb = StringBuilder()
                for (i in 0 until sentences.length()) {
                    val part = sentences.optJSONArray(i)?.optString(0, "") ?: ""
                    sb.append(part)
                }
                val combined = sb.toString()
                val split = combined.split(Regex("\\s*⟦\\s*CW_SEG\\s*⟧\\s*"))
                if (split.size == batch.size) {
                    split
                } else {
                    // Fallback: translate items individually if separator was altered
                    batch.map { single -> translateSingleViaEndpoint(single) ?: single }
                }
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    private fun translateSingleViaEndpoint(text: String): String? = runCatching {
        val urlStr = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=ru&dt=t&q=${Uri.encode(text)}"
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5000
            readTimeout = 6000
            setRequestProperty("User-Agent", "Mozilla/5.0")
        }
        try {
            if (conn.responseCode !in 200..299) return@runCatching null
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val sentences = JSONArray(body).optJSONArray(0) ?: return@runCatching null
            buildString {
                for (i in 0 until sentences.length()) {
                    append(sentences.optJSONArray(i)?.optString(0, "") ?: "")
                }
            }.trim().ifEmpty { null }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private suspend fun translateBatchViaGeminiIfConfigured(
        batch: List<String>,
        settings: BrowserSettings
    ): List<String>? {
        if (settings.geminiApiKey.isBlank()) return null
        val inputArray = JSONArray().apply { batch.forEach { put(it) } }
        val prompt = """
            Переведи каждый элемент JSON-массива на естественный русский язык.
            Верни ТОЛЬКО валидный JSON-массив строк ровно той же длины (${batch.size}) без пояснений и markdown.
            $inputArray
        """.trimIndent()
        val result = GeminiApiClient.askAboutPage(
            apiKey = settings.geminiApiKey,
            model = settings.aiModel,
            baseUrl = settings.aiBaseUrl,
            pageTitle = "Translation",
            pageUrl = "",
            pageText = "",
            history = emptyList(),
            question = prompt
        )
        val raw = (result as? GeminiResult.Success)?.text?.trim() ?: return null
        val cleaned = raw
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        return runCatching {
            val arr = JSONArray(cleaned)
            if (arr.length() != batch.size) return@runCatching null
            List(arr.length()) { idx -> arr.optString(idx, batch[idx]) }
        }.getOrNull()
    }
}

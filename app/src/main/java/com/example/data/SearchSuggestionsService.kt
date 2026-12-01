package com.example.data

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

object SearchSuggestionsService {

    /**
     * Fetches live search suggestions from Google Suggest (Firefox JSON client) in the background.
     * Response format: ["query", ["suggestion 1", "suggestion 2", ...]]
     */
    suspend fun fetchSuggestions(query: String, limit: Int = 6): List<String> = withContext(Dispatchers.IO) {
        val cleaned = query.trim()
        if (cleaned.length < 2) return@withContext emptyList()
        if (cleaned.startsWith("http://", ignoreCase = true) ||
            cleaned.startsWith("https://", ignoreCase = true)
        ) {
            return@withContext emptyList()
        }

        runCatching {
            val endpoint = "https://suggestqueries.google.com/complete/search?client=firefox&q=${Uri.encode(cleaned)}"
            val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 2500
                readTimeout = 2500
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }
            try {
                if (connection.responseCode !in 200..299) return@runCatching emptyList()
                val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val root = JSONArray(body)
                if (root.length() < 2) return@runCatching emptyList()
                val items = root.optJSONArray(1) ?: return@runCatching emptyList()
                buildList {
                    for (i in 0 until items.length().coerceAtMost(limit)) {
                        val candidate = items.optString(i, "").trim()
                        if (candidate.isNotEmpty() && !candidate.equals(cleaned, ignoreCase = true)) {
                            add(candidate)
                        }
                    }
                }
            } finally {
                connection.disconnect()
            }
        }.getOrDefault(emptyList())
    }
}

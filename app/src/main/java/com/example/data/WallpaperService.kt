package com.example.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BingWallpaperItem(
    val startDate: String,
    val title: String,
    val copyright: String,
    val fullUrl: String
)

object WallpaperService {

    private const val BING_ARCHIVE_ENDPOINT =
        "https://www.bing.com/HPImageArchive.aspx?format=js&idx=0&n=8&mkt=ru-RU"
    private const val BING_HOST = "https://www.bing.com"
    private const val CACHE_DIR_NAME = "bing_wallpapers"
    private const val LATEST_FILE_NAME = "latest.jpg"
    private const val MAX_CACHED_FILES = 10
    private const val MAX_IMAGE_BYTES = 12 * 1024 * 1024 // 12 MB safety cap

    fun todayDayKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun cacheDir(context: Context): File =
        File(context.cacheDir, CACHE_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }

    private fun cacheKeyForUrl(imageUrl: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(imageUrl.trim().toByteArray(Charsets.UTF_8))
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    fun hasCachedBingFileForUrl(context: Context, imageUrl: String): Boolean {
        val clean = imageUrl.trim()
        if (clean.isEmpty()) return false
        val file = File(cacheDir(context), "bing_${cacheKeyForUrl(clean)}.jpg")
        return file.exists() && file.length() > 1024L
    }

    /**
     * Returns an immediately readable cached Bing wallpaper file from [Context.getCacheDir]
     * so the Start Page renders instantaneously offline without waiting for network I/O.
     */
    fun getCachedBingWallpaperFile(context: Context, imageUrl: String): File? {
        val dir = File(context.cacheDir, CACHE_DIR_NAME)
        if (!dir.exists()) return null
        val clean = imageUrl.trim()
        if (clean.isNotEmpty()) {
            val exact = File(dir, "bing_${cacheKeyForUrl(clean)}.jpg")
            if (exact.exists() && exact.length() > 1024L) {
                return exact
            }
        }
        val latest = File(dir, LATEST_FILE_NAME)
        return if (latest.exists() && latest.length() > 1024L) latest else null
    }

    /**
     * Downloads a Bing wallpaper image and stores it atomically inside `cacheDir/bing_wallpapers/`.
     */
    suspend fun downloadAndCacheBingWallpaper(
        context: Context,
        imageUrl: String
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = imageUrl.trim()
            val parsed = Uri.parse(cleanUrl)
            val scheme = parsed.scheme?.lowercase()
            require(scheme == "https" || scheme == "http") { "Недопустимая схема URL обоев" }
            require(!parsed.host.isNullOrBlank()) { "Некорректный адрес обоев" }

            val dir = cacheDir(context)
            val targetFile = File(dir, "bing_${cacheKeyForUrl(cleanUrl)}.jpg")
            val latestFile = File(dir, LATEST_FILE_NAME)

            if (targetFile.exists() && targetFile.length() > 1024L) {
                runCatching { targetFile.copyTo(latestFile, overwrite = true) }
                return@runCatching targetFile
            }

            val conn = (URL(cleanUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 12_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Mozilla/5.0")
                setRequestProperty("Accept", "image/webp,image/jpeg,image/*,*/*;q=0.8")
            }

            val tempFile = File(dir, "tmp_${System.nanoTime()}.part")
            try {
                if (conn.responseCode !in 200..299) {
                    error("HTTP ${conn.responseCode}")
                }
                var totalRead = 0L
                conn.inputStream.use { input ->
                    tempFile.outputStream().use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            totalRead += read
                            if (totalRead > MAX_IMAGE_BYTES) {
                                error("Слишком большой файл обоев")
                            }
                            output.write(buffer, 0, read)
                        }
                        output.flush()
                    }
                }
                if (totalRead < 1024L) {
                    error("Пустой файл изображения Bing")
                }
                if (targetFile.exists()) targetFile.delete()
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }
                runCatching { targetFile.copyTo(latestFile, overwrite = true) }
                pruneOldCacheFiles(dir, keepNames = setOf(targetFile.name, LATEST_FILE_NAME))
                targetFile
            } catch (t: Throwable) {
                runCatching { tempFile.delete() }
                throw t
            } finally {
                conn.disconnect()
            }
        }
    }

    private fun pruneOldCacheFiles(dir: File, keepNames: Set<String>) {
        runCatching {
            val cached = dir.listFiles()
                ?.filter { it.isFile && it.name.startsWith("bing_") && it.name.endsWith(".jpg") && it.name !in keepNames }
                ?.sortedByDescending { it.lastModified() }
                .orEmpty()
            if (cached.size > MAX_CACHED_FILES) {
                cached.drop(MAX_CACHED_FILES).forEach { it.delete() }
            }
        }
    }

    suspend fun fetchBingWallpapers(): Result<List<BingWallpaperItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(BING_ARCHIVE_ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }
            try {
                if (conn.responseCode !in 200..299) {
                    error("HTTP ${conn.responseCode}")
                }
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val root = JSONObject(body)
                val images = root.optJSONArray("images") ?: error("Нет данных Bing")
                val parsed = buildList {
                    for (i in 0 until images.length()) {
                        val obj = images.optJSONObject(i) ?: continue
                        val rawUrl = obj.optString("url", "").trim()
                        if (rawUrl.isEmpty()) continue
                        val fullUrl = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) {
                            rawUrl
                        } else {
                            BING_HOST + rawUrl
                        }
                        val title = obj.optString("title", "").trim()
                        val copyright = obj.optString("copyright", "").trim()
                        val startDate = obj.optString("startdate", "").trim()
                        add(
                            BingWallpaperItem(
                                startDate = startDate,
                                title = title.ifBlank { copyright.substringBefore("(").trim().ifBlank { "Фото дня Bing" } },
                                copyright = copyright,
                                fullUrl = fullUrl
                            )
                        )
                    }
                }
                if (parsed.isEmpty()) error("Список обоев Bing пуст")
                parsed
            } finally {
                conn.disconnect()
            }
        }
    }
}

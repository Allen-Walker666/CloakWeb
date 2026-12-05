package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateInfo(
    val tagName: String,
    val displayVersion: String,
    val buildCode: Int,
    val downloadUrl: String,
    val assetName: String,
    val fileSizeBytes: Long,
    val releaseNotes: String
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val info: AppUpdateInfo) : UpdateCheckResult
    data class UpToDate(val currentVersion: String, val latestTag: String?) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

/**
 * Checks GitHub Releases (`Allen-Walker666/CloakWeb`) for newer APK builds,
 * downloads the update APK into `context.cacheDir/update.apk` with progress callbacks,
 * and launches Android's system package installer via [FileProvider].
 */
object AppUpdateManager {

    private const val LATEST_RELEASE_API_URL =
        "https://api.github.com/repos/Allen-Walker666/CloakWeb/releases/latest"
    private const val UPDATE_APK_FILE_NAME = "CloakWeb-update.apk"
    private const val API_TIMEOUT_MS = 12_000
    private const val DOWNLOAD_TIMEOUT_MS = 25_000
    private const val MAX_APK_BYTES = 250L * 1024L * 1024L // 250 MB safety cap

    /**
     * Extracts the integer build number from a GitHub release tag such as `"v1.35"` -> `35`
     * or `"1.42"` -> `42`.
     */
    fun parseBuildCode(tagName: String?): Int? {
        val cleaned = tagName?.trim()?.removePrefix("v")?.removePrefix("V")?.trim().orEmpty()
        if (cleaned.isEmpty()) return null
        val dotParts = cleaned.split('.')
        if (dotParts.size >= 2) {
            val secondDigits = Regex("^(\\d+)").find(dotParts[1].trim())?.groupValues?.get(1)
            val parsed = secondDigits?.toIntOrNull()
            if (parsed != null) return parsed
        }
        return Regex("(\\d+)").findAll(cleaned).lastOrNull()?.groupValues?.get(1)?.toIntOrNull()
    }

    /**
     * Cleans raw Markdown release notes by stripping `###` / `#` header tokens,
     * removing `**` bold markers, and formatting list items as neat bullet points.
     */
    fun cleanMarkdownChangelog(rawText: String?): String {
        if (rawText.isNullOrBlank()) return ""
        val lines = rawText.lines()
        val cleanedLines = mutableListOf<String>()

        for (line in lines) {
            var trimmed = line.trim()
            if (trimmed.isEmpty()) {
                if (cleanedLines.isNotEmpty() && cleanedLines.last().isNotEmpty()) {
                    cleanedLines.add("")
                }
                continue
            }

            // Remove markdown heading tokens (### Title -> Title)
            if (trimmed.startsWith("#")) {
                trimmed = trimmed.dropWhile { it == '#' || it.isWhitespace() }.trim()
            }
            trimmed = trimmed.replace("###", "").trim()

            // Remove bold/italic markdown (**text** -> text)
            trimmed = trimmed.replace("**", "").replace("__", "")

            // Normalize bullet points (- item or * item) to clean bullets
            if (trimmed.matches(Regex("""^[-*+]\s+.*"""))) {
                trimmed = "• " + trimmed.replaceFirst(Regex("""^[-*+]\s+"""), "").trim()
            }

            // Remove stray code backticks
            trimmed = trimmed.replace("`", "")

            if (trimmed.isNotEmpty()) {
                cleanedLines.add(trimmed)
            }
        }

        return cleanedLines.joinToString("\n").trim()
    }

    suspend fun checkForUpdate(): UpdateCheckResult = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(LATEST_RELEASE_API_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = API_TIMEOUT_MS
                readTimeout = API_TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                setRequestProperty("User-Agent", "CloakWeb-Android/${BuildConfig.VERSION_NAME}")
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (code == 404) {
                return@withContext UpdateCheckResult.UpToDate(
                    currentVersion = BuildConfig.VERSION_NAME,
                    latestTag = null
                )
            }
            if (code !in 200..299) {
                return@withContext UpdateCheckResult.Error("GitHub API вернул HTTP $code")
            }

            val root = JSONObject(body)
            val tagName = root.optString("tag_name", "").trim()
            val remoteBuildCode = parseBuildCode(tagName)
                ?: return@withContext UpdateCheckResult.Error("Не удалось распознать номер сборки ($tagName)")

            if (remoteBuildCode <= BuildConfig.VERSION_CODE) {
                return@withContext UpdateCheckResult.UpToDate(
                    currentVersion = BuildConfig.VERSION_NAME,
                    latestTag = tagName.ifBlank { null }
                )
            }

            val assets = root.optJSONArray("assets")
            var chosenApkUrl: String? = null
            var chosenAssetName = UPDATE_APK_FILE_NAME
            var chosenAssetSize = -1L

            if (assets != null) {
                var fallbackApkUrl: String? = null
                var fallbackApkName = UPDATE_APK_FILE_NAME
                var fallbackApkSize = -1L

                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val downloadUrl = asset.optString("browser_download_url", "").trim()
                    val name = asset.optString("name", "").trim()
                    val isApk = downloadUrl.lowercase().substringBefore('?').endsWith(".apk") ||
                        name.lowercase().endsWith(".apk")
                    if (isApk && downloadUrl.startsWith("https://", ignoreCase = true)) {
                        // Prioritize CloakWeb-v*.apk generated by the build workflow
                        if (name.startsWith("CloakWeb", ignoreCase = true)) {
                            chosenApkUrl = downloadUrl
                            chosenAssetName = name
                            chosenAssetSize = asset.optLong("size", -1L)
                            break
                        } else if (fallbackApkUrl == null) {
                            fallbackApkUrl = downloadUrl
                            fallbackApkName = if (name.isNotBlank()) name else UPDATE_APK_FILE_NAME
                            fallbackApkSize = asset.optLong("size", -1L)
                        }
                    }
                }

                if (chosenApkUrl == null) {
                    chosenApkUrl = fallbackApkUrl
                    chosenAssetName = fallbackApkName
                    chosenAssetSize = fallbackApkSize
                }
            }

            val finalDownloadUrl = chosenApkUrl
                ?: return@withContext UpdateCheckResult.Error("В релизе $tagName не найден APK-файл")

            val cleanVersion = tagName.removePrefix("v").removePrefix("V").ifBlank { "1.$remoteBuildCode" }
            val rawNotes = root.optString("body", "").trim()
            val releaseNotes = cleanMarkdownChangelog(rawNotes)

            UpdateCheckResult.UpdateAvailable(
                AppUpdateInfo(
                    tagName = tagName,
                    displayVersion = cleanVersion,
                    buildCode = remoteBuildCode,
                    downloadUrl = finalDownloadUrl,
                    assetName = chosenAssetName,
                    fileSizeBytes = chosenAssetSize,
                    releaseNotes = releaseNotes
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            UpdateCheckResult.Error(
                e.localizedMessage?.take(160) ?: "Не удалось подключиться к GitHub Releases"
            )
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun downloadUpdateApk(
        context: Context,
        downloadUrl: String,
        expectedSizeBytes: Long = -1L,
        onProgress: (downloadedBytes: Long, totalBytes: Long, fraction: Float?) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val partFile = File(context.applicationContext.cacheDir, "$UPDATE_APK_FILE_NAME.part")
        val finalFile = File(context.applicationContext.cacheDir, UPDATE_APK_FILE_NAME)
        val legacyFile = File(context.applicationContext.cacheDir, "update.apk")
        if (legacyFile.exists()) {
            runCatching { legacyFile.delete() }
        }

        try {
            if (!downloadUrl.startsWith("https://", ignoreCase = true)) {
                throw IOException("Небезопасный адрес загрузки обновления")
            }

            var currentUrl = downloadUrl
            var redirects = 0
            while (redirects < 6) {
                currentCoroutineContext().ensureActive()
                val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = DOWNLOAD_TIMEOUT_MS
                    readTimeout = DOWNLOAD_TIMEOUT_MS
                    instanceFollowRedirects = false
                    setRequestProperty("Accept", "application/octet-stream, */*")
                    setRequestProperty("User-Agent", "CloakWeb-Android/${BuildConfig.VERSION_NAME}")
                }
                try {
                    val code = conn.responseCode
                    if (code in 300..399) {
                        val location = conn.getHeaderField("Location")
                            ?: throw IOException("Пустой редирект при скачивании APK")
                        val nextUrl = URL(URL(currentUrl), location).toString()
                        if (!nextUrl.startsWith("https://", ignoreCase = true)) {
                            throw IOException("Небезопасный редирект при скачивании APK")
                        }
                        currentUrl = nextUrl
                        redirects += 1
                        continue
                    }
                    if (code !in 200..299) {
                        throw IOException("Сервер вернул HTTP $code при скачивании APK")
                    }

                    val headerLength = conn.contentLengthLong
                    val totalBytes = when {
                        headerLength > 0L -> headerLength
                        expectedSizeBytes > 0L -> expectedSizeBytes
                        else -> -1L
                    }
                    if (totalBytes > MAX_APK_BYTES) {
                        throw IOException("Размер APK превышает допустимый лимит")
                    }

                    var downloaded = 0L
                    var lastReportedBytes = 0L
                    var firstTwoChecked = false
                    val header = ByteArray(2)
                    var headerCount = 0
                    val buffer = ByteArray(32 * 1024)

                    onProgress(0L, totalBytes, if (totalBytes > 0L) 0f else null)

                    conn.inputStream.use { input ->
                        partFile.outputStream().use { output ->
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val read = input.read(buffer)
                                if (read <= 0) break
                                if (!firstTwoChecked) {
                                    var idx = 0
                                    while (headerCount < 2 && idx < read) {
                                        header[headerCount++] = buffer[idx++]
                                    }
                                    if (headerCount == 2) {
                                        firstTwoChecked = true
                                        if (header[0] != 'P'.code.toByte() || header[1] != 'K'.code.toByte()) {
                                            throw IOException("Скачанный файл не является корректным APK")
                                        }
                                    }
                                }
                                downloaded += read
                                if (downloaded > MAX_APK_BYTES) {
                                    throw IOException("Размер APK превышает допустимый лимит")
                                }
                                output.write(buffer, 0, read)

                                if (downloaded - lastReportedBytes >= 65_536L ||
                                    (totalBytes > 0L && downloaded >= totalBytes)
                                ) {
                                    lastReportedBytes = downloaded
                                    val fraction = if (totalBytes > 0L) {
                                        (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                    } else {
                                        null
                                    }
                                    onProgress(downloaded, totalBytes, fraction)
                                }
                            }
                            output.flush()
                        }
                    }

                    if (downloaded < 1024L || !firstTwoChecked) {
                        throw IOException("Файл обновления повреждён или неполный")
                    }

                    if (finalFile.exists()) {
                        finalFile.delete()
                    }
                    if (!partFile.renameTo(finalFile)) {
                        partFile.copyTo(finalFile, overwrite = true)
                        partFile.delete()
                    }

                    onProgress(downloaded, totalBytes, 1f)
                    return@withContext Result.success(finalFile)
                } finally {
                    conn.disconnect()
                }
            }
            throw IOException("Слишком много перенаправлений при скачивании APK")
        } catch (e: CancellationException) {
            runCatching { partFile.delete() }
            throw e
        } catch (e: Exception) {
            runCatching { partFile.delete() }
            Result.failure(e)
        }
    }

    private const val PREFS_NAME = "cloakweb_update_prefs"
    private const val KEY_PENDING_INSTALL = "pending_install_after_permission"

    fun getDownloadedUpdateApk(context: Context): File? {
        val file = File(context.applicationContext.cacheDir, UPDATE_APK_FILE_NAME)
        return if (file.exists() && file.length() > 1024L) file else null
    }

    fun isPendingInstall(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_PENDING_INSTALL, false)
    }

    fun setPendingInstall(context: Context, pending: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_PENDING_INSTALL, pending).apply()
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openUnknownAppSourcesSettings(context: Context) {
        setPendingInstall(context, true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): Result<Unit> = runCatching {
        if (!canRequestPackageInstalls(context)) {
            openUnknownAppSourcesSettings(context)
            return@runCatching
        }
        setPendingInstall(context, false)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
    }

    /**
     * Called on application resume (e.g. from MainActivity.onResume or Lifecycle.Event.ON_RESUME).
     * If the user was redirected to Settings to grant install permission and has now granted it,
     * immediately starts installing the downloaded CloakWeb-update.apk without re-downloading.
     */
    fun checkAndResumePendingInstall(context: Context): Boolean {
        if (!isPendingInstall(context)) return false
        if (canRequestPackageInstalls(context)) {
            val apk = getDownloadedUpdateApk(context)
            if (apk != null) {
                setPendingInstall(context, false)
                launchApkInstaller(context, apk)
                return true
            } else {
                setPendingInstall(context, false)
            }
        }
        return false
    }
}

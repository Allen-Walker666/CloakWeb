package com.example.data

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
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

    const val PREFS_NAME = "cloakweb_update_prefs"
    const val KEY_DOWNLOAD_ID = "active_download_id"
    const val KEY_UPDATE_VERSION_CODE = "active_update_version_code"
    private const val KEY_PENDING_INSTALL = "pending_install_after_permission"

    /**
     * Checks if the first 2 bytes of the file match the standard ZIP/APK header 0x50, 0x4B ('P', 'K').
     */
    fun validateApkHeader(file: File): Boolean {
        if (!file.exists() || file.length() < 2L) return false
        return runCatching {
            file.inputStream().use { input ->
                val b1 = input.read()
                val b2 = input.read()
                b1 == 0x50 && b2 == 0x4B
            }
        }.getOrDefault(false)
    }

    /**
     * Validates that the APK file exists, is larger than 1 MB (1_048_576 bytes), and has a valid ZIP/APK header.
     */
    fun validateApkFile(file: File): Boolean {
        return file.exists() && file.length() > 1_048_576L && validateApkHeader(file)
    }

    /**
     * Cleans up broken, incomplete, or outdated update APKs in cacheDir and externalFilesDir(Environment.DIRECTORY_DOWNLOADS).
     */
    fun cleanupBrokenUpdates(context: Context) {
        runCatching {
            val currentVersionCode = BuildConfig.VERSION_CODE
            val activeDownloadId = getActiveDownloadId(context)
            val activeBuildCode = getActiveDownloadBuildCode(context)
            val dirs = listOfNotNull(
                context.cacheDir,
                context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            )
            for (dir in dirs) {
                if (!dir.exists() || !dir.isDirectory) continue
                val files = dir.listFiles() ?: continue
                for (file in files) {
                    val name = file.name
                    val matchesPattern = name.startsWith("CloakWeb-update", ignoreCase = true) ||
                        name.equals("update.apk", ignoreCase = true) ||
                        name.endsWith(".apk.part", ignoreCase = true)
                    if (!matchesPattern) continue

                    val fileBuildCode = parseBuildCode(name)
                    // If file is currently being actively downloaded by DownloadManager, keep it
                    if (activeDownloadId != null && activeBuildCode != null && fileBuildCode == activeBuildCode &&
                        name == "CloakWeb-update-$activeBuildCode.apk"
                    ) {
                        continue
                    }

                    val isBrokenOrOld = file.length() < 1_048_576L ||
                        (fileBuildCode != null && fileBuildCode <= currentVersionCode) ||
                        !validateApkHeader(file)

                    if (isBrokenOrOld) {
                        runCatching { file.delete() }
                    }
                }
            }
        }
    }

    fun getActiveDownloadId(context: Context): Long? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val id = prefs.getLong(KEY_DOWNLOAD_ID, -1L)
        return if (id != -1L) id else null
    }

    fun getActiveDownloadBuildCode(context: Context): Int? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val code = prefs.getInt(KEY_UPDATE_VERSION_CODE, -1)
        return if (code != -1) code else null
    }

    fun clearActiveDownload(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .remove(KEY_DOWNLOAD_ID)
            .remove(KEY_UPDATE_VERSION_CODE)
            .apply()
    }

    fun enqueueDownload(context: Context, update: AppUpdateInfo): Long {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val fileName = "CloakWeb-update-${update.buildCode}.apk"
        val destFile = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), fileName)
        if (destFile.exists()) {
            runCatching { destFile.delete() }
        }

        // Remove any prior active download task
        getActiveDownloadId(context)?.let { oldId ->
            runCatching { dm.remove(oldId) }
        }

        val request = DownloadManager.Request(Uri.parse(update.downloadUrl)).apply {
            setTitle("CloakWeb Update ${update.displayVersion}")
            setDescription("Загрузка обновления...")
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setAllowedOverMetered(true)
            setAllowedOverRoaming(true)
            setMimeType("application/vnd.android.package-archive")
            setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, fileName)
        }

        val downloadId = dm.enqueue(request)
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putLong(KEY_DOWNLOAD_ID, downloadId)
            .putInt(KEY_UPDATE_VERSION_CODE, update.buildCode)
            .apply()
        return downloadId
    }

    sealed class DownloadStatus {
        data class Running(val downloadedBytes: Long, val totalBytes: Long, val fraction: Float?) : DownloadStatus()
        data class Success(val file: File) : DownloadStatus()
        data class Failed(val message: String) : DownloadStatus()
        object NotFound : DownloadStatus()
    }

    fun queryDownloadStatus(context: Context, downloadId: Long, buildCode: Int): DownloadStatus {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
            ?: return DownloadStatus.Failed("DownloadManager недоступен")
        val cursor = runCatching {
            dm.query(DownloadManager.Query().setFilterById(downloadId))
        }.getOrNull() ?: return DownloadStatus.NotFound

        return cursor.use { c ->
            if (!c.moveToFirst()) {
                DownloadStatus.NotFound
            } else {
                val statusCol = c.getColumnIndex(DownloadManager.COLUMN_STATUS)
                val status = if (statusCol != -1) c.getInt(statusCol) else -1
                when (status) {
                    DownloadManager.STATUS_RUNNING, DownloadManager.STATUS_PAUSED, DownloadManager.STATUS_PENDING -> {
                        val downloadedCol = c.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                        val totalCol = c.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                        val downloaded = if (downloadedCol != -1) c.getLong(downloadedCol) else 0L
                        val total = if (totalCol != -1) c.getLong(totalCol) else -1L
                        val fraction = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else null
                        DownloadStatus.Running(downloaded, total, fraction)
                    }
                    DownloadManager.STATUS_SUCCESSFUL -> {
                        val fileName = "CloakWeb-update-$buildCode.apk"
                        val file = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), fileName)
                        if (validateApkFile(file)) {
                            clearActiveDownload(context)
                            DownloadStatus.Success(file)
                        } else {
                            runCatching { file.delete() }
                            runCatching { dm.remove(downloadId) }
                            clearActiveDownload(context)
                            DownloadStatus.Failed("Файл обновления повреждён или не прошёл проверку")
                        }
                    }
                    DownloadManager.STATUS_FAILED -> {
                        val reasonCol = c.getColumnIndex(DownloadManager.COLUMN_REASON)
                        val reason = if (reasonCol != -1) c.getInt(reasonCol) else -1
                        val fileName = "CloakWeb-update-$buildCode.apk"
                        val file = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), fileName)
                        runCatching { file.delete() }
                        runCatching { dm.remove(downloadId) }
                        clearActiveDownload(context)
                        val reasonMsg = when (reason) {
                            DownloadManager.ERROR_CANNOT_RESUME -> "Невозможно возобновить загрузку"
                            DownloadManager.ERROR_DEVICE_NOT_FOUND -> "Внешний накопитель не найден"
                            DownloadManager.ERROR_FILE_ALREADY_EXISTS -> "Файл уже существует"
                            DownloadManager.ERROR_FILE_ERROR -> "Ошибка файловой системы"
                            DownloadManager.ERROR_HTTP_DATA_ERROR -> "Ошибка данных HTTP"
                            DownloadManager.ERROR_INSUFFICIENT_SPACE -> "Недостаточно места на накопителе"
                            DownloadManager.ERROR_TOO_MANY_REDIRECTS -> "Слишком много перенаправлений"
                            DownloadManager.ERROR_UNHANDLED_HTTP_CODE -> "Неизвестный HTTP код ошибки"
                            else -> "Ошибка загрузки обновления (код: $reason)"
                        }
                        DownloadStatus.Failed(reasonMsg)
                    }
                    else -> DownloadStatus.Running(0L, -1L, null)
                }
            }
        }
    }

    fun cancelDownload(context: Context, downloadId: Long) {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
        runCatching { dm?.remove(downloadId) }
        val buildCode = getActiveDownloadBuildCode(context)
        if (buildCode != null) {
            val file = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "CloakWeb-update-$buildCode.apk")
            runCatching { file.delete() }
        }
        clearActiveDownload(context)
    }

    fun getDownloadedUpdateApk(context: Context, buildCode: Int? = null): File? {
        val downloadDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        if (downloadDir != null && downloadDir.exists()) {
            if (buildCode != null) {
                val target = File(downloadDir, "CloakWeb-update-$buildCode.apk")
                if (validateApkFile(target)) return target
            } else {
                val candidates = downloadDir.listFiles { file ->
                    file.name.startsWith("CloakWeb-update-") && file.name.endsWith(".apk")
                }?.sortedByDescending { parseBuildCode(it.name) ?: 0 }
                val best = candidates?.firstOrNull { validateApkFile(it) }
                if (best != null) return best
            }
        }
        val cacheFile = File(context.applicationContext.cacheDir, UPDATE_APK_FILE_NAME)
        if (validateApkFile(cacheFile)) return cacheFile
        return null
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

    fun checkAndResumePendingInstall(context: Context): Boolean {
        if (!isPendingInstall(context)) return false
        if (canRequestPackageInstalls(context)) {
            val apk = getDownloadedUpdateApk(context)
            if (apk != null && validateApkFile(apk)) {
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

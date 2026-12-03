package com.example.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtensionController
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Manages Mozilla GeckoView WebExtensions (.xpi) via [GeckoRuntime.webExtensionController].
 *
 * Supports:
 * - Downloading and installing uBlock Origin directly from addons.mozilla.org
 * - Installing local `.xpi` files copied from SAF `content://` URIs into app cache
 * - Listing, enabling/disabling, and uninstalling user-installed extensions
 */
object GeckoExtensionManager {

    const val UBLOCK_ORIGIN_XPI_URL =
        "https://addons.mozilla.org/firefox/downloads/latest/ublock-origin/latest.xpi"

    private const val MAX_XPI_BYTES = 50L * 1024L * 1024L // 50 MB safety cap
    private const val DOWNLOAD_TIMEOUT_MS = 25_000
    private const val EXTENSION_OP_TIMEOUT_MS = 35_000L

    @Volatile
    private var promptDelegateAttachedTo: GeckoRuntime? = null

    private fun ensurePromptDelegate(runtime: GeckoRuntime) {
        if (promptDelegateAttachedTo === runtime) return
        runtime.webExtensionController.setPromptDelegate(
            object : WebExtensionController.PromptDelegate {
                override fun onInstallPromptRequest(
                    extension: WebExtension,
                    permissions: Array<out String>,
                    origins: Array<out String>,
                    dataCollectionPermissions: Array<out String>
                ): GeckoResult<WebExtension.PermissionPromptResponse> {
                    return GeckoResult.fromValue(
                        WebExtension.PermissionPromptResponse(true, true, false)
                    )
                }

                override fun onUpdatePrompt(
                    extension: WebExtension,
                    permissions: Array<out String>,
                    origins: Array<out String>,
                    dataCollectionPermissions: Array<out String>
                ): GeckoResult<AllowOrDeny> {
                    return GeckoResult.fromValue(AllowOrDeny.ALLOW)
                }

                override fun onOptionalPrompt(
                    extension: WebExtension,
                    permissions: Array<out String>,
                    origins: Array<out String>,
                    dataCollectionPermissions: Array<out String>
                ): GeckoResult<AllowOrDeny> {
                    return GeckoResult.fromValue(AllowOrDeny.ALLOW)
                }
            }
        )
        promptDelegateAttachedTo = runtime
    }

    private suspend fun <T> GeckoResult<T>.awaitResult(): T? =
        suspendCancellableCoroutine { cont ->
            this.accept(
                { value ->
                    if (cont.isActive) cont.resume(value)
                },
                { error ->
                    if (cont.isActive) {
                        cont.resumeWithException(
                            error ?: IllegalStateException("GeckoView WebExtension operation failed")
                        )
                    }
                }
            )
        }

    private fun isUserExtension(ext: WebExtension): Boolean {
        if (ext.isBuiltIn) return false
        if (ext.id.equals(GeckoEngineManager.EXTRACTOR_EXTENSION_ID, ignoreCase = true)) return false
        return true
    }

    private fun WebExtension.toUiItem(): InstalledExtensionItem {
        val meta = this.metaData
        val displayName = meta.name.takeIf { !it.isNullOrBlank() } ?: this.id
        val ver = meta.version.takeIf { !it.isNullOrBlank() } ?: "1.0"
        val desc = meta.description.orEmpty().trim()
        return InstalledExtensionItem(
            id = this.id,
            name = displayName,
            version = ver,
            description = desc,
            enabled = meta.enabled
        )
    }

    private fun extensionsCacheDir(context: Context): File {
        val dir = File(context.applicationContext.cacheDir, "extensions")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    suspend fun listExtensions(
        context: Context,
        settings: BrowserSettings,
        activeProfile: DeviceProfile?
    ): Result<List<InstalledExtensionItem>> = runCatching {
        withTimeout(EXTENSION_OP_TIMEOUT_MS) {
            withContext(Dispatchers.Main) {
                val rt = GeckoEngineManager.getOrCreateRuntime(context, settings, activeProfile)
                ensurePromptDelegate(rt)
                val list = rt.webExtensionController.list().awaitResult().orEmpty()
                list.filter { isUserExtension(it) }
                    .map { it.toUiItem() }
                    .sortedBy { it.name.lowercase() }
            }
        }
    }

    suspend fun installUBlockOrigin(
        context: Context,
        settings: BrowserSettings,
        activeProfile: DeviceProfile?
    ): Result<InstalledExtensionItem> = runCatching {
        val downloadedFile = withContext(Dispatchers.IO) {
            val outFile = File(extensionsCacheDir(context), "ublock-origin-latest.xpi")
            downloadXpiFile(UBLOCK_ORIGIN_XPI_URL, outFile)
            outFile
        }
        try {
            installFromLocalFile(context, downloadedFile, settings, activeProfile)
        } finally {
            runCatching { downloadedFile.delete() }
        }
    }

    suspend fun installFromContentUri(
        context: Context,
        sourceUri: Uri,
        settings: BrowserSettings,
        activeProfile: DeviceProfile?
    ): Result<InstalledExtensionItem> = runCatching {
        val tempFile = withContext(Dispatchers.IO) {
            val outFile = File(
                extensionsCacheDir(context),
                "user_ext_${System.currentTimeMillis()}.xpi"
            )
            copyContentUriToXpiFile(context, sourceUri, outFile)
            outFile
        }
        try {
            installFromLocalFile(context, tempFile, settings, activeProfile)
        } finally {
            runCatching { tempFile.delete() }
        }
    }

    private suspend fun installFromLocalFile(
        context: Context,
        file: File,
        settings: BrowserSettings,
        activeProfile: DeviceProfile?
    ): InstalledExtensionItem {
        if (!file.exists() || file.length() < 4L) {
            throw IOException("Файл расширения повреждён или пуст")
        }
        val fileUri = Uri.fromFile(file).toString()
        return withTimeout(EXTENSION_OP_TIMEOUT_MS) {
            withContext(Dispatchers.Main) {
                val rt = GeckoEngineManager.getOrCreateRuntime(context, settings, activeProfile)
                ensurePromptDelegate(rt)
                val installed = rt.webExtensionController
                    .install(fileUri, WebExtensionController.INSTALLATION_METHOD_FROM_FILE)
                    .awaitResult()
                    ?: throw IllegalStateException("GeckoView не вернул установленное расширение")
                // Best effort: allow in incognito/private tabs too
                runCatching {
                    rt.webExtensionController
                        .setAllowedInPrivateBrowsing(installed, true)
                        .awaitResult()
                }
                installed.toUiItem()
            }
        }
    }

    suspend fun setExtensionEnabled(
        context: Context,
        extensionId: String,
        enabled: Boolean,
        settings: BrowserSettings,
        activeProfile: DeviceProfile?
    ): Result<List<InstalledExtensionItem>> = runCatching {
        withTimeout(EXTENSION_OP_TIMEOUT_MS) {
            withContext(Dispatchers.Main) {
                val rt = GeckoEngineManager.getOrCreateRuntime(context, settings, activeProfile)
                ensurePromptDelegate(rt)
                val controller = rt.webExtensionController
                val existing = controller.list().awaitResult().orEmpty()
                    .firstOrNull { it.id == extensionId && isUserExtension(it) }
                    ?: throw IllegalStateException("Расширение не найдено")

                if (enabled) {
                    controller.enable(existing, WebExtensionController.EnableSource.USER).awaitResult()
                } else {
                    controller.disable(existing, WebExtensionController.EnableSource.USER).awaitResult()
                }

                controller.list().awaitResult().orEmpty()
                    .filter { isUserExtension(it) }
                    .map { it.toUiItem() }
                    .sortedBy { it.name.lowercase() }
            }
        }
    }

    suspend fun uninstallExtension(
        context: Context,
        extensionId: String,
        settings: BrowserSettings,
        activeProfile: DeviceProfile?
    ): Result<List<InstalledExtensionItem>> = runCatching {
        withTimeout(EXTENSION_OP_TIMEOUT_MS) {
            withContext(Dispatchers.Main) {
                val rt = GeckoEngineManager.getOrCreateRuntime(context, settings, activeProfile)
                ensurePromptDelegate(rt)
                val controller = rt.webExtensionController
                val existing = controller.list().awaitResult().orEmpty()
                    .firstOrNull { it.id == extensionId && isUserExtension(it) }
                    ?: throw IllegalStateException("Расширение не найдено")

                controller.uninstall(existing).awaitResult()

                controller.list().awaitResult().orEmpty()
                    .filter { isUserExtension(it) }
                    .map { it.toUiItem() }
                    .sortedBy { it.name.lowercase() }
            }
        }
    }

    private fun downloadXpiFile(initialUrl: String, destFile: File) {
        var currentUrl = initialUrl
        var redirects = 0
        while (redirects < 6) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = DOWNLOAD_TIMEOUT_MS
                readTimeout = DOWNLOAD_TIMEOUT_MS
                instanceFollowRedirects = false
                setRequestProperty(
                    "User-Agent",
                    "Mozilla/5.0 (Android 14; Mobile; rv:136.0) Gecko/136.0 Firefox/136.0"
                )
            }
            try {
                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location")
                        ?: throw IOException("Пустой редирект при загрузке .xpi")
                    val nextUrl = URL(URL(currentUrl), location).toString()
                    if (!nextUrl.startsWith("https://", ignoreCase = true)) {
                        throw IOException("Небезопасный редирект при загрузке .xpi")
                    }
                    currentUrl = nextUrl
                    redirects += 1
                    continue
                }
                if (code !in 200..299) {
                    throw IOException("Сервер addons.mozilla.org вернул HTTP $code")
                }
                val contentLength = conn.contentLengthLong
                if (contentLength > MAX_XPI_BYTES) {
                    throw IOException("Файл расширения слишком большой")
                }
                conn.inputStream.use { input ->
                    writeAndValidateZipStream(input, destFile)
                }
                return
            } finally {
                conn.disconnect()
            }
        }
        throw IOException("Слишком много перенаправлений при загрузке uBlock Origin")
    }

    private fun copyContentUriToXpiFile(context: Context, sourceUri: Uri, destFile: File) {
        val stream = context.contentResolver.openInputStream(sourceUri)
            ?: throw IOException("Не удалось открыть выбранный файл .xpi")
        stream.use { input ->
            writeAndValidateZipStream(input, destFile)
        }
    }

    private fun writeAndValidateZipStream(input: java.io.InputStream, destFile: File) {
        var total = 0L
        val buffer = ByteArray(16 * 1024)
        var firstTwoChecked = false
        val header = ByteArray(2)
        var headerCount = 0

        destFile.outputStream().use { out ->
            while (true) {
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
                            throw IOException("Выбранный файл не является корректным архивом .xpi")
                        }
                    }
                }
                total += read
                if (total > MAX_XPI_BYTES) {
                    throw IOException("Размер файла .xpi превышает 50 МБ")
                }
                out.write(buffer, 0, read)
            }
        }
        if (total < 22L || !firstTwoChecked) {
            runCatching { destFile.delete() }
            throw IOException("Файл .xpi повреждён или пуст")
        }
    }
}

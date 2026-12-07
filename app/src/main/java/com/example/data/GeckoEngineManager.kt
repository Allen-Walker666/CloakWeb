package com.example.data

import android.content.Context
import android.net.Uri
import android.system.Os
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.StorageController
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtensionController
import java.io.File
import java.util.Collections
import java.util.TimeZone
import java.util.UUID
import java.util.WeakHashMap
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

/**
 * Process-wide singleton manager for Mozilla GeckoView.
 *
 * Ensures [GeckoRuntime.create] is called strictly once per process lifetime
 * so Activity recreation never triggers duplicate runtime crashes.
 */
object GeckoEngineManager {

    private const val CONFIG_FILE_NAME = "cloakweb-geckoview-config.yaml"
    private const val EXTRACTOR_EXTENSION_URI = "resource://android/assets/cloak_extractor/"
    internal const val EXTRACTOR_EXTENSION_ID = "cloakweb-extractor@cloakweb.local"
    private const val EXTRACTOR_NATIVE_APP = "cloakweb_extractor"

    private const val TRANSLATOR_EXTENSION_URI = "resource://android/assets/translator/"
    internal const val TRANSLATOR_EXTENSION_ID = "translator@cloakweb.local"
    private const val TRANSLATOR_NATIVE_APP = "cloakweb_translator"

    @Volatile
    var defaultTargetLanguage: String = "ru"

    @Volatile
    var onDynamicNodesExtracted: ((session: GeckoSession, frameId: Int, segments: List<TextNodeSegment>) -> Unit)? = null

    @Volatile
    var onPageLanguageDetected: ((session: GeckoSession, pageUrl: String, htmlLang: String, sample: String) -> Unit)? = null

    @Volatile
    var onDownloadDataUrl: ((session: GeckoSession, dataUrl: String, filename: String) -> Unit)? = null

    @Volatile
    var onDownloadUrl: ((session: GeckoSession, url: String, filename: String) -> Unit)? = null

    @Volatile
    var onPullProgress: ((session: GeckoSession, progress: Float) -> Unit)? = null

    @Volatile
    var onTriggerRefresh: ((session: GeckoSession) -> Unit)? = null

    private val GOOGLE_AUTH_HOSTS = setOf(
        "accounts.google.com",
        "googleusercontent.com",
        "accounts.youtube.com"
    )

    private const val CLEAN_CHROME_MOBILE_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Mobile Safari/537.36"
    private const val CLEAN_CHROME_DESKTOP_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36"

    @Volatile
    private var runtime: GeckoRuntime? = null

    @Volatile
    private var extractorExtension: WebExtension? = null

    @Volatile
    private var translatorExtension: WebExtension? = null

    @Volatile
    private var activityDelegate: GeckoRuntime.ActivityDelegate? = null

    @Volatile
    private var googleAuthCookieBypassActive: Boolean = false

    private var lastConfigSignature: String = ""

    fun isGoogleAuthUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val host = runCatching { Uri.parse(url).host?.lowercase() }.getOrNull() ?: return false
        return GOOGLE_AUTH_HOSTS.any { allowed ->
            host == allowed || host.endsWith(".$allowed")
        }
    }

    @Synchronized
    fun setActivityDelegate(delegate: GeckoRuntime.ActivityDelegate?) {
        activityDelegate = delegate
        runCatching {
            runtime?.activityDelegate = delegate
        }
    }

    fun setGoogleAuthCookieBypass(
        active: Boolean,
        settings: BrowserSettings,
        activeProfile: DeviceProfile?
    ) {
        if (googleAuthCookieBypassActive == active) return
        googleAuthCookieBypassActive = active
        syncRuntimeSettings(settings, activeProfile)
    }

    private val attachedSessions = Collections.synchronizedSet(
        Collections.newSetFromMap(WeakHashMap<GeckoSession, Boolean>())
    )
    private val sessionPorts = Collections.synchronizedMap(
        WeakHashMap<GeckoSession, WebExtension.Port>()
    )
    private val pendingExtractions = ConcurrentHashMap<String, CompletableDeferred<String>>()
    private val pendingFormActions = ConcurrentHashMap<String, CompletableDeferred<Int>>()
    private val pendingCookieExtractions = ConcurrentHashMap<String, CompletableDeferred<Pair<String, String>>>()

    data class TranslatorPortEntry(
        val portId: Int,
        val port: WebExtension.Port
    )

    private val nextTranslatorPortId = AtomicInteger(1)

    private val translatorAttachedSessions = Collections.synchronizedSet(
        Collections.newSetFromMap(WeakHashMap<GeckoSession, Boolean>())
    )
    private val translatorBoundSessions = Collections.synchronizedMap(
        WeakHashMap<GeckoSession, WebExtension>()
    )
    private val translatorSessionPorts = Collections.synchronizedMap(
        WeakHashMap<GeckoSession, CopyOnWriteArrayList<TranslatorPortEntry>>()
    )
    private val translatorTabPorts = ConcurrentHashMap<String, CopyOnWriteArrayList<TranslatorPortEntry>>()
    private val sessionToTabId = Collections.synchronizedMap(
        WeakHashMap<GeckoSession, String>()
    )
    private val sessionActiveTargetLang = Collections.synchronizedMap(
        WeakHashMap<GeckoSession, String>()
    )
    private val pendingTranslatorExtract = ConcurrentHashMap<String, CompletableDeferred<List<TextNodeSegment>>>()
    private val pendingTranslatorApply = ConcurrentHashMap<String, CompletableDeferred<Int>>()
    private val pendingTranslatorRestore = ConcurrentHashMap<String, CompletableDeferred<Int>>()

    @Synchronized
    fun getOrCreateRuntime(
        context: Context,
        settings: BrowserSettings = BrowserSettings(),
        activeProfile: DeviceProfile? = null
    ): GeckoRuntime {
        runtime?.let { existing ->
            syncRuntimeSettings(existing, settings, activeProfile)
            return existing
        }

        val appContext = context.applicationContext
        val configFile = writePrivacyConfigFile(
            appContext = appContext,
            resistFingerprinting = shouldEnableResistFingerprinting(activeProfile),
            webRtcProtection = activeProfile?.layers?.webRtcProtection ?: settings.defaultWebRtcProtection
        )

        val contentBlockingSettings = ContentBlocking.Settings.Builder()
            .antiTracking(
                if (settings.adBlockEnabled) {
                    ContentBlocking.AntiTracking.STRICT
                } else {
                    ContentBlocking.AntiTracking.NONE
                }
            )
            .safeBrowsing(ContentBlocking.SafeBrowsing.DEFAULT)
            .cookieBehavior(resolveCookieBehavior(settings))
            .build()

        val runtimeSettingsBuilder = GeckoRuntimeSettings.Builder()
            .contentBlocking(contentBlockingSettings)
            .preferredColorScheme(resolveColorScheme(settings))
            .aboutConfigEnabled(true)
            .extensionsProcessEnabled(true)
            .extensionsWebAPIEnabled(true)
            .javaScriptEnabled(settings.javaScriptEnabled)
            .automaticFontSizeAdjustment(false)
            .fontSizeFactor(settings.textZoomPercent / 100f)
            .forceUserScalableEnabled(true)
            .remoteDebuggingEnabled(false)

        if (configFile != null && configFile.exists()) {
            runtimeSettingsBuilder.configFilePath(configFile.absolutePath)
        }
        applyProfileTimezone(activeProfile)
        resolveProfileLocales(activeProfile)?.let { locales ->
            runtimeSettingsBuilder.locales(locales)
        }

        val created = try {
            GeckoRuntime.create(appContext, runtimeSettingsBuilder.build())
        } catch (t: Throwable) {
            android.util.Log.e("GeckoEngineManager", "Failed to create GeckoRuntime with custom settings, falling back to basic settings", t)
            try {
                GeckoRuntime.create(appContext)
            } catch (fallbackErr: Throwable) {
                android.util.Log.e("GeckoEngineManager", "Critical: Failed to create GeckoRuntime with basic settings", fallbackErr)
                throw fallbackErr
            }
        }

        try {
            registerExtensionDelegates(created)
        } catch (t: Throwable) {
            android.util.Log.e("GeckoEngineManager", "Failed to registerExtensionDelegates", t)
        }
        activityDelegate?.let { delegate ->
            runCatching { created.activityDelegate = delegate }
        }
        runtime = created
        lastConfigSignature = buildRuntimeSignature(settings, activeProfile)
        try {
            installBuiltInTextExtractor(created)
        } catch (t: Throwable) {
            android.util.Log.e("GeckoEngineManager", "Failed to install built-in text extractor", t)
        }
        try {
            installBuiltInTranslator(created)
        } catch (t: Throwable) {
            android.util.Log.e("GeckoEngineManager", "Failed to install built-in translator", t)
        }
        return created
    }

    private fun registerExtensionDelegates(rt: GeckoRuntime) {
        val controller = rt.webExtensionController
        controller.promptDelegate = object : WebExtensionController.PromptDelegate {
            override fun onInstallPromptRequest(
                extension: WebExtension,
                permissions: Array<out String>,
                origins: Array<out String>,
                dataCollectionPermissions: Array<out String>
            ): GeckoResult<WebExtension.PermissionPromptResponse> {
                return GeckoResult.fromValue(
                    WebExtension.PermissionPromptResponse(true, true, true)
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
        controller.setAddonManagerDelegate(
            object : WebExtensionController.AddonManagerDelegate {
                override fun onInstalling(extension: WebExtension) = Unit
                override fun onInstalled(extension: WebExtension) = Unit
                override fun onInstallationFailed(
                    extension: WebExtension?,
                    installException: WebExtension.InstallException
                ) = Unit
                override fun onEnabling(extension: WebExtension) = Unit
                override fun onEnabled(extension: WebExtension) = Unit
                override fun onDisabling(extension: WebExtension) = Unit
                override fun onDisabled(extension: WebExtension) = Unit
                override fun onUninstalling(extension: WebExtension) = Unit
                override fun onUninstalled(extension: WebExtension) = Unit
                override fun onOptionalPermissionsChanged(extension: WebExtension) = Unit
                override fun onReady(extension: WebExtension) = Unit
            }
        )
    }

    private fun installBuiltInTextExtractor(rt: GeckoRuntime) {
        try {
            rt.webExtensionController
                .ensureBuiltIn(EXTRACTOR_EXTENSION_URI, EXTRACTOR_EXTENSION_ID)
                .accept(
                    { ext ->
                        if (ext != null) {
                            extractorExtension = ext
                            val snapshot = synchronized(attachedSessions) { attachedSessions.toList() }
                            snapshot.forEach { session ->
                                runCatching { bindMessageDelegateToSession(session, ext) }
                            }
                        }
                    },
                    { err ->
                        android.util.Log.w("GeckoEngineManager", "Extractor ensureBuiltIn rejected: $err")
                    }
                )
        } catch (t: Throwable) {
            android.util.Log.e("GeckoEngineManager", "Exception during installBuiltInTextExtractor", t)
        }
    }

    private fun installBuiltInTranslator(rt: GeckoRuntime) {
        try {
            rt.webExtensionController
                .installBuiltIn(TRANSLATOR_EXTENSION_URI)
                .accept(
                    { ext ->
                        if (ext != null) {
                            translatorExtension = ext
                            val snapshot = synchronized(translatorAttachedSessions) { translatorAttachedSessions.toList() }
                            snapshot.forEach { session ->
                                runCatching { bindTranslatorDelegateToSession(session, ext) }
                            }
                        }
                    },
                    { installErr ->
                        android.util.Log.w("GeckoEngineManager", "installBuiltIn translator rejected ($installErr), attempting ensureBuiltIn fallback")
                        try {
                            rt.webExtensionController
                                .ensureBuiltIn(TRANSLATOR_EXTENSION_URI, TRANSLATOR_EXTENSION_ID)
                                .accept(
                                    { ext ->
                                        if (ext != null) {
                                            translatorExtension = ext
                                            val snapshot = synchronized(translatorAttachedSessions) { translatorAttachedSessions.toList() }
                                            snapshot.forEach { session ->
                                                runCatching { bindTranslatorDelegateToSession(session, ext) }
                                            }
                                        }
                                    },
                                    { err2 ->
                                        android.util.Log.e("GeckoEngineManager", "Translator ensureBuiltIn also failed: $err2")
                                    }
                                )
                        } catch (fallbackEx: Throwable) {
                            android.util.Log.e("GeckoEngineManager", "Exception in translator ensureBuiltIn fallback", fallbackEx)
                        }
                    }
                )
        } catch (t: Throwable) {
            android.util.Log.e("GeckoEngineManager", "Exception during installBuiltInTranslator", t)
        }
    }

    private fun getOrCreatePortList(session: GeckoSession): CopyOnWriteArrayList<TranslatorPortEntry> {
        synchronized(translatorSessionPorts) {
            val existing = translatorSessionPorts[session]
            if (existing != null) {
                sessionToTabId[session]?.let { tabId ->
                    translatorTabPorts[tabId] = existing
                }
                return existing
            }
            val created = CopyOnWriteArrayList<TranslatorPortEntry>()
            translatorSessionPorts[session] = created
            sessionToTabId[session]?.let { tabId ->
                translatorTabPorts[tabId] = created
            }
            return created
        }
    }

    fun getTranslatorPorts(session: GeckoSession): List<TranslatorPortEntry> {
        return synchronized(translatorSessionPorts) {
            translatorSessionPorts[session]?.toList().orEmpty()
        }
    }

    fun getTranslatorPortsForTab(tabId: String): List<TranslatorPortEntry> {
        return translatorTabPorts[tabId]?.toList().orEmpty()
    }

    private fun completePendingForPort(portId: Int) {
        val prefix = "${portId}_"
        pendingTranslatorExtract.keys.filter { it.startsWith(prefix) }.forEach { key ->
            pendingTranslatorExtract.remove(key)?.complete(emptyList())
        }
        pendingTranslatorApply.keys.filter { it.startsWith(prefix) }.forEach { key ->
            pendingTranslatorApply.remove(key)?.complete(0)
        }
        pendingTranslatorRestore.keys.filter { it.startsWith(prefix) }.forEach { key ->
            pendingTranslatorRestore.remove(key)?.complete(0)
        }
    }

    fun attachTranslator(session: GeckoSession, tabId: String? = null) {
        runCatching {
            translatorAttachedSessions.add(session)
            if (!tabId.isNullOrBlank()) {
                sessionToTabId[session] = tabId
                getOrCreatePortList(session)
            }
            translatorExtension?.let { ext ->
                bindTranslatorDelegateToSession(session, ext)
            }
        }.onFailure { t ->
            android.util.Log.e("GeckoEngineManager", "Failed to attachTranslator to session", t)
        }
    }

    fun detachTranslator(session: GeckoSession) {
        translatorAttachedSessions.remove(session)
        translatorBoundSessions.remove(session)
        val ports = synchronized(translatorSessionPorts) {
            val removed = translatorSessionPorts.remove(session)
            val tabId = sessionToTabId.remove(session)
            if (tabId != null && removed != null) {
                translatorTabPorts.remove(tabId, removed)
            }
            removed?.toList().orEmpty()
        }
        ports.forEach { completePendingForPort(it.portId) }
        resetSessionTranslationState(session)
    }

    fun resetSessionTranslationState(session: GeckoSession) {
        sessionActiveTargetLang.remove(session)
        val ports = getTranslatorPorts(session)
        ports.forEach { completePendingForPort(it.portId) }
    }

    private fun bindTranslatorDelegateToSession(session: GeckoSession, ext: WebExtension) {
        runCatching {
            if (translatorBoundSessions[session] === ext) return
            translatorBoundSessions[session] = ext
            session.webExtensionController.setMessageDelegate(
                ext,
                object : WebExtension.MessageDelegate {
                    override fun onConnect(port: WebExtension.Port) {
                        val portId = nextTranslatorPortId.getAndIncrement()
                        val portList = getOrCreatePortList(session)
                        if (portList.none { it.port === port }) {
                            portList.add(TranslatorPortEntry(portId = portId, port = port))
                        }

                        port.setDelegate(object : WebExtension.PortDelegate {
                            override fun onPortMessage(message: Any, port: WebExtension.Port) {
                                val json = message as? JSONObject ?: return
                                val reqId = json.optString("requestId", "")
                                when (json.optString("action")) {
                                    "extracted" -> {
                                        val items = json.optJSONArray("items")
                                        val list = mutableListOf<TextNodeSegment>()
                                        if (items != null) {
                                            for (i in 0 until items.length()) {
                                                val obj = items.optJSONObject(i) ?: continue
                                                val idx = if (obj.has("index")) {
                                                    obj.optInt("index", -1)
                                                } else {
                                                    obj.optInt("id", -1)
                                                }
                                                val text = obj.optString("text", "").trim()
                                                if (idx >= 0 && text.isNotBlank()) {
                                                    list.add(
                                                        TextNodeSegment(
                                                            index = idx,
                                                            text = text,
                                                            frameId = portId
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                        val deferred = if (reqId.isNotEmpty()) {
                                            pendingTranslatorExtract.remove(reqId)
                                        } else {
                                            null
                                        }
                                        if (deferred != null) {
                                            deferred.complete(list)
                                        } else if (list.isNotEmpty()) {
                                            onDynamicNodesExtracted?.invoke(session, portId, list)
                                        }
                                    }

                                    "applied" -> {
                                        val count = json.optInt("count", 0)
                                        if (reqId.isNotEmpty()) {
                                            pendingTranslatorApply.remove(reqId)?.complete(count)
                                        }
                                    }

                                    "restored" -> {
                                        val count = json.optInt("count", 0)
                                        if (reqId.isNotEmpty()) {
                                            pendingTranslatorRestore.remove(reqId)?.complete(count)
                                        }
                                    }

                                    "pageLanguageDetected" -> {
                                        val htmlLang = json.optString("htmlLang", "")
                                        val sample = json.optString("sample", "")
                                        val pageUrl = json.optString("url", "")
                                        onPageLanguageDetected?.invoke(session, pageUrl, htmlLang, sample)
                                    }

                                    "downloadDataUrl" -> {
                                        val dataUrl = json.optString("dataUrl", "")
                                        val filename = json.optString("filename", "")
                                        if (dataUrl.isNotBlank()) {
                                            onDownloadDataUrl?.invoke(session, dataUrl, filename)
                                        }
                                    }

                                    "downloadUrl" -> {
                                        val url = json.optString("url", "")
                                        val filename = json.optString("filename", "")
                                        if (url.isNotBlank()) {
                                            onDownloadUrl?.invoke(session, url, filename)
                                        }
                                    }

                                    "pullProgress" -> {
                                        val progress = json.optDouble("progress", 0.0)
                                            .toFloat()
                                            .coerceIn(0f, 1.2f)
                                        onPullProgress?.invoke(session, progress)
                                    }

                                    "triggerRefresh" -> {
                                        onTriggerRefresh?.invoke(session)
                                    }
                                }
                            }

                            override fun onDisconnect(port: WebExtension.Port) {
                                synchronized(translatorSessionPorts) {
                                    translatorSessionPorts[session]?.removeAll { it.port === port }
                                }
                                completePendingForPort(portId)
                            }
                        })

                        // Send initial frameId & current target language immediately upon connect
                        runCatching {
                            port.postMessage(
                                JSONObject().apply {
                                    put("action", "init")
                                    put("frameId", portId)
                                    put("targetLang", defaultTargetLanguage)
                                }
                            )
                        }

                        // If this tab is already in translated mode (e.g. an iframe like Google Apps menu
                        // just opened dynamically), immediately extract its nodes for dynamic translation
                        val activeLang = sessionActiveTargetLang[session]
                        if (!activeLang.isNullOrBlank()) {
                            runCatching {
                                port.postMessage(
                                    JSONObject().apply {
                                        put("action", "extract")
                                        put("targetLang", activeLang)
                                        put("frameId", portId)
                                        put("dynamic", true)
                                    }
                                )
                            }
                        }
                    }
                },
                TRANSLATOR_NATIVE_APP
            )
        }
    }

    fun attachTextExtractor(session: GeckoSession) {
        runCatching {
            attachedSessions.add(session)
            extractorExtension?.let { ext ->
                bindMessageDelegateToSession(session, ext)
            }
        }.onFailure { t ->
            android.util.Log.e("GeckoEngineManager", "Failed to attachTextExtractor to session", t)
        }
    }

    fun detachTextExtractor(session: GeckoSession) {
        attachedSessions.remove(session)
        sessionPorts.remove(session)
    }

    private fun bindMessageDelegateToSession(session: GeckoSession, ext: WebExtension) {
        runCatching {
            if (!session.isOpen) return
            session.webExtensionController.setMessageDelegate(
                ext,
                object : WebExtension.MessageDelegate {
                    override fun onConnect(port: WebExtension.Port) {
                        sessionPorts[session] = port
                        port.setDelegate(object : WebExtension.PortDelegate {
                            override fun onPortMessage(message: Any, port: WebExtension.Port) {
                                val json = message as? JSONObject ?: return
                                when (json.optString("type")) {
                                    "extracted_text" -> {
                                        val reqId = json.optString("requestId", "")
                                        val title = json.optString("title", "").trim()
                                        val text = json.optString("text", "").trim()
                                        val combined = buildString {
                                            if (title.isNotBlank()) {
                                                appendLine(title)
                                                appendLine()
                                            }
                                            append(text)
                                        }.trim()
                                        pendingExtractions.remove(reqId)?.complete(combined)
                                    }

                                    "autofill_result", "otp_result" -> {
                                        val reqId = json.optString("requestId", "")
                                        val filledCount = json.optInt("filledCount", 0)
                                        pendingFormActions.remove(reqId)?.complete(filledCount)
                                    }

                                    "cookies_result" -> {
                                        val reqId = json.optString("requestId", "")
                                        val host = json.optString("host", "").trim().lowercase()
                                        val cookie = json.optString("cookie", "").trim()
                                        pendingCookieExtractions.remove(reqId)?.complete(host to cookie)
                                    }
                                }
                            }

                            override fun onDisconnect(port: WebExtension.Port) {
                                if (sessionPorts[session] === port) {
                                    sessionPorts.remove(session)
                                }
                            }
                        })
                    }
                },
                EXTRACTOR_NATIVE_APP
            )
        }
    }

    /**
     * Requests live `document.body.innerText` from the currently rendered page inside [session]
     * without mutating the DOM. Returns null if the WebExtension port is unavailable or times out.
     */
    suspend fun extractLivePageText(session: GeckoSession, timeoutMs: Long = 2_500L): String? {
        val port = sessionPorts[session] ?: return null
        val reqId = UUID.randomUUID().toString()
        val deferred = CompletableDeferred<String>()
        pendingExtractions[reqId] = deferred
        return try {
            val payload = JSONObject().apply {
                put("type", "extract_text")
                put("requestId", reqId)
            }
            runCatching { port.postMessage(payload) }.onFailure {
                pendingExtractions.remove(reqId)
                return null
            }
            withTimeoutOrNull(timeoutMs) { deferred.await() }?.takeIf { it.isNotBlank() }
        } finally {
            pendingExtractions.remove(reqId)
        }
    }

    /**
     * Injects generated temporary account fields (email, password, name, username) into the active
     * page's form inputs via the built-in WebExtension, dispatching React/Vue-compatible input & change events.
     */
    suspend fun autofillTempAccount(
        session: GeckoSession,
        account: TempAccountRecord,
        timeoutMs: Long = 2_000L
    ): Int {
        val port = sessionPorts[session] ?: return 0
        val reqId = UUID.randomUUID().toString()
        val deferred = CompletableDeferred<Int>()
        pendingFormActions[reqId] = deferred
        return try {
            val payload = JSONObject().apply {
                put("type", "autofill_form")
                put("requestId", reqId)
                put("email", account.email)
                put("password", account.password)
                put("firstName", account.firstName)
                put("lastName", account.lastName)
                put("fullName", account.fullName)
                put("username", account.username)
            }
            runCatching { port.postMessage(payload) }.onFailure {
                pendingFormActions.remove(reqId)
                return 0
            }
            withTimeoutOrNull(timeoutMs) { deferred.await() } ?: 0
        } finally {
            pendingFormActions.remove(reqId)
        }
    }

    /**
     * Inserts a 4–8 digit verification/OTP code into the active page's verification field(s).
     */
    suspend fun fillVerificationCode(
        session: GeckoSession,
        code: String,
        timeoutMs: Long = 2_000L
    ): Int {
        val cleanCode = code.trim()
        if (cleanCode.isEmpty()) return 0
        val port = sessionPorts[session] ?: return 0
        val reqId = UUID.randomUUID().toString()
        val deferred = CompletableDeferred<Int>()
        pendingFormActions[reqId] = deferred
        return try {
            val payload = JSONObject().apply {
                put("type", "fill_otp")
                put("requestId", reqId)
                put("code", cleanCode)
            }
            runCatching { port.postMessage(payload) }.onFailure {
                pendingFormActions.remove(reqId)
                return 0
            }
            withTimeoutOrNull(timeoutMs) { deferred.await() } ?: 0
        } finally {
            pendingFormActions.remove(reqId)
        }
    }

    /**
     * Extracts `document.cookie` from [session] ONLY if the active document's hostname matches
     * [targetUrl]'s hostname (exact match or parent domain), preventing cross-origin cookie leaks
     * when handing off downloads to Android's [android.app.DownloadManager].
     */
    suspend fun extractSameOriginCookies(
        session: GeckoSession,
        targetUrl: String,
        timeoutMs: Long = 1_000L
    ): String? {
        val targetHost = runCatching { Uri.parse(targetUrl).host?.lowercase() }.getOrNull()
            ?.takeIf { it.isNotBlank() } ?: return null
        val port = sessionPorts[session] ?: return null
        val reqId = UUID.randomUUID().toString()
        val deferred = CompletableDeferred<Pair<String, String>>()
        pendingCookieExtractions[reqId] = deferred
        return try {
            val payload = JSONObject().apply {
                put("type", "get_cookies")
                put("requestId", reqId)
            }
            runCatching { port.postMessage(payload) }.onFailure {
                pendingCookieExtractions.remove(reqId)
                return null
            }
            val (pageHost, cookie) = withTimeoutOrNull(timeoutMs) { deferred.await() } ?: return null
            if (pageHost.isBlank() || cookie.isBlank()) return null
            val sameSite = targetHost == pageHost ||
                targetHost.endsWith(".$pageHost") ||
                pageHost.endsWith(".$targetHost")
            if (sameSite) cookie else null
        } finally {
            pendingCookieExtractions.remove(reqId)
        }
    }

    private suspend fun awaitTranslatorPorts(
        session: GeckoSession,
        waitTimeoutMs: Long = 1_500L
    ): List<TranslatorPortEntry> {
        val current = getTranslatorPorts(session)
        if (current.isNotEmpty()) return current
        translatorExtension?.let { ext ->
            bindTranslatorDelegateToSession(session, ext)
        }
        val start = System.currentTimeMillis()
        while (System.currentTimeMillis() - start < waitTimeoutMs) {
            val ports = getTranslatorPorts(session)
            if (ports.isNotEmpty()) return ports
            delay(80L)
        }
        return getTranslatorPorts(session)
    }

    private suspend fun extractFromSinglePort(
        entry: TranslatorPortEntry,
        targetLang: String,
        timeoutMs: Long
    ): List<TextNodeSegment>? {
        val reqId = "${entry.portId}_${UUID.randomUUID()}"
        val deferred = CompletableDeferred<List<TextNodeSegment>>()
        pendingTranslatorExtract[reqId] = deferred
        val payload = JSONObject().apply {
            put("action", "extract")
            put("targetLang", targetLang)
            put("frameId", entry.portId)
            put("requestId", reqId)
        }
        return try {
            val sent = runCatching { entry.port.postMessage(payload) }.isSuccess
            if (!sent) return null
            withTimeoutOrNull(timeoutMs) { deferred.await() }
        } finally {
            pendingTranslatorExtract.remove(reqId)
        }
    }

    /**
     * Extracts visible DOM Text nodes and attributes from ALL active ports (main page + all iframes)
     * in [session] via the CloakWeb Translator extension sending `{ action: "extract", frameId }`.
     */
    suspend fun extractTranslatableNodes(
        session: GeckoSession,
        targetLang: String = "ru",
        timeoutMs: Long = 3_500L
    ): List<TextNodeSegment> {
        sessionActiveTargetLang[session] = targetLang
        var ports = getTranslatorPorts(session)
        if (ports.isEmpty()) {
            runCatching {
                session.loadUri("javascript:window.dispatchEvent(new Event('cloakweb-translate-ping'));void(0);")
            }
            ports = awaitTranslatorPorts(session, 1_000L)
        }
        if (ports.isEmpty()) {
            sessionActiveTargetLang.remove(session)
            return emptyList()
        }

        val perPortTimeout = timeoutMs.coerceAtMost(2_500L)
        val results: List<List<TextNodeSegment>?> = coroutineScope {
            ports.map { entry ->
                async { extractFromSinglePort(entry, targetLang, perPortTimeout) }
            }.awaitAll()
        }

        if (results.all { it == null }) {
            // All ports dropped or timed out: ping and retry once
            runCatching {
                session.loadUri("javascript:window.dispatchEvent(new Event('cloakweb-translate-ping'));void(0);")
            }
            delay(250L)
            val retryPorts = awaitTranslatorPorts(session, 1_000L)
            if (retryPorts.isEmpty()) {
                sessionActiveTargetLang.remove(session)
                return emptyList()
            }
            val retryResults = coroutineScope {
                retryPorts.map { entry ->
                    async { extractFromSinglePort(entry, targetLang, perPortTimeout) }
                }.awaitAll()
            }
            val combinedRetry = retryResults.filterNotNull().flatten()
            if (combinedRetry.isEmpty()) {
                sessionActiveTargetLang.remove(session)
            }
            return combinedRetry
        }

        val combined = results.filterNotNull().flatten()
        if (combined.isEmpty()) {
            sessionActiveTargetLang.remove(session)
        }
        return combined
    }

    /**
     * Applies translated text strings strictly to the single port matching [frameId] in [session].
     */
    suspend fun applyTranslationsToFrame(
        session: GeckoSession,
        frameId: Int,
        translations: Map<Int, String>,
        timeoutMs: Long = 3_500L
    ): Int {
        if (translations.isEmpty()) return 0
        val entry = getTranslatorPorts(session).firstOrNull { it.portId == frameId } ?: return 0
        val reqId = "${entry.portId}_${UUID.randomUUID()}"
        val deferred = CompletableDeferred<Int>()
        pendingTranslatorApply[reqId] = deferred
        return try {
            val transObj = JSONObject().apply {
                translations.forEach { (idx, translated) ->
                    put(idx.toString(), translated)
                }
            }
            val payload = JSONObject().apply {
                put("action", "apply")
                put("frameId", entry.portId)
                put("requestId", reqId)
                put("translations", transObj)
            }
            val sent = runCatching { entry.port.postMessage(payload) }.isSuccess
            if (!sent) return 0
            withTimeoutOrNull(timeoutMs) { deferred.await() } ?: 0
        } finally {
            pendingTranslatorApply.remove(reqId)
        }
    }

    /**
     * Applies per-frame translated batches strictly to their corresponding ports in [session].
     */
    suspend fun applyTranslationsByFrame(
        session: GeckoSession,
        translationsByFrame: Map<Int, Map<Int, String>>,
        timeoutMs: Long = 3_500L
    ): Int {
        if (translationsByFrame.isEmpty()) return 0
        return coroutineScope {
            translationsByFrame.map { (frameId, frameTranslations) ->
                async {
                    applyTranslationsToFrame(session, frameId, frameTranslations, timeoutMs)
                }
            }.awaitAll().sum()
        }
    }

    /**
     * Applies translated text strings back to corresponding DOM Text nodes in [session] via
     * sending `{ action: "apply", frameId, translations }` to either the specified [frameId]
     * or all active ports of the session.
     */
    suspend fun applyTranslationsToSession(
        session: GeckoSession,
        translations: Map<Int, String>,
        frameId: Int? = null,
        timeoutMs: Long = 3_500L
    ): Int {
        if (translations.isEmpty()) return 0
        if (frameId != null) {
            return applyTranslationsToFrame(session, frameId, translations, timeoutMs)
        }
        val ports = awaitTranslatorPorts(session, 1_000L)
        if (ports.isEmpty()) return 0
        return coroutineScope {
            ports.map { entry ->
                async {
                    applyTranslationsToFrame(session, entry.portId, translations, timeoutMs)
                }
            }.awaitAll().sum()
        }
    }

    /**
     * Shows original untranslated text in ALL active ports (main page + iframes) of [session].
     */
    suspend fun showSessionOriginal(session: GeckoSession): Boolean {
        val ports = awaitTranslatorPorts(session, 1_000L)
        if (ports.isEmpty()) return false
        var anySent = false
        ports.forEach { entry ->
            val ok = runCatching {
                entry.port.postMessage(
                    JSONObject().apply {
                        put("action", "show_original")
                        put("frameId", entry.portId)
                    }
                )
                true
            }.getOrDefault(false)
            if (ok) anySent = true
        }
        return anySent
    }

    /**
     * Restores translated text in ALL active ports (main page + iframes) of [session].
     */
    suspend fun showSessionTranslated(session: GeckoSession): Boolean {
        val ports = awaitTranslatorPorts(session, 1_000L)
        if (ports.isEmpty()) return false
        var anySent = false
        ports.forEach { entry ->
            val ok = runCatching {
                entry.port.postMessage(
                    JSONObject().apply {
                        put("action", "show_translated")
                        put("frameId", entry.portId)
                    }
                )
                true
            }.getOrDefault(false)
            if (ok) anySent = true
        }
        return anySent
    }

    /**
     * Restores all translated DOM Text nodes in ALL active ports (main page + iframes) of [session]
     * to their original text via sending `{ action: "restore", frameId }`.
     */
    suspend fun restoreSessionOriginalText(
        session: GeckoSession,
        timeoutMs: Long = 3_000L
    ): Int {
        sessionActiveTargetLang.remove(session)
        val ports = awaitTranslatorPorts(session, 1_000L)
        if (ports.isEmpty()) return 0
        val perPortTimeout = timeoutMs.coerceAtMost(2_000L)
        return coroutineScope {
            ports.map { entry ->
                async {
                    val reqId = "${entry.portId}_${UUID.randomUUID()}"
                    val deferred = CompletableDeferred<Int>()
                    pendingTranslatorRestore[reqId] = deferred
                    try {
                        val payload = JSONObject().apply {
                            put("action", "restore")
                            put("frameId", entry.portId)
                            put("requestId", reqId)
                        }
                        val sent = runCatching { entry.port.postMessage(payload) }.isSuccess
                        if (!sent) return@async 0
                        withTimeoutOrNull(perPortTimeout) { deferred.await() } ?: 0
                    } finally {
                        pendingTranslatorRestore.remove(reqId)
                    }
                }
            }.awaitAll().sum()
        }
    }

    suspend fun collectTranslatableTextNodes(
        session: GeckoSession,
        targetLang: String = "ru",
        timeoutMs: Long = 4_000L
    ): List<TextNodeSegment> = extractTranslatableNodes(session, targetLang, timeoutMs)

    suspend fun applyTranslatedTextNodes(
        session: GeckoSession,
        translations: Map<Int, String>,
        timeoutMs: Long = 4_000L
    ): Int = applyTranslationsToSession(session, translations, null, timeoutMs)

    suspend fun restoreOriginalTextNodes(
        session: GeckoSession,
        timeoutMs: Long = 3_000L
    ): Int = restoreSessionOriginalText(session, timeoutMs)

    fun getRuntimeOrNull(): GeckoRuntime? = runtime

    fun syncRuntimeSettings(
        settings: BrowserSettings,
        activeProfile: DeviceProfile?
    ) {
        val rt = runtime ?: return
        syncRuntimeSettings(rt, settings, activeProfile)
    }

    @Synchronized
    private fun syncRuntimeSettings(
        rt: GeckoRuntime,
        settings: BrowserSettings,
        activeProfile: DeviceProfile?
    ) {
        val signature = buildRuntimeSignature(settings, activeProfile)
        if (signature == lastConfigSignature) return
        lastConfigSignature = signature

        runCatching {
            val rtSettings = rt.settings
            rtSettings.preferredColorScheme = resolveColorScheme(settings)
            rtSettings.javaScriptEnabled = settings.javaScriptEnabled || googleAuthCookieBypassActive
            rtSettings.fontSizeFactor = settings.textZoomPercent / 100f
            rtSettings.contentBlocking.setAntiTracking(
                if (settings.adBlockEnabled && !googleAuthCookieBypassActive) {
                    ContentBlocking.AntiTracking.STRICT
                } else {
                    ContentBlocking.AntiTracking.NONE
                }
            )
            rtSettings.contentBlocking.setSafeBrowsing(ContentBlocking.SafeBrowsing.DEFAULT)
            rtSettings.contentBlocking.setCookieBehavior(
                if (googleAuthCookieBypassActive) {
                    ContentBlocking.CookieBehavior.ACCEPT_ALL
                } else {
                    resolveCookieBehavior(settings)
                }
            )
            applyProfileTimezone(activeProfile)
            resolveProfileLocales(activeProfile)?.let { locales ->
                rtSettings.locales = locales
            }
        }
    }

    /**
     * Applies the active profile's timezone and locale list to the Gecko runtime environment.
     */
    fun applyProfileEnvironment(
        settings: BrowserSettings,
        profile: DeviceProfile
    ) {
        applyProfileTimezone(profile)
        runtime?.let { rt ->
            runCatching {
                resolveProfileLocales(profile)?.let { locales ->
                    rt.settings.locales = locales
                }
            }
            syncRuntimeSettings(rt, settings, profile)
        }
    }

    /**
     * Creates a new [GeckoSession] isolated to [profile]'s container via [GeckoSessionSettings.Builder.contextId],
     * with native desktop/mobile User-Agent mode, viewport mode, timezone/locale, and tracking protection.
     */
    fun createSession(
        profile: DeviceProfile,
        isDesktopMode: Boolean,
        isIncognito: Boolean,
        settings: BrowserSettings
    ): GeckoSession {
        applyProfileEnvironment(settings, profile)
        val effectiveDesktop = DeepMaskingScriptBuilder.isEffectiveDesktop(profile, isDesktopMode)
        val uaOverride = if (profile.layers.navigatorAndLocale || effectiveDesktop != profile.isDesktop) {
            DeepMaskingScriptBuilder.effectiveUserAgent(profile, effectiveDesktop)
        } else {
            null
        }

        val sessionSettingsBuilder = GeckoSessionSettings.Builder()
            .usePrivateMode(isIncognito)
            .userAgentMode(
                if (effectiveDesktop) {
                    GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
                } else {
                    GeckoSessionSettings.USER_AGENT_MODE_MOBILE
                }
            )
            .viewportMode(
                if (effectiveDesktop) {
                    GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
                } else {
                    GeckoSessionSettings.VIEWPORT_MODE_MOBILE
                }
            )
            .useTrackingProtection(settings.adBlockEnabled)
            .allowJavascript(settings.javaScriptEnabled)

        if (!isIncognito) {
            // Engine-level profile container isolation (cookies, cache, localStorage per profile)
            sessionSettingsBuilder.contextId(profile.id)
        }

        if (!uaOverride.isNullOrBlank()) {
            sessionSettingsBuilder.userAgentOverride(uaOverride)
        }

        return GeckoSession(sessionSettingsBuilder.build())
    }

    /**
     * Updates mutable per-session settings (desktop mode, UA override, tracking protection, JS)
     * without closing the session when staying in the same profile container.
     */
    fun updateMutableSessionSettings(
        session: GeckoSession,
        profile: DeviceProfile,
        isDesktopMode: Boolean,
        settings: BrowserSettings
    ) {
        val effectiveDesktop = DeepMaskingScriptBuilder.isEffectiveDesktop(profile, isDesktopMode)
        val uaOverride = if (profile.layers.navigatorAndLocale || effectiveDesktop != profile.isDesktop) {
            DeepMaskingScriptBuilder.effectiveUserAgent(profile, effectiveDesktop)
        } else {
            null
        }

        runCatching {
            session.settings.apply {
                userAgentMode = if (effectiveDesktop) {
                    GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
                } else {
                    GeckoSessionSettings.USER_AGENT_MODE_MOBILE
                }
                viewportMode = if (effectiveDesktop) {
                    GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
                } else {
                    GeckoSessionSettings.VIEWPORT_MODE_MOBILE
                }
                userAgentOverride = uaOverride
                useTrackingProtection = settings.adBlockEnabled
                allowJavascript = settings.javaScriptEnabled
            }
        }
    }

    /**
     * Dynamically toggles a clean Chrome User-Agent & relaxed tracking protection when navigating
     * to whitelisted Google Auth domains (accounts.google.com, googleusercontent.com), and restores
     * the active profile's normal settings when navigating away.
     */
    fun applySessionAuthPolicy(
        session: GeckoSession,
        url: String?,
        profile: DeviceProfile,
        isDesktopMode: Boolean,
        settings: BrowserSettings
    ): Boolean {
        val isAuth = isGoogleAuthUrl(url)
        if (!isAuth) {
            updateMutableSessionSettings(session, profile, isDesktopMode, settings)
            return false
        }
        val effectiveDesktop = DeepMaskingScriptBuilder.isEffectiveDesktop(profile, isDesktopMode)
        runCatching {
            session.settings.apply {
                userAgentMode = if (effectiveDesktop) {
                    GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
                } else {
                    GeckoSessionSettings.USER_AGENT_MODE_MOBILE
                }
                viewportMode = if (effectiveDesktop) {
                    GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
                } else {
                    GeckoSessionSettings.VIEWPORT_MODE_MOBILE
                }
                userAgentOverride = if (effectiveDesktop) {
                    CLEAN_CHROME_DESKTOP_UA
                } else {
                    CLEAN_CHROME_MOBILE_UA
                }
                useTrackingProtection = false
                allowJavascript = true
            }
        }
        return true
    }

    /**
     * Creates an unopened child [GeckoSession] for `window.open` / OAuth popups in the exact
     * same profile container ([GeckoSessionSettings.Builder.contextId]) so cookies and
     * `window.opener` stay intact. GeckoView opens the returned session automatically inside
     * `NavigationDelegate.onNewSession`.
     */
    fun createChildPopupSession(
        profile: DeviceProfile,
        isDesktopMode: Boolean,
        isIncognito: Boolean,
        settings: BrowserSettings,
        initialUrl: String?
    ): GeckoSession {
        val isAuth = isGoogleAuthUrl(initialUrl)
        val effectiveDesktop = DeepMaskingScriptBuilder.isEffectiveDesktop(profile, isDesktopMode)
        val uaOverride = if (isAuth) {
            if (effectiveDesktop) CLEAN_CHROME_DESKTOP_UA else CLEAN_CHROME_MOBILE_UA
        } else if (profile.layers.navigatorAndLocale || effectiveDesktop != profile.isDesktop) {
            DeepMaskingScriptBuilder.effectiveUserAgent(profile, effectiveDesktop)
        } else {
            null
        }

        val builder = GeckoSessionSettings.Builder()
            .usePrivateMode(isIncognito)
            .userAgentMode(
                if (effectiveDesktop) {
                    GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
                } else {
                    GeckoSessionSettings.USER_AGENT_MODE_MOBILE
                }
            )
            .viewportMode(
                if (effectiveDesktop) {
                    GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
                } else {
                    GeckoSessionSettings.VIEWPORT_MODE_MOBILE
                }
            )
            .useTrackingProtection(!isAuth && settings.adBlockEnabled)
            .allowJavascript(isAuth || settings.javaScriptEnabled)

        if (!isIncognito) {
            builder.contextId(profile.id)
        }
        if (!uaOverride.isNullOrBlank()) {
            builder.userAgentOverride(uaOverride)
        }
        return GeckoSession(builder.build())
    }

    fun clearAllBrowsingData() {
        runCatching {
            runtime?.storageController?.clearData(StorageController.ClearFlags.ALL)
        }
    }

    fun clearProfileContainerData(profileId: String) {
        if (profileId.isBlank()) return
        runCatching {
            runtime?.storageController?.clearDataForSessionContext(profileId)
        }
    }

    fun clearCachesOnly() {
        runCatching {
            runtime?.storageController?.clearData(StorageController.ClearFlags.ALL_CACHES)
        }
    }

    fun updatePrivacyConfigForNextLaunch(
        context: Context,
        activeProfile: DeviceProfile?,
        defaultWebRtcProtection: Boolean
    ) {
        writePrivacyConfigFile(
            appContext = context.applicationContext,
            resistFingerprinting = shouldEnableResistFingerprinting(activeProfile),
            webRtcProtection = activeProfile?.layers?.webRtcProtection ?: defaultWebRtcProtection
        )
    }

    private fun shouldEnableResistFingerprinting(profile: DeviceProfile?): Boolean {
        if (profile == null) return false
        return profile.layers.canvasNoise && profile.layers.webGl && profile.layers.timezone
    }

    private fun resolveColorScheme(settings: BrowserSettings): Int = when {
        settings.forceDarkWebPages -> GeckoRuntimeSettings.COLOR_SCHEME_DARK
        settings.themeMode == AppThemeMode.LIGHT -> GeckoRuntimeSettings.COLOR_SCHEME_LIGHT
        settings.themeMode == AppThemeMode.SYSTEM -> GeckoRuntimeSettings.COLOR_SCHEME_SYSTEM
        else -> GeckoRuntimeSettings.COLOR_SCHEME_DARK
    }

    private fun resolveCookieBehavior(settings: BrowserSettings): Int =
        if (settings.blockThirdPartyCookies) {
            ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS
        } else {
            ContentBlocking.CookieBehavior.ACCEPT_ALL
        }

    private fun resolveProfileLocales(profile: DeviceProfile?): Array<String>? {
        val locale = profile?.locale ?: return null
        val list = locale.languages.filter { it.isNotBlank() }.ifEmpty {
            listOfNotNull(locale.language.takeIf { it.isNotBlank() })
        }
        return if (list.isEmpty()) null else list.toTypedArray()
    }

    private fun applyProfileTimezone(profile: DeviceProfile?) {
        val tzId = profile?.locale?.timezone?.trim().orEmpty()
        if (tzId.isBlank()) return
        runCatching {
            Os.setenv("TZ", tzId, true)
        }
        runCatching {
            TimeZone.setDefault(TimeZone.getTimeZone(tzId))
        }
    }

    private fun buildRuntimeSignature(
        settings: BrowserSettings,
        activeProfile: DeviceProfile?
    ): String = listOf(
        resolveColorScheme(settings),
        settings.adBlockEnabled,
        settings.blockThirdPartyCookies,
        settings.javaScriptEnabled,
        settings.textZoomPercent,
        googleAuthCookieBypassActive,
        activeProfile?.locale?.language.orEmpty(),
        activeProfile?.locale?.languages?.joinToString(",").orEmpty(),
        activeProfile?.locale?.timezone.orEmpty()
    ).joinToString("|")

    private fun writePrivacyConfigFile(
        appContext: Context,
        resistFingerprinting: Boolean,
        webRtcProtection: Boolean
    ): File? = runCatching {
        val file = File(appContext.filesDir, CONFIG_FILE_NAME)
        val yaml = buildString {
            appendLine("prefs:")
            appendLine("  privacy.resistFingerprinting: $resistFingerprinting")
            appendLine("  privacy.trackingprotection.enabled: true")
            appendLine("  media.peerconnection.ice.default_address_only: $webRtcProtection")
            appendLine("  media.peerconnection.ice.no_host: $webRtcProtection")
            appendLine("  dom.webdriver.enabled: false")
        }
        file.writeText(yaml)
        file
    }.getOrNull()
}

package com.example.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CompletableDeferred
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
import java.util.UUID
import java.util.WeakHashMap
import java.util.concurrent.ConcurrentHashMap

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
    private val pendingTranslateNodes = ConcurrentHashMap<String, CompletableDeferred<String>>()
    private val pendingTranslateApply = ConcurrentHashMap<String, CompletableDeferred<Int>>()
    private val pendingTranslateRestore = ConcurrentHashMap<String, CompletableDeferred<Int>>()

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
        activeProfile?.locale?.language?.takeIf { it.isNotBlank() }?.let { lang ->
            runtimeSettingsBuilder.locales(arrayOf(lang))
        }

        val created = GeckoRuntime.create(appContext, runtimeSettingsBuilder.build())
        registerExtensionDelegates(created)
        activityDelegate?.let { delegate ->
            runCatching { created.activityDelegate = delegate }
        }
        runtime = created
        lastConfigSignature = buildRuntimeSignature(settings, activeProfile)
        installBuiltInTextExtractor(created)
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
        runCatching {
            rt.webExtensionController
                .ensureBuiltIn(EXTRACTOR_EXTENSION_URI, EXTRACTOR_EXTENSION_ID)
                .accept(
                    { ext ->
                        if (ext != null) {
                            extractorExtension = ext
                            val snapshot = synchronized(attachedSessions) { attachedSessions.toList() }
                            snapshot.forEach { session ->
                                bindMessageDelegateToSession(session, ext)
                            }
                        }
                    },
                    { _ -> /* Fallback HTTP fetcher remains available */ }
                )
        }
    }

    fun attachTextExtractor(session: GeckoSession) {
        attachedSessions.add(session)
        extractorExtension?.let { ext ->
            bindMessageDelegateToSession(session, ext)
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

                                    "translate_nodes_result" -> {
                                        val reqId = json.optString("requestId", "")
                                        val segmentsJson = json.optString("segmentsJson", "[]")
                                        pendingTranslateNodes.remove(reqId)?.complete(segmentsJson)
                                    }

                                    "translate_apply_result" -> {
                                        val reqId = json.optString("requestId", "")
                                        val appliedCount = json.optInt("appliedCount", 0)
                                        pendingTranslateApply.remove(reqId)?.complete(appliedCount)
                                    }

                                    "translate_restore_result" -> {
                                        val reqId = json.optString("requestId", "")
                                        val restoredCount = json.optInt("restoredCount", 0)
                                        pendingTranslateRestore.remove(reqId)?.complete(restoredCount)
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

    /**
     * Walks visible DOM Text nodes in [session] via `document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT)`,
     * caches their original text inside the page, and returns the segments for batch translation.
     */
    suspend fun collectTranslatableTextNodes(
        session: GeckoSession,
        timeoutMs: Long = 3_000L
    ): List<TextNodeSegment> {
        val port = sessionPorts[session] ?: return emptyList()
        val reqId = UUID.randomUUID().toString()
        val deferred = CompletableDeferred<String>()
        pendingTranslateNodes[reqId] = deferred
        return try {
            val payload = JSONObject().apply {
                put("type", "translate_collect")
                put("requestId", reqId)
            }
            runCatching { port.postMessage(payload) }.onFailure {
                pendingTranslateNodes.remove(reqId)
                return emptyList()
            }
            val rawJson = withTimeoutOrNull(timeoutMs) { deferred.await() }.orEmpty()
            PageTranslatorEngine.parseExtractedSegments(rawJson)
        } finally {
            pendingTranslateNodes.remove(reqId)
        }
    }

    /**
     * Replaces cached DOM Text nodes in [session] with translated Russian strings in-place without
     * mutating HTML tags or reloading the page.
     */
    suspend fun applyTranslatedTextNodes(
        session: GeckoSession,
        translations: Map<Int, String>,
        timeoutMs: Long = 3_000L
    ): Int {
        if (translations.isEmpty()) return 0
        val port = sessionPorts[session] ?: return 0
        val reqId = UUID.randomUUID().toString()
        val deferred = CompletableDeferred<Int>()
        pendingTranslateApply[reqId] = deferred
        return try {
            val mapJson = JSONObject().apply {
                translations.forEach { (idx, translated) ->
                    put(idx.toString(), translated)
                }
            }.toString()
            val payload = JSONObject().apply {
                put("type", "translate_apply")
                put("requestId", reqId)
                put("translationsJson", mapJson)
            }
            runCatching { port.postMessage(payload) }.onFailure {
                pendingTranslateApply.remove(reqId)
                return 0
            }
            withTimeoutOrNull(timeoutMs) { deferred.await() } ?: 0
        } finally {
            pendingTranslateApply.remove(reqId)
        }
    }

    /**
     * Restores all previously translated DOM Text nodes in [session] from the in-page cache
     * without reloading the page.
     */
    suspend fun restoreOriginalTextNodes(
        session: GeckoSession,
        timeoutMs: Long = 2_500L
    ): Int {
        val port = sessionPorts[session] ?: return 0
        val reqId = UUID.randomUUID().toString()
        val deferred = CompletableDeferred<Int>()
        pendingTranslateRestore[reqId] = deferred
        return try {
            val payload = JSONObject().apply {
                put("type", "translate_restore")
                put("requestId", reqId)
            }
            runCatching { port.postMessage(payload) }.onFailure {
                pendingTranslateRestore.remove(reqId)
                return 0
            }
            withTimeoutOrNull(timeoutMs) { deferred.await() } ?: 0
        } finally {
            pendingTranslateRestore.remove(reqId)
        }
    }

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
            activeProfile?.locale?.language?.takeIf { it.isNotBlank() }?.let { lang ->
                rtSettings.locales = arrayOf(lang)
            }
        }
    }

    /**
     * Creates a new [GeckoSession] isolated to [profile]'s container via [GeckoSessionSettings.Builder.contextId],
     * with native desktop/mobile User-Agent mode, viewport mode, and tracking protection.
     */
    fun createSession(
        profile: DeviceProfile,
        isDesktopMode: Boolean,
        isIncognito: Boolean,
        settings: BrowserSettings
    ): GeckoSession {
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
        activeProfile?.locale?.language.orEmpty()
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

package com.example.ui.screens

import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.view.ViewGroup
import android.webkit.URLUtil
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.MainActivity
import com.example.R
import com.example.data.BookmarkItem
import com.example.data.BrowserSettings
import com.example.data.DeepMaskingScriptBuilder
import com.example.data.DeviceProfile
import com.example.data.GeckoEngineManager
import com.example.data.GeckoExtensionManager
import com.example.data.GeminiApiClient
import com.example.data.GeminiResult
import com.example.data.PageTranslatorEngine
import com.example.data.TempAccountRecord
import com.example.data.TextNodeSegment
import com.example.ui.theme.isCloakDarkTheme
import com.example.viewmodel.CloakUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.WebResponse
import java.util.concurrent.atomic.AtomicBoolean

private class TabGeckoHolder(
    val session: GeckoSession,
    val profileId: String,
    val isIncognito: Boolean,
    val closed: AtomicBoolean = AtomicBoolean(false),
    var currentUrl: String = "",
    var currentTitle: String = "",
    var canGoBack: Boolean = false,
    var canGoForward: Boolean = false,
    var isLoading: Boolean = false,
    var progress: Int = 0,
    var lastLoadedUrl: String = "",
    var lastLoadedReloadNonce: Long = -1L,
    var lastAppliedSettingsSignature: String = "",
    var isGoogleAuth: Boolean = false
)

private tailrec fun Context.findMainActivity(): MainActivity? = when (this) {
    is MainActivity -> this
    is ContextWrapper -> baseContext.findMainActivity()
    else -> null
}

private val BLOCKED_EXTERNAL_SCHEMES = setOf(
    "vbscript", "file", "content"
)

private fun isHttpOrHttps(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val scheme = runCatching { Uri.parse(url).scheme?.lowercase() }.getOrNull()
    return scheme == "http" || scheme == "https"
}

private fun isInternalNonHttpScheme(scheme: String): Boolean =
    scheme == "about" ||
        scheme == "data" ||
        scheme == "blob" ||
        scheme == "javascript" ||
        scheme == "moz-extension"

@Composable
fun BrowserScreen(
    state: CloakUiState,
    onNavigateInput: (String) -> Unit,
    onOpenNewTabWithUrl: (String) -> Unit,
    onNewTab: () -> Unit,
    onNewIncognitoTab: () -> Unit,
    onSwitchAdjacentTab: (Int) -> Unit,
    onOpenStartPage: () -> Unit,
    onReload: () -> Unit,
    onDesktopModeToggle: (Boolean) -> Unit,
    onToggleBookmark: () -> Unit,
    onAddBookmark: (String, String) -> Boolean,
    onUpdateBookmark: (String, String, String) -> Boolean,
    onRemoveBookmark: (String) -> Unit,
    onOpenTabsSheet: () -> Unit,
    onOpenHistorySheet: () -> Unit,
    onOpenProfileSheet: () -> Unit,
    onOpenProfilesTab: () -> Unit,
    onOpenExtensions: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onInstallXpiUrl: (String) -> Unit = {},
    onLockApp: () -> Unit,
    onFullscreenChanged: (Boolean) -> Unit,
    onTabNavigationUpdate: (String, String?, String?, Boolean, Int, Boolean, Boolean) -> Unit,
    onRecordHistory: (String, String?, String?) -> Unit,
    onDocumentStartSupported: (Boolean) -> Unit,
    onBlockedUrl: () -> Unit,
    onShowMessage: (String) -> Unit,
    onCreateTempAccount: () -> Unit = {},
    onShowTempAccountPanel: (Boolean) -> Unit = {},
    onRefreshTempInbox: (Boolean) -> Unit = {},
    onBindTempAccountDomain: (String?) -> Unit = {},
    onOpenUrlInNewContainer: (String) -> Unit = {},
    onExternalActivityLaunch: () -> Unit = {},
    onAddressBarFocusChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val coroutineScope = rememberCoroutineScope()
    val surfaceBgArgb = MaterialTheme.colorScheme.background.toArgb()
    val isDarkTheme = isCloakDarkTheme(state.settings.themeMode)
    val activeProfile = state.activeProfile
    val activeTab = state.activeTab

    val downloadFailedMsg = stringResource(R.string.browser_download_failed)
    val externalNoAppMsg = stringResource(R.string.browser_external_no_app)
    val shareChooserTitle = stringResource(R.string.browser_share_chooser)
    val linkCopiedMsg = stringResource(R.string.browser_link_copied)
    val readerEnabledMsg = stringResource(R.string.browser_reader_mode_enabled)
    val readerFailedMsg = stringResource(R.string.browser_reader_failed)
    val translateInProgressMsg = stringResource(R.string.browser_translate_in_progress)
    val translateDoneMsg = stringResource(R.string.browser_translate_done)
    val translateRestoredMsg = stringResource(R.string.browser_translate_restored)
    val translateFailedMsg = stringResource(R.string.browser_translate_failed)
    val translateEmptyMsg = stringResource(R.string.browser_translate_empty)
    val incognitoWipedMsg = stringResource(R.string.browser_incognito_wiped)
    val tempEmailCopiedMsg = stringResource(R.string.temp_account_email_copied)
    val tempPasswordCopiedMsg = stringResource(R.string.temp_account_password_copied)
    val tempAutofillNoneMsg = stringResource(R.string.temp_account_autofill_none)
    val tempAutofillStartPageMsg = stringResource(R.string.temp_account_autofill_start_page)
    val activeTempAccount = state.activeTempAccount

    var showAddBookmarkDialog by remember { mutableStateOf(false) }
    var editingBookmark by remember { mutableStateOf<BookmarkItem?>(null) }
    var contextMenuTarget by remember { mutableStateOf<WebContextTarget?>(null) }
    var showAiSheet by remember { mutableStateOf(false) }
    var pendingPrompt by remember { mutableStateOf<PendingGeckoPrompt?>(null) }
    var activePopup by remember { mutableStateOf<PopupGeckoHolder?>(null) }

    // Page translation overlay state (non-destructive: never overwrites GeckoView DOM)
    val translatedTabs = remember { mutableStateMapOf<String, Boolean>() }
    val translationCache = remember { mutableStateMapOf<String, PageTranslationOverlayState>() }
    var translationOverlay by remember { mutableStateOf<PageTranslationOverlayState?>(null) }
    var translatingTabId by remember { mutableStateOf<String?>(null) }
    val copiedTranslationMsg = stringResource(R.string.ai_sheet_copied)

    // Fullscreen video state reported by GeckoSession.ContentDelegate.onFullScreen
    var isFullscreenContent by remember { mutableStateOf(false) }

    // Find in Page state via GeckoSession.finder
    var isFindInPageOpen by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var findActiveOrdinal by remember { mutableIntStateOf(0) }
    var findTotalMatches by remember { mutableIntStateOf(0) }

    // Address bar state
    var isAddressBarFocused by remember { mutableStateOf(false) }
    var addressFieldValue by remember { mutableStateOf(TextFieldValue(activeTab.url)) }

    val density = LocalDensity.current
    var topBarHeightPx by remember { mutableIntStateOf(0) }
    var bottomBarHeightPx by remember { mutableIntStateOf(0) }

    LaunchedEffect(isAddressBarFocused) {
        onAddressBarFocusChanged(isAddressBarFocused)
    }

    // Stable updated references for GeckoSession delegate callbacks
    val currentProfile by rememberUpdatedState(activeProfile)
    val currentSettings by rememberUpdatedState(state.settings)
    val currentActiveTabId by rememberUpdatedState(activeTab.id)
    val currentNavCallback by rememberUpdatedState(onTabNavigationUpdate)
    val currentHistoryCallback by rememberUpdatedState(onRecordHistory)
    val currentNewTabCallback by rememberUpdatedState(onOpenNewTabWithUrl)
    val currentBlockedCallback by rememberUpdatedState(onBlockedUrl)
    val currentShowMessageCallback by rememberUpdatedState(onShowMessage)
    val currentInstallXpiCallback by rememberUpdatedState(onInstallXpiUrl)
    val currentFullscreenCallback by rememberUpdatedState(onFullscreenChanged)
    val currentExternalLaunchCallback by rememberUpdatedState(onExternalActivityLaunch)

    // Pool of live GeckoSessions keyed by tabId
    val sessionPool = remember { mutableStateMapOf<String, TabGeckoHolder>() }
    val crashedTabs = remember { mutableStateMapOf<String, Boolean>() }
    var poolRevision by remember { mutableIntStateOf(0) }
    var attachedGeckoView by remember { mutableStateOf<GeckoView?>(null) }
    var lastAppliedWipeNonce by remember { mutableStateOf(state.sessionWipeNonce) }
    var lastAppliedIncognitoCleanupNonce by remember { mutableStateOf(state.incognitoCleanupNonce) }

    // GeckoRuntime is created lazily on first web session open to keep cold Start Page launch fast
    // and avoid unnecessary native Gecko library loading while on the Start Page.
    LaunchedEffect(Unit) {
        onDocumentStartSupported(true)
    }

    LaunchedEffect(state.settings, activeProfile) {
        GeckoEngineManager.syncRuntimeSettings(state.settings, activeProfile)
    }

    // Auto-poll Mail.tm inbox every 5 seconds while a temporary account is active
    LaunchedEffect(activeTempAccount?.id) {
        val activeId = activeTempAccount?.id ?: return@LaunchedEffect
        onRefreshTempInbox(true)
        while (isActive && activeId == activeTempAccount.id) {
            delay(5_000L)
            onRefreshTempInbox(true)
        }
    }

    fun emitTabNavState(tabId: String, holder: TabGeckoHolder) {
        currentNavCallback(
            tabId,
            holder.currentUrl.takeIf { it.isNotBlank() },
            holder.currentTitle.takeIf { it.isNotBlank() },
            holder.isLoading,
            holder.progress,
            holder.canGoBack,
            holder.canGoForward
        )
    }

    fun recalculateGoogleAuthCookieBypass() {
        val anyTabInAuth = sessionPool.values.any { !it.closed.get() && it.isGoogleAuth }
        val popupInAuth = activePopup?.let { !it.closed.get() && it.isGoogleAuth } == true
        GeckoEngineManager.setGoogleAuthCookieBypass(
            active = anyTabInAuth || popupInAuth,
            settings = currentSettings,
            activeProfile = currentProfile
        )
    }

    fun closePopup(popup: PopupGeckoHolder?) {
        if (popup == null) return
        if (popup.closed.compareAndSet(false, true)) {
            runCatching {
                popup.attachedView?.let { view ->
                    if (view.session === popup.session) {
                        view.releaseSession()
                    }
                }
                popup.attachedView = null
                popup.session.navigationDelegate = null
                popup.session.progressDelegate = null
                popup.session.contentDelegate = null
                popup.session.promptDelegate = null
                if (popup.session.isOpen) {
                    popup.session.close()
                }
            }
        }
        if (activePopup?.id == popup.id) {
            activePopup = null
        }
        recalculateGoogleAuthCookieBypass()
    }

    fun closeHolder(holder: TabGeckoHolder?) {
        if (holder == null) return
        if (holder.closed.compareAndSet(false, true)) {
            runCatching {
                GeckoEngineManager.detachTextExtractor(holder.session)
                val view = attachedGeckoView
                if (view != null && view.session === holder.session) {
                    view.releaseSession()
                }
                holder.session.navigationDelegate = null
                holder.session.progressDelegate = null
                holder.session.contentDelegate = null
                holder.session.promptDelegate = null
                holder.session.historyDelegate = null
                if (holder.session.isOpen) {
                    holder.session.close()
                }
            }
        }
        recalculateGoogleAuthCookieBypass()
    }

    fun closeFindInPage() {
        isFindInPageOpen = false
        findQuery = ""
        findActiveOrdinal = 0
        findTotalMatches = 0
        sessionPool[activeTab.id]?.takeIf { !it.closed.get() }?.let { holder ->
            runCatching { holder.session.finder.clear() }
        }
    }

    fun runFindInPage(query: String, flags: Int = 0) {
        val holder = sessionPool[activeTab.id]?.takeIf { !it.closed.get() } ?: return
        if (query.isEmpty()) {
            findActiveOrdinal = 0
            findTotalMatches = 0
            runCatching { holder.session.finder.clear() }
            return
        }
        runCatching {
            holder.session.finder.find(query, flags).accept(
                { result ->
                    if (result != null) {
                        findTotalMatches = result.total
                        findActiveOrdinal = if (result.total > 0) {
                            (result.current - 1).coerceAtLeast(0)
                        } else {
                            0
                        }
                    }
                },
                { _ ->
                    findTotalMatches = 0
                    findActiveOrdinal = 0
                }
            )
        }
    }

    fun enqueueSystemDownload(
        url: String,
        userAgent: String?,
        contentDisposition: String?,
        mimeType: String?,
        cookies: String? = null,
        referer: String? = null
    ) {
        val parsedUri = runCatching { Uri.parse(url) }.getOrNull()
        val scheme = parsedUri?.scheme?.lowercase()
        if (parsedUri == null || (scheme != "http" && scheme != "https")) {
            currentBlockedCallback()
            return
        }

        val guessed = URLUtil.guessFileName(url, contentDisposition, mimeType)
        val safeFileName = guessed
            .replace('/', '_')
            .replace('\\', '_')
            .replace("\r", "")
            .replace("\n", "")
            .trimStart('.')
            .ifBlank { "download.bin" }

        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
        if (dm == null) {
            currentShowMessageCallback(downloadFailedMsg)
            return
        }

        val cleanUa = userAgent?.replace("\r", "")?.replace("\n", "")?.trim()
        val cleanCookies = cookies?.replace("\r", "")?.replace("\n", "")?.trim()
        val cleanReferer = referer?.takeIf { isHttpOrHttps(it) }
            ?.replace("\r", "")
            ?.replace("\n", "")
            ?.trim()

        val enqueued = runCatching {
            val req = DownloadManager.Request(parsedUri).apply {
                if (!mimeType.isNullOrBlank()) {
                    setMimeType(mimeType.substringBefore(';').trim())
                }
                if (!cleanUa.isNullOrBlank()) {
                    addRequestHeader("User-Agent", cleanUa)
                }
                if (!cleanCookies.isNullOrBlank()) {
                    addRequestHeader("Cookie", cleanCookies)
                }
                if (!cleanReferer.isNullOrBlank()) {
                    addRequestHeader("Referer", cleanReferer)
                }
                setTitle(safeFileName)
                setDescription(parsedUri.host ?: url)
                setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                )
                try {
                    setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, safeFileName)
                } catch (_: Throwable) {
                    setDestinationInExternalFilesDir(
                        context,
                        Environment.DIRECTORY_DOWNLOADS,
                        safeFileName
                    )
                }
            }
            dm.enqueue(req)
        }.isSuccess

        if (enqueued) {
            currentShowMessageCallback(
                context.getString(R.string.browser_download_started, safeFileName)
            )
        } else {
            currentShowMessageCallback(downloadFailedMsg)
        }
    }

    fun startAuthenticatedDownload(
        session: GeckoSession?,
        url: String,
        contentDisposition: String?,
        mimeType: String?,
        referer: String?,
        headerCookie: String? = null
    ) {
        if (!isHttpOrHttps(url)) {
            currentBlockedCallback()
            return
        }
        val ua = currentProfile?.let { p ->
            DeepMaskingScriptBuilder.effectiveUserAgent(p, currentSettings.desktopMode)
        }
        coroutineScope.launch {
            val resolvedCookies = headerCookie?.takeIf { it.isNotBlank() }
                ?: session?.let {
                    GeckoEngineManager.extractSameOriginCookies(
                        session = it,
                        targetUrl = url,
                        timeoutMs = 1_500L
                    )
                }
                ?: runCatching {
                    android.webkit.CookieManager.getInstance().getCookie(url)
                }.getOrNull()

            enqueueSystemDownload(
                url = url,
                userAgent = ua,
                contentDisposition = contentDisposition,
                mimeType = mimeType,
                cookies = resolvedCookies,
                referer = referer
            )
        }
    }

    fun handleExternalUri(session: GeckoSession?, rawUri: String): Boolean {
        val uri = runCatching { Uri.parse(rawUri) }.getOrNull() ?: return true
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme.isEmpty() || scheme in BLOCKED_EXTERNAL_SCHEMES) {
            currentBlockedCallback()
            return true
        }
        if (scheme == "http" || scheme == "https" || isInternalNonHttpScheme(scheme)) {
            return false
        }

        val parsedIntent = runCatching {
            Intent.parseUri(rawUri, Intent.URI_INTENT_SCHEME)
        }.getOrNull()
        if (parsedIntent == null) {
            currentBlockedCallback()
            return true
        }

        // Prevent explicit component/selector hijacking while preserving target package
        // (including com.google.android.gms for Passkeys/FIDO2 and native bank/messenger apps).
        parsedIntent.component = null
        parsedIntent.selector = null
        if (parsedIntent.`package` != "com.google.android.gms") {
            parsedIntent.addCategory(Intent.CATEGORY_BROWSABLE)
        }
        parsedIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        try {
            currentExternalLaunchCallback()
            context.startActivity(parsedIntent)
        } catch (_: ActivityNotFoundException) {
            val fallback = parsedIntent.getStringExtra("browser_fallback_url")
            val fallbackUri = fallback?.let { runCatching { Uri.parse(it) }.getOrNull() }
            val fallbackScheme = fallbackUri?.scheme?.lowercase()
            if ((fallbackScheme == "http" || fallbackScheme == "https") && !fallbackUri.host.isNullOrBlank()) {
                session?.loadUri(fallback)
            } else {
                currentShowMessageCallback(externalNoAppMsg)
            }
        } catch (_: Throwable) {
            currentShowMessageCallback(externalNoAppMsg)
        }
        // Always DENY external schemes so GeckoView never renders a protocol error screen.
        return true
    }

    fun handleLoadRequest(
        session: GeckoSession,
        request: GeckoSession.NavigationDelegate.LoadRequest,
        isPopup: Boolean,
        wasGoogleAuth: Boolean,
        onAuthFlagChanged: (Boolean) -> Unit
    ): GeckoResult<AllowOrDeny> {
        val rawUri = request.uri
        val parsedUri = runCatching { Uri.parse(rawUri) }.getOrNull()
        val scheme = parsedUri?.scheme?.lowercase().orEmpty()

        if (scheme.isEmpty() || scheme in BLOCKED_EXTERNAL_SCHEMES) {
            currentBlockedCallback()
            return GeckoResult.fromValue(AllowOrDeny.DENY)
        }

        if (isInternalNonHttpScheme(scheme)) {
            return GeckoResult.fromValue(AllowOrDeny.ALLOW)
        }

        if (scheme == "http" || scheme == "https") {
            if (GeckoExtensionManager.isXpiDownloadUrl(rawUri)) {
                currentInstallXpiCallback(rawUri)
                return GeckoResult.fromValue(AllowOrDeny.DENY)
            }
            if (parsedUri?.host.equals("cloakweb.local", ignoreCase = true)) {
                currentProfile?.let { profile ->
                    val html = DeepMaskingScriptBuilder.buildSelfCheckHtml(
                        profile = profile,
                        desktopMode = currentSettings.desktopMode,
                        blockGeolocation = currentSettings.blockGeolocation
                    )
                    runCatching {
                        session.load(
                            GeckoSession.Loader().data(html.toByteArray(Charsets.UTF_8), "text/html")
                        )
                    }
                }
                return GeckoResult.fromValue(AllowOrDeny.DENY)
            }
            val isGoogleAuth = GeckoEngineManager.isGoogleAuthUrl(rawUri)
            if (isGoogleAuth != wasGoogleAuth) {
                currentProfile?.let { profile ->
                    GeckoEngineManager.applySessionAuthPolicy(
                        session = session,
                        url = rawUri,
                        profile = profile,
                        isDesktopMode = currentSettings.desktopMode,
                        settings = currentSettings
                    )
                }
                onAuthFlagChanged(isGoogleAuth)
                recalculateGoogleAuthCookieBypass()
            }

            // App Links (YouTube, Telegram, banks, marketplaces): hand off to dedicated native apps
            // when enabled, not an internal redirect, and not a Google Auth domain.
            if (
                scheme == "https" &&
                !isPopup &&
                currentSettings.openLinksInApps &&
                !request.isRedirect &&
                !isGoogleAuth &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
            ) {
                val appLinkIntent = Intent(Intent.ACTION_VIEW, parsedUri).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_REQUIRE_NON_BROWSER
                    )
                }
                try {
                    currentExternalLaunchCallback()
                    context.startActivity(appLinkIntent)
                    return GeckoResult.fromValue(AllowOrDeny.DENY)
                } catch (_: ActivityNotFoundException) {
                    return GeckoResult.fromValue(AllowOrDeny.ALLOW)
                } catch (_: Throwable) {
                    return GeckoResult.fromValue(AllowOrDeny.ALLOW)
                }
            }

            return GeckoResult.fromValue(AllowOrDeny.ALLOW)
        }

        // Non-standard schemes & intent:// links
        handleExternalUri(session, rawUri)
        return GeckoResult.fromValue(AllowOrDeny.DENY)
    }

    fun createSharedPromptDelegate(): GeckoSession.PromptDelegate =
        object : GeckoSession.PromptDelegate {
            override fun onAlertPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.AlertPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                pendingPrompt = PendingGeckoPrompt.Alert(prompt, result)
                return result
            }

            override fun onButtonPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.ButtonPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                pendingPrompt = PendingGeckoPrompt.Confirm(prompt, result)
                return result
            }

            override fun onTextPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.TextPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                pendingPrompt = PendingGeckoPrompt.TextInput(prompt, result)
                return result
            }

            override fun onAuthPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.AuthPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                pendingPrompt = PendingGeckoPrompt.Auth(prompt, result)
                return result
            }

            override fun onChoicePrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.ChoicePrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                pendingPrompt = PendingGeckoPrompt.Choice(prompt, result)
                return result
            }

            override fun onPopupPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.PopupPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val target = prompt.targetUri
                if (target.isNullOrBlank() || target == "about:blank" || GeckoEngineManager.isGoogleAuthUrl(target)) {
                    return GeckoResult.fromValue(prompt.confirm(AllowOrDeny.ALLOW))
                }
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                pendingPrompt = PendingGeckoPrompt.Popup(prompt, result)
                return result
            }

            override fun onBeforeUnloadPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.BeforeUnloadPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                pendingPrompt = PendingGeckoPrompt.BeforeUnload(prompt, result)
                return result
            }

            override fun onFilePrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.FilePrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                val activity = (context as? MainActivity) ?: context.findMainActivity()
                if (activity == null) {
                    result.complete(prompt.dismiss())
                    return result
                }
                val allowMultiple = prompt.type == GeckoSession.PromptDelegate.FilePrompt.Type.MULTIPLE
                currentExternalLaunchCallback()
                activity.openWebFileChooser(
                    acceptTypes = prompt.mimeTypes,
                    allowMultiple = allowMultiple
                ) { uris ->
                    if (uris.isNullOrEmpty()) {
                        result.complete(prompt.dismiss())
                    } else if (allowMultiple) {
                        result.complete(prompt.confirm(context, uris))
                    } else {
                        result.complete(prompt.confirm(context, uris.first()))
                    }
                }
                return result
            }
        }

    fun openChildPopupSession(
        parentSession: GeckoSession,
        uri: String,
        isIncognito: Boolean
    ): GeckoResult<GeckoSession> {
        val scheme = runCatching { Uri.parse(uri).scheme?.lowercase().orEmpty() }.getOrDefault("")
        if (uri.isNotBlank() && uri != "about:blank" && scheme.isNotEmpty() &&
            scheme != "http" && scheme != "https" && !isInternalNonHttpScheme(scheme)
        ) {
            handleExternalUri(parentSession, uri)
            return GeckoResult.fromValue(null)
        }

        val profile = currentProfile ?: return GeckoResult.fromValue(null)
        val initialIsGoogleAuth = GeckoEngineManager.isGoogleAuthUrl(uri)

        // Ensure runtime exists before GeckoView opens the returned child session
        GeckoEngineManager.getOrCreateRuntime(
            context = context.applicationContext,
            settings = currentSettings,
            activeProfile = profile
        )

        // Replace any previously lingering popup cleanly
        activePopup?.let { closePopup(it) }

        val childSession = GeckoEngineManager.createChildPopupSession(
            profile = profile,
            isDesktopMode = currentSettings.desktopMode,
            isIncognito = isIncognito,
            settings = currentSettings,
            initialUrl = uri
        )

        val popupHolder = PopupGeckoHolder(
            session = childSession,
            profileId = profile.id,
            isIncognito = isIncognito,
            initialUrl = uri,
            initialIsGoogleAuth = initialIsGoogleAuth
        )

        childSession.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLocationChange(
                session: GeckoSession,
                url: String?,
                perms: List<GeckoSession.PermissionDelegate.ContentPermission>,
                hasUserGesture: Boolean
            ) {
                if (popupHolder.closed.get()) return
                if (!url.isNullOrBlank() && url != "about:blank" && !url.startsWith("data:")) {
                    popupHolder.currentUrl = url
                }
            }

            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                if (popupHolder.closed.get()) return
                popupHolder.canGoBack = canGoBack
            }

            override fun onLoadRequest(
                session: GeckoSession,
                request: GeckoSession.NavigationDelegate.LoadRequest
            ): GeckoResult<AllowOrDeny> = handleLoadRequest(
                session = session,
                request = request,
                isPopup = true,
                wasGoogleAuth = popupHolder.isGoogleAuth,
                onAuthFlagChanged = { isAuth -> popupHolder.isGoogleAuth = isAuth }
            )

            override fun onNewSession(
                session: GeckoSession,
                nestedUri: String
            ): GeckoResult<GeckoSession> {
                if (isHttpOrHttps(nestedUri)) {
                    session.loadUri(nestedUri)
                } else if (nestedUri.isNotBlank() && nestedUri != "about:blank") {
                    handleExternalUri(session, nestedUri)
                }
                return GeckoResult.fromValue(null)
            }
        }

        childSession.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                if (popupHolder.closed.get()) return
                if (url.isNotBlank() && url != "about:blank" && !url.startsWith("data:")) {
                    popupHolder.currentUrl = url
                }
                popupHolder.isLoading = true
                popupHolder.progress = 15
            }

            override fun onProgressChange(session: GeckoSession, progress: Int) {
                if (popupHolder.closed.get()) return
                popupHolder.progress = progress.coerceIn(0, 100)
                popupHolder.isLoading = progress < 100
            }

            override fun onPageStop(session: GeckoSession, success: Boolean) {
                if (popupHolder.closed.get()) return
                popupHolder.isLoading = false
                popupHolder.progress = 100
            }
        }

        childSession.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onTitleChange(session: GeckoSession, title: String?) {
                if (popupHolder.closed.get()) return
                if (!title.isNullOrBlank()) {
                    popupHolder.currentTitle = title
                }
            }

            override fun onCloseRequest(session: GeckoSession) {
                closePopup(popupHolder)
            }

            override fun onCrash(session: GeckoSession) {
                closePopup(popupHolder)
            }

            override fun onKill(session: GeckoSession) {
                closePopup(popupHolder)
            }
        }

        childSession.promptDelegate = createSharedPromptDelegate()

        activePopup = popupHolder
        recalculateGoogleAuthCookieBypass()
        // Return unopened childSession so GeckoView opens it with window.opener preserved
        return GeckoResult.fromValue(childSession)
    }

    fun shareUrl(url: String, title: String = "") {
        if (!isHttpOrHttps(url)) return
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            if (title.isNotBlank()) {
                putExtra(Intent.EXTRA_SUBJECT, title)
            }
            putExtra(Intent.EXTRA_TEXT, url)
        }
        runCatching {
            currentExternalLaunchCallback()
            context.startActivity(Intent.createChooser(shareIntent, shareChooserTitle))
        }
    }

    fun buildSessionSignature(profile: DeviceProfile, settings: BrowserSettings): String {
        val effectiveDesktop = DeepMaskingScriptBuilder.isEffectiveDesktop(profile, settings.desktopMode)
        return "${profile.id}|$effectiveDesktop|${profile.userAgent.hashCode()}|${profile.layers.navigatorAndLocale}|${settings.adBlockEnabled}|${settings.javaScriptEnabled}"
    }

    fun getOrCreateHolder(
        tabId: String,
        profile: DeviceProfile,
        isIncognito: Boolean
    ): TabGeckoHolder {
        val existing = sessionPool[tabId]
        // Reuse existing session if open and bound to the same profile container (contextId) & incognito mode
        if (existing != null &&
            !existing.closed.get() &&
            existing.session.isOpen &&
            existing.isIncognito == isIncognito &&
            (isIncognito || existing.profileId == profile.id)
        ) {
            return existing
        }

        // Profile container changed or old session closed: replace cleanly
        if (existing != null) {
            sessionPool.remove(tabId)
            closeHolder(existing)
        }

        val session = GeckoEngineManager.createSession(
            profile = profile,
            isDesktopMode = currentSettings.desktopMode,
            isIncognito = isIncognito,
            settings = currentSettings
        )

        val holder = TabGeckoHolder(
            session = session,
            profileId = profile.id,
            isIncognito = isIncognito,
            lastAppliedSettingsSignature = buildSessionSignature(profile, currentSettings)
        )

        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLocationChange(
                session: GeckoSession,
                url: String?,
                perms: List<GeckoSession.PermissionDelegate.ContentPermission>,
                hasUserGesture: Boolean
            ) {
                if (holder.closed.get()) return
                if (!url.isNullOrBlank() && url != "about:blank" && !url.startsWith("data:")) {
                    holder.currentUrl = url
                    holder.lastLoadedUrl = url
                }
                emitTabNavState(tabId, holder)
            }

            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                if (holder.closed.get()) return
                holder.canGoBack = canGoBack
                emitTabNavState(tabId, holder)
            }

            override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
                if (holder.closed.get()) return
                holder.canGoForward = canGoForward
                emitTabNavState(tabId, holder)
            }

            override fun onLoadRequest(
                session: GeckoSession,
                request: GeckoSession.NavigationDelegate.LoadRequest
            ): GeckoResult<AllowOrDeny> = handleLoadRequest(
                session = session,
                request = request,
                isPopup = false,
                wasGoogleAuth = holder.isGoogleAuth,
                onAuthFlagChanged = { isAuth -> holder.isGoogleAuth = isAuth }
            )

            override fun onNewSession(
                session: GeckoSession,
                uri: String
            ): GeckoResult<GeckoSession> = openChildPopupSession(
                parentSession = session,
                uri = uri,
                isIncognito = holder.isIncognito
            )
        }

        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                if (holder.closed.get()) return
                if (!url.startsWith("data:") && url != "about:blank") {
                    holder.currentUrl = url
                    holder.lastLoadedUrl = url
                    translatedTabs[tabId] = false
                    if (translatingTabId == tabId) {
                        translatingTabId = null
                    }
                }
                holder.isLoading = true
                holder.progress = 15
                emitTabNavState(tabId, holder)
            }

            override fun onProgressChange(session: GeckoSession, progress: Int) {
                if (holder.closed.get()) return
                holder.progress = progress.coerceIn(0, 100)
                holder.isLoading = progress < 100
                emitTabNavState(tabId, holder)
            }

            override fun onPageStop(session: GeckoSession, success: Boolean) {
                if (holder.closed.get()) return
                crashedTabs.remove(tabId)
                holder.isLoading = false
                holder.progress = 100
                emitTabNavState(tabId, holder)
                if (success && isHttpOrHttps(holder.currentUrl)) {
                    currentHistoryCallback(tabId, holder.currentUrl, holder.currentTitle)
                }
            }
        }

        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onTitleChange(session: GeckoSession, title: String?) {
                if (holder.closed.get()) return
                if (!title.isNullOrBlank()) {
                    holder.currentTitle = title
                }
                emitTabNavState(tabId, holder)
                if (isHttpOrHttps(holder.currentUrl)) {
                    currentHistoryCallback(tabId, holder.currentUrl, title)
                }
            }

            override fun onFullScreen(session: GeckoSession, fullScreen: Boolean) {
                if (tabId == currentActiveTabId) {
                    isFullscreenContent = fullScreen
                    currentFullscreenCallback(fullScreen)
                }
            }

            override fun onExternalResponse(session: GeckoSession, response: WebResponse) {
                val url = response.uri
                val contentType = response.headers["Content-Type"] ?: response.headers["content-type"]
                if (GeckoExtensionManager.isXpiDownloadUrl(url, contentType)) {
                    currentInstallXpiCallback(url)
                    return
                }
                val contentDisposition = response.headers["Content-Disposition"]
                    ?: response.headers["content-disposition"]
                val headerCookie = response.headers["Cookie"] ?: response.headers["cookie"]
                startAuthenticatedDownload(
                    session = session,
                    url = url,
                    contentDisposition = contentDisposition,
                    mimeType = contentType,
                    referer = holder.currentUrl.takeIf { isHttpOrHttps(it) },
                    headerCookie = headerCookie
                )
            }

            override fun onContextMenu(
                session: GeckoSession,
                screenX: Int,
                screenY: Int,
                element: GeckoSession.ContentDelegate.ContextElement
            ) {
                val link = element.linkUri?.takeIf { isHttpOrHttps(it) }
                val src = element.srcUri?.takeIf { isHttpOrHttps(it) }
                if (link != null || src != null) {
                    contextMenuTarget = WebContextTarget(
                        linkUrl = link,
                        imageUrl = src
                    )
                }
            }

            override fun onCrash(session: GeckoSession) {
                sessionPool.remove(tabId)
                closeHolder(holder)
                crashedTabs[tabId] = true
                currentNavCallback(tabId, null, null, false, 0, false, false)
                poolRevision += 1
            }

            override fun onKill(session: GeckoSession) {
                sessionPool.remove(tabId)
                closeHolder(holder)
                crashedTabs[tabId] = true
                currentNavCallback(tabId, null, null, false, 0, false, false)
                poolRevision += 1
            }
        }

        session.promptDelegate = createSharedPromptDelegate()

        session.permissionDelegate = object : GeckoSession.PermissionDelegate {
            override fun onContentPermissionRequest(
                session: GeckoSession,
                perm: GeckoSession.PermissionDelegate.ContentPermission
            ): GeckoResult<Int> {
                val decision = when (perm.permission) {
                    GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION -> {
                        if (currentSettings.blockGeolocation) {
                            GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
                        } else {
                            GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
                        }
                    }

                    GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE,
                    GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE -> {
                        if (currentSettings.blockAutoplay) {
                            GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
                        } else {
                            GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
                        }
                    }

                    else -> GeckoSession.PermissionDelegate.ContentPermission.VALUE_PROMPT
                }
                return GeckoResult.fromValue(decision)
            }
        }

        session.historyDelegate = object : GeckoSession.HistoryDelegate {
            override fun onVisited(
                session: GeckoSession,
                url: String,
                lastVisitedURL: String?,
                flags: Int
            ): GeckoResult<Boolean> {
                if (!holder.isIncognito && isHttpOrHttps(url)) {
                    currentHistoryCallback(tabId, url, holder.currentTitle)
                }
                return GeckoResult.fromValue(true)
            }
        }

        val runtime = GeckoEngineManager.getOrCreateRuntime(
            context = context.applicationContext,
            settings = currentSettings,
            activeProfile = profile
        )
        session.open(runtime)
        GeckoEngineManager.attachTextExtractor(session)
        sessionPool[tabId] = holder
        return holder
    }

    // Sync address bar text with active tab URL when unfocused
    LaunchedEffect(activeTab.id, activeTab.url, activeTab.isStartPage, activeTab.isSelfTest, isAddressBarFocused) {
        if (!isAddressBarFocused) {
            val targetText = when {
                activeTab.isStartPage -> ""
                activeTab.isSelfTest -> CloakUiState.SELF_TEST_DISPLAY_TITLE
                else -> activeTab.url
            }
            if (addressFieldValue.text != targetText) {
                addressFieldValue = TextFieldValue(
                    text = targetText,
                    selection = TextRange(targetText.length)
                )
            }
        }
    }

    // Reset Find-in-Page and fullscreen on tab switch or start page
    LaunchedEffect(activeTab.id, activeTab.isStartPage) {
        if (isFindInPageOpen) {
            closeFindInPage()
        }
        if (isFullscreenContent) {
            sessionPool[activeTab.id]?.takeIf { !it.closed.get() }?.let { holder ->
                runCatching { holder.session.exitFullScreen() }
            }
            isFullscreenContent = false
            currentFullscreenCallback(false)
        }
    }

    // Clean up closed tabs from session pool
    LaunchedEffect(state.tabs.map { it.id }) {
        val validIds = state.tabs.map { it.id }.toSet()
        val staleIds = sessionPool.keys.filterNot { it in validIds }
        staleIds.forEach { staleId ->
            closeHolder(sessionPool.remove(staleId))
            crashedTabs.remove(staleId)
            translatedTabs.remove(staleId)
        }
    }

    // Notify when incognito tab is closed (Gecko native private browsing clears private state on session close)
    LaunchedEffect(state.incognitoCleanupNonce) {
        if (state.incognitoCleanupNonce != lastAppliedIncognitoCleanupNonce) {
            lastAppliedIncognitoCleanupNonce = state.incognitoCleanupNonce
            GeckoEngineManager.clearCachesOnly()
            onShowMessage(incognitoWipedMsg)
        }
    }

    // Dispose all pooled GeckoSessions when BrowserScreen leaves composition
    DisposableEffect(Unit) {
        onDispose {
            if (isFullscreenContent) {
                isFullscreenContent = false
                currentFullscreenCallback(false)
            }
            closePopup(activePopup)
            attachedGeckoView?.let { view ->
                runCatching {
                    if (view.session != null) {
                        view.releaseSession()
                    }
                }
            }
            attachedGeckoView = null
            sessionPool.values.toList().forEach { closeHolder(it) }
            sessionPool.clear()
            onAddressBarFocusChanged(false)
            GeckoEngineManager.setGoogleAuthCookieBypass(false, currentSettings, currentProfile)
        }
    }

    // Sync active tab GeckoSession settings, profile container, and URL/reload triggers
    LaunchedEffect(
        activeTab.id,
        activeTab.url,
        activeTab.isStartPage,
        activeTab.isSelfTest,
        activeTab.isIncognito,
        activeTab.reloadNonce,
        activeProfile,
        state.settings,
        state.profileSyncNonce,
        poolRevision
    ) {
        if (activeTab.isStartPage || crashedTabs[activeTab.id] == true) return@LaunchedEffect
        val profile = activeProfile ?: return@LaunchedEffect

        val existingBefore = sessionPool[activeTab.id]
        val containerChanged = existingBefore != null &&
            !activeTab.isIncognito &&
            existingBefore.profileId != profile.id

        val holder = getOrCreateHolder(activeTab.id, profile, activeTab.isIncognito)
        if (containerChanged) {
            poolRevision += 1
        }

        val newSig = buildSessionSignature(profile, state.settings)
        val settingsChanged = holder.lastAppliedSettingsSignature != newSig
        if (settingsChanged) {
            holder.lastAppliedSettingsSignature = newSig
            if (holder.isGoogleAuth) {
                GeckoEngineManager.applySessionAuthPolicy(
                    session = holder.session,
                    url = holder.currentUrl.ifBlank { activeTab.url },
                    profile = profile,
                    isDesktopMode = state.settings.desktopMode,
                    settings = state.settings
                )
            } else {
                GeckoEngineManager.updateMutableSessionSettings(
                    session = holder.session,
                    profile = profile,
                    isDesktopMode = state.settings.desktopMode,
                    settings = state.settings
                )
            }
        }

        val needsLoad = containerChanged ||
            (activeTab.isSelfTest && (
                holder.lastLoadedUrl != activeTab.url ||
                    holder.lastLoadedReloadNonce != activeTab.reloadNonce ||
                    settingsChanged
                )) ||
            (!activeTab.isSelfTest && (
                settingsChanged ||
                    holder.lastLoadedReloadNonce != activeTab.reloadNonce ||
                    (holder.lastLoadedUrl != activeTab.url && holder.currentUrl != activeTab.url)
                ))

        if (needsLoad && activeTab.url.isNotBlank()) {
            val targetUrl = if ((settingsChanged || containerChanged) && !activeTab.isSelfTest) {
                holder.currentUrl.takeIf {
                    isHttpOrHttps(it) || it.startsWith("about:") || it.startsWith("moz-extension:")
                } ?: activeTab.url
            } else {
                activeTab.url
            }
            val targetIsGoogleAuth = !activeTab.isSelfTest && GeckoEngineManager.isGoogleAuthUrl(targetUrl)
            if (targetIsGoogleAuth != holder.isGoogleAuth) {
                holder.isGoogleAuth = targetIsGoogleAuth
                GeckoEngineManager.applySessionAuthPolicy(
                    session = holder.session,
                    url = targetUrl,
                    profile = profile,
                    isDesktopMode = state.settings.desktopMode,
                    settings = state.settings
                )
                recalculateGoogleAuthCookieBypass()
            }
            holder.lastLoadedUrl = targetUrl
            holder.lastLoadedReloadNonce = activeTab.reloadNonce
            runCatching {
                if (activeTab.isSelfTest) {
                    val html = DeepMaskingScriptBuilder.buildSelfCheckHtml(
                        profile = profile,
                        desktopMode = state.isDesktopMode,
                        blockGeolocation = state.settings.blockGeolocation
                    )
                    holder.session.load(
                        GeckoSession.Loader().data(html.toByteArray(Charsets.UTF_8), "text/html")
                    )
                } else if (settingsChanged && targetUrl == holder.currentUrl && !containerChanged) {
                    holder.session.reload(GeckoSession.LOAD_FLAGS_BYPASS_CACHE)
                } else {
                    val loader = GeckoSession.Loader().uri(targetUrl)
                    if (!targetIsGoogleAuth && profile.layers.navigatorAndLocale && isHttpOrHttps(targetUrl)) {
                        loader.additionalHeaders(
                            mapOf("Accept-Language" to profile.locale.buildAcceptLanguageHeader())
                        )
                    }
                    holder.session.load(loader)
                }
            }
        }
    }

    // Handle explicit session wipe (cookies, cache, DOM storage)
    LaunchedEffect(state.sessionWipeNonce) {
        if (state.sessionWipeNonce != lastAppliedWipeNonce) {
            lastAppliedWipeNonce = state.sessionWipeNonce
            GeckoEngineManager.clearAllBrowsingData()
            if (!activeTab.isStartPage) {
                onReload()
            }
        }
    }

    // System Back navigation -> GeckoSession.goBack()
    BackHandler(enabled = !state.isAppLocked && !activeTab.isStartPage && activeTab.canGoBack) {
        val holder = sessionPool[activeTab.id]
        if (holder != null && !holder.closed.get() && holder.canGoBack) {
            holder.session.goBack()
        }
    }

    BackHandler(enabled = !state.isAppLocked && isFindInPageOpen) {
        closeFindInPage()
    }

    BackHandler(enabled = !state.isAppLocked && isAddressBarFocused) {
        focusManager.clearFocus()
        isAddressBarFocused = false
    }

    BackHandler(enabled = !state.isAppLocked && isFullscreenContent) {
        sessionPool[activeTab.id]?.takeIf { !it.closed.get() }?.let { holder ->
            runCatching { holder.session.exitFullScreen() }
        }
        isFullscreenContent = false
        currentFullscreenCallback(false)
    }

    suspend fun extractActivePageText(): String {
        val url = activeTab.url
        if (!isHttpOrHttps(url)) return ""
        val holder = sessionPool[activeTab.id]?.takeIf { !it.closed.get() }
        // 1. Prefer live document.body.innerText via built-in GeckoView WebExtension (works on JS/SPA pages)
        if (holder != null) {
            val liveText = GeckoEngineManager.extractLivePageText(holder.session, timeoutMs = 2_500L)
            if (!liveText.isNullOrBlank()) {
                return liveText
            }
        }
        // 2. Fallback to clean HTTP document extraction
        val ua = activeProfile?.let { DeepMaskingScriptBuilder.effectiveUserAgent(it, state.isDesktopMode) }
        val doc = GeckoPageContentFetcher.fetchDocument(url, ua) ?: return ""
        return buildString {
            if (doc.title.isNotBlank()) {
                appendLine(doc.title)
                appendLine()
            }
            doc.paragraphs.forEach { appendLine(it) }
        }.trim()
    }

    fun triggerReaderMode() {
        val tabId = activeTab.id
        val url = activeTab.url
        if (!isHttpOrHttps(url)) return
        val holder = sessionPool[tabId]?.takeIf { !it.closed.get() } ?: return
        coroutineScope.launch {
            val ua = activeProfile?.let { DeepMaskingScriptBuilder.effectiveUserAgent(it, state.isDesktopMode) }
            val doc = GeckoPageContentFetcher.fetchDocument(url, ua)
            if (doc == null || doc.paragraphs.isEmpty()) {
                onShowMessage(readerFailedMsg)
                return@launch
            }
            val html = GeckoPageContentFetcher.buildCleanArticleHtml(
                title = doc.title.ifBlank { activeTab.title },
                sourceUrl = url,
                badgeLabel = "CloakWeb • Режим чтения",
                paragraphs = doc.paragraphs,
                isDark = isDarkTheme
            )
            if (!holder.closed.get()) {
                holder.session.load(
                    GeckoSession.Loader().data(html.toByteArray(Charsets.UTF_8), "text/html")
                )
                onShowMessage(readerEnabledMsg)
            }
        }
    }

    fun runTranslateOverlay(forceRefresh: Boolean = false) {
        val tabId = activeTab.id
        val url = activeTab.url
        if (!isHttpOrHttps(url)) return
        if (translatingTabId == tabId) return

        val cached = translationCache[url]
        if (!forceRefresh && cached != null && !cached.translatedText.isNullOrBlank()) {
            translationOverlay = cached
            translatedTabs[tabId] = true
            return
        }

        val initialProviderLabel = GeminiApiClient.providerDisplayLabel(state.settings)
        val initialTitle = activeTab.title.ifBlank { url }
        translatingTabId = tabId
        translationOverlay = PageTranslationOverlayState(
            pageUrl = url,
            pageTitle = initialTitle,
            providerLabel = initialProviderLabel,
            isLoading = true
        )

        coroutineScope.launch {
            try {
                val extractedText = extractActivePageText()
                if (extractedText.isBlank()) {
                    translationOverlay = PageTranslationOverlayState(
                        pageUrl = url,
                        pageTitle = initialTitle,
                        providerLabel = initialProviderLabel,
                        isLoading = false,
                        errorMessage = translateEmptyMsg
                    )
                    return@launch
                }

                // 1. Primary path: active AI provider (Pollinations / Gemini / OpenAI-compatible)
                var finalTranslated: String? = null
                var usedLabel = initialProviderLabel
                if (!GeminiApiClient.providerRequiresKey(state.settings)) {
                    val aiRes = GeminiApiClient.translatePageWithProvider(
                        settings = state.settings,
                        pageTitle = initialTitle,
                        pageText = extractedText
                    )
                    if (aiRes is GeminiResult.Success && aiRes.text.isNotBlank()) {
                        finalTranslated = aiRes.text.trim()
                    }
                }

                // 2. Reliable fallback: free segment translator if AI key is missing or provider failed
                if (finalTranslated.isNullOrBlank()) {
                    val paragraphs = extractedText
                        .split(Regex("\\n+"))
                        .map { it.trim() }
                        .filter { it.length >= 2 }
                        .take(90)
                    val segments = paragraphs.mapIndexed { idx, line ->
                        TextNodeSegment(index = idx, text = line)
                    }
                    val fallbackRes = PageTranslatorEngine.translateSegmentsToRussian(segments, state.settings)
                    fallbackRes.onSuccess { map ->
                        if (map.isNotEmpty()) {
                            finalTranslated = paragraphs.mapIndexed { idx, orig ->
                                map[idx]?.takeIf { it.isNotBlank() } ?: orig
                            }.joinToString("\n\n")
                            usedLabel = "Переводчик (резерв)"
                        }
                    }
                }

                if (!finalTranslated.isNullOrBlank()) {
                    val readyState = PageTranslationOverlayState(
                        pageUrl = url,
                        pageTitle = initialTitle,
                        providerLabel = usedLabel,
                        isLoading = false,
                        translatedText = finalTranslated
                    )
                    translationCache[url] = readyState
                    translationOverlay = readyState
                    translatedTabs[tabId] = true
                    onShowMessage(translateDoneMsg)
                } else {
                    translationOverlay = PageTranslationOverlayState(
                        pageUrl = url,
                        pageTitle = initialTitle,
                        providerLabel = initialProviderLabel,
                        isLoading = false,
                        errorMessage = translateFailedMsg
                    )
                }
            } finally {
                if (translatingTabId == tabId) {
                    translatingTabId = null
                }
            }
        }
    }

    fun toggleTranslateToRussian() {
        val tabId = activeTab.id
        if (translationOverlay != null) {
            translationOverlay = null
            translatedTabs[tabId] = false
            onShowMessage(translateRestoredMsg)
        } else {
            runTranslateOverlay(forceRefresh = false)
        }
    }

    fun copyToClipboard(label: String, value: String, toastMessage: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, value))
        onShowMessage(toastMessage)
    }

    fun triggerAutofillTempAccount(account: TempAccountRecord) {
        if (activeTab.isStartPage || activeTab.isSelfTest) {
            onShowMessage(tempAutofillStartPageMsg)
            return
        }
        val holder = sessionPool[activeTab.id]?.takeIf { !it.closed.get() }
        if (holder == null) {
            onShowMessage(tempAutofillNoneMsg)
            return
        }
        onBindTempAccountDomain(holder.currentUrl.ifBlank { activeTab.url })
        coroutineScope.launch {
            val filledCount = GeckoEngineManager.autofillTempAccount(holder.session, account)
            if (filledCount > 0) {
                onShowTempAccountPanel(false)
                onShowMessage(context.getString(R.string.temp_account_autofill_success, filledCount))
            } else {
                onShowMessage(tempAutofillNoneMsg)
            }
        }
    }

    fun triggerInsertVerificationCode(code: String) {
        val cleanCode = code.trim()
        if (cleanCode.isEmpty()) return
        val holder = sessionPool[activeTab.id]?.takeIf { !it.closed.get() }
        if (holder == null || activeTab.isStartPage || activeTab.isSelfTest) {
            copyToClipboard(
                label = "CloakWeb Code",
                value = cleanCode,
                toastMessage = context.getString(R.string.temp_account_code_copied_fallback, cleanCode)
            )
            return
        }
        coroutineScope.launch {
            val filledCount = GeckoEngineManager.fillVerificationCode(holder.session, cleanCode)
            if (filledCount > 0) {
                onShowTempAccountPanel(false)
                onShowMessage(context.getString(R.string.temp_account_code_filled, cleanCode))
            } else {
                copyToClipboard(
                    label = "CloakWeb Code",
                    value = cleanCode,
                    toastMessage = context.getString(R.string.temp_account_code_copied_fallback, cleanCode)
                )
            }
        }
    }

    val addressBarAtBottom = state.settings.addressBarAtBottom
    val showPageActions = !activeTab.isStartPage && !activeTab.isSelfTest && activeTab.url.isNotBlank()
    val showBrowserBars = !isFullscreenContent

    val toolbarAlpha = state.settings.toolbarOpacity.coerceIn(0f, 1f)
    val translucentBarBg = if (isDarkTheme || activeTab.isStartPage) {
        Color.Black.copy(alpha = toolbarAlpha)
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = toolbarAlpha)
    }
    val translucentBorderColor = Color.White.copy(
        alpha = if (toolbarAlpha <= 0.01f) 0f else (toolbarAlpha * 0.185f).coerceAtMost(0.14f)
    )

    val topOverlayPaddingDp = with(density) { topBarHeightPx.toDp() }
    val bottomOverlayPaddingDp = with(density) { bottomBarHeightPx.toDp() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Layer 1: Full-bleed edge-to-edge content (wallpaper & webpage edges flow beneath translucent bars)
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                activeTab.isStartPage -> {
                    StartPageTableau(
                        activeProfile = activeProfile,
                        isIncognito = activeTab.isIncognito,
                        settings = state.settings,
                        bookmarks = state.bookmarks,
                        history = state.history,
                        onSearchSubmit = { query ->
                            focusManager.clearFocus()
                            onNavigateInput(query)
                        },
                        onOpenBookmark = { url -> onNavigateInput(url) },
                        onOpenNewTabWithUrl = onOpenNewTabWithUrl,
                        onAddBookmarkClick = { showAddBookmarkDialog = true },
                        onEditBookmark = { bookmark -> editingBookmark = bookmark },
                        onRemoveBookmark = onRemoveBookmark,
                        onOpenHistory = onOpenHistorySheet,
                        onOpenProfileSheet = onOpenProfileSheet,
                        contentPaddingTop = if (showBrowserBars) topOverlayPaddingDp + 12.dp else 14.dp,
                        contentPaddingBottom = if (showBrowserBars) {
                            bottomOverlayPaddingDp + 16.dp
                        } else {
                            14.dp
                        }
                    )
                }

                crashedTabs[activeTab.id] == true -> {
                    RendererRecoveryCard(
                        onRestart = {
                            crashedTabs.remove(activeTab.id)
                            poolRevision += 1
                            onReload()
                        },
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                activeProfile != null -> {
                    val holder = remember(activeTab.id, activeProfile.id, activeTab.isIncognito, poolRevision) {
                        getOrCreateHolder(activeTab.id, activeProfile, activeTab.isIncognito)
                    }
                    key(activeTab.id, activeProfile.id, poolRevision) {
                        AndroidView(
                            factory = { ctx ->
                                GeckoView(ctx).apply {
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    coverUntilFirstPaint(surfaceBgArgb)
                                    attachedGeckoView = this
                                    if (!holder.closed.get()) {
                                        setSession(holder.session)
                                    }
                                }
                            },
                            update = { view ->
                                attachedGeckoView = view
                                if (!holder.closed.get() && view.session !== holder.session) {
                                    if (view.session != null) {
                                        view.releaseSession()
                                    }
                                    view.setSession(holder.session)
                                }
                            },
                            onRelease = { view ->
                                runCatching {
                                    if (view.session != null) {
                                        view.releaseSession()
                                    }
                                }
                                if (attachedGeckoView === view) {
                                    attachedGeckoView = null
                                }
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("masked_webview")
                        )
                    }
                }
            }
        }

        // Scrim tap catcher while address bar is focused so tapping outside dismisses keyboard & suggestions
        if (isAddressBarFocused && !isFullscreenContent) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.25f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        focusManager.clearFocus()
                        isAddressBarFocused = false
                    }
            )
        }

        // Layer 2: Translucent Top Bar (extends behind status bar, 1.dp white alpha 0.12f bottom border)
        val hasTopContent = (!addressBarAtBottom && showBrowserBars) ||
            (isFindInPageOpen && !activeTab.isStartPage && !isFullscreenContent) ||
            (!activeTab.isStartPage && activeTab.isLoading && activeTab.progress in 1..99 && !isFullscreenContent)

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .then(
                    if (!addressBarAtBottom && isAddressBarFocused) {
                        Modifier.imePadding()
                    } else {
                        Modifier
                    }
                )
        ) {
            if (hasTopContent) {
                Surface(
                    color = translucentBarBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { topBarHeightPx = it.height }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                    ) {
                        if (!addressBarAtBottom) {
                            AnimatedVisibility(
                                visible = showBrowserBars,
                                enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                                exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut()
                            ) {
                                BrowserTopBar(
                                    addressValue = addressFieldValue,
                                    isFocused = isAddressBarFocused,
                                    isStartPage = activeTab.isStartPage,
                                    isIncognito = activeTab.isIncognito,
                                    isBookmarked = state.isCurrentUrlBookmarked,
                                    isDesktopMode = state.isDesktopMode,
                                    tabCount = state.tabs.size,
                                    searchEngineName = state.settings.searchEngine.displayName,
                                    activeProfile = activeProfile,
                                    onProfileBadgeClick = onOpenProfilesTab,
                                    onAddressChange = { addressFieldValue = it },
                                    onFocusChange = { focused -> isAddressBarFocused = focused },
                                    onSubmit = {
                                        focusManager.clearFocus()
                                        isAddressBarFocused = false
                                        onNavigateInput(addressFieldValue.text)
                                    },
                                    onClearInput = { addressFieldValue = TextFieldValue("") },
                                    onReload = onReload,
                                    onToggleBookmark = onToggleBookmark,
                                    onOpenTabs = onOpenTabsSheet,
                                    onSwipeNextTab = { onSwitchAdjacentTab(1) },
                                    onSwipePrevTab = { onSwitchAdjacentTab(-1) }
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = isFindInPageOpen && !activeTab.isStartPage && !isFullscreenContent,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            FindInPageBar(
                                query = findQuery,
                                activeMatchOrdinal = findActiveOrdinal,
                                totalMatches = findTotalMatches,
                                onQueryChange = { newQuery ->
                                    findQuery = newQuery
                                    runFindInPage(newQuery, 0)
                                },
                                onFindPrev = {
                                    if (findQuery.isNotEmpty()) {
                                        runFindInPage(findQuery, GeckoSession.FINDER_FIND_BACKWARDS)
                                    }
                                },
                                onFindNext = {
                                    if (findQuery.isNotEmpty()) {
                                        runFindInPage(findQuery, 0)
                                    }
                                },
                                onClose = { closeFindInPage() }
                            )
                        }

                        if (!activeTab.isStartPage && activeTab.isLoading && activeTab.progress in 1..99 && !isFullscreenContent) {
                            LinearProgressIndicator(
                                progress = { activeTab.progress / 100f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(2.5.dp),
                                color = if (activeTab.isIncognito) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                trackColor = Color.Transparent
                            )
                        }

                        HorizontalDivider(
                            thickness = 1.dp,
                            color = translucentBorderColor
                        )
                    }
                }
            } else {
                // Keep status bar height tracked when address bar is at bottom so Start Page avoids notch
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .onSizeChanged { topBarHeightPx = it.height }
                )
            }

            // Suggestions dropdown directly below top address bar (constrained above IME via imePadding)
            if (!addressBarAtBottom && isAddressBarFocused && !isFullscreenContent) {
                AddressSuggestionsPanel(
                    query = addressFieldValue.text,
                    bookmarks = state.bookmarks,
                    history = state.history,
                    reverseOrder = false,
                    onSelectSuggestion = { chosen ->
                        focusManager.clearFocus()
                        isAddressBarFocused = false
                        onNavigateInput(chosen)
                    },
                    onInsertText = { text ->
                        addressFieldValue = TextFieldValue(text, TextRange(text.length))
                    },
                    onAppendToken = { token ->
                        addressFieldValue = appendQuickUrlToken(addressFieldValue, token)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        // Layer 3: Translucent Bottom Bar + IME-pinned Address Bar & Suggestions (ABOVE TextField)
        val showBottomContainer = showBrowserBars && (addressBarAtBottom || !isAddressBarFocused)
        if (showBottomContainer) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .then(
                        if (isAddressBarFocused) {
                            Modifier.windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                        } else {
                            Modifier
                        }
                    )
            ) {
                // When address bar is at bottom, render suggestions ABOVE the input field inside the same IME-lifted Column
                if (addressBarAtBottom && isAddressBarFocused) {
                    AddressSuggestionsPanel(
                        query = addressFieldValue.text,
                        bookmarks = state.bookmarks,
                        history = state.history,
                        reverseOrder = true,
                        onSelectSuggestion = { chosen ->
                            focusManager.clearFocus()
                            isAddressBarFocused = false
                            onNavigateInput(chosen)
                        },
                        onInsertText = { text ->
                            addressFieldValue = TextFieldValue(text, TextRange(text.length))
                        },
                        onAppendToken = { token ->
                            addressFieldValue = appendQuickUrlToken(addressFieldValue, token)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .statusBarsPadding()
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                Surface(
                    color = translucentBarBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged {
                            if (!isAddressBarFocused) {
                                bottomBarHeightPx = it.height
                            }
                        }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (!isAddressBarFocused) {
                                    Modifier.navigationBarsPadding()
                                } else {
                                    Modifier
                                }
                            )
                    ) {
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = translucentBorderColor
                        )

                        if (addressBarAtBottom) {
                            BrowserTopBar(
                                addressValue = addressFieldValue,
                                isFocused = isAddressBarFocused,
                                isStartPage = activeTab.isStartPage,
                                isIncognito = activeTab.isIncognito,
                                isBookmarked = state.isCurrentUrlBookmarked,
                                isDesktopMode = state.isDesktopMode,
                                tabCount = state.tabs.size,
                                searchEngineName = state.settings.searchEngine.displayName,
                                activeProfile = activeProfile,
                                onProfileBadgeClick = onOpenProfilesTab,
                                onAddressChange = { addressFieldValue = it },
                                onFocusChange = { focused -> isAddressBarFocused = focused },
                                onSubmit = {
                                    focusManager.clearFocus()
                                    isAddressBarFocused = false
                                    onNavigateInput(addressFieldValue.text)
                                },
                                onClearInput = { addressFieldValue = TextFieldValue("") },
                                onReload = onReload,
                                onToggleBookmark = onToggleBookmark,
                                onOpenTabs = onOpenTabsSheet,
                                onSwipeNextTab = { onSwitchAdjacentTab(1) },
                                onSwipePrevTab = { onSwitchAdjacentTab(-1) }
                            )
                        }

                        if (!isAddressBarFocused) {
                            if (addressBarAtBottom) {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = translucentBorderColor
                                )
                            }
                            BrowserToolbar(
                                toolbarConfig = state.settings.toolbarButtons,
                                canGoBack = !activeTab.isStartPage && activeTab.canGoBack,
                                canGoForward = !activeTab.isStartPage && activeTab.canGoForward,
                                isStartPage = activeTab.isStartPage,
                                isIncognito = activeTab.isIncognito,
                                showPageActions = showPageActions,
                                isBookmarked = state.isCurrentUrlBookmarked,
                                isDesktopMode = state.isDesktopMode,
                                isPageTranslated = translatedTabs[activeTab.id] == true,
                                isPageTranslating = translatingTabId == activeTab.id,
                                tabCount = state.tabs.size,
                                aiEnabled = state.settings.aiEnabled,
                                appLockEnabled = state.settings.appLockEnabled,
                                hasActiveTempAccount = activeTempAccount != null,
                                isCreatingTempAccount = state.isCreatingTempAccount,
                                activeProfile = activeProfile,
                                onBack = {
                                    val holder = sessionPool[activeTab.id]
                                    if (holder != null && !holder.closed.get() && holder.canGoBack) {
                                        holder.session.goBack()
                                    }
                                },
                                onForward = {
                                    val holder = sessionPool[activeTab.id]
                                    if (holder != null && !holder.closed.get() && holder.canGoForward) {
                                        holder.session.goForward()
                                    }
                                },
                                onHome = onOpenStartPage,
                                onToggleBookmark = onToggleBookmark,
                                onOpenAiSheet = { showAiSheet = true },
                                onHistory = onOpenHistorySheet,
                                onOpenTabs = onOpenTabsSheet,
                                onOpenProfileSheet = onOpenProfileSheet,
                                onOpenProfilesTab = onOpenProfilesTab,
                                onOpenExtensions = onOpenExtensions,
                                onOpenSettingsTab = onOpenSettings,
                                onCreateTempAccount = onCreateTempAccount,
                                onOpenTempAccountPanel = { onShowTempAccountPanel(true) },
                                onToggleTranslateRu = { toggleTranslateToRussian() },
                                onToggleReaderMode = { triggerReaderMode() },
                                onFindInPage = { isFindInPageOpen = true },
                                onSharePage = { shareUrl(activeTab.url, activeTab.title) },
                                onNewTab = onNewTab,
                                onNewIncognitoTab = onNewIncognitoTab,
                                onToggleDesktopMode = { onDesktopModeToggle(!state.isDesktopMode) },
                                onLockApp = onLockApp,
                                containerColor = Color.Transparent
                            )
                        }
                    }
                }
            }
        }

        // Layer 4: Floating Temporary Account Pill (above bottom bar when panel is minimized)
        if (
            (activeTempAccount != null || state.isCreatingTempAccount) &&
            !state.showTempAccountPanel &&
            !isFullscreenContent &&
            !isAddressBarFocused
        ) {
            TempAccountFloatingPill(
                account = activeTempAccount,
                messages = state.tempInboxMessages,
                isCreating = state.isCreatingTempAccount,
                onClick = { onShowTempAccountPanel(true) },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(
                        end = 14.dp,
                        bottom = bottomOverlayPaddingDp + 14.dp
                    )
            )
        }
    }

    // Child popup window for window.open / Google OAuth preserving window.opener & session cookies
    val currentPopup = activePopup
    if (currentPopup != null && !currentPopup.closed.get()) {
        PopupGeckoDialog(
            popup = currentPopup,
            onClose = { closePopup(currentPopup) }
        )
    }

    // JavaScript alert / confirm / prompt / auth / choice dialogs from GeckoSession.PromptDelegate
    val activePrompt = pendingPrompt
    if (activePrompt != null) {
        GeckoPromptDialog(
            pending = activePrompt,
            onConsumed = { pendingPrompt = null }
        )
    }

    // Long-press link / image context menu from GeckoSession.ContentDelegate.onContextMenu
    val currentTarget = contextMenuTarget
    if (currentTarget != null) {
        WebContextMenuDialog(
            target = currentTarget,
            onOpenNewTab = { url -> onOpenNewTabWithUrl(url) },
            onOpenInNewContainer = { url -> onOpenUrlInNewContainer(url) },
            onCopyLink = { url ->
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                clipboard?.setPrimaryClip(ClipData.newPlainText("CloakWeb URL", url))
                onShowMessage(linkCopiedMsg)
            },
            onDownloadImage = { url ->
                startAuthenticatedDownload(
                    session = sessionPool[activeTab.id]?.takeIf { !it.closed.get() }?.session,
                    url = url,
                    contentDisposition = null,
                    mimeType = "image/*",
                    referer = activeTab.url.takeIf { isHttpOrHttps(it) }
                )
            },
            onOpenImageNewTab = { url -> onOpenNewTabWithUrl(url) },
            onShare = { url -> shareUrl(url) },
            onDismiss = { contextMenuTarget = null }
        )
    }

    val activeTranslationOverlay = translationOverlay
    if (activeTranslationOverlay != null) {
        TranslatedPageOverlayDialog(
            overlayState = activeTranslationOverlay,
            onRetry = { runTranslateOverlay(forceRefresh = true) },
            onCopied = { onShowMessage(copiedTranslationMsg) },
            onDismiss = {
                translationOverlay = null
                translatedTabs[activeTab.id] = false
            }
        )
    }

    // Built-in AI Assistant Dialog
    if (showAiSheet) {
        AiAssistantSheet(
            activeTab = activeTab,
            activeProfile = activeProfile,
            settings = state.settings,
            onExtractPageText = { extractActivePageText() },
            onOpenSearchQuery = { query ->
                focusManager.clearFocus()
                onNavigateInput(query)
            },
            onOpenSettings = onOpenSettings,
            onShowMessage = onShowMessage,
            onDismiss = { showAiSheet = false }
        )
    }

    if (showAddBookmarkDialog) {
        BookmarkEditorDialog(
            initialBookmark = null,
            onSave = { title, url -> onAddBookmark(title, url) },
            onDismiss = { showAddBookmarkDialog = false }
        )
    }

    val toEdit = editingBookmark
    if (toEdit != null) {
        BookmarkEditorDialog(
            initialBookmark = toEdit,
            onSave = { title, url -> onUpdateBookmark(toEdit.id, title, url) },
            onDismiss = { editingBookmark = null }
        )
    }

    // Active Temporary Account floating sheet (Mail.tm inbox + form autofill + credentials)
    if (state.showTempAccountPanel && activeTempAccount != null) {
        val linkedProfile = state.profiles.firstOrNull { it.id == activeTempAccount.containerProfileId }
        TempAccountSheetDialog(
            account = activeTempAccount,
            linkedProfile = linkedProfile,
            messages = state.tempInboxMessages,
            isRefreshing = state.isRefreshingTempInbox,
            inboxError = state.tempInboxError,
            isCreatingNew = state.isCreatingTempAccount,
            canAutofillPage = showPageActions,
            onAutofillForm = { triggerAutofillTempAccount(activeTempAccount) },
            onCopyEmail = {
                copyToClipboard("CloakWeb Temp Email", activeTempAccount.email, tempEmailCopiedMsg)
            },
            onCopyPassword = {
                copyToClipboard("CloakWeb Temp Password", activeTempAccount.password, tempPasswordCopiedMsg)
            },
            onRefreshInbox = { onRefreshTempInbox(false) },
            onInsertCode = { code -> triggerInsertVerificationCode(code) },
            onOpenConfirmLink = { url ->
                onShowTempAccountPanel(false)
                onBindTempAccountDomain(url)
                onNavigateInput(url)
            },
            onCreateNewAccount = onCreateTempAccount,
            onDismiss = { onShowTempAccountPanel(false) }
        )
    }
}

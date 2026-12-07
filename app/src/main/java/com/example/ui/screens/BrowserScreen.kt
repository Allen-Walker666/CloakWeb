package com.example.ui.screens

import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.webkit.URLUtil
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.MainActivity
import com.example.R
import com.example.data.BookmarkItem
import com.example.data.BrowserSettings
import com.example.data.DeepMaskingScriptBuilder
import com.example.data.DeviceProfile
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.text.font.FontWeight
import com.example.data.GeckoEngineManager
import com.example.data.GeckoExtensionManager
import com.example.data.LanguageDetector
import com.example.data.LanguagePreferences
import com.example.data.PageTranslatorEngine
import com.example.data.TempAccountRecord
import com.example.ui.theme.isCloakDarkTheme
import com.example.viewmodel.CloakUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.WebResponse
import java.util.concurrent.atomic.AtomicBoolean

private class TabGeckoHolder(
    val session: GeckoSession,
    val profileId: String,
    val profileSwitchNonce: Long = 0L,
    val isIncognito: Boolean,
    val closed: AtomicBoolean = AtomicBoolean(false),
    var currentUrl: String = "",
    var currentTitle: String = "",
    var canGoBack: Boolean = false,
    var canGoForward: Boolean = false,
    var isLoading: Boolean = false,
    var progress: Int = 0,
    var lastLoadedUrl: String = "",
    var lastRequestedUrl: String = "",
    var lastLoadedReloadNonce: Long = -1L,
    var lastAppliedSettingsSignature: String = "",
    var requiresForcedContainerReload: Boolean = false,
    var pendingForcedLoadUrl: String? = null,
    var isGoogleAuth: Boolean = false,
    var attachedView: GeckoView? = null,
    var currentScrollY: Int = 0,
    var savedSessionState: GeckoSession.SessionState? = null
) {
    fun hasLoadedUrl(targetUrl: String): Boolean {
        if (targetUrl.isBlank()) return false
        if (lastLoadedUrl == targetUrl || currentUrl == targetUrl || lastRequestedUrl == targetUrl) {
            return true
        }
        val normalizedTarget = targetUrl.trimEnd('/')
        return normalizedTarget.isNotEmpty() && (
            lastLoadedUrl.trimEnd('/') == normalizedTarget ||
                currentUrl.trimEnd('/') == normalizedTarget ||
                lastRequestedUrl.trimEnd('/') == normalizedTarget
            )
    }
}

private fun isDirectImageUrl(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val clean = url.substringBefore('?').substringBefore('#').lowercase()
    return clean.endsWith(".png") || clean.endsWith(".jpg") ||
        clean.endsWith(".jpeg") || clean.endsWith(".webp") ||
        clean.endsWith(".gif")
}

private fun isAttachmentDownloadUrl(uri: String): Boolean {
    val lower = uri.lowercase()
    return lower.contains("response-content-disposition=attachment") ||
        lower.contains("download=") ||
        Regex("[?&]download(=|&|$)", RegexOption.IGNORE_CASE).containsMatchIn(uri)
}

private fun saveBase64ToDownloads(
    context: Context,
    dataUrl: String,
    suggestedFilename: String?
): Boolean {
    return try {
        val commaIndex = dataUrl.indexOf(',')
        val meta = if (commaIndex > 0) dataUrl.substring(0, commaIndex) else ""
        val base64Content = if (commaIndex >= 0) dataUrl.substring(commaIndex + 1) else dataUrl
        val mimeType = meta.substringAfter("data:", "")
            .substringBefore(";")
            .trim()
            .ifBlank { "application/octet-stream" }
        val bytes = android.util.Base64.decode(base64Content, android.util.Base64.DEFAULT)

        val ext = when {
            mimeType.contains("png") -> "png"
            mimeType.contains("jpeg") || mimeType.contains("jpg") -> "jpg"
            mimeType.contains("webp") -> "webp"
            mimeType.contains("gif") -> "gif"
            mimeType.contains("svg") -> "svg"
            mimeType.contains("pdf") -> "pdf"
            else -> "bin"
        }
        var fileName = suggestedFilename
            ?.replace('/', '_')
            ?.replace('\\', '_')
            ?.replace("\r", "")
            ?.replace("\n", "")
            ?.trimStart('.')
            ?.trim()
            ?.ifBlank { null }
        if (fileName == null) {
            fileName = "download_${System.currentTimeMillis()}.$ext"
        } else if (!fileName.contains('.')) {
            fileName = "$fileName.$ext"
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
                ?: return false
            resolver.openOutputStream(uri)?.use { os ->
                os.write(bytes)
                os.flush()
            } ?: return false
        } else {
            @Suppress("DEPRECATION")
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            downloadsDir.mkdirs()
            val file = java.io.File(downloadsDir, fileName)
            file.outputStream().use { os ->
                os.write(bytes)
                os.flush()
            }
        }
        true
    } catch (e: Throwable) {
        android.util.Log.e("BrowserScreen", "Failed to save base64 data to Downloads", e)
        false
    }
}

private class PullRefreshGeckoContainer(context: Context) : FrameLayout(context) {
    var canRefresh: () -> Boolean = { true }
    var onRefresh: () -> Unit = {}
    var onPullProgress: (pullOffsetPx: Float, thresholdPx: Float) -> Unit = { _, _ -> }
    var onPullRelease: (triggered: Boolean) -> Unit = {}

    private var startX = 0f
    private var startY = 0f
    private var isDragging = false
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val refreshThreshold = 130 * resources.displayMetrics.density

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startX = ev.x
                startY = ev.y
                isDragging = false
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = ev.x - startX
                val dy = ev.y - startY
                if (dy > touchSlop * 2 && canRefresh()) {
                    if (kotlin.math.abs(dx) <= dy * 0.5f) {
                        isDragging = true
                        return true
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isDragging = false
            }
        }
        return super.onInterceptTouchEvent(ev)
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                val dx = ev.x - startX
                val dy = ev.y - startY
                if (!canRefresh() || (kotlin.math.abs(dx) > dy * 0.5f && dy < refreshThreshold)) {
                    isDragging = false
                    onPullProgress(0f, refreshThreshold)
                    return false
                }
                val pull = dy.coerceAtLeast(0f)
                onPullProgress(pull, refreshThreshold)
                return true
            }
            MotionEvent.ACTION_UP -> {
                val dx = ev.x - startX
                val dy = ev.y - startY
                val wasDragging = isDragging
                isDragging = false
                if (wasDragging && canRefresh() && dy >= refreshThreshold && kotlin.math.abs(dx) <= dy * 0.5f) {
                    onRefresh()
                    onPullRelease(true)
                } else {
                    onPullRelease(false)
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                isDragging = false
                onPullRelease(false)
                return true
            }
        }
        return super.onTouchEvent(ev)
    }
}

private object BrowserSessionStore {
    val sessions = mutableStateMapOf<String, TabGeckoHolder>()
    val savedSessionStates = mutableStateMapOf<String, GeckoSession.SessionState>()
    val needsAutoRestoreTabs = mutableStateMapOf<String, Boolean>()
    val translatedTabs = mutableStateMapOf<String, Boolean>()
    val tabShowingOriginal = mutableStateMapOf<String, Boolean>()
    val translateBannerDismissed = mutableStateMapOf<String, Boolean>()
    val detectedPageLanguages = mutableStateMapOf<String, String>()
    val translateOfferDismissed = mutableStateMapOf<String, Boolean>()
    var lastAppliedWipeNonce: Long = 0L
    var lastAppliedIncognitoCleanupNonce: Long = 0L
}

private tailrec fun Context.findMainActivity(): MainActivity? = when (this) {
    is MainActivity -> this
    is ContextWrapper -> baseContext.findMainActivity()
    else -> null
}

private val BLOCKED_EXTERNAL_SCHEMES = setOf(
    "vbscript", "file", "content"
)

private val EXTERNAL_APP_DOMAINS = setOf(
    "t.me",
    "youtube.com",
    "youtu.be",
    "play.google.com"
)

private fun isAllowedExternalAppHost(host: String?): Boolean {
    val normalized = host?.lowercase()?.trim() ?: return false
    return EXTERNAL_APP_DOMAINS.any { domain ->
        normalized == domain || normalized.endsWith(".$domain")
    }
}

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
    onActivateProfile: (String) -> Unit = {},
    onCreateNewProfileByIp: (() -> Unit) -> Unit = {},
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
    onCloseTab: (String) -> Unit = {},
    onCloseTabsSheet: () -> Unit = {},
    onCloseHistorySheet: () -> Unit = {},
    onCloseProfileSheet: () -> Unit = {},
    onUpdateTabSavedSessionState: (String, GeckoSession.SessionState?) -> Unit = { _, _ -> },
    onSetTabNeedsAutoRestore: (String, Boolean) -> Unit = { _, _ -> },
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
    var showQuickProfileSheet by remember { mutableStateOf(false) }
    var pendingPrompt by remember { mutableStateOf<PendingGeckoPrompt?>(null) }
    var activePopup by remember { mutableStateOf<PopupGeckoHolder?>(null) }

    // In-page DOM translation state persisted per tab across Settings navigation
    val translatedTabs = BrowserSessionStore.translatedTabs
    val tabShowingOriginal = BrowserSessionStore.tabShowingOriginal
    val translateBannerDismissed = BrowserSessionStore.translateBannerDismissed
    val detectedPageLanguages = BrowserSessionStore.detectedPageLanguages
    val translateOfferDismissed = BrowserSessionStore.translateOfferDismissed
    var translatingTabId by remember { mutableStateOf<String?>(null) }

    val targetLangFlowValue by LanguagePreferences.targetLanguageFlow.collectAsState()
    val targetLanguage = remember(targetLangFlowValue) {
        LanguagePreferences.getTargetLanguage(context)
    }
    val currentTargetLanguage by rememberUpdatedState(targetLanguage)
    val currentActiveTabUrl by rememberUpdatedState(activeTab.url)
    val currentActiveTabIsLoading by rememberUpdatedState(activeTab.isLoading)

    LaunchedEffect(targetLanguage) {
        GeckoEngineManager.defaultTargetLanguage = targetLanguage
    }

    var showFirstRunLanguageDialog by remember {
        mutableStateOf(runCatching { !LanguagePreferences.isTargetLanguageSet(context) }.getOrDefault(false))
    }

    if (showFirstRunLanguageDialog) {
        LanguageSelectionDialog(
            initialLanguage = LanguagePreferences.getDefaultInitialLanguage(),
            allowDismiss = false,
            onLanguageSelected = { langCode ->
                LanguagePreferences.setTargetLanguage(context, langCode)
                showFirstRunLanguageDialog = false
            }
        )
    }

    val translatePrefs = remember(context) {
        context.getSharedPreferences("cloakweb_translate_prefs", Context.MODE_PRIVATE)
    }
    var autoTranslateDomains by remember {
        mutableStateOf(translatePrefs.getStringSet("auto_translate_domains", emptySet())?.toSet() ?: emptySet())
    }

    fun isDomainAutoTranslated(url: String): Boolean {
        val host = runCatching { Uri.parse(url).host?.lowercase() }.getOrNull() ?: return false
        return autoTranslateDomains.contains(host)
    }

    fun toggleDomainAutoTranslate(url: String, enabled: Boolean) {
        val host = runCatching { Uri.parse(url).host?.lowercase() }.getOrNull() ?: return
        val updated = if (enabled) autoTranslateDomains + host else autoTranslateDomains - host
        autoTranslateDomains = updated
        translatePrefs.edit().putStringSet("auto_translate_domains", updated).apply()
    }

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
    val addressBarFocusRequester = remember { FocusRequester() }
    var lastBackPressTimestamp by remember { mutableLongStateOf(0L) }

    fun focusMainAddressBar() {
        isAddressBarFocused = true
        coroutineScope.launch {
            kotlinx.coroutines.delay(60L)
            runCatching { addressBarFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(isAddressBarFocused) {
        onAddressBarFocusChanged(isAddressBarFocused)
    }

    // Stable updated references for GeckoSession delegate callbacks
    val currentProfile by rememberUpdatedState(activeProfile)
    val currentSettings by rememberUpdatedState(state.settings)
    val currentActiveTab by rememberUpdatedState(activeTab)
    val currentActiveTabId by rememberUpdatedState(activeTab.id)
    val currentNavCallback by rememberUpdatedState(onTabNavigationUpdate)
    val currentHistoryCallback by rememberUpdatedState(onRecordHistory)
    val currentNewTabCallback by rememberUpdatedState(onOpenNewTabWithUrl)
    val currentBlockedCallback by rememberUpdatedState(onBlockedUrl)
    val currentShowMessageCallback by rememberUpdatedState(onShowMessage)
    val currentInstallXpiCallback by rememberUpdatedState(onInstallXpiUrl)
    val currentFullscreenCallback by rememberUpdatedState(onFullscreenChanged)
    val currentExternalLaunchCallback by rememberUpdatedState(onExternalActivityLaunch)
    val currentUpdateSavedStateCallback by rememberUpdatedState(onUpdateTabSavedSessionState)
    val currentSetNeedsAutoRestoreCallback by rememberUpdatedState(onSetTabNeedsAutoRestore)

    // Process-persisted pool of live GeckoSessions keyed by tabId so returning from Settings never reloads pages
    val sessionPool = BrowserSessionStore.sessions
    val savedSessionStates = BrowserSessionStore.savedSessionStates
    val needsAutoRestoreTabs = BrowserSessionStore.needsAutoRestoreTabs
    val crashedTabs = remember { mutableStateMapOf<String, Boolean>() }
    val tabCrashTimestamps = remember { mutableMapOf<String, MutableList<Long>>() }
    var poolRevision by remember { mutableIntStateOf(0) }
    var attachedGeckoView by remember { mutableStateOf<GeckoView?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current

    fun resetTabTranslationState(tabId: String) {
        translatedTabs[tabId] = false
        tabShowingOriginal[tabId] = false
        translateBannerDismissed[tabId] = false
        translateOfferDismissed[tabId] = false
        detectedPageLanguages.remove(tabId)
        if (translatingTabId == tabId) {
            translatingTabId = null
        }
        val holder = sessionPool[tabId]
        if (holder != null && !holder.closed.get()) {
            GeckoEngineManager.resetSessionTranslationState(holder.session)
        }
    }

    fun performReloadActiveTab() {
        resetTabTranslationState(activeTab.id)
        val currentHolder = sessionPool[activeTab.id]?.takeIf { !it.closed.get() }
        if (currentHolder != null) {
            currentHolder.session.reload()
        } else {
            onReload()
        }
    }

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
                GeckoEngineManager.detachTranslator(holder.session)
                holder.attachedView?.let { holderView ->
                    if (holderView.session === holder.session) {
                        holderView.releaseSession()
                    }
                }
                holder.attachedView = null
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
        referer: String? = null,
        suggestedFilename: String? = null
    ) {
        val parsedUri = runCatching { Uri.parse(url) }.getOrNull()
        val scheme = parsedUri?.scheme?.lowercase()
        if (parsedUri == null || (scheme != "http" && scheme != "https")) {
            currentBlockedCallback()
            return
        }

        val rawName = suggestedFilename?.takeIf { it.isNotBlank() }
            ?: URLUtil.guessFileName(url, contentDisposition, mimeType)
        val safeFileName = rawName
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
        headerCookie: String? = null,
        suggestedFilename: String? = null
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
                }?.takeIf { it.isNotBlank() }
                ?: runCatching {
                    android.webkit.CookieManager.getInstance().getCookie(url)
                }.getOrNull()

            enqueueSystemDownload(
                url = url,
                userAgent = ua,
                contentDisposition = contentDisposition,
                mimeType = mimeType,
                cookies = resolvedCookies,
                referer = referer,
                suggestedFilename = suggestedFilename
            )
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val tab = currentActiveTab
                val activeHolder = sessionPool[tab.id]
                if (activeHolder != null && !activeHolder.closed.get() && activeHolder.session.isOpen) {
                    runCatching {
                        activeHolder.session.setActive(true)
                        activeHolder.session.setPriorityHint(GeckoSession.PRIORITY_HIGH)
                    }
                }
                if (needsAutoRestoreTabs[tab.id] == true || tab.needsAutoRestore) {
                    poolRevision += 1
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(context) {
        GeckoEngineManager.onDownloadDataUrl = { _, dataUrl, filename ->
            coroutineScope.launch(Dispatchers.IO) {
                val ok = saveBase64ToDownloads(context, dataUrl, filename)
                withContext(Dispatchers.Main) {
                    if (ok) {
                        Toast.makeText(context, "Файл сохранён в Загрузки", Toast.LENGTH_SHORT).show()
                    } else {
                        currentShowMessageCallback(downloadFailedMsg)
                    }
                }
            }
        }
        GeckoEngineManager.onDownloadUrl = { session, url, filename ->
            val referer = sessionPool.values
                .firstOrNull { it.session === session }
                ?.currentUrl
                ?.takeIf { isHttpOrHttps(it) }
            startAuthenticatedDownload(
                session = session,
                url = url,
                contentDisposition = null,
                mimeType = null,
                referer = referer,
                headerCookie = null,
                suggestedFilename = filename
            )
        }
        onDispose {
            GeckoEngineManager.onDownloadDataUrl = null
            GeckoEngineManager.onDownloadUrl = null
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

        val parsedIntent = if (scheme == "mailto" || scheme == "tel") {
            Intent(Intent.ACTION_VIEW, uri)
        } else {
            runCatching {
                Intent.parseUri(rawUri, Intent.URI_INTENT_SCHEME)
            }.getOrNull()
        }
        if (parsedIntent == null) {
            currentBlockedCallback()
            return true
        }

        // Prevent explicit component/selector hijacking while preserving target package
        // (including com.google.android.gms for Passkeys/FIDO2 and native apps).
        parsedIntent.component = null
        parsedIntent.selector = null
        if (scheme != "mailto" && scheme != "tel" && parsedIntent.`package` != "com.google.android.gms") {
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

            // Only hand off explicitly allowlisted app domains (t.me, youtube.com, youtu.be, play.google.com)
            // on non-redirect user navigations; allow all other http/https links, JS redirects, search
            // redirects, and post-auth redirect chains to stay inside GeckoView.
            if (
                currentSettings.openLinksInApps &&
                !isPopup &&
                !request.isRedirect &&
                !isGoogleAuth &&
                isAllowedExternalAppHost(parsedUri?.host) &&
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

        // Explicit external schemes (intent://, tg://, mailto:, tel:, etc.)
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
                if (isAttachmentDownloadUrl(nestedUri) && isHttpOrHttps(nestedUri)) {
                    startAuthenticatedDownload(
                        session = session,
                        url = nestedUri,
                        contentDisposition = null,
                        mimeType = null,
                        referer = popupHolder.currentUrl.takeIf { isHttpOrHttps(it) },
                        headerCookie = null
                    )
                    return GeckoResult.fromValue(null)
                }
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

    fun attachSessionDelegates(tabId: String, holder: TabGeckoHolder) {
        val session = holder.session
        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLocationChange(
                session: GeckoSession,
                url: String?,
                perms: List<GeckoSession.PermissionDelegate.ContentPermission>,
                hasUserGesture: Boolean
            ) {
                if (holder.closed.get()) return
                if (!url.isNullOrBlank() && url != "about:blank" && !url.startsWith("data:")) {
                    if (holder.currentUrl != url) {
                        resetTabTranslationState(tabId)
                    }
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
            ): GeckoResult<GeckoSession> {
                if (isAttachmentDownloadUrl(uri) && isHttpOrHttps(uri)) {
                    startAuthenticatedDownload(
                        session = session,
                        url = uri,
                        contentDisposition = null,
                        mimeType = null,
                        referer = holder.currentUrl.takeIf { isHttpOrHttps(it) },
                        headerCookie = null
                    )
                    return GeckoResult.fromValue(null)
                }
                return openChildPopupSession(
                    parentSession = session,
                    uri = uri,
                    isIncognito = holder.isIncognito
                )
            }
        }

        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                if (holder.closed.get()) return
                if (!url.startsWith("data:") && url != "about:blank") {
                    holder.currentUrl = url
                    holder.lastLoadedUrl = url
                    resetTabTranslationState(tabId)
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

            override fun onSessionStateChange(
                session: GeckoSession,
                sessionState: GeckoSession.SessionState
            ) {
                if (holder.closed.get()) return
                holder.savedSessionState = sessionState
                savedSessionStates[tabId] = sessionState
                currentUpdateSavedStateCallback(tabId, sessionState)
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
                holder.savedSessionState?.let { savedSessionStates[tabId] = it }
                sessionPool.remove(tabId)
                closeHolder(holder)
                val now = System.currentTimeMillis()
                val list = tabCrashTimestamps.getOrPut(tabId) { mutableListOf() }
                list.removeAll { now - it > 5_000L }
                list.add(now)
                if (list.size > 2) {
                    crashedTabs[tabId] = true
                    currentNavCallback(tabId, null, null, false, 0, false, false)
                    poolRevision += 1
                } else {
                    needsAutoRestoreTabs[tabId] = true
                    currentSetNeedsAutoRestoreCallback(tabId, true)
                    if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        poolRevision += 1
                    }
                }
            }

            override fun onKill(session: GeckoSession) {
                holder.savedSessionState?.let { savedSessionStates[tabId] = it }
                sessionPool.remove(tabId)
                closeHolder(holder)
                needsAutoRestoreTabs[tabId] = true
                currentSetNeedsAutoRestoreCallback(tabId, true)
                if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    poolRevision += 1
                }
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

        session.scrollDelegate = object : GeckoSession.ScrollDelegate {
            override fun onScrollChanged(session: GeckoSession, scrollX: Int, scrollY: Int) {
                holder.currentScrollY = scrollY
            }
        }
    }

    fun getOrCreateHolder(
        tabId: String,
        profile: DeviceProfile,
        isIncognito: Boolean,
        profileSwitchNonce: Long
    ): TabGeckoHolder {
        val existing = sessionPool[tabId]
        // Reuse existing live session ONLY if open and bound to the exact same profile container & switch generation
        if (existing != null &&
            !existing.closed.get() &&
            existing.session.isOpen &&
            existing.isIncognito == isIncognito &&
            existing.profileId == profile.id &&
            existing.profileSwitchNonce == profileSwitchNonce
        ) {
            attachSessionDelegates(tabId, existing)
            return existing
        }

        val previousLiveUrl = existing?.currentUrl?.takeIf {
            isHttpOrHttps(it) || it.startsWith("about:") || it.startsWith("moz-extension:")
        }
        val wasReplacedForProfileChange = existing != null &&
            (existing.profileId != profile.id || existing.profileSwitchNonce != profileSwitchNonce)

        // Profile container changed or old session closed: close old GeckoSession and build a fresh contextId container
        if (existing != null) {
            sessionPool.remove(tabId)
            closeHolder(existing)
            translatedTabs[tabId] = false
        }

        val runtime = GeckoEngineManager.getOrCreateRuntime(
            context = context.applicationContext,
            settings = currentSettings,
            activeProfile = profile
        )
        GeckoEngineManager.applyProfileEnvironment(currentSettings, profile)

        val session = GeckoEngineManager.createSession(
            profile = profile,
            isDesktopMode = currentSettings.desktopMode,
            isIncognito = isIncognito,
            settings = currentSettings
        )

        val holder = TabGeckoHolder(
            session = session,
            profileId = profile.id,
            profileSwitchNonce = profileSwitchNonce,
            isIncognito = isIncognito,
            lastAppliedSettingsSignature = buildSessionSignature(profile, currentSettings),
            requiresForcedContainerReload = wasReplacedForProfileChange,
            pendingForcedLoadUrl = if (wasReplacedForProfileChange) previousLiveUrl else null,
            savedSessionState = savedSessionStates[tabId]
        )

        attachSessionDelegates(tabId, holder)
        session.open(runtime)
        if (tabId == currentActiveTabId) {
            runCatching {
                session.setActive(true)
                session.setPriorityHint(GeckoSession.PRIORITY_HIGH)
            }
        }
        GeckoEngineManager.attachTextExtractor(session)
        GeckoEngineManager.attachTranslator(session, tabId)
        sessionPool[tabId] = holder
        return holder
    }

    // Rebind delegates for all surviving live GeckoSessions whenever BrowserScreen re-enters composition
    LaunchedEffect(Unit) {
        sessionPool.entries.toList().forEach { (tabId, holder) ->
            if (!holder.closed.get() && holder.session.isOpen) {
                attachSessionDelegates(tabId, holder)
                GeckoEngineManager.attachTextExtractor(holder.session)
                GeckoEngineManager.attachTranslator(holder.session, tabId)
            }
        }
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
            tabCrashTimestamps.remove(staleId)
            needsAutoRestoreTabs.remove(staleId)
            savedSessionStates.remove(staleId)
            translatedTabs.remove(staleId)
            tabShowingOriginal.remove(staleId)
            translateBannerDismissed.remove(staleId)
            detectedPageLanguages.remove(staleId)
            translateOfferDismissed.remove(staleId)
        }
    }


    // Notify when incognito tab is closed (Gecko native private browsing clears private state on session close)
    LaunchedEffect(state.incognitoCleanupNonce) {
        if (state.incognitoCleanupNonce != BrowserSessionStore.lastAppliedIncognitoCleanupNonce) {
            BrowserSessionStore.lastAppliedIncognitoCleanupNonce = state.incognitoCleanupNonce
            GeckoEngineManager.clearCachesOnly()
            onShowMessage(incognitoWipedMsg)
        }
    }

    // Detach GeckoView cleanly when leaving BrowserScreen (e.g. to Settings), keeping live GeckoSessions intact
    DisposableEffect(Unit) {
        onDispose {
            if (isFullscreenContent) {
                isFullscreenContent = false
                currentFullscreenCallback(false)
            }
            closePopup(activePopup)
            val departingView = attachedGeckoView
            departingView?.let { view ->
                runCatching {
                    if (view.session != null) {
                        view.releaseSession()
                    }
                }
            }
            sessionPool.values.forEach { holder ->
                if (holder.attachedView === departingView) {
                    holder.attachedView = null
                }
            }
            attachedGeckoView = null
            onAddressBarFocusChanged(false)
            val isActivityFinishing = (context as? MainActivity)?.isFinishing == true ||
                context.findMainActivity()?.isFinishing == true
            if (isActivityFinishing) {
                sessionPool.values.toList().forEach { closeHolder(it) }
                sessionPool.clear()
                GeckoEngineManager.setGoogleAuthCookieBypass(false, currentSettings, currentProfile)
            }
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
        activeTab.needsAutoRestore,
        activeProfile,
        state.settings,
        state.profileSyncNonce,
        state.profileSwitchNonce,
        poolRevision
    ) {
        val profile = activeProfile ?: return@LaunchedEffect
        if (activeTab.isStartPage) {
            // Drop any stale GeckoSession for this tab if the profile changed while on the Start Page
            val stale = sessionPool[activeTab.id]
            if (stale != null && (stale.profileId != profile.id || stale.profileSwitchNonce != state.profileSwitchNonce)) {
                sessionPool.remove(activeTab.id)
                closeHolder(stale)
            }
            return@LaunchedEffect
        }
        if (crashedTabs[activeTab.id] == true) return@LaunchedEffect

        val existingBefore = sessionPool[activeTab.id]
        val holder = getOrCreateHolder(
            tabId = activeTab.id,
            profile = profile,
            isIncognito = activeTab.isIncognito,
            profileSwitchNonce = state.profileSwitchNonce
        )
        if (existingBefore !== holder) {
            poolRevision += 1
        }
        runCatching {
            holder.session.setActive(true)
            holder.session.setPriorityHint(GeckoSession.PRIORITY_HIGH)
        }

        val shouldAutoRestore = needsAutoRestoreTabs[activeTab.id] == true || activeTab.needsAutoRestore
        if (shouldAutoRestore) {
            needsAutoRestoreTabs[activeTab.id] = false
            currentSetNeedsAutoRestoreCallback(activeTab.id, false)
            val stateToRestore = holder.savedSessionState
                ?: savedSessionStates[activeTab.id]
                ?: activeTab.savedSessionState
            if (stateToRestore != null) {
                holder.lastRequestedUrl = activeTab.url
                holder.lastLoadedUrl = activeTab.url
                holder.lastLoadedReloadNonce = activeTab.reloadNonce
                runCatching {
                    holder.session.restoreState(stateToRestore)
                }.onFailure {
                    if (activeTab.url.isNotBlank() && !activeTab.isSelfTest) {
                        runCatching { holder.session.loadUri(activeTab.url) }
                    }
                }
                return@LaunchedEffect
            } else if (activeTab.url.isNotBlank() && !activeTab.isSelfTest) {
                holder.lastRequestedUrl = activeTab.url
                holder.lastLoadedUrl = activeTab.url
                holder.lastLoadedReloadNonce = activeTab.reloadNonce
                runCatching {
                    holder.session.loadUri(activeTab.url)
                }
                return@LaunchedEffect
            }
        }

        val forcedContainerReload = holder.requiresForcedContainerReload
        val forcedUrl = holder.pendingForcedLoadUrl
        if (forcedContainerReload) {
            holder.requiresForcedContainerReload = false
            holder.pendingForcedLoadUrl = null
            // Ignore lastLoadedUrl / lastRequestedUrl so the page is guaranteed to reload in the clean container
            holder.lastLoadedUrl = ""
            holder.lastRequestedUrl = ""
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

        val reloadRequested = holder.lastLoadedReloadNonce != -1L &&
            holder.lastLoadedReloadNonce != activeTab.reloadNonce
        val urlChanged = activeTab.url.isNotBlank() && !holder.hasLoadedUrl(activeTab.url)

        val needsLoad = forcedContainerReload ||
            (activeTab.isSelfTest && (
                urlChanged ||
                    holder.lastLoadedReloadNonce != activeTab.reloadNonce ||
                    settingsChanged
                )) ||
            (!activeTab.isSelfTest && (urlChanged || reloadRequested))

        if (needsLoad && activeTab.url.isNotBlank()) {
            val targetUrl = if (forcedContainerReload && !activeTab.isSelfTest) {
                forcedUrl ?: activeTab.url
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
            holder.lastRequestedUrl = targetUrl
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
                } else if (reloadRequested && !urlChanged && !forcedContainerReload) {
                    holder.session.reload(GeckoSession.LOAD_FLAGS_BYPASS_CACHE)
                } else if (!targetIsGoogleAuth && profile.layers.navigatorAndLocale && isHttpOrHttps(targetUrl)) {
                    val loader = GeckoSession.Loader()
                        .uri(targetUrl)
                        .additionalHeaders(
                            mapOf("Accept-Language" to profile.locale.buildAcceptLanguageHeader())
                        )
                    holder.session.load(loader)
                } else {
                    holder.session.loadUri(targetUrl)
                }
            }
        }
    }

    // Handle explicit session wipe (cookies, cache, DOM storage)
    LaunchedEffect(state.sessionWipeNonce) {
        if (state.sessionWipeNonce != BrowserSessionStore.lastAppliedWipeNonce) {
            BrowserSessionStore.lastAppliedWipeNonce = state.sessionWipeNonce
            GeckoEngineManager.clearAllBrowsingData()
            if (!activeTab.isStartPage) {
                onReload()
            }
        }
    }

    // Unified prioritized BackHandler
    BackHandler(enabled = !state.isAppLocked) {
        when {
            // 1. Any open menu, sheet, dialog, search or overlay: close it
            isFullscreenContent -> {
                sessionPool[activeTab.id]?.takeIf { !it.closed.get() }?.let { holder ->
                    runCatching { holder.session.exitFullScreen() }
                }
                isFullscreenContent = false
                currentFullscreenCallback(false)
            }
            isFindInPageOpen -> {
                closeFindInPage()
            }
            isAddressBarFocused -> {
                focusManager.clearFocus()
                isAddressBarFocused = false
            }
            activePopup != null -> {
                closePopup(activePopup)
            }
            pendingPrompt != null -> {
                runCatching {
                    when (val p = pendingPrompt) {
                        is PendingGeckoPrompt.Alert -> p.result.complete(p.prompt.dismiss())
                        is PendingGeckoPrompt.Confirm -> p.result.complete(p.prompt.dismiss())
                        is PendingGeckoPrompt.TextInput -> p.result.complete(p.prompt.dismiss())
                        is PendingGeckoPrompt.Auth -> p.result.complete(p.prompt.dismiss())
                        is PendingGeckoPrompt.Choice -> p.result.complete(p.prompt.dismiss())
                        is PendingGeckoPrompt.Popup -> p.result.complete(p.prompt.dismiss())
                        is PendingGeckoPrompt.BeforeUnload -> p.result.complete(p.prompt.dismiss())
                        null -> Unit
                    }
                }
                pendingPrompt = null
            }
            contextMenuTarget != null -> {
                contextMenuTarget = null
            }
            showAddBookmarkDialog -> {
                showAddBookmarkDialog = false
            }
            editingBookmark != null -> {
                editingBookmark = null
            }
            showAiSheet -> {
                showAiSheet = false
            }
            showQuickProfileSheet -> {
                showQuickProfileSheet = false
            }
            state.showTempAccountPanel -> {
                onShowTempAccountPanel(false)
            }
            state.showTabsSheet -> {
                onCloseTabsSheet()
            }
            state.showHistorySheet -> {
                onCloseHistorySheet()
            }
            state.showProfileSheet -> {
                onCloseProfileSheet()
            }
            // 2. Otherwise, if active tab can go back: go back in session history
            !activeTab.isStartPage && ((sessionPool[activeTab.id]?.let { !it.closed.get() && it.canGoBack } == true) || activeTab.canGoBack) -> {
                sessionPool[activeTab.id]?.takeIf { !it.closed.get() }?.session?.goBack()
            }
            // 3. Otherwise, if active tab has a loaded website (URL not empty and not start page)
            !activeTab.isStartPage && activeTab.url.isNotBlank() -> {
                if (state.tabs.size > 1) {
                    closeHolder(sessionPool.remove(activeTab.id))
                    crashedTabs.remove(activeTab.id)
                    translatedTabs.remove(activeTab.id)
                    tabShowingOriginal.remove(activeTab.id)
                    translateBannerDismissed.remove(activeTab.id)
                    detectedPageLanguages.remove(activeTab.id)
                    translateOfferDismissed.remove(activeTab.id)
                    onCloseTab(activeTab.id)
                } else {
                    closeHolder(sessionPool.remove(activeTab.id))
                    crashedTabs.remove(activeTab.id)
                    translatedTabs.remove(activeTab.id)
                    tabShowingOriginal.remove(activeTab.id)
                    translateBannerDismissed.remove(activeTab.id)
                    detectedPageLanguages.remove(activeTab.id)
                    translateOfferDismissed.remove(activeTab.id)
                    onOpenStartPage()
                }
            }
            // 4. Otherwise (already on start page with empty page): double press within 2s exits app
            else -> {
                val now = System.currentTimeMillis()
                if (now - lastBackPressTimestamp < 2000L) {
                    val activity = (context as? MainActivity) ?: context.findMainActivity()
                    activity?.finish()
                } else {
                    lastBackPressTimestamp = now
                    Toast.makeText(
                        context,
                        context.getString(R.string.browser_back_press_exit_prompt),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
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

    fun toggleTranslateToTargetLanguage(
        forcedEnable: Boolean? = null,
        targetLangOverride: String? = null,
        isAutoTranslate: Boolean = false
    ) {
        val tabId = currentActiveTabId
        val url = currentActiveTabUrl
        if (!isHttpOrHttps(url)) return
        if (translatingTabId == tabId) return

        val holder = sessionPool[tabId]?.takeIf { !it.closed.get() } ?: return

        val isCurrentlyTranslated = translatedTabs[tabId] == true
        val shouldEnable = forcedEnable ?: !isCurrentlyTranslated

        // Turn OFF: restore original text nodes across all active ports without reloading the page
        if (!shouldEnable) {
            coroutineScope.launch {
                GeckoEngineManager.restoreSessionOriginalText(holder.session)
                translatedTabs[tabId] = false
                tabShowingOriginal[tabId] = false
                translateBannerDismissed[tabId] = false
                onShowMessage(translateRestoredMsg)
            }
            return
        }

        // Turn ON: collect visible DOM Text nodes and attributes from ALL active ports (main page + iframes),
        // fast batch-translate via Google Translate, and route each batch strictly back to its originating port.
        val resolvedTargetLang = targetLangOverride ?: currentTargetLanguage
        val targetToName = LanguagePreferences.getLanguageToDisplayName(resolvedTargetLang)
        translatingTabId = tabId
        tabShowingOriginal[tabId] = false
        translateBannerDismissed[tabId] = false
        translateOfferDismissed[tabId] = true
        if (!isAutoTranslate) {
            onShowMessage(translateInProgressMsg)
        }
        coroutineScope.launch {
            try {
                val segments = GeckoEngineManager.extractTranslatableNodes(
                    session = holder.session,
                    targetLang = resolvedTargetLang
                )
                if (segments.isEmpty()) {
                    val isStillLoading = holder.isLoading ||
                        (tabId == currentActiveTabId && currentActiveTabIsLoading)
                    if (!isAutoTranslate && !isStillLoading) {
                        onShowMessage(translateEmptyMsg)
                    }
                    return@launch
                }

                val totalApplied = java.util.concurrent.atomic.AtomicInteger(0)
                val fullByFrame = PageTranslatorEngine.translateSegmentsByFrame(
                    segments = segments,
                    targetLang = resolvedTargetLang,
                    onSourceLanguageDetected = { detectedSrc ->
                        if (detectedSrc.isNotBlank() && !detectedSrc.equals(resolvedTargetLang, ignoreCase = true)) {
                            coroutineScope.launch(Dispatchers.Main) {
                                detectedPageLanguages[tabId] = detectedSrc
                            }
                        }
                    },
                    onFrameBatchReady = { frameId, batchMap ->
                        if (!holder.closed.get()) {
                            val applied = withContext(Dispatchers.Main) {
                                GeckoEngineManager.applyTranslationsToFrame(holder.session, frameId, batchMap)
                            }
                            totalApplied.addAndGet(applied)
                        }
                    }
                )

                val hasTranslatedItems = fullByFrame.values.any { it.isNotEmpty() }
                if (totalApplied.get() > 0 || hasTranslatedItems) {
                    if (totalApplied.get() == 0 && hasTranslatedItems && !holder.closed.get()) {
                        val fallbackApplied = withContext(Dispatchers.Main) {
                            GeckoEngineManager.applyTranslationsByFrame(holder.session, fullByFrame)
                        }
                        totalApplied.addAndGet(fallbackApplied)
                    }
                    if (totalApplied.get() > 0) {
                        translatedTabs[tabId] = true
                        tabShowingOriginal[tabId] = false
                        if (!isAutoTranslate) {
                            onShowMessage(context.getString(R.string.browser_translate_done, targetToName))
                        }
                    } else {
                        translatedTabs[tabId] = false
                        if (!isAutoTranslate) {
                            onShowMessage(translateFailedMsg)
                        }
                    }
                } else {
                    translatedTabs[tabId] = false
                    if (!isAutoTranslate) {
                        onShowMessage(translateFailedMsg)
                    }
                }
            } catch (e: Exception) {
                translatedTabs[tabId] = false
                if (!isAutoTranslate) {
                    onShowMessage(translateFailedMsg)
                }
            } finally {
                if (translatingTabId == tabId) {
                    translatingTabId = null
                }
            }
        }
    }

    fun toggleTranslateToRussian(forcedEnable: Boolean? = null) {
        toggleTranslateToTargetLanguage(forcedEnable = forcedEnable, isAutoTranslate = false)
    }

    DisposableEffect(Unit) {
        GeckoEngineManager.onDynamicNodesExtracted = { session, frameId, dynamicSegments ->
            coroutineScope.launch {
                val lang = LanguagePreferences.getTargetLanguage(context)
                val transMap = PageTranslatorEngine.translateSegmentsFast(dynamicSegments, lang)
                if (transMap.isNotEmpty() && session.isOpen) {
                    withContext(Dispatchers.Main) {
                        GeckoEngineManager.applyTranslationsToFrame(session, frameId, transMap)
                    }
                }
            }
        }
        GeckoEngineManager.onPageLanguageDetected = { session, pageUrl, htmlLang, sample ->
            coroutineScope.launch {
                val entry = sessionPool.entries.firstOrNull { it.value.session === session }
                val tabId = entry?.key ?: currentActiveTabId
                val holder = entry?.value
                val savedTarget = LanguagePreferences.getTargetLanguage(context)
                val detected = LanguageDetector.detectLanguage(htmlLang, sample, savedTarget)
                if (!detected.isNullOrBlank()) {
                    detectedPageLanguages[tabId] = detected
                    if (!detected.equals(savedTarget, ignoreCase = true) &&
                        translatedTabs[tabId] != true &&
                        translatingTabId != tabId
                    ) {
                        val effectiveUrl = pageUrl.ifBlank { currentActiveTabUrl }
                        val isTabLoading = holder?.isLoading == true ||
                            (tabId == currentActiveTabId && currentActiveTabIsLoading)
                        if (isDomainAutoTranslated(effectiveUrl)) {
                            if (!isTabLoading) {
                                toggleTranslateToTargetLanguage(
                                    forcedEnable = true,
                                    targetLangOverride = savedTarget,
                                    isAutoTranslate = true
                                )
                            }
                        } else if (translateOfferDismissed[tabId] != true) {
                            translateOfferDismissed[tabId] = false
                        }
                    }
                }
            }
        }
        onDispose {
            GeckoEngineManager.onDynamicNodesExtracted = null
            GeckoEngineManager.onPageLanguageDetected = null
        }
    }

    // Reset detected language & translation state when navigating to a new page in the tab
    LaunchedEffect(activeTab.id, activeTab.url) {
        resetTabTranslationState(activeTab.id)
    }

    LaunchedEffect(activeTab.id, activeTab.reloadNonce) {
        if (activeTab.reloadNonce > 0L) {
            resetTabTranslationState(activeTab.id)
        }
    }

    // Auto-translate if the site domain is in autoTranslateDomains
    LaunchedEffect(activeTab.id, activeTab.url, activeTab.isLoading) {
        if (!activeTab.isLoading && isHttpOrHttps(activeTab.url)) {
            val host = runCatching { Uri.parse(activeTab.url).host?.lowercase() }.getOrNull()
            if (host != null && autoTranslateDomains.contains(host)) {
                if (translatedTabs[activeTab.id] != true && translatingTabId != activeTab.id) {
                    kotlinx.coroutines.delay(400L)
                    toggleTranslateToTargetLanguage(forcedEnable = true, isAutoTranslate = true)
                }
            }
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

    val hasTopBar = (!addressBarAtBottom && showBrowserBars) ||
        (isFindInPageOpen && !activeTab.isStartPage && !isFullscreenContent)
    val showBottomContainer = showBrowserBars && (addressBarAtBottom || !isAddressBarFocused)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (activeTab.isStartPage) {
            StartPageBackdrop(
                wallpaper = state.settings.startPageWallpaper,
                customWallpaperPath = state.settings.customWallpaperPath,
                wallpaperImageUrl = state.settings.wallpaperImageUrl,
                dimAlpha = state.settings.wallpaperDimAlpha,
                blurFraction = state.settings.cardGlassBlur,
                isIncognito = activeTab.isIncognito,
                isDarkTheme = isDarkTheme
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (!isFullscreenContent) {
                        Modifier
                            .statusBarsPadding()
                            .navigationBarsPadding()
                    } else {
                        Modifier
                    }
                )
        ) {
            // 1. Top Bar (only rendered above GeckoView when address bar is at top or Find-in-Page is open)
            if (hasTopBar) {
                Surface(
                    color = translucentBarBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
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
                                    focusRequester = addressBarFocusRequester,
                                    onProfileBadgeClick = { showQuickProfileSheet = true },
                                    onAddressChange = { addressFieldValue = it },
                                    onFocusChange = { focused -> isAddressBarFocused = focused },
                                    onSubmit = {
                                        focusManager.clearFocus()
                                        isAddressBarFocused = false
                                        onNavigateInput(addressFieldValue.text)
                                    },
                                    onClearInput = { addressFieldValue = TextFieldValue("") },
                                    onReload = { performReloadActiveTab() },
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

                    HorizontalDivider(
                        thickness = 1.dp,
                        color = translucentBorderColor
                    )
                }
            }
        }

        // 2. Main viewport (strictly constrained between Top Bar and Bottom Bar via weight(1f))
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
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
                        contentPaddingTop = 14.dp,
                        contentPaddingBottom = 16.dp,
                        onSearchCapsuleClick = { focusMainAddressBar() }
                    )
                }

                crashedTabs[activeTab.id] == true -> {
                    RendererRecoveryCard(
                        onRestart = {
                            crashedTabs.remove(activeTab.id)
                            poolRevision += 1
                            performReloadActiveTab()
                        },
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                activeProfile != null -> {
                    val holder = remember(
                        activeTab.id,
                        activeProfile.id,
                        activeTab.isIncognito,
                        state.profileSwitchNonce,
                        poolRevision
                    ) {
                        getOrCreateHolder(
                            tabId = activeTab.id,
                            profile = activeProfile,
                            isIncognito = activeTab.isIncognito,
                            profileSwitchNonce = state.profileSwitchNonce
                        )
                    }
                    key(activeTab.id, activeProfile.id, state.profileSwitchNonce, poolRevision) {
                        var pullOffsetPx by remember { mutableFloatStateOf(0f) }
                        val animatedPullOffset by animateFloatAsState(
                            targetValue = pullOffsetPx,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "pull_offset"
                        )

                        Box(
                            modifier = Modifier.fillMaxSize()
                        ) {
                            AndroidView(
                                factory = { ctx ->
                                    PullRefreshGeckoContainer(ctx).apply {
                                        layoutParams = ViewGroup.LayoutParams(
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                            ViewGroup.LayoutParams.MATCH_PARENT
                                        )
                                        canRefresh = {
                                            !holder.closed.get() && holder.currentScrollY <= 0
                                        }
                                        onRefresh = {
                                            performReloadActiveTab()
                                        }
                                        onPullProgress = { pull, _ ->
                                            pullOffsetPx = pull
                                        }
                                        onPullRelease = { _ ->
                                            pullOffsetPx = 0f
                                        }
                                        val gv = GeckoView(ctx).apply {
                                            layoutParams = ViewGroup.LayoutParams(
                                                ViewGroup.LayoutParams.MATCH_PARENT,
                                                ViewGroup.LayoutParams.MATCH_PARENT
                                            )
                                            coverUntilFirstPaint(surfaceBgArgb)
                                            attachedGeckoView = this
                                            if (!holder.closed.get()) {
                                                val prevView = holder.attachedView
                                                if (prevView != null && prevView !== this && prevView.session === holder.session) {
                                                    runCatching { prevView.releaseSession() }
                                                }
                                                setSession(holder.session)
                                                holder.attachedView = this
                                            }
                                        }
                                        addView(gv)
                                    }
                                },
                                update = { container ->
                                    container.canRefresh = {
                                        !holder.closed.get() && holder.currentScrollY <= 0
                                    }
                                    container.onRefresh = {
                                        performReloadActiveTab()
                                    }
                                    container.onPullProgress = { pull, _ ->
                                        pullOffsetPx = pull
                                    }
                                    container.onPullRelease = { _ ->
                                        pullOffsetPx = 0f
                                    }
                                    val view = container.getChildAt(0) as? GeckoView
                                    if (view != null) {
                                        attachedGeckoView = view
                                        if (!holder.closed.get() && view.session !== holder.session) {
                                            val prevView = holder.attachedView
                                            if (prevView != null && prevView !== view && prevView.session === holder.session) {
                                                runCatching { prevView.releaseSession() }
                                            }
                                            if (view.session != null) {
                                                runCatching { view.releaseSession() }
                                            }
                                            view.setSession(holder.session)
                                            holder.attachedView = view
                                        }
                                    }
                                },
                                onRelease = { container ->
                                    val view = container.getChildAt(0) as? GeckoView
                                    if (view != null) {
                                        runCatching {
                                            if (view.session != null) {
                                                view.releaseSession()
                                            }
                                        }
                                        if (holder.attachedView === view) {
                                            holder.attachedView = null
                                        }
                                        if (attachedGeckoView === view) {
                                            attachedGeckoView = null
                                        }
                                    }
                                    container.removeAllViews()
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("masked_webview")
                            )

                            // Animated pull-to-refresh circle indicator
                            if (animatedPullOffset > 4f) {
                                val density = LocalDensity.current
                                val thresholdPx = with(density) { 130.dp.toPx() }
                                val progress = (animatedPullOffset / thresholdPx).coerceIn(0f, 1f)
                                val indicatorOffsetDp = with(density) { (animatedPullOffset * 0.42f).coerceAtMost(80f.dp.toPx()).toDp() }

                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceColorAtElevation(4.dp),
                                    shadowElevation = 6.dp,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .padding(top = 16.dp + indicatorOffsetDp)
                                        .size(40.dp)
                                        .zIndex(5f)
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (progress >= 1f) {
                                            Icon(
                                                imageVector = Icons.Rounded.Refresh,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .graphicsLayer(rotationZ = animatedPullOffset * 1.5f)
                                            )
                                        } else {
                                            CircularProgressIndicator(
                                                progress = { progress },
                                                modifier = Modifier.size(22.dp),
                                                color = MaterialTheme.colorScheme.primary,
                                                trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                                strokeWidth = 2.5.dp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Loading progress indicator overlaid cleanly on the top edge of GeckoView
            if (!activeTab.isStartPage && activeTab.isLoading && activeTab.progress in 1..99 && !isFullscreenContent) {
                LinearProgressIndicator(
                    progress = { activeTab.progress / 100f },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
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

            // Floating 1-tap download button when active URL is a direct image
            if (!activeTab.isStartPage && !isFullscreenContent && isDirectImageUrl(activeTab.url)) {
                FilledTonalButton(
                    onClick = {
                        val holder = sessionPool[activeTab.id]
                        startAuthenticatedDownload(
                            session = holder?.session,
                            url = activeTab.url,
                            contentDisposition = null,
                            mimeType = null,
                            referer = null,
                            headerCookie = null
                        )
                    },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(16.dp)
                        .zIndex(6f)
                        .testTag("download_direct_image_button"),
                    shape = CircleShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    elevation = ButtonDefaults.filledTonalButtonElevation(defaultElevation = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = "Скачать",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Скачать",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            // Scrim tap catcher while address bar is focused so tapping outside dismisses keyboard & suggestions
            if (isAddressBarFocused && !isFullscreenContent) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(9f)
                        .background(Color.Black.copy(alpha = 0.35f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            focusManager.clearFocus()
                            isAddressBarFocused = false
                        }
                )
            }

            // Suggestions dropdown overlaid in dedicated top layer (zIndex = 10f)
            if (isAddressBarFocused && !isFullscreenContent) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(10f)
                ) {
                    AddressSuggestionsPanel(
                        query = addressFieldValue.text,
                        bookmarks = state.bookmarks,
                        history = state.history,
                        reverseOrder = addressBarAtBottom,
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
                            .align(if (addressBarAtBottom) Alignment.BottomCenter else Alignment.TopCenter)
                            .fillMaxWidth()
                            .then(if (!addressBarAtBottom) Modifier.imePadding() else Modifier)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // Floating Temporary Account Pill (above bottom bar when panel is minimized)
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
                        .padding(end = 14.dp, bottom = 14.dp)
                )
            }
        }

        // 3. Bottom Bar (below GeckoView, with imePadding() so input bar lifts cleanly above keyboard)
        if (showBottomContainer) {
            Surface(
                color = translucentBarBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    val detectedLang = detectedPageLanguages[activeTab.id]

                    if ((translatedTabs[activeTab.id] == true || translatingTabId == activeTab.id) &&
                        translateBannerDismissed[activeTab.id] != true
                    ) {
                        ChromeTranslateBanner(
                            isTranslating = translatingTabId == activeTab.id,
                            isShowingOriginal = tabShowingOriginal[activeTab.id] == true,
                            isAlwaysTranslate = isDomainAutoTranslated(activeTab.url),
                            targetLangCode = targetLanguage,
                            onToggleOriginal = {
                                if (tabShowingOriginal[activeTab.id] != true) {
                                    tabShowingOriginal[activeTab.id] = true
                                    val holder = sessionPool[activeTab.id]?.takeIf { !it.closed.get() }
                                    if (holder != null) {
                                        coroutineScope.launch {
                                            GeckoEngineManager.showSessionOriginal(holder.session)
                                        }
                                    }
                                }
                            },
                            onToggleTranslated = {
                                if (tabShowingOriginal[activeTab.id] == true) {
                                    tabShowingOriginal[activeTab.id] = false
                                    val holder = sessionPool[activeTab.id]?.takeIf { !it.closed.get() }
                                    if (holder != null) {
                                        coroutineScope.launch {
                                            GeckoEngineManager.showSessionTranslated(holder.session)
                                        }
                                    }
                                }
                            },
                            onToggleAlwaysTranslate = { enabled ->
                                toggleDomainAutoTranslate(activeTab.url, enabled)
                            },
                            onClose = {
                                // ✕ dismisses ONLY the banner from view, keeping page translation active
                                translateBannerDismissed[activeTab.id] = true
                            }
                        )
                    } else if (
                        !showFirstRunLanguageDialog &&
                        !detectedLang.isNullOrBlank() &&
                        !detectedLang.equals(targetLanguage, ignoreCase = true) &&
                        translatedTabs[activeTab.id] != true &&
                        translatingTabId != activeTab.id &&
                        translateOfferDismissed[activeTab.id] != true &&
                        !activeTab.isStartPage &&
                        isHttpOrHttps(activeTab.url)
                    ) {
                        ChromeTranslateOfferBanner(
                            sourceLangCode = detectedLang,
                            targetLangCode = targetLanguage,
                            onTranslate = {
                                toggleTranslateToTargetLanguage(
                                    forcedEnable = true,
                                    targetLangOverride = targetLanguage
                                )
                            },
                            onAlwaysTranslate = {
                                toggleDomainAutoTranslate(activeTab.url, true)
                                toggleTranslateToTargetLanguage(
                                    forcedEnable = true,
                                    targetLangOverride = targetLanguage
                                )
                            },
                            onDismiss = {
                                translateOfferDismissed[activeTab.id] = true
                            }
                        )
                    }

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
                            focusRequester = addressBarFocusRequester,
                            onProfileBadgeClick = { showQuickProfileSheet = true },
                            onAddressChange = { addressFieldValue = it },
                            onFocusChange = { focused -> isAddressBarFocused = focused },
                            onSubmit = {
                                focusManager.clearFocus()
                                isAddressBarFocused = false
                                onNavigateInput(addressFieldValue.text)
                            },
                            onClearInput = { addressFieldValue = TextFieldValue("") },
                            onReload = { performReloadActiveTab() },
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
                            onReload = { performReloadActiveTab() },
                            onToggleBookmark = onToggleBookmark,
                            onOpenAiSheet = { showAiSheet = true },
                            onHistory = onOpenHistorySheet,
                            onOpenTabs = onOpenTabsSheet,
                            onOpenProfileSheet = { showQuickProfileSheet = true },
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

    // 1-tap Quick Profile Switcher sheet overlaid right on top of the active tab
    if (showQuickProfileSheet) {
        QuickProfileSwitcherSheet(
            profiles = state.profiles,
            activeProfileId = state.activeProfileId,
            isCreatingByIp = state.isDetectingIp,
            onCreateNewProfileByIp = {
                onCreateNewProfileByIp {
                    showQuickProfileSheet = false
                }
            },
            onSelectProfile = { profileId ->
                showQuickProfileSheet = false
                onActivateProfile(profileId)
            },
            onOpenAllProfiles = {
                showQuickProfileSheet = false
                onOpenProfilesTab()
            },
            onDismiss = { showQuickProfileSheet = false }
        )
    }
}
}

@Composable
private fun ChromeTranslateBanner(
    isTranslating: Boolean,
    isShowingOriginal: Boolean,
    isAlwaysTranslate: Boolean,
    targetLangCode: String = "ru",
    onToggleOriginal: () -> Unit,
    onToggleTranslated: () -> Unit,
    onToggleAlwaysTranslate: (Boolean) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val targetLangName = remember(targetLangCode) {
        LanguagePreferences.getLanguageDisplayName(targetLangCode)
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp),
        tonalElevation = 3.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Translate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isTranslating) {
                        stringResource(R.string.browser_translate_in_progress)
                    } else {
                        stringResource(R.string.translate_active_banner_title, targetLangName)
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Закрыть панель перевода",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Segmented pills: Оригинал / Перевод
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                        .padding(2.dp)
                ) {
                    // "Оригинал"
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isShowingOriginal) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .clickable(enabled = !isTranslating) { onToggleOriginal() }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Оригинал",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isShowingOriginal) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // "Перевод"
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (!isShowingOriginal) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .clickable(enabled = !isTranslating) { onToggleTranslated() }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Перевод",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (!isShowingOriginal) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Checkbox: "Всегда переводить этот сайт"
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onToggleAlwaysTranslate(!isAlwaysTranslate) }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Checkbox(
                        checked = isAlwaysTranslate,
                        onCheckedChange = { onToggleAlwaysTranslate(it) },
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Всегда переводить этот сайт",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ChromeTranslateOfferBanner(
    sourceLangCode: String,
    targetLangCode: String,
    onTranslate: () -> Unit,
    onAlwaysTranslate: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sourceFromName = remember(sourceLangCode) {
        LanguagePreferences.getLanguageFromDisplayName(sourceLangCode)
    }
    val targetToName = remember(targetLangCode) {
        LanguagePreferences.getLanguageToDisplayName(targetLangCode)
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp),
        tonalElevation = 3.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("translate_offer_banner")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Translate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(
                        R.string.translate_offer_title,
                        sourceFromName,
                        targetToName
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(32.dp)
                        .testTag("translate_offer_dismiss_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.translate_offer_dismiss_cd),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onAlwaysTranslate,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("translate_offer_always_button")
                ) {
                    Text(
                        text = stringResource(R.string.translate_offer_action_always),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
                Button(
                    onClick = onTranslate,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("translate_offer_translate_button")
                ) {
                    Text(
                        text = stringResource(R.string.translate_offer_action_translate),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

package com.example.ui.screens

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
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
import androidx.webkit.ScriptHandler
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.rememberCoroutineScope
import com.example.MainActivity
import com.example.R
import com.example.data.AdBlockFilter
import com.example.data.BookmarkItem
import com.example.data.BrowserSettings
import com.example.data.DeepMaskingScriptBuilder
import com.example.data.DeviceProfile
import com.example.data.PageTranslatorEngine
import com.example.ui.theme.isCloakDarkTheme
import com.example.viewmodel.CloakUiState
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONTokener
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

private class TabWebViewHolder(
    val webView: WebView,
    val isIncognito: Boolean = false,
    val destroyed: AtomicBoolean = AtomicBoolean(false),
    var scriptHandler: ScriptHandler? = null,
    var lastLoadedUrl: String = "",
    var lastLoadedReloadNonce: Long = -1L,
    var lastAppliedProfileSignature: String = ""
)

private tailrec fun Context.findMainActivity(): MainActivity? = when (this) {
    is MainActivity -> this
    is ContextWrapper -> baseContext.findMainActivity()
    else -> null
}

private val DANGEROUS_WEB_SCHEMES = setOf(
    "javascript", "vbscript", "file", "data", "content", "blob", "about"
)

private fun isHttpOrHttps(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val scheme = runCatching { Uri.parse(url).scheme?.lowercase() }.getOrNull()
    return scheme == "http" || scheme == "https"
}

private fun decodeJsStringResult(raw: String?): String {
    if (raw.isNullOrBlank() || raw == "null") return ""
    return runCatching {
        val parsed = JSONTokener(raw).nextValue()
        parsed as? String ?: raw
    }.getOrDefault(raw)
}

private fun buildReaderModeJs(isDark: Boolean): String {
    val bg = if (isDark) "#121518" else "#FAFAF7"
    val fg = if (isDark) "#E6E9ED" else "#1C2127"
    val muted = if (isDark) "#9BA4AE" else "#5A6570"
    val accent = if (isDark) "#34D399" else "#059669"
    val cardBg = if (isDark) "#1C2126" else "#EFEFE9"
    return """
        (function(){
          if (window.__cloakReaderActive) {
            window.location.reload();
            return 'off';
          }
          window.__cloakReaderActive = true;
          var title = document.title || '';
          var root = document.querySelector('article') || document.querySelector('main') || document.querySelector('[role="main"]') || document.body;
          var clone = root ? root.cloneNode(true) : document.createElement('div');
          var junk = clone.querySelectorAll('script,style,noscript,iframe,nav,header,footer,aside,form,button,svg,.ad,.ads,.advertisement,[class*="banner"],[class*="cookie"],[class*="popup"],[class*="sidebar"]');
          junk.forEach(function(el){ el.remove(); });
          var blocks = [];
          clone.querySelectorAll('h1,h2,h3,p,li,blockquote,pre,img').forEach(function(el){
            var tag = el.tagName.toLowerCase();
            if (tag === 'img') {
              var src = el.getAttribute('src') || el.getAttribute('data-src') || '';
              if (src && (src.indexOf('http://') === 0 || src.indexOf('https://') === 0 || src.indexOf('/') === 0)) {
                blocks.push({tag:'img', src: src, alt: el.getAttribute('alt') || ''});
              }
            } else {
              var txt = (el.innerText || el.textContent || '').trim();
              if (txt.length > 0) {
                blocks.push({tag: tag, text: txt});
              }
            }
          });
          if (blocks.length === 0) {
            var fallbackText = (document.body && document.body.innerText ? document.body.innerText : '').trim();
            fallbackText.split(/\n{2,}/).forEach(function(p){
              var t = p.trim();
              if (t.length > 0) blocks.push({tag:'p', text: t});
            });
          }
          document.head.innerHTML = '<meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1.0">';
          document.body.innerHTML = '';
          document.documentElement.style.background = '$bg';
          document.body.style.cssText = 'margin:0;padding:20px 18px 48px;background:$bg;color:$fg;font-family:Georgia,serif;font-size:19px;line-height:1.68;max-width:720px;margin-left:auto;margin-right:auto;';
          var bar = document.createElement('div');
          bar.style.cssText = 'display:flex;justify-content:space-between;align-items:center;padding:10px 14px;margin-bottom:20px;border-radius:12px;background:$cardBg;font-family:sans-serif;font-size:13px;color:$muted;';
          var label = document.createElement('span');
          label.textContent = 'CloakWeb • Режим чтения';
          var exitBtn = document.createElement('a');
          exitBtn.textContent = 'Оригинал';
          exitBtn.href = '#';
          exitBtn.style.cssText = 'color:$accent;text-decoration:none;font-weight:600;';
          exitBtn.onclick = function(e){ e.preventDefault(); window.location.reload(); };
          bar.appendChild(label);
          bar.appendChild(exitBtn);
          document.body.appendChild(bar);
          if (title) {
            var h = document.createElement('h1');
            h.textContent = title;
            h.style.cssText = 'font-family:sans-serif;font-size:26px;line-height:1.28;margin:0 0 18px;color:$fg;';
            document.body.appendChild(h);
          }
          blocks.forEach(function(b){
            if (b.tag === 'img') {
              var im = document.createElement('img');
              im.src = b.src;
              im.alt = b.alt;
              im.style.cssText = 'max-width:100%;height:auto;border-radius:10px;margin:14px 0;display:block;';
              document.body.appendChild(im);
            } else {
              var node = document.createElement(b.tag === 'li' ? 'p' : b.tag);
              node.textContent = (b.tag === 'li' ? '• ' : '') + b.text;
              if (b.tag === 'h1' || b.tag === 'h2' || b.tag === 'h3') {
                node.style.cssText = 'font-family:sans-serif;margin:22px 0 10px;line-height:1.3;';
              } else if (b.tag === 'blockquote') {
                node.style.cssText = 'margin:14px 0;padding:10px 14px;border-left:3px solid $accent;background:$cardBg;border-radius:6px;';
              } else if (b.tag === 'pre') {
                node.style.cssText = 'overflow-x:auto;padding:12px;background:$cardBg;border-radius:8px;font-family:monospace;font-size:14px;';
              } else {
                node.style.cssText = 'margin:0 0 14px;';
              }
              document.body.appendChild(node);
            }
          });
          window.scrollTo(0, 0);
          return 'on';
        })();
    """.trimIndent()
}

@SuppressLint("SetJavaScriptEnabled")
@Suppress("DEPRECATION")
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
    onOpenSettings: () -> Unit,
    onLockApp: () -> Unit,
    onFullscreenChanged: (Boolean) -> Unit,
    onTabNavigationUpdate: (String, String?, String?, Boolean, Int, Boolean, Boolean) -> Unit,
    onRecordHistory: (String, String?, String?) -> Unit,
    onDocumentStartSupported: (Boolean) -> Unit,
    onBlockedUrl: () -> Unit,
    onShowMessage: (String) -> Unit,
    onExternalActivityLaunch: () -> Unit = {},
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
    val translateInProgressMsg = stringResource(R.string.browser_translate_in_progress)
    val translateDoneMsg = stringResource(R.string.browser_translate_done)
    val translateRestoredMsg = stringResource(R.string.browser_translate_restored)
    val translateFailedMsg = stringResource(R.string.browser_translate_failed)
    val translateEmptyMsg = stringResource(R.string.browser_translate_empty)
    val incognitoWipedMsg = stringResource(R.string.browser_incognito_wiped)

    var showAddBookmarkDialog by remember { mutableStateOf(false) }
    var editingBookmark by remember { mutableStateOf<BookmarkItem?>(null) }
    var contextMenuTarget by remember { mutableStateOf<WebContextTarget?>(null) }
    var showAiSheet by remember { mutableStateOf(false) }

    // Safe DOM-preserving translation state per tab
    val translatedTabs = remember { mutableStateMapOf<String, Boolean>() }
    var translatingTabId by remember { mutableStateOf<String?>(null) }

    // Fullscreen video state
    var customView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    // Find in Page state
    var isFindInPageOpen by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var findActiveOrdinal by remember { mutableIntStateOf(0) }
    var findTotalMatches by remember { mutableIntStateOf(0) }

    // Auto-hide browser chrome on webpage scroll
    var barsVisible by remember { mutableStateOf(true) }

    // Address bar state
    var isAddressBarFocused by remember { mutableStateOf(false) }
    var addressFieldValue by remember { mutableStateOf(TextFieldValue(activeTab.url)) }

    // Stable updated references for WebView callbacks
    val currentProfile by rememberUpdatedState(activeProfile)
    val currentSettings by rememberUpdatedState(state.settings)
    val currentActiveTabId by rememberUpdatedState(activeTab.id)
    val currentAddressFocused by rememberUpdatedState(isAddressBarFocused)
    val currentFindOpen by rememberUpdatedState(isFindInPageOpen)
    val currentNavCallback by rememberUpdatedState(onTabNavigationUpdate)
    val currentHistoryCallback by rememberUpdatedState(onRecordHistory)
    val currentNewTabCallback by rememberUpdatedState(onOpenNewTabWithUrl)
    val currentBlockedCallback by rememberUpdatedState(onBlockedUrl)
    val currentShowMessageCallback by rememberUpdatedState(onShowMessage)
    val currentFullscreenCallback by rememberUpdatedState(onFullscreenChanged)
    val currentExternalLaunchCallback by rememberUpdatedState(onExternalActivityLaunch)

    val docStartSupported = remember {
        WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
    }

    // Pool of live WebViews keyed by tabId
    val webViewPool = remember { mutableStateMapOf<String, TabWebViewHolder>() }
    val crashedTabs = remember { mutableStateMapOf<String, Boolean>() }
    var poolRevision by remember { mutableIntStateOf(0) }
    var lastAppliedWipeNonce by remember { mutableStateOf(state.sessionWipeNonce) }
    var lastAppliedIncognitoCleanupNonce by remember { mutableStateOf(state.incognitoCleanupNonce) }

    fun exitFullscreenVideo() {
        runCatching { customViewCallback?.onCustomViewHidden() }
        customView = null
        customViewCallback = null
        currentFullscreenCallback(false)
    }

    fun closeFindInPage() {
        isFindInPageOpen = false
        findQuery = ""
        findActiveOrdinal = 0
        findTotalMatches = 0
        webViewPool[activeTab.id]?.takeIf { !it.destroyed.get() }?.let { holder ->
            runCatching { holder.webView.clearMatches() }
        }
    }

    fun clearAllWebViewSessionData() {
        runCatching {
            CookieManager.getInstance().apply {
                removeAllCookies(null)
                removeSessionCookies(null)
                flush()
            }
            WebStorage.getInstance().deleteAllData()
            webViewPool.values.forEach { holder ->
                if (!holder.destroyed.get()) {
                    holder.webView.clearCache(true)
                    holder.webView.clearFormData()
                    holder.webView.clearHistory()
                }
            }
        }
    }

    LaunchedEffect(activeTab.id, activeTab.url, activeTab.isStartPage, isAddressBarFocused) {
        if (!isAddressBarFocused) {
            val targetText = if (activeTab.isStartPage) "" else activeTab.url
            if (addressFieldValue.text != targetText) {
                addressFieldValue = TextFieldValue(
                    text = targetText,
                    selection = TextRange(targetText.length)
                )
            }
        }
    }

    // Reveal bars and reset Find-in-Page / fullscreen on tab switch or start page
    LaunchedEffect(activeTab.id, activeTab.isStartPage) {
        barsVisible = true
        if (isFindInPageOpen) {
            closeFindInPage()
        }
        if (customView != null) {
            exitFullscreenVideo()
        }
    }

    LaunchedEffect(isAddressBarFocused, isFindInPageOpen) {
        if (isAddressBarFocused || isFindInPageOpen) {
            barsVisible = true
        }
    }

    LaunchedEffect(docStartSupported) {
        onDocumentStartSupported(docStartSupported)
    }

    fun destroyHolder(holder: TabWebViewHolder?) {
        if (holder == null) return
        runCatching { holder.scriptHandler?.remove() }
        holder.scriptHandler = null
        if (holder.destroyed.compareAndSet(false, true)) {
            runCatching {
                holder.webView.stopLoading()
                if (holder.isIncognito) {
                    holder.webView.clearCache(true)
                    holder.webView.clearHistory()
                    holder.webView.clearFormData()
                }
                holder.webView.setOnLongClickListener(null)
                holder.webView.setDownloadListener(null)
                holder.webView.setFindListener(null)
                holder.webView.setOnScrollChangeListener(null)
                holder.webView.webChromeClient = null
                holder.webView.webViewClient = WebViewClient()
                (holder.webView.parent as? ViewGroup)?.removeView(holder.webView)
                holder.webView.removeAllViews()
                holder.webView.destroy()
            }
        }
    }

    fun configureSettingsAndMasking(
        holder: TabWebViewHolder,
        profile: DeviceProfile,
        settings: BrowserSettings
    ) {
        val wv = holder.webView
        val isDesktopEffective = DeepMaskingScriptBuilder.isEffectiveDesktop(profile, settings.desktopMode)
        val signature = "${profile.id}_${profile.deviceCategory.id}_${profile.browserFamily.id}_${profile.userAgent.hashCode()}_${profile.locale.language}_${profile.webgl.renderer.hashCode()}_${profile.layers.hashCode()}_${profile.noise}_${settings.desktopMode}_${settings.javaScriptEnabled}_${settings.textZoomPercent}_${settings.blockThirdPartyCookies}_${settings.forceDarkWebPages}_${holder.isIncognito}"
        if (holder.lastAppliedProfileSignature == signature) return
        holder.lastAppliedProfileSignature = signature

        runCatching {
            wv.settings.apply {
                javaScriptEnabled = settings.javaScriptEnabled
                domStorageEnabled = true
                databaseEnabled = !holder.isIncognito
                saveFormData = !holder.isIncognito
                cacheMode = if (holder.isIncognito) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
                allowFileAccess = true
                allowContentAccess = true
                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                setSupportMultipleWindows(true)
                javaScriptCanOpenWindowsAutomatically = true
                textZoom = settings.textZoomPercent
                useWideViewPort = true
                loadWithOverviewMode = true
                userAgentString = if (profile.layers.navigatorAndLocale || isDesktopEffective) {
                    DeepMaskingScriptBuilder.effectiveUserAgent(profile, settings.desktopMode)
                } else {
                    WebSettings.getDefaultUserAgent(context)
                }
            }
            // Enforce desktop viewport zoom scale so CSS @media queries switch to full PC layout
            wv.setInitialScale(if (isDesktopEffective) 50 else 0)

            // Disable X-Requested-With HTTP header so websites cannot see the Android package name
            if (WebViewFeature.isFeatureSupported(WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST)) {
                WebSettingsCompat.setRequestedWithHeaderOriginAllowList(wv.settings, emptySet())
            }
            if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
                WebSettingsCompat.setAlgorithmicDarkeningAllowed(wv.settings, settings.forceDarkWebPages)
            } else if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK)) {
                WebSettingsCompat.setForceDark(
                    wv.settings,
                    if (settings.forceDarkWebPages) {
                        WebSettingsCompat.FORCE_DARK_ON
                    } else {
                        WebSettingsCompat.FORCE_DARK_OFF
                    }
                )
            }
            CookieManager.getInstance().apply {
                setAcceptCookie(true)
                setAcceptThirdPartyCookies(wv, !settings.blockThirdPartyCookies && !holder.isIncognito)
            }
        }

        // Register anti-detect script via WebViewCompat.addDocumentStartJavaScript
        // so spoofing runs strictly before any page scripts and inside child iframes.
        runCatching { holder.scriptHandler?.remove() }
        holder.scriptHandler = null
        if (docStartSupported) {
            val js = DeepMaskingScriptBuilder.buildInjectionScript(profile, settings.desktopMode)
            runCatching {
                holder.scriptHandler = WebViewCompat.addDocumentStartJavaScript(wv, js, setOf("*"))
            }
        }
    }

    fun enqueueSystemDownload(
        url: String,
        userAgent: String?,
        contentDisposition: String?,
        mimeType: String?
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

        val enqueued = runCatching {
            val req = DownloadManager.Request(parsedUri).apply {
                if (!mimeType.isNullOrBlank()) {
                    setMimeType(mimeType)
                }
                if (!userAgent.isNullOrBlank()) {
                    addRequestHeader("User-Agent", userAgent)
                }
                val cookies = runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull()
                if (!cookies.isNullOrBlank()) {
                    addRequestHeader("Cookie", cookies)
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

    fun handleExternalUrl(view: WebView?, uri: Uri): Boolean {
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme.isEmpty() || scheme in DANGEROUS_WEB_SCHEMES) {
            currentBlockedCallback()
            return true
        }
        if (scheme == "http" || scheme == "https") {
            return false
        }

        val urlString = uri.toString()
        if (scheme == "intent") {
            val parsedIntent = runCatching {
                Intent.parseUri(urlString, Intent.URI_INTENT_SCHEME)
            }.getOrNull()
            if (parsedIntent == null) {
                currentBlockedCallback()
                return true
            }
            parsedIntent.component = null
            parsedIntent.selector = null
            parsedIntent.addCategory(Intent.CATEGORY_BROWSABLE)
            parsedIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

            try {
                currentExternalLaunchCallback()
                context.startActivity(parsedIntent)
            } catch (_: ActivityNotFoundException) {
                val fallback = parsedIntent.getStringExtra("browser_fallback_url")
                val fallbackUri = fallback?.let { runCatching { Uri.parse(it) }.getOrNull() }
                val fallbackScheme = fallbackUri?.scheme?.lowercase()
                if ((fallbackScheme == "http" || fallbackScheme == "https") && !fallbackUri.host.isNullOrBlank()) {
                    view?.loadUrl(fallback)
                } else {
                    currentShowMessageCallback(externalNoAppMsg)
                }
            } catch (_: Throwable) {
                currentShowMessageCallback(externalNoAppMsg)
            }
            return true
        }

        val externalIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            currentExternalLaunchCallback()
            context.startActivity(externalIntent)
        } catch (_: Throwable) {
            currentShowMessageCallback(externalNoAppMsg)
        }
        return true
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

    fun getOrCreateHolder(tabId: String, isIncognito: Boolean): TabWebViewHolder {
        webViewPool[tabId]?.let { existing ->
            if (!existing.destroyed.get()) return existing
        }

        WebView.setWebContentsDebuggingEnabled(false)
        val wv = WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(surfaceBgArgb)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
            }
            settings.apply {
                javaScriptEnabled = currentSettings.javaScriptEnabled
                domStorageEnabled = true
                databaseEnabled = !isIncognito
                saveFormData = !isIncognito
                cacheMode = if (isIncognito) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
                allowFileAccess = true
                allowContentAccess = true
                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                setSupportMultipleWindows(true)
                javaScriptCanOpenWindowsAutomatically = true
                builtInZoomControls = true
                displayZoomControls = false
                loadWithOverviewMode = true
                useWideViewPort = true
                textZoom = currentSettings.textZoomPercent
            }
            if (WebViewFeature.isFeatureSupported(WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST)) {
                runCatching {
                    WebSettingsCompat.setRequestedWithHeaderOriginAllowList(settings, emptySet())
                }
            }
        }

        val holder = TabWebViewHolder(webView = wv, isIncognito = isIncognito)

        currentProfile?.let { profile ->
            configureSettingsAndMasking(holder, profile, currentSettings)
        }

        // Long-press context menu on links and images via WebView.hitTestResult
        wv.setOnLongClickListener { view ->
            val targetWv = view as? WebView ?: return@setOnLongClickListener false
            val hit = targetWv.hitTestResult
            when (hit.type) {
                WebView.HitTestResult.SRC_ANCHOR_TYPE -> {
                    val url = hit.extra
                    if (isHttpOrHttps(url)) {
                        contextMenuTarget = WebContextTarget(
                            openUrl = url!!,
                            downloadUrl = url,
                            isImage = false
                        )
                        true
                    } else {
                        false
                    }
                }

                WebView.HitTestResult.IMAGE_TYPE -> {
                    val src = hit.extra
                    if (isHttpOrHttps(src)) {
                        contextMenuTarget = WebContextTarget(
                            openUrl = src!!,
                            downloadUrl = src,
                            isImage = true
                        )
                        true
                    } else {
                        false
                    }
                }

                WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> {
                    val fallbackSrc = hit.extra
                    val handler = Handler(Looper.getMainLooper()) { msg ->
                        val href = msg.data?.getString("url")
                        val src = msg.data?.getString("src") ?: fallbackSrc
                        val bestOpen = when {
                            isHttpOrHttps(href) -> href!!
                            isHttpOrHttps(src) -> src!!
                            else -> null
                        }
                        val bestDownload = when {
                            isHttpOrHttps(src) -> src!!
                            isHttpOrHttps(href) -> href!!
                            else -> null
                        }
                        if (bestOpen != null && bestDownload != null) {
                            contextMenuTarget = WebContextTarget(
                                openUrl = bestOpen,
                                downloadUrl = bestDownload,
                                isImage = true
                            )
                        }
                        true
                    }
                    val message = handler.obtainMessage()
                    targetWv.requestFocusNodeHref(message)
                    true
                }

                else -> false
            }
        }

        wv.setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
            enqueueSystemDownload(url, userAgent, contentDisposition, mimetype)
        }

        wv.setFindListener { activeMatchOrdinal, numberOfMatches, _ ->
            if (tabId == currentActiveTabId) {
                findActiveOrdinal = activeMatchOrdinal
                findTotalMatches = numberOfMatches
            }
        }

        wv.setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
            if (tabId != currentActiveTabId) return@setOnScrollChangeListener
            val dy = scrollY - oldScrollY
            if (scrollY <= 24 || dy < -14) {
                if (!barsVisible) barsVisible = true
            } else if (scrollY > 120 && dy > 18 && !currentAddressFocused && !currentFindOpen) {
                if (barsVisible) barsVisible = false
            }
        }

        wv.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val uri = request?.url ?: return true
                if (handleExternalUrl(view, uri)) {
                    return true
                }
                // Sync Accept-Language header with the active profile locale on main-frame link clicks
                val profile = currentProfile
                if (view != null &&
                    profile != null &&
                    profile.layers.navigatorAndLocale &&
                    request.isForMainFrame &&
                    !request.isRedirect &&
                    request.method.equals("GET", ignoreCase = true)
                ) {
                    val expectedLang = profile.locale.buildAcceptLanguageHeader()
                    val existingLang = request.requestHeaders?.entries
                        ?.firstOrNull { it.key.equals("Accept-Language", ignoreCase = true) }
                        ?.value
                    if (!existingLang.equals(expectedLang, ignoreCase = true)) {
                        view.loadUrl(uri.toString(), mapOf("Accept-Language" to expectedLang))
                        return true
                    }
                }
                return false
            }

            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                if (currentSettings.adBlockEnabled && request?.isForMainFrame == false) {
                    if (AdBlockFilter.shouldBlock(request.url)) {
                        return WebResourceResponse(
                            "text/plain",
                            "utf-8",
                            ByteArrayInputStream(ByteArray(0))
                        )
                    }
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                translatedTabs[tabId] = false
                if (translatingTabId == tabId) {
                    translatingTabId = null
                }
                val profile = currentProfile
                if (!docStartSupported && currentSettings.javaScriptEnabled && view != null && profile != null) {
                    val js = DeepMaskingScriptBuilder.buildInjectionScript(
                        profile,
                        currentSettings.desktopMode
                    )
                    view.evaluateJavascript(js, null)
                }
                currentNavCallback(
                    tabId,
                    url,
                    view?.title,
                    true,
                    15,
                    view?.canGoBack() == true,
                    view?.canGoForward() == true
                )
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                crashedTabs.remove(tabId)
                currentNavCallback(
                    tabId,
                    url,
                    view?.title,
                    false,
                    100,
                    view?.canGoBack() == true,
                    view?.canGoForward() == true
                )
                currentHistoryCallback(tabId, url, view?.title)
            }

            override fun onRenderProcessGone(
                view: WebView?,
                detail: RenderProcessGoneDetail?
            ): Boolean {
                webViewPool.remove(tabId)
                destroyHolder(holder)
                crashedTabs[tabId] = true
                currentNavCallback(tabId, null, null, false, 0, false, false)
                poolRevision += 1
                return true
            }
        }

        wv.webChromeClient = object : WebChromeClient() {
            override fun onPermissionRequest(request: PermissionRequest?) {
                request?.deny()
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (view == null || customView != null) {
                    callback?.onCustomViewHidden()
                    return
                }
                customView = view
                customViewCallback = callback
                currentFullscreenCallback(true)
            }

            override fun onHideCustomView() {
                exitFullscreenVideo()
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                if (filePathCallback == null) return false
                val activity = (context as? MainActivity) ?: context.findMainActivity()
                if (activity == null) {
                    runCatching { filePathCallback.onReceiveValue(null) }
                    return true
                }
                currentExternalLaunchCallback()
                activity.openWebFileChooser(filePathCallback, fileChooserParams?.acceptTypes)
                return true
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                super.onReceivedTitle(view, title)
                currentNavCallback(
                    tabId,
                    view?.url,
                    title,
                    (view?.progress ?: 100) < 100,
                    view?.progress ?: 100,
                    view?.canGoBack() == true,
                    view?.canGoForward() == true
                )
                currentHistoryCallback(tabId, view?.url, title)
            }

            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                currentNavCallback(
                    tabId,
                    view?.url,
                    view?.title,
                    newProgress < 100,
                    newProgress,
                    view?.canGoBack() == true,
                    view?.canGoForward() == true
                )
            }

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?
            ): Boolean {
                val hitUrl = view?.hitTestResult?.extra
                if (isHttpOrHttps(hitUrl)) {
                    currentNewTabCallback(hitUrl!!)
                    return false
                }

                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                val tempWebView = WebView(context).apply {
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            v: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val targetUri = request?.url
                            if (targetUri != null) {
                                val scheme = targetUri.scheme?.lowercase()
                                if (scheme == "http" || scheme == "https") {
                                    currentNewTabCallback(targetUri.toString())
                                } else {
                                    handleExternalUrl(null, targetUri)
                                }
                            }
                            runCatching { v?.destroy() }
                            return true
                        }
                    }
                }
                transport.webView = tempWebView
                resultMsg.sendToTarget()
                return true
            }
        }

        webViewPool[tabId] = holder
        return holder
    }

    // Clean up closed tabs from WebView pool
    LaunchedEffect(state.tabs.map { it.id }) {
        val validIds = state.tabs.map { it.id }.toSet()
        val staleIds = webViewPool.keys.filterNot { it in validIds }
        staleIds.forEach { staleId ->
            destroyHolder(webViewPool.remove(staleId))
            crashedTabs.remove(staleId)
        }
    }

    // Wipe cookies, storage, and cache immediately whenever an Incognito tab is closed
    LaunchedEffect(state.incognitoCleanupNonce) {
        if (state.incognitoCleanupNonce != lastAppliedIncognitoCleanupNonce) {
            lastAppliedIncognitoCleanupNonce = state.incognitoCleanupNonce
            clearAllWebViewSessionData()
            onShowMessage(incognitoWipedMsg)
        }
    }

    // Destroy all pooled WebViews and clean up callbacks on dispose
    DisposableEffect(Unit) {
        onDispose {
            if (customView != null) {
                exitFullscreenVideo()
            }
            webViewPool.values.toList().forEach { destroyHolder(it) }
            webViewPool.clear()
        }
    }

    // Sync active tab settings, masking script, and URL/reload triggers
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
        val holder = getOrCreateHolder(activeTab.id, activeTab.isIncognito)
        val settingsChanged = holder.lastAppliedProfileSignature.isNotEmpty()
        val prevSignature = holder.lastAppliedProfileSignature
        configureSettingsAndMasking(holder, profile, state.settings)
        val signatureChanged = settingsChanged && prevSignature != holder.lastAppliedProfileSignature

        val needsLoad = holder.lastLoadedUrl != activeTab.url ||
            holder.lastLoadedReloadNonce != activeTab.reloadNonce ||
            signatureChanged

        if (needsLoad && activeTab.url.isNotBlank()) {
            holder.lastLoadedUrl = activeTab.url
            holder.lastLoadedReloadNonce = activeTab.reloadNonce
            runCatching {
                if (activeTab.isSelfTest) {
                    val html = DeepMaskingScriptBuilder.buildSelfCheckHtml(profile, state.settings.desktopMode)
                    holder.webView.loadDataWithBaseURL(
                        CloakUiState.SELF_TEST_URL,
                        html,
                        "text/html",
                        "UTF-8",
                        null
                    )
                } else {
                    val headers = buildMap {
                        if (profile.layers.navigatorAndLocale) {
                            put("Accept-Language", profile.locale.buildAcceptLanguageHeader())
                        }
                    }
                    holder.webView.loadUrl(activeTab.url, headers)
                }
            }
        }
    }

    // Handle explicit session wipe (cookies, WebStorage, cache, form data)
    LaunchedEffect(state.sessionWipeNonce) {
        if (state.sessionWipeNonce != lastAppliedWipeNonce) {
            lastAppliedWipeNonce = state.sessionWipeNonce
            clearAllWebViewSessionData()
            if (!activeTab.isStartPage) {
                onReload()
            }
        }
    }

    BackHandler(enabled = !state.isAppLocked && !activeTab.isStartPage && activeTab.canGoBack) {
        val holder = webViewPool[activeTab.id]
        if (holder != null && !holder.destroyed.get() && holder.webView.canGoBack()) {
            holder.webView.goBack()
        }
    }

    BackHandler(enabled = !state.isAppLocked && isFindInPageOpen) {
        closeFindInPage()
    }

    BackHandler(enabled = !state.isAppLocked && customView != null) {
        exitFullscreenVideo()
    }

    LaunchedEffect(surfaceBgArgb) {
        webViewPool.values.forEach { holder ->
            if (!holder.destroyed.get()) {
                runCatching { holder.webView.setBackgroundColor(surfaceBgArgb) }
            }
        }
    }

    suspend fun extractActivePageText(): String {
        val holder = webViewPool[activeTab.id]?.takeIf { !it.destroyed.get() } ?: return ""
        return suspendCancellableCoroutine { cont ->
            holder.webView.post {
                runCatching {
                    holder.webView.evaluateJavascript(
                        "(function(){return document.body ? document.body.innerText : '';})()"
                    ) { raw ->
                        if (cont.isActive) {
                            cont.resume(decodeJsStringResult(raw))
                        }
                    }
                }.onFailure {
                    if (cont.isActive) cont.resume("")
                }
            }
        }
    }

    fun triggerReaderMode() {
        val holder = webViewPool[activeTab.id]?.takeIf { !it.destroyed.get() } ?: return
        runCatching {
            holder.webView.evaluateJavascript(buildReaderModeJs(isDarkTheme)) { res ->
                if (decodeJsStringResult(res) == "on") {
                    onShowMessage(readerEnabledMsg)
                }
            }
        }
    }

    suspend fun evaluateJsAsync(webView: WebView, script: String): String =
        suspendCancellableCoroutine { cont ->
            webView.post {
                runCatching {
                    webView.evaluateJavascript(script) { raw ->
                        if (cont.isActive) {
                            cont.resume(decodeJsStringResult(raw))
                        }
                    }
                }.onFailure {
                    if (cont.isActive) cont.resume("")
                }
            }
        }

    fun toggleTranslateToRussian() {
        val tabId = activeTab.id
        if (!isHttpOrHttps(activeTab.url)) return
        val holder = webViewPool[tabId]?.takeIf { !it.destroyed.get() } ?: return
        if (translatingTabId == tabId) return

        val currentlyTranslated = translatedTabs[tabId] == true
        if (currentlyTranslated) {
            runCatching {
                holder.webView.evaluateJavascript(PageTranslatorEngine.buildRestoreOriginalJs()) { raw ->
                    val status = decodeJsStringResult(raw)
                    translatedTabs[tabId] = false
                    if (status == "reload") {
                        runCatching { holder.webView.reload() }
                    }
                    onShowMessage(translateRestoredMsg)
                }
            }
            return
        }

        translatingTabId = tabId
        onShowMessage(translateInProgressMsg)
        coroutineScope.launch {
            try {
                val extractedRaw = evaluateJsAsync(holder.webView, PageTranslatorEngine.buildExtractTextNodesJs())
                val segments = PageTranslatorEngine.parseExtractedSegments(extractedRaw)
                if (segments.isEmpty()) {
                    onShowMessage(translateEmptyMsg)
                    return@launch
                }
                val result = PageTranslatorEngine.translateSegmentsToRussian(segments, state.settings)
                result.onSuccess { translatedMap ->
                    if (translatedMap.isEmpty()) {
                        onShowMessage(translateEmptyMsg)
                    } else if (!holder.destroyed.get()) {
                        val applyScript = PageTranslatorEngine.buildApplyTranslationsJs(translatedMap)
                        val appliedCount = evaluateJsAsync(holder.webView, applyScript).toIntOrNull() ?: 0
                        if (appliedCount > 0) {
                            translatedTabs[tabId] = true
                            onShowMessage(translateDoneMsg)
                        } else {
                            onShowMessage(translateFailedMsg)
                        }
                    }
                }.onFailure {
                    onShowMessage(translateFailedMsg)
                }
            } finally {
                if (translatingTabId == tabId) {
                    translatingTabId = null
                }
            }
        }
    }

    val addressBarAtBottom = state.settings.addressBarAtBottom
    val showPageActions = !activeTab.isStartPage && !activeTab.isSelfTest && activeTab.url.isNotBlank()
    val showBrowserBars = barsVisible || activeTab.isStartPage || isAddressBarFocused || isFindInPageOpen

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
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
                        isDesktopMode = state.settings.desktopMode || activeProfile?.isDesktop == true,
                        tabCount = state.tabs.size,
                        searchEngineName = state.settings.searchEngine.displayName,
                        onAddressChange = { addressFieldValue = it },
                        onFocusChange = { focused -> isAddressBarFocused = focused },
                        onSubmit = {
                            focusManager.clearFocus()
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
                visible = isFindInPageOpen && !activeTab.isStartPage,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                FindInPageBar(
                    query = findQuery,
                    activeMatchOrdinal = findActiveOrdinal,
                    totalMatches = findTotalMatches,
                    onQueryChange = { newQuery ->
                        findQuery = newQuery
                        val holder = webViewPool[activeTab.id]
                        if (holder != null && !holder.destroyed.get()) {
                            if (newQuery.isEmpty()) {
                                findActiveOrdinal = 0
                                findTotalMatches = 0
                                runCatching { holder.webView.clearMatches() }
                            } else {
                                runCatching { holder.webView.findAllAsync(newQuery) }
                            }
                        }
                    },
                    onFindPrev = {
                        webViewPool[activeTab.id]?.takeIf { !it.destroyed.get() }?.let { holder ->
                            runCatching { holder.webView.findNext(false) }
                        }
                    },
                    onFindNext = {
                        webViewPool[activeTab.id]?.takeIf { !it.destroyed.get() }?.let { holder ->
                            runCatching { holder.webView.findNext(true) }
                        }
                    },
                    onClose = { closeFindInPage() }
                )
            }

            if (!activeTab.isStartPage && activeTab.isLoading && activeTab.progress in 1..99) {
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
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                )
            } else {
                Spacer(modifier = Modifier.height(1.dp))
            }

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
                            onAddBookmarkClick = { showAddBookmarkDialog = true },
                            onEditBookmark = { bookmark -> editingBookmark = bookmark },
                            onRemoveBookmark = onRemoveBookmark,
                            onOpenHistory = onOpenHistorySheet,
                            onOpenProfileSheet = onOpenProfileSheet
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

                    else -> {
                        key(activeTab.id, poolRevision) {
                            val holder = remember(activeTab.id, poolRevision) {
                                getOrCreateHolder(activeTab.id, activeTab.isIncognito)
                            }
                            AndroidView(
                                factory = {
                                    (holder.webView.parent as? ViewGroup)?.removeView(holder.webView)
                                    holder.webView
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("masked_webview")
                            )
                        }
                    }
                }

                // Live address bar suggestions dropdown (Bookmarks + History + Google Suggest + .com/.ru/.ai)
                if (isAddressBarFocused) {
                    AddressSuggestionsPanel(
                        query = addressFieldValue.text,
                        bookmarks = state.bookmarks,
                        history = state.history,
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
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = showBrowserBars,
                enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(),
                exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (addressBarAtBottom) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            BrowserTopBar(
                                addressValue = addressFieldValue,
                                isFocused = isAddressBarFocused,
                                isStartPage = activeTab.isStartPage,
                                isIncognito = activeTab.isIncognito,
                                isBookmarked = state.isCurrentUrlBookmarked,
                                isDesktopMode = state.settings.desktopMode || activeProfile?.isDesktop == true,
                                tabCount = state.tabs.size,
                                searchEngineName = state.settings.searchEngine.displayName,
                                onAddressChange = { addressFieldValue = it },
                                onFocusChange = { focused -> isAddressBarFocused = focused },
                                onSubmit = {
                                    focusManager.clearFocus()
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

                    BrowserToolbar(
                        toolbarConfig = state.settings.toolbarButtons,
                        canGoBack = !activeTab.isStartPage && activeTab.canGoBack,
                        canGoForward = !activeTab.isStartPage && activeTab.canGoForward,
                        isStartPage = activeTab.isStartPage,
                        isIncognito = activeTab.isIncognito,
                        showPageActions = showPageActions,
                        isBookmarked = state.isCurrentUrlBookmarked,
                        isDesktopMode = state.settings.desktopMode || activeProfile?.isDesktop == true,
                        isPageTranslated = translatedTabs[activeTab.id] == true,
                        isPageTranslating = translatingTabId == activeTab.id,
                        tabCount = state.tabs.size,
                        aiEnabled = state.settings.aiEnabled,
                        appLockEnabled = state.settings.appLockEnabled,
                        activeProfile = activeProfile,
                        onBack = {
                            val holder = webViewPool[activeTab.id]
                            if (holder != null && !holder.destroyed.get() && holder.webView.canGoBack()) {
                                holder.webView.goBack()
                            }
                        },
                        onForward = {
                            val holder = webViewPool[activeTab.id]
                            if (holder != null && !holder.destroyed.get() && holder.webView.canGoForward()) {
                                holder.webView.goForward()
                            }
                        },
                        onHome = onOpenStartPage,
                        onToggleBookmark = onToggleBookmark,
                        onOpenAiSheet = { showAiSheet = true },
                        onHistory = onOpenHistorySheet,
                        onOpenTabs = onOpenTabsSheet,
                        onOpenProfileSheet = onOpenProfileSheet,
                        onOpenProfilesTab = onOpenProfilesTab,
                        onOpenSettingsTab = onOpenSettings,
                        onToggleTranslateRu = { toggleTranslateToRussian() },
                        onToggleReaderMode = { triggerReaderMode() },
                        onFindInPage = {
                            barsVisible = true
                            isFindInPageOpen = true
                        },
                        onSharePage = { shareUrl(activeTab.url, activeTab.title) },
                        onNewTab = onNewTab,
                        onNewIncognitoTab = onNewIncognitoTab,
                        onToggleDesktopMode = { onDesktopModeToggle(!state.settings.desktopMode) },
                        onLockApp = onLockApp
                    )
                }
            }
        }

        // Fullscreen video overlay (onShowCustomView)
        val activeFullscreenView = customView
        if (activeFullscreenView != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .testTag("fullscreen_video_container")
            ) {
                AndroidView(
                    factory = {
                        (activeFullscreenView.parent as? ViewGroup)?.removeView(activeFullscreenView)
                        activeFullscreenView.layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        activeFullscreenView
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    // Long-press link / image context menu
    val currentTarget = contextMenuTarget
    if (currentTarget != null) {
        WebContextMenuDialog(
            target = currentTarget,
            onOpenNewTab = { url -> onOpenNewTabWithUrl(url) },
            onCopyLink = { url ->
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                clipboard?.setPrimaryClip(ClipData.newPlainText("CloakWeb URL", url))
                onShowMessage(linkCopiedMsg)
            },
            onDownload = { url ->
                val ua = webViewPool[activeTab.id]?.takeIf { !it.destroyed.get() }?.webView?.settings?.userAgentString
                enqueueSystemDownload(url, ua, null, if (currentTarget.isImage) "image/*" else null)
            },
            onShare = { url -> shareUrl(url) },
            onDismiss = { contextMenuTarget = null }
        )
    }

    // Built-in AI Assistant ModalBottomSheet
    if (showAiSheet) {
        AiAssistantSheet(
            activeTab = activeTab,
            settings = state.settings,
            onExtractPageText = { extractActivePageText() },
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
}

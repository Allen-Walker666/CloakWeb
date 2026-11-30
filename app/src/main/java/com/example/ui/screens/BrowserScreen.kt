package com.example.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.ScriptHandler
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.example.R
import com.example.data.DeepMaskingScriptBuilder
import com.example.data.DeviceProfile
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.CloakUiState

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(
    state: CloakUiState,
    onAddressBarChange: (String) -> Unit,
    onNavigateInput: (String) -> Unit,
    onOpenSelfTest: () -> Unit,
    onReload: () -> Unit,
    onWipeSession: () -> Unit,
    onOpenProfileSheet: () -> Unit,
    onNavigationStateChange: (String?, Boolean, Int, Boolean, Boolean) -> Unit,
    onDocumentStartSupported: (Boolean) -> Unit,
    onBlockedUrl: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val activeProfile = state.activeProfile

    val currentProfile by rememberUpdatedState(activeProfile)
    val currentNavCallback by rememberUpdatedState(onNavigationStateChange)
    val currentBlockedCallback by rememberUpdatedState(onBlockedUrl)

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var scriptHandler by remember { mutableStateOf<ScriptHandler?>(null) }
    var lastAppliedWipeNonce by remember { mutableStateOf(state.sessionWipeNonce) }

    val webView = remember(context) {
        WebView.setWebContentsDebuggingEnabled(false)
        WebView(context).apply {
            setBackgroundColor(android.graphics.Color.parseColor("#0B0E14"))
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                allowFileAccess = false
                allowContentAccess = false
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                setSupportMultipleWindows(false)
                builtInZoomControls = true
                displayZoomControls = false
                loadWithOverviewMode = true
                useWideViewPort = true
            }
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val uri = request?.url ?: return true
                    val scheme = uri.scheme?.lowercase()
                    if (scheme != "https" && scheme != "http") {
                        currentBlockedCallback()
                        return true
                    }
                    return false
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    super.onPageStarted(view, url, favicon)
                    val profile = currentProfile
                    if (view != null && profile != null) {
                        val js = DeepMaskingScriptBuilder.buildInjectionScript(profile)
                        view.evaluateJavascript(js, null)
                    }
                    currentNavCallback(
                        url,
                        true,
                        15,
                        view?.canGoBack() == true,
                        view?.canGoForward() == true
                    )
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    currentNavCallback(
                        url,
                        false,
                        100,
                        view?.canGoBack() == true,
                        view?.canGoForward() == true
                    )
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onPermissionRequest(request: PermissionRequest?) {
                    // Block WebRTC camera/microphone enumeration requests by default
                    request?.deny()
                }

                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    currentNavCallback(
                        view?.url,
                        newProgress < 100,
                        newProgress,
                        view?.canGoBack() == true,
                        view?.canGoForward() == true
                    )
                }
            }
        }
    }

    LaunchedEffect(webView) {
        webViewRef = webView
        onDocumentStartSupported(
            WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
        )
    }

    DisposableEffect(webView) {
        onDispose {
            runCatching { scriptHandler?.remove() }
            scriptHandler = null
            webView.stopLoading()
            webView.destroy()
        }
    }

    // Apply document-start masking script + UA + reload/load target whenever profile or action nonce changes
    LaunchedEffect(
        activeProfile,
        state.isSelfTestMode,
        state.browserUrl,
        state.browserActionNonce
    ) {
        val profile = activeProfile ?: return@LaunchedEffect
        val wv = webViewRef ?: return@LaunchedEffect

        // 1. Update User-Agent at WebView HTTP level
        wv.settings.userAgentString = if (profile.layers.navigatorAndLocale) {
            profile.userAgent
        } else {
            WebSettings.getDefaultUserAgent(context)
        }

        // 2. Attach document-start JS injection when supported by the AndroidX WebKit provider
        runCatching { scriptHandler?.remove() }
        scriptHandler = null
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            val injectionScript = DeepMaskingScriptBuilder.buildInjectionScript(profile)
            runCatching {
                scriptHandler = WebViewCompat.addDocumentStartJavaScript(
                    wv,
                    injectionScript,
                    setOf("*")
                )
            }
        }

        // 3. Load embedded self-test page or external HTTPS URL with Accept-Language header
        if (state.isSelfTestMode) {
            val html = DeepMaskingScriptBuilder.buildSelfCheckHtml(profile)
            wv.loadDataWithBaseURL(
                CloakUiState.SELF_TEST_URL,
                html,
                "text/html",
                "UTF-8",
                null
            )
        } else {
            val headers = buildMap {
                if (profile.layers.navigatorAndLocale) {
                    put("Accept-Language", profile.locale.languages.joinToString(","))
                }
            }
            wv.loadUrl(state.browserUrl, headers)
        }
    }

    // Handle explicit session wipe (cookies, storage, cache, history)
    LaunchedEffect(state.sessionWipeNonce) {
        if (state.sessionWipeNonce != lastAppliedWipeNonce) {
            lastAppliedWipeNonce = state.sessionWipeNonce
            CookieManager.getInstance().apply {
                removeAllCookies(null)
                flush()
            }
            WebStorage.getInstance().deleteAllData()
            webViewRef?.apply {
                clearCache(true)
                clearFormData()
                clearHistory()
            }
            onReload()
        }
    }

    BackHandler(enabled = state.canGoBack) {
        webViewRef?.goBack()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        BrowserAddressBar(
            addressText = state.addressBarText,
            activeProfile = activeProfile,
            isSelfTestMode = state.isSelfTestMode,
            onAddressChange = onAddressBarChange,
            onSubmit = {
                focusManager.clearFocus()
                onNavigateInput(state.addressBarText)
            },
            onReload = onReload,
            onOpenProfileSheet = onOpenProfileSheet
        )

        BrowserQuickBar(
            isSelfTestMode = state.isSelfTestMode,
            documentStartSupported = state.documentStartSupported,
            onOpenSelfTest = onOpenSelfTest,
            onNavigatePreset = { url ->
                focusManager.clearFocus()
                onNavigateInput(url)
            }
        )

        if (state.isLoadingPage && state.loadProgress in 1..99) {
            LinearProgressIndicator(
                progress = { state.loadProgress / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp),
                color = MaterialTheme.colorScheme.primary,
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
            AndroidView(
                factory = { webView },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("masked_webview")
            )
        }

        BrowserControlBar(
            canGoBack = state.canGoBack,
            canGoForward = state.canGoForward,
            activeProfile = activeProfile,
            onBack = { webViewRef?.goBack() },
            onForward = { webViewRef?.goForward() },
            onSelfTest = onOpenSelfTest,
            onWipe = onWipeSession,
            onOpenProfileSheet = onOpenProfileSheet
        )
    }
}

@Composable
private fun BrowserAddressBar(
    addressText: String,
    activeProfile: DeviceProfile?,
    isSelfTestMode: Boolean,
    onAddressChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onReload: () -> Unit,
    onOpenProfileSheet: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(
                1.dp,
                if (isSelfTestMode) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                }
            ),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isSelfTestMode) Icons.Rounded.Shield else Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (addressText.isEmpty()) {
                        Text(
                            text = stringResource(R.string.browser_url_placeholder),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = addressText,
                        onValueChange = onAddressChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Go
                        ),
                        keyboardActions = KeyboardActions(onGo = { onSubmit() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("browser_url_input")
                    )
                }
                IconButton(
                    onClick = onReload,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("browser_reload_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.browser_reload_cd),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (activeProfile != null) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                modifier = Modifier
                    .height(48.dp)
                    .clickable(onClick = onOpenProfileSheet)
                    .testTag("browser_profile_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = activeProfile.locale.flag,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "${activeProfile.layers.activeCount}/8",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun BrowserQuickBar(
    isSelfTestMode: Boolean,
    documentStartSupported: Boolean,
    onOpenSelfTest: () -> Unit,
    onNavigatePreset: (String) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item(key = "engine_badge") {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Text(
                    text = if (documentStartSupported) {
                        stringResource(R.string.browser_injection_doc_start)
                    } else {
                        stringResource(R.string.browser_injection_fallback)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
        }

        item(key = "preset_selftest") {
            AssistChip(
                onClick = onOpenSelfTest,
                label = { Text(stringResource(R.string.browser_shortcut_selftest)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Fingerprint,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = if (isSelfTestMode) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    labelColor = if (isSelfTestMode) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    leadingIconContentColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.testTag("shortcut_selftest")
            )
        }

        item(key = "preset_browserleaks") {
            AssistChip(
                onClick = { onNavigatePreset("https://browserleaks.com/javascript") },
                label = { Text(stringResource(R.string.browser_shortcut_browserleaks)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                modifier = Modifier.testTag("shortcut_browserleaks")
            )
        }

        item(key = "preset_amiunique") {
            AssistChip(
                onClick = { onNavigatePreset("https://amiunique.org/fingerprint") },
                label = { Text(stringResource(R.string.browser_shortcut_amiunique)) },
                modifier = Modifier.testTag("shortcut_amiunique")
            )
        }

        item(key = "preset_webrtc") {
            AssistChip(
                onClick = { onNavigatePreset("https://browserleaks.com/webrtc") },
                label = { Text(stringResource(R.string.browser_shortcut_ip)) },
                modifier = Modifier.testTag("shortcut_webrtc")
            )
        }
    }
}

@Composable
private fun BrowserControlBar(
    canGoBack: Boolean,
    canGoForward: Boolean,
    activeProfile: DeviceProfile?,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onSelfTest: () -> Unit,
    onWipe: () -> Unit,
    onOpenProfileSheet: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    enabled = canGoBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("browser_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.browser_back_cd)
                    )
                }
                IconButton(
                    onClick = onForward,
                    enabled = canGoForward,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("browser_forward_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = stringResource(R.string.browser_forward_cd)
                    )
                }
            }

            if (activeProfile != null) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(horizontal = 6.dp)
                        .clickable(onClick = onOpenProfileSheet)
                        .testTag("browser_bottom_profile_pill")
                ) {
                    Text(
                        text = "${activeProfile.label} • ${activeProfile.locale.countryCode}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onSelfTest,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("browser_selftest_icon")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Fingerprint,
                        contentDescription = stringResource(R.string.profiles_run_self_test),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = onWipe,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("browser_wipe_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CleaningServices,
                        contentDescription = stringResource(R.string.browser_wipe_cd),
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
        }
    }
}

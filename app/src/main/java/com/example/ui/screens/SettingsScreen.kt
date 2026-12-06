package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.AiProvider
import com.example.data.AppAccentColor
import com.example.data.AppThemeMode
import com.example.data.BrowserSettings
import com.example.data.DeviceProfile
import com.example.data.InstalledExtensionItem
import com.example.data.LanguagePreferences
import com.example.data.SearchEngine
import com.example.data.StartWidgetType
import com.example.data.ToolbarButtonType
import com.example.data.UiScaleMode
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.MaskingLayerType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.charset.StandardCharsets

@Composable
fun SettingsScreen(
    settings: BrowserSettings,
    activeProfile: DeviceProfile?,
    historyCount: Int,
    documentStartSupported: Boolean,
    installedExtensions: List<InstalledExtensionItem>,
    isLoadingExtensions: Boolean,
    isInstallingExtension: Boolean,
    installingExtensionUrl: String? = null,
    extensionActionId: String?,
    extensionError: String?,
    initialExpandedCategory: SettingsCategory = SettingsCategory.APPEARANCE,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onAccentColorChange: (AppAccentColor) -> Unit,
    onUiScaleChange: (UiScaleMode) -> Unit,
    onOpenWallpaperGallery: () -> Unit,
    onToolbarOpacityChange: (Float) -> Unit,
    onToggleStartWidget: (StartWidgetType, Boolean) -> Unit,
    onMoveStartWidget: (StartWidgetType, Int) -> Unit,
    onWeatherCityChange: (String) -> Unit,
    onAddressBarBottomChange: (Boolean) -> Unit,
    onToggleToolbarButton: (ToolbarButtonType, Boolean) -> Unit,
    onForceDarkWebChange: (Boolean) -> Unit,
    onHideInRecentsChange: (Boolean) -> Unit,
    onAutoDetectCountryOnLaunchChange: (Boolean) -> Unit,
    onEnableAppLockWithPin: (String) -> Boolean,
    onUpdateAppLockPin: (String) -> Boolean,
    onDisableAppLock: () -> Unit,
    onBiometricLockChange: (Boolean) -> Unit,
    onAiEnabledChange: (Boolean) -> Unit,
    onAiProviderChange: (AiProvider) -> Unit,
    onGeminiApiKeyChange: (String) -> Unit,
    onAiModelChange: (String) -> Unit,
    onAiBaseUrlChange: (String) -> Boolean,
    onOpenAiBaseUrlChange: (String) -> Boolean,
    onOpenAiApiKeyChange: (String) -> Unit,
    onOpenAiModelChange: (String) -> Unit,
    onBuildBackupJson: () -> String,
    onImportBackupJson: (String) -> Boolean,
    onSearchEngineChange: (SearchEngine) -> Unit,
    onDesktopModeChange: (Boolean) -> Unit,
    onOpenLinksInAppsChange: (Boolean) -> Unit,
    onAdBlockChange: (Boolean) -> Unit,
    onJavaScriptChange: (Boolean) -> Unit,
    onBlockAutoplayChange: (Boolean) -> Unit,
    onTextZoomChange: (Int) -> Unit,
    onAutoWipeChange: (Boolean) -> Unit,
    onBlockThirdPartyCookiesChange: (Boolean) -> Unit,
    onDefaultWebRtcChange: (Boolean) -> Unit,
    onBlockGeolocationChange: (Boolean) -> Unit,
    onToggleLayer: (MaskingLayerType, Boolean) -> Unit,
    onCanvasNoiseChange: (Float) -> Unit,
    onRectsNoiseChange: (Float) -> Unit,
    onRerollNoise: () -> Unit,
    onOpenHistory: () -> Unit,
    onWipeNow: () -> Unit,
    onRunSelfTest: () -> Unit,
    onRefreshExtensions: () -> Unit,
    onInstallExtensionFromUrl: (String) -> Unit,
    onOpenFirefoxAddonsCatalog: () -> Unit,
    onOpenExtensionOptions: (InstalledExtensionItem) -> Unit,
    onPickXpiFile: () -> Unit,
    onToggleExtensionEnabled: (String, Boolean) -> Unit,
    onUninstallExtension: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    isCheckingUpdates: Boolean = false,
    onCheckUpdates: () -> Unit = {},
    onBack: () -> Unit = {},
    onExternalActivityLaunch: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val backupExportSuccessMsg = stringResource(R.string.settings_backup_export_success)
    val backupExportErrorMsg = stringResource(R.string.settings_backup_export_error)
    val backupImportErrorMsg = stringResource(R.string.settings_backup_import_error)
    val biometricSupported = remember(context) { isBiometricAvailable(context) }

    // 5 collapsible accordion categories: first category (Appearance) expanded by default,
    // or Extensions expanded when navigated via the browser's Extensions menu item.
    val expandedMap = remember(initialExpandedCategory) {
        mutableStateMapOf(
            SettingsCategory.APPEARANCE to (initialExpandedCategory == SettingsCategory.APPEARANCE),
            SettingsCategory.BROWSER to (initialExpandedCategory == SettingsCategory.BROWSER),
            SettingsCategory.PRIVACY to (initialExpandedCategory == SettingsCategory.PRIVACY),
            SettingsCategory.EXTENSIONS to (initialExpandedCategory == SettingsCategory.EXTENSIONS),
            SettingsCategory.AI to (initialExpandedCategory == SettingsCategory.AI)
        )
    }

    var extensionsFetchedOnce by remember { mutableStateOf(false) }
    val isExtensionsExpanded = expandedMap[SettingsCategory.EXTENSIONS] == true
    LaunchedEffect(isExtensionsExpanded) {
        if (isExtensionsExpanded && !extensionsFetchedOnce) {
            extensionsFetchedOnce = true
            onRefreshExtensions()
        }
    }

    var showPinSetupDialog by remember { mutableStateOf(false) }
    var isChangingExistingPin by remember { mutableStateOf(false) }

    // SAF JSON Backup Export
    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val json = onBuildBackupJson()
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(StandardCharsets.UTF_8))
                        stream.flush()
                    } ?: error("Cannot open output stream")
                }.isSuccess
            }
            onShowMessage(if (ok) backupExportSuccessMsg else backupExportErrorMsg)
        }
    }

    // SAF JSON Backup Import
    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val rawJson = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        stream.bufferedReader(StandardCharsets.UTF_8).readText()
                    }
                }.getOrNull()
            }
            if (rawJson.isNullOrBlank()) {
                onShowMessage(backupImportErrorMsg)
            } else {
                onImportBackupJson(rawJson)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "settings_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.browser_back_cd)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.settings_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = stringResource(R.string.settings_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Category 1: Appearance & Panels (expanded by default)
            item(key = "cat_appearance") {
                val expanded = expandedMap[SettingsCategory.APPEARANCE] == true
                SettingsAccordionCard(
                    icon = Icons.Rounded.ColorLens,
                    title = stringResource(R.string.settings_cat_appearance_title),
                    subtitle = stringResource(R.string.settings_cat_appearance_desc),
                    expanded = expanded,
                    testTag = "settings_accordion_appearance",
                    onToggle = { expandedMap[SettingsCategory.APPEARANCE] = !expanded }
                ) {
                    AppearanceCategoryContent(
                        settings = settings,
                        onThemeModeChange = onThemeModeChange,
                        onAccentColorChange = onAccentColorChange,
                        onUiScaleChange = onUiScaleChange,
                        onOpenWallpaperGallery = onOpenWallpaperGallery,
                        onToolbarOpacityChange = onToolbarOpacityChange,
                        onToggleStartWidget = onToggleStartWidget,
                        onMoveStartWidget = onMoveStartWidget,
                        onWeatherCityChange = onWeatherCityChange,
                        onAddressBarBottomChange = onAddressBarBottomChange,
                        onToggleToolbarButton = onToggleToolbarButton,
                        onForceDarkWebChange = onForceDarkWebChange,
                        onShowMessage = onShowMessage
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    val targetLanguage by LanguagePreferences.targetLanguageFlow.collectAsState()
                    val resolvedTargetLang = remember(targetLanguage) {
                        LanguagePreferences.getTargetLanguage(context)
                    }
                    var showTargetLanguageDialog by remember { mutableStateOf(false) }

                    if (showTargetLanguageDialog) {
                        LanguageSelectionDialog(
                            initialLanguage = resolvedTargetLang,
                            title = stringResource(R.string.settings_target_language_title),
                            subtitle = stringResource(R.string.settings_target_language_desc),
                            confirmButtonText = stringResource(R.string.settings_target_language_save),
                            allowDismiss = true,
                            onDismissRequest = { showTargetLanguageDialog = false },
                            onLanguageSelected = { newLang ->
                                LanguagePreferences.setTargetLanguage(context, newLang)
                                showTargetLanguageDialog = false
                            }
                        )
                    }

                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showTargetLanguageDialog = true }
                            .testTag("settings_target_language_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Translate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_target_language_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = LanguagePreferences.getLanguageDisplayName(resolvedTargetLang),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Category 2: Browser & Navigation
            item(key = "cat_browser") {
                val expanded = expandedMap[SettingsCategory.BROWSER] == true
                SettingsAccordionCard(
                    icon = Icons.Rounded.Public,
                    title = stringResource(R.string.settings_cat_browser_title),
                    subtitle = stringResource(R.string.settings_cat_browser_desc),
                    expanded = expanded,
                    testTag = "settings_accordion_browser",
                    onToggle = { expandedMap[SettingsCategory.BROWSER] = !expanded }
                ) {
                    BrowserCategoryContent(
                        settings = settings,
                        onSearchEngineChange = onSearchEngineChange,
                        onDesktopModeChange = onDesktopModeChange,
                        onOpenLinksInAppsChange = onOpenLinksInAppsChange,
                        onAdBlockChange = onAdBlockChange,
                        onJavaScriptChange = onJavaScriptChange,
                        onBlockAutoplayChange = onBlockAutoplayChange,
                        onTextZoomChange = onTextZoomChange
                    )
                }
            }

            // Category 3: Privacy & Anti-Detect
            item(key = "cat_privacy") {
                val expanded = expandedMap[SettingsCategory.PRIVACY] == true
                SettingsAccordionCard(
                    icon = Icons.Rounded.Shield,
                    title = stringResource(R.string.settings_cat_privacy_title),
                    subtitle = stringResource(R.string.settings_cat_privacy_desc),
                    badgeText = activeProfile?.let { "${it.layers.activeCount}/8" },
                    expanded = expanded,
                    testTag = "settings_accordion_privacy",
                    onToggle = { expandedMap[SettingsCategory.PRIVACY] = !expanded }
                ) {
                    PrivacyCategoryContent(
                        settings = settings,
                        activeProfile = activeProfile,
                        historyCount = historyCount,
                        documentStartSupported = documentStartSupported,
                        biometricSupported = biometricSupported,
                        onHideInRecentsChange = onHideInRecentsChange,
                        onAutoDetectCountryOnLaunchChange = onAutoDetectCountryOnLaunchChange,
                        onOpenPinSetup = { changing ->
                            isChangingExistingPin = changing
                            showPinSetupDialog = true
                        },
                        onDisableAppLock = onDisableAppLock,
                        onBiometricLockChange = onBiometricLockChange,
                        onAutoWipeChange = onAutoWipeChange,
                        onBlockThirdPartyCookiesChange = onBlockThirdPartyCookiesChange,
                        onDefaultWebRtcChange = onDefaultWebRtcChange,
                        onBlockGeolocationChange = onBlockGeolocationChange,
                        onToggleLayer = onToggleLayer,
                        onCanvasNoiseChange = onCanvasNoiseChange,
                        onRectsNoiseChange = onRectsNoiseChange,
                        onRerollNoise = onRerollNoise,
                        onOpenHistory = onOpenHistory,
                        onWipeNow = onWipeNow,
                        onRunSelfTest = onRunSelfTest,
                        onExportBackup = {
                            onExternalActivityLaunch()
                            exportBackupLauncher.launch("cloakweb_backup.json")
                        },
                        onImportBackup = {
                            onExternalActivityLaunch()
                            importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        onShowMessage = onShowMessage
                    )
                }
            }

            // Category 4: Extensions (.xpi)
            item(key = "cat_extensions") {
                val expanded = expandedMap[SettingsCategory.EXTENSIONS] == true
                val countBadge = if (installedExtensions.isNotEmpty()) {
                    stringResource(R.string.settings_ext_count_badge, installedExtensions.size)
                } else {
                    null
                }
                SettingsAccordionCard(
                    icon = Icons.Rounded.Extension,
                    title = stringResource(R.string.settings_cat_extensions_title),
                    subtitle = stringResource(R.string.settings_cat_extensions_desc),
                    badgeText = countBadge,
                    expanded = expanded,
                    testTag = "settings_accordion_extensions",
                    onToggle = { expandedMap[SettingsCategory.EXTENSIONS] = !expanded }
                ) {
                    ExtensionsCategoryContent(
                        extensions = installedExtensions,
                        isLoading = isLoadingExtensions,
                        isInstalling = isInstallingExtension,
                        installingUrl = installingExtensionUrl,
                        busyExtensionId = extensionActionId,
                        errorMessage = extensionError,
                        onInstallFromUrl = onInstallExtensionFromUrl,
                        onOpenFirefoxAddonsCatalog = onOpenFirefoxAddonsCatalog,
                        onPickXpiFile = onPickXpiFile,
                        onRefresh = onRefreshExtensions,
                        onOpenExtensionOptions = onOpenExtensionOptions,
                        onToggleEnabled = onToggleExtensionEnabled,
                        onUninstall = onUninstallExtension
                    )
                }
            }

            // Category 5: AI Assistant
            item(key = "cat_ai") {
                val expanded = expandedMap[SettingsCategory.AI] == true
                SettingsAccordionCard(
                    icon = Icons.Rounded.AutoAwesome,
                    title = stringResource(R.string.settings_cat_ai_title),
                    subtitle = stringResource(R.string.settings_cat_ai_desc),
                    expanded = expanded,
                    testTag = "settings_accordion_ai",
                    onToggle = { expandedMap[SettingsCategory.AI] = !expanded }
                ) {
                    AiCategoryContent(
                        settings = settings,
                        onAiEnabledChange = onAiEnabledChange,
                        onAiProviderChange = onAiProviderChange,
                        onGeminiApiKeyChange = onGeminiApiKeyChange,
                        onAiModelChange = onAiModelChange,
                        onAiBaseUrlChange = onAiBaseUrlChange,
                        onOpenAiBaseUrlChange = onOpenAiBaseUrlChange,
                        onOpenAiApiKeyChange = onOpenAiApiKeyChange,
                        onOpenAiModelChange = onOpenAiModelChange,
                        onShowMessage = onShowMessage
                    )
                }
            }

            // Build Version Footer
            item(key = "settings_app_version") {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .testTag("settings_version_info")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(
                                R.string.settings_version_footer,
                                BuildConfig.VERSION_NAME,
                                BuildConfig.VERSION_CODE
                            ),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.settings_version_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = onCheckUpdates,
                            enabled = !isCheckingUpdates,
                            modifier = Modifier.testTag("settings_check_updates_button")
                        ) {
                            if (isCheckingUpdates) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.SystemUpdate,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isCheckingUpdates) {
                                    stringResource(R.string.settings_checking_updates)
                                } else {
                                    stringResource(R.string.settings_check_updates_btn)
                                }
                            )
                        }
                    }
                }
            }

            item(key = "settings_bottom_spacer") {
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    if (showPinSetupDialog) {
        PinSetupDialog(
            isChangingPin = isChangingExistingPin,
            onSavePin = { pin ->
                if (isChangingExistingPin) {
                    onUpdateAppLockPin(pin)
                } else {
                    onEnableAppLockWithPin(pin)
                }
            },
            onDismiss = { showPinSetupDialog = false }
        )
    }
}

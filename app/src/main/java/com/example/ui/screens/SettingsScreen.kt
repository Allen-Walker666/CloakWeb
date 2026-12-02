package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.AiModelOption
import com.example.data.AiProvider
import com.example.data.AppAccentColor
import com.example.data.AppThemeMode
import com.example.data.BrowserSettings
import com.example.data.DeepMaskingScriptBuilder
import com.example.data.DeviceProfile
import com.example.data.SearchEngine
import com.example.data.StartPageWallpaper
import com.example.data.StartWidgetType
import com.example.data.StartWidgetsConfig
import com.example.data.ToolbarButtonType
import com.example.data.UiScaleMode
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.accentSwatchColor
import com.example.ui.theme.isCloakDarkTheme
import com.example.viewmodel.MaskingLayerType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.charset.StandardCharsets
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: BrowserSettings,
    activeProfile: DeviceProfile?,
    historyCount: Int,
    documentStartSupported: Boolean,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onAccentColorChange: (AppAccentColor) -> Unit,
    onUiScaleChange: (UiScaleMode) -> Unit,
    onOpenWallpaperGallery: () -> Unit,
    onToggleStartWidget: (StartWidgetType, Boolean) -> Unit,
    onMoveStartWidget: (StartWidgetType, Int) -> Unit,
    onWeatherCityChange: (String) -> Unit,
    onNewsRssUrlChange: (String) -> Boolean,
    onAddressBarBottomChange: (Boolean) -> Unit,
    onHideBottomNavOnWebChange: (Boolean) -> Unit,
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
    onTextZoomChange: (Int) -> Unit,
    onAutoWipeChange: (Boolean) -> Unit,
    onBlockThirdPartyCookiesChange: (Boolean) -> Unit,
    onDefaultWebRtcChange: (Boolean) -> Unit,
    onToggleLayer: (MaskingLayerType, Boolean) -> Unit,
    onCanvasNoiseChange: (Float) -> Unit,
    onRectsNoiseChange: (Float) -> Unit,
    onRerollNoise: () -> Unit,
    onOpenHistory: () -> Unit,
    onWipeNow: () -> Unit,
    onRunSelfTest: () -> Unit,
    onShowMessage: (String) -> Unit,
    onExternalActivityLaunch: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val copiedJsMsg = stringResource(R.string.masking_copied_js)
    val copiedJsonMsg = stringResource(R.string.masking_copied_json)
    val backupExportSuccessMsg = stringResource(R.string.settings_backup_export_success)
    val backupExportErrorMsg = stringResource(R.string.settings_backup_export_error)
    val backupImportErrorMsg = stringResource(R.string.settings_backup_import_error)
    val aiBaseUrlInvalidMsg = stringResource(R.string.settings_ai_base_url_invalid)
    val aiSavedMsg = stringResource(R.string.settings_ai_base_url_saved)
    val rssInvalidMsg = stringResource(R.string.settings_news_rss_invalid)
    val widgetsSavedMsg = stringResource(R.string.settings_news_rss_saved)

    val isDark = isCloakDarkTheme(settings.themeMode)
    val biometricSupported = remember(context) { isBiometricAvailable(context) }

    // Closed by default so Settings stays clean and approachable as a mobile browser
    var advancedExpanded by rememberSaveable { mutableStateOf(false) }
    var showPinSetupDialog by remember { mutableStateOf(false) }
    var isChangingExistingPin by remember { mutableStateOf(false) }

    // Local draft fields for Gemini & OpenAI-compatible AI settings
    var apiKeyDraft by remember { mutableStateOf(settings.geminiApiKey) }
    var apiKeyVisible by remember { mutableStateOf(false) }
    var baseUrlDraft by remember { mutableStateOf(settings.aiBaseUrl) }
    var baseUrlError by remember { mutableStateOf<String?>(null) }

    var openAiBaseUrlDraft by remember { mutableStateOf(settings.openAiBaseUrl) }
    var openAiBaseUrlError by remember { mutableStateOf<String?>(null) }
    var openAiKeyDraft by remember { mutableStateOf(settings.openAiApiKey) }
    var openAiKeyVisible by remember { mutableStateOf(false) }
    var openAiModelDraft by remember { mutableStateOf(settings.openAiModel) }

    // Local draft fields for Start Page Widgets (Weather City & News RSS)
    val normalizedWidgets = remember(settings.startWidgets) { settings.startWidgets.normalized() }
    var weatherCityDraft by remember { mutableStateOf(normalizedWidgets.weatherCity) }
    var newsRssDraft by remember { mutableStateOf(normalizedWidgets.newsRssUrl) }
    var newsRssError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(settings.geminiApiKey) {
        if (apiKeyDraft != settings.geminiApiKey) {
            apiKeyDraft = settings.geminiApiKey
        }
    }
    LaunchedEffect(settings.aiBaseUrl) {
        if (baseUrlDraft != settings.aiBaseUrl) {
            baseUrlDraft = settings.aiBaseUrl
        }
    }
    LaunchedEffect(settings.openAiBaseUrl) {
        if (openAiBaseUrlDraft != settings.openAiBaseUrl) {
            openAiBaseUrlDraft = settings.openAiBaseUrl
        }
    }
    LaunchedEffect(settings.openAiApiKey) {
        if (openAiKeyDraft != settings.openAiApiKey) {
            openAiKeyDraft = settings.openAiApiKey
        }
    }
    LaunchedEffect(settings.openAiModel) {
        if (openAiModelDraft != settings.openAiModel) {
            openAiModelDraft = settings.openAiModel
        }
    }
    LaunchedEffect(normalizedWidgets.weatherCity) {
        if (weatherCityDraft != normalizedWidgets.weatherCity) {
            weatherCityDraft = normalizedWidgets.weatherCity
        }
    }
    LaunchedEffect(normalizedWidgets.newsRssUrl) {
        if (newsRssDraft != normalizedWidgets.newsRssUrl) {
            newsRssDraft = normalizedWidgets.newsRssUrl
        }
    }

    // SAF Launchers for JSON Backup Export & Import
    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val json = onBuildBackupJson()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(StandardCharsets.UTF_8))
                        out.flush()
                    } ?: error("Cannot open output stream")
                }.isSuccess
            }
            onShowMessage(if (ok) backupExportSuccessMsg else backupExportErrorMsg)
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val content = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(StandardCharsets.UTF_8)?.use {
                        it.readText()
                    }
                }.getOrNull()
            }
            if (content.isNullOrBlank()) {
                onShowMessage(backupImportErrorMsg)
            } else {
                onImportBackupJson(content)
            }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "settings_header") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.settings_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // ---- Section 1: Appearance ----
            item(key = "section_appearance") {
                Text(
                    text = stringResource(R.string.settings_section_appearance),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            item(key = "setting_theme_mode") {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DarkMode,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.settings_theme_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppThemeMode.entries.forEach { mode ->
                                val labelRes = when (mode) {
                                    AppThemeMode.DARK_EMERALD -> R.string.settings_theme_dark
                                    AppThemeMode.AMOLED -> R.string.settings_theme_amoled
                                    AppThemeMode.LIGHT -> R.string.settings_theme_light
                                    AppThemeMode.SYSTEM -> R.string.settings_theme_system
                                }
                                FilterChip(
                                    selected = settings.themeMode == mode,
                                    onClick = { onThemeModeChange(mode) },
                                    label = { Text(stringResource(labelRes)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.testTag("theme_mode_${mode.id}")
                                )
                            }
                        }
                    }
                }
            }

            item(key = "setting_accent_color") {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ColorLens,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.settings_accent_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppAccentColor.entries.forEach { accent ->
                                val labelRes = when (accent) {
                                    AppAccentColor.EMERALD -> R.string.settings_accent_emerald
                                    AppAccentColor.BLUE -> R.string.settings_accent_blue
                                    AppAccentColor.PURPLE -> R.string.settings_accent_purple
                                    AppAccentColor.AMBER -> R.string.settings_accent_amber
                                }
                                val swatch = accentSwatchColor(accent, isDark)
                                FilterChip(
                                    selected = settings.accentColor == accent,
                                    onClick = { onAccentColorChange(accent) },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(swatch)
                                                .border(
                                                    1.dp,
                                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f),
                                                    CircleShape
                                                )
                                        )
                                    },
                                    label = { Text(stringResource(labelRes)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.testTag("accent_color_${accent.id}")
                                )
                            }
                        }
                    }
                }
            }

            item(key = "setting_ui_scale") {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AspectRatio,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.settings_ui_scale_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "${settings.uiScale.percent}%",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            UiScaleMode.entries.forEach { scale ->
                                val labelRes = when (scale) {
                                    UiScaleMode.COMPACT -> R.string.settings_ui_scale_compact
                                    UiScaleMode.STANDARD -> R.string.settings_ui_scale_standard
                                    UiScaleMode.LARGE -> R.string.settings_ui_scale_large
                                }
                                FilterChip(
                                    selected = settings.uiScale == scale,
                                    onClick = { onUiScaleChange(scale) },
                                    label = { Text(stringResource(labelRes)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.testTag("ui_scale_${scale.id}")
                                )
                            }
                        }
                    }
                }
            }

            item(key = "setting_wallpaper_gallery_entry") {
                val wallpaperLabelRes = when (settings.startPageWallpaper) {
                    StartPageWallpaper.CLEAN -> R.string.settings_wallpaper_clean
                    StartPageWallpaper.AMOLED_BLACK -> R.string.settings_wallpaper_amoled
                    StartPageWallpaper.COSMOS -> R.string.settings_wallpaper_cosmos
                    StartPageWallpaper.AURORA -> R.string.settings_wallpaper_aurora
                    StartPageWallpaper.SUNSET -> R.string.settings_wallpaper_sunset
                    StartPageWallpaper.GRAPHITE -> R.string.settings_wallpaper_graphite
                    StartPageWallpaper.BING_DAILY -> R.string.settings_wallpaper_bing
                    StartPageWallpaper.PICSUM_RANDOM -> R.string.settings_wallpaper_picsum
                    StartPageWallpaper.CUSTOM -> R.string.settings_wallpaper_custom
                }
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(MaterialTheme.shapes.small)
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outlineVariant,
                                        MaterialTheme.shapes.small
                                    )
                            ) {
                                StartPageBackdrop(
                                    wallpaper = settings.startPageWallpaper,
                                    customWallpaperPath = settings.customWallpaperPath,
                                    wallpaperImageUrl = settings.wallpaperImageUrl,
                                    dimAlpha = settings.wallpaperDimAlpha,
                                    blurFraction = settings.cardGlassBlur,
                                    isIncognito = false,
                                    isDarkTheme = isDark
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Wallpaper,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.wallpaper_gallery_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = stringResource(wallpaperLabelRes),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Затемнение ${(settings.wallpaperDimAlpha * 100).roundToInt()}% • Стекло ${(settings.cardGlassAlpha * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        FilledTonalButton(
                            onClick = onOpenWallpaperGallery,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_open_wallpaper_gallery_button"),
                            contentPadding = PaddingValues(horizontal = 14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Wallpaper,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.settings_wallpaper_open_gallery),
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            item(key = "setting_start_widgets") {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DashboardCustomize,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = stringResource(R.string.settings_widgets_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.settings_widgets_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        val widgetItems = normalizedWidgets.items
                        widgetItems.forEachIndexed { index, item ->
                            val labelRes = when (item.type) {
                                StartWidgetType.CLOCK -> R.string.settings_widget_clock
                                StartWidgetType.WEATHER -> R.string.settings_widget_weather
                                StartWidgetType.BOOKMARKS -> R.string.settings_widget_bookmarks
                                StartWidgetType.NEWS -> R.string.settings_widget_news
                            }
                            val widgetIcon = when (item.type) {
                                StartWidgetType.CLOCK -> Icons.Rounded.AccessTime
                                StartWidgetType.WEATHER -> Icons.Rounded.WbSunny
                                StartWidgetType.BOOKMARKS -> Icons.Rounded.Bookmark
                                StartWidgetType.NEWS -> Icons.Rounded.Newspaper
                            }
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(
                                    1.dp,
                                    if (item.enabled) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = widgetIcon,
                                        contentDescription = null,
                                        tint = if (item.enabled) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = stringResource(labelRes),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { onMoveStartWidget(item.type, -1) },
                                        enabled = index > 0,
                                        modifier = Modifier.testTag("widget_up_${item.type.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.KeyboardArrowUp,
                                            contentDescription = stringResource(R.string.settings_widget_move_up_cd)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onMoveStartWidget(item.type, 1) },
                                        enabled = index < widgetItems.lastIndex,
                                        modifier = Modifier.testTag("widget_down_${item.type.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.KeyboardArrowDown,
                                            contentDescription = stringResource(R.string.settings_widget_move_down_cd)
                                        )
                                    }
                                    Switch(
                                        checked = item.enabled,
                                        onCheckedChange = { onToggleStartWidget(item.type, it) },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                            checkedTrackColor = MaterialTheme.colorScheme.primary
                                        ),
                                        modifier = Modifier.testTag("switch_widget_${item.type.id}")
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        OutlinedTextField(
                            value = weatherCityDraft,
                            onValueChange = { weatherCityDraft = it },
                            singleLine = true,
                            label = { Text(stringResource(R.string.settings_weather_city_label)) },
                            placeholder = { Text(stringResource(R.string.settings_weather_city_placeholder)) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_weather_city_input")
                        )

                        OutlinedTextField(
                            value = newsRssDraft,
                            onValueChange = {
                                newsRssDraft = it
                                newsRssError = null
                            },
                            singleLine = true,
                            label = { Text(stringResource(R.string.settings_news_rss_label)) },
                            placeholder = { Text(stringResource(R.string.settings_news_rss_placeholder)) },
                            isError = newsRssError != null,
                            supportingText = newsRssError?.let { msg -> { Text(msg) } },
                            textStyle = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_news_rss_input")
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val rssPresets = listOf(
                                stringResource(R.string.settings_news_preset_google) to StartWidgetsConfig.DEFAULT_NEWS_RSS_URL,
                                stringResource(R.string.settings_news_preset_habr) to "https://habr.com/ru/rss/articles/?fl=ru",
                                stringResource(R.string.settings_news_preset_lenta) to "https://lenta.ru/rss/news"
                            )
                            rssPresets.forEach { (title, url) ->
                                FilterChip(
                                    selected = newsRssDraft.trim() == url,
                                    onClick = {
                                        newsRssDraft = url
                                        newsRssError = null
                                        onNewsRssUrlChange(url)
                                        onShowMessage(widgetsSavedMsg)
                                    },
                                    label = { Text(title) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.primary
                                    )
                                )
                            }
                        }

                        Button(
                            onClick = {
                                onWeatherCityChange(weatherCityDraft)
                                if (onNewsRssUrlChange(newsRssDraft)) {
                                    newsRssError = null
                                    onShowMessage(widgetsSavedMsg)
                                } else {
                                    newsRssError = rssInvalidMsg
                                }
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("settings_widgets_save_button")
                        ) {
                            Text(stringResource(R.string.profiles_save))
                        }
                    }
                }
            }

            item(key = "setting_bottom_address_bar") {
                SettingToggleCard(
                    title = stringResource(R.string.settings_bottom_bar_title),
                    description = stringResource(R.string.settings_bottom_bar_desc),
                    checked = settings.addressBarAtBottom,
                    testTag = "switch_setting_bottom_address_bar",
                    onCheckedChange = onAddressBarBottomChange
                )
            }

            item(key = "setting_force_dark_web") {
                SettingToggleCard(
                    title = stringResource(R.string.settings_force_dark_web_title),
                    description = stringResource(R.string.settings_force_dark_web_desc),
                    checked = settings.forceDarkWebPages,
                    testTag = "switch_setting_force_dark_web",
                    onCheckedChange = onForceDarkWebChange
                )
            }

            // ---- Section 1.5: Browser Toolbar Customizer ----
            item(key = "section_toolbar") {
                Text(
                    text = stringResource(R.string.settings_section_toolbar),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            item(key = "setting_hide_bottom_nav") {
                SettingToggleCard(
                    title = stringResource(R.string.settings_hide_bottom_nav_title),
                    description = stringResource(R.string.settings_hide_bottom_nav_desc),
                    checked = settings.hideBottomNavOnWebPages,
                    testTag = "switch_setting_hide_bottom_nav",
                    onCheckedChange = onHideBottomNavOnWebChange
                )
            }

            item(key = "setting_toolbar_buttons") {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.settings_toolbar_buttons_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ToolbarButtonType.entries.forEach { btn ->
                                val selected = settings.toolbarButtons.isEnabled(btn)
                                val labelRes = when (btn) {
                                    ToolbarButtonType.BACK -> R.string.settings_toolbar_btn_back
                                    ToolbarButtonType.FORWARD -> R.string.settings_toolbar_btn_forward
                                    ToolbarButtonType.HOME -> R.string.settings_toolbar_btn_home
                                    ToolbarButtonType.AI -> R.string.settings_toolbar_btn_ai
                                    ToolbarButtonType.BOOKMARK -> R.string.settings_toolbar_btn_bookmark
                                    ToolbarButtonType.HISTORY -> R.string.settings_toolbar_btn_history
                                    ToolbarButtonType.SHARE -> R.string.settings_toolbar_btn_share
                                    ToolbarButtonType.TABS -> R.string.settings_toolbar_btn_tabs
                                }
                                val icon = when (btn) {
                                    ToolbarButtonType.BACK -> Icons.AutoMirrored.Rounded.ArrowBack
                                    ToolbarButtonType.FORWARD -> Icons.AutoMirrored.Rounded.ArrowForward
                                    ToolbarButtonType.HOME -> Icons.Rounded.Home
                                    ToolbarButtonType.AI -> Icons.Rounded.AutoAwesome
                                    ToolbarButtonType.BOOKMARK -> Icons.Rounded.Star
                                    ToolbarButtonType.HISTORY -> Icons.Rounded.History
                                    ToolbarButtonType.SHARE -> Icons.Rounded.Share
                                    ToolbarButtonType.TABS -> Icons.Rounded.Tab
                                }
                                FilterChip(
                                    selected = selected,
                                    onClick = { onToggleToolbarButton(btn, !selected) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    trailingIcon = if (selected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    label = { Text(stringResource(labelRes)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                                        selectedLeadingIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTrailingIconColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.testTag("toolbar_btn_${btn.id}")
                                )
                            }
                        }
                    }
                }
            }

            // ---- Section 2: General Browser Settings ----
            item(key = "section_general") {
                Text(
                    text = stringResource(R.string.settings_section_general),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            item(key = "setting_search_engine") {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.settings_search_engine_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SearchEngine.entries.forEach { engine ->
                                FilterChip(
                                    selected = settings.searchEngine == engine,
                                    onClick = { onSearchEngineChange(engine) },
                                    label = { Text(engine.displayName) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.testTag("search_engine_${engine.id}")
                                )
                            }
                        }
                    }
                }
            }

            item(key = "setting_desktop_mode") {
                SettingToggleCard(
                    title = stringResource(R.string.settings_desktop_mode_title),
                    description = stringResource(R.string.settings_desktop_mode_desc),
                    checked = settings.desktopMode,
                    testTag = "switch_setting_desktop_mode",
                    onCheckedChange = onDesktopModeChange
                )
            }

            item(key = "setting_open_links_in_apps") {
                SettingToggleCard(
                    title = stringResource(R.string.settings_open_links_in_apps_title),
                    description = stringResource(R.string.settings_open_links_in_apps_desc),
                    checked = settings.openLinksInApps,
                    testTag = "switch_setting_open_links_in_apps",
                    onCheckedChange = onOpenLinksInAppsChange
                )
            }

            item(key = "setting_adblock") {
                SettingToggleCard(
                    title = stringResource(R.string.settings_adblock_title),
                    description = stringResource(R.string.settings_adblock_desc),
                    checked = settings.adBlockEnabled,
                    testTag = "switch_setting_adblock",
                    onCheckedChange = onAdBlockChange
                )
            }

            item(key = "setting_js") {
                SettingToggleCard(
                    title = stringResource(R.string.settings_js_title),
                    description = stringResource(R.string.settings_js_desc),
                    checked = settings.javaScriptEnabled,
                    testTag = "switch_setting_javascript",
                    onCheckedChange = onJavaScriptChange
                )
            }

            item(key = "setting_font_size") {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FormatSize,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.settings_font_size_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "${settings.textZoomPercent}%",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = settings.textZoomPercent.toFloat(),
                            onValueChange = { raw ->
                                val stepped = ((raw / 5f).roundToInt() * 5).coerceIn(75, 160)
                                onTextZoomChange(stepped)
                            },
                            valueRange = 75f..160f,
                            steps = 16,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("slider_font_size")
                        )
                    }
                }
            }

            // ---- Section 3: Privacy & Data ----
            item(key = "section_privacy") {
                Text(
                    text = stringResource(R.string.settings_section_privacy),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            item(key = "setting_app_lock") {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        1.dp,
                        if (settings.appLockEnabled) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = stringResource(R.string.settings_app_lock_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_app_lock_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Switch(
                                checked = settings.appLockEnabled,
                                onCheckedChange = { wantEnable ->
                                    if (wantEnable) {
                                        isChangingExistingPin = false
                                        showPinSetupDialog = true
                                    } else {
                                        onDisableAppLock()
                                    }
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag("switch_setting_app_lock")
                            )
                        }

                        AnimatedVisibility(visible = settings.appLockEnabled) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                OutlinedButton(
                                    onClick = {
                                        isChangingExistingPin = true
                                        showPinSetupDialog = true
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .testTag("settings_change_pin_button"),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Key,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(stringResource(R.string.settings_app_lock_change_pin))
                                }

                                if (biometricSupported) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Fingerprint,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = stringResource(R.string.settings_app_lock_biometric_title),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = stringResource(R.string.settings_app_lock_biometric_desc),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Switch(
                                            checked = settings.appLockBiometricEnabled,
                                            onCheckedChange = onBiometricLockChange,
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                                checkedTrackColor = MaterialTheme.colorScheme.primary
                                            ),
                                            modifier = Modifier.testTag("switch_setting_biometric_lock")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "setting_hide_recents") {
                SettingToggleCard(
                    title = stringResource(R.string.settings_hide_recents_title),
                    description = stringResource(R.string.settings_hide_recents_desc),
                    checked = settings.hideInRecents,
                    testTag = "switch_setting_hide_recents",
                    onCheckedChange = onHideInRecentsChange
                )
            }

            item(key = "setting_auto_ip_launch") {
                SettingToggleCard(
                    title = stringResource(R.string.settings_auto_ip_launch_title),
                    description = stringResource(R.string.settings_auto_ip_launch_desc),
                    checked = settings.autoDetectCountryOnLaunch,
                    testTag = "switch_setting_auto_ip_launch",
                    onCheckedChange = onAutoDetectCountryOnLaunchChange
                )
            }

            item(key = "setting_auto_wipe") {
                SettingToggleCard(
                    title = stringResource(R.string.settings_auto_wipe_title),
                    description = stringResource(R.string.settings_auto_wipe_desc),
                    checked = settings.autoWipeOnProfileSwitch,
                    testTag = "switch_setting_auto_wipe",
                    onCheckedChange = onAutoWipeChange
                )
            }

            item(key = "setting_block_cookies") {
                SettingToggleCard(
                    title = stringResource(R.string.settings_block_3p_cookies_title),
                    description = stringResource(R.string.settings_block_3p_cookies_desc),
                    checked = settings.blockThirdPartyCookies,
                    testTag = "switch_setting_3p_cookies",
                    onCheckedChange = onBlockThirdPartyCookiesChange
                )
            }

            item(key = "setting_default_webrtc") {
                SettingToggleCard(
                    title = stringResource(R.string.settings_default_webrtc_title),
                    description = stringResource(R.string.settings_default_webrtc_desc),
                    checked = settings.defaultWebRtcProtection,
                    testTag = "switch_setting_default_webrtc",
                    onCheckedChange = onDefaultWebRtcChange
                )
            }

            // Backup Export / Import (JSON via Android SAF)
            item(key = "setting_backup_json") {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_backup_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.settings_backup_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    onExternalActivityLaunch()
                                    exportBackupLauncher.launch("cloakweb-backup.json")
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("settings_backup_export_button"),
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Upload,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.settings_backup_export),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            FilledTonalButton(
                                onClick = {
                                    onExternalActivityLaunch()
                                    importBackupLauncher.launch(
                                        arrayOf("application/json", "text/plain", "*/*")
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("settings_backup_import_button"),
                                contentPadding = PaddingValues(horizontal = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.settings_backup_import),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            item(key = "privacy_actions") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenHistory,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_open_history_button"),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (historyCount > 0) {
                                "${stringResource(R.string.settings_open_history)} ($historyCount)"
                            } else {
                                stringResource(R.string.settings_open_history)
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    FilledTonalButton(
                        onClick = onWipeNow,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_wipe_now_button"),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.tertiary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CleaningServices,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.settings_wipe_now),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // ---- Section 4: Built-in AI Assistant (Gemini API) ----
            item(key = "section_ai") {
                Text(
                    text = stringResource(R.string.settings_section_ai),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            item(key = "setting_ai_assistant") {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        1.dp,
                        if (settings.aiEnabled) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = stringResource(R.string.settings_ai_enable_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_ai_enable_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Switch(
                                checked = settings.aiEnabled,
                                onCheckedChange = onAiEnabledChange,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag("switch_setting_ai_enabled")
                            )
                        }

                        AnimatedVisibility(visible = settings.aiEnabled) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = stringResource(R.string.settings_ai_provider_title),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AiProvider.entries.forEach { provider ->
                                            val labelRes = when (provider) {
                                                AiProvider.POLLINATIONS_FREE -> R.string.settings_ai_provider_free
                                                AiProvider.GEMINI -> R.string.settings_ai_provider_gemini
                                                AiProvider.OPENAI_COMPATIBLE -> R.string.settings_ai_provider_openai
                                            }
                                            FilterChip(
                                                selected = settings.aiProvider == provider,
                                                onClick = { onAiProviderChange(provider) },
                                                label = { Text(stringResource(labelRes)) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                    selectedLabelColor = MaterialTheme.colorScheme.primary
                                                ),
                                                modifier = Modifier.testTag("settings_ai_provider_${provider.id}")
                                            )
                                        }
                                    }
                                }

                                when (settings.aiProvider) {
                                    AiProvider.POLLINATIONS_FREE -> {
                                        Surface(
                                            shape = MaterialTheme.shapes.small,
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                            border = BorderStroke(
                                                1.dp,
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.AutoAwesome,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = stringResource(R.string.settings_ai_free_badge),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }

                                    AiProvider.GEMINI -> {
                                        OutlinedTextField(
                                            value = apiKeyDraft,
                                            onValueChange = {
                                                apiKeyDraft = it
                                                onGeminiApiKeyChange(it)
                                            },
                                            singleLine = true,
                                            label = { Text(stringResource(R.string.settings_ai_key_label)) },
                                            placeholder = { Text(stringResource(R.string.settings_ai_key_placeholder)) },
                                            visualTransformation = if (apiKeyVisible) {
                                                VisualTransformation.None
                                            } else {
                                                PasswordVisualTransformation()
                                            },
                                            trailingIcon = {
                                                IconButton(onClick = { apiKeyVisible = !apiKeyVisible }) {
                                                    Icon(
                                                        imageVector = if (apiKeyVisible) {
                                                            Icons.Rounded.VisibilityOff
                                                        } else {
                                                            Icons.Rounded.Visibility
                                                        },
                                                        contentDescription = stringResource(R.string.settings_ai_key_toggle_cd)
                                                    )
                                                }
                                            },
                                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                                fontFamily = JetBrainsMonoFontFamily
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("settings_ai_api_key_input")
                                        )

                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = stringResource(R.string.settings_ai_model_title),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                AiModelOption.entries.forEach { option ->
                                                    FilterChip(
                                                        selected = settings.aiModel == option.id,
                                                        onClick = { onAiModelChange(option.id) },
                                                        label = {
                                                            Text(
                                                                text = option.displayName,
                                                                style = MaterialTheme.typography.labelMedium.copy(
                                                                    fontFamily = JetBrainsMonoFontFamily
                                                                )
                                                            )
                                                        },
                                                        colors = FilterChipDefaults.filterChipColors(
                                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                            selectedLabelColor = MaterialTheme.colorScheme.primary
                                                        ),
                                                        modifier = Modifier.testTag("settings_ai_model_${option.id}")
                                                    )
                                                }
                                            }
                                        }

                                        OutlinedTextField(
                                            value = baseUrlDraft,
                                            onValueChange = {
                                                baseUrlDraft = it
                                                baseUrlError = null
                                            },
                                            singleLine = true,
                                            label = { Text(stringResource(R.string.settings_ai_base_url_label)) },
                                            placeholder = { Text(stringResource(R.string.settings_ai_base_url_placeholder)) },
                                            isError = baseUrlError != null,
                                            supportingText = baseUrlError?.let { msg -> { Text(msg) } },
                                            textStyle = MaterialTheme.typography.bodySmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("settings_ai_base_url_input")
                                        )

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Button(
                                                onClick = {
                                                    if (onAiBaseUrlChange(baseUrlDraft)) {
                                                        baseUrlError = null
                                                        onShowMessage(aiSavedMsg)
                                                    } else {
                                                        baseUrlError = aiBaseUrlInvalidMsg
                                                    }
                                                },
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("settings_ai_save_button")
                                            ) {
                                                Text(stringResource(R.string.profiles_save))
                                            }

                                            if (baseUrlDraft.trim().trimEnd('/') != AiModelOption.DEFAULT_BASE_URL) {
                                                TextButton(
                                                    onClick = {
                                                        baseUrlDraft = AiModelOption.DEFAULT_BASE_URL
                                                        baseUrlError = null
                                                        onAiBaseUrlChange(AiModelOption.DEFAULT_BASE_URL)
                                                        onShowMessage(aiSavedMsg)
                                                    },
                                                    modifier = Modifier.testTag("settings_ai_reset_url_button")
                                                ) {
                                                    Text(stringResource(R.string.settings_ai_reset_url))
                                                }
                                            }
                                        }
                                    }

                                    AiProvider.OPENAI_COMPATIBLE -> {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            val openAiPresets = listOf(
                                                Triple("Groq", "https://api.groq.com/openai/v1", "llama-3.3-70b-versatile"),
                                                Triple("OpenRouter", "https://openrouter.ai/api/v1", "openai/gpt-4o-mini")
                                            )
                                            openAiPresets.forEach { (name, url, model) ->
                                                FilterChip(
                                                    selected = openAiBaseUrlDraft.trim().trimEnd('/') == url,
                                                    onClick = {
                                                        openAiBaseUrlDraft = url
                                                        openAiModelDraft = model
                                                        openAiBaseUrlError = null
                                                    },
                                                    label = { Text(name) },
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                        selectedLabelColor = MaterialTheme.colorScheme.primary
                                                    )
                                                )
                                            }
                                        }

                                        OutlinedTextField(
                                            value = openAiBaseUrlDraft,
                                            onValueChange = {
                                                openAiBaseUrlDraft = it
                                                openAiBaseUrlError = null
                                            },
                                            singleLine = true,
                                            label = { Text(stringResource(R.string.settings_ai_openai_base_url_label)) },
                                            placeholder = { Text(stringResource(R.string.settings_ai_openai_base_url_placeholder)) },
                                            isError = openAiBaseUrlError != null,
                                            supportingText = openAiBaseUrlError?.let { msg -> { Text(msg) } },
                                            textStyle = MaterialTheme.typography.bodySmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("settings_openai_base_url_input")
                                        )

                                        OutlinedTextField(
                                            value = openAiKeyDraft,
                                            onValueChange = {
                                                openAiKeyDraft = it
                                                onOpenAiApiKeyChange(it)
                                            },
                                            singleLine = true,
                                            label = { Text(stringResource(R.string.settings_ai_openai_key_label)) },
                                            placeholder = { Text(stringResource(R.string.settings_ai_openai_key_placeholder)) },
                                            visualTransformation = if (openAiKeyVisible) {
                                                VisualTransformation.None
                                            } else {
                                                PasswordVisualTransformation()
                                            },
                                            trailingIcon = {
                                                IconButton(onClick = { openAiKeyVisible = !openAiKeyVisible }) {
                                                    Icon(
                                                        imageVector = if (openAiKeyVisible) {
                                                            Icons.Rounded.VisibilityOff
                                                        } else {
                                                            Icons.Rounded.Visibility
                                                        },
                                                        contentDescription = stringResource(R.string.settings_ai_key_toggle_cd)
                                                    )
                                                }
                                            },
                                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                                fontFamily = JetBrainsMonoFontFamily
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("settings_openai_api_key_input")
                                        )

                                        OutlinedTextField(
                                            value = openAiModelDraft,
                                            onValueChange = { openAiModelDraft = it },
                                            singleLine = true,
                                            label = { Text(stringResource(R.string.settings_ai_openai_model_label)) },
                                            placeholder = { Text(stringResource(R.string.settings_ai_openai_model_placeholder)) },
                                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                                fontFamily = JetBrainsMonoFontFamily
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("settings_openai_model_input")
                                        )

                                        Button(
                                            onClick = {
                                                if (onOpenAiBaseUrlChange(openAiBaseUrlDraft)) {
                                                    openAiBaseUrlError = null
                                                    onOpenAiApiKeyChange(openAiKeyDraft)
                                                    onOpenAiModelChange(openAiModelDraft)
                                                    onShowMessage(aiSavedMsg)
                                                } else {
                                                    openAiBaseUrlError = aiBaseUrlInvalidMsg
                                                }
                                            },
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("settings_openai_save_button")
                                        ) {
                                            Text(stringResource(R.string.profiles_save))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ---- Section 5: Collapsible Advanced Anti-Detect Settings (collapsed by default) ----
            item(key = "advanced_antidetect_section") {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        1.dp,
                        if (advancedExpanded) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { advancedExpanded = !advancedExpanded }
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("advanced_antidetect_toggle"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.settings_advanced_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (activeProfile != null) {
                                            "${stringResource(R.string.settings_advanced_subtitle)} • ${activeProfile.layers.activeCount}/8"
                                        } else {
                                            stringResource(R.string.settings_advanced_subtitle)
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Icon(
                                imageVector = if (advancedExpanded) {
                                    Icons.Rounded.ExpandLess
                                } else {
                                    Icons.Rounded.ExpandMore
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        AnimatedVisibility(
                            visible = advancedExpanded,
                            enter = expandVertically(),
                            exit = shrinkVertically()
                        ) {
                            if (activeProfile != null) {
                                AdvancedAntiDetectContent(
                                    profile = activeProfile,
                                    documentStartSupported = documentStartSupported,
                                    onToggleLayer = onToggleLayer,
                                    onCanvasNoiseChange = onCanvasNoiseChange,
                                    onRectsNoiseChange = onRectsNoiseChange,
                                    onRerollNoise = onRerollNoise,
                                    onRunSelfTest = onRunSelfTest,
                                    onCopyJs = {
                                        val script = DeepMaskingScriptBuilder.buildPrettyScript(activeProfile)
                                        copyToClipboard(context, "applyDeepMasking.js", script)
                                        onShowMessage(copiedJsMsg)
                                    },
                                    onCopyJson = {
                                        val json = activeProfile.toMaskingJson().toString(2)
                                        copyToClipboard(context, "deviceProfile.json", json)
                                        onShowMessage(copiedJsonMsg)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            item(key = "settings_app_version") {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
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

@Composable
private fun AdvancedAntiDetectContent(
    profile: DeviceProfile,
    documentStartSupported: Boolean,
    onToggleLayer: (MaskingLayerType, Boolean) -> Unit,
    onCanvasNoiseChange: (Float) -> Unit,
    onRectsNoiseChange: (Float) -> Unit,
    onRerollNoise: () -> Unit,
    onRunSelfTest: () -> Unit,
    onCopyJs: () -> Unit,
    onCopyJson: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .padding(bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.settings_debugging_status),
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = if (documentStartSupported) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.tertiary
                        },
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(
                            if (documentStartSupported) {
                                R.string.settings_doc_start_status_active
                            } else {
                                R.string.settings_doc_start_status_fallback
                            }
                        ),
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        AdvancedLayerItem(
            title = stringResource(R.string.masking_layer_navigator),
            description = stringResource(R.string.masking_layer_navigator_desc),
            preview = "${profile.platform} • ${profile.cores}c / ${profile.memory}GB • ${profile.locale.language}",
            checked = profile.layers.navigatorAndLocale,
            testTag = "switch_layer_navigator",
            onCheckedChange = { onToggleLayer(MaskingLayerType.NAVIGATOR, it) }
        )

        AdvancedLayerItem(
            title = stringResource(R.string.masking_layer_client_hints),
            description = stringResource(R.string.masking_layer_client_hints_desc),
            preview = "${profile.browserFamily.displayName} ${profile.browserFull} • ${profile.osDisplayLabel} • touch=${profile.maxTouchPoints}",
            checked = profile.layers.clientHints,
            testTag = "switch_layer_client_hints",
            onCheckedChange = { onToggleLayer(MaskingLayerType.CLIENT_HINTS, it) }
        )

        AdvancedLayerItem(
            title = stringResource(R.string.masking_layer_screen),
            description = stringResource(R.string.masking_layer_screen_desc),
            preview = "${profile.screen.width}×${profile.screen.height} • DPR ${profile.screen.dpr} • 24-bit",
            checked = profile.layers.screenAndDpr,
            testTag = "switch_layer_screen",
            onCheckedChange = { onToggleLayer(MaskingLayerType.SCREEN, it) }
        )

        AdvancedLayerItem(
            title = stringResource(R.string.masking_layer_timezone),
            description = stringResource(R.string.masking_layer_timezone_desc),
            preview = "${profile.locale.timezone} (offset ${profile.locale.timezoneOffset} min)",
            checked = profile.layers.timezone,
            testTag = "switch_layer_timezone",
            onCheckedChange = { onToggleLayer(MaskingLayerType.TIMEZONE, it) }
        )

        AdvancedLayerItem(
            title = stringResource(R.string.masking_layer_webgl),
            description = stringResource(R.string.masking_layer_webgl_desc),
            preview = "${profile.webgl.vendor} / ${profile.webgl.renderer}",
            checked = profile.layers.webGl,
            testTag = "switch_layer_webgl",
            onCheckedChange = { onToggleLayer(MaskingLayerType.WEBGL, it) }
        )

        AdvancedLayerItem(
            title = stringResource(R.string.masking_layer_canvas),
            description = stringResource(R.string.masking_layer_canvas_desc),
            preview = String.format(Locale.US, "rgba(254, 254, 254, %.4f)", profile.noise.canvas),
            checked = profile.layers.canvasNoise,
            testTag = "switch_layer_canvas",
            onCheckedChange = { onToggleLayer(MaskingLayerType.CANVAS, it) }
        ) {
            if (profile.layers.canvasNoise) {
                Column(modifier = Modifier.padding(top = 6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.masking_noise_canvas_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = String.format(Locale.US, "%.4f", profile.noise.canvas),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = profile.noise.canvas.toFloat().coerceIn(0.001f, 0.025f),
                        onValueChange = onCanvasNoiseChange,
                        valueRange = 0.001f..0.025f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("slider_canvas_noise")
                    )
                }
            }
        }

        AdvancedLayerItem(
            title = stringResource(R.string.masking_layer_rects),
            description = stringResource(R.string.masking_layer_rects_desc),
            preview = String.format(Locale.US, "dx = +%.5f px, dy = +%.5f px", profile.noise.rects, profile.noise.rects),
            checked = profile.layers.clientRects,
            testTag = "switch_layer_rects",
            onCheckedChange = { onToggleLayer(MaskingLayerType.CLIENT_RECTS, it) }
        ) {
            if (profile.layers.clientRects) {
                Column(modifier = Modifier.padding(top = 6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.masking_noise_rects_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = String.format(Locale.US, "+%.5f", profile.noise.rects),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Slider(
                        value = profile.noise.rects.toFloat().coerceIn(0.0001f, 0.0020f),
                        onValueChange = onRectsNoiseChange,
                        valueRange = 0.0001f..0.0020f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.secondary,
                            activeTrackColor = MaterialTheme.colorScheme.secondary
                        ),
                        modifier = Modifier.testTag("slider_rects_noise")
                    )
                }
            }
        }

        AdvancedLayerItem(
            title = stringResource(R.string.masking_layer_webrtc),
            description = stringResource(R.string.masking_layer_webrtc_desc),
            preview = if (profile.layers.webRtcProtection) {
                "RTCPeerConnection ICE blocked • SDP stripped • Debug=false"
            } else {
                "WebRTC ICE перехват отключён • WebView Debug=false"
            },
            checked = profile.layers.webRtcProtection,
            testTag = "switch_layer_webrtc",
            onCheckedChange = { onToggleLayer(MaskingLayerType.WEBRTC, it) }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalButton(
                onClick = onRerollNoise,
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .testTag("reroll_noise_button"),
                contentPadding = PaddingValues(horizontal = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.masking_reroll_noise),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            FilledTonalButton(
                onClick = onRunSelfTest,
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .testTag("settings_run_selftest_button"),
                contentPadding = PaddingValues(horizontal = 10.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Fingerprint,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.settings_run_self_test),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onCopyJs,
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .testTag("copy_js_button"),
                contentPadding = PaddingValues(horizontal = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.masking_copy_js))
            }
            OutlinedButton(
                onClick = onCopyJson,
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .testTag("copy_json_button"),
                contentPadding = PaddingValues(horizontal = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DataObject,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.masking_copy_json))
            }
        }
    }
}

@Composable
private fun AdvancedLayerItem(
    title: String,
    description: String,
    preview: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit,
    extraContent: @Composable () -> Unit = {}
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            if (checked) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Switch(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag(testTag)
                )
            }

            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.background.copy(alpha = 0.65f)
            ) {
                Text(
                    text = preview,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = if (checked) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                )
            }

            extraContent()
        }
    }
}

@Composable
private fun SettingToggleCard(
    title: String,
    description: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (checked) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
}

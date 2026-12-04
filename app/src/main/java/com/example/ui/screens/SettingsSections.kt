package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DashboardCustomize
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
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Upload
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
import com.example.data.ToolbarButtonType
import com.example.data.UiScaleMode
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.accentSwatchColor
import com.example.ui.theme.isCloakDarkTheme
import com.example.viewmodel.MaskingLayerType
import kotlin.math.roundToInt

@Composable
internal fun AppearanceCategoryContent(
    settings: BrowserSettings,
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
    onShowMessage: (String) -> Unit
) {
    val isDark = isCloakDarkTheme(settings.themeMode)
    val widgetsSavedMsg = stringResource(R.string.settings_news_rss_saved)
    var weatherCityDraft by remember(settings.startWidgets.weatherCity) {
        mutableStateOf(settings.startWidgets.weatherCity)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Theme mode
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                            modifier = Modifier.testTag("theme_chip_${mode.id}")
                        )
                    }
                }
            }
        }

        // Accent color
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppAccentColor.entries.forEach { accent ->
                        val labelRes = when (accent) {
                            AppAccentColor.EMERALD -> R.string.settings_accent_emerald
                            AppAccentColor.BLUE -> R.string.settings_accent_blue
                            AppAccentColor.PURPLE -> R.string.settings_accent_purple
                            AppAccentColor.AMBER -> R.string.settings_accent_amber
                        }
                        val swatch = accentSwatchColor(accent, isDark)
                        val selected = settings.accentColor == accent
                        FilterChip(
                            selected = selected,
                            onClick = { onAccentColorChange(accent) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(swatch)
                                        .border(
                                            width = if (selected) 2.dp else 1.dp,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(11.dp)
                                        )
                                    }
                                }
                            },
                            label = { Text(stringResource(labelRes)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("accent_chip_${accent.id}")
                        )
                    }
                }
            }
        }

        // UI scale
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AspectRatio,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.settings_ui_scale_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                            modifier = Modifier.testTag("ui_scale_chip_${scale.id}")
                        )
                    }
                }
            }
        }

        // Wallpaper gallery
        val activeWallpaperLabel = stringResource(
            when (settings.startPageWallpaper) {
                StartPageWallpaper.CLEAN -> R.string.settings_wallpaper_clean
                StartPageWallpaper.AMOLED_BLACK -> R.string.settings_wallpaper_amoled
                StartPageWallpaper.COSMOS -> R.string.settings_wallpaper_cosmos
                StartPageWallpaper.AURORA -> R.string.settings_wallpaper_aurora
                StartPageWallpaper.SUNSET -> R.string.settings_wallpaper_sunset
                StartPageWallpaper.GRAPHITE -> R.string.settings_wallpaper_graphite
                StartPageWallpaper.BING_DAILY -> R.string.settings_wallpaper_bing
                StartPageWallpaper.CUSTOM -> R.string.settings_wallpaper_custom
            }
        )
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenWallpaperGallery)
                .testTag("settings_open_wallpaper_gallery_card")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Wallpaper,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.wallpaper_gallery_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = activeWallpaperLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = stringResource(R.string.settings_wallpaper_open_gallery),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Toolbar opacity slider (0-100%, default 65%)
        val opacityPercent = (settings.toolbarOpacity.coerceIn(0f, 1f) * 100f).roundToInt()
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Opacity,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.settings_toolbar_opacity_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = stringResource(R.string.settings_toolbar_opacity_value, opacityPercent),
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = stringResource(R.string.settings_toolbar_opacity_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = settings.toolbarOpacity.coerceIn(0f, 1f),
                    onValueChange = onToolbarOpacityChange,
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("slider_toolbar_opacity")
                )
            }
        }

        // Start page widgets
        val normalizedWidgets = settings.startWidgets.normalized()
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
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
                    Column {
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

                normalizedWidgets.items.forEachIndexed { index, item ->
                    val labelRes = when (item.type) {
                        StartWidgetType.CLOCK -> R.string.settings_widget_clock
                        StartWidgetType.WEATHER -> R.string.settings_widget_weather
                        StartWidgetType.BOOKMARKS -> R.string.settings_widget_bookmarks
                    }
                    val icon = when (item.type) {
                        StartWidgetType.CLOCK -> Icons.Rounded.AccessTime
                        StartWidgetType.WEATHER -> Icons.Rounded.WbSunny
                        StartWidgetType.BOOKMARKS -> Icons.Rounded.Bookmark
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (item.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { onMoveStartWidget(item.type, -1) },
                            enabled = index > 0,
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("widget_up_${item.type.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowUp,
                                contentDescription = stringResource(R.string.settings_widget_move_up_cd)
                            )
                        }
                        IconButton(
                            onClick = { onMoveStartWidget(item.type, 1) },
                            enabled = index < normalizedWidgets.items.lastIndex,
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("widget_down_${item.type.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.settings_widget_move_down_cd)
                            )
                        }
                        Switch(
                            checked = item.enabled,
                            onCheckedChange = { onToggleStartWidget(item.type, it) },
                            modifier = Modifier.testTag("switch_widget_${item.type.id}")
                        )
                    }
                }

                if (normalizedWidgets.isEnabled(StartWidgetType.WEATHER)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = weatherCityDraft,
                            onValueChange = { weatherCityDraft = it },
                            singleLine = true,
                            label = { Text(stringResource(R.string.settings_weather_city_label)) },
                            placeholder = { Text(stringResource(R.string.settings_weather_city_placeholder)) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_weather_city_input")
                        )
                        FilledTonalButton(
                            onClick = {
                                onWeatherCityChange(weatherCityDraft)
                                onShowMessage(widgetsSavedMsg)
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("settings_weather_city_save")
                        ) {
                            Text(stringResource(R.string.profiles_save))
                        }
                    }
                }
            }
        }

        SettingToggleCard(
            title = stringResource(R.string.settings_bottom_bar_title),
            description = stringResource(R.string.settings_bottom_bar_desc),
            checked = settings.addressBarAtBottom,
            testTag = "switch_address_bar_bottom",
            onCheckedChange = onAddressBarBottomChange
        )

        SettingToggleCard(
            title = stringResource(R.string.settings_force_dark_web_title),
            description = stringResource(R.string.settings_force_dark_web_desc),
            checked = settings.forceDarkWebPages,
            testTag = "switch_force_dark_web",
            onCheckedChange = onForceDarkWebChange
        )

        // Toolbar buttons customization
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ToolbarButtonType.entries.forEach { btn ->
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
                        val enabled = settings.toolbarButtons.isEnabled(btn)
                        FilterChip(
                            selected = enabled,
                            onClick = { onToggleToolbarButton(btn, !enabled) },
                            leadingIcon = {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(stringResource(labelRes)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("toolbar_btn_chip_${btn.id}")
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun BrowserCategoryContent(
    settings: BrowserSettings,
    onSearchEngineChange: (SearchEngine) -> Unit,
    onDesktopModeChange: (Boolean) -> Unit,
    onOpenLinksInAppsChange: (Boolean) -> Unit,
    onAdBlockChange: (Boolean) -> Unit,
    onJavaScriptChange: (Boolean) -> Unit,
    onBlockAutoplayChange: (Boolean) -> Unit,
    onTextZoomChange: (Int) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Search engine
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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

        SettingToggleCard(
            title = stringResource(R.string.settings_desktop_mode_title),
            description = stringResource(R.string.settings_desktop_mode_desc),
            checked = settings.desktopMode,
            testTag = "switch_desktop_mode",
            onCheckedChange = onDesktopModeChange
        )

        SettingToggleCard(
            title = stringResource(R.string.settings_open_links_in_apps_title),
            description = stringResource(R.string.settings_open_links_in_apps_desc),
            checked = settings.openLinksInApps,
            testTag = "switch_open_links_in_apps",
            onCheckedChange = onOpenLinksInAppsChange
        )

        SettingToggleCard(
            title = stringResource(R.string.settings_adblock_title),
            description = stringResource(R.string.settings_adblock_desc),
            checked = settings.adBlockEnabled,
            testTag = "switch_adblock",
            onCheckedChange = onAdBlockChange
        )

        SettingToggleCard(
            title = stringResource(R.string.settings_js_title),
            description = stringResource(R.string.settings_js_desc),
            checked = settings.javaScriptEnabled,
            testTag = "switch_javascript",
            onCheckedChange = onJavaScriptChange
        )

        SettingToggleCard(
            title = stringResource(R.string.settings_autoplay_title),
            description = stringResource(R.string.settings_autoplay_desc),
            checked = settings.blockAutoplay,
            testTag = "switch_block_autoplay",
            onCheckedChange = onBlockAutoplayChange
        )

        // Font size slider
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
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
                            tint = MaterialTheme.colorScheme.primary,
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
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = settings.textZoomPercent.toFloat(),
                    onValueChange = { onTextZoomChange(it.roundToInt()) },
                    valueRange = 75f..160f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("slider_text_zoom")
                )
            }
        }
    }
}

@Composable
internal fun PrivacyCategoryContent(
    settings: BrowserSettings,
    activeProfile: DeviceProfile?,
    historyCount: Int,
    documentStartSupported: Boolean,
    biometricSupported: Boolean,
    onHideInRecentsChange: (Boolean) -> Unit,
    onAutoDetectCountryOnLaunchChange: (Boolean) -> Unit,
    onOpenPinSetup: (isChangingExisting: Boolean) -> Unit,
    onDisableAppLock: () -> Unit,
    onBiometricLockChange: (Boolean) -> Unit,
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
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val copiedJsMsg = stringResource(R.string.masking_copied_js)
    val copiedJsonMsg = stringResource(R.string.masking_copied_json)
    var advancedExpanded by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // App lock PIN & biometrics
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(
                1.dp,
                if (settings.appLockEnabled) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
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
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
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
                    Spacer(modifier = Modifier.width(10.dp))
                    Switch(
                        checked = settings.appLockEnabled,
                        onCheckedChange = { enable ->
                            if (enable) {
                                onOpenPinSetup(false)
                            } else {
                                onDisableAppLock()
                            }
                        },
                        modifier = Modifier.testTag("switch_app_lock")
                    )
                }

                if (settings.appLockEnabled) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    OutlinedButton(
                        onClick = { onOpenPinSetup(true) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("settings_change_pin_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.settings_app_lock_change_pin))
                    }

                    if (biometricSupported) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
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
                            Spacer(modifier = Modifier.width(10.dp))
                            Switch(
                                checked = settings.appLockBiometricEnabled,
                                onCheckedChange = onBiometricLockChange,
                                modifier = Modifier.testTag("switch_app_lock_biometric")
                            )
                        }
                    }
                }
            }
        }

        SettingToggleCard(
            title = stringResource(R.string.settings_hide_recents_title),
            description = stringResource(R.string.settings_hide_recents_desc),
            checked = settings.hideInRecents,
            testTag = "switch_hide_recents",
            onCheckedChange = onHideInRecentsChange
        )

        SettingToggleCard(
            title = stringResource(R.string.settings_auto_ip_launch_title),
            description = stringResource(R.string.settings_auto_ip_launch_desc),
            checked = settings.autoDetectCountryOnLaunch,
            testTag = "switch_auto_ip_launch",
            onCheckedChange = onAutoDetectCountryOnLaunchChange
        )

        SettingToggleCard(
            title = stringResource(R.string.settings_auto_wipe_title),
            description = stringResource(R.string.settings_auto_wipe_desc),
            checked = settings.autoWipeOnProfileSwitch,
            testTag = "switch_auto_wipe",
            onCheckedChange = onAutoWipeChange
        )

        SettingToggleCard(
            title = stringResource(R.string.settings_block_3p_cookies_title),
            description = stringResource(R.string.settings_block_3p_cookies_desc),
            checked = settings.blockThirdPartyCookies,
            testTag = "switch_block_3p_cookies",
            onCheckedChange = onBlockThirdPartyCookiesChange
        )

        SettingToggleCard(
            title = stringResource(R.string.settings_default_webrtc_title),
            description = stringResource(R.string.settings_default_webrtc_desc),
            checked = settings.defaultWebRtcProtection,
            testTag = "switch_default_webrtc",
            onCheckedChange = onDefaultWebRtcChange
        )

        SettingToggleCard(
            title = stringResource(R.string.settings_geolocation_title),
            description = stringResource(R.string.settings_geolocation_desc),
            checked = settings.blockGeolocation,
            testTag = "switch_block_geolocation",
            onCheckedChange = onBlockGeolocationChange
        )

        // Direct Self-Test button
        Button(
            onClick = onRunSelfTest,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("privacy_run_selftest_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Fingerprint,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.settings_run_self_test))
        }

        // Collapsible Advanced Anti-Detect (8 layers + noise)
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(
                1.dp,
                if (advancedExpanded) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                }
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { advancedExpanded = !advancedExpanded }
                        .padding(horizontal = 12.dp, vertical = 12.dp)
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
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.settings_advanced_title),
                                style = MaterialTheme.typography.titleSmall,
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
                        imageVector = if (advancedExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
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
                                copySettingsTextToClipboard(context, "applyDeepMasking.js", script)
                                onShowMessage(copiedJsMsg)
                            },
                            onCopyJson = {
                                val json = activeProfile.toMaskingJson().toString(2)
                                copySettingsTextToClipboard(context, "deviceProfile.json", json)
                                onShowMessage(copiedJsonMsg)
                            }
                        )
                    }
                }
            }
        }

        // History & Wipe actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalButton(
                onClick = onOpenHistory,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("settings_open_history_button"),
                contentPadding = PaddingValues(horizontal = 10.dp)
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
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("settings_wipe_now_button"),
                contentPadding = PaddingValues(horizontal = 10.dp)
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

        // JSON Backup Export / Import
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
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
                        onClick = onExportBackup,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("settings_backup_export_button"),
                        contentPadding = PaddingValues(horizontal = 10.dp)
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
                    OutlinedButton(
                        onClick = onImportBackup,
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
}

@Composable
internal fun AiCategoryContent(
    settings: BrowserSettings,
    onAiEnabledChange: (Boolean) -> Unit,
    onAiProviderChange: (AiProvider) -> Unit,
    onGeminiApiKeyChange: (String) -> Unit,
    onAiModelChange: (String) -> Unit,
    onAiBaseUrlChange: (String) -> Boolean,
    onOpenAiBaseUrlChange: (String) -> Boolean,
    onOpenAiApiKeyChange: (String) -> Unit,
    onOpenAiModelChange: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val aiBaseUrlInvalidMsg = stringResource(R.string.settings_ai_base_url_invalid)
    val aiSavedMsg = stringResource(R.string.settings_ai_base_url_saved)

    var apiKeyDraft by remember { mutableStateOf(settings.geminiApiKey) }
    var apiKeyVisible by remember { mutableStateOf(false) }
    var baseUrlDraft by remember { mutableStateOf(settings.aiBaseUrl) }
    var baseUrlError by remember { mutableStateOf<String?>(null) }

    var openAiBaseUrlDraft by remember { mutableStateOf(settings.openAiBaseUrl) }
    var openAiBaseUrlError by remember { mutableStateOf<String?>(null) }
    var openAiKeyDraft by remember { mutableStateOf(settings.openAiApiKey) }
    var openAiKeyVisible by remember { mutableStateOf(false) }
    var openAiModelDraft by remember { mutableStateOf(settings.openAiModel) }

    LaunchedEffect(settings.geminiApiKey) {
        if (apiKeyDraft != settings.geminiApiKey) apiKeyDraft = settings.geminiApiKey
    }
    LaunchedEffect(settings.aiBaseUrl) {
        if (baseUrlDraft != settings.aiBaseUrl) baseUrlDraft = settings.aiBaseUrl
    }
    LaunchedEffect(settings.openAiBaseUrl) {
        if (openAiBaseUrlDraft != settings.openAiBaseUrl) openAiBaseUrlDraft = settings.openAiBaseUrl
    }
    LaunchedEffect(settings.openAiApiKey) {
        if (openAiKeyDraft != settings.openAiApiKey) openAiKeyDraft = settings.openAiApiKey
    }
    LaunchedEffect(settings.openAiModel) {
        if (openAiModelDraft != settings.openAiModel) openAiModelDraft = settings.openAiModel
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SettingToggleCard(
            title = stringResource(R.string.settings_ai_enable_title),
            description = stringResource(R.string.settings_ai_enable_desc),
            checked = settings.aiEnabled,
            testTag = "switch_ai_enabled",
            onCheckedChange = onAiEnabledChange
        )

        AnimatedVisibility(
            visible = settings.aiEnabled,
            enter = expandVertically(),
            exit = shrinkVertically()
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_ai_provider_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                                modifier = Modifier.testTag("ai_provider_chip_${provider.id}")
                            )
                        }
                    }

                    when (settings.aiProvider) {
                        AiProvider.POLLINATIONS_FREE -> {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_ai_free_badge),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(12.dp)
                                )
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

                            Text(
                                text = stringResource(R.string.settings_ai_model_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AiModelOption.entries.forEach { option ->
                                    FilterChip(
                                        selected = settings.aiModel == option.id,
                                        onClick = { onAiModelChange(option.id) },
                                        label = { Text(option.displayName) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.primary
                                        ),
                                        modifier = Modifier.testTag("ai_model_chip_${option.id}")
                                    )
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
                                        .height(44.dp)
                                        .testTag("settings_ai_save_url_button")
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

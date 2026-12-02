package com.example.ui.screens

import android.net.Uri
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterDrama
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.BookmarkItem
import com.example.data.BrowserSettings
import com.example.data.DeviceProfile
import com.example.data.HistoryEntry
import com.example.data.RssNewsItem
import com.example.data.StartPageWallpaper
import com.example.data.StartWidgetType
import com.example.data.StartWidgetsService
import com.example.data.WeatherConditionKind
import com.example.data.WeatherSnapshot
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.isCloakDarkTheme
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun wallpaperGradientColors(
    wallpaper: StartPageWallpaper,
    isDark: Boolean
): List<Color> = when (wallpaper) {
    StartPageWallpaper.CLEAN -> if (isDark) {
        listOf(Color(0xFF0A0D12), Color(0xFF10151E))
    } else {
        listOf(Color(0xFFF6F8FB), Color(0xFFEAEEF5))
    }
    StartPageWallpaper.AMOLED_BLACK -> listOf(Color(0xFF000000), Color(0xFF000000))
    StartPageWallpaper.COSMOS -> listOf(
        Color(0xFF070B19),
        Color(0xFF12183A),
        Color(0xFF1F163C),
        Color(0xFF0A1022)
    )
    StartPageWallpaper.AURORA -> listOf(
        Color(0xFF06161B),
        Color(0xFF0B2B33),
        Color(0xFF0F3B3A),
        Color(0xFF091B28)
    )
    StartPageWallpaper.SUNSET -> listOf(
        Color(0xFF1A1024),
        Color(0xFF3E1D38),
        Color(0xFF6B2C3E),
        Color(0xFF2B1829)
    )
    StartPageWallpaper.GRAPHITE -> listOf(
        Color(0xFF121417),
        Color(0xFF1D2127),
        Color(0xFF282E37),
        Color(0xFF14171B)
    )
    StartPageWallpaper.BING_DAILY,
    StartPageWallpaper.PICSUM_RANDOM,
    StartPageWallpaper.CUSTOM -> listOf(
        Color(0xFF0E131B),
        Color(0xFF161E2B)
    )
}

internal fun wallpaperPreviewBrush(wallpaper: StartPageWallpaper, isDark: Boolean): Brush =
    Brush.linearGradient(colors = wallpaperGradientColors(wallpaper, isDark))

@Composable
internal fun StartPageTableau(
    activeProfile: DeviceProfile?,
    isIncognito: Boolean,
    settings: BrowserSettings,
    bookmarks: List<BookmarkItem>,
    history: List<HistoryEntry>,
    onSearchSubmit: (String) -> Unit,
    onOpenBookmark: (String) -> Unit,
    onOpenNewTabWithUrl: (String) -> Unit,
    onAddBookmarkClick: () -> Unit,
    onEditBookmark: (BookmarkItem) -> Unit,
    onRemoveBookmark: (String) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenProfileSheet: () -> Unit,
    contentPaddingTop: Dp = 14.dp,
    contentPaddingBottom: Dp = 14.dp
) {
    val isDarkTheme = isCloakDarkTheme(settings.themeMode)
    val hasRichWallpaper = isIncognito || settings.startPageWallpaper != StartPageWallpaper.CLEAN
    val useLightText = hasRichWallpaper || isDarkTheme
    val primaryTextColor = if (useLightText) Color(0xFFF3F6FA) else MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = if (useLightText) Color(0xFFD0D9E6) else MaterialTheme.colorScheme.onSurfaceVariant
    val cardAlpha = settings.cardGlassAlpha.coerceIn(0.18f, 0.92f)
    val glassSurfaceColor = when {
        useLightText -> Color(0xFF101622).copy(alpha = cardAlpha)
        else -> MaterialTheme.colorScheme.surface.copy(alpha = cardAlpha.coerceAtLeast(0.72f))
    }
    val glassBorderColor = when {
        useLightText -> Color.White.copy(alpha = (0.10f + settings.cardGlassBlur * 0.14f).coerceAtMost(0.28f))
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    val widgetConfig = remember(settings.startWidgets) { settings.startWidgets.normalized() }
    val enabledWidgets = remember(widgetConfig) { widgetConfig.items.filter { it.enabled } }
    val clockEnabled = widgetConfig.isEnabled(StartWidgetType.CLOCK)
    val weatherEnabled = widgetConfig.isEnabled(StartWidgetType.WEATHER) && !isIncognito
    val newsEnabled = widgetConfig.isEnabled(StartWidgetType.NEWS) && !isIncognito

    var query by remember { mutableStateOf(TextFieldValue("")) }
    var searchFocused by remember { mutableStateOf(false) }
    var manageTileBookmark by remember { mutableStateOf<BookmarkItem?>(null) }
    val focusManager = LocalFocusManager.current

    // Clock ticker
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(clockEnabled) {
        if (!clockEnabled) return@LaunchedEffect
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(30_000L)
        }
    }
    val timeText = remember(nowMillis) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nowMillis))
    }
    val dateText = remember(nowMillis) {
        SimpleDateFormat("EEEE, d MMMM", Locale("ru")).format(Date(nowMillis))
            .replaceFirstChar { it.titlecase(Locale("ru")) }
    }

    // Weather widget state (Open-Meteo keyless)
    var weatherRefreshNonce by remember { mutableIntStateOf(0) }
    var weatherState by remember { mutableStateOf<WeatherSnapshot?>(null) }
    var weatherLoading by remember { mutableStateOf(false) }
    var weatherError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(weatherEnabled, widgetConfig.weatherCity, weatherRefreshNonce) {
        if (!weatherEnabled) return@LaunchedEffect
        weatherLoading = true
        weatherError = null
        try {
            val res = StartWidgetsService.fetchWeather(widgetConfig.weatherCity)
            res.onSuccess {
                weatherState = it
            }.onFailure { err ->
                weatherError = err.message ?: "Погода недоступна"
            }
        } finally {
            weatherLoading = false
        }
    }

    // News RSS widget state
    var newsRefreshNonce by remember { mutableIntStateOf(0) }
    var newsItems by remember { mutableStateOf<List<RssNewsItem>>(emptyList()) }
    var newsLoading by remember { mutableStateOf(false) }
    var newsError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(newsEnabled, widgetConfig.newsRssUrl, newsRefreshNonce) {
        if (!newsEnabled) return@LaunchedEffect
        newsLoading = true
        newsError = null
        try {
            val res = StartWidgetsService.fetchRssNews(widgetConfig.newsRssUrl, maxItems = 7)
            res.onSuccess {
                newsItems = it
            }.onFailure { err ->
                newsError = err.message ?: "Лента недоступна"
            }
        } finally {
            newsLoading = false
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        StartPageBackdrop(
            wallpaper = settings.startPageWallpaper,
            customWallpaperPath = settings.customWallpaperPath,
            wallpaperImageUrl = settings.wallpaperImageUrl,
            dimAlpha = settings.wallpaperDimAlpha,
            blurFraction = settings.cardGlassBlur,
            isIncognito = isIncognito,
            isDarkTheme = isDarkTheme
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter)
                .imePadding(),
            contentPadding = PaddingValues(
                start = 18.dp,
                end = 18.dp,
                top = contentPaddingTop,
                bottom = contentPaddingBottom
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top bar: Quick History button & Incognito / Brand row
            item(key = "start_top_bar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (activeProfile != null) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = glassSurfaceColor,
                            border = BorderStroke(1.dp, glassBorderColor),
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .clickable(onClick = onOpenProfileSheet)
                                .testTag("start_profile_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (isIncognito) Icons.Rounded.VisibilityOff else Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = if (isIncognito) {
                                        MaterialTheme.colorScheme.tertiary
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${activeProfile.locale.flag} ${activeProfile.label}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = primaryTextColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (settings.desktopMode) {
                                    Text(
                                        text = "• ПК",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.size(1.dp))
                    }

                    Surface(
                        shape = CircleShape,
                        color = glassSurfaceColor,
                        border = BorderStroke(1.dp, glassBorderColor),
                        modifier = Modifier
                            .size(42.dp)
                            .clickable(onClick = onOpenHistory)
                            .testTag("start_history_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = stringResource(R.string.history_title),
                                tint = primaryTextColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Incognito header banner
            if (isIncognito) {
                item(key = "incognito_banner") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VisibilityOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(26.dp)
                            )
                            Text(
                                text = stringResource(R.string.browser_incognito_title),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = primaryTextColor
                            )
                        }
                        Text(
                            text = stringResource(R.string.browser_incognito_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = secondaryTextColor,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                    }
                }
            }

            // Floating Pill Search Capsule (always prominent)
            item(key = "start_search_capsule") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (useLightText) {
                            Color(0xFF141A27).copy(alpha = (cardAlpha + 0.16f).coerceIn(0.45f, 0.94f))
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            width = if (searchFocused) 1.5.dp else 1.dp,
                            color = when {
                                searchFocused -> MaterialTheme.colorScheme.primary
                                isIncognito -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)
                                else -> glassBorderColor
                            }
                        ),
                        shadowElevation = 8.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 18.dp, end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = if (isIncognito) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.size(22.dp)
                            )
                            Box(modifier = Modifier.weight(1f)) {
                                if (query.text.isEmpty()) {
                                    Text(
                                        text = stringResource(
                                            R.string.browser_search_hint_format,
                                            settings.searchEngine.displayName
                                        ),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = secondaryTextColor.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = query,
                                    onValueChange = { incoming -> query = sanitizeUrlInput(incoming) },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        color = primaryTextColor
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Uri,
                                        autoCorrectEnabled = false,
                                        capitalization = KeyboardCapitalization.None,
                                        imeAction = ImeAction.Go
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onGo = {
                                            if (query.text.isNotBlank()) {
                                                val target = query.text
                                                query = TextFieldValue("")
                                                focusManager.clearFocus()
                                                onSearchSubmit(target)
                                            }
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onFocusChanged { searchFocused = it.isFocused }
                                        .testTag("start_page_search_input")
                                )
                            }
                            if (query.text.isNotBlank()) {
                                IconButton(
                                    onClick = { query = TextFieldValue("") },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.browser_clear_url_cd),
                                        tint = secondaryTextColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clickable {
                                            val target = query.text
                                            query = TextFieldValue("")
                                            focusManager.clearFocus()
                                            onSearchSubmit(target)
                                        }
                                        .testTag("start_page_search_submit")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                            contentDescription = stringResource(R.string.browser_forward_cd),
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (searchFocused) {
                        AddressSuggestionsPanel(
                            query = query.text,
                            bookmarks = bookmarks,
                            history = history,
                            onSelectSuggestion = { chosen ->
                                query = TextFieldValue("")
                                focusManager.clearFocus()
                                onSearchSubmit(chosen)
                            },
                            onInsertText = { text ->
                                query = TextFieldValue(text, TextRange(text.length))
                            },
                            onAppendToken = { token ->
                                query = appendQuickUrlToken(query, token)
                            }
                        )
                    }
                }
            }

            // Customizable Widget Feed in user-configured order
            enabledWidgets.forEach { widget ->
                when (widget.type) {
                    StartWidgetType.CLOCK -> {
                        if (!isIncognito) {
                            item(key = "widget_clock") {
                                ClockAndStatusWidget(
                                    timeText = timeText,
                                    dateText = dateText,
                                    activeProfile = activeProfile,
                                    detectedIp = weatherState?.detectedIp,
                                    primaryColor = primaryTextColor,
                                    secondaryColor = secondaryTextColor,
                                    glassSurfaceColor = glassSurfaceColor,
                                    glassBorderColor = glassBorderColor,
                                    onClickProfile = onOpenProfileSheet
                                )
                            }
                        }
                    }

                    StartWidgetType.WEATHER -> {
                        if (!isIncognito) {
                            item(key = "widget_weather") {
                                WeatherWidgetCard(
                                    weather = weatherState,
                                    loading = weatherLoading,
                                    error = weatherError,
                                    glassSurfaceColor = glassSurfaceColor,
                                    glassBorderColor = glassBorderColor,
                                    primaryColor = primaryTextColor,
                                    secondaryColor = secondaryTextColor,
                                    onRefresh = { weatherRefreshNonce += 1 }
                                )
                            }
                        }
                    }

                    StartWidgetType.BOOKMARKS -> {
                        item(key = "widget_bookmarks") {
                            BookmarksTableauSection(
                                bookmarks = bookmarks,
                                tileColor = glassSurfaceColor,
                                borderColor = glassBorderColor,
                                titleColor = primaryTextColor,
                                secondaryColor = secondaryTextColor,
                                onOpenBookmark = onOpenBookmark,
                                onLongPressBookmark = { manageTileBookmark = it },
                                onAddBookmarkClick = onAddBookmarkClick
                            )
                        }
                    }

                    StartWidgetType.NEWS -> {
                        if (!isIncognito) {
                            item(key = "widget_news") {
                                NewsRssWidgetCard(
                                    items = newsItems,
                                    loading = newsLoading,
                                    error = newsError,
                                    rssUrl = widgetConfig.newsRssUrl,
                                    glassSurfaceColor = glassSurfaceColor,
                                    glassBorderColor = glassBorderColor,
                                    primaryColor = primaryTextColor,
                                    secondaryColor = secondaryTextColor,
                                    onOpenArticle = onOpenNewTabWithUrl,
                                    onRefresh = { newsRefreshNonce += 1 }
                                )
                            }
                        }
                    }
                }
            }

            item(key = "start_bottom_spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    val selectedForManage = manageTileBookmark
    if (selectedForManage != null) {
        AlertDialog(
            onDismissRequest = { manageTileBookmark = null },
            title = {
                Text(
                    text = selectedForManage.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = selectedForManage.url,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                manageTileBookmark = null
                                onEditBookmark(selectedForManage)
                            }
                            .testTag("bookmark_edit_${selectedForManage.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(stringResource(R.string.start_tile_edit))
                        }
                    }
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                manageTileBookmark = null
                                onRemoveBookmark(selectedForManage.id)
                            }
                            .testTag("bookmark_delete_${selectedForManage.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = stringResource(R.string.start_tile_delete),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { manageTileBookmark = null }) {
                    Text(stringResource(R.string.profiles_cancel))
                }
            }
        )
    }
}

@Composable
private fun ClockAndStatusWidget(
    timeText: String,
    dateText: String,
    activeProfile: DeviceProfile?,
    detectedIp: String?,
    primaryColor: Color,
    secondaryColor: Color,
    glassSurfaceColor: Color,
    glassBorderColor: Color,
    onClickProfile: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("widget_clock_card"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = timeText,
            style = MaterialTheme.typography.displayLarge.copy(
                fontWeight = FontWeight.Light,
                letterSpacing = (-2.0).sp
            ),
            color = primaryColor
        )
        Text(
            text = dateText,
            style = MaterialTheme.typography.bodyMedium,
            color = secondaryColor
        )
        if (activeProfile != null) {
            Spacer(modifier = Modifier.height(2.dp))
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = glassSurfaceColor,
                border = BorderStroke(1.dp, glassBorderColor),
                modifier = Modifier.clickable(onClick = onClickProfile)
            ) {
                Text(
                    text = buildString {
                        append("GeckoView • ${activeProfile.locale.countryName}")
                        if (!detectedIp.isNullOrBlank()) {
                            append(" • IP $detectedIp")
                        }
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = secondaryColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun WeatherWidgetCard(
    weather: WeatherSnapshot?,
    loading: Boolean,
    error: String?,
    glassSurfaceColor: Color,
    glassBorderColor: Color,
    primaryColor: Color,
    secondaryColor: Color,
    onRefresh: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = glassSurfaceColor,
        border = BorderStroke(1.dp, glassBorderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("widget_weather_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            when {
                loading && weather == null -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.widget_weather_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = secondaryColor
                        )
                    }
                }

                weather != null -> {
                    val icon = when (weather.kind) {
                        WeatherConditionKind.CLEAR -> Icons.Rounded.WbSunny
                        WeatherConditionKind.PARTLY_CLOUDY -> Icons.Rounded.FilterDrama
                        WeatherConditionKind.CLOUDY -> Icons.Rounded.Cloud
                        WeatherConditionKind.FOG -> Icons.Rounded.Grain
                        WeatherConditionKind.RAIN -> Icons.Rounded.WaterDrop
                        WeatherConditionKind.SNOW -> Icons.Rounded.AcUnit
                        WeatherConditionKind.THUNDERSTORM -> Icons.Rounded.Thunderstorm
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = weather.conditionLabel,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "${if (weather.temperatureC > 0) "+" else ""}${weather.temperatureC}°",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = primaryColor
                                )
                                Text(
                                    text = weather.conditionLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = primaryColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = weather.city,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = secondaryColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Air,
                                    contentDescription = null,
                                    tint = secondaryColor,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${weather.windSpeedKmh} км/ч",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = secondaryColor
                                )
                            }
                        }
                    }
                }

                else -> {
                    Text(
                        text = error ?: stringResource(R.string.widget_weather_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = secondaryColor,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            IconButton(
                onClick = onRefresh,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("widget_weather_refresh")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.browser_reload_cd),
                    tint = secondaryColor,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun BookmarksTableauSection(
    bookmarks: List<BookmarkItem>,
    tileColor: Color,
    borderColor: Color,
    titleColor: Color,
    secondaryColor: Color,
    onOpenBookmark: (String) -> Unit,
    onLongPressBookmark: (BookmarkItem) -> Unit,
    onAddBookmarkClick: () -> Unit
) {
    // 4-column responsive grid rendered inline inside LazyColumn
    val allEntries: List<BookmarkItem?> = bookmarks + listOf(null)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("widget_bookmarks_grid"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        allEntries.chunked(4).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { item ->
                    if (item != null) {
                        TableauBookmarkTile(
                            bookmark = item,
                            tileColor = tileColor,
                            borderColor = borderColor,
                            titleColor = titleColor,
                            onClick = { onOpenBookmark(item.url) },
                            onLongClick = { onLongPressBookmark(item) },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        TableauAddTile(
                            tileColor = tileColor,
                            borderColor = borderColor,
                            titleColor = secondaryColor,
                            onClick = onAddBookmarkClick,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                val remainder = 4 - rowItems.size
                repeat(remainder) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun NewsRssWidgetCard(
    items: List<RssNewsItem>,
    loading: Boolean,
    error: String?,
    rssUrl: String,
    glassSurfaceColor: Color,
    glassBorderColor: Color,
    primaryColor: Color,
    secondaryColor: Color,
    onOpenArticle: (String) -> Unit,
    onRefresh: () -> Unit
) {
    val hostLabel = remember(rssUrl) {
        runCatching { Uri.parse(rssUrl).host?.removePrefix("www.") }.getOrNull() ?: "RSS"
    }
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = glassSurfaceColor,
        border = BorderStroke(1.dp, glassBorderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("widget_news_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                        imageVector = Icons.Rounded.Newspaper,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.widget_news_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = primaryColor
                    )
                    Text(
                        text = "• $hostLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = secondaryColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("widget_news_refresh")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.browser_reload_cd),
                        tint = secondaryColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            when {
                loading && items.isEmpty() -> {
                    Row(
                        modifier = Modifier.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.widget_news_loading),
                            style = MaterialTheme.typography.bodySmall,
                            color = secondaryColor
                        )
                    }
                }

                items.isNotEmpty() -> {
                    items.forEachIndexed { idx, article ->
                        if (idx > 0) {
                            HorizontalDivider(color = glassBorderColor.copy(alpha = 0.65f))
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onOpenArticle(article.link) }
                                .padding(vertical = 6.dp)
                                .testTag("news_item_$idx"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = article.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = primaryColor,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val meta = listOf(article.source, article.pubDate)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" • ")
                                if (meta.isNotBlank()) {
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = secondaryColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                tint = secondaryColor.copy(alpha = 0.8f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                else -> {
                    Text(
                        text = error ?: stringResource(R.string.widget_news_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = secondaryColor,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun StartPageBackdrop(
    wallpaper: StartPageWallpaper,
    customWallpaperPath: String,
    wallpaperImageUrl: String,
    dimAlpha: Float,
    blurFraction: Float,
    isIncognito: Boolean,
    isDarkTheme: Boolean
) {
    val context = LocalContext.current
    val effectiveWallpaper = if (isIncognito) StartPageWallpaper.GRAPHITE else wallpaper
    val hasValidCustomFile = remember(customWallpaperPath) {
        customWallpaperPath.isNotBlank() && File(customWallpaperPath).exists()
    }
    val hasRemoteWallpaper = (effectiveWallpaper == StartPageWallpaper.BING_DAILY ||
        effectiveWallpaper == StartPageWallpaper.PICSUM_RANDOM) &&
        wallpaperImageUrl.isNotBlank()
    val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurFraction > 0.04f) {
        Modifier.blur((blurFraction * 18f).dp)
    } else {
        Modifier
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            effectiveWallpaper == StartPageWallpaper.CUSTOM && hasValidCustomFile -> {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(File(customWallpaperPath))
                        .crossfade(true)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(blurModifier)
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = dimAlpha.coerceIn(0f, 0.80f)))
                )
            }

            hasRemoteWallpaper -> {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(wallpaperImageUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(blurModifier)
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = dimAlpha.coerceIn(0f, 0.80f)))
                )
            }

            effectiveWallpaper == StartPageWallpaper.AMOLED_BLACK -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                )
            }

            effectiveWallpaper == StartPageWallpaper.CLEAN -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                )
            }

            else -> {
                val colors = wallpaperGradientColors(effectiveWallpaper, isDarkTheme)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(colors = colors))
                )
                val glowPrimary = when (effectiveWallpaper) {
                    StartPageWallpaper.COSMOS -> Color(0xFF4F46E5).copy(alpha = 0.28f)
                    StartPageWallpaper.AURORA -> Color(0xFF10E5A0).copy(alpha = 0.24f)
                    StartPageWallpaper.SUNSET -> Color(0xFFF97316).copy(alpha = 0.26f)
                    else -> Color(0xFF64748B).copy(alpha = 0.16f)
                }
                val glowSecondary = when (effectiveWallpaper) {
                    StartPageWallpaper.COSMOS -> Color(0xFF06B6D4).copy(alpha = 0.20f)
                    StartPageWallpaper.AURORA -> Color(0xFF38BDF8).copy(alpha = 0.20f)
                    StartPageWallpaper.SUNSET -> Color(0xFFEC4899).copy(alpha = 0.22f)
                    else -> Color(0xFF334155).copy(alpha = 0.16f)
                }
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (size.width <= 0f || size.height <= 0f) return@Canvas
                    val r1 = (size.width * 0.85f).coerceAtLeast(1f)
                    val r2 = (size.width * 0.8f).coerceAtLeast(1f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(glowPrimary, Color.Transparent),
                            center = Offset(size.width * 0.2f, size.height * 0.18f),
                            radius = r1
                        ),
                        radius = r1,
                        center = Offset(size.width * 0.2f, size.height * 0.18f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(glowSecondary, Color.Transparent),
                            center = Offset(size.width * 0.85f, size.height * 0.72f),
                            radius = r2
                        ),
                        radius = r2,
                        center = Offset(size.width * 0.85f, size.height * 0.72f)
                    )
                }
                if (dimAlpha > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = (dimAlpha * 0.7f).coerceIn(0f, 0.72f)))
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TableauBookmarkTile(
    bookmark: BookmarkItem,
    tileColor: Color,
    borderColor: Color,
    titleColor: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val host = remember(bookmark.url) {
        runCatching { Uri.parse(bookmark.url).host.orEmpty() }.getOrDefault("")
    }
    val faviconUrl = remember(host) {
        if (host.isNotBlank()) "https://www.google.com/s2/favicons?sz=64&domain=${Uri.encode(host)}" else ""
    }
    val initial = remember(bookmark.title, host) {
        bookmark.title.trim().firstOrNull()?.uppercaseChar()?.toString()
            ?: host.firstOrNull()?.uppercaseChar()?.toString()
            ?: "W"
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = tileColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .height(94.dp)
            .clip(RoundedCornerShape(18.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("bookmark_tile_${bookmark.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                if (faviconUrl.isNotBlank()) {
                    SubcomposeAsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(faviconUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = bookmark.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(6.dp)),
                        loading = { MonogramFallback(initial = initial) },
                        error = { MonogramFallback(initial = initial) }
                    )
                } else {
                    MonogramFallback(initial = initial)
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = bookmark.title,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun MonogramFallback(initial: String) {
    Text(
        text = initial,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun TableauAddTile(
    tileColor: Color,
    borderColor: Color,
    titleColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = tileColor.copy(alpha = (tileColor.alpha * 0.72f).coerceIn(0.22f, 0.85f)),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .height(94.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("start_add_bookmark_button")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.browser_bookmarks_add),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.start_tile_add),
                style = MaterialTheme.typography.labelSmall,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

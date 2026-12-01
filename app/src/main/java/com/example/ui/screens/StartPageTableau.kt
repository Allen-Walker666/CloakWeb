package com.example.ui.screens

import android.net.Uri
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.BookmarkItem
import com.example.data.BrowserSettings
import com.example.data.DeviceProfile
import com.example.data.HistoryEntry
import com.example.data.StartPageWallpaper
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
    onAddBookmarkClick: () -> Unit,
    onEditBookmark: (BookmarkItem) -> Unit,
    onRemoveBookmark: (String) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenProfileSheet: () -> Unit
) {
    val isDarkTheme = isCloakDarkTheme(settings.themeMode)
    val hasRichWallpaper = isIncognito || settings.startPageWallpaper != StartPageWallpaper.CLEAN
    val useLightText = hasRichWallpaper || isDarkTheme
    val primaryTextColor = if (useLightText) Color(0xFFF3F6FA) else MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = if (useLightText) Color(0xFFD0D9E6) else MaterialTheme.colorScheme.onSurfaceVariant
    val glassSurfaceColor = when {
        useLightText -> Color(0xFF111622).copy(alpha = 0.62f)
        else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
    }
    val glassBorderColor = when {
        useLightText -> Color.White.copy(alpha = 0.14f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    var query by remember { mutableStateOf(TextFieldValue("")) }
    var searchFocused by remember { mutableStateOf(false) }
    var manageTileBookmark by remember { mutableStateOf<BookmarkItem?>(null) }
    val focusManager = LocalFocusManager.current

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(settings.showStartClockWidget) {
        if (!settings.showStartClockWidget) return@LaunchedEffect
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

    Box(modifier = Modifier.fillMaxSize()) {
        // Atmospheric background: clean / gradient / custom gallery image + dim scrim
        StartPageBackdrop(
            wallpaper = settings.startPageWallpaper,
            customWallpaperPath = settings.customWallpaperPath,
            dimAlpha = settings.wallpaperDimAlpha,
            isIncognito = isIncognito,
            isDarkTheme = isDarkTheme
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top bar: Active identity glass pill + History button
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
                            if (activeProfile.isDesktop) {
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

            // Minimalist Clock & Brand / Incognito header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (isIncognito) {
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
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                    )
                } else if (settings.showStartClockWidget) {
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontWeight = FontWeight.Light,
                            letterSpacing = (-1.5).sp
                        ),
                        color = primaryTextColor
                    )
                    Text(
                        text = dateText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = secondaryTextColor
                    )
                } else {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.5).sp
                        ),
                        color = primaryTextColor
                    )
                }
            }

            // Floating Pill Search Capsule (Yandex Browser style)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (useLightText) {
                        Color(0xFF141A27).copy(alpha = 0.82f)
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
                                    color = secondaryTextColor.copy(alpha = 0.82f),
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
                            query = TextFieldValue(text, androidx.compose.ui.text.TextRange(text.length))
                        },
                        onAppendToken = { token ->
                            query = appendQuickUrlToken(query, token)
                        }
                    )
                }
            }

            // Yandex-style Tableau Bookmark Grid
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 96.dp),
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 4.dp, bottom = 18.dp)
            ) {
                items(items = bookmarks, key = { it.id }) { bookmark ->
                    TableauBookmarkTile(
                        bookmark = bookmark,
                        tileColor = glassSurfaceColor,
                        borderColor = glassBorderColor,
                        titleColor = primaryTextColor,
                        onClick = { onOpenBookmark(bookmark.url) },
                        onLongClick = { manageTileBookmark = bookmark }
                    )
                }

                item(key = "tableau_add_tile") {
                    TableauAddTile(
                        tileColor = glassSurfaceColor,
                        borderColor = glassBorderColor,
                        titleColor = secondaryTextColor,
                        onClick = onAddBookmarkClick
                    )
                }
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
private fun StartPageBackdrop(
    wallpaper: StartPageWallpaper,
    customWallpaperPath: String,
    dimAlpha: Float,
    isIncognito: Boolean,
    isDarkTheme: Boolean
) {
    val context = LocalContext.current
    val effectiveWallpaper = if (isIncognito) StartPageWallpaper.GRAPHITE else wallpaper
    val hasValidCustomFile = remember(customWallpaperPath) {
        customWallpaperPath.isNotBlank() && File(customWallpaperPath).exists()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (effectiveWallpaper == StartPageWallpaper.CUSTOM && hasValidCustomFile) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(File(customWallpaperPath))
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Configurable readability scrim over custom gallery wallpaper
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = dimAlpha.coerceIn(0f, 0.85f)))
            )
        } else if (effectiveWallpaper == StartPageWallpaper.CLEAN) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            )
        } else {
            val colors = wallpaperGradientColors(effectiveWallpaper, isDarkTheme)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(colors = colors))
            )
            // Ambient glow orbs for premium depth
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
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glowPrimary, Color.Transparent),
                        center = Offset(size.width * 0.2f, size.height * 0.18f),
                        radius = size.width * 0.85f
                    ),
                    radius = size.width * 0.85f,
                    center = Offset(size.width * 0.2f, size.height * 0.18f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glowSecondary, Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.72f),
                        radius = size.width * 0.8f
                    ),
                    radius = size.width * 0.8f,
                    center = Offset(size.width * 0.85f, size.height * 0.72f)
                )
            }
            if (dimAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = (dimAlpha * 0.65f).coerceIn(0f, 0.7f)))
                )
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
    onLongClick: () -> Unit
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
        shape = RoundedCornerShape(20.dp),
        color = tileColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .height(104.dp)
            .clip(RoundedCornerShape(20.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("bookmark_tile_${bookmark.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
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
                            .size(28.dp)
                            .clip(RoundedCornerShape(6.dp)),
                        loading = {
                            MonogramFallback(initial = initial)
                        },
                        error = {
                            MonogramFallback(initial = initial)
                        }
                    )
                } else {
                    MonogramFallback(initial = initial)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = bookmark.title,
                style = MaterialTheme.typography.labelMedium,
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
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = tileColor.copy(alpha = (tileColor.alpha * 0.72f).coerceIn(0.25f, 0.85f)),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .height(104.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("start_add_bookmark_button")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.browser_bookmarks_add),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.start_tile_add),
                style = MaterialTheme.typography.labelMedium,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

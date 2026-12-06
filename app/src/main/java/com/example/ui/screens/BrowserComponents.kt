package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChromeReaderMode
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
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
import com.example.R
import com.example.data.DeviceProfile
import com.example.data.ToolbarButtonConfig
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.abs

internal data class WebContextTarget(
    val linkUrl: String?,
    val imageUrl: String?
)

@Composable
internal fun WebContextMenuDialog(
    target: WebContextTarget,
    onOpenNewTab: (String) -> Unit,
    onOpenInNewContainer: (String) -> Unit,
    onCopyLink: (String) -> Unit,
    onDownloadImage: (String) -> Unit,
    onOpenImageNewTab: (String) -> Unit,
    onShare: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val headerUrl = target.linkUrl ?: target.imageUrl.orEmpty()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = headerUrl,
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (target.imageUrl != null) {
                    ContextMenuRow(
                        icon = Icons.Rounded.Download,
                        label = stringResource(R.string.browser_context_download_image),
                        testTag = "context_download_image",
                        onClick = {
                            onDismiss()
                            onDownloadImage(target.imageUrl)
                        }
                    )
                    ContextMenuRow(
                        icon = Icons.Rounded.Image,
                        label = stringResource(R.string.browser_context_open_image_new_tab),
                        testTag = "context_open_image_new_tab",
                        onClick = {
                            onDismiss()
                            onOpenImageNewTab(target.imageUrl)
                        }
                    )
                }

                if (target.linkUrl != null) {
                    ContextMenuRow(
                        icon = Icons.AutoMirrored.Rounded.OpenInNew,
                        label = stringResource(R.string.browser_context_open_new_tab),
                        testTag = "context_open_new_tab",
                        onClick = {
                            onDismiss()
                            onOpenNewTab(target.linkUrl)
                        }
                    )
                    ContextMenuRow(
                        icon = Icons.Rounded.Shield,
                        label = stringResource(R.string.browser_context_open_new_container),
                        testTag = "context_open_new_container",
                        onClick = {
                            onDismiss()
                            onOpenInNewContainer(target.linkUrl)
                        }
                    )
                    ContextMenuRow(
                        icon = Icons.Rounded.ContentCopy,
                        label = stringResource(R.string.browser_context_copy_link),
                        testTag = "context_copy_link",
                        onClick = {
                            onDismiss()
                            onCopyLink(target.linkUrl)
                        }
                    )
                }

                val shareUrl = target.linkUrl ?: target.imageUrl
                if (shareUrl != null) {
                    ContextMenuRow(
                        icon = Icons.Rounded.Share,
                        label = stringResource(R.string.browser_context_share),
                        testTag = "context_share",
                        onClick = {
                            onDismiss()
                            onShare(shareUrl)
                        }
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.profiles_cancel))
            }
        }
    )
}

@Composable
private fun ContextMenuRow(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
internal fun BrowserTopBar(
    addressValue: TextFieldValue,
    isFocused: Boolean,
    isStartPage: Boolean,
    isIncognito: Boolean,
    isBookmarked: Boolean,
    isDesktopMode: Boolean,
    tabCount: Int,
    searchEngineName: String,
    activeProfile: DeviceProfile? = null,
    onProfileBadgeClick: () -> Unit = {},
    onAddressChange: (TextFieldValue) -> Unit,
    onFocusChange: (Boolean) -> Unit,
    onSubmit: () -> Unit,
    onClearInput: () -> Unit,
    onReload: () -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenTabs: () -> Unit,
    onSwipeNextTab: () -> Unit,
    onSwipePrevTab: () -> Unit,
    focusRequester: FocusRequester? = null
) {
    val density = LocalDensity.current
    val horizontalThresholdPx = remember(density) { with(density) { 48.dp.toPx() } }
    val downThresholdPx = remember(density) { with(density) { 42.dp.toPx() } }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(isFocused, tabCount) {
                if (isFocused) return@pointerInput
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial
                    )
                    var totalX = 0f
                    var totalY = 0f
                    var lockedHorizontal = false
                    var lockedDown = false
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (lockedHorizontal && tabCount > 1 && abs(totalX) >= horizontalThresholdPx) {
                                if (totalX < 0f) onSwipeNextTab() else onSwipePrevTab()
                            } else if (lockedDown && totalY >= downThresholdPx && totalY > abs(totalX)) {
                                onOpenTabs()
                            }
                            break
                        }
                        val delta = change.positionChange()
                        totalX += delta.x
                        totalY += delta.y
                        if (!lockedHorizontal && !lockedDown) {
                            if (tabCount > 1 && abs(totalX) > touchSlop && abs(totalX) > abs(totalY) * 1.2f) {
                                lockedHorizontal = true
                            } else if (totalY > touchSlop && totalY > abs(totalX) * 1.4f) {
                                lockedDown = true
                            }
                        }
                        if (lockedHorizontal || lockedDown) {
                            change.consume()
                        }
                    }
                }
            }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = if (isIncognito) {
                MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.42f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f)
            },
            border = BorderStroke(
                width = if (isFocused) 1.5.dp else 1.dp,
                color = when {
                    isFocused -> MaterialTheme.colorScheme.primary
                    isIncognito -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.65f)
                    else -> Color.White.copy(alpha = 0.14f)
                }
            ),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 10.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!isFocused && activeProfile != null) {
                    val profileBadgeCd = stringResource(R.string.browser_profile_badge_cd)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isIncognito) {
                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.8f)
                        } else {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isIncognito) {
                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                            }
                        ),
                        modifier = Modifier
                            .clickable(
                                onClickLabel = profileBadgeCd,
                                onClick = onProfileBadgeClick
                            )
                            .testTag("browser_top_profile_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = activeProfile.locale.flag,
                                style = MaterialTheme.typography.labelMedium
                            )
                            Text(
                                text = activeProfile.locale.countryCode,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (isIncognito) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            )
                        }
                    }
                } else {
                    Icon(
                        imageVector = when {
                            isIncognito -> Icons.Rounded.VisibilityOff
                            isStartPage -> Icons.Rounded.Search
                            else -> Icons.Rounded.Lock
                        },
                        contentDescription = null,
                        tint = when {
                            isIncognito -> MaterialTheme.colorScheme.tertiary
                            isStartPage -> MaterialTheme.colorScheme.onSurfaceVariant
                            else -> MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier
                            .padding(start = 4.dp)
                            .size(18.dp)
                    )
                }

                if (isDesktopMode && !isStartPage) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = stringResource(R.string.browser_desktop_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (addressValue.text.isEmpty()) {
                        Text(
                            text = stringResource(R.string.browser_search_hint_format, searchEngineName),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = addressValue,
                        onValueChange = { incoming -> onAddressChange(sanitizeUrlInput(incoming)) },
                        singleLine = true,
                        maxLines = 1,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            autoCorrectEnabled = false,
                            capitalization = KeyboardCapitalization.None,
                            imeAction = ImeAction.Go
                        ),
                        keyboardActions = KeyboardActions(onGo = { onSubmit() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                            .onFocusChanged { onFocusChange(it.isFocused) }
                            .testTag("browser_url_input")
                    )
                }

                if (isFocused && addressValue.text.isNotEmpty()) {
                    IconButton(
                        onClick = onClearInput,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("browser_clear_url_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.browser_clear_url_cd),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else if (!isStartPage) {
                    IconButton(
                        onClick = onToggleBookmark,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("browser_bookmark_button")
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                            contentDescription = stringResource(R.string.browser_bookmark_cd),
                            tint = if (isBookmarked) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(20.dp)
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
        }
    }
}

@Composable
internal fun FindInPageBar(
    query: String,
    activeMatchOrdinal: Int,
    totalMatches: Int,
    onQueryChange: (String) -> Unit,
    onFindPrev: () -> Unit,
    onFindNext: () -> Unit,
    onClose: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.browser_find_placeholder),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onFindNext() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("find_in_page_input")
                )
            }
            if (query.isNotEmpty()) {
                val displayActive = if (totalMatches > 0) activeMatchOrdinal + 1 else 0
                Text(
                    text = "$displayActive/$totalMatches",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            IconButton(
                onClick = onFindPrev,
                enabled = totalMatches > 0,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("find_in_page_prev")
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = stringResource(R.string.browser_find_prev_cd)
                )
            }
            IconButton(
                onClick = onFindNext,
                enabled = totalMatches > 0,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("find_in_page_next")
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.browser_find_next_cd)
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("find_in_page_close")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.browser_find_close_cd)
                )
            }
        }
    }
}

@Composable
internal fun BrowserToolbar(
    toolbarConfig: ToolbarButtonConfig,
    canGoBack: Boolean,
    canGoForward: Boolean,
    isStartPage: Boolean,
    isIncognito: Boolean,
    showPageActions: Boolean,
    isBookmarked: Boolean,
    isDesktopMode: Boolean,
    isPageTranslated: Boolean,
    isPageTranslating: Boolean,
    tabCount: Int,
    aiEnabled: Boolean,
    appLockEnabled: Boolean,
    hasActiveTempAccount: Boolean,
    isCreatingTempAccount: Boolean,
    activeProfile: DeviceProfile?,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onHome: () -> Unit,
    onReload: () -> Unit = {},
    onToggleBookmark: () -> Unit,
    onOpenAiSheet: () -> Unit,
    onHistory: () -> Unit,
    onOpenTabs: () -> Unit,
    onOpenProfileSheet: () -> Unit,
    onOpenProfilesTab: () -> Unit,
    onOpenExtensions: () -> Unit = {},
    onOpenSettingsTab: () -> Unit,
    onCreateTempAccount: () -> Unit,
    onOpenTempAccountPanel: () -> Unit,
    onToggleTranslateRu: () -> Unit,
    onToggleReaderMode: () -> Unit,
    onFindInPage: () -> Unit,
    onSharePage: () -> Unit,
    onNewTab: () -> Unit,
    onNewIncognitoTab: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onLockApp: () -> Unit,
    containerColor: Color = Color.Transparent
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        color = containerColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            // 1. Назад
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

            // 2. Вперёд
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

            // 3. Домой
            IconButton(
                onClick = onHome,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("browser_home_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Home,
                    contentDescription = stringResource(R.string.browser_home_cd)
                )
            }

            // 4. Новая вкладка (+)
            IconButton(
                onClick = onNewTab,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("browser_toolbar_new_tab_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = stringResource(R.string.browser_menu_new_tab),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 5. Счётчик вкладок
            IconButton(
                onClick = onOpenTabs,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("browser_tabs_button")
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(
                        1.5.dp,
                        if (isIncognito) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.size(24.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (tabCount > 99) "99" else tabCount.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isIncognito) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                    }
                }
            }

            // 6. Бейдж профиля
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .clickable(onClick = onOpenProfileSheet)
                    .testTag("browser_bottom_profile_pill")
            ) {
                Text(
                    text = activeProfile?.locale?.flag ?: "🌐",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }

            // 7. Меню (⋮)
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("browser_menu_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.browser_menu_cd),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    modifier = Modifier.widthIn(min = 230.dp, max = 320.dp)
                ) {
                    // ИИ-помощник
                    if (aiEnabled) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.browser_menu_ai),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            onClick = {
                                menuExpanded = false
                                onOpenAiSheet()
                            },
                            modifier = Modifier.testTag("browser_menu_ai")
                        )
                    }

                    // В закладки
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (isBookmarked) {
                                    stringResource(R.string.browser_menu_bookmark_remove)
                                } else {
                                    stringResource(R.string.browser_menu_bookmark)
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                                contentDescription = null,
                                tint = if (isBookmarked) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        },
                        enabled = showPageActions,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        onClick = {
                            menuExpanded = false
                            onToggleBookmark()
                        },
                        modifier = Modifier.testTag("browser_menu_bookmark")
                    )

                    // Перевод страницы
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = when {
                                    isPageTranslating -> stringResource(R.string.browser_translate_in_progress)
                                    isPageTranslated -> stringResource(R.string.browser_menu_translate_toggle_on)
                                    else -> stringResource(R.string.browser_menu_translate_toggle_off)
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Translate,
                                contentDescription = null,
                                tint = if (isPageTranslated) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        },
                        trailingIcon = if (isPageTranslated) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        } else {
                            null
                        },
                        enabled = showPageActions && !isPageTranslating,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        onClick = {
                            menuExpanded = false
                            onToggleTranslateRu()
                        },
                        modifier = Modifier.testTag("browser_menu_translate_ru")
                    )

                    // Режим чтения
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.browser_menu_reader_mode),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.ChromeReaderMode, contentDescription = null)
                        },
                        enabled = showPageActions,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        onClick = {
                            menuExpanded = false
                            onToggleReaderMode()
                        },
                        modifier = Modifier.testTag("browser_menu_reader_mode")
                    )

                    // Найти на странице
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.browser_menu_find_in_page),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.FindInPage, contentDescription = null)
                        },
                        enabled = !isStartPage,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        onClick = {
                            menuExpanded = false
                            onFindInPage()
                        },
                        modifier = Modifier.testTag("browser_menu_find")
                    )

                    // Поделиться ссылкой
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.browser_menu_share),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Share, contentDescription = null)
                        },
                        enabled = showPageActions,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        onClick = {
                            menuExpanded = false
                            onSharePage()
                        },
                        modifier = Modifier.testTag("browser_menu_share")
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                    // Новая вкладка
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.browser_menu_new_tab),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                        },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        onClick = {
                            menuExpanded = false
                            onNewTab()
                        },
                        modifier = Modifier.testTag("browser_menu_new_tab")
                    )

                    // Новая вкладка Инкогнито
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.browser_menu_new_incognito_tab),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.VisibilityOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                        },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        onClick = {
                            menuExpanded = false
                            onNewIncognitoTab()
                        },
                        modifier = Modifier.testTag("browser_menu_new_incognito")
                    )

                    // Обновить
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.browser_menu_reload),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        onClick = {
                            menuExpanded = false
                            onReload()
                        },
                        modifier = Modifier.testTag("browser_menu_reload")
                    )

                    // История
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.history_title),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.History, contentDescription = null)
                        },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        onClick = {
                            menuExpanded = false
                            onHistory()
                        },
                        modifier = Modifier.testTag("browser_menu_history")
                    )

                    // Версия для ПК
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.browser_menu_desktop_mode),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.DesktopWindows, contentDescription = null)
                        },
                        trailingIcon = if (isDesktopMode) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        } else {
                            null
                        },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        onClick = {
                            menuExpanded = false
                            onToggleDesktopMode()
                        },
                        modifier = Modifier.testTag("browser_menu_desktop")
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (isCreatingTempAccount) {
                                    stringResource(R.string.temp_account_creating)
                                } else {
                                    stringResource(R.string.browser_menu_create_temp_account)
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.AlternateEmail,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        enabled = !isCreatingTempAccount,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        onClick = {
                            menuExpanded = false
                            onCreateTempAccount()
                        },
                        modifier = Modifier.testTag("browser_menu_create_temp_account")
                    )
                    if (hasActiveTempAccount) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.browser_menu_open_temp_panel),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.MarkEmailUnread,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            },
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            onClick = {
                                menuExpanded = false
                                onOpenTempAccountPanel()
                            },
                            modifier = Modifier.testTag("browser_menu_open_temp_panel")
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.browser_menu_open_profiles),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Shield, contentDescription = null)
                        },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        onClick = {
                            menuExpanded = false
                            onOpenProfilesTab()
                        },
                        modifier = Modifier.testTag("browser_menu_profiles")
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.browser_menu_extensions),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Extension,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        onClick = {
                            menuExpanded = false
                            onOpenExtensions()
                        },
                        modifier = Modifier.testTag("browser_menu_extensions")
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.browser_menu_open_settings),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Edit, contentDescription = null)
                        },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        onClick = {
                            menuExpanded = false
                            onOpenSettingsTab()
                        },
                        modifier = Modifier.testTag("browser_menu_settings")
                    )
                    if (appLockEnabled) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.browser_menu_lock_now),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            onClick = {
                                menuExpanded = false
                                onLockApp()
                            },
                            modifier = Modifier.testTag("browser_menu_lock")
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun RendererRecoveryCard(
    onRestart: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .padding(24.dp)
            .fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = stringResource(R.string.browser_renderer_crashed_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.browser_renderer_crashed_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onRestart,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("renderer_restart_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.browser_renderer_restart))
            }
        }
    }
}

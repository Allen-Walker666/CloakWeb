package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BookmarkItem
import com.example.data.HistoryEntry
import com.example.data.SearchSuggestionsService
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay

/**
 * Removes accidental spaces around dots (e.g. "youtube. com" -> "youtube.com",
 * "github .com" -> "github.com") that mobile keyboards often auto-insert after '.',
 * while leaving regular multi-word search queries untouched.
 */
internal fun sanitizeUrlInput(incoming: TextFieldValue): TextFieldValue {
    val raw = incoming.text
    if (!raw.contains('.')) return incoming

    val firstDot = raw.indexOf('.')
    val beforeDot = raw.substring(0, firstDot)
    // Only strip spaces around dots when the user appears to be typing a domain/URL
    // (no word spaces before the first dot, or only trailing space right before the dot).
    val looksLikeUrlAttempt = !beforeDot.trimEnd().contains(' ')
    if (!looksLikeUrlAttempt) return incoming

    val sanitized = raw.replace(Regex("\\s*\\.\\s*"), ".")
    if (sanitized == raw) return incoming

    val delta = raw.length - sanitized.length
    val newCursor = (incoming.selection.end - delta).coerceIn(0, sanitized.length)
    return incoming.copy(
        text = sanitized,
        selection = TextRange(newCursor)
    )
}

internal fun appendQuickUrlToken(current: TextFieldValue, token: String): TextFieldValue {
    val base = current.text.trimEnd()
    val updated = if (token.startsWith(".") && base.endsWith(".")) {
        base.dropLast(1) + token
    } else if (token == "/" && base.endsWith("/")) {
        base
    } else {
        base + token
    }
    return TextFieldValue(
        text = updated,
        selection = TextRange(updated.length)
    )
}

private enum class SuggestionKind {
    BOOKMARK,
    HISTORY,
    SEARCH
}

private data class SuggestionRowModel(
    val id: String,
    val title: String,
    val subtitle: String?,
    val actionValue: String,
    val kind: SuggestionKind
)

private val QUICK_URL_TOKENS = listOf(".com", ".ru", ".ai", ".org", "/")

@Composable
internal fun AddressSuggestionsPanel(
    query: String,
    bookmarks: List<BookmarkItem>,
    history: List<HistoryEntry>,
    onSelectSuggestion: (String) -> Unit,
    onInsertText: (String) -> Unit,
    onAppendToken: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val trimmed = query.trim()
    var liveSuggestions by remember { mutableStateOf<List<String>>(emptyList()) }

    LaunchedEffect(trimmed) {
        if (trimmed.length < 2 || trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            liveSuggestions = emptyList()
            return@LaunchedEffect
        }
        delay(220L)
        liveSuggestions = SearchSuggestionsService.fetchSuggestions(trimmed, limit = 5)
    }

    val combinedRows = remember(trimmed, bookmarks, history, liveSuggestions) {
        if (trimmed.isEmpty()) {
            emptyList()
        } else {
            val lower = trimmed.lowercase()
            val seenUrls = HashSet<String>()
            val out = mutableListOf<SuggestionRowModel>()

            bookmarks
                .filter {
                    it.title.lowercase().contains(lower) || it.url.lowercase().contains(lower)
                }
                .take(3)
                .forEach { bm ->
                    seenUrls.add(bm.url.lowercase())
                    val host = runCatching { Uri.parse(bm.url).host }.getOrNull().orEmpty()
                    out.add(
                        SuggestionRowModel(
                            id = "bm_${bm.id}",
                            title = bm.title,
                            subtitle = host.ifBlank { bm.url },
                            actionValue = bm.url,
                            kind = SuggestionKind.BOOKMARK
                        )
                    )
                }

            history
                .filter { entry ->
                    !seenUrls.contains(entry.url.lowercase()) &&
                        (entry.title.lowercase().contains(lower) || entry.url.lowercase().contains(lower))
                }
                .distinctBy { it.url.lowercase() }
                .take(3)
                .forEach { entry ->
                    seenUrls.add(entry.url.lowercase())
                    val host = runCatching { Uri.parse(entry.url).host }.getOrNull().orEmpty()
                    out.add(
                        SuggestionRowModel(
                            id = "hist_${entry.id}",
                            title = entry.title.ifBlank { host.ifBlank { entry.url } },
                            subtitle = entry.url,
                            actionValue = entry.url,
                            kind = SuggestionKind.HISTORY
                        )
                    )
                }

            liveSuggestions.forEachIndexed { idx, suggestion ->
                out.add(
                    SuggestionRowModel(
                        id = "search_${idx}_$suggestion",
                        title = suggestion,
                        subtitle = null,
                        actionValue = suggestion,
                        kind = SuggestionKind.SEARCH
                    )
                )
            }
            out
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 8.dp,
        shadowElevation = 10.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("address_suggestions_panel")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Quick URL suffix helper bar (.com / .ru / .ai / .org / /)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(items = QUICK_URL_TOKENS, key = { it }) { token ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .clickable { onAppendToken(token) }
                            .testTag("url_token_${token.replace(".", "dot").replace("/", "slash")}")
                    ) {
                        Text(
                            text = token,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            if (combinedRows.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                ) {
                    items(items = combinedRows, key = { it.id }) { row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectSuggestion(row.actionValue) }
                                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
                                .testTag("suggestion_row_${row.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = when (row.kind) {
                                        SuggestionKind.BOOKMARK -> Icons.Rounded.Star
                                        SuggestionKind.HISTORY -> Icons.Rounded.History
                                        SuggestionKind.SEARCH -> Icons.Rounded.Search
                                    },
                                    contentDescription = null,
                                    tint = when (row.kind) {
                                        SuggestionKind.BOOKMARK -> MaterialTheme.colorScheme.tertiary
                                        SuggestionKind.HISTORY -> MaterialTheme.colorScheme.secondary
                                        SuggestionKind.SEARCH -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(19.dp)
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = row.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!row.subtitle.isNullOrBlank()) {
                                    Text(
                                        text = row.subtitle,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (row.kind == SuggestionKind.SEARCH) {
                                IconButton(
                                    onClick = { onInsertText(row.actionValue) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.NorthWest,
                                        contentDescription = stringResource(R.string.browser_suggestions_insert_cd),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

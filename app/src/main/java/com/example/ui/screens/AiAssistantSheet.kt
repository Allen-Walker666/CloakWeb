package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.AiChatMessage
import com.example.data.BrowserSettings
import com.example.data.BrowserTab
import com.example.data.DeviceProfile
import com.example.data.GeminiApiClient
import com.example.data.GeminiResult
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch

private enum class AiAssistantMode(
    val id: String,
    val labelRes: Int,
    val icon: ImageVector
) {
    SEARCH("search", R.string.ai_mode_search, Icons.Rounded.Search),
    CLOAK_HELPER("cloak_helper", R.string.ai_mode_cloak_helper, Icons.Rounded.Shield),
    PAGE("page", R.string.ai_mode_page, Icons.Rounded.Summarize),
    YOUTUBE("youtube", R.string.ai_mode_youtube, Icons.Rounded.PlayCircle)
}

private sealed interface AiErrorBanner {
    data object MissingKey : AiErrorBanner
    data object RegionBlocked403 : AiErrorBanner
    data class General(val message: String, val showSettingsAction: Boolean = false) : AiErrorBanner
}

@Composable
fun AiAssistantSheet(
    activeTab: BrowserTab,
    activeProfile: DeviceProfile?,
    settings: BrowserSettings,
    onExtractPageText: suspend () -> String,
    onOpenSearchQuery: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val isYouTubeTab = remember(activeTab.url) { GeminiApiClient.isYouTubeUrl(activeTab.url) }
    val hasPage = !activeTab.isStartPage && !activeTab.isSelfTest && activeTab.url.isNotBlank()
    val missingRequiredKey = GeminiApiClient.providerRequiresKey(settings)

    val initialMode = remember(activeTab.id, activeTab.url, activeTab.isStartPage) {
        when {
            isYouTubeTab -> AiAssistantMode.YOUTUBE
            hasPage -> AiAssistantMode.PAGE
            else -> AiAssistantMode.SEARCH
        }
    }
    var selectedMode by remember { mutableStateOf(initialMode) }

    val messages = remember(activeTab.id, selectedMode) { mutableStateListOf<AiChatMessage>() }
    var cachedPageText by remember(activeTab.id, activeTab.url) { mutableStateOf<String?>(null) }
    var questionInput by remember { mutableStateOf("") }
    var youtubeUrlInput by remember(activeTab.url) {
        mutableStateOf(if (isYouTubeTab) activeTab.url else "")
    }
    var isLoading by remember { mutableStateOf(false) }
    var errorBanner by remember { mutableStateOf<AiErrorBanner?>(null) }

    val copiedMsg = stringResource(R.string.ai_sheet_copied)
    val emptyPageMsg = stringResource(R.string.ai_sheet_empty_page_text)
    val invalidKeyMsg = stringResource(R.string.ai_sheet_error_invalid_key)
    val summarizeLabel = stringResource(R.string.ai_sheet_action_summarize)
    val youtubeLabel = stringResource(R.string.ai_sheet_action_youtube)
    val translateLabel = stringResource(R.string.ai_sheet_action_translate)
    val invalidYtMsg = stringResource(R.string.ai_youtube_invalid_url)

    LaunchedEffect(messages.size, isLoading) {
        if (messages.isNotEmpty()) {
            runCatching { listState.animateScrollToItem(messages.lastIndex) }
        }
    }

    fun handleResult(result: GeminiResult, parseSearchChips: Boolean = false) {
        when (result) {
            is GeminiResult.Success -> {
                errorBanner = null
                if (parseSearchChips) {
                    val (cleanText, queries) = GeminiApiClient.parseSuggestedQueries(result.text)
                    messages.add(
                        AiChatMessage(
                            isUser = false,
                            text = cleanText.ifBlank { result.text },
                            suggestedQueries = queries
                        )
                    )
                } else {
                    messages.add(AiChatMessage(isUser = false, text = result.text))
                }
            }

            GeminiResult.MissingApiKey -> {
                errorBanner = AiErrorBanner.MissingKey
            }

            is GeminiResult.RegionBlocked403 -> {
                errorBanner = AiErrorBanner.RegionBlocked403
            }

            is GeminiResult.InvalidKey -> {
                errorBanner = AiErrorBanner.General(invalidKeyMsg, showSettingsAction = true)
            }

            is GeminiResult.Failure -> {
                errorBanner = AiErrorBanner.General(result.message, showSettingsAction = false)
            }
        }
    }

    suspend fun getOrExtractPageText(): String {
        val existing = cachedPageText
        if (!existing.isNullOrBlank()) return existing
        val extracted = onExtractPageText().trim()
        if (extracted.isNotBlank()) {
            cachedPageText = extracted
        }
        return extracted
    }

    fun runSummarizePage() {
        if (isLoading || !hasPage) return
        if (missingRequiredKey) {
            errorBanner = AiErrorBanner.MissingKey
            return
        }
        errorBanner = null
        messages.add(AiChatMessage(isUser = true, text = summarizeLabel))
        isLoading = true
        scope.launch {
            val text = getOrExtractPageText()
            if (text.isBlank()) {
                isLoading = false
                errorBanner = AiErrorBanner.General(emptyPageMsg)
                return@launch
            }
            val result = GeminiApiClient.summarizePageWithProvider(
                settings = settings,
                pageTitle = activeTab.title,
                pageUrl = activeTab.url,
                pageText = text
            )
            isLoading = false
            handleResult(result)
        }
    }

    fun runTranslatePage() {
        if (isLoading || !hasPage) return
        if (missingRequiredKey) {
            errorBanner = AiErrorBanner.MissingKey
            return
        }
        errorBanner = null
        messages.add(AiChatMessage(isUser = true, text = translateLabel))
        isLoading = true
        scope.launch {
            val text = getOrExtractPageText()
            if (text.isBlank()) {
                isLoading = false
                errorBanner = AiErrorBanner.General(emptyPageMsg)
                return@launch
            }
            val result = GeminiApiClient.translatePageWithProvider(
                settings = settings,
                pageTitle = activeTab.title,
                pageText = text
            )
            isLoading = false
            handleResult(result)
        }
    }

    fun runYouTubeSummary(targetUrl: String) {
        val cleaned = targetUrl.trim()
        if (isLoading) return
        if (!GeminiApiClient.isYouTubeUrl(cleaned)) {
            errorBanner = AiErrorBanner.General(invalidYtMsg)
            return
        }
        if (missingRequiredKey) {
            errorBanner = AiErrorBanner.MissingKey
            return
        }
        errorBanner = null
        messages.add(AiChatMessage(isUser = true, text = "$youtubeLabel\n$cleaned"))
        isLoading = true
        scope.launch {
            val result = GeminiApiClient.summarizeYouTubeWithProvider(
                settings = settings,
                youtubeUrl = cleaned,
                fallbackPageTitle = if (cleaned == activeTab.url) activeTab.title else ""
            )
            isLoading = false
            handleResult(result)
        }
    }

    fun sendPrompt(overrideText: String? = null) {
        val q = (overrideText ?: questionInput).trim()
        if (q.isEmpty() || isLoading) return
        if (missingRequiredKey) {
            errorBanner = AiErrorBanner.MissingKey
            return
        }
        val priorHistory = messages.toList()
        if (overrideText == null) questionInput = ""
        errorBanner = null
        messages.add(AiChatMessage(isUser = true, text = q))
        isLoading = true
        scope.launch {
            val result = when (selectedMode) {
                AiAssistantMode.SEARCH -> GeminiApiClient.aiSearchAndAnswer(
                    settings = settings,
                    history = priorHistory,
                    query = q
                )

                AiAssistantMode.CLOAK_HELPER -> GeminiApiClient.askCloakWebHelper(
                    settings = settings,
                    activeProfile = activeProfile,
                    history = priorHistory,
                    question = q
                )

                AiAssistantMode.PAGE -> {
                    val text = if (hasPage && !isYouTubeTab) getOrExtractPageText() else ""
                    GeminiApiClient.askAboutPageWithProvider(
                        settings = settings,
                        pageTitle = activeTab.title,
                        pageUrl = activeTab.url,
                        pageText = text,
                        history = priorHistory,
                        question = q
                    )
                }

                AiAssistantMode.YOUTUBE -> {
                    val ytUrl = youtubeUrlInput.trim().ifBlank { activeTab.url }
                    GeminiApiClient.askAboutPageWithProvider(
                        settings = settings,
                        pageTitle = activeTab.title.ifBlank { "YouTube видео" },
                        pageUrl = ytUrl,
                        pageText = "Ссылка YouTube: $ytUrl",
                        history = priorHistory,
                        question = q
                    )
                }
            }
            isLoading = false
            handleResult(result, parseSearchChips = selectedMode == AiAssistantMode.SEARCH)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.52f))
                .safeDrawingPadding()
                .imePadding()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Header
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
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = stringResource(R.string.ai_sheet_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = GeminiApiClient.providerDisplayLabel(settings),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (messages.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        messages.clear()
                                        errorBanner = null
                                    },
                                    modifier = Modifier.testTag("ai_clear_chat_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.ai_sheet_clear_cd),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    onDismiss()
                                    onOpenSettings()
                                },
                                modifier = Modifier.testTag("ai_open_settings_icon")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = stringResource(R.string.ai_sheet_open_settings),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("ai_close_dialog_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.browser_close_cd),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // 4-Mode Selector Row (non-lazy horizontalScroll avoids nested measurement conflicts)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .horizontalScroll(rememberScrollState())
                    ) {
                        AiAssistantMode.entries.forEach { mode ->
                            FilterChip(
                                selected = selectedMode == mode,
                                onClick = {
                                    selectedMode = mode
                                    errorBanner = null
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = mode.icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(stringResource(mode.labelRes)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag("ai_mode_${mode.id}")
                            )
                        }
                    }

            // Missing API Key banner (only when selected provider requires a key)
            if (missingRequiredKey || errorBanner is AiErrorBanner.MissingKey) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.ai_sheet_missing_key_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.ai_sheet_missing_key_provider_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                onDismiss()
                                onOpenSettings()
                            },
                            modifier = Modifier.testTag("ai_missing_key_settings_button")
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.ai_sheet_open_settings))
                        }
                    }
                }
            }

            // Error banner (403 Regional Block or General Error)
            when (val err = errorBanner) {
                is AiErrorBanner.RegionBlocked403 -> {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.ai_sheet_error_403_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = stringResource(R.string.ai_sheet_error_403_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                is AiErrorBanner.General -> {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = err.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (err.showSettingsAction) {
                                FilledTonalButton(
                                    onClick = {
                                        onDismiss()
                                        onOpenSettings()
                                    }
                                ) {
                                    Text(stringResource(R.string.ai_sheet_open_settings))
                                }
                            }
                        }
                    }
                }

                else -> Unit
            }

            // Mode-specific context / quick actions
            when (selectedMode) {
                AiAssistantMode.SEARCH -> {
                    if (messages.isEmpty()) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.ai_mode_search_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                AiAssistantMode.CLOAK_HELPER -> {
                    if (messages.isEmpty()) {
                        val quickPrompts = listOf(
                            stringResource(R.string.ai_cloak_quick_bypass),
                            stringResource(R.string.ai_cloak_quick_containers),
                            stringResource(R.string.ai_cloak_quick_desktop)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            quickPrompts.forEachIndexed { idx, promptText ->
                                AssistChip(
                                    onClick = { sendPrompt(promptText) },
                                    label = {
                                        Text(
                                            text = promptText,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag("ai_cloak_quick_$idx")
                                )
                            }
                        }
                    }
                }

                AiAssistantMode.PAGE -> {
                    if (hasPage) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = activeTab.title.ifBlank { activeTab.url },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = activeTab.url,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            FilledTonalButton(
                                onClick = { runSummarizePage() },
                                enabled = !isLoading,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("ai_action_summarize")
                            ) {
                                Icon(Icons.Rounded.Summarize, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(summarizeLabel)
                            }

                            FilledTonalButton(
                                onClick = { runTranslatePage() },
                                enabled = !isLoading,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("ai_action_translate")
                            ) {
                                Icon(Icons.Rounded.Translate, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(translateLabel)
                            }
                        }
                    } else {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.ai_sheet_start_page_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                AiAssistantMode.YOUTUBE -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = youtubeUrlInput,
                            onValueChange = { youtubeUrlInput = it },
                            singleLine = true,
                            enabled = !isLoading,
                            label = { Text(stringResource(R.string.ai_youtube_url_label)) },
                            placeholder = { Text("https://youtu.be/...") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_youtube_url_input")
                        )
                        Button(
                            onClick = { runYouTubeSummary(youtubeUrlInput) },
                            enabled = !isLoading && youtubeUrlInput.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_action_youtube")
                        ) {
                            Icon(Icons.Rounded.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(youtubeLabel)
                        }
                    }
                }
            }

            // Chat / Response history (flexes cleanly above keyboard inside Dialog)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                if (messages.isNotEmpty() || isLoading) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                    items(items = messages, key = { it.id }) { msg ->
                        val isUser = msg.isUser
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isUser) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isUser) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                ),
                                modifier = Modifier.fillMaxWidth(if (isUser) 0.85f else 1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (msg.suggestedQueries.isNotEmpty()) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState())
                                        ) {
                                            msg.suggestedQueries.forEach { sq ->
                                                AssistChip(
                                                    onClick = {
                                                        onDismiss()
                                                        onOpenSearchQuery(sq)
                                                    },
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Search,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                    },
                                                    label = {
                                                        Text(
                                                            text = sq,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    if (!isUser) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            IconButton(
                                                onClick = {
                                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                    clipboard?.setPrimaryClip(ClipData.newPlainText("CloakWeb AI", msg.text))
                                                    onShowMessage(copiedMsg)
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.ContentCopy,
                                                    contentDescription = stringResource(R.string.ai_sheet_copy_cd),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (isLoading) {
                        item(key = "ai_loading_indicator") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = stringResource(R.string.ai_sheet_thinking),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

            // Input bar (enabled across all modes; in PAGE mode requires active page)
            val inputEnabled = !isLoading && (selectedMode != AiAssistantMode.PAGE || hasPage)
            val placeholderRes = when (selectedMode) {
                AiAssistantMode.SEARCH -> R.string.ai_input_search_placeholder
                AiAssistantMode.CLOAK_HELPER -> R.string.ai_input_cloak_placeholder
                AiAssistantMode.PAGE -> R.string.ai_sheet_chat_placeholder
                AiAssistantMode.YOUTUBE -> R.string.ai_input_youtube_placeholder
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = questionInput,
                    onValueChange = { questionInput = it },
                    singleLine = true,
                    enabled = inputEnabled,
                    placeholder = { Text(stringResource(placeholderRes)) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { sendPrompt() }),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_chat_input")
                )
                IconButton(
                    onClick = { sendPrompt() },
                    enabled = inputEnabled && questionInput.isNotBlank(),
                    modifier = Modifier
                        .size(48.dp)
                        .background(
                            color = if (inputEnabled && questionInput.isNotBlank()) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            shape = RoundedCornerShape(12.dp)
                        )
                        .testTag("ai_chat_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = stringResource(R.string.ai_sheet_send_cd),
                        tint = if (inputEnabled && questionInput.isNotBlank()) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }
            }
        }
    }
}

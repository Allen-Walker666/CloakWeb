package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AiChatMessage
import com.example.data.BrowserSettings
import com.example.data.BrowserTab
import com.example.data.GeminiApiClient
import com.example.data.GeminiResult
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch

private sealed interface AiErrorBanner {
    data object MissingKey : AiErrorBanner
    data object RegionBlocked403 : AiErrorBanner
    data class General(val message: String, val showSettingsAction: Boolean = false) : AiErrorBanner
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiAssistantSheet(
    activeTab: BrowserTab,
    settings: BrowserSettings,
    onExtractPageText: suspend () -> String,
    onOpenSettings: () -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()

    val isYouTube = remember(activeTab.url) { GeminiApiClient.isYouTubeUrl(activeTab.url) }
    val hasPage = !activeTab.isStartPage && !activeTab.isSelfTest && activeTab.url.isNotBlank()
    val hasApiKey = settings.geminiApiKey.isNotBlank()

    val messages = remember(activeTab.id) { mutableStateListOf<AiChatMessage>() }
    var cachedPageText by remember(activeTab.id, activeTab.url) { mutableStateOf<String?>(null) }
    var questionInput by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorBanner by remember { mutableStateOf<AiErrorBanner?>(null) }

    val copiedMsg = stringResource(R.string.ai_sheet_copied)
    val emptyPageMsg = stringResource(R.string.ai_sheet_empty_page_text)
    val invalidKeyMsg = stringResource(R.string.ai_sheet_error_invalid_key)
    val summarizeLabel = stringResource(R.string.ai_sheet_action_summarize)
    val youtubeLabel = stringResource(R.string.ai_sheet_action_youtube)
    val translateLabel = stringResource(R.string.ai_sheet_action_translate)

    LaunchedEffect(messages.size, isLoading) {
        if (messages.isNotEmpty()) {
            runCatching { listState.animateScrollToItem(messages.lastIndex) }
        }
    }

    fun handleGeminiResult(result: GeminiResult) {
        when (result) {
            is GeminiResult.Success -> {
                errorBanner = null
                messages.add(AiChatMessage(isUser = false, text = result.text))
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
        if (!hasApiKey) {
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
            val result = GeminiApiClient.summarizePage(
                apiKey = settings.geminiApiKey,
                model = settings.aiModel,
                baseUrl = settings.aiBaseUrl,
                pageTitle = activeTab.title,
                pageUrl = activeTab.url,
                pageText = text
            )
            isLoading = false
            handleGeminiResult(result)
        }
    }

    fun runYouTubeSummary() {
        if (isLoading || !isYouTube) return
        if (!hasApiKey) {
            errorBanner = AiErrorBanner.MissingKey
            return
        }
        errorBanner = null
        messages.add(AiChatMessage(isUser = true, text = youtubeLabel))
        isLoading = true
        scope.launch {
            val result = GeminiApiClient.summarizeYouTubeVideo(
                apiKey = settings.geminiApiKey,
                model = settings.aiModel,
                baseUrl = settings.aiBaseUrl,
                youtubeUrl = activeTab.url
            )
            isLoading = false
            handleGeminiResult(result)
        }
    }

    fun runTranslatePage() {
        if (isLoading || !hasPage) return
        if (!hasApiKey) {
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
            val result = GeminiApiClient.translatePageToRussian(
                apiKey = settings.geminiApiKey,
                model = settings.aiModel,
                baseUrl = settings.aiBaseUrl,
                pageTitle = activeTab.title,
                pageText = text
            )
            isLoading = false
            handleGeminiResult(result)
        }
    }

    fun sendQuestion() {
        val q = questionInput.trim()
        if (q.isEmpty() || isLoading || !hasPage) return
        if (!hasApiKey) {
            errorBanner = AiErrorBanner.MissingKey
            return
        }
        val priorHistory = messages.toList()
        questionInput = ""
        errorBanner = null
        messages.add(AiChatMessage(isUser = true, text = q))
        isLoading = true
        scope.launch {
            val text = if (isYouTube) "" else getOrExtractPageText()
            val result = GeminiApiClient.askAboutPage(
                apiKey = settings.geminiApiKey,
                model = settings.aiModel,
                baseUrl = settings.aiBaseUrl,
                pageTitle = activeTab.title,
                pageUrl = activeTab.url,
                pageText = text,
                history = priorHistory,
                question = q
            )
            isLoading = false
            handleGeminiResult(result)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                            text = settings.aiModel,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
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
            }

            // Current page summary strip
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
                        if (isYouTube) {
                            Text(
                                text = stringResource(R.string.ai_sheet_youtube_detected),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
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
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            // Missing API Key banner
            if (!hasApiKey || errorBanner is AiErrorBanner.MissingKey) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.ai_sheet_missing_key_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.ai_sheet_missing_key_desc),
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
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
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
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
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
                            FilledTonalButton(
                                onClick = {
                                    onDismiss()
                                    onOpenSettings()
                                },
                                modifier = Modifier.testTag("ai_error_403_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.ai_sheet_open_settings))
                            }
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

            // Quick Actions for active page
            if (hasPage) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isYouTube) {
                        Button(
                            onClick = { runYouTubeSummary() },
                            enabled = !isLoading,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("ai_action_youtube")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(youtubeLabel)
                        }
                    }

                    FilledTonalButton(
                        onClick = { runSummarizePage() },
                        enabled = !isLoading,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("ai_action_summarize")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Summarize,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(summarizeLabel)
                    }

                    FilledTonalButton(
                        onClick = { runTranslatePage() },
                        enabled = !isLoading,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("ai_action_translate")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Translate,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(translateLabel)
                    }
                }
            }

            // Chat / Response history
            if (messages.isNotEmpty() || isLoading) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 340.dp),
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
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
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

            // Free-form Chat Input
            if (hasPage) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = questionInput,
                        onValueChange = { questionInput = it },
                        singleLine = true,
                        enabled = !isLoading,
                        placeholder = { Text(stringResource(R.string.ai_sheet_chat_placeholder)) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { sendQuestion() }),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_chat_input")
                    )
                    IconButton(
                        onClick = { sendQuestion() },
                        enabled = !isLoading && questionInput.isNotBlank(),
                        modifier = Modifier
                            .size(48.dp)
                            .background(
                                color = if (!isLoading && questionInput.isNotBlank()) {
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
                            tint = if (!isLoading && questionInput.isNotBlank()) {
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

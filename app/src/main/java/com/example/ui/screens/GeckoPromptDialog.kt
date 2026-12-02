package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import java.net.HttpURLConnection
import java.net.URL

internal sealed class PendingGeckoPrompt {
    abstract val result: GeckoResult<GeckoSession.PromptDelegate.PromptResponse>

    data class Alert(
        val prompt: GeckoSession.PromptDelegate.AlertPrompt,
        override val result: GeckoResult<GeckoSession.PromptDelegate.PromptResponse>
    ) : PendingGeckoPrompt()

    data class Confirm(
        val prompt: GeckoSession.PromptDelegate.ButtonPrompt,
        override val result: GeckoResult<GeckoSession.PromptDelegate.PromptResponse>
    ) : PendingGeckoPrompt()

    data class TextInput(
        val prompt: GeckoSession.PromptDelegate.TextPrompt,
        override val result: GeckoResult<GeckoSession.PromptDelegate.PromptResponse>
    ) : PendingGeckoPrompt()

    data class Auth(
        val prompt: GeckoSession.PromptDelegate.AuthPrompt,
        override val result: GeckoResult<GeckoSession.PromptDelegate.PromptResponse>
    ) : PendingGeckoPrompt()

    data class Choice(
        val prompt: GeckoSession.PromptDelegate.ChoicePrompt,
        override val result: GeckoResult<GeckoSession.PromptDelegate.PromptResponse>
    ) : PendingGeckoPrompt()

    data class Popup(
        val prompt: GeckoSession.PromptDelegate.PopupPrompt,
        override val result: GeckoResult<GeckoSession.PromptDelegate.PromptResponse>
    ) : PendingGeckoPrompt()

    data class BeforeUnload(
        val prompt: GeckoSession.PromptDelegate.BeforeUnloadPrompt,
        override val result: GeckoResult<GeckoSession.PromptDelegate.PromptResponse>
    ) : PendingGeckoPrompt()
}

@Composable
internal fun GeckoPromptDialog(
    pending: PendingGeckoPrompt,
    onConsumed: () -> Unit
) {
    val okLabel = stringResource(R.string.browser_prompt_ok)
    val cancelLabel = stringResource(R.string.browser_prompt_cancel)
    val inputPlaceholder = stringResource(R.string.browser_prompt_input_placeholder)

    when (pending) {
        is PendingGeckoPrompt.Alert -> {
            AlertDialog(
                onDismissRequest = {
                    pending.result.complete(pending.prompt.dismiss())
                    onConsumed()
                },
                title = pending.prompt.title?.takeIf { it.isNotBlank() }?.let { title ->
                    { Text(text = title, style = MaterialTheme.typography.titleMedium) }
                },
                text = {
                    Text(
                        text = pending.prompt.message.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            pending.result.complete(pending.prompt.dismiss())
                            onConsumed()
                        },
                        modifier = Modifier.testTag("gecko_alert_ok_btn")
                    ) {
                        Text(okLabel)
                    }
                }
            )
        }

        is PendingGeckoPrompt.Confirm -> {
            AlertDialog(
                onDismissRequest = {
                    pending.result.complete(pending.prompt.dismiss())
                    onConsumed()
                },
                title = pending.prompt.title?.takeIf { it.isNotBlank() }?.let { title ->
                    { Text(text = title, style = MaterialTheme.typography.titleMedium) }
                },
                text = {
                    Text(
                        text = pending.prompt.message.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            pending.result.complete(
                                pending.prompt.confirm(GeckoSession.PromptDelegate.ButtonPrompt.Type.POSITIVE)
                            )
                            onConsumed()
                        },
                        modifier = Modifier.testTag("gecko_confirm_ok_btn")
                    ) {
                        Text(okLabel)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            pending.result.complete(
                                pending.prompt.confirm(GeckoSession.PromptDelegate.ButtonPrompt.Type.NEGATIVE)
                            )
                            onConsumed()
                        },
                        modifier = Modifier.testTag("gecko_confirm_cancel_btn")
                    ) {
                        Text(cancelLabel)
                    }
                }
            )
        }

        is PendingGeckoPrompt.TextInput -> {
            var inputText by remember(pending) {
                mutableStateOf(pending.prompt.defaultValue.orEmpty())
            }
            AlertDialog(
                onDismissRequest = {
                    pending.result.complete(pending.prompt.dismiss())
                    onConsumed()
                },
                title = pending.prompt.title?.takeIf { it.isNotBlank() }?.let { title ->
                    { Text(text = title, style = MaterialTheme.typography.titleMedium) }
                },
                text = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        val msg = pending.prompt.message.orEmpty()
                        if (msg.isNotBlank()) {
                            Text(text = msg, style = MaterialTheme.typography.bodyMedium)
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            placeholder = { Text(inputPlaceholder) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("gecko_prompt_input")
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            pending.result.complete(pending.prompt.confirm(inputText))
                            onConsumed()
                        },
                        modifier = Modifier.testTag("gecko_prompt_ok_btn")
                    ) {
                        Text(okLabel)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            pending.result.complete(pending.prompt.dismiss())
                            onConsumed()
                        },
                        modifier = Modifier.testTag("gecko_prompt_cancel_btn")
                    ) {
                        Text(cancelLabel)
                    }
                }
            )
        }

        is PendingGeckoPrompt.Auth -> {
            val onlyPassword = (pending.prompt.authOptions.flags and
                GeckoSession.PromptDelegate.AuthPrompt.AuthOptions.Flags.ONLY_PASSWORD) != 0
            var username by remember(pending) {
                mutableStateOf(pending.prompt.authOptions.username.orEmpty())
            }
            var password by remember(pending) {
                mutableStateOf(pending.prompt.authOptions.password.orEmpty())
            }
            val authTitle = pending.prompt.title?.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.browser_auth_prompt_title)
            AlertDialog(
                onDismissRequest = {
                    pending.result.complete(pending.prompt.dismiss())
                    onConsumed()
                },
                title = { Text(text = authTitle, style = MaterialTheme.typography.titleMedium) },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val msg = pending.prompt.message.orEmpty()
                        if (msg.isNotBlank()) {
                            Text(text = msg, style = MaterialTheme.typography.bodySmall)
                        }
                        if (!onlyPassword) {
                            OutlinedTextField(
                                value = username,
                                onValueChange = { username = it },
                                label = { Text(stringResource(R.string.browser_auth_username)) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("gecko_auth_username")
                            )
                        }
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text(stringResource(R.string.browser_auth_password)) },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("gecko_auth_password")
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val response = if (onlyPassword) {
                                pending.prompt.confirm(password)
                            } else {
                                pending.prompt.confirm(username, password)
                            }
                            pending.result.complete(response)
                            onConsumed()
                        },
                        modifier = Modifier.testTag("gecko_auth_submit_btn")
                    ) {
                        Text(stringResource(R.string.browser_auth_submit))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            pending.result.complete(pending.prompt.dismiss())
                            onConsumed()
                        },
                        modifier = Modifier.testTag("gecko_auth_cancel_btn")
                    ) {
                        Text(cancelLabel)
                    }
                }
            )
        }

        is PendingGeckoPrompt.Choice -> {
            val isMulti = pending.prompt.type == GeckoSession.PromptDelegate.ChoicePrompt.Type.MULTIPLE
            val flatChoices = remember(pending) {
                buildList {
                    fun collect(items: Array<GeckoSession.PromptDelegate.ChoicePrompt.Choice>?) {
                        items?.forEach { choice ->
                            if (!choice.separator) {
                                if (!choice.items.isNullOrEmpty()) {
                                    collect(choice.items)
                                } else {
                                    add(choice)
                                }
                            }
                        }
                    }
                    collect(pending.prompt.choices)
                }
            }
            val selectedIds = remember(pending) {
                mutableStateListOf<String>().apply {
                    flatChoices.filter { it.selected }.forEach { add(it.id) }
                }
            }
            val titleText = pending.prompt.title?.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.browser_choice_prompt_title)

            AlertDialog(
                onDismissRequest = {
                    pending.result.complete(pending.prompt.dismiss())
                    onConsumed()
                },
                title = { Text(text = titleText, style = MaterialTheme.typography.titleMedium) },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        flatChoices.forEach { choice ->
                            val isSelected = choice.id in selectedIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable(enabled = !choice.disabled) {
                                        if (isMulti) {
                                            if (isSelected) {
                                                selectedIds.remove(choice.id)
                                            } else {
                                                selectedIds.add(choice.id)
                                            }
                                        } else {
                                            pending.result.complete(pending.prompt.confirm(choice))
                                            onConsumed()
                                        }
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (isMulti) {
                                    Checkbox(
                                        checked = isSelected,
                                        enabled = !choice.disabled,
                                        onCheckedChange = null
                                    )
                                } else {
                                    RadioButton(
                                        selected = isSelected,
                                        enabled = !choice.disabled,
                                        onClick = null
                                    )
                                }
                                Text(
                                    text = choice.label.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (choice.disabled) {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    if (isMulti) {
                        TextButton(
                            onClick = {
                                pending.result.complete(pending.prompt.confirm(selectedIds.toTypedArray()))
                                onConsumed()
                            },
                            modifier = Modifier.testTag("gecko_choice_ok_btn")
                        ) {
                            Text(okLabel)
                        }
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            pending.result.complete(pending.prompt.dismiss())
                            onConsumed()
                        },
                        modifier = Modifier.testTag("gecko_choice_cancel_btn")
                    ) {
                        Text(cancelLabel)
                    }
                }
            )
        }

        is PendingGeckoPrompt.Popup -> {
            val targetHost = pending.prompt.targetUri.orEmpty().ifBlank { "popup" }
            AlertDialog(
                onDismissRequest = {
                    pending.result.complete(pending.prompt.confirm(AllowOrDeny.DENY))
                    onConsumed()
                },
                title = {
                    Text(
                        text = stringResource(R.string.browser_popup_allow_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                text = {
                    Text(
                        text = stringResource(R.string.browser_popup_allow_desc, targetHost),
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            pending.result.complete(pending.prompt.confirm(AllowOrDeny.ALLOW))
                            onConsumed()
                        },
                        modifier = Modifier.testTag("gecko_popup_allow_btn")
                    ) {
                        Text(stringResource(R.string.browser_popup_allow_btn))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            pending.result.complete(pending.prompt.confirm(AllowOrDeny.DENY))
                            onConsumed()
                        },
                        modifier = Modifier.testTag("gecko_popup_deny_btn")
                    ) {
                        Text(cancelLabel)
                    }
                }
            )
        }

        is PendingGeckoPrompt.BeforeUnload -> {
            AlertDialog(
                onDismissRequest = {
                    pending.result.complete(pending.prompt.confirm(AllowOrDeny.DENY))
                    onConsumed()
                },
                title = {
                    Text(
                        text = stringResource(R.string.browser_before_unload_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                text = {
                    Text(
                        text = stringResource(R.string.browser_before_unload_desc),
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            pending.result.complete(pending.prompt.confirm(AllowOrDeny.ALLOW))
                            onConsumed()
                        },
                        modifier = Modifier.testTag("gecko_before_unload_leave_btn")
                    ) {
                        Text(stringResource(R.string.browser_before_unload_leave))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            pending.result.complete(pending.prompt.confirm(AllowOrDeny.DENY))
                            onConsumed()
                        },
                        modifier = Modifier.testTag("gecko_before_unload_cancel_btn")
                    ) {
                        Text(cancelLabel)
                    }
                }
            )
        }
    }
}

internal data class ExtractedPageDocument(
    val title: String,
    val paragraphs: List<String>
)

internal object GeckoPageContentFetcher {

    private val scriptStyleRegex = Regex(
        "<(script|style|noscript|svg|iframe|nav|footer|header)[^>]*>[\\s\\S]*?</\\1>",
        RegexOption.IGNORE_CASE
    )
    private val titleRegex = Regex("<title[^>]*>([\\s\\S]*?)</title>", RegexOption.IGNORE_CASE)
    private val blockBreakRegex = Regex(
        "</?(p|div|h1|h2|h3|h4|h5|h6|li|blockquote|article|section|br|tr)[^>]*>",
        RegexOption.IGNORE_CASE
    )
    private val tagRegex = Regex("<[^>]+>")
    private val multiSpaceRegex = Regex("[ \\t\\x0B\\f\\r]+")

    suspend fun fetchDocument(url: String, userAgent: String?): ExtractedPageDocument? =
        withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 7000
                    readTimeout = 9000
                    instanceFollowRedirects = true
                    if (!userAgent.isNullOrBlank()) {
                        setRequestProperty("User-Agent", userAgent)
                    }
                }
                try {
                    if (conn.responseCode !in 200..399) return@runCatching null
                    val html = conn.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                        val buffer = CharArray(120_000)
                        val count = reader.read(buffer)
                        if (count > 0) String(buffer, 0, count) else ""
                    }
                    if (html.isBlank()) return@runCatching null
                    val title = titleRegex.find(html)?.groupValues?.getOrNull(1)
                        ?.let(::decodeBasicEntities)
                        ?.trim()
                        .orEmpty()
                    val withoutScripts = scriptStyleRegex.replace(html, "\n")
                    val withBreaks = blockBreakRegex.replace(withoutScripts, "\n")
                    val plain = tagRegex.replace(withBreaks, " ")
                    val paragraphs = plain.split('\n')
                        .map { line -> multiSpaceRegex.replace(decodeBasicEntities(line), " ").trim() }
                        .filter { it.length >= 2 }
                        .distinct()
                        .take(180)
                    ExtractedPageDocument(title = title, paragraphs = paragraphs)
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()
        }

    fun buildCleanArticleHtml(
        title: String,
        sourceUrl: String,
        badgeLabel: String,
        paragraphs: List<String>,
        isDark: Boolean
    ): String {
        val bg = if (isDark) "#121518" else "#FAFAF7"
        val fg = if (isDark) "#E6E9ED" else "#1C2127"
        val muted = if (isDark) "#9BA4AE" else "#5A6570"
        val accent = if (isDark) "#34D399" else "#059669"
        val cardBg = if (isDark) "#1C2126" else "#EFEFE9"

        val bodyHtml = paragraphs.joinToString("\n") { p ->
            "<p>${escapeHtml(p)}</p>"
        }
        return """
            <!DOCTYPE html>
            <html lang="ru">
            <head>
              <meta charset="utf-8">
              <meta name="viewport" content="width=device-width,initial-scale=1.0">
              <title>${escapeHtml(title.ifBlank { sourceUrl })}</title>
              <style>
                body {
                  margin: 0 auto;
                  padding: 20px 18px 56px;
                  max-width: 720px;
                  background: $bg;
                  color: $fg;
                  font-family: Georgia, serif;
                  font-size: 18px;
                  line-height: 1.65;
                }
                .bar {
                  display: flex;
                  justify-content: space-between;
                  align-items: center;
                  padding: 10px 14px;
                  margin-bottom: 20px;
                  border-radius: 12px;
                  background: $cardBg;
                  font-family: sans-serif;
                  font-size: 13px;
                  color: $muted;
                }
                .bar a {
                  color: $accent;
                  text-decoration: none;
                  font-weight: 600;
                }
                h1 {
                  font-family: sans-serif;
                  font-size: 24px;
                  line-height: 1.3;
                  margin: 0 0 18px;
                }
                p { margin: 0 0 14px; }
              </style>
            </head>
            <body>
              <div class="bar">
                <span>${escapeHtml(badgeLabel)}</span>
                <a href="${escapeHtml(sourceUrl)}">Оригинал</a>
              </div>
              ${if (title.isNotBlank()) "<h1>${escapeHtml(title)}</h1>" else ""}
              $bodyHtml
            </body>
            </html>
        """.trimIndent()
    }

    private fun decodeBasicEntities(input: String): String = input
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&mdash;", "—")
        .replace("&ndash;", "–")

    private fun escapeHtml(input: String): String = input
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;")
}

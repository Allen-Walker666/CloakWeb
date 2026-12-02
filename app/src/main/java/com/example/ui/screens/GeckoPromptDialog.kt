package com.example.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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

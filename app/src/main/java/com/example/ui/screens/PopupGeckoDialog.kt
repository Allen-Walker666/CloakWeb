package com.example.ui.screens

import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoView
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

internal class PopupGeckoHolder(
    val id: String = UUID.randomUUID().toString(),
    val session: GeckoSession,
    val profileId: String,
    val isIncognito: Boolean,
    initialUrl: String,
    initialIsGoogleAuth: Boolean
) {
    val closed: AtomicBoolean = AtomicBoolean(false)
    var currentUrl by mutableStateOf(initialUrl)
    var currentTitle by mutableStateOf("")
    var isLoading by mutableStateOf(true)
    var progress by mutableIntStateOf(15)
    var canGoBack by mutableStateOf(false)
    var isGoogleAuth by mutableStateOf(initialIsGoogleAuth)
    var attachedView: GeckoView? = null
}

@Composable
internal fun PopupGeckoDialog(
    popup: PopupGeckoHolder,
    onClose: () -> Unit
) {
    val surfaceBgArgb = MaterialTheme.colorScheme.background.toArgb()
    val defaultTitle = stringResource(R.string.browser_popup_window_title)
    val parsedHost = runCatching { Uri.parse(popup.currentUrl).host }.getOrNull().orEmpty()
    val isSecure = popup.currentUrl.startsWith("https://", ignoreCase = true)

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    ) {
        BackHandler {
            if (!popup.closed.get() && popup.canGoBack) {
                runCatching { popup.session.goBack() }
            } else {
                onClose()
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f))
                .safeDrawingPadding()
                .imePadding()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 6.dp,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .testTag("popup_gecko_dialog")
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (popup.canGoBack) {
                            IconButton(
                                onClick = {
                                    if (!popup.closed.get()) {
                                        runCatching { popup.session.goBack() }
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("popup_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = stringResource(R.string.browser_popup_back_cd),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Icon(
                            imageVector = if (isSecure) Icons.Rounded.Lock else Icons.Rounded.Public,
                            contentDescription = null,
                            tint = if (isSecure) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier
                                .padding(start = if (popup.canGoBack) 0.dp else 10.dp, end = 4.dp)
                                .size(18.dp)
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Text(
                                text = popup.currentTitle.ifBlank { defaultTitle },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (parsedHost.isNotBlank()) {
                                Text(
                                    text = parsedHost,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(
                            onClick = onClose,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("popup_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.browser_popup_close_cd),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    if (popup.isLoading) {
                        LinearProgressIndicator(
                            progress = { (popup.progress / 100f).coerceIn(0.08f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.5.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                        )
                    } else {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        key(popup.id) {
                            AndroidView(
                                factory = { ctx ->
                                    GeckoView(ctx).apply {
                                        layoutParams = ViewGroup.LayoutParams(
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                            ViewGroup.LayoutParams.MATCH_PARENT
                                        )
                                        coverUntilFirstPaint(surfaceBgArgb)
                                        popup.attachedView = this
                                        if (!popup.closed.get()) {
                                            setSession(popup.session)
                                        }
                                    }
                                },
                                update = { view ->
                                    popup.attachedView = view
                                    if (!popup.closed.get() && view.session !== popup.session) {
                                        if (view.session != null) {
                                            view.releaseSession()
                                        }
                                        view.setSession(popup.session)
                                    }
                                },
                                onRelease = { view ->
                                    runCatching {
                                        if (view.session != null) {
                                            view.releaseSession()
                                        }
                                    }
                                    if (popup.attachedView === view) {
                                        popup.attachedView = null
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("popup_gecko_view")
                            )
                        }
                    }
                }
            }
        }
    }
}

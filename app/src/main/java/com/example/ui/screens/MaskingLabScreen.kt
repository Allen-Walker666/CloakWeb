package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.DeepMaskingScriptBuilder
import com.example.data.DeviceProfile
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.MaskingLayerType
import java.util.Locale

@Composable
fun MaskingLabScreen(
    profile: DeviceProfile?,
    onToggleLayer: (MaskingLayerType, Boolean) -> Unit,
    onCanvasNoiseChange: (Float) -> Unit,
    onRectsNoiseChange: (Float) -> Unit,
    onRerollNoise: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (profile == null) return

    val context = LocalContext.current
    val copiedJsMsg = stringResource(R.string.masking_copied_js)
    val copiedJsonMsg = stringResource(R.string.masking_copied_json)

    val prettyScript = remember(profile) {
        DeepMaskingScriptBuilder.buildPrettyScript(profile)
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.masking_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${profile.locale.flag} ${profile.label} • ${profile.layers.activeCount}/8",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    FilledTonalButton(
                        onClick = onRerollNoise,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("reroll_noise_button"),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.tertiary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.masking_reroll_noise))
                    }
                }
            }

            item(key = "layer_1") {
                LayerToggleCard(
                    title = stringResource(R.string.masking_layer_navigator),
                    description = stringResource(R.string.masking_layer_navigator_desc),
                    preview = "${profile.platform} • ${profile.cores}c / ${profile.memory}GB • ${profile.locale.language}",
                    checked = profile.layers.navigatorAndLocale,
                    testTag = "switch_layer_navigator",
                    onCheckedChange = { onToggleLayer(MaskingLayerType.NAVIGATOR, it) }
                )
            }

            item(key = "layer_2") {
                LayerToggleCard(
                    title = stringResource(R.string.masking_layer_client_hints),
                    description = stringResource(R.string.masking_layer_client_hints_desc),
                    preview = "Chrome ${profile.chromeFull} • ${profile.model} • Android ${profile.androidVersion}.0.0",
                    checked = profile.layers.clientHints,
                    testTag = "switch_layer_client_hints",
                    onCheckedChange = { onToggleLayer(MaskingLayerType.CLIENT_HINTS, it) }
                )
            }

            item(key = "layer_3") {
                LayerToggleCard(
                    title = stringResource(R.string.masking_layer_screen),
                    description = stringResource(R.string.masking_layer_screen_desc),
                    preview = "${profile.screen.width}×${profile.screen.height} • DPR ${profile.screen.dpr} • 24-bit",
                    checked = profile.layers.screenAndDpr,
                    testTag = "switch_layer_screen",
                    onCheckedChange = { onToggleLayer(MaskingLayerType.SCREEN, it) }
                )
            }

            item(key = "layer_4") {
                LayerToggleCard(
                    title = stringResource(R.string.masking_layer_timezone),
                    description = stringResource(R.string.masking_layer_timezone_desc),
                    preview = "${profile.locale.timezone} (offset ${profile.locale.timezoneOffset} min)",
                    checked = profile.layers.timezone,
                    testTag = "switch_layer_timezone",
                    onCheckedChange = { onToggleLayer(MaskingLayerType.TIMEZONE, it) }
                )
            }

            item(key = "layer_5") {
                LayerToggleCard(
                    title = stringResource(R.string.masking_layer_webgl),
                    description = stringResource(R.string.masking_layer_webgl_desc),
                    preview = "${profile.webgl.vendor} / ${profile.webgl.renderer}",
                    checked = profile.layers.webGl,
                    testTag = "switch_layer_webgl",
                    onCheckedChange = { onToggleLayer(MaskingLayerType.WEBGL, it) }
                )
            }

            item(key = "layer_6") {
                LayerToggleCard(
                    title = stringResource(R.string.masking_layer_canvas),
                    description = stringResource(R.string.masking_layer_canvas_desc),
                    preview = String.format(Locale.US, "rgba(254, 254, 254, %.4f)", profile.noise.canvas),
                    checked = profile.layers.canvasNoise,
                    testTag = "switch_layer_canvas",
                    onCheckedChange = { onToggleLayer(MaskingLayerType.CANVAS, it) }
                ) {
                    if (profile.layers.canvasNoise) {
                        Column(modifier = Modifier.padding(top = 6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.masking_noise_canvas_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = String.format(Locale.US, "%.4f", profile.noise.canvas),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Slider(
                                value = profile.noise.canvas.toFloat().coerceIn(0.001f, 0.025f),
                                onValueChange = onCanvasNoiseChange,
                                valueRange = 0.001f..0.025f,
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag("slider_canvas_noise")
                            )
                        }
                    }
                }
            }

            item(key = "layer_7") {
                LayerToggleCard(
                    title = stringResource(R.string.masking_layer_rects),
                    description = stringResource(R.string.masking_layer_rects_desc),
                    preview = String.format(Locale.US, "dx = +%.5f px, dy = +%.5f px", profile.noise.rects, profile.noise.rects),
                    checked = profile.layers.clientRects,
                    testTag = "switch_layer_rects",
                    onCheckedChange = { onToggleLayer(MaskingLayerType.CLIENT_RECTS, it) }
                ) {
                    if (profile.layers.clientRects) {
                        Column(modifier = Modifier.padding(top = 6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.masking_noise_rects_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = String.format(Locale.US, "+%.5f", profile.noise.rects),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            Slider(
                                value = profile.noise.rects.toFloat().coerceIn(0.0001f, 0.0020f),
                                onValueChange = onRectsNoiseChange,
                                valueRange = 0.0001f..0.0020f,
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.secondary,
                                    activeTrackColor = MaterialTheme.colorScheme.secondary
                                ),
                                modifier = Modifier.testTag("slider_rects_noise")
                            )
                        }
                    }
                }
            }

            item(key = "layer_8") {
                LayerToggleCard(
                    title = stringResource(R.string.masking_layer_webrtc),
                    description = stringResource(R.string.masking_layer_webrtc_desc),
                    preview = if (profile.layers.webRtcProtection) {
                        "RTCPeerConnection ICE blocked • SDP stripped • Debug=false"
                    } else {
                        "WebRTC ICE перехват отключён • WebView Debug=false"
                    },
                    checked = profile.layers.webRtcProtection,
                    testTag = "switch_layer_webrtc",
                    onCheckedChange = { onToggleLayer(MaskingLayerType.WEBRTC, it) }
                )
            }

            item(key = "script_viewer") {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Code,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(R.string.masking_script_header),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    copyToClipboard(context, "applyDeepMasking.js", prettyScript)
                                    onShowMessage(copiedJsMsg)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("copy_js_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.masking_copy_js))
                            }
                            OutlinedButton(
                                onClick = {
                                    copyToClipboard(
                                        context,
                                        "deviceProfile.json",
                                        profile.toMaskingJson().toString(2)
                                    )
                                    onShowMessage(copiedJsonMsg)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("copy_json_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DataObject,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.masking_copy_json))
                            }
                        }

                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.background,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Text(
                                text = prettyScript,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    lineHeight = 16.sp
                                ),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(12.dp)
                            )
                        }
                    }
                }
            }

            item(key = "bottom_space") {
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }
}

@Composable
private fun LayerToggleCard(
    title: String,
    description: String,
    preview: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit,
    extraContent: @Composable () -> Unit = {}
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (checked) {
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
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag(testTag)
                )
            }

            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.background.copy(alpha = 0.7f)
            ) {
                Text(
                    text = preview,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (checked) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

            extraContent()
        }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
}

package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DeviceProfile
import com.example.data.IpGeoResult
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfilePassportSheet(
    profile: DeviceProfile,
    liveConnectionGeo: IpGeoResult? = null,
    isCheckingConnectionIp: Boolean = false,
    connectionIpError: String? = null,
    onCheckConnectionIp: () -> Unit = {},
    onDismiss: () -> Unit,
    onRegenerate: () -> Unit,
    onOpenProfiles: () -> Unit = {},
    onOpenSettings: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.sheet_profile_details),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${profile.locale.flag} ${profile.label}",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${profile.layers.activeCount}/8",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            CurrentConnectionIpCard(
                geo = liveConnectionGeo,
                isChecking = isCheckingConnectionIp,
                errorMessage = connectionIpError,
                activeProfileTimezone = profile.locale.timezone,
                onCheckIp = onCheckConnectionIp
            )

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    val deviceTypeLabel = if (profile.isDesktop) "ПК (Desktop)" else "Смартфон"
                    val clientHintsStatus = if (
                        profile.browserFamily.supportsClientHints &&
                        profile.osFamily != com.example.data.OsFamily.IOS &&
                        profile.osFamily != com.example.data.OsFamily.IPADOS
                    ) {
                        "Client Hints ON (Major ${profile.browserMajor})"
                    } else {
                        "userAgentData = undefined"
                    }
                    PassportRow("Тип / ОС / Модель", "$deviceTypeLabel • ${profile.osDisplayLabel} (${profile.model})")
                    PassportRow("Браузер / Client Hints", "${profile.browserFamily.displayName} ${profile.browserFull} • $clientHintsStatus")
                    PassportRow("CPU / RAM / Touch", "${profile.cores} cores • ${profile.memory} GB • ${profile.platform} • touch=${profile.maxTouchPoints}")
                    PassportRow("Локаль", "${profile.locale.language} (${profile.locale.languages.joinToString(", ")})")
                    PassportRow("HTTP-заголовки", "Accept-Language: ${profile.locale.buildAcceptLanguageHeader()} • X-Requested-With: OFF")
                    PassportRow("Часовой пояс", "${profile.locale.timezone} (offset ${profile.locale.timezoneOffset}m)")
                    PassportRow("Экран / DPR", "${profile.screen.width}×${profile.screen.height} @ ${profile.screen.dpr}x (24-bit)")
                    PassportRow("WebGL Vendor", profile.webgl.vendor)
                    PassportRow("WebGL Renderer", profile.webgl.renderer)
                    PassportRow("Canvas / Rects шум", "${profile.noise.canvas} / +${profile.noise.rects}px")
                    PassportRow(
                        "HTTP-прокси",
                        profile.proxyAddress.ifBlank { stringResource(R.string.profiles_proxy_none) }
                    )
                    if (profile.detectedIp.isNotBlank()) {
                        PassportRow(
                            "Определённый IP / VPN",
                            "${profile.detectedIp} • ${profile.detectedCountryLabel.ifBlank { profile.locale.countryCode }}"
                        )
                    }
                    PassportRow(
                        "WebRTC / Debugging",
                        if (profile.layers.webRtcProtection) {
                            "ICE-перехват ON • WebView Debug OFF"
                        } else {
                            "ICE-перехват OFF • WebView Debug OFF"
                        }
                    )
                    PassportRow("User-Agent", profile.userAgent, isLast = true)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenProfiles()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("sheet_open_profiles_button"),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(stringResource(R.string.nav_profiles))
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenSettings()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("sheet_open_settings_button"),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(stringResource(R.string.nav_settings))
                }
            }

            Button(
                onClick = onRegenerate,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("sheet_regenerate_button"),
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
                Spacer(modifier = Modifier.size(8.dp))
                Text(stringResource(R.string.sheet_regenerate))
            }
        }
    }
}

@Composable
private fun PassportRow(
    label: String,
    value: String,
    isLast: Boolean = false
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
            color = MaterialTheme.colorScheme.onSurface
        )
        if (!isLast) {
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            )
        }
    }
}

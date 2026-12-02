package com.example.data

import android.content.Context
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.StorageController
import java.io.File

/**
 * Process-wide singleton manager for Mozilla GeckoView.
 *
 * Ensures [GeckoRuntime.create] is called strictly once per process lifetime
 * so Activity recreation never triggers duplicate runtime crashes.
 */
object GeckoEngineManager {

    private const val CONFIG_FILE_NAME = "cloakweb-geckoview-config.yaml"

    @Volatile
    private var runtime: GeckoRuntime? = null

    private var lastConfigSignature: String = ""

    @Synchronized
    fun getOrCreateRuntime(
        context: Context,
        settings: BrowserSettings = BrowserSettings(),
        activeProfile: DeviceProfile? = null
    ): GeckoRuntime {
        runtime?.let { existing ->
            syncRuntimeSettings(existing, settings, activeProfile)
            return existing
        }

        val appContext = context.applicationContext
        val configFile = writePrivacyConfigFile(
            appContext = appContext,
            resistFingerprinting = shouldEnableResistFingerprinting(activeProfile),
            webRtcProtection = activeProfile?.layers?.webRtcProtection ?: settings.defaultWebRtcProtection
        )

        val contentBlockingSettings = ContentBlocking.Settings.Builder()
            .antiTracking(
                if (settings.adBlockEnabled) {
                    ContentBlocking.AntiTracking.DEFAULT
                } else {
                    ContentBlocking.AntiTracking.NONE
                }
            )
            .cookieBehavior(resolveCookieBehavior(settings))
            .build()

        val runtimeSettingsBuilder = GeckoRuntimeSettings.Builder()
            .contentBlocking(contentBlockingSettings)
            .preferredColorScheme(resolveColorScheme(settings))
            .aboutConfigEnabled(true)
            .javaScriptEnabled(settings.javaScriptEnabled)
            .automaticFontSizeAdjustment(false)
            .fontSizeFactor(settings.textZoomPercent / 100f)
            .forceUserScalableEnabled(true)
            .remoteDebuggingEnabled(false)

        if (configFile != null && configFile.exists()) {
            runtimeSettingsBuilder.configFilePath(configFile.absolutePath)
        }
        activeProfile?.locale?.language?.takeIf { it.isNotBlank() }?.let { lang ->
            runtimeSettingsBuilder.locales(arrayOf(lang))
        }

        val created = GeckoRuntime.create(appContext, runtimeSettingsBuilder.build())
        runtime = created
        lastConfigSignature = buildRuntimeSignature(settings, activeProfile)
        return created
    }

    fun getRuntimeOrNull(): GeckoRuntime? = runtime

    fun syncRuntimeSettings(
        settings: BrowserSettings,
        activeProfile: DeviceProfile?
    ) {
        val rt = runtime ?: return
        syncRuntimeSettings(rt, settings, activeProfile)
    }

    @Synchronized
    private fun syncRuntimeSettings(
        rt: GeckoRuntime,
        settings: BrowserSettings,
        activeProfile: DeviceProfile?
    ) {
        val signature = buildRuntimeSignature(settings, activeProfile)
        if (signature == lastConfigSignature) return
        lastConfigSignature = signature

        runCatching {
            val rtSettings = rt.settings
            rtSettings.preferredColorScheme = resolveColorScheme(settings)
            rtSettings.javaScriptEnabled = settings.javaScriptEnabled
            rtSettings.fontSizeFactor = settings.textZoomPercent / 100f
            rtSettings.contentBlocking.setAntiTracking(
                if (settings.adBlockEnabled) {
                    ContentBlocking.AntiTracking.DEFAULT
                } else {
                    ContentBlocking.AntiTracking.NONE
                }
            )
            rtSettings.contentBlocking.setCookieBehavior(resolveCookieBehavior(settings))
            activeProfile?.locale?.language?.takeIf { it.isNotBlank() }?.let { lang ->
                rtSettings.locales = arrayOf(lang)
            }
        }
    }

    /**
     * Creates a new [GeckoSession] isolated to [profile]'s container via [GeckoSessionSettings.Builder.contextId],
     * with native desktop/mobile User-Agent mode, viewport mode, and tracking protection.
     */
    fun createSession(
        profile: DeviceProfile,
        isDesktopMode: Boolean,
        isIncognito: Boolean,
        settings: BrowserSettings
    ): GeckoSession {
        val effectiveDesktop = DeepMaskingScriptBuilder.isEffectiveDesktop(profile, isDesktopMode)
        val uaOverride = if (profile.layers.navigatorAndLocale || effectiveDesktop != profile.isDesktop) {
            DeepMaskingScriptBuilder.effectiveUserAgent(profile, effectiveDesktop)
        } else {
            null
        }

        val sessionSettingsBuilder = GeckoSessionSettings.Builder()
            .usePrivateMode(isIncognito)
            .userAgentMode(
                if (effectiveDesktop) {
                    GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
                } else {
                    GeckoSessionSettings.USER_AGENT_MODE_MOBILE
                }
            )
            .viewportMode(
                if (effectiveDesktop) {
                    GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
                } else {
                    GeckoSessionSettings.VIEWPORT_MODE_MOBILE
                }
            )
            .useTrackingProtection(settings.adBlockEnabled)
            .allowJavascript(settings.javaScriptEnabled)

        if (!isIncognito) {
            // Engine-level profile container isolation (cookies, cache, localStorage per profile)
            sessionSettingsBuilder.contextId(profile.id)
        }

        if (!uaOverride.isNullOrBlank()) {
            sessionSettingsBuilder.userAgentOverride(uaOverride)
        }

        return GeckoSession(sessionSettingsBuilder.build())
    }

    /**
     * Updates mutable per-session settings (desktop mode, UA override, tracking protection, JS)
     * without closing the session when staying in the same profile container.
     */
    fun updateMutableSessionSettings(
        session: GeckoSession,
        profile: DeviceProfile,
        isDesktopMode: Boolean,
        settings: BrowserSettings
    ) {
        val effectiveDesktop = DeepMaskingScriptBuilder.isEffectiveDesktop(profile, isDesktopMode)
        val uaOverride = if (profile.layers.navigatorAndLocale || effectiveDesktop != profile.isDesktop) {
            DeepMaskingScriptBuilder.effectiveUserAgent(profile, effectiveDesktop)
        } else {
            null
        }

        runCatching {
            session.settings.apply {
                userAgentMode = if (effectiveDesktop) {
                    GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
                } else {
                    GeckoSessionSettings.USER_AGENT_MODE_MOBILE
                }
                viewportMode = if (effectiveDesktop) {
                    GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
                } else {
                    GeckoSessionSettings.VIEWPORT_MODE_MOBILE
                }
                userAgentOverride = uaOverride
                useTrackingProtection = settings.adBlockEnabled
                allowJavascript = settings.javaScriptEnabled
            }
        }
    }

    fun clearAllBrowsingData() {
        runCatching {
            runtime?.storageController?.clearData(StorageController.ClearFlags.ALL)
        }
    }

    fun clearProfileContainerData(profileId: String) {
        if (profileId.isBlank()) return
        runCatching {
            runtime?.storageController?.clearDataForSessionContext(profileId)
        }
    }

    fun clearCachesOnly() {
        runCatching {
            runtime?.storageController?.clearData(StorageController.ClearFlags.ALL_CACHES)
        }
    }

    fun updatePrivacyConfigForNextLaunch(
        context: Context,
        activeProfile: DeviceProfile?,
        defaultWebRtcProtection: Boolean
    ) {
        writePrivacyConfigFile(
            appContext = context.applicationContext,
            resistFingerprinting = shouldEnableResistFingerprinting(activeProfile),
            webRtcProtection = activeProfile?.layers?.webRtcProtection ?: defaultWebRtcProtection
        )
    }

    private fun shouldEnableResistFingerprinting(profile: DeviceProfile?): Boolean {
        if (profile == null) return false
        return profile.layers.canvasNoise && profile.layers.webGl && profile.layers.timezone
    }

    private fun resolveColorScheme(settings: BrowserSettings): Int = when {
        settings.forceDarkWebPages -> GeckoRuntimeSettings.COLOR_SCHEME_DARK
        settings.themeMode == AppThemeMode.LIGHT -> GeckoRuntimeSettings.COLOR_SCHEME_LIGHT
        settings.themeMode == AppThemeMode.SYSTEM -> GeckoRuntimeSettings.COLOR_SCHEME_SYSTEM
        else -> GeckoRuntimeSettings.COLOR_SCHEME_DARK
    }

    private fun resolveCookieBehavior(settings: BrowserSettings): Int =
        if (settings.blockThirdPartyCookies) {
            ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS
        } else {
            ContentBlocking.CookieBehavior.ACCEPT_ALL
        }

    private fun buildRuntimeSignature(
        settings: BrowserSettings,
        activeProfile: DeviceProfile?
    ): String = listOf(
        resolveColorScheme(settings),
        settings.adBlockEnabled,
        settings.blockThirdPartyCookies,
        settings.javaScriptEnabled,
        settings.textZoomPercent,
        activeProfile?.locale?.language.orEmpty()
    ).joinToString("|")

    private fun writePrivacyConfigFile(
        appContext: Context,
        resistFingerprinting: Boolean,
        webRtcProtection: Boolean
    ): File? = runCatching {
        val file = File(appContext.filesDir, CONFIG_FILE_NAME)
        val yaml = buildString {
            appendLine("prefs:")
            appendLine("  privacy.resistFingerprinting: $resistFingerprinting")
            appendLine("  privacy.trackingprotection.enabled: true")
            appendLine("  media.peerconnection.ice.default_address_only: $webRtcProtection")
            appendLine("  media.peerconnection.ice.no_host: $webRtcProtection")
            appendLine("  dom.webdriver.enabled: false")
        }
        file.writeText(yaml)
        file
    }.getOrNull()
}

package com.example.data

import com.example.viewmodel.CloakViewModel
import org.json.JSONArray
import org.json.JSONObject

data class CloakBackupData(
    val profiles: List<DeviceProfile>,
    val activeProfileId: String?,
    val bookmarks: List<BookmarkItem>,
    val settings: BrowserSettings
)

object BackupManager {
    private const val BACKUP_VERSION = 1
    private const val MAX_BACKUP_CHARS = 5 * 1024 * 1024 // 5 MB safety limit

    /**
     * Serializes bookmarks, device profiles, and non-sensitive browser settings to JSON.
     * Sensitive credentials (PIN hash/salt and Gemini API key) are intentionally omitted.
     */
    fun buildBackupJson(
        profiles: List<DeviceProfile>,
        activeProfileId: String,
        bookmarks: List<BookmarkItem>,
        settings: BrowserSettings
    ): String {
        val root = JSONObject().apply {
            put("app", "CloakWeb")
            put("version", BACKUP_VERSION)
            put("exportedAtMillis", System.currentTimeMillis())
            put("activeProfileId", activeProfileId)

            val profilesArr = JSONArray()
            profiles.forEach { profilesArr.put(it.toStorageJson()) }
            put("profiles", profilesArr)

            val bookmarksArr = JSONArray()
            bookmarks.forEach { bookmarksArr.put(it.toJson()) }
            put("bookmarks", bookmarksArr)

            val settingsObj = JSONObject().apply {
                put("themeMode", settings.themeMode.id)
                put("accentColor", settings.accentColor.id)
                put("uiScale", settings.uiScale.id)
                put("startPageWallpaper", settings.startPageWallpaper.id)
                put("wallpaperImageUrl", settings.wallpaperImageUrl)
                put("bingAutoUpdateDaily", settings.bingAutoUpdateDaily)
                put("wallpaperDimAlpha", settings.wallpaperDimAlpha.toDouble())
                put("cardGlassAlpha", settings.cardGlassAlpha.toDouble())
                put("cardGlassBlur", settings.cardGlassBlur.toDouble())
                put("toolbarOpacity", settings.toolbarOpacity.toDouble())
                put("showStartClockWidget", settings.showStartClockWidget)
                put("startWidgets", settings.startWidgets.toJson())
                put("addressBarAtBottom", settings.addressBarAtBottom)
                put("hideBottomNavOnWebPages", settings.hideBottomNavOnWebPages)
                put("toolbarButtons", settings.toolbarButtons.toJson())
                put("forceDarkWebPages", settings.forceDarkWebPages)
                put("hideInRecents", settings.hideInRecents)
                put("autoDetectCountryOnLaunch", settings.autoDetectCountryOnLaunch)
                put("searchEngine", settings.searchEngine.id)
                put("desktopMode", settings.desktopMode)
                put("openLinksInApps", settings.openLinksInApps)
                put("adBlockEnabled", settings.adBlockEnabled)
                put("javaScriptEnabled", settings.javaScriptEnabled)
                put("blockAutoplay", settings.blockAutoplay)
                put("textZoomPercent", settings.textZoomPercent)
                put("autoWipeOnProfileSwitch", settings.autoWipeOnProfileSwitch)
                put("blockThirdPartyCookies", settings.blockThirdPartyCookies)
                put("defaultWebRtcProtection", settings.defaultWebRtcProtection)
                put("blockGeolocation", settings.blockGeolocation)
                put("aiEnabled", settings.aiEnabled)
                put("aiProvider", settings.aiProvider.id)
                put("aiModel", settings.aiModel)
                put("aiBaseUrl", settings.aiBaseUrl)
                put("openAiBaseUrl", settings.openAiBaseUrl)
                put("openAiModel", settings.openAiModel)
            }
            put("settings", settingsObj)
        }
        return root.toString(2)
    }

    /**
     * Parses and validates a CloakWeb backup JSON string, preserving existing local credentials
     * (PIN lock state/hash/salt and Gemini API key).
     */
    fun parseBackupJson(
        rawJson: String,
        currentSettings: BrowserSettings
    ): Result<CloakBackupData> = runCatching {
        if (rawJson.isBlank() || rawJson.length > MAX_BACKUP_CHARS) {
            throw IllegalArgumentException("Недопустимый размер файла резервной копии")
        }
        val root = JSONObject(rawJson)

        val profiles = buildList {
            val arr = root.optJSONArray("profiles")
            if (arr != null) {
                for (i in 0 until arr.length().coerceAtMost(50)) {
                    val obj = arr.optJSONObject(i) ?: continue
                    DeviceProfile.fromStorageJson(obj)?.let { add(it) }
                }
            }
        }

        val bookmarks = buildList {
            val arr = root.optJSONArray("bookmarks")
            if (arr != null) {
                for (i in 0 until arr.length().coerceAtMost(500)) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val parsed = BookmarkItem.fromJson(obj) ?: continue
                    val validUrl = CloakViewModel.normalizeDirectUrl(parsed.url) ?: continue
                    add(parsed.copy(title = parsed.title.trim().ifBlank { validUrl }.take(64), url = validUrl))
                }
            }
        }

        val sObj = root.optJSONObject("settings")
        val mergedSettings = if (sObj != null) {
            val rawBaseUrl = sObj.optString("aiBaseUrl", currentSettings.aiBaseUrl)
            val safeBaseUrl = GeminiApiClient.normalizeBaseUrl(rawBaseUrl)
                ?: AiModelOption.DEFAULT_BASE_URL
            currentSettings.copy(
                themeMode = AppThemeMode.fromId(sObj.optString("themeMode", currentSettings.themeMode.id)),
                accentColor = AppAccentColor.fromId(sObj.optString("accentColor", currentSettings.accentColor.id)),
                uiScale = UiScaleMode.fromId(sObj.optString("uiScale", currentSettings.uiScale.id)),
                startPageWallpaper = StartPageWallpaper.fromId(
                    sObj.optString("startPageWallpaper", currentSettings.startPageWallpaper.id)
                ).let { parsedWp ->
                    if (parsedWp == StartPageWallpaper.CUSTOM && currentSettings.customWallpaperPath.isBlank()) {
                        StartPageWallpaper.COSMOS
                    } else {
                        parsedWp
                    }
                },
                wallpaperImageUrl = sObj.optString("wallpaperImageUrl", currentSettings.wallpaperImageUrl),
                bingAutoUpdateDaily = sObj.optBoolean("bingAutoUpdateDaily", currentSettings.bingAutoUpdateDaily),
                wallpaperDimAlpha = sObj.optDouble("wallpaperDimAlpha", currentSettings.wallpaperDimAlpha.toDouble())
                    .toFloat().coerceIn(0f, 0.80f),
                cardGlassAlpha = sObj.optDouble("cardGlassAlpha", currentSettings.cardGlassAlpha.toDouble())
                    .toFloat().coerceIn(0.18f, 0.92f),
                cardGlassBlur = sObj.optDouble("cardGlassBlur", currentSettings.cardGlassBlur.toDouble())
                    .toFloat().coerceIn(0f, 1f),
                toolbarOpacity = sObj.optDouble("toolbarOpacity", currentSettings.toolbarOpacity.toDouble())
                    .toFloat().coerceIn(0f, 1f),
                showStartClockWidget = sObj.optBoolean("showStartClockWidget", currentSettings.showStartClockWidget),
                startWidgets = sObj.optJSONObject("startWidgets")
                    ?.let { StartWidgetsConfig.fromJson(it) }
                    ?: currentSettings.startWidgets,
                addressBarAtBottom = sObj.optBoolean("addressBarAtBottom", currentSettings.addressBarAtBottom),
                hideBottomNavOnWebPages = sObj.optBoolean(
                    "hideBottomNavOnWebPages",
                    currentSettings.hideBottomNavOnWebPages
                ),
                toolbarButtons = sObj.optJSONObject("toolbarButtons")
                    ?.let { ToolbarButtonConfig.fromJson(it) }
                    ?: currentSettings.toolbarButtons,
                forceDarkWebPages = sObj.optBoolean("forceDarkWebPages", currentSettings.forceDarkWebPages),
                hideInRecents = sObj.optBoolean("hideInRecents", currentSettings.hideInRecents),
                autoDetectCountryOnLaunch = sObj.optBoolean(
                    "autoDetectCountryOnLaunch",
                    currentSettings.autoDetectCountryOnLaunch
                ),
                searchEngine = SearchEngine.fromId(sObj.optString("searchEngine", currentSettings.searchEngine.id)),
                desktopMode = sObj.optBoolean("desktopMode", currentSettings.desktopMode),
                openLinksInApps = sObj.optBoolean("openLinksInApps", currentSettings.openLinksInApps),
                adBlockEnabled = sObj.optBoolean("adBlockEnabled", currentSettings.adBlockEnabled),
                javaScriptEnabled = sObj.optBoolean("javaScriptEnabled", currentSettings.javaScriptEnabled),
                blockAutoplay = sObj.optBoolean("blockAutoplay", currentSettings.blockAutoplay),
                textZoomPercent = sObj.optInt("textZoomPercent", currentSettings.textZoomPercent).coerceIn(75, 160),
                autoWipeOnProfileSwitch = sObj.optBoolean(
                    "autoWipeOnProfileSwitch",
                    currentSettings.autoWipeOnProfileSwitch
                ),
                blockThirdPartyCookies = sObj.optBoolean(
                    "blockThirdPartyCookies",
                    currentSettings.blockThirdPartyCookies
                ),
                defaultWebRtcProtection = sObj.optBoolean(
                    "defaultWebRtcProtection",
                    currentSettings.defaultWebRtcProtection
                ),
                blockGeolocation = sObj.optBoolean(
                    "blockGeolocation",
                    currentSettings.blockGeolocation
                ),
                aiEnabled = sObj.optBoolean("aiEnabled", currentSettings.aiEnabled),
                aiProvider = AiProvider.fromId(sObj.optString("aiProvider", currentSettings.aiProvider.id)),
                aiModel = AiModelOption.fromId(sObj.optString("aiModel", currentSettings.aiModel)).id,
                aiBaseUrl = safeBaseUrl,
                openAiBaseUrl = GeminiApiClient.normalizeBaseUrl(
                    sObj.optString("openAiBaseUrl", currentSettings.openAiBaseUrl)
                ) ?: currentSettings.openAiBaseUrl,
                openAiModel = sObj.optString("openAiModel", currentSettings.openAiModel)
                    .trim()
                    .ifBlank { AiModelOption.DEFAULT_OPENAI_MODEL }
            )
        } else {
            currentSettings
        }

        if (profiles.isEmpty() && bookmarks.isEmpty() && sObj == null) {
            throw IllegalArgumentException("Файл не содержит данных CloakWeb")
        }

        CloakBackupData(
            profiles = profiles,
            activeProfileId = root.optString("activeProfileId", "").ifBlank { null },
            bookmarks = bookmarks,
            settings = mergedSettings
        )
    }
}

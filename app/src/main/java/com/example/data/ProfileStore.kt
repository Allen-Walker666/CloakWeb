package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

private val Context.cloakDataStore: DataStore<Preferences> by preferencesDataStore(name = "cloakweb_profiles")

data class PersistedCloakState(
    val profiles: List<DeviceProfile>,
    val activeProfileId: String?,
    val settings: BrowserSettings,
    val bookmarks: List<BookmarkItem>,
    val hasSavedBookmarks: Boolean,
    val history: List<HistoryEntry>
)

class ProfileStore(private val context: Context) {

    private val profilesKey = stringPreferencesKey("saved_profiles_json")
    private val activeIdKey = stringPreferencesKey("active_profile_id")
    private val bookmarksKey = stringPreferencesKey("saved_bookmarks_json")
    private val historyKey = stringPreferencesKey("saved_history_json")

    private val themeModeKey = stringPreferencesKey("settings_theme_mode")
    private val accentColorKey = stringPreferencesKey("settings_accent_color")
    private val uiScaleKey = stringPreferencesKey("settings_ui_scale")
    private val startWallpaperKey = stringPreferencesKey("settings_start_wallpaper")
    private val customWallpaperPathKey = stringPreferencesKey("settings_custom_wallpaper_path")
    private val wallpaperImageUrlKey = stringPreferencesKey("settings_wallpaper_image_url")
    private val bingAutoUpdateDailyKey = booleanPreferencesKey("settings_bing_auto_update_daily")
    private val bingLastUpdatedDayKey = stringPreferencesKey("settings_bing_last_updated_day")
    private val wallpaperDimAlphaKey = floatPreferencesKey("settings_wallpaper_dim_alpha")
    private val cardGlassAlphaKey = floatPreferencesKey("settings_card_glass_alpha")
    private val cardGlassBlurKey = floatPreferencesKey("settings_card_glass_blur")
    private val showStartClockKey = booleanPreferencesKey("settings_show_start_clock")
    private val startWidgetsKey = stringPreferencesKey("settings_start_widgets_json")
    private val addressBarBottomKey = booleanPreferencesKey("settings_address_bar_bottom")
    private val hideBottomNavWebKey = booleanPreferencesKey("settings_hide_bottom_nav_web")
    private val toolbarButtonsKey = stringPreferencesKey("settings_toolbar_buttons_json")
    private val forceDarkWebKey = booleanPreferencesKey("settings_force_dark_web")
    private val hideInRecentsKey = booleanPreferencesKey("settings_hide_in_recents")
    private val autoDetectCountryKey = booleanPreferencesKey("settings_auto_detect_country")
    private val appLockEnabledKey = booleanPreferencesKey("settings_app_lock_enabled")
    private val appLockPinHashKey = stringPreferencesKey("settings_app_lock_pin_hash")
    private val appLockPinSaltKey = stringPreferencesKey("settings_app_lock_pin_salt")
    private val appLockBiometricKey = booleanPreferencesKey("settings_app_lock_biometric")
    private val searchEngineKey = stringPreferencesKey("settings_search_engine")
    private val desktopModeKey = booleanPreferencesKey("settings_desktop_mode")
    private val adBlockKey = booleanPreferencesKey("settings_adblock")
    private val jsEnabledKey = booleanPreferencesKey("settings_js_enabled")
    private val textZoomKey = intPreferencesKey("settings_text_zoom")
    private val autoWipeKey = booleanPreferencesKey("settings_auto_wipe")
    private val blockThirdPartyCookiesKey = booleanPreferencesKey("settings_block_3p_cookies")
    private val defaultWebRtcKey = booleanPreferencesKey("settings_default_webrtc")
    private val aiEnabledKey = booleanPreferencesKey("settings_ai_enabled")
    private val aiProviderKey = stringPreferencesKey("settings_ai_provider")
    private val geminiApiKeyKey = stringPreferencesKey("settings_gemini_api_key")
    private val aiModelKey = stringPreferencesKey("settings_ai_model")
    private val aiBaseUrlKey = stringPreferencesKey("settings_ai_base_url")
    private val openAiBaseUrlKey = stringPreferencesKey("settings_openai_base_url")
    private val openAiApiKeyKey = stringPreferencesKey("settings_openai_api_key")
    private val openAiModelKey = stringPreferencesKey("settings_openai_model")

    suspend fun loadState(): PersistedCloakState {
        val prefs = context.cloakDataStore.data.first()
        val parsedToolbar = prefs[toolbarButtonsKey]?.let { raw ->
            runCatching { ToolbarButtonConfig.fromJson(JSONObject(raw)) }.getOrNull()
        } ?: ToolbarButtonConfig()

        val parsedWidgets = prefs[startWidgetsKey]?.let { raw ->
            runCatching { StartWidgetsConfig.fromJson(JSONObject(raw)) }.getOrNull()
        } ?: StartWidgetsConfig().withToggle(
            StartWidgetType.CLOCK,
            prefs[showStartClockKey] ?: true
        )

        val settings = BrowserSettings(
            themeMode = AppThemeMode.fromId(prefs[themeModeKey]),
            accentColor = AppAccentColor.fromId(prefs[accentColorKey]),
            uiScale = UiScaleMode.fromId(prefs[uiScaleKey]),
            startPageWallpaper = StartPageWallpaper.fromId(prefs[startWallpaperKey]),
            customWallpaperPath = prefs[customWallpaperPathKey] ?: "",
            wallpaperImageUrl = prefs[wallpaperImageUrlKey] ?: "",
            bingAutoUpdateDaily = prefs[bingAutoUpdateDailyKey] ?: true,
            bingLastUpdatedDay = prefs[bingLastUpdatedDayKey] ?: "",
            wallpaperDimAlpha = (prefs[wallpaperDimAlphaKey] ?: 0.40f).coerceIn(0f, 0.80f),
            cardGlassAlpha = (prefs[cardGlassAlphaKey] ?: 0.60f).coerceIn(0.18f, 0.92f),
            cardGlassBlur = (prefs[cardGlassBlurKey] ?: 0.35f).coerceIn(0f, 1f),
            showStartClockWidget = parsedWidgets.isEnabled(StartWidgetType.CLOCK),
            startWidgets = parsedWidgets,
            addressBarAtBottom = prefs[addressBarBottomKey] ?: false,
            hideBottomNavOnWebPages = prefs[hideBottomNavWebKey] ?: true,
            toolbarButtons = parsedToolbar,
            forceDarkWebPages = prefs[forceDarkWebKey] ?: false,
            hideInRecents = prefs[hideInRecentsKey] ?: false,
            autoDetectCountryOnLaunch = prefs[autoDetectCountryKey] ?: false,
            appLockEnabled = prefs[appLockEnabledKey] ?: false,
            appLockPinHash = prefs[appLockPinHashKey] ?: "",
            appLockPinSalt = prefs[appLockPinSaltKey] ?: "",
            appLockBiometricEnabled = prefs[appLockBiometricKey] ?: true,
            searchEngine = SearchEngine.fromId(prefs[searchEngineKey]),
            desktopMode = prefs[desktopModeKey] ?: false,
            adBlockEnabled = prefs[adBlockKey] ?: true,
            javaScriptEnabled = prefs[jsEnabledKey] ?: true,
            textZoomPercent = (prefs[textZoomKey] ?: 100).coerceIn(75, 160),
            autoWipeOnProfileSwitch = prefs[autoWipeKey] ?: true,
            blockThirdPartyCookies = prefs[blockThirdPartyCookiesKey] ?: true,
            defaultWebRtcProtection = prefs[defaultWebRtcKey] ?: true,
            aiEnabled = prefs[aiEnabledKey] ?: true,
            aiProvider = AiProvider.fromId(prefs[aiProviderKey]),
            geminiApiKey = prefs[geminiApiKeyKey] ?: "",
            aiModel = AiModelOption.fromId(prefs[aiModelKey]).id,
            aiBaseUrl = prefs[aiBaseUrlKey]?.ifBlank { AiModelOption.DEFAULT_BASE_URL }
                ?: AiModelOption.DEFAULT_BASE_URL,
            openAiBaseUrl = prefs[openAiBaseUrlKey]?.ifBlank { AiModelOption.DEFAULT_OPENAI_BASE_URL }
                ?: AiModelOption.DEFAULT_OPENAI_BASE_URL,
            openAiApiKey = prefs[openAiApiKeyKey] ?: "",
            openAiModel = prefs[openAiModelKey]?.ifBlank { AiModelOption.DEFAULT_OPENAI_MODEL }
                ?: AiModelOption.DEFAULT_OPENAI_MODEL
        )

        val profiles = prefs[profilesKey]?.let { raw ->
            runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        DeviceProfile.fromStorageJson(arr.getJSONObject(i))?.let { add(it) }
                    }
                }
            }.getOrDefault(emptyList())
        }.orEmpty()

        val rawBookmarks = prefs[bookmarksKey]
        val bookmarks = rawBookmarks?.let { raw ->
            runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        BookmarkItem.fromJson(arr.getJSONObject(i))?.let { add(it) }
                    }
                }
            }.getOrDefault(emptyList())
        }.orEmpty()

        val history = prefs[historyKey]?.let { raw ->
            runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        HistoryEntry.fromJson(arr.getJSONObject(i))?.let { add(it) }
                    }
                }
            }.getOrDefault(emptyList())
        }.orEmpty()

        return PersistedCloakState(
            profiles = profiles,
            activeProfileId = prefs[activeIdKey],
            settings = settings,
            bookmarks = bookmarks,
            hasSavedBookmarks = rawBookmarks != null,
            history = history
        )
    }

    suspend fun saveProfiles(profiles: List<DeviceProfile>, activeId: String) {
        val arr = JSONArray()
        profiles.forEach { arr.put(it.toStorageJson()) }
        context.cloakDataStore.edit { prefs ->
            prefs[profilesKey] = arr.toString()
            prefs[activeIdKey] = activeId
        }
    }

    suspend fun saveSettings(settings: BrowserSettings) {
        context.cloakDataStore.edit { prefs ->
            prefs[themeModeKey] = settings.themeMode.id
            prefs[accentColorKey] = settings.accentColor.id
            prefs[uiScaleKey] = settings.uiScale.id
            prefs[startWallpaperKey] = settings.startPageWallpaper.id
            prefs[customWallpaperPathKey] = settings.customWallpaperPath
            prefs[wallpaperImageUrlKey] = settings.wallpaperImageUrl
            prefs[bingAutoUpdateDailyKey] = settings.bingAutoUpdateDaily
            prefs[bingLastUpdatedDayKey] = settings.bingLastUpdatedDay
            prefs[wallpaperDimAlphaKey] = settings.wallpaperDimAlpha
            prefs[cardGlassAlphaKey] = settings.cardGlassAlpha
            prefs[cardGlassBlurKey] = settings.cardGlassBlur
            prefs[showStartClockKey] = settings.startWidgets.isEnabled(StartWidgetType.CLOCK)
            prefs[startWidgetsKey] = settings.startWidgets.toJson().toString()
            prefs[addressBarBottomKey] = settings.addressBarAtBottom
            prefs[hideBottomNavWebKey] = settings.hideBottomNavOnWebPages
            prefs[toolbarButtonsKey] = settings.toolbarButtons.toJson().toString()
            prefs[forceDarkWebKey] = settings.forceDarkWebPages
            prefs[hideInRecentsKey] = settings.hideInRecents
            prefs[autoDetectCountryKey] = settings.autoDetectCountryOnLaunch
            prefs[appLockEnabledKey] = settings.appLockEnabled
            prefs[appLockPinHashKey] = settings.appLockPinHash
            prefs[appLockPinSaltKey] = settings.appLockPinSalt
            prefs[appLockBiometricKey] = settings.appLockBiometricEnabled
            prefs[searchEngineKey] = settings.searchEngine.id
            prefs[desktopModeKey] = settings.desktopMode
            prefs[adBlockKey] = settings.adBlockEnabled
            prefs[jsEnabledKey] = settings.javaScriptEnabled
            prefs[textZoomKey] = settings.textZoomPercent
            prefs[autoWipeKey] = settings.autoWipeOnProfileSwitch
            prefs[blockThirdPartyCookiesKey] = settings.blockThirdPartyCookies
            prefs[defaultWebRtcKey] = settings.defaultWebRtcProtection
            prefs[aiEnabledKey] = settings.aiEnabled
            prefs[aiProviderKey] = settings.aiProvider.id
            prefs[geminiApiKeyKey] = settings.geminiApiKey
            prefs[aiModelKey] = settings.aiModel
            prefs[aiBaseUrlKey] = settings.aiBaseUrl
            prefs[openAiBaseUrlKey] = settings.openAiBaseUrl
            prefs[openAiApiKeyKey] = settings.openAiApiKey
            prefs[openAiModelKey] = settings.openAiModel
        }
    }

    suspend fun saveBookmarks(bookmarks: List<BookmarkItem>) {
        val arr = JSONArray()
        bookmarks.forEach { arr.put(it.toJson()) }
        context.cloakDataStore.edit { prefs ->
            prefs[bookmarksKey] = arr.toString()
        }
    }

    suspend fun saveHistory(history: List<HistoryEntry>) {
        val arr = JSONArray()
        history.take(400).forEach { arr.put(it.toJson()) }
        context.cloakDataStore.edit { prefs ->
            prefs[historyKey] = arr.toString()
        }
    }
}

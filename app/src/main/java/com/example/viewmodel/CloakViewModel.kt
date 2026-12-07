package com.example.viewmodel

import android.app.Application
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiModelOption
import com.example.data.AiProvider
import com.example.data.AndroidProfileGenerator
import com.example.data.AppAccentColor
import com.example.data.AppLockCrypto
import com.example.data.AppThemeMode
import com.example.data.BackupManager
import com.example.data.BookmarkItem
import com.example.data.BrowserFilter
import com.example.data.BrowserSettings
import com.example.data.BrowserTab
import com.example.data.DeviceCategoryFilter
import com.example.data.DeviceProfile
import com.example.data.GeckoEngineManager
import com.example.data.GeckoExtensionManager
import com.example.data.GeminiApiClient
import com.example.data.HistoryEntry
import com.example.data.InstalledExtensionItem
import com.example.data.IpGeoResult
import com.example.data.IpGeoService
import com.example.data.MailTmUnauthorizedException
import com.example.data.MaskingLayers
import com.example.data.NoiseSpec
import com.example.data.ProfileStore
import com.example.data.ProxyHelper
import com.example.data.SearchEngine
import com.example.data.StartPageWallpaper
import com.example.data.StartWidgetType
import com.example.data.TempAccountRecord
import com.example.data.TempIdentityGenerator
import com.example.data.TempMailManager
import com.example.data.TempMailMessage
import com.example.data.ToolbarButtonType
import com.example.data.UiScaleMode
import com.example.data.WallpaperService
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class MaskingLayerType {
    NAVIGATOR,
    CLIENT_HINTS,
    SCREEN,
    TIMEZONE,
    WEBGL,
    CANVAS,
    CLIENT_RECTS,
    WEBRTC
}

data class CloakUiState(
    val profiles: List<DeviceProfile> = emptyList(),
    val activeProfileId: String = "",
    val selectedCountryCode: String? = "DE",
    val selectedDeviceCategoryFilter: DeviceCategoryFilter = DeviceCategoryFilter.ALL,
    val selectedBrowserFilter: BrowserFilter = BrowserFilter.ANY,
    val settings: BrowserSettings = BrowserSettings(),
    val tabs: List<BrowserTab> = listOf(BrowserTab()),
    val activeTabId: String = "",
    val bookmarks: List<BookmarkItem> = emptyList(),
    val history: List<HistoryEntry> = emptyList(),
    val documentStartSupported: Boolean = true,
    val proxyOverrideSupported: Boolean = ProxyHelper.isSupported(),
    val isDetectingIp: Boolean = false,
    val liveConnectionGeo: IpGeoResult? = null,
    val isCheckingConnectionIp: Boolean = false,
    val connectionIpError: String? = null,
    val isAppLocked: Boolean = false,
    val sessionWipeNonce: Long = 0L,
    val incognitoCleanupNonce: Long = 0L,
    val profileSyncNonce: Long = 0L,
    val profileSwitchNonce: Long = 0L,
    val showProfileSheet: Boolean = false,
    val showTabsSheet: Boolean = false,
    val showHistorySheet: Boolean = false,
    val tempAccounts: List<TempAccountRecord> = emptyList(),
    val activeTempAccountId: String? = null,
    val isCreatingTempAccount: Boolean = false,
    val showTempAccountPanel: Boolean = false,
    val tempInboxMessages: List<TempMailMessage> = emptyList(),
    val isRefreshingTempInbox: Boolean = false,
    val tempInboxError: String? = null,
    val installedExtensions: List<InstalledExtensionItem> = emptyList(),
    val isLoadingExtensions: Boolean = false,
    val isInstallingExtension: Boolean = false,
    val installingExtensionUrl: String? = null,
    val extensionActionId: String? = null,
    val extensionError: String? = null,
    val snackbarMessage: String? = null
) {
    val activeProfile: DeviceProfile?
        get() = profiles.firstOrNull { it.id == activeProfileId } ?: profiles.firstOrNull()

    val activeTempAccount: TempAccountRecord?
        get() = tempAccounts.firstOrNull { it.id == activeTempAccountId }
            ?: tempAccounts.firstOrNull { it.containerProfileId == activeProfileId }

    val activeTab: BrowserTab
        get() = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()

    val isDesktopMode: Boolean
        get() = settings.desktopMode

    val isCurrentUrlBookmarked: Boolean
        get() {
            val url = activeTab.url
            if (url.isBlank() || activeTab.isStartPage || activeTab.isSelfTest) return false
            return bookmarks.any { it.url.equals(url, ignoreCase = true) }
        }

    companion object {
        const val SELF_TEST_URL = "https://cloakweb.local/fingerprint-test"
        const val SELF_TEST_DISPLAY_TITLE = "Тест отпечатка (Локальный)"
    }
}

class CloakViewModel(application: Application) : AndroidViewModel(application) {

    private val profileStore = ProfileStore(application.applicationContext)

    private val initialTab = BrowserTab()
    private val _uiState = MutableStateFlow(
        CloakUiState(
            tabs = listOf(initialTab),
            activeTabId = initialTab.id
        )
    )
    val uiState: StateFlow<CloakUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val persisted = profileStore.loadState()
            val bookmarks = if (persisted.hasSavedBookmarks) {
                persisted.bookmarks
            } else {
                BookmarkItem.defaultBookmarks().also { profileStore.saveBookmarks(it) }
            }

            val shouldLockOnStart = persisted.settings.appLockEnabled &&
                persisted.settings.appLockPinHash.isNotBlank() &&
                persisted.settings.appLockPinSalt.isNotBlank()

            if (persisted.profiles.isNotEmpty()) {
                val validActiveId = persisted.activeProfileId
                    ?.takeIf { id -> persisted.profiles.any { it.id == id } }
                    ?: persisted.profiles.first().id
                val active = persisted.profiles.first { it.id == validActiveId }
                val syncedSettings = persisted.settings.copy(desktopMode = active.isDesktop)
                ProxyHelper.applyProfileProxy(active.proxyAddress)
                _uiState.update {
                    it.copy(
                        profiles = persisted.profiles,
                        activeProfileId = validActiveId,
                        settings = syncedSettings,
                        bookmarks = bookmarks,
                        history = persisted.history,
                        tempAccounts = persisted.tempAccounts,
                        activeTempAccountId = persisted.tempAccounts.firstOrNull { acc ->
                            acc.containerProfileId == validActiveId
                        }?.id,
                        isAppLocked = shouldLockOnStart
                    )
                }
                if (syncedSettings.desktopMode != persisted.settings.desktopMode) {
                    profileStore.saveSettings(syncedSettings)
                }
            } else {
                val webRtcDefault = persisted.settings.defaultWebRtcProtection
                val initialDe = AndroidProfileGenerator.generate(
                    countryCode = "DE",
                    deviceCategoryFilter = DeviceCategoryFilter.MOBILE,
                    browserFilter = BrowserFilter.CHROME
                ).let {
                    it.copy(layers = it.layers.copy(webRtcProtection = webRtcDefault))
                }
                val initialUsDesktop = AndroidProfileGenerator.generate(
                    countryCode = "US",
                    deviceCategoryFilter = DeviceCategoryFilter.DESKTOP,
                    browserFilter = BrowserFilter.CHROME
                ).let {
                    it.copy(layers = it.layers.copy(webRtcProtection = webRtcDefault))
                }
                val initialGbIos = AndroidProfileGenerator.generate(
                    countryCode = "GB",
                    deviceCategoryFilter = DeviceCategoryFilter.MOBILE,
                    browserFilter = BrowserFilter.SAFARI
                ).let {
                    it.copy(layers = it.layers.copy(webRtcProtection = webRtcDefault))
                }
                val initialList = listOf(initialDe, initialUsDesktop, initialGbIos)
                val syncedSettings = persisted.settings.copy(desktopMode = initialDe.isDesktop)
                ProxyHelper.applyProfileProxy(initialDe.proxyAddress)
                _uiState.update {
                    it.copy(
                        profiles = initialList,
                        activeProfileId = initialDe.id,
                        settings = syncedSettings,
                        bookmarks = bookmarks,
                        history = persisted.history,
                        tempAccounts = persisted.tempAccounts,
                        isAppLocked = shouldLockOnStart
                    )
                }
                profileStore.saveProfiles(initialList, initialDe.id)
                profileStore.saveSettings(syncedSettings)
            }

            if (persisted.settings.autoDetectCountryOnLaunch) {
                detectAndSyncActiveProfileWithIp()
            }

            if (persisted.settings.startPageWallpaper == StartPageWallpaper.BING_DAILY &&
                persisted.settings.bingAutoUpdateDaily &&
                persisted.settings.bingLastUpdatedDay != WallpaperService.todayDayKey()
            ) {
                refreshDailyBingWallpaperSilently()
            }
        }
    }

    private fun refreshDailyBingWallpaperSilently() {
        viewModelScope.launch {
            val today = WallpaperService.todayDayKey()
            WallpaperService.fetchBingWallpapers().onSuccess { items ->
                val latest = items.firstOrNull() ?: return@onSuccess
                WallpaperService.downloadAndCacheBingWallpaper(getApplication(), latest.fullUrl)
                val current = _uiState.value.settings
                if (current.startPageWallpaper == StartPageWallpaper.BING_DAILY) {
                    updateSettings {
                        it.copy(
                            wallpaperImageUrl = latest.fullUrl,
                            bingLastUpdatedDay = today
                        )
                    }
                }
            }
        }
    }

    // ---- Tab Management ----

    fun createNewTab(
        initialUrl: String? = null,
        selectImmediately: Boolean = true,
        isIncognito: Boolean = false
    ) {
        val newTab = if (initialUrl.isNullOrBlank()) {
            BrowserTab(isStartPage = true, isIncognito = isIncognito)
        } else {
            BrowserTab(
                url = initialUrl,
                title = initialUrl,
                isStartPage = false,
                isSelfTest = false,
                isIncognito = isIncognito,
                reloadNonce = 1L
            )
        }
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs + newTab,
                activeTabId = if (selectImmediately) newTab.id else state.activeTabId,
                showTabsSheet = false
            )
        }
    }

    fun selectTab(tabId: String) {
        if (_uiState.value.tabs.none { it.id == tabId }) return
        _uiState.update {
            it.copy(
                activeTabId = tabId,
                showTabsSheet = false
            )
        }
    }

    fun switchAdjacentTab(delta: Int) {
        val state = _uiState.value
        if (state.tabs.size <= 1) return
        val currentIdx = state.tabs.indexOfFirst { it.id == state.activeTabId }.coerceAtLeast(0)
        val nextIdx = (currentIdx + delta).mod(state.tabs.size)
        val nextTab = state.tabs[nextIdx]
        _uiState.update { it.copy(activeTabId = nextTab.id) }
    }

    fun closeTab(tabId: String) {
        _uiState.update { state ->
            val closing = state.tabs.firstOrNull { it.id == tabId }
            val wasIncognito = closing?.isIncognito == true
            val nextCleanupNonce = if (wasIncognito) state.incognitoCleanupNonce + 1L else state.incognitoCleanupNonce
            val remaining = state.tabs.filterNot { it.id == tabId }
            if (remaining.isEmpty()) {
                val fresh = BrowserTab(isStartPage = true)
                state.copy(
                    tabs = listOf(fresh),
                    activeTabId = fresh.id,
                    incognitoCleanupNonce = nextCleanupNonce
                )
            } else {
                val nextActive = if (state.activeTabId == tabId) {
                    remaining.last().id
                } else {
                    state.activeTabId
                }
                state.copy(
                    tabs = remaining,
                    activeTabId = nextActive,
                    incognitoCleanupNonce = nextCleanupNonce
                )
            }
        }
    }

    fun closeAllTabs() {
        val fresh = BrowserTab(isStartPage = true)
        _uiState.update { state ->
            val hadIncognito = state.tabs.any { it.isIncognito }
            state.copy(
                tabs = listOf(fresh),
                activeTabId = fresh.id,
                showTabsSheet = false,
                incognitoCleanupNonce = if (hadIncognito) state.incognitoCleanupNonce + 1L else state.incognitoCleanupNonce
            )
        }
    }

    fun openStartPageInActiveTab() {
        updateActiveTab {
            it.copy(
                isStartPage = true,
                isSelfTest = false,
                url = "",
                title = "",
                isLoading = false,
                progress = 0,
                canGoBack = false,
                canGoForward = false
            )
        }
    }

    fun openSelfTestInActiveTab() {
        updateActiveTab {
            it.copy(
                isStartPage = false,
                isSelfTest = true,
                url = CloakUiState.SELF_TEST_URL,
                title = CloakUiState.SELF_TEST_DISPLAY_TITLE,
                reloadNonce = it.reloadNonce + 1L
            )
        }
    }

    fun navigateActiveTab(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return

        if (
            trimmed.equals(CloakUiState.SELF_TEST_URL, ignoreCase = true) ||
            trimmed.equals(CloakUiState.SELF_TEST_DISPLAY_TITLE, ignoreCase = true) ||
            trimmed.lowercase().contains("cloakweb.local")
        ) {
            openSelfTestInActiveTab()
            return
        }

        val resolved = normalizeOrSearchUrl(trimmed, _uiState.value.settings.searchEngine)
        if (resolved == null) {
            _uiState.update {
                it.copy(snackbarMessage = "Небезопасная схема ссылки заблокирована")
            }
            return
        }

        updateActiveTab {
            it.copy(
                isStartPage = false,
                isSelfTest = false,
                url = resolved,
                title = it.title.ifBlank { resolved },
                reloadNonce = it.reloadNonce + 1L
            )
        }
    }

    fun requestReloadActiveTab() {
        updateActiveTab { tab ->
            if (tab.isStartPage) tab else tab.copy(reloadNonce = tab.reloadNonce + 1L)
        }
    }

    fun onTabNavigationUpdate(
        tabId: String,
        url: String?,
        title: String?,
        isLoading: Boolean,
        progress: Int,
        canGoBack: Boolean,
        canGoForward: Boolean
    ) {
        _uiState.update { state ->
            val updatedTabs = state.tabs.map { tab ->
                if (tab.id != tabId) {
                    tab
                } else if (tab.isStartPage) {
                    tab
                } else {
                    val effectiveUrl = when {
                        tab.isSelfTest -> CloakUiState.SELF_TEST_URL
                        !url.isNullOrBlank() -> url
                        else -> tab.url
                    }
                    val effectiveTitle = when {
                        !title.isNullOrBlank() && title != "about:blank" -> title
                        tab.title.isNotBlank() -> tab.title
                        else -> effectiveUrl
                    }
                    tab.copy(
                        url = effectiveUrl,
                        title = effectiveTitle,
                        isLoading = isLoading,
                        progress = progress,
                        canGoBack = canGoBack,
                        canGoForward = canGoForward
                    )
                }
            }
            state.copy(tabs = updatedTabs)
        }
    }

    fun updateTabSavedSessionState(
        tabId: String,
        sessionState: org.mozilla.geckoview.GeckoSession.SessionState?
    ) {
        _uiState.update { state ->
            val updatedTabs = state.tabs.map { tab ->
                if (tab.id == tabId) tab.copy(savedSessionState = sessionState) else tab
            }
            state.copy(tabs = updatedTabs)
        }
    }

    fun setTabNeedsAutoRestore(tabId: String, needsRestore: Boolean) {
        _uiState.update { state ->
            val updatedTabs = state.tabs.map { tab ->
                if (tab.id == tabId) tab.copy(needsAutoRestore = needsRestore) else tab
            }
            state.copy(tabs = updatedTabs)
        }
    }

    // ---- History & Bookmarks ----

    fun recordHistoryVisit(tabId: String, url: String?, title: String?) {
        val tab = _uiState.value.tabs.firstOrNull { it.id == tabId }
        if (tab?.isIncognito == true) return
        if (url.isNullOrBlank()) return
        if (url == CloakUiState.SELF_TEST_URL || url.startsWith("about:")) return
        val scheme = Uri.parse(url).scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return

        val cleanTitle = title?.takeIf { it.isNotBlank() && it != "about:blank" }
            ?: Uri.parse(url).host
            ?: url

        _uiState.update { state ->
            val existingFirst = state.history.firstOrNull()
            val updated = if (existingFirst != null && existingFirst.url == url) {
                listOf(existingFirst.copy(title = cleanTitle, visitedAtMillis = System.currentTimeMillis())) +
                    state.history.drop(1)
            } else {
                val filtered = state.history.filterNot { it.url == url && (System.currentTimeMillis() - it.visitedAtMillis) < 15_000L }
                (listOf(HistoryEntry(title = cleanTitle, url = url)) + filtered).take(400)
            }
            state.copy(history = updated)
        }
        persistHistory()
    }

    fun deleteHistoryEntry(entryId: String) {
        _uiState.update { state ->
            state.copy(history = state.history.filterNot { it.id == entryId })
        }
        persistHistory()
    }

    fun clearAllHistory() {
        _uiState.update {
            it.copy(
                history = emptyList(),
                snackbarMessage = "История посещений очищена"
            )
        }
        persistHistory()
    }

    fun toggleBookmarkForActiveTab() {
        val tab = _uiState.value.activeTab
        if (tab.isStartPage || tab.isSelfTest || tab.url.isBlank()) return
        val existing = _uiState.value.bookmarks.firstOrNull { it.url.equals(tab.url, ignoreCase = true) }
        if (existing != null) {
            _uiState.update { state ->
                state.copy(
                    bookmarks = state.bookmarks.filterNot { it.id == existing.id },
                    snackbarMessage = "Удалено из закладок"
                )
            }
        } else {
            val label = tab.title.takeIf { it.isNotBlank() }
                ?: Uri.parse(tab.url).host
                ?: tab.url
            val item = BookmarkItem(title = label.take(40), url = tab.url)
            _uiState.update { state ->
                state.copy(
                    bookmarks = listOf(item) + state.bookmarks,
                    snackbarMessage = "Добавлено в закладки"
                )
            }
        }
        persistBookmarks()
    }

    fun addBookmark(title: String, rawUrl: String): Boolean {
        val normalizedUrl = normalizeDirectUrl(rawUrl) ?: return false
        val cleanTitle = title.trim().ifBlank {
            Uri.parse(normalizedUrl).host ?: normalizedUrl
        }.take(48)
        val item = BookmarkItem(title = cleanTitle, url = normalizedUrl)
        _uiState.update { state ->
            state.copy(
                bookmarks = listOf(item) + state.bookmarks,
                snackbarMessage = "Добавлено в закладки"
            )
        }
        persistBookmarks()
        return true
    }

    fun updateBookmark(bookmarkId: String, title: String, rawUrl: String): Boolean {
        val normalizedUrl = normalizeDirectUrl(rawUrl) ?: return false
        val cleanTitle = title.trim().ifBlank {
            Uri.parse(normalizedUrl).host ?: normalizedUrl
        }.take(48)
        _uiState.update { state ->
            state.copy(
                bookmarks = state.bookmarks.map {
                    if (it.id == bookmarkId) it.copy(title = cleanTitle, url = normalizedUrl) else it
                },
                snackbarMessage = "Закладка обновлена"
            )
        }
        persistBookmarks()
        return true
    }

    fun removeBookmark(bookmarkId: String) {
        _uiState.update { state ->
            state.copy(
                bookmarks = state.bookmarks.filterNot { it.id == bookmarkId },
                snackbarMessage = "Удалено из закладок"
            )
        }
        persistBookmarks()
    }

    // ---- Profiles & Proxy ----

    fun selectCountryFilter(countryCode: String?) {
        _uiState.update { it.copy(selectedCountryCode = countryCode) }
    }

    fun selectDeviceCategoryFilter(filter: DeviceCategoryFilter) {
        _uiState.update { it.copy(selectedDeviceCategoryFilter = filter) }
    }

    fun selectBrowserFilter(filter: BrowserFilter) {
        _uiState.update { it.copy(selectedBrowserFilter = filter) }
    }

    private fun wipeAllEngineStorage() {
        GeckoEngineManager.clearAllBrowsingData()
    }

    private fun wipeProfileContainerStorage(profileId: String) {
        GeckoEngineManager.clearProfileContainerData(profileId)
    }

    fun generateAndActivateProfile(countryCode: String? = _uiState.value.selectedCountryCode) {
        val snapshot = _uiState.value
        val currentSettings = snapshot.settings
        val generated = AndroidProfileGenerator.generate(
            countryCode = countryCode,
            deviceCategoryFilter = snapshot.selectedDeviceCategoryFilter,
            browserFilter = snapshot.selectedBrowserFilter
        )
        val newProfile = generated.copy(
            layers = generated.layers.copy(webRtcProtection = currentSettings.defaultWebRtcProtection)
        )
        val syncedSettings = currentSettings.copy(desktopMode = newProfile.isDesktop)
        GeckoEngineManager.syncRuntimeSettings(syncedSettings, newProfile)
        GeckoEngineManager.updatePrivacyConfigForNextLaunch(
            getApplication(),
            newProfile,
            syncedSettings.defaultWebRtcProtection
        )
        ProxyHelper.applyProfileProxy(newProfile.proxyAddress)
        _uiState.update { state ->
            val updated = listOf(newProfile) + state.profiles.take(39)
            state.copy(
                profiles = updated,
                activeProfileId = newProfile.id,
                activeTempAccountId = null,
                showTempAccountPanel = false,
                tempInboxMessages = emptyList(),
                tempInboxError = null,
                settings = syncedSettings,
                profileSyncNonce = state.profileSyncNonce + 1L,
                profileSwitchNonce = state.profileSwitchNonce + 1L,
                snackbarMessage = "Создан контейнер: ${newProfile.locale.flag} ${newProfile.label} (${newProfile.browserFamily.displayName})"
            )
        }
        persistProfiles()
        viewModelScope.launch { profileStore.saveSettings(syncedSettings) }
    }

    /**
     * Immediately creates and activates a brand-new isolated container profile matching the
     * current outbound IP geolocation (country, locale, timezone) with a fresh UUID contextId.
     * Falls back seamlessly to cached geo or selected country if IP detection is offline.
     */
    fun createAndActivateNewProfileByIp(onComplete: () -> Unit = {}) {
        if (_uiState.value.isDetectingIp) return
        _uiState.update { it.copy(isDetectingIp = true) }
        viewModelScope.launch {
            try {
                val geoResult = IpGeoService.fetchCurrentGeo()
                val snapshot = _uiState.value
                val currentSettings = snapshot.settings
                val resolvedGeo = geoResult.getOrNull() ?: snapshot.liveConnectionGeo
                val baseProfile = if (resolvedGeo != null) {
                    AndroidProfileGenerator.generateForGeo(
                        geo = resolvedGeo,
                        existing = null,
                        deviceCategoryFilter = snapshot.selectedDeviceCategoryFilter,
                        browserFilter = snapshot.selectedBrowserFilter
                    )
                } else {
                    AndroidProfileGenerator.generate(
                        countryCode = snapshot.selectedCountryCode,
                        deviceCategoryFilter = snapshot.selectedDeviceCategoryFilter,
                        browserFilter = snapshot.selectedBrowserFilter
                    )
                }
                val newProfile = baseProfile.copy(
                    layers = baseProfile.layers.copy(
                        webRtcProtection = currentSettings.defaultWebRtcProtection
                    )
                )
                val syncedSettings = currentSettings.copy(desktopMode = newProfile.isDesktop)
                GeckoEngineManager.applyProfileEnvironment(syncedSettings, newProfile)
                GeckoEngineManager.updatePrivacyConfigForNextLaunch(
                    getApplication(),
                    newProfile,
                    syncedSettings.defaultWebRtcProtection
                )
                ProxyHelper.applyProfileProxy(newProfile.proxyAddress)

                _uiState.update { state ->
                    val updated = listOf(newProfile) + state.profiles.take(39)
                    val ipSuffix = resolvedGeo?.ip?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                    state.copy(
                        profiles = updated,
                        activeProfileId = newProfile.id,
                        selectedCountryCode = newProfile.locale.countryCode,
                        activeTempAccountId = null,
                        showTempAccountPanel = false,
                        tempInboxMessages = emptyList(),
                        tempInboxError = null,
                        settings = syncedSettings,
                        isDetectingIp = false,
                        liveConnectionGeo = resolvedGeo ?: state.liveConnectionGeo,
                        connectionIpError = null,
                        profileSyncNonce = state.profileSyncNonce + 1L,
                        profileSwitchNonce = state.profileSwitchNonce + 1L,
                        snackbarMessage = "Новый контейнер: ${newProfile.locale.flag} ${newProfile.label}$ipSuffix • ${newProfile.locale.timezone}"
                    )
                }
                persistProfiles()
                profileStore.saveSettings(syncedSettings)
            } finally {
                _uiState.update { it.copy(isDetectingIp = false) }
                onComplete()
            }
        }
    }

    /**
     * Opens [url] in a brand-new tab backed by a newly created isolated GeckoView container profile
     * (fresh contextId + fresh device fingerprint).
     */
    fun openUrlInNewIsolatedContainer(url: String) {
        val cleanUrl = normalizeDirectUrl(url) ?: return
        val snapshot = _uiState.value
        val currentSettings = snapshot.settings
        val generated = AndroidProfileGenerator.generate(
            countryCode = snapshot.selectedCountryCode,
            deviceCategoryFilter = snapshot.selectedDeviceCategoryFilter,
            browserFilter = snapshot.selectedBrowserFilter
        )
        val newProfile = generated.copy(
            layers = generated.layers.copy(webRtcProtection = currentSettings.defaultWebRtcProtection)
        )
        val syncedSettings = currentSettings.copy(desktopMode = newProfile.isDesktop)
        GeckoEngineManager.syncRuntimeSettings(syncedSettings, newProfile)
        GeckoEngineManager.updatePrivacyConfigForNextLaunch(
            getApplication(),
            newProfile,
            syncedSettings.defaultWebRtcProtection
        )
        ProxyHelper.applyProfileProxy(newProfile.proxyAddress)
        val newTab = BrowserTab(
            url = cleanUrl,
            title = cleanUrl,
            isStartPage = false,
            isSelfTest = false,
            isIncognito = false,
            reloadNonce = 1L
        )
        _uiState.update { state ->
            val updatedProfiles = listOf(newProfile) + state.profiles.take(39)
            state.copy(
                profiles = updatedProfiles,
                activeProfileId = newProfile.id,
                activeTempAccountId = null,
                showTempAccountPanel = false,
                tempInboxMessages = emptyList(),
                tempInboxError = null,
                settings = syncedSettings,
                tabs = state.tabs + newTab,
                activeTabId = newTab.id,
                showTabsSheet = false,
                profileSyncNonce = state.profileSyncNonce + 1L,
                profileSwitchNonce = state.profileSwitchNonce + 1L,
                snackbarMessage = "Открыто в новом контейнере: ${newProfile.locale.flag} ${newProfile.label}"
            )
        }
        persistProfiles()
        viewModelScope.launch { profileStore.saveSettings(syncedSettings) }
    }

    fun activateProfile(profileId: String) {
        val target = _uiState.value.profiles.firstOrNull { it.id == profileId } ?: return
        val syncedSettings = _uiState.value.settings.copy(desktopMode = target.isDesktop)
        // GeckoView isolates cookies, cache and localStorage per profile via contextId(profile.id),
        // so switching profiles preserves every container cleanly without wiping other profiles.
        GeckoEngineManager.applyProfileEnvironment(syncedSettings, target)
        GeckoEngineManager.updatePrivacyConfigForNextLaunch(
            getApplication(),
            target,
            syncedSettings.defaultWebRtcProtection
        )
        ProxyHelper.applyProfileProxy(target.proxyAddress)
        _uiState.update { state ->
            val linkedAccount = state.tempAccounts.firstOrNull { it.containerProfileId == target.id }
            state.copy(
                activeProfileId = target.id,
                activeTempAccountId = linkedAccount?.id,
                showTempAccountPanel = if (linkedAccount == null) false else state.showTempAccountPanel,
                tempInboxMessages = if (linkedAccount?.id == state.activeTempAccountId) state.tempInboxMessages else emptyList(),
                tempInboxError = null,
                settings = syncedSettings,
                profileSyncNonce = state.profileSyncNonce + 1L,
                profileSwitchNonce = state.profileSwitchNonce + 1L,
                snackbarMessage = "Активен контейнер: ${target.locale.flag} ${target.label} (${target.browserFamily.displayName})"
            )
        }
        persistProfiles()
        viewModelScope.launch { profileStore.saveSettings(syncedSettings) }
    }

    // ---- Temporary Account (Mail.tm) & Multi-Account Containers ----

    fun createTempAccount(currentUrl: String? = null, openPanel: Boolean = true) {
        if (_uiState.value.isCreatingTempAccount) return
        _uiState.update { it.copy(isCreatingTempAccount = true, tempInboxError = null) }
        viewModelScope.launch {
            val identity = TempIdentityGenerator.generate()
            val mailResult = TempMailManager.registerMailbox(
                preferredLocalPart = identity.username,
                password = identity.password
            )
            mailResult.onSuccess { session ->
                val snapshot = _uiState.value
                val currentSettings = snapshot.settings
                val generatedProfile = AndroidProfileGenerator.generate(
                    countryCode = snapshot.selectedCountryCode,
                    deviceCategoryFilter = snapshot.selectedDeviceCategoryFilter,
                    browserFilter = snapshot.selectedBrowserFilter
                )
                val newProfile = generatedProfile.copy(
                    layers = generatedProfile.layers.copy(webRtcProtection = currentSettings.defaultWebRtcProtection)
                )
                val syncedSettings = currentSettings.copy(desktopMode = newProfile.isDesktop)
                GeckoEngineManager.syncRuntimeSettings(syncedSettings, newProfile)
                GeckoEngineManager.updatePrivacyConfigForNextLaunch(
                    getApplication(),
                    newProfile,
                    syncedSettings.defaultWebRtcProtection
                )
                ProxyHelper.applyProfileProxy(newProfile.proxyAddress)

                val candidateUrl = currentUrl ?: snapshot.activeTab.url
                val domain = extractSafeHost(candidateUrl)
                val record = TempAccountRecord(
                    siteDomain = domain,
                    email = session.email,
                    password = identity.password,
                    firstName = identity.firstName,
                    lastName = identity.lastName,
                    username = identity.username,
                    containerProfileId = newProfile.id,
                    mailTmAccountId = session.accountId,
                    mailTmToken = session.token
                )

                _uiState.update { state ->
                    val updatedProfiles = listOf(newProfile) + state.profiles.take(39)
                    val updatedAccounts = listOf(record) + state.tempAccounts.take(59)
                    state.copy(
                        profiles = updatedProfiles,
                        activeProfileId = newProfile.id,
                        settings = syncedSettings,
                        tempAccounts = updatedAccounts,
                        activeTempAccountId = record.id,
                        isCreatingTempAccount = false,
                        showTempAccountPanel = openPanel,
                        tempInboxMessages = emptyList(),
                        tempInboxError = null,
                        profileSyncNonce = state.profileSyncNonce + 1L,
                        profileSwitchNonce = state.profileSwitchNonce + 1L,
                        snackbarMessage = "Создан временный аккаунт и контейнер: ${session.email}"
                    )
                }
                persistProfiles()
                persistTempAccounts()
                profileStore.saveSettings(syncedSettings)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isCreatingTempAccount = false,
                        snackbarMessage = "Не удалось создать временный ящик: ${err.message ?: "ошибка сети"}"
                    )
                }
            }
        }
    }

    fun activateTempAccount(
        accountId: String,
        openPanel: Boolean = true,
        navigateToSite: Boolean = false
    ) {
        val snapshot = _uiState.value
        val account = snapshot.tempAccounts.firstOrNull { it.id == accountId } ?: return
        val existingProfile = snapshot.profiles.firstOrNull { it.id == account.containerProfileId }
        val targetProfile = existingProfile ?: AndroidProfileGenerator.generate(
            countryCode = snapshot.selectedCountryCode,
            existingId = account.containerProfileId,
            deviceCategoryFilter = snapshot.selectedDeviceCategoryFilter,
            browserFilter = snapshot.selectedBrowserFilter
        ).let { generated ->
            generated.copy(
                layers = generated.layers.copy(webRtcProtection = snapshot.settings.defaultWebRtcProtection)
            )
        }
        val syncedSettings = snapshot.settings.copy(desktopMode = targetProfile.isDesktop)
        GeckoEngineManager.syncRuntimeSettings(syncedSettings, targetProfile)
        GeckoEngineManager.updatePrivacyConfigForNextLaunch(
            getApplication(),
            targetProfile,
            syncedSettings.defaultWebRtcProtection
        )
        ProxyHelper.applyProfileProxy(targetProfile.proxyAddress)

        val switchingAccount = snapshot.activeTempAccountId != account.id
        _uiState.update { state ->
            val updatedProfiles = if (existingProfile != null) {
                state.profiles
            } else {
                listOf(targetProfile) + state.profiles.take(39)
            }
            state.copy(
                profiles = updatedProfiles,
                activeProfileId = targetProfile.id,
                activeTempAccountId = account.id,
                showTempAccountPanel = openPanel,
                tempInboxMessages = if (switchingAccount) emptyList() else state.tempInboxMessages,
                tempInboxError = null,
                settings = syncedSettings,
                profileSyncNonce = state.profileSyncNonce + 1L,
                profileSwitchNonce = state.profileSwitchNonce + 1L,
                snackbarMessage = "Контейнер аккаунта активен: ${account.email}"
            )
        }
        persistProfiles()
        viewModelScope.launch { profileStore.saveSettings(syncedSettings) }
        refreshActiveTempInbox(silent = true)

        if (navigateToSite && account.siteDomain.isNotBlank()) {
            navigateActiveTab("https://${account.siteDomain}")
        }
    }

    fun bindActiveTempAccountDomain(rawUrl: String?) {
        val domain = extractSafeHost(rawUrl)
        if (domain.isBlank()) return
        val activeAccount = _uiState.value.activeTempAccount ?: return
        if (activeAccount.siteDomain.equals(domain, ignoreCase = true)) return
        _uiState.update { state ->
            state.copy(
                tempAccounts = state.tempAccounts.map {
                    if (it.id == activeAccount.id) it.copy(siteDomain = domain) else it
                }
            )
        }
        persistTempAccounts()
    }

    fun deleteTempAccount(accountId: String) {
        val target = _uiState.value.tempAccounts.firstOrNull { it.id == accountId } ?: return
        val isActiveAccount = _uiState.value.activeTempAccountId == accountId
        _uiState.update { state ->
            state.copy(
                tempAccounts = state.tempAccounts.filterNot { it.id == accountId },
                activeTempAccountId = if (isActiveAccount) null else state.activeTempAccountId,
                showTempAccountPanel = if (isActiveAccount) false else state.showTempAccountPanel,
                tempInboxMessages = if (isActiveAccount) emptyList() else state.tempInboxMessages,
                tempInboxError = if (isActiveAccount) null else state.tempInboxError,
                snackbarMessage = "Аккаунт удалён: ${target.email}"
            )
        }
        persistTempAccounts()
    }

    fun setShowTempAccountPanel(show: Boolean) {
        _uiState.update { it.copy(showTempAccountPanel = show) }
        if (show) {
            refreshActiveTempInbox(silent = true)
        }
    }

    fun refreshActiveTempInbox(silent: Boolean = false) {
        val account = _uiState.value.activeTempAccount ?: return
        if (_uiState.value.isRefreshingTempInbox) return
        _uiState.update {
            it.copy(
                isRefreshingTempInbox = true,
                tempInboxError = if (silent) it.tempInboxError else null
            )
        }
        viewModelScope.launch {
            var tokenToUse = account.mailTmToken
            var fetchResult = if (tokenToUse.isNotBlank()) {
                TempMailManager.fetchMessages(tokenToUse)
            } else {
                Result.failure(MailTmUnauthorizedException("Токен отсутствует"))
            }

            if (fetchResult.isFailure && fetchResult.exceptionOrNull() is MailTmUnauthorizedException) {
                val refreshed = TempMailManager.refreshToken(account.email, account.password)
                if (refreshed.isSuccess) {
                    tokenToUse = refreshed.getOrThrow()
                    _uiState.update { state ->
                        state.copy(
                            tempAccounts = state.tempAccounts.map {
                                if (it.id == account.id) it.copy(mailTmToken = tokenToUse) else it
                            }
                        )
                    }
                    persistTempAccounts()
                    fetchResult = TempMailManager.fetchMessages(tokenToUse)
                }
            }

            fetchResult.onSuccess { messages ->
                // Make sure we only update inbox if the same account is still active
                if (_uiState.value.activeTempAccount?.id == account.id) {
                    _uiState.update {
                        it.copy(
                            tempInboxMessages = messages,
                            isRefreshingTempInbox = false,
                            tempInboxError = null
                        )
                    }
                } else {
                    _uiState.update { it.copy(isRefreshingTempInbox = false) }
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isRefreshingTempInbox = false,
                        tempInboxError = if (silent && it.tempInboxMessages.isNotEmpty()) {
                            null
                        } else {
                            err.message ?: "Не удалось проверить почту"
                        }
                    )
                }
            }
        }
    }

    private fun extractSafeHost(rawUrl: String?): String {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isBlank()) return ""
        val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return ""
        val scheme = uri.scheme?.lowercase() ?: return ""
        if (scheme != "http" && scheme != "https") return ""
        val host = uri.host?.lowercase()?.removePrefix("www.").orEmpty()
        if (host.isBlank() || host == "cloakweb.local") return ""
        return host
    }

    fun regenerateProfile(profileId: String) {
        val snapshot = _uiState.value
        val existing = snapshot.profiles.firstOrNull { it.id == profileId } ?: return
        val categoryForRegen = if (snapshot.selectedDeviceCategoryFilter != DeviceCategoryFilter.ALL) {
            snapshot.selectedDeviceCategoryFilter
        } else if (existing.isDesktop) {
            DeviceCategoryFilter.DESKTOP
        } else {
            DeviceCategoryFilter.MOBILE
        }
        val regenerated = AndroidProfileGenerator.generate(
            countryCode = existing.locale.countryCode,
            existingId = existing.id,
            deviceCategoryFilter = categoryForRegen,
            browserFilter = snapshot.selectedBrowserFilter
        ).copy(
            layers = existing.layers,
            proxyAddress = existing.proxyAddress
        )
        val isActive = profileId == snapshot.activeProfileId
        val syncedSettings = if (isActive) {
            snapshot.settings.copy(desktopMode = regenerated.isDesktop)
        } else {
            snapshot.settings
        }
        if (snapshot.settings.autoWipeOnProfileSwitch) {
            wipeProfileContainerStorage(profileId)
        }
        if (isActive) {
            GeckoEngineManager.syncRuntimeSettings(syncedSettings, regenerated)
        }
        _uiState.update { state ->
            val updated = state.profiles.map { if (it.id == profileId) regenerated else it }
            state.copy(
                profiles = updated,
                settings = syncedSettings,
                profileSyncNonce = state.profileSyncNonce + 1L,
                profileSwitchNonce = if (isActive) state.profileSwitchNonce + 1L else state.profileSwitchNonce,
                snackbarMessage = "Профиль обновлён: ${regenerated.label} (${regenerated.browserFamily.displayName})"
            )
        }
        persistProfiles()
        if (isActive) {
            viewModelScope.launch { profileStore.saveSettings(syncedSettings) }
        }
    }

    fun updateProfileProxy(profileId: String, rawProxy: String): Boolean {
        val validated = ProxyHelper.validateHostPort(rawProxy) ?: return false
        _uiState.update { state ->
            val updated = state.profiles.map {
                if (it.id == profileId) it.copy(proxyAddress = validated) else it
            }
            state.copy(
                profiles = updated,
                profileSyncNonce = state.profileSyncNonce + 1L,
                snackbarMessage = if (validated.isEmpty()) {
                    "Прокси сброшен (используется системный VPN)"
                } else {
                    "HTTP-прокси установлен: $validated"
                }
            )
        }
        if (profileId == _uiState.value.activeProfileId) {
            ProxyHelper.applyProfileProxy(validated)
        }
        persistProfiles()
        return true
    }

    fun deleteProfile(profileId: String) {
        val current = _uiState.value.profiles
        if (current.size <= 1) {
            _uiState.update { it.copy(snackbarMessage = "Должен оставаться минимум один профиль") }
            return
        }
        val remaining = current.filterNot { it.id == profileId }
        val activeChanged = _uiState.value.activeProfileId == profileId
        val nextActiveId = if (activeChanged) {
            remaining.first().id
        } else {
            _uiState.value.activeProfileId
        }
        val nextActive = remaining.first { it.id == nextActiveId }
        val syncedSettings = if (activeChanged) {
            _uiState.value.settings.copy(desktopMode = nextActive.isDesktop)
        } else {
            _uiState.value.settings
        }
        wipeProfileContainerStorage(profileId)
        ProxyHelper.applyProfileProxy(nextActive.proxyAddress)
        GeckoEngineManager.syncRuntimeSettings(syncedSettings, nextActive)
        _uiState.update { state ->
            state.copy(
                profiles = remaining,
                activeProfileId = nextActiveId,
                settings = syncedSettings,
                profileSyncNonce = state.profileSyncNonce + 1L,
                profileSwitchNonce = if (activeChanged) state.profileSwitchNonce + 1L else state.profileSwitchNonce
            )
        }
        persistProfiles()
        if (activeChanged) {
            viewModelScope.launch { profileStore.saveSettings(syncedSettings) }
        }
    }

    fun detectAndSyncActiveProfileWithIp() {
        if (_uiState.value.isDetectingIp) return
        _uiState.update { it.copy(isDetectingIp = true) }
        viewModelScope.launch {
            val result = IpGeoService.fetchCurrentGeo()
            result.onSuccess { geo ->
                val snapshot = _uiState.value
                val currentActive = snapshot.activeProfile
                val synced = AndroidProfileGenerator.generateForGeo(
                    geo = geo,
                    existing = currentActive,
                    deviceCategoryFilter = snapshot.selectedDeviceCategoryFilter,
                    browserFilter = snapshot.selectedBrowserFilter
                )
                val syncedSettings = snapshot.settings.copy(desktopMode = synced.isDesktop)
                GeckoEngineManager.syncRuntimeSettings(syncedSettings, synced)
                _uiState.update { state ->
                    val updatedList = if (currentActive != null) {
                        state.profiles.map { if (it.id == currentActive.id) synced else it }
                    } else {
                        listOf(synced) + state.profiles
                    }
                    state.copy(
                        profiles = updatedList,
                        activeProfileId = synced.id,
                        settings = syncedSettings,
                        selectedCountryCode = synced.locale.countryCode,
                        isDetectingIp = false,
                        liveConnectionGeo = geo,
                        connectionIpError = null,
                        profileSyncNonce = state.profileSyncNonce + 1L,
                        profileSwitchNonce = state.profileSwitchNonce + 1L,
                        snackbarMessage = "Профиль синхронизирован: ${synced.locale.flag} ${synced.locale.countryName} (${geo.ip}) • ${synced.locale.timezone}"
                    )
                }
                persistProfiles()
                profileStore.saveSettings(syncedSettings)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isDetectingIp = false,
                        snackbarMessage = "Ошибка определения IP: ${err.message ?: "нет сети"}"
                    )
                }
            }
        }
    }

    /**
     * Checks the current outbound IP, country, city, and ISP via https://ipwho.is/
     * without mutating the active profile so the user can audit VPN and timezone alignment.
     */
    fun checkCurrentConnectionIp() {
        if (_uiState.value.isCheckingConnectionIp) return
        _uiState.update {
            it.copy(
                isCheckingConnectionIp = true,
                connectionIpError = null
            )
        }
        viewModelScope.launch {
            IpGeoService.fetchCurrentGeo()
                .onSuccess { geo ->
                    _uiState.update {
                        it.copy(
                            liveConnectionGeo = geo,
                            isCheckingConnectionIp = false,
                            connectionIpError = null
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isCheckingConnectionIp = false,
                            connectionIpError = err.message ?: "Не удалось проверить IP"
                        )
                    }
                }
        }
    }

    // ---- Anti-Detect Layers ----

    fun toggleLayer(layer: MaskingLayerType, enabled: Boolean) {
        updateActiveProfile { profile ->
            val l = profile.layers
            val updatedLayers: MaskingLayers = when (layer) {
                MaskingLayerType.NAVIGATOR -> l.copy(navigatorAndLocale = enabled)
                MaskingLayerType.CLIENT_HINTS -> l.copy(clientHints = enabled)
                MaskingLayerType.SCREEN -> l.copy(screenAndDpr = enabled)
                MaskingLayerType.TIMEZONE -> l.copy(timezone = enabled)
                MaskingLayerType.WEBGL -> l.copy(webGl = enabled)
                MaskingLayerType.CANVAS -> l.copy(canvasNoise = enabled)
                MaskingLayerType.CLIENT_RECTS -> l.copy(clientRects = enabled)
                MaskingLayerType.WEBRTC -> l.copy(webRtcProtection = enabled)
            }
            profile.copy(layers = updatedLayers)
        }
    }

    fun updateCanvasNoise(value: Float) {
        val rounded = ((value.toDouble().coerceIn(0.001, 0.025)) * 10000.0).roundToInt() / 10000.0
        updateActiveProfile { profile ->
            profile.copy(noise = profile.noise.copy(canvas = rounded))
        }
    }

    fun updateRectsNoise(value: Float) {
        val rounded = ((value.toDouble().coerceIn(0.0001, 0.0020)) * 100000.0).roundToInt() / 100000.0
        updateActiveProfile { profile ->
            profile.copy(noise = profile.noise.copy(rects = rounded))
        }
    }

    fun rerollActiveNoise() {
        val newNoise: NoiseSpec = AndroidProfileGenerator.generateNoise()
        updateActiveProfile { profile ->
            profile.copy(noise = newNoise)
        }
        _uiState.update { it.copy(snackbarMessage = "Шум Canvas и ClientRects обновлён") }
    }

    // ---- Appearance & Browser Settings ----

    fun setThemeMode(mode: AppThemeMode) {
        updateSettings { it.copy(themeMode = mode) }
    }

    fun setAccentColor(accent: AppAccentColor) {
        updateSettings { it.copy(accentColor = accent) }
    }

    fun setUiScale(scale: UiScaleMode) {
        updateSettings { it.copy(uiScale = scale) }
    }

    fun setAddressBarAtBottom(atBottom: Boolean) {
        updateSettings { it.copy(addressBarAtBottom = atBottom) }
    }

    fun setForceDarkWebPages(enabled: Boolean) {
        updateSettings { it.copy(forceDarkWebPages = enabled) }
        _uiState.update { it.copy(profileSyncNonce = it.profileSyncNonce + 1L) }
    }

    fun setHideInRecents(enabled: Boolean) {
        updateSettings { it.copy(hideInRecents = enabled) }
    }

    fun setAutoDetectCountryOnLaunch(enabled: Boolean) {
        updateSettings { it.copy(autoDetectCountryOnLaunch = enabled) }
    }

    // ---- AI Assistant Settings ----

    fun setAiEnabled(enabled: Boolean) {
        updateSettings { it.copy(aiEnabled = enabled) }
    }

    fun setAiProvider(provider: AiProvider) {
        updateSettings { it.copy(aiProvider = provider) }
    }

    fun setGeminiApiKey(key: String) {
        updateSettings { it.copy(geminiApiKey = key.trim()) }
    }

    fun setAiModel(modelId: String) {
        updateSettings { it.copy(aiModel = AiModelOption.fromId(modelId).id) }
    }

    fun setAiBaseUrl(rawUrl: String): Boolean {
        val normalized = GeminiApiClient.normalizeBaseUrl(rawUrl) ?: return false
        updateSettings { it.copy(aiBaseUrl = normalized) }
        return true
    }

    fun setOpenAiBaseUrl(rawUrl: String): Boolean {
        val normalized = GeminiApiClient.normalizeBaseUrl(rawUrl) ?: return false
        updateSettings { it.copy(openAiBaseUrl = normalized) }
        return true
    }

    fun setOpenAiApiKey(key: String) {
        updateSettings { it.copy(openAiApiKey = key.trim()) }
    }

    fun setOpenAiModel(model: String) {
        val clean = model.trim().ifBlank { AiModelOption.DEFAULT_OPENAI_MODEL }
        updateSettings { it.copy(openAiModel = clean) }
    }

    // ---- Backup Export & Import ----

    fun buildBackupJson(): String {
        val snapshot = _uiState.value
        return BackupManager.buildBackupJson(
            profiles = snapshot.profiles,
            activeProfileId = snapshot.activeProfileId,
            bookmarks = snapshot.bookmarks,
            settings = snapshot.settings
        )
    }

    fun importBackupJson(rawJson: String): Boolean {
        val current = _uiState.value
        val parsed = BackupManager.parseBackupJson(rawJson, current.settings)
        return parsed.fold(
            onSuccess = { backup ->
                val nextProfiles = if (backup.profiles.isNotEmpty()) backup.profiles else current.profiles
                val nextActiveId = backup.activeProfileId
                    ?.takeIf { id -> nextProfiles.any { it.id == id } }
                    ?: nextProfiles.firstOrNull()?.id
                    ?: current.activeProfileId
                val nextBookmarks = if (backup.bookmarks.isNotEmpty()) backup.bookmarks else current.bookmarks
                val activeProfile = nextProfiles.firstOrNull { it.id == nextActiveId }
                if (activeProfile != null) {
                    ProxyHelper.applyProfileProxy(activeProfile.proxyAddress)
                }

                _uiState.update { state ->
                    state.copy(
                        profiles = nextProfiles,
                        activeProfileId = nextActiveId,
                        bookmarks = nextBookmarks,
                        settings = backup.settings,
                        profileSyncNonce = state.profileSyncNonce + 1L,
                        profileSwitchNonce = state.profileSwitchNonce + 1L,
                        snackbarMessage = "Резервная копия импортирована (профилей: ${nextProfiles.size}, закладок: ${nextBookmarks.size})"
                    )
                }
                viewModelScope.launch {
                    profileStore.saveSettings(backup.settings)
                    if (nextProfiles.isNotEmpty() && nextActiveId.isNotBlank()) {
                        profileStore.saveProfiles(nextProfiles, nextActiveId)
                    }
                    profileStore.saveBookmarks(nextBookmarks)
                }
                true
            },
            onFailure = { err ->
                _uiState.update {
                    it.copy(snackbarMessage = "Ошибка импорта: ${err.message ?: "некорректный JSON"}")
                }
                false
            }
        )
    }

    fun enableAppLockWithPin(pin: String): Boolean {
        if (pin.length != 4 || pin.any { !it.isDigit() }) return false
        val salt = AppLockCrypto.generateSalt()
        val hash = AppLockCrypto.hashPin(pin, salt)
        updateSettings {
            it.copy(
                appLockEnabled = true,
                appLockPinHash = hash,
                appLockPinSalt = salt
            )
        }
        _uiState.update { it.copy(snackbarMessage = "Блокировка приложения включена") }
        return true
    }

    fun updateAppLockPin(pin: String): Boolean {
        if (pin.length != 4 || pin.any { !it.isDigit() }) return false
        val salt = AppLockCrypto.generateSalt()
        val hash = AppLockCrypto.hashPin(pin, salt)
        updateSettings {
            it.copy(
                appLockPinHash = hash,
                appLockPinSalt = salt
            )
        }
        _uiState.update { it.copy(snackbarMessage = "PIN-код обновлён") }
        return true
    }

    fun disableAppLock() {
        updateSettings { it.copy(appLockEnabled = false) }
        _uiState.update {
            it.copy(
                isAppLocked = false,
                snackbarMessage = "Блокировка приложения отключена"
            )
        }
    }

    fun setAppLockBiometricEnabled(enabled: Boolean) {
        updateSettings { it.copy(appLockBiometricEnabled = enabled) }
    }

    fun verifyPinAndUnlock(pin: String): Boolean {
        val settings = _uiState.value.settings
        val valid = AppLockCrypto.verifyPin(pin, settings.appLockPinSalt, settings.appLockPinHash)
        if (valid) {
            _uiState.update { it.copy(isAppLocked = false) }
        }
        return valid
    }

    fun unlockWithBiometric() {
        _uiState.update { it.copy(isAppLocked = false) }
    }

    fun lockAppIfEnabled() {
        val settings = _uiState.value.settings
        if (settings.appLockEnabled && settings.appLockPinHash.isNotBlank()) {
            _uiState.update { it.copy(isAppLocked = true) }
        }
    }

    fun setSearchEngine(engine: SearchEngine) {
        updateSettings { it.copy(searchEngine = engine) }
    }

    fun setOpenLinksInApps(enabled: Boolean) {
        updateSettings { it.copy(openLinksInApps = enabled) }
    }

    fun setStartPageWallpaper(wallpaper: StartPageWallpaper) {
        updateSettings { it.copy(startPageWallpaper = wallpaper) }
    }

    fun selectBingWallpaper(imageUrl: String) {
        val cleanUrl = imageUrl.trim()
        if (cleanUrl.isBlank()) return
        updateSettings {
            it.copy(
                startPageWallpaper = StartPageWallpaper.BING_DAILY,
                wallpaperImageUrl = cleanUrl,
                bingLastUpdatedDay = WallpaperService.todayDayKey()
            )
        }
        viewModelScope.launch {
            WallpaperService.downloadAndCacheBingWallpaper(getApplication(), cleanUrl)
        }
        _uiState.update { it.copy(snackbarMessage = "Установлены обои Bing Фото дня (сохранено в кеш)") }
    }

    fun setBingAutoUpdateDaily(enabled: Boolean) {
        updateSettings { it.copy(bingAutoUpdateDaily = enabled) }
    }

    fun setCustomWallpaperFromFile(filePath: String) {
        val oldPath = _uiState.value.settings.customWallpaperPath
        if (oldPath.isNotBlank() && oldPath != filePath) {
            runCatching { File(oldPath).delete() }
        }
        updateSettings {
            it.copy(
                startPageWallpaper = StartPageWallpaper.CUSTOM,
                customWallpaperPath = filePath
            )
        }
        _uiState.update { it.copy(snackbarMessage = "Обои стартового экрана обновлены") }
    }

    fun clearCustomWallpaper() {
        val oldPath = _uiState.value.settings.customWallpaperPath
        if (oldPath.isNotBlank()) {
            runCatching { File(oldPath).delete() }
        }
        updateSettings {
            it.copy(
                startPageWallpaper = StartPageWallpaper.COSMOS,
                customWallpaperPath = ""
            )
        }
        _uiState.update { it.copy(snackbarMessage = "Пользовательские обои удалены") }
    }

    fun setWallpaperDimAlpha(alpha: Float) {
        val clamped = alpha.coerceIn(0f, 0.80f)
        updateSettings { it.copy(wallpaperDimAlpha = clamped) }
    }

    fun setCardGlassAlpha(alpha: Float) {
        val clamped = alpha.coerceIn(0.18f, 0.92f)
        updateSettings { it.copy(cardGlassAlpha = clamped) }
    }

    fun setCardGlassBlur(blur: Float) {
        val clamped = blur.coerceIn(0f, 1f)
        updateSettings { it.copy(cardGlassBlur = clamped) }
    }

    fun setToolbarOpacity(opacity: Float) {
        val clamped = opacity.coerceIn(0f, 1f)
        updateSettings { it.copy(toolbarOpacity = clamped) }
    }

    fun setShowStartClockWidget(show: Boolean) {
        updateSettings {
            it.copy(
                showStartClockWidget = show,
                startWidgets = it.startWidgets.withToggle(StartWidgetType.CLOCK, show)
            )
        }
    }

    fun toggleStartWidget(type: StartWidgetType, enabled: Boolean) {
        updateSettings {
            val nextWidgets = it.startWidgets.withToggle(type, enabled)
            it.copy(
                startWidgets = nextWidgets,
                showStartClockWidget = if (type == StartWidgetType.CLOCK) enabled else it.showStartClockWidget
            )
        }
    }

    fun moveStartWidget(type: StartWidgetType, delta: Int) {
        updateSettings { it.copy(startWidgets = it.startWidgets.move(type, delta)) }
    }

    fun setWeatherCity(city: String) {
        updateSettings {
            it.copy(startWidgets = it.startWidgets.normalized().copy(weatherCity = city.trim()))
        }
    }

    fun toggleToolbarButton(button: ToolbarButtonType, enabled: Boolean) {
        updateSettings {
            it.copy(toolbarButtons = it.toolbarButtons.withToggle(button, enabled))
        }
    }

    fun setDesktopMode(enabled: Boolean) {
        updateSettings { it.copy(desktopMode = enabled) }
        _uiState.update { state ->
            val activeId = state.activeTab.id
            state.copy(
                tabs = state.tabs.map { tab ->
                    if (tab.id == activeId && !tab.isStartPage) {
                        tab.copy(reloadNonce = tab.reloadNonce + 1L)
                    } else {
                        tab
                    }
                },
                profileSyncNonce = state.profileSyncNonce + 1L
            )
        }
    }

    fun setAdBlockEnabled(enabled: Boolean) {
        updateSettings { it.copy(adBlockEnabled = enabled) }
    }

    fun setJavaScriptEnabled(enabled: Boolean) {
        updateSettings { it.copy(javaScriptEnabled = enabled) }
        _uiState.update { it.copy(profileSyncNonce = it.profileSyncNonce + 1L) }
    }

    fun setBlockAutoplay(enabled: Boolean) {
        updateSettings { it.copy(blockAutoplay = enabled) }
    }

    fun setTextZoomPercent(percent: Int) {
        val clamped = percent.coerceIn(75, 160)
        updateSettings { it.copy(textZoomPercent = clamped) }
    }

    fun setAutoWipeOnProfileSwitch(enabled: Boolean) {
        updateSettings { it.copy(autoWipeOnProfileSwitch = enabled) }
    }

    fun setBlockThirdPartyCookies(enabled: Boolean) {
        updateSettings { it.copy(blockThirdPartyCookies = enabled) }
    }

    fun setDefaultWebRtcProtection(enabled: Boolean) {
        updateSettings { it.copy(defaultWebRtcProtection = enabled) }
    }

    fun setBlockGeolocation(enabled: Boolean) {
        updateSettings { it.copy(blockGeolocation = enabled) }
    }

    // ---- GeckoView WebExtensions (.xpi) ----

    fun refreshInstalledExtensions() {
        if (_uiState.value.isLoadingExtensions) return
        _uiState.update { it.copy(isLoadingExtensions = true, extensionError = null) }
        viewModelScope.launch {
            val snapshot = _uiState.value
            val result = GeckoExtensionManager.listExtensions(
                context = getApplication(),
                settings = snapshot.settings,
                activeProfile = snapshot.activeProfile
            )
            result.onSuccess { list ->
                _uiState.update {
                    it.copy(
                        installedExtensions = list,
                        isLoadingExtensions = false,
                        extensionError = null
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoadingExtensions = false,
                        extensionError = err.message ?: "Не удалось загрузить список расширений"
                    )
                }
            }
        }
    }

    fun installExtensionFromUrl(rawUrl: String, showToast: Boolean = false) {
        val cleanUrl = rawUrl.trim()
        if (cleanUrl.isEmpty() || _uiState.value.isInstallingExtension) return
        val appContext = getApplication<Application>()
        _uiState.update {
            it.copy(
                isInstallingExtension = true,
                installingExtensionUrl = cleanUrl,
                extensionError = null
            )
        }
        if (showToast) {
            Toast.makeText(
                appContext,
                "Загружаем и устанавливаем расширение…",
                Toast.LENGTH_SHORT
            ).show()
        }
        viewModelScope.launch {
            val snapshot = _uiState.value
            val result = GeckoExtensionManager.installFromUrl(
                context = appContext,
                rawUrl = cleanUrl,
                settings = snapshot.settings,
                activeProfile = snapshot.activeProfile
            )
            result.onSuccess { installed ->
                val list = GeckoExtensionManager.listExtensions(
                    context = appContext,
                    settings = _uiState.value.settings,
                    activeProfile = _uiState.value.activeProfile
                ).getOrElse {
                    (_uiState.value.installedExtensions.filterNot { it.id == installed.id } + installed)
                        .sortedBy { it.name.lowercase() }
                }
                val successMsg = "Расширение установлено: ${installed.name} v${installed.version}"
                if (showToast) {
                    Toast.makeText(appContext, successMsg, Toast.LENGTH_LONG).show()
                }
                _uiState.update {
                    it.copy(
                        installedExtensions = list,
                        isInstallingExtension = false,
                        installingExtensionUrl = null,
                        extensionError = null,
                        snackbarMessage = successMsg
                    )
                }
            }.onFailure { err ->
                val errorMsg = err.message ?: "Не удалось установить расширение"
                if (showToast) {
                    Toast.makeText(appContext, errorMsg, Toast.LENGTH_LONG).show()
                }
                _uiState.update {
                    it.copy(
                        isInstallingExtension = false,
                        installingExtensionUrl = null,
                        extensionError = errorMsg,
                        snackbarMessage = errorMsg
                    )
                }
            }
        }
    }

    fun installXpiFromUri(uri: Uri) {
        if (_uiState.value.isInstallingExtension) return
        _uiState.update { it.copy(isInstallingExtension = true, extensionError = null) }
        viewModelScope.launch {
            val snapshot = _uiState.value
            val result = GeckoExtensionManager.installFromContentUri(
                context = getApplication(),
                sourceUri = uri,
                settings = snapshot.settings,
                activeProfile = snapshot.activeProfile
            )
            result.onSuccess { installed ->
                val list = GeckoExtensionManager.listExtensions(
                    context = getApplication(),
                    settings = _uiState.value.settings,
                    activeProfile = _uiState.value.activeProfile
                ).getOrElse {
                    (_uiState.value.installedExtensions.filterNot { it.id == installed.id } + installed)
                        .sortedBy { it.name.lowercase() }
                }
                _uiState.update {
                    it.copy(
                        installedExtensions = list,
                        isInstallingExtension = false,
                        extensionError = null,
                        snackbarMessage = "Установлено расширение: ${installed.name} v${installed.version}"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isInstallingExtension = false,
                        extensionError = err.message ?: "Ошибка установки .xpi файла",
                        snackbarMessage = err.message ?: "Не удалось установить .xpi файл"
                    )
                }
            }
        }
    }

    fun toggleExtensionEnabled(extensionId: String, enabled: Boolean) {
        if (_uiState.value.extensionActionId != null) return
        _uiState.update { it.copy(extensionActionId = extensionId, extensionError = null) }
        viewModelScope.launch {
            val snapshot = _uiState.value
            val result = GeckoExtensionManager.setExtensionEnabled(
                context = getApplication(),
                extensionId = extensionId,
                enabled = enabled,
                settings = snapshot.settings,
                activeProfile = snapshot.activeProfile
            )
            result.onSuccess { updatedList ->
                _uiState.update {
                    it.copy(
                        installedExtensions = updatedList,
                        extensionActionId = null,
                        snackbarMessage = if (enabled) "Расширение включено" else "Расширение отключено"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        extensionActionId = null,
                        extensionError = err.message ?: "Не удалось изменить состояние расширения"
                    )
                }
            }
        }
    }

    fun uninstallExtension(extensionId: String) {
        if (_uiState.value.extensionActionId != null) return
        _uiState.update { it.copy(extensionActionId = extensionId, extensionError = null) }
        viewModelScope.launch {
            val snapshot = _uiState.value
            val result = GeckoExtensionManager.uninstallExtension(
                context = getApplication(),
                extensionId = extensionId,
                settings = snapshot.settings,
                activeProfile = snapshot.activeProfile
            )
            result.onSuccess { updatedList ->
                _uiState.update {
                    it.copy(
                        installedExtensions = updatedList,
                        extensionActionId = null,
                        snackbarMessage = "Расширение удалено"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        extensionActionId = null,
                        extensionError = err.message ?: "Не удалось удалить расширение"
                    )
                }
            }
        }
    }

    fun requestSessionWipe() {
        wipeAllEngineStorage()
        _uiState.update {
            it.copy(
                sessionWipeNonce = it.sessionWipeNonce + 1L,
                snackbarMessage = "Cookies, кеш и локальное хранилище очищены"
            )
        }
    }

    fun setDocumentStartSupported(supported: Boolean) {
        _uiState.update { it.copy(documentStartSupported = supported) }
    }

    fun setShowProfileSheet(show: Boolean) {
        _uiState.update { it.copy(showProfileSheet = show) }
    }

    fun setShowTabsSheet(show: Boolean) {
        _uiState.update { it.copy(showTabsSheet = show) }
    }

    fun setShowHistorySheet(show: Boolean) {
        _uiState.update { it.copy(showHistorySheet = show) }
    }

    fun showMessage(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun updateActiveTab(transform: (BrowserTab) -> BrowserTab) {
        _uiState.update { state ->
            val targetId = state.activeTab.id
            state.copy(
                tabs = state.tabs.map { if (it.id == targetId) transform(it) else it }
            )
        }
    }

    private fun updateSettings(transform: (BrowserSettings) -> BrowserSettings) {
        val updated = transform(_uiState.value.settings)
        _uiState.update { it.copy(settings = updated) }
        GeckoEngineManager.syncRuntimeSettings(updated, _uiState.value.activeProfile)
        viewModelScope.launch {
            profileStore.saveSettings(updated)
        }
    }

    private fun updateActiveProfile(transform: (DeviceProfile) -> DeviceProfile) {
        val activeId = _uiState.value.activeProfileId
        _uiState.update { state ->
            val updated = state.profiles.map { profile ->
                if (profile.id == activeId) transform(profile) else profile
            }
            state.copy(
                profiles = updated,
                profileSyncNonce = state.profileSyncNonce + 1L
            )
        }
        persistProfiles()
        GeckoEngineManager.updatePrivacyConfigForNextLaunch(
            getApplication(),
            _uiState.value.activeProfile,
            _uiState.value.settings.defaultWebRtcProtection
        )
    }

    private fun persistProfiles() {
        val snapshot = _uiState.value
        if (snapshot.profiles.isEmpty() || snapshot.activeProfileId.isBlank()) return
        viewModelScope.launch {
            profileStore.saveProfiles(snapshot.profiles, snapshot.activeProfileId)
        }
    }

    private fun persistBookmarks() {
        val current = _uiState.value.bookmarks
        viewModelScope.launch {
            profileStore.saveBookmarks(current)
        }
    }

    private fun persistHistory() {
        val current = _uiState.value.history
        viewModelScope.launch {
            profileStore.saveHistory(current)
        }
    }

    private fun persistTempAccounts() {
        val current = _uiState.value.tempAccounts
        viewModelScope.launch {
            profileStore.saveTempAccounts(current)
        }
    }

    companion object {
        private val BLOCKED_SCHEMES = setOf(
            "javascript", "vbscript", "intent", "content", "file", "data"
        )

        fun normalizeOrSearchUrl(raw: String, searchEngine: SearchEngine): String? {
            val cleaned = raw.trim()
            if (cleaned.isEmpty() || cleaned.contains('\n') || cleaned.contains('\r')) return null

            val lower = cleaned.lowercase()
            if (lower == "about:config" || lower == "about:about" || lower == "about:support") {
                return lower
            }
            val colonIdx = lower.indexOf(':')
            if (colonIdx > 0) {
                val scheme = lower.substring(0, colonIdx)
                if (scheme in BLOCKED_SCHEMES) return null
                if (scheme == "http" || scheme == "https") {
                    val parsed = Uri.parse(cleaned)
                    return if (!parsed.host.isNullOrBlank()) cleaned else null
                }
            }

            // Treat single token with a dot (e.g. "github.com", "sub.site.ru/path") as a URL
            val looksLikeDomain = !cleaned.contains(' ') &&
                cleaned.contains('.') &&
                !cleaned.startsWith('.') &&
                !cleaned.endsWith('.')
            if (looksLikeDomain) {
                val candidate = "https://$cleaned"
                val parsed = Uri.parse(candidate)
                if (!parsed.host.isNullOrBlank()) return candidate
            }

            return searchEngine.buildSearchUrl(cleaned)
        }

        fun normalizeDirectUrl(raw: String): String? {
            val cleaned = raw.trim()
            if (cleaned.isEmpty() || cleaned.contains('\n') || cleaned.contains('\r') || cleaned.contains(' ')) {
                return null
            }
            val lower = cleaned.lowercase()
            val colonIdx = lower.indexOf(':')
            if (colonIdx > 0) {
                val scheme = lower.substring(0, colonIdx)
                if (scheme in BLOCKED_SCHEMES) return null
                if (scheme == "http" || scheme == "https") {
                    val parsed = Uri.parse(cleaned)
                    return if (!parsed.host.isNullOrBlank()) cleaned else null
                }
                return null
            }
            if (!cleaned.contains('.') || cleaned.startsWith('.') || cleaned.endsWith('.')) return null
            val candidate = "https://$cleaned"
            val parsed = Uri.parse(candidate)
            return if (!parsed.host.isNullOrBlank()) candidate else null
        }

        fun normalizeAndValidateUrl(raw: String): String? =
            normalizeOrSearchUrl(raw, SearchEngine.DUCKDUCKGO)
    }
}

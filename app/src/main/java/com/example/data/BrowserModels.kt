package com.example.data

import android.net.Uri
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.Executor

enum class AppThemeMode(val id: String) {
    DARK_EMERALD("dark_emerald"),
    AMOLED("amoled"),
    LIGHT("light"),
    SYSTEM("system");

    companion object {
        fun fromId(id: String?): AppThemeMode =
            entries.firstOrNull { it.id == id } ?: DARK_EMERALD
    }
}

enum class AppAccentColor(val id: String) {
    EMERALD("emerald"),
    BLUE("blue"),
    PURPLE("purple"),
    AMBER("amber");

    companion object {
        fun fromId(id: String?): AppAccentColor =
            entries.firstOrNull { it.id == id } ?: EMERALD
    }
}

enum class UiScaleMode(
    val id: String,
    val scaleFactor: Float,
    val percent: Int
) {
    COMPACT("compact", 0.85f, 85),
    STANDARD("standard", 1.0f, 100),
    LARGE("large", 1.15f, 115);

    companion object {
        fun fromId(id: String?): UiScaleMode =
            entries.firstOrNull { it.id == id } ?: STANDARD
    }
}

enum class SearchEngine(
    val id: String,
    val displayName: String,
    private val searchUrlPrefix: String
) {
    GOOGLE("google", "Google", "https://www.google.com/search?q="),
    DUCKDUCKGO("duckduckgo", "DuckDuckGo", "https://duckduckgo.com/?q="),
    YANDEX("yandex", "Яндекс", "https://yandex.ru/search/?text="),
    STARTPAGE("startpage", "Startpage", "https://www.startpage.com/do/search?query=");

    fun buildSearchUrl(query: String): String = searchUrlPrefix + Uri.encode(query)

    companion object {
        fun fromId(id: String?): SearchEngine =
            entries.firstOrNull { it.id == id } ?: GOOGLE
    }
}

enum class AiModelOption(
    val id: String,
    val displayName: String
) {
    GEMINI_3_5_FLASH_LITE("gemini-3.5-flash-lite", "gemini-3.5-flash-lite"),
    GEMINI_3_8_FLASH("gemini-3.8-flash", "gemini-3.8-flash");

    companion object {
        const val DEFAULT_BASE_URL = "https://generativelanguage.googleapis.com"

        fun fromId(id: String?): AiModelOption =
            entries.firstOrNull { it.id == id } ?: GEMINI_3_5_FLASH_LITE
    }
}

enum class StartPageWallpaper(val id: String) {
    CLEAN("clean"),
    COSMOS("cosmos"),
    AURORA("aurora"),
    SUNSET("sunset"),
    GRAPHITE("graphite"),
    CUSTOM("custom");

    companion object {
        fun fromId(id: String?): StartPageWallpaper =
            entries.firstOrNull { it.id == id } ?: COSMOS
    }
}

enum class ToolbarButtonType(val id: String) {
    BACK("back"),
    FORWARD("forward"),
    HOME("home"),
    AI("ai"),
    BOOKMARK("bookmark"),
    HISTORY("history"),
    SHARE("share"),
    TABS("tabs")
}

data class ToolbarButtonConfig(
    val showBack: Boolean = true,
    val showForward: Boolean = true,
    val showHome: Boolean = true,
    val showAi: Boolean = true,
    val showBookmark: Boolean = true,
    val showHistory: Boolean = false,
    val showShare: Boolean = false,
    val showTabs: Boolean = true
) {
    fun isEnabled(type: ToolbarButtonType): Boolean = when (type) {
        ToolbarButtonType.BACK -> showBack
        ToolbarButtonType.FORWARD -> showForward
        ToolbarButtonType.HOME -> showHome
        ToolbarButtonType.AI -> showAi
        ToolbarButtonType.BOOKMARK -> showBookmark
        ToolbarButtonType.HISTORY -> showHistory
        ToolbarButtonType.SHARE -> showShare
        ToolbarButtonType.TABS -> showTabs
    }

    fun withToggle(type: ToolbarButtonType, enabled: Boolean): ToolbarButtonConfig = when (type) {
        ToolbarButtonType.BACK -> copy(showBack = enabled)
        ToolbarButtonType.FORWARD -> copy(showForward = enabled)
        ToolbarButtonType.HOME -> copy(showHome = enabled)
        ToolbarButtonType.AI -> copy(showAi = enabled)
        ToolbarButtonType.BOOKMARK -> copy(showBookmark = enabled)
        ToolbarButtonType.HISTORY -> copy(showHistory = enabled)
        ToolbarButtonType.SHARE -> copy(showShare = enabled)
        ToolbarButtonType.TABS -> copy(showTabs = enabled)
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("showBack", showBack)
        put("showForward", showForward)
        put("showHome", showHome)
        put("showAi", showAi)
        put("showBookmark", showBookmark)
        put("showHistory", showHistory)
        put("showShare", showShare)
        put("showTabs", showTabs)
    }

    companion object {
        fun fromJson(obj: JSONObject?): ToolbarButtonConfig {
            if (obj == null) return ToolbarButtonConfig()
            return ToolbarButtonConfig(
                showBack = obj.optBoolean("showBack", true),
                showForward = obj.optBoolean("showForward", true),
                showHome = obj.optBoolean("showHome", true),
                showAi = obj.optBoolean("showAi", true),
                showBookmark = obj.optBoolean("showBookmark", true),
                showHistory = obj.optBoolean("showHistory", false),
                showShare = obj.optBoolean("showShare", false),
                showTabs = obj.optBoolean("showTabs", true)
            )
        }
    }
}

data class BrowserSettings(
    val themeMode: AppThemeMode = AppThemeMode.DARK_EMERALD,
    val accentColor: AppAccentColor = AppAccentColor.EMERALD,
    val uiScale: UiScaleMode = UiScaleMode.STANDARD,
    val startPageWallpaper: StartPageWallpaper = StartPageWallpaper.COSMOS,
    val customWallpaperPath: String = "",
    val wallpaperDimAlpha: Float = 0.45f,
    val showStartClockWidget: Boolean = true,
    val addressBarAtBottom: Boolean = false,
    val hideBottomNavOnWebPages: Boolean = true,
    val toolbarButtons: ToolbarButtonConfig = ToolbarButtonConfig(),
    val forceDarkWebPages: Boolean = false,
    val hideInRecents: Boolean = false,
    val autoDetectCountryOnLaunch: Boolean = false,
    val appLockEnabled: Boolean = false,
    val appLockPinHash: String = "",
    val appLockPinSalt: String = "",
    val appLockBiometricEnabled: Boolean = true,
    val searchEngine: SearchEngine = SearchEngine.GOOGLE,
    val desktopMode: Boolean = false,
    val adBlockEnabled: Boolean = true,
    val javaScriptEnabled: Boolean = true,
    val textZoomPercent: Int = 100,
    val autoWipeOnProfileSwitch: Boolean = true,
    val blockThirdPartyCookies: Boolean = true,
    val defaultWebRtcProtection: Boolean = true,
    val aiEnabled: Boolean = true,
    val geminiApiKey: String = "",
    val aiModel: String = AiModelOption.GEMINI_3_5_FLASH_LITE.id,
    val aiBaseUrl: String = AiModelOption.DEFAULT_BASE_URL
)

data class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val url: String = "",
    val isStartPage: Boolean = true,
    val isSelfTest: Boolean = false,
    val isIncognito: Boolean = false,
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val reloadNonce: Long = 0L
)

data class BookmarkItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("url", url)
        put("createdAtMillis", createdAtMillis)
    }

    companion object {
        fun fromJson(obj: JSONObject): BookmarkItem? = runCatching {
            BookmarkItem(
                id = obj.optString("id", UUID.randomUUID().toString()),
                title = obj.getString("title"),
                url = obj.getString("url"),
                createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis())
            )
        }.getOrNull()

        fun defaultBookmarks(): List<BookmarkItem> = listOf(
            BookmarkItem(title = "Google", url = "https://www.google.com"),
            BookmarkItem(title = "DuckDuckGo", url = "https://duckduckgo.com"),
            BookmarkItem(title = "Wikipedia", url = "https://ru.wikipedia.org"),
            BookmarkItem(title = "GitHub", url = "https://github.com"),
            BookmarkItem(title = "YouTube", url = "https://m.youtube.com"),
            BookmarkItem(title = "Reddit", url = "https://www.reddit.com")
        )
    }
}

data class HistoryEntry(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
    val visitedAtMillis: Long = System.currentTimeMillis()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("url", url)
        put("visitedAtMillis", visitedAtMillis)
    }

    companion object {
        fun fromJson(obj: JSONObject): HistoryEntry? = runCatching {
            HistoryEntry(
                id = obj.optString("id", UUID.randomUUID().toString()),
                title = obj.optString("title", ""),
                url = obj.getString("url"),
                visitedAtMillis = obj.optLong("visitedAtMillis", System.currentTimeMillis())
            )
        }.getOrNull()
    }
}

object AdBlockFilter {
    private val blockedHosts = setOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "google-analytics.com",
        "googletagmanager.com",
        "adservice.google.com",
        "pagead2.googlesyndication.com",
        "mc.yandex.ru",
        "an.yandex.ru",
        "yabs.yandex.ru",
        "top-fwz1.mail.ru",
        "ad.mail.ru",
        "taboola.com",
        "outbrain.com",
        "criteo.com",
        "criteo.net",
        "scorecardresearch.com",
        "quantserve.com",
        "amazon-adsystem.com",
        "adnxs.com",
        "pubmatic.com",
        "rubiconproject.com",
        "openx.net",
        "hotjar.com",
        "mixpanel.com",
        "amplitude.com",
        "appsflyer.com",
        "adjust.com",
        "branch.io",
        "ads-twitter.com",
        "analytics.tiktok.com",
        "connect.facebook.net",
        "pixel.facebook.com"
    )

    fun shouldBlock(uri: Uri?): Boolean {
        val host = uri?.host?.lowercase() ?: return false
        return blockedHosts.any { blocked ->
            host == blocked || host.endsWith(".$blocked")
        }
    }
}

object ProxyHelper {
    private val hostPortRegex = Regex("^[A-Za-z0-9.-]+:\\d{1,5}$")

    fun isSupported(): Boolean =
        WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)

    fun validateHostPort(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val withoutScheme = trimmed
            .removePrefix("http://")
            .removePrefix("https://")
            .trim()
        if (!hostPortRegex.matches(withoutScheme)) return null
        val port = withoutScheme.substringAfterLast(':').toIntOrNull() ?: return null
        if (port !in 1..65535) return null
        val host = withoutScheme.substringBeforeLast(':')
        if (host.isBlank() || host.startsWith('.') || host.endsWith('.')) return null
        return "$host:$port"
    }

    fun applyProfileProxy(proxyAddress: String, executor: Executor = Executor { it.run() }): Boolean {
        if (!isSupported()) return false
        return runCatching {
            val controller = ProxyController.getInstance()
            val cleaned = validateHostPort(proxyAddress)
            if (cleaned.isNullOrEmpty()) {
                controller.clearProxyOverride(executor) {}
            } else {
                val config = ProxyConfig.Builder()
                    .addProxyRule("http://$cleaned")
                    .addBypassRule("<local>")
                    .build()
                controller.setProxyOverride(config, executor) {}
            }
            true
        }.getOrDefault(false)
    }
}

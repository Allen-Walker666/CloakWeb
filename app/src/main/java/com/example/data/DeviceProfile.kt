package com.example.data

import org.json.JSONArray
import org.json.JSONObject

enum class DeviceCategory(val id: String) {
    MOBILE("mobile"),
    DESKTOP("desktop");

    companion object {
        fun fromId(id: String?): DeviceCategory =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: MOBILE
    }
}

enum class DeviceCategoryFilter(val id: String) {
    ALL("all"),
    MOBILE("mobile"),
    DESKTOP("desktop");

    companion object {
        fun fromId(id: String?): DeviceCategoryFilter =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: ALL
    }
}

enum class OsFamily(
    val id: String,
    val displayName: String,
    val clientHintsPlatform: String
) {
    ANDROID("android", "Android", "Android"),
    IOS("ios", "iOS", "iOS"),
    IPADOS("ipados", "iPadOS", "iPadOS"),
    WINDOWS("windows", "Windows", "Windows"),
    MACOS("macos", "macOS", "macOS"),
    LINUX("linux", "Linux", "Linux");

    companion object {
        fun fromId(id: String?): OsFamily =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: ANDROID
    }
}

enum class BrowserFamily(
    val id: String,
    val displayName: String,
    val shortName: String,
    val supportsClientHints: Boolean
) {
    CHROME("chrome", "Chrome", "Cr", true),
    SAFARI("safari", "Safari", "Safari", false),
    FIREFOX("firefox", "Firefox", "FF", false),
    EDGE("edge", "Edge", "Edge", true),
    SAMSUNG_INTERNET("samsung_internet", "Samsung Internet", "Samsung", true);

    companion object {
        fun fromId(id: String?): BrowserFamily =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: CHROME
    }
}

enum class BrowserFilter(val id: String) {
    ANY("any"),
    CHROME("chrome"),
    SAFARI("safari"),
    FIREFOX("firefox"),
    EDGE("edge");

    fun matches(family: BrowserFamily): Boolean = when (this) {
        ANY -> true
        CHROME -> family == BrowserFamily.CHROME || family == BrowserFamily.SAMSUNG_INTERNET
        SAFARI -> family == BrowserFamily.SAFARI
        FIREFOX -> family == BrowserFamily.FIREFOX
        EDGE -> family == BrowserFamily.EDGE
    }

    companion object {
        fun fromId(id: String?): BrowserFilter =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: ANY
    }
}

data class ScreenSpec(
    val width: Int,
    val height: Int,
    val dpr: Double
)

data class LocaleSpec(
    val countryCode: String,
    val countryName: String,
    val flag: String,
    val language: String,
    val languages: List<String>,
    val timezone: String,
    val timezoneOffset: Int
) {
    /**
     * Formats an RFC-compliant weighted Accept-Language HTTP header synced with this locale,
     * e.g. "cs-CZ,cs;q=0.9,en;q=0.8" or "de-DE,de;q=0.9,en-US;q=0.8,en;q=0.7".
     */
    fun buildAcceptLanguageHeader(): String {
        val ordered = (listOf(language) + languages)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        if (ordered.isEmpty()) return "en-US,en;q=0.9"
        return ordered.mapIndexed { index, lang ->
            if (index == 0) {
                lang
            } else {
                val q = (10 - index).coerceAtLeast(1)
                "$lang;q=0.$q"
            }
        }.joinToString(",")
    }
}

data class WebGlSpec(
    val vendor: String,
    val renderer: String
)

data class NoiseSpec(
    val canvas: Double,
    val rects: Double
)

data class MaskingLayers(
    val navigatorAndLocale: Boolean = true,
    val clientHints: Boolean = true,
    val screenAndDpr: Boolean = true,
    val timezone: Boolean = true,
    val webGl: Boolean = true,
    val canvasNoise: Boolean = true,
    val clientRects: Boolean = true,
    val webRtcProtection: Boolean = true
) {
    val activeCount: Int
        get() = listOf(
            navigatorAndLocale,
            clientHints,
            screenAndDpr,
            timezone,
            webGl,
            canvasNoise,
            clientRects,
            webRtcProtection
        ).count { it }
}

data class DeviceProfile(
    val id: String,
    val label: String,
    val manufacturer: String,
    val model: String,
    val androidVersion: String,
    val chromeMajor: String,
    val chromeFull: String,
    val userAgent: String,
    val platform: String,
    val cores: Int,
    val memory: Int,
    val screen: ScreenSpec,
    val locale: LocaleSpec,
    val webgl: WebGlSpec,
    val noise: NoiseSpec,
    val layers: MaskingLayers = MaskingLayers(),
    val deviceCategory: DeviceCategory = DeviceCategory.MOBILE,
    val osFamily: OsFamily = OsFamily.ANDROID,
    val osVersion: String = androidVersion,
    val browserFamily: BrowserFamily = BrowserFamily.CHROME,
    val browserMajor: String = chromeMajor,
    val browserFull: String = chromeFull,
    val maxTouchPoints: Int = if (deviceCategory == DeviceCategory.DESKTOP) 0 else 5,
    val architecture: String = if (deviceCategory == DeviceCategory.DESKTOP && osFamily != OsFamily.MACOS) "x86" else "arm",
    val proxyAddress: String = "",
    val detectedIp: String = "",
    val detectedCountryLabel: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    val isDesktop: Boolean
        get() = deviceCategory == DeviceCategory.DESKTOP

    val osDisplayLabel: String
        get() = "${osFamily.displayName} $osVersion".trim()

    val browserDisplayLabel: String
        get() = "${browserFamily.displayName} $browserMajor".trim()

    val shortBadgeLabel: String
        get() = "$osDisplayLabel • ${browserFamily.shortName} $browserMajor"

    fun toMaskingJson(): JSONObject {
        val supportsCh = browserFamily.supportsClientHints &&
            osFamily != OsFamily.IOS &&
            osFamily != OsFamily.IPADOS
        return JSONObject().apply {
            put("userAgent", userAgent)
            put("platform", platform)
            put("cores", cores)
            put("memory", memory)
            put("chromeMajor", chromeMajor)
            put("chromeFull", chromeFull)
            put("model", model)
            put("androidVersion", androidVersion)
            put("deviceCategory", deviceCategory.id)
            put("isDesktop", isDesktop)
            put("osFamily", osFamily.id)
            put("osVersion", osVersion)
            put("chPlatform", osFamily.clientHintsPlatform)
            put("browserFamily", browserFamily.id)
            put("browserMajor", browserMajor)
            put("browserFull", browserFull)
            put("supportsClientHints", supportsCh)
            put("maxTouchPoints", maxTouchPoints)
            put("architecture", architecture)
            put(
                "screen",
                JSONObject().apply {
                    put("width", screen.width)
                    put("height", screen.height)
                    put("dpr", screen.dpr)
                }
            )
            put(
                "locale",
                JSONObject().apply {
                    put("countryCode", locale.countryCode)
                    put("language", locale.language)
                    put("languages", JSONArray(locale.languages))
                    put("timezone", locale.timezone)
                    put("timezoneOffset", locale.timezoneOffset)
                }
            )
            put(
                "webgl",
                JSONObject().apply {
                    put("vendor", webgl.vendor)
                    put("renderer", webgl.renderer)
                }
            )
            put(
                "noise",
                JSONObject().apply {
                    put("canvas", noise.canvas)
                    put("rects", noise.rects)
                }
            )
            put(
                "layers",
                JSONObject().apply {
                    put("navigatorAndLocale", layers.navigatorAndLocale)
                    put("clientHints", layers.clientHints)
                    put("screenAndDpr", layers.screenAndDpr)
                    put("timezone", layers.timezone)
                    put("webGl", layers.webGl)
                    put("canvasNoise", layers.canvasNoise)
                    put("clientRects", layers.clientRects)
                    put("webRtcProtection", layers.webRtcProtection)
                }
            )
        }
    }

    fun toStorageJson(): JSONObject {
        return toMaskingJson().apply {
            put("id", id)
            put("label", label)
            put("manufacturer", manufacturer)
            put("proxyAddress", proxyAddress)
            put("detectedIp", detectedIp)
            put("detectedCountryLabel", detectedCountryLabel)
            put("createdAtMillis", createdAtMillis)
            getJSONObject("locale").apply {
                put("countryName", locale.countryName)
                put("flag", locale.flag)
            }
        }
    }

    companion object {
        fun fromStorageJson(json: JSONObject): DeviceProfile? {
            return runCatching {
                val screenObj = json.getJSONObject("screen")
                val localeObj = json.getJSONObject("locale")
                val webglObj = json.getJSONObject("webgl")
                val noiseObj = json.getJSONObject("noise")
                val layersObj = json.optJSONObject("layers")
                val langsArr = localeObj.getJSONArray("languages")
                val langs = buildList {
                    for (i in 0 until langsArr.length()) {
                        add(langsArr.getString(i))
                    }
                }
                val androidVer = json.getString("androidVersion")
                val chromeMaj = json.getString("chromeMajor")
                val chromeFullVer = json.getString("chromeFull")
                val category = DeviceCategory.fromId(json.optString("deviceCategory", "mobile"))
                val osFam = OsFamily.fromId(json.optString("osFamily", "android"))
                val browserFam = BrowserFamily.fromId(json.optString("browserFamily", "chrome"))
                val defaultTouch = if (category == DeviceCategory.DESKTOP) 0 else 5
                val defaultArch = if (category == DeviceCategory.DESKTOP && osFam != OsFamily.MACOS) "x86" else "arm"

                DeviceProfile(
                    id = json.getString("id"),
                    label = json.getString("label"),
                    manufacturer = json.optString("manufacturer", "Android"),
                    model = json.getString("model"),
                    androidVersion = androidVer,
                    chromeMajor = chromeMaj,
                    chromeFull = chromeFullVer,
                    userAgent = json.getString("userAgent"),
                    platform = json.getString("platform"),
                    cores = json.getInt("cores"),
                    memory = json.getInt("memory"),
                    screen = ScreenSpec(
                        width = screenObj.getInt("width"),
                        height = screenObj.getInt("height"),
                        dpr = screenObj.getDouble("dpr")
                    ),
                    locale = LocaleSpec(
                        countryCode = localeObj.optString("countryCode", "DE"),
                        countryName = localeObj.optString("countryName", "Германия"),
                        flag = localeObj.optString("flag", "\uD83C\uDDE9\uD83C\uDDEA"),
                        language = localeObj.getString("language"),
                        languages = langs,
                        timezone = localeObj.getString("timezone"),
                        timezoneOffset = localeObj.getInt("timezoneOffset")
                    ),
                    webgl = WebGlSpec(
                        vendor = webglObj.getString("vendor"),
                        renderer = webglObj.getString("renderer")
                    ),
                    noise = NoiseSpec(
                        canvas = noiseObj.getDouble("canvas"),
                        rects = noiseObj.getDouble("rects")
                    ),
                    layers = if (layersObj != null) {
                        MaskingLayers(
                            navigatorAndLocale = layersObj.optBoolean("navigatorAndLocale", true),
                            clientHints = layersObj.optBoolean("clientHints", true),
                            screenAndDpr = layersObj.optBoolean("screenAndDpr", true),
                            timezone = layersObj.optBoolean("timezone", true),
                            webGl = layersObj.optBoolean("webGl", true),
                            canvasNoise = layersObj.optBoolean("canvasNoise", true),
                            clientRects = layersObj.optBoolean("clientRects", true),
                            webRtcProtection = layersObj.optBoolean("webRtcProtection", true)
                        )
                    } else {
                        MaskingLayers()
                    },
                    deviceCategory = category,
                    osFamily = osFam,
                    osVersion = json.optString("osVersion", androidVer),
                    browserFamily = browserFam,
                    browserMajor = json.optString("browserMajor", chromeMaj),
                    browserFull = json.optString("browserFull", chromeFullVer),
                    maxTouchPoints = json.optInt("maxTouchPoints", defaultTouch),
                    architecture = json.optString("architecture", defaultArch),
                    proxyAddress = json.optString("proxyAddress", ""),
                    detectedIp = json.optString("detectedIp", ""),
                    detectedCountryLabel = json.optString("detectedCountryLabel", ""),
                    createdAtMillis = json.optLong("createdAtMillis", System.currentTimeMillis())
                )
            }.getOrNull()
        }
    }
}

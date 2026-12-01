package com.example.data

import java.security.SecureRandom
import java.util.UUID
import kotlin.math.roundToInt

data class CountryPreset(
    val code: String,
    val nameRu: String,
    val flag: String,
    val language: String,
    val languages: List<String>,
    val timezone: String,
    val timezoneOffset: Int
)

private data class ProfilePreset(
    val label: String,
    val manufacturer: String,
    val model: String,
    val deviceCategory: DeviceCategory,
    val osFamily: OsFamily,
    val osVersion: String,
    val browserFamily: BrowserFamily,
    val browserMajor: String,
    val browserFull: String,
    val userAgent: String,
    val platform: String,
    val cores: Int,
    val memory: Int,
    val maxTouchPoints: Int,
    val architecture: String,
    val screen: ScreenSpec,
    val webgl: WebGlSpec
)

object AndroidProfileGenerator {

    private val random = SecureRandom()

    val countries: List<CountryPreset> = listOf(
        CountryPreset(
            code = "DE",
            nameRu = "Германия",
            flag = "\uD83C\uDDE9\uD83C\uDDEA",
            language = "de-DE",
            languages = listOf("de-DE", "de", "en-US", "en"),
            timezone = "Europe/Berlin",
            timezoneOffset = -60
        ),
        CountryPreset(
            code = "US",
            nameRu = "США",
            flag = "\uD83C\uDDFA\uD83C\uDDF8",
            language = "en-US",
            languages = listOf("en-US", "en"),
            timezone = "America/New_York",
            timezoneOffset = 300
        ),
        CountryPreset(
            code = "GB",
            nameRu = "Британия",
            flag = "\uD83C\uDDEC\uD83C\uDDE7",
            language = "en-GB",
            languages = listOf("en-GB", "en-US", "en"),
            timezone = "Europe/London",
            timezoneOffset = 0
        ),
        CountryPreset(
            code = "CZ",
            nameRu = "Чехия",
            flag = "\uD83C\uDDE8\uD83C\uDDFF",
            language = "cs-CZ",
            languages = listOf("cs-CZ", "cs", "en"),
            timezone = "Europe/Prague",
            timezoneOffset = -60
        ),
        CountryPreset(
            code = "FR",
            nameRu = "Франция",
            flag = "\uD83C\uDDEB\uD83C\uDDF7",
            language = "fr-FR",
            languages = listOf("fr-FR", "fr", "en-US", "en"),
            timezone = "Europe/Paris",
            timezoneOffset = -60
        ),
        CountryPreset(
            code = "NL",
            nameRu = "Нидерланды",
            flag = "\uD83C\uDDF3\uD83C\uDDF1",
            language = "nl-NL",
            languages = listOf("nl-NL", "nl", "en-US", "en"),
            timezone = "Europe/Amsterdam",
            timezoneOffset = -60
        ),
        CountryPreset(
            code = "JP",
            nameRu = "Япония",
            flag = "\uD83C\uDDEF\uD83C\uDDF5",
            language = "ja-JP",
            languages = listOf("ja-JP", "ja", "en-US", "en"),
            timezone = "Asia/Tokyo",
            timezoneOffset = -540
        ),
        CountryPreset(
            code = "SG",
            nameRu = "Сингапур",
            flag = "\uD83C\uDDF8\uD83C\uDDEC",
            language = "en-SG",
            languages = listOf("en-SG", "en-GB", "en"),
            timezone = "Asia/Singapore",
            timezoneOffset = -480
        ),
        CountryPreset(
            code = "PL",
            nameRu = "Польша",
            flag = "\uD83C\uDDF5\uD83C\uDDF1",
            language = "pl-PL",
            languages = listOf("pl-PL", "pl", "en-US", "en"),
            timezone = "Europe/Warsaw",
            timezoneOffset = -60
        ),
        CountryPreset(
            code = "CA",
            nameRu = "Канада",
            flag = "\uD83C\uDDE8\uD83C\uDDE6",
            language = "en-CA",
            languages = listOf("en-CA", "en-US", "fr-CA", "en"),
            timezone = "America/Toronto",
            timezoneOffset = 300
        ),
        CountryPreset(
            code = "BR",
            nameRu = "Бразилия",
            flag = "\uD83C\uDDE7\uD83C\uDDF7",
            language = "pt-BR",
            languages = listOf("pt-BR", "pt", "en-US", "en"),
            timezone = "America/Sao_Paulo",
            timezoneOffset = 180
        )
    )

    private const val CHROME_133_FULL = "133.0.6943.137"
    private const val CHROME_134_FULL = "134.0.6998.135"
    private const val EDGE_133_FULL = "133.0.3065.82"
    private const val FIREFOX_135_FULL = "135.0"
    private const val SAMSUNG_27_FULL = "27.0.0.79"

    private fun androidChromeUa(androidVer: String, model: String, chromeFull: String): String =
        "Mozilla/5.0 (Linux; Android $androidVer; $model) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$chromeFull Mobile Safari/537.36"

    private fun androidSamsungUa(androidVer: String, model: String): String =
        "Mozilla/5.0 (Linux; Android $androidVer; $model) AppleWebKit/537.36 (KHTML, like Gecko) SamsungBrowser/27.0 Chrome/125.0.0.0 Mobile Safari/537.36"

    private fun androidFirefoxUa(androidVer: String): String =
        "Mozilla/5.0 (Android $androidVer; Mobile; rv:135.0) Gecko/135.0 Firefox/135.0"

    private fun androidEdgeUa(androidVer: String, model: String): String =
        "Mozilla/5.0 (Linux; Android $androidVer; $model) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$CHROME_133_FULL Mobile Safari/537.36 EdgA/$EDGE_133_FULL"

    private fun iosSafariUa(iosUnderscore: String, safariVer: String): String =
        "Mozilla/5.0 (iPhone; CPU iPhone OS $iosUnderscore like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/$safariVer Mobile/15E148 Safari/604.1"

    private fun iosChromeUa(iosUnderscore: String, chromeFull: String): String =
        "Mozilla/5.0 (iPhone; CPU iPhone OS $iosUnderscore like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) CriOS/$chromeFull Mobile/15E148 Safari/604.1"

    private fun ipadSafariUa(osUnderscore: String, safariVer: String): String =
        "Mozilla/5.0 (iPad; CPU OS $osUnderscore like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/$safariVer Mobile/15E148 Safari/604.1"

    private fun ipadChromeUa(osUnderscore: String, chromeFull: String): String =
        "Mozilla/5.0 (iPad; CPU OS $osUnderscore like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) CriOS/$chromeFull Mobile/15E148 Safari/604.1"

    private fun winChromeUa(chromeFull: String): String =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$chromeFull Safari/537.36"

    private fun winEdgeUa(): String =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$CHROME_133_FULL Safari/537.36 Edg/$EDGE_133_FULL"

    private fun winFirefoxUa(): String =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:135.0) Gecko/20100101 Firefox/135.0"

    private fun macSafariUa(macUnderscore: String, safariVer: String): String =
        "Mozilla/5.0 (Macintosh; Intel Mac OS X $macUnderscore) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/$safariVer Safari/605.1.15"

    private fun macChromeUa(chromeFull: String): String =
        "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$chromeFull Safari/537.36"

    private fun macFirefoxUa(): String =
        "Mozilla/5.0 (Macintosh; Intel Mac OS X 10.15; rv:135.0) Gecko/20100101 Firefox/135.0"

    private fun linuxChromeUa(chromeFull: String): String =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$chromeFull Safari/537.36"

    /**
     * 39 curated real-world hardware & browser presets across Android, iOS/iPadOS, Windows 10/11,
     * macOS Sonoma/Sequoia, and Linux.
     */
    private val profilePresets: List<ProfilePreset> = listOf(
        // ==================== ANDROID (14 presets) ====================
        ProfilePreset(
            label = "Galaxy S24 Ultra",
            manufacturer = "Samsung",
            model = "SM-S928B",
            deviceCategory = DeviceCategory.MOBILE,
            osFamily = OsFamily.ANDROID,
            osVersion = "14",
            browserFamily = BrowserFamily.CHROME,
            browserMajor = "133",
            browserFull = CHROME_133_FULL,
            userAgent = androidChromeUa("14", "SM-S928B", CHROME_133_FULL),
            platform = "Linux armv81",
            cores = 8,
            memory = 12,
            maxTouchPoints = 5,
            architecture = "arm",
            screen = ScreenSpec(412, 915, 3.5),
            webgl = WebGlSpec("Qualcomm", "Adreno (TM) 750")
        ),
        ProfilePreset(
            label = "Galaxy S24 Ultra",
            manufacturer = "Samsung",
            model = "SM-S928B",
            deviceCategory = DeviceCategory.MOBILE,
            osFamily = OsFamily.ANDROID,
            osVersion = "14",
            browserFamily = BrowserFamily.SAMSUNG_INTERNET,
            browserMajor = "27",
            browserFull = SAMSUNG_27_FULL,
            userAgent = androidSamsungUa("14", "SM-S928B"),
            platform = "Linux armv81",
            cores = 8,
            memory = 12,
            maxTouchPoints = 5,
            architecture = "arm",
            screen = ScreenSpec(412, 915, 3.5),
            webgl = WebGlSpec("Qualcomm", "Adreno (TM) 750")
        ),
        ProfilePreset(
            label = "Galaxy A55 5G",
            manufacturer = "Samsung",
            model = "SM-A556B",
            deviceCategory = DeviceCategory.MOBILE,
            osFamily = OsFamily.ANDROID,
            osVersion = "14",
            browserFamily = BrowserFamily.SAMSUNG_INTERNET,
            browserMajor = "27",
            browserFull = SAMSUNG_27_FULL,
            userAgent = androidSamsungUa("14", "SM-A556B"),
            platform = "Linux armv81",
            cores = 8,
            memory = 8,
            maxTouchPoints = 5,
            architecture = "arm",
            screen = ScreenSpec(384, 854, 2.8125),
            webgl = WebGlSpec("Samsung Electronics Co., Ltd.", "ANGLE (Samsung Xclipse 530)")
        ),
        ProfilePreset(
            label = "Galaxy A55 5G",
            manufacturer = "Samsung",
            model = "SM-A556B",
            deviceCategory = DeviceCategory.MOBILE,
            osFamily = OsFamily.ANDROID,
            osVersion = "14",
            browserFamily = BrowserFamily.CHROME,
            browserMajor = "133",
            browserFull = CHROME_133_FULL,
            userAgent = androidChromeUa("14", "SM-A556B", CHROME_133_FULL),
            platform = "Linux armv81",
            cores = 8,
            memory = 8,
            maxTouchPoints = 5,
            architecture = "arm",
            screen = ScreenSpec(384, 854, 2.8125),
            webgl = WebGlSpec("Samsung Electronics Co., Ltd.", "ANGLE (Samsung Xclipse 530)")
        ),
        ProfilePreset(
            label = "Pixel 8 Pro",
            manufacturer = "Google",
            model = "Pixel 8 Pro",
            deviceCategory = DeviceCategory.MOBILE,
            osFamily = OsFamily.ANDROID,
            osVersion = "15",
            browserFamily = BrowserFamily.CHROME,
            browserMajor = "133",
            browserFull = CHROME_133_FULL,
            userAgent = androidChromeUa("15", "Pixel 8 Pro", CHROME_133_FULL),
            platform = "Linux armv81",
            cores = 9,
            memory = 12,
            maxTouchPoints = 5,
            architecture = "arm",
            screen = ScreenSpec(412, 915, 3.0),
            webgl = WebGlSpec("ARM", "Mali-G715")
        ),
        ProfilePreset(
            label = "Pixel 9",
            manufacturer = "Google",
            model = "Pixel 9",
            deviceCategory = DeviceCategory.MOBILE,
            osFamily = OsFamily.ANDROID,
            osVersion = "15",
            browserFamily = BrowserFamily.CHROME,
            browserMajor = "134",
            browserFull = CHROME_134_FULL,
            userAgent = androidChromeUa("15", "Pixel 9", CHROME_134_FULL),
            platform = "Linux armv81",
            cores = 8,
            memory = 12,
            maxTouchPoints = 5,
            architecture = "arm",
            screen = ScreenSpec(412, 924, 2.625),
            webgl = WebGlSpec("ARM", "Mali-G715")
        ),
        ProfilePreset(
            label = "Pixel 9",
            manufacturer = "Google",
            model = "Pixel 9",
            deviceCategory = DeviceCategory.MOBILE,
            osFamily = OsFamily.ANDROID,
            osVersion = "15",
            browserFamily = BrowserFamily.FIREFOX,
            browserMajor = "135",
            browserFull = FIREFOX_135_FULL,
            userAgent = androidFirefoxUa("15"),
            platform = "Linux aarch64",
            cores = 8,
            memory = 12,
            maxTouchPoints = 5,
            architecture = "arm",
            screen = ScreenSpec(412, 924, 2.625),
            webgl = WebGlSpec("ARM", "Mali-G715")
        ),
        ProfilePreset(
            label = "Xiaomi 14",
            manufacturer = "Xiaomi",
            model = "23127PN0CG",
            deviceCategory = DeviceCategory.MOBILE,
            osFamily = OsFamily.ANDROID,
            osVersion = "14",
            browserFamily = BrowserFamily.CHROME,
            browserMajor = "133",
            browserFull = CHROME_133_FULL,
            userAgent = androidChromeUa("14", "23127PN0CG", CHROME_133_FULL),
            platform = "Linux armv81",
            cores = 8,
            memory = 12,
            maxTouchPoints = 5,
            architecture = "arm",
            screen = ScreenSpec(393, 873, 3.0),
            webgl = WebGlSpec("Qualcomm", "Adreno (TM) 750")
        ),
        ProfilePreset(
            label = "Xiaomi 14",
            manufacturer = "Xiaomi",
            model = "23127PN0CG",
            deviceCategory = DeviceCategory.MOBILE,
            osFamily = OsFamily.ANDROID,
            osVersion = "14",
            browserFamily = BrowserFamily.EDGE,
            browserMajor = "133",
            browserFull = EDGE_133_FULL,
            userAgent = androidEdgeUa("14", "23127PN0CG"),
            platform = "Linux armv81",
            cores = 8,
            memory = 12,
            maxTouchPoints = 5,
            architecture = "arm",
            screen = ScreenSpec(393, 873, 3.0),
            webgl = WebGlSpec("Qualcomm", "Adreno (TM) 750")
        ),
        ProfilePreset(
            label = "OnePlus 12",
            manufacturer = "OnePlus",
            model = "CPH2581",
            deviceCategory = DeviceCategory.MOBILE,
            osFamily = OsFamily.ANDROID,
            osVersion = "14",
            browserFamily = BrowserFamily.CHROME,
            browserMajor = "133",
            browserFull = CHROME_133_FULL,
            userAgent = androidChromeUa("14", "CPH2581", CHROME_133_FULL),
            platform = "Linux armv81",
            cores = 8,
            memory = 12,
            maxTouchPoints = 5,
            architecture = "arm",
            screen = ScreenSpec(412, 919, 3.5),
            webgl = WebGlSpec("Qualcomm", "Adreno (TM) 750")
        ),
        ProfilePreset(
            label = "OnePlus 12",
            manufacturer = "OnePlus",
            model = "CPH2581",
            deviceCategory = DeviceCategory.MOBILE,
            osFamily = OsFamily.ANDROID,
            osVersion = "14",
            browserFamily = BrowserFamily.FIREFOX,
            browserMajor = "135",
            browserFull = FIREFOX_135_FULL,
            userAgent = androidFirefoxUa("14"),
            platform = "Linux aarch64",
            cores = 8,
            memory = 12,
            maxTouchPoints = 5,
            architecture = "arm",
            screen = ScreenSpec(412, 919, 3.5),
            webgl = WebGlSpec("Qualcomm", "Adreno (TM) 750")
        ),
        ProfilePreset(
            label = "Nothing Phone (2a)",
            manufacturer = "Nothing",
            model = "A142",
            deviceCategory = DeviceCategory.MOBILE,
            osFamily = OsFamily.ANDROID,
            osVersion = "14",
            browserFamily = BrowserFamily.CHROME,
            browserMajor = "133",
            browserFull = CHROME_133_FULL,
            userAgent = androidChromeUa("14", "A142", CHROME_133_FULL),
            platform = "Linux armv81",
            cores = 8,
            memory = 8,
            maxTouchPoints = 5,
            architecture = "arm",
            screen = ScreenSpec(412, 915, 2.625),
            webgl = WebGlSpec("ARM", "Mali-G610 MC4")
        ),
        ProfilePreset(
            label = "Sony Xperia 1 VI",
            manufacturer = "Sony",
            model = "XQ-EC54",
            deviceCategory = DeviceCategory.MOBILE,
            osFamily = OsFamily.ANDROID,
            osVersion = "14",
            browserFamily = BrowserFamily.CHROME,
            browserMajor = "133",
            browserFull = CHROME_133_FULL,
            userAgent = androidChromeUa("14", "XQ-EC54", CHROME_133_FULL),
            platform = "Linux armv81",
            cores = 8,
            memory = 12,
            maxTouchPoints = 5,
            architecture = "arm",
            screen = ScreenSpec(390, 844, 2.75),
            webgl = WebGlSpec("Qualcomm", "Adreno (TM) 750")
        ),
        ProfilePreset(
            label = "Sony Xperia 1 VI",
            manufacturer = "Sony",
            model = "XQ-EC54",
            deviceCategory = DeviceCategory.MOBILE,
            osFamily = OsFamily.ANDROID,
            osVersion = "14",
            browserFamily = BrowserFamily.EDGE,
            browserMajor = "133",
            browserFull = EDGE_133_FULL,
            userAgent = androidEdgeUa("14", "XQ-EC54"),
            platform = "Linux armv81",
            cores = 8,
            memory = 12,
            maxTouchPoints = 5,
            architecture = "arm",
            screen = ScreenSpec(390, 844, 2.75),
            webgl = WebGlSpec("Qualcomm", "Adreno (TM) 750")
        ),

        // ==================== iOS / iPadOS (8 presets) ====================
        ProfilePreset(
            label = "iPhone 15 Pro Max",
            manufacturer = "Apple",
            model = "iPhone16,2",
            deviceCategory = DeviceCategory.MOBILE,
            osFamily = OsFamily.IOS,
            osVersion = "18.2",
            browserFamily = BrowserFamily.SAFARI,
            browserMajor = "18",
            browserFull = "18.2",
            userAgent = iosSafariUa("18_2", "18.2"),
            platform = "iPhone",
            cores = 6,
            memory = 8,
            maxTouchPoints = 5,
            architecture = "arm",
            screen = ScreenSpec(430, 932, 3.0),
            webgl = WebGlSpec("Apple Inc.", "Apple GPU")
        ),
        ProfilePreset(
            label = "iPhone 15 Pro Max",
            manufacturer = "Apple",
            model = "iPhone16,2",
            deviceCategory = DeviceCategory.MOBILE,
            osFamily = OsFamily.IOS,
            osVersion = "18.2",
            browserFamily = BrowserFamily.CHROME,
            browserMajor = "133",
            browserFull = CHROME_133_FULL,
            userAgent = iosChromeUa("18_2", CHROME_133_FULL),
            platform = "iPhone",
            cores = 6,
            memory = 8,
            maxTouchPoints = 5,
            architecture = "arm",
            screen = ScreenSpec(430, 932, 3.0),
            webgl = WebGlSpec("Apple Inc.", "Apple GPU")
        ),
        ProfilePreset(
            label = "iPhone 16 Pro",
            manufacturer = "Apple",
            model = "iPhone17,1",
            deviceCategory = DeviceCategory.MOBILE,
            osFamily = OsFamily.IOS,
            osVersion = "18.3",
            browserFamily = BrowserFamily.SAFARI,
            browserMajor = "18",
            browserFull = "18.3",
            userAgent = iosSafariUa("18_3", "18.3"),
            platform = "iPhone",
            cores = 6,
            memory = 8,
            maxTouchPoints = 5,
            architecture = "arm",
            screen = ScreenSpec(402, 874, 3.0),
            webgl = WebGlSpec("Apple Inc.", "Apple GPU")
        ),
        ProfilePreset(
            label = "iPhone 16 Pro",
            manufacturer = "Apple",
            model = "iPhone17,1",
            deviceCategory = DeviceCategory.MOBILE,
            osFamily = OsFamily.IOS,
            osVersion = "18.3",
            browserFamily = BrowserFamily.CHROME,
            browserMajor = "133",
            browserFull = CHROME_133_FULL,
            userAgent = iosChromeUa("18_3", CHROME_133_FULL),
            platform = "iPhone",
            cores = 6,
            memory = 8,
            maxTouchPoints = 5,
            architecture = "arm",
            screen = ScreenSpec(402, 874, 3.0),
            webgl = WebGlSpec("Apple Inc.", "Apple GPU")
        ),
        ProfilePreset(
            label = "iPhone 14",
            manufacturer = "Apple",
            model = "iPhone14,7",
            deviceCategory = DeviceCategory.MOBILE,
            osFamily = OsFamily.IOS,
            osVersion = "17.6",
            browserFamily = BrowserFamily.SAFARI,
            browserMajor = "17",
            browserFull = "17.6",
            userAgent = iosSafariUa("17_6", "17.6"),
            platform = "iPhone",
            cores = 6,
            memory = 6,
            maxTouchPoints = 5,
            architecture = "arm",
            screen = ScreenSpec(390, 844, 3.0),
            webgl = WebGlSpec("Apple Inc.", "Apple GPU")
        ),
        ProfilePreset(
            label = "iPhone 14",
            manufacturer = "Apple",
            model = "iPhone14,7",
            deviceCategory = DeviceCategory.MOBILE,
            osFamily = OsFamily.IOS,
            osVersion = "17.6",
            browserFamily = BrowserFamily.CHROME,
            browserMajor = "133",
            browserFull = CHROME_133_FULL,
            userAgent = iosChromeUa("17_6", CHROME_133_FULL),
            platform = "iPhone",
            cores = 6,
            memory = 6,
            maxTouchPoints = 5,
            architecture = "arm",
            screen = ScreenSpec(390, 844, 3.0),
            webgl = WebGlSpec("Apple Inc.", "Apple GPU")
        ),
        ProfilePreset(
            label = "iPad Pro 12.9",
            manufacturer = "Apple",
            model = "iPad14,5",
            deviceCategory = DeviceCategory.MOBILE,
            osFamily = OsFamily.IPADOS,
            osVersion = "18.2",
            browserFamily = BrowserFamily.SAFARI,
            browserMajor = "18",
            browserFull = "18.2",
            userAgent = ipadSafariUa("18_2", "18.2"),
            platform = "iPad",
            cores = 8,
            memory = 8,
            maxTouchPoints = 5,
            architecture = "arm",
            screen = ScreenSpec(1024, 1366, 2.0),
            webgl = WebGlSpec("Apple Inc.", "Apple GPU")
        ),
        ProfilePreset(
            label = "iPad Pro 12.9",
            manufacturer = "Apple",
            model = "iPad14,5",
            deviceCategory = DeviceCategory.MOBILE,
            osFamily = OsFamily.IPADOS,
            osVersion = "18.2",
            browserFamily = BrowserFamily.CHROME,
            browserMajor = "133",
            browserFull = CHROME_133_FULL,
            userAgent = ipadChromeUa("18_2", CHROME_133_FULL),
            platform = "iPad",
            cores = 8,
            memory = 8,
            maxTouchPoints = 5,
            architecture = "arm",
            screen = ScreenSpec(1024, 1366, 2.0),
            webgl = WebGlSpec("Apple Inc.", "Apple GPU")
        ),

        // ==================== WINDOWS 10 / 11 DESKTOP (10 presets) ====================
        ProfilePreset(
            label = "Windows 11 • RTX 3060",
            manufacturer = "PC",
            model = "Desktop Win11",
            deviceCategory = DeviceCategory.DESKTOP,
            osFamily = OsFamily.WINDOWS,
            osVersion = "11",
            browserFamily = BrowserFamily.CHROME,
            browserMajor = "133",
            browserFull = CHROME_133_FULL,
            userAgent = winChromeUa(CHROME_133_FULL),
            platform = "Win32",
            cores = 12,
            memory = 16,
            maxTouchPoints = 0,
            architecture = "x86",
            screen = ScreenSpec(1920, 1080, 1.0),
            webgl = WebGlSpec(
                "Google Inc. (NVIDIA)",
                "ANGLE (NVIDIA, NVIDIA GeForce RTX 3060 Direct3D11 vs_5_0 ps_5_0, D3D11)"
            )
        ),
        ProfilePreset(
            label = "Windows 11 • RTX 4070",
            manufacturer = "PC",
            model = "Desktop Win11 QHD",
            deviceCategory = DeviceCategory.DESKTOP,
            osFamily = OsFamily.WINDOWS,
            osVersion = "11",
            browserFamily = BrowserFamily.CHROME,
            browserMajor = "133",
            browserFull = CHROME_133_FULL,
            userAgent = winChromeUa(CHROME_133_FULL),
            platform = "Win32",
            cores = 16,
            memory = 32,
            maxTouchPoints = 0,
            architecture = "x86",
            screen = ScreenSpec(2560, 1440, 1.0),
            webgl = WebGlSpec(
                "Google Inc. (NVIDIA)",
                "ANGLE (NVIDIA, NVIDIA GeForce RTX 4070 Direct3D11 vs_5_0 ps_5_0, D3D11)"
            )
        ),
        ProfilePreset(
            label = "Windows 11 • Intel Iris Xe",
            manufacturer = "Lenovo",
            model = "ThinkPad X1 Carbon",
            deviceCategory = DeviceCategory.DESKTOP,
            osFamily = OsFamily.WINDOWS,
            osVersion = "11",
            browserFamily = BrowserFamily.CHROME,
            browserMajor = "133",
            browserFull = CHROME_133_FULL,
            userAgent = winChromeUa(CHROME_133_FULL),
            platform = "Win32",
            cores = 12,
            memory = 16,
            maxTouchPoints = 0,
            architecture = "x86",
            screen = ScreenSpec(1920, 1080, 1.0),
            webgl = WebGlSpec(
                "Google Inc. (Intel)",
                "ANGLE (Intel, Intel(R) Iris(R) Xe Graphics Direct3D11 vs_5_0 ps_5_0, D3D11)"
            )
        ),
        ProfilePreset(
            label = "Windows 11 • RTX 3060",
            manufacturer = "PC",
            model = "Desktop Win11",
            deviceCategory = DeviceCategory.DESKTOP,
            osFamily = OsFamily.WINDOWS,
            osVersion = "11",
            browserFamily = BrowserFamily.EDGE,
            browserMajor = "133",
            browserFull = EDGE_133_FULL,
            userAgent = winEdgeUa(),
            platform = "Win32",
            cores = 12,
            memory = 16,
            maxTouchPoints = 0,
            architecture = "x86",
            screen = ScreenSpec(1920, 1080, 1.0),
            webgl = WebGlSpec(
                "Google Inc. (NVIDIA)",
                "ANGLE (NVIDIA, NVIDIA GeForce RTX 3060 Direct3D11 vs_5_0 ps_5_0, D3D11)"
            )
        ),
        ProfilePreset(
            label = "Windows 11 • Radeon RX 6700 XT",
            manufacturer = "PC",
            model = "Desktop Win11 AMD",
            deviceCategory = DeviceCategory.DESKTOP,
            osFamily = OsFamily.WINDOWS,
            osVersion = "11",
            browserFamily = BrowserFamily.EDGE,
            browserMajor = "133",
            browserFull = EDGE_133_FULL,
            userAgent = winEdgeUa(),
            platform = "Win32",
            cores = 16,
            memory = 32,
            maxTouchPoints = 0,
            architecture = "x86",
            screen = ScreenSpec(2560, 1440, 1.0),
            webgl = WebGlSpec(
                "Google Inc. (AMD)",
                "ANGLE (AMD, AMD Radeon RX 6700 XT Direct3D11 vs_5_0 ps_5_0, D3D11)"
            )
        ),
        ProfilePreset(
            label = "Windows 10 • Intel Iris Xe",
            manufacturer = "HP",
            model = "HP ProBook 450",
            deviceCategory = DeviceCategory.DESKTOP,
            osFamily = OsFamily.WINDOWS,
            osVersion = "10",
            browserFamily = BrowserFamily.EDGE,
            browserMajor = "133",
            browserFull = EDGE_133_FULL,
            userAgent = winEdgeUa(),
            platform = "Win32",
            cores = 8,
            memory = 8,
            maxTouchPoints = 0,
            architecture = "x86",
            screen = ScreenSpec(1366, 768, 1.0),
            webgl = WebGlSpec(
                "Google Inc. (Intel)",
                "ANGLE (Intel, Intel(R) Iris(R) Xe Graphics Direct3D11 vs_5_0 ps_5_0, D3D11)"
            )
        ),
        ProfilePreset(
            label = "Windows 11 • RTX 4060",
            manufacturer = "PC",
            model = "Desktop Win11",
            deviceCategory = DeviceCategory.DESKTOP,
            osFamily = OsFamily.WINDOWS,
            osVersion = "11",
            browserFamily = BrowserFamily.FIREFOX,
            browserMajor = "135",
            browserFull = FIREFOX_135_FULL,
            userAgent = winFirefoxUa(),
            platform = "Win32",
            cores = 12,
            memory = 16,
            maxTouchPoints = 0,
            architecture = "x86",
            screen = ScreenSpec(1920, 1080, 1.0),
            webgl = WebGlSpec(
                "Mozilla",
                "ANGLE (NVIDIA, NVIDIA GeForce RTX 4060 Direct3D11 vs_5_0 ps_5_0)"
            )
        ),
        ProfilePreset(
            label = "Windows 11 • Radeon RX 7800 XT",
            manufacturer = "PC",
            model = "Desktop Win11 QHD",
            deviceCategory = DeviceCategory.DESKTOP,
            osFamily = OsFamily.WINDOWS,
            osVersion = "11",
            browserFamily = BrowserFamily.FIREFOX,
            browserMajor = "135",
            browserFull = FIREFOX_135_FULL,
            userAgent = winFirefoxUa(),
            platform = "Win32",
            cores = 16,
            memory = 32,
            maxTouchPoints = 0,
            architecture = "x86",
            screen = ScreenSpec(2560, 1440, 1.0),
            webgl = WebGlSpec(
                "Mozilla",
                "ANGLE (AMD, AMD Radeon RX 7800 XT Direct3D11 vs_5_0 ps_5_0)"
            )
        ),
        ProfilePreset(
            label = "Windows 10 • Radeon RX 6600",
            manufacturer = "PC",
            model = "Desktop Win10",
            deviceCategory = DeviceCategory.DESKTOP,
            osFamily = OsFamily.WINDOWS,
            osVersion = "10",
            browserFamily = BrowserFamily.CHROME,
            browserMajor = "133",
            browserFull = CHROME_133_FULL,
            userAgent = winChromeUa(CHROME_133_FULL),
            platform = "Win32",
            cores = 8,
            memory = 16,
            maxTouchPoints = 0,
            architecture = "x86",
            screen = ScreenSpec(1920, 1080, 1.0),
            webgl = WebGlSpec(
                "Google Inc. (AMD)",
                "ANGLE (AMD, AMD Radeon RX 6600 Direct3D11 vs_5_0 ps_5_0, D3D11)"
            )
        ),
        ProfilePreset(
            label = "Windows 10 • Intel UHD 620",
            manufacturer = "Dell",
            model = "Dell Latitude 5400",
            deviceCategory = DeviceCategory.DESKTOP,
            osFamily = OsFamily.WINDOWS,
            osVersion = "10",
            browserFamily = BrowserFamily.FIREFOX,
            browserMajor = "135",
            browserFull = FIREFOX_135_FULL,
            userAgent = winFirefoxUa(),
            platform = "Win32",
            cores = 8,
            memory = 8,
            maxTouchPoints = 0,
            architecture = "x86",
            screen = ScreenSpec(1366, 768, 1.0),
            webgl = WebGlSpec(
                "Mozilla",
                "ANGLE (Intel, Intel(R) UHD Graphics 620 Direct3D11 vs_5_0 ps_5_0)"
            )
        ),

        // ==================== macOS SONOMA / SEQUOIA DESKTOP (6 presets) ====================
        ProfilePreset(
            label = "MacBook Air M2 • Sequoia",
            manufacturer = "Apple",
            model = "Mac14,2",
            deviceCategory = DeviceCategory.DESKTOP,
            osFamily = OsFamily.MACOS,
            osVersion = "15.2",
            browserFamily = BrowserFamily.SAFARI,
            browserMajor = "18",
            browserFull = "18.2",
            userAgent = macSafariUa("10_15_7", "18.2"),
            platform = "MacIntel",
            cores = 8,
            memory = 16,
            maxTouchPoints = 0,
            architecture = "arm",
            screen = ScreenSpec(1440, 900, 2.0),
            webgl = WebGlSpec("Apple Inc.", "Apple GPU")
        ),
        ProfilePreset(
            label = "MacBook Air M2 • Sequoia",
            manufacturer = "Apple",
            model = "Mac14,2",
            deviceCategory = DeviceCategory.DESKTOP,
            osFamily = OsFamily.MACOS,
            osVersion = "15.2",
            browserFamily = BrowserFamily.CHROME,
            browserMajor = "133",
            browserFull = CHROME_133_FULL,
            userAgent = macChromeUa(CHROME_133_FULL),
            platform = "MacIntel",
            cores = 8,
            memory = 16,
            maxTouchPoints = 0,
            architecture = "arm",
            screen = ScreenSpec(1440, 900, 2.0),
            webgl = WebGlSpec("Google Inc. (Apple)", "ANGLE (Apple, Apple M2, OpenGL 4.1)")
        ),
        ProfilePreset(
            label = "MacBook Pro M3 • Sequoia",
            manufacturer = "Apple",
            model = "Mac15,6",
            deviceCategory = DeviceCategory.DESKTOP,
            osFamily = OsFamily.MACOS,
            osVersion = "15.3",
            browserFamily = BrowserFamily.SAFARI,
            browserMajor = "18",
            browserFull = "18.3",
            userAgent = macSafariUa("10_15_7", "18.3"),
            platform = "MacIntel",
            cores = 12,
            memory = 18,
            maxTouchPoints = 0,
            architecture = "arm",
            screen = ScreenSpec(1728, 1117, 2.0),
            webgl = WebGlSpec("Apple Inc.", "Apple GPU")
        ),
        ProfilePreset(
            label = "MacBook Pro M3 • Sequoia",
            manufacturer = "Apple",
            model = "Mac15,6",
            deviceCategory = DeviceCategory.DESKTOP,
            osFamily = OsFamily.MACOS,
            osVersion = "15.3",
            browserFamily = BrowserFamily.CHROME,
            browserMajor = "133",
            browserFull = CHROME_133_FULL,
            userAgent = macChromeUa(CHROME_133_FULL),
            platform = "MacIntel",
            cores = 12,
            memory = 18,
            maxTouchPoints = 0,
            architecture = "arm",
            screen = ScreenSpec(1728, 1117, 2.0),
            webgl = WebGlSpec("Google Inc. (Apple)", "ANGLE (Apple, Apple M3, OpenGL 4.1)")
        ),
        ProfilePreset(
            label = "MacBook Air M2 • Sonoma",
            manufacturer = "Apple",
            model = "Mac14,2",
            deviceCategory = DeviceCategory.DESKTOP,
            osFamily = OsFamily.MACOS,
            osVersion = "14.7",
            browserFamily = BrowserFamily.CHROME,
            browserMajor = "133",
            browserFull = CHROME_133_FULL,
            userAgent = macChromeUa(CHROME_133_FULL),
            platform = "MacIntel",
            cores = 8,
            memory = 8,
            maxTouchPoints = 0,
            architecture = "arm",
            screen = ScreenSpec(1440, 900, 2.0),
            webgl = WebGlSpec("Google Inc. (Apple)", "ANGLE (Apple, Apple M2, OpenGL 4.1)")
        ),
        ProfilePreset(
            label = "MacBook Pro M3 • Sonoma",
            manufacturer = "Apple",
            model = "Mac15,6",
            deviceCategory = DeviceCategory.DESKTOP,
            osFamily = OsFamily.MACOS,
            osVersion = "14.7",
            browserFamily = BrowserFamily.FIREFOX,
            browserMajor = "135",
            browserFull = FIREFOX_135_FULL,
            userAgent = macFirefoxUa(),
            platform = "MacIntel",
            cores = 12,
            memory = 18,
            maxTouchPoints = 0,
            architecture = "arm",
            screen = ScreenSpec(1728, 1117, 2.0),
            webgl = WebGlSpec("Apple", "Apple M3")
        ),

        // ==================== LINUX DESKTOP (1 preset) ====================
        ProfilePreset(
            label = "Ubuntu Desktop • RTX 3060",
            manufacturer = "Linux",
            model = "x86_64 Workstation",
            deviceCategory = DeviceCategory.DESKTOP,
            osFamily = OsFamily.LINUX,
            osVersion = "6.8",
            browserFamily = BrowserFamily.CHROME,
            browserMajor = "133",
            browserFull = CHROME_133_FULL,
            userAgent = linuxChromeUa(CHROME_133_FULL),
            platform = "Linux x86_64",
            cores = 12,
            memory = 16,
            maxTouchPoints = 0,
            architecture = "x86",
            screen = ScreenSpec(1920, 1080, 1.0),
            webgl = WebGlSpec(
                "Google Inc. (NVIDIA)",
                "ANGLE (NVIDIA, NVIDIA GeForce RTX 3060/PCIe/SSE2, OpenGL 4.5.0)"
            )
        )
    )

    val presetCount: Int
        get() = profilePresets.size

    fun generate(
        countryCode: String? = null,
        existingId: String? = null,
        deviceCategoryFilter: DeviceCategoryFilter = DeviceCategoryFilter.ALL,
        browserFilter: BrowserFilter = BrowserFilter.ANY
    ): DeviceProfile {
        val country = if (countryCode.isNullOrBlank()) {
            countries[random.nextInt(countries.size)]
        } else {
            countries.firstOrNull { it.code.equals(countryCode, ignoreCase = true) }
                ?: countries[random.nextInt(countries.size)]
        }

        val preset = pickPreset(deviceCategoryFilter, browserFilter)
        return buildProfileFromPreset(
            preset = preset,
            locale = LocaleSpec(
                countryCode = country.code,
                countryName = country.nameRu,
                flag = country.flag,
                language = country.language,
                languages = country.languages,
                timezone = country.timezone,
                timezoneOffset = country.timezoneOffset
            ),
            existingId = existingId
        )
    }

    /**
     * Synchronizes an existing profile (or creates one) using live IP/VPN geolocation from ipwho.is,
     * applying the real timezone, regional locale/flag, and matching device category/browser.
     */
    fun generateForGeo(
        geo: IpGeoResult,
        existing: DeviceProfile?,
        deviceCategoryFilter: DeviceCategoryFilter = DeviceCategoryFilter.ALL,
        browserFilter: BrowserFilter = BrowserFilter.ANY
    ): DeviceProfile {
        val localeSpec = buildLocaleFromGeo(geo)
        val effectiveCategory = when {
            deviceCategoryFilter != DeviceCategoryFilter.ALL -> deviceCategoryFilter
            existing?.isDesktop == true -> DeviceCategoryFilter.DESKTOP
            existing != null -> DeviceCategoryFilter.MOBILE
            else -> DeviceCategoryFilter.ALL
        }
        val preset = pickPreset(effectiveCategory, browserFilter)

        return buildProfileFromPreset(
            preset = preset,
            locale = localeSpec,
            existingId = existing?.id
        ).copy(
            noise = existing?.noise ?: generateNoise(),
            layers = existing?.layers ?: MaskingLayers(),
            proxyAddress = existing?.proxyAddress ?: "",
            detectedIp = geo.ip,
            detectedCountryLabel = "${localeSpec.flag} ${localeSpec.countryName} (${localeSpec.countryCode})"
        )
    }

    private fun buildProfileFromPreset(
        preset: ProfilePreset,
        locale: LocaleSpec,
        existingId: String?
    ): DeviceProfile {
        return DeviceProfile(
            id = existingId ?: UUID.randomUUID().toString(),
            label = preset.label,
            manufacturer = preset.manufacturer,
            model = preset.model,
            androidVersion = preset.osVersion,
            chromeMajor = preset.browserMajor,
            chromeFull = preset.browserFull,
            userAgent = preset.userAgent,
            platform = preset.platform,
            cores = preset.cores,
            memory = preset.memory,
            screen = preset.screen,
            locale = locale,
            webgl = preset.webgl,
            noise = generateNoise(),
            layers = MaskingLayers(),
            deviceCategory = preset.deviceCategory,
            osFamily = preset.osFamily,
            osVersion = preset.osVersion,
            browserFamily = preset.browserFamily,
            browserMajor = preset.browserMajor,
            browserFull = preset.browserFull,
            maxTouchPoints = preset.maxTouchPoints,
            architecture = preset.architecture,
            createdAtMillis = System.currentTimeMillis()
        )
    }

    private fun pickPreset(
        categoryFilter: DeviceCategoryFilter,
        browserFilter: BrowserFilter
    ): ProfilePreset {
        val byCategory = when (categoryFilter) {
            DeviceCategoryFilter.ALL -> profilePresets
            DeviceCategoryFilter.MOBILE -> profilePresets.filter { it.deviceCategory == DeviceCategory.MOBILE }
            DeviceCategoryFilter.DESKTOP -> profilePresets.filter { it.deviceCategory == DeviceCategory.DESKTOP }
        }
        val exact = byCategory.filter { browserFilter.matches(it.browserFamily) }
        val pool = when {
            exact.isNotEmpty() -> exact
            byCategory.isNotEmpty() -> byCategory
            else -> profilePresets
        }
        return pool[random.nextInt(pool.size)]
    }

    private fun buildLocaleFromGeo(geo: IpGeoResult): LocaleSpec {
        val code = geo.countryCode.uppercase()
        val preset = countries.firstOrNull { it.code.equals(code, ignoreCase = true) }
        if (preset != null) {
            return LocaleSpec(
                countryCode = preset.code,
                countryName = preset.nameRu,
                flag = preset.flag,
                language = preset.language,
                languages = preset.languages,
                timezone = geo.timezoneId.ifBlank { preset.timezone },
                timezoneOffset = geo.jsTimezoneOffsetMinutes
            )
        }

        val flag = countryCodeToFlagEmoji(code)
        val localizedRuName = runCatching {
            java.util.Locale("", code).getDisplayCountry(java.util.Locale("ru"))
        }.getOrNull()?.takeIf { it.isNotBlank() && !it.equals(code, ignoreCase = true) }
            ?: geo.countryNameEn

        val (lang, langs) = extendedCountryLocales[code] ?: ("en-$code" to listOf("en-$code", "en-US", "en"))

        return LocaleSpec(
            countryCode = code,
            countryName = localizedRuName,
            flag = flag,
            language = lang,
            languages = langs,
            timezone = geo.timezoneId.ifBlank { "UTC" },
            timezoneOffset = geo.jsTimezoneOffsetMinutes
        )
    }

    private fun countryCodeToFlagEmoji(code: String): String {
        val upper = code.uppercase()
        if (upper.length != 2 || upper.any { it !in 'A'..'Z' }) return "\uD83C\uDF10"
        val first = Character.toChars(0x1F1E6 + (upper[0] - 'A'))
        val second = Character.toChars(0x1F1E6 + (upper[1] - 'A'))
        return String(first) + String(second)
    }

    private val extendedCountryLocales: Map<String, Pair<String, List<String>>> = mapOf(
        "CH" to ("de-CH" to listOf("de-CH", "de", "fr-CH", "en")),
        "AT" to ("de-AT" to listOf("de-AT", "de", "en")),
        "BE" to ("nl-BE" to listOf("nl-BE", "fr-BE", "en")),
        "ES" to ("es-ES" to listOf("es-ES", "es", "en")),
        "IT" to ("it-IT" to listOf("it-IT", "it", "en")),
        "PT" to ("pt-PT" to listOf("pt-PT", "pt", "en")),
        "SE" to ("sv-SE" to listOf("sv-SE", "sv", "en")),
        "FI" to ("fi-FI" to listOf("fi-FI", "fi", "en")),
        "NO" to ("nb-NO" to listOf("nb-NO", "no", "en")),
        "DK" to ("da-DK" to listOf("da-DK", "da", "en")),
        "CZ" to ("cs-CZ" to listOf("cs-CZ", "cs", "en")),
        "TR" to ("tr-TR" to listOf("tr-TR", "tr", "en")),
        "RU" to ("ru-RU" to listOf("ru-RU", "ru", "en")),
        "UA" to ("uk-UA" to listOf("uk-UA", "uk", "en")),
        "KZ" to ("kk-KZ" to listOf("kk-KZ", "ru-KZ", "en")),
        "AU" to ("en-AU" to listOf("en-AU", "en")),
        "KR" to ("ko-KR" to listOf("ko-KR", "ko", "en")),
        "IN" to ("en-IN" to listOf("en-IN", "hi-IN", "en")),
        "MX" to ("es-MX" to listOf("es-MX", "es", "en")),
        "AR" to ("es-AR" to listOf("es-AR", "es", "en")),
        "AE" to ("ar-AE" to listOf("ar-AE", "en-AE", "en")),
        "IL" to ("he-IL" to listOf("he-IL", "en-IL", "en")),
        "HK" to ("zh-HK" to listOf("zh-HK", "en-HK", "en")),
        "TW" to ("zh-TW" to listOf("zh-TW", "zh", "en"))
    )

    fun generateNoise(): NoiseSpec {
        // Subtle canvas alpha noise between 0.003 and 0.015
        val rawCanvas = 0.003 + random.nextDouble() * 0.012
        val canvas = (rawCanvas * 10000.0).roundToInt() / 10000.0

        // Sub-pixel ClientRects shift between 0.0001 and 0.0012
        val rawRects = 0.0001 + random.nextDouble() * 0.0011
        val rects = (rawRects * 100000.0).roundToInt() / 100000.0

        return NoiseSpec(canvas = canvas, rects = rects)
    }
}

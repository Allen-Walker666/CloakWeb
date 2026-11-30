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

private data class DeviceTemplate(
    val label: String,
    val manufacturer: String,
    val model: String,
    val androidVersion: String,
    val cores: Int,
    val memory: Int,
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

    private val chromeVersions = listOf(
        "131" to "131.0.6778.200",
        "132" to "132.0.6834.163",
        "133" to "133.0.6943.137",
        "134" to "134.0.6998.135"
    )

    private val deviceTemplates = listOf(
        DeviceTemplate(
            label = "Galaxy S24 Ultra",
            manufacturer = "Samsung",
            model = "SM-S928B",
            androidVersion = "14",
            cores = 8,
            memory = 12,
            screen = ScreenSpec(width = 412, height = 915, dpr = 3.5),
            webgl = WebGlSpec(
                vendor = "Qualcomm",
                renderer = "Adreno (TM) 750"
            )
        ),
        DeviceTemplate(
            label = "Pixel 9 Pro",
            manufacturer = "Google",
            model = "Pixel 9 Pro",
            androidVersion = "15",
            cores = 8,
            memory = 16,
            screen = ScreenSpec(width = 427, height = 952, dpr = 3.0),
            webgl = WebGlSpec(
                vendor = "ARM",
                renderer = "Mali-G715"
            )
        ),
        DeviceTemplate(
            label = "Pixel 8a",
            manufacturer = "Google",
            model = "Pixel 8a",
            androidVersion = "14",
            cores = 9,
            memory = 8,
            screen = ScreenSpec(width = 412, height = 915, dpr = 2.625),
            webgl = WebGlSpec(
                vendor = "ARM",
                renderer = "Mali-G715"
            )
        ),
        DeviceTemplate(
            label = "OnePlus 12",
            manufacturer = "OnePlus",
            model = "CPH2581",
            androidVersion = "14",
            cores = 8,
            memory = 12,
            screen = ScreenSpec(width = 412, height = 919, dpr = 3.5),
            webgl = WebGlSpec(
                vendor = "Qualcomm",
                renderer = "Adreno (TM) 750"
            )
        ),
        DeviceTemplate(
            label = "Xiaomi 14",
            manufacturer = "Xiaomi",
            model = "23127PN0CG",
            androidVersion = "14",
            cores = 8,
            memory = 12,
            screen = ScreenSpec(width = 393, height = 873, dpr = 3.0),
            webgl = WebGlSpec(
                vendor = "Qualcomm",
                renderer = "Adreno (TM) 750"
            )
        ),
        DeviceTemplate(
            label = "Galaxy A55 5G",
            manufacturer = "Samsung",
            model = "SM-A556B",
            androidVersion = "14",
            cores = 8,
            memory = 8,
            screen = ScreenSpec(width = 384, height = 854, dpr = 2.8125),
            webgl = WebGlSpec(
                vendor = "Samsung Electronics Co., Ltd.",
                renderer = "ANGLE (Samsung Xclipse 530)"
            )
        ),
        DeviceTemplate(
            label = "Nothing Phone (2)",
            manufacturer = "Nothing",
            model = "A065",
            androidVersion = "14",
            cores = 8,
            memory = 12,
            screen = ScreenSpec(width = 412, height = 919, dpr = 2.625),
            webgl = WebGlSpec(
                vendor = "Qualcomm",
                renderer = "Adreno (TM) 730"
            )
        ),
        DeviceTemplate(
            label = "Sony Xperia 1 VI",
            manufacturer = "Sony",
            model = "XQ-EC54",
            androidVersion = "14",
            cores = 8,
            memory = 12,
            screen = ScreenSpec(width = 390, height = 844, dpr = 2.75),
            webgl = WebGlSpec(
                vendor = "Qualcomm",
                renderer = "Adreno (TM) 750"
            )
        ),
        DeviceTemplate(
            label = "Motorola Edge 50 Pro",
            manufacturer = "Motorola",
            model = "XT2403-2",
            androidVersion = "14",
            cores = 8,
            memory = 12,
            screen = ScreenSpec(width = 412, height = 915, dpr = 3.0),
            webgl = WebGlSpec(
                vendor = "Qualcomm",
                renderer = "Adreno (TM) 720"
            )
        ),
        DeviceTemplate(
            label = "POCO F6 Pro",
            manufacturer = "Xiaomi",
            model = "23113RKC6G",
            androidVersion = "14",
            cores = 8,
            memory = 12,
            screen = ScreenSpec(width = 412, height = 915, dpr = 3.5),
            webgl = WebGlSpec(
                vendor = "Qualcomm",
                renderer = "Adreno (TM) 740"
            )
        )
    )

    fun generate(countryCode: String? = null, existingId: String? = null): DeviceProfile {
        val country = if (countryCode.isNullOrBlank()) {
            countries[random.nextInt(countries.size)]
        } else {
            countries.firstOrNull { it.code.equals(countryCode, ignoreCase = true) }
                ?: countries[random.nextInt(countries.size)]
        }

        val device = pickDeviceForRegion(country.code)
        val (chromeMajor, chromeFull) = chromeVersions[random.nextInt(chromeVersions.size)]

        val userAgent =
            "Mozilla/5.0 (Linux; Android ${device.androidVersion}; ${device.model}) " +
                "AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/$chromeFull Mobile Safari/537.36"

        return DeviceProfile(
            id = existingId ?: UUID.randomUUID().toString(),
            label = device.label,
            manufacturer = device.manufacturer,
            model = device.model,
            androidVersion = device.androidVersion,
            chromeMajor = chromeMajor,
            chromeFull = chromeFull,
            userAgent = userAgent,
            platform = "Linux armv81",
            cores = device.cores,
            memory = device.memory,
            screen = device.screen,
            locale = LocaleSpec(
                countryCode = country.code,
                countryName = country.nameRu,
                flag = country.flag,
                language = country.language,
                languages = country.languages,
                timezone = country.timezone,
                timezoneOffset = country.timezoneOffset
            ),
            webgl = device.webgl,
            noise = generateNoise(),
            layers = MaskingLayers(),
            createdAtMillis = System.currentTimeMillis()
        )
    }

    /**
     * Synchronizes an existing profile (or creates one) using live IP/VPN geolocation from ipwho.is,
     * applying the real timezone, regional locale/flag, and a region-appropriate Android device model.
     */
    fun generateForGeo(geo: IpGeoResult, existing: DeviceProfile?): DeviceProfile {
        val code = geo.countryCode.uppercase()
        val localeSpec = buildLocaleFromGeo(geo)
        val device = pickDeviceForRegion(code)
        val (chromeMajor, chromeFull) = chromeVersions[random.nextInt(chromeVersions.size)]

        val userAgent =
            "Mozilla/5.0 (Linux; Android ${device.androidVersion}; ${device.model}) " +
                "AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/$chromeFull Mobile Safari/537.36"

        return DeviceProfile(
            id = existing?.id ?: UUID.randomUUID().toString(),
            label = device.label,
            manufacturer = device.manufacturer,
            model = device.model,
            androidVersion = device.androidVersion,
            chromeMajor = chromeMajor,
            chromeFull = chromeFull,
            userAgent = userAgent,
            platform = "Linux armv81",
            cores = device.cores,
            memory = device.memory,
            screen = device.screen,
            locale = localeSpec,
            webgl = device.webgl,
            noise = existing?.noise ?: generateNoise(),
            layers = existing?.layers ?: MaskingLayers(),
            proxyAddress = existing?.proxyAddress ?: "",
            detectedIp = geo.ip,
            detectedCountryLabel = "${localeSpec.flag} ${localeSpec.countryName} (${localeSpec.countryCode})",
            createdAtMillis = System.currentTimeMillis()
        )
    }

    private fun pickDeviceForRegion(countryCode: String): DeviceTemplate {
        val preferredLabels: Set<String> = when (countryCode.uppercase()) {
            "US", "CA", "GB", "AU" -> setOf(
                "Pixel 9 Pro", "Pixel 8a", "Galaxy S24 Ultra", "OnePlus 12", "Motorola Edge 50 Pro"
            )
            "JP" -> setOf(
                "Sony Xperia 1 VI", "Pixel 9 Pro", "Pixel 8a", "Galaxy S24 Ultra"
            )
            "DE", "FR", "NL", "PL", "CH", "AT", "BE", "SE", "FI", "NO", "ES", "IT", "CZ" -> setOf(
                "Galaxy S24 Ultra", "Galaxy A55 5G", "Xiaomi 14", "Nothing Phone (2)", "Pixel 9 Pro", "POCO F6 Pro"
            )
            else -> setOf(
                "Galaxy S24 Ultra", "Galaxy A55 5G", "Xiaomi 14", "POCO F6 Pro", "OnePlus 12", "Motorola Edge 50 Pro"
            )
        }
        val pool = deviceTemplates.filter { it.label in preferredLabels }.ifEmpty { deviceTemplates }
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

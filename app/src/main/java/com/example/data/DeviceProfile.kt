package com.example.data

import org.json.JSONArray
import org.json.JSONObject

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
)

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
    val proxyAddress: String = "",
    val detectedIp: String = "",
    val detectedCountryLabel: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    fun toMaskingJson(): JSONObject {
        return JSONObject().apply {
            put("userAgent", userAgent)
            put("platform", platform)
            put("cores", cores)
            put("memory", memory)
            put("chromeMajor", chromeMajor)
            put("chromeFull", chromeFull)
            put("model", model)
            put("androidVersion", androidVersion)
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
                DeviceProfile(
                    id = json.getString("id"),
                    label = json.getString("label"),
                    manufacturer = json.optString("manufacturer", "Android"),
                    model = json.getString("model"),
                    androidVersion = json.getString("androidVersion"),
                    chromeMajor = json.getString("chromeMajor"),
                    chromeFull = json.getString("chromeFull"),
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
                    proxyAddress = json.optString("proxyAddress", ""),
                    detectedIp = json.optString("detectedIp", ""),
                    detectedCountryLabel = json.optString("detectedCountryLabel", ""),
                    createdAtMillis = json.optLong("createdAtMillis", System.currentTimeMillis())
                )
            }.getOrNull()
        }
    }
}

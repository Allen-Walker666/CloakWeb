package com.example

import com.example.data.AndroidProfileGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun generateProfileForGermanyMatchesLocaleAndConsistency() {
        val profile = AndroidProfileGenerator.generate("DE")
        assertEquals("DE", profile.locale.countryCode)
        assertEquals("de-DE", profile.locale.language)
        assertEquals("Europe/Berlin", profile.locale.timezone)
        assertEquals(-60, profile.locale.timezoneOffset)
        assertEquals(8, profile.layers.activeCount)
        assertTrue(profile.layers.webRtcProtection)
        assertTrue(profile.userAgent.isNotBlank())
        assertTrue(profile.noise.canvas in 0.003..0.015)
        assertTrue(profile.noise.rects in 0.0001..0.0012)
    }

    @Test
    fun generateRandomProfileCreatesValidDevice() {
        val profile = AndroidProfileGenerator.generate(null)
        assertTrue(profile.id.isNotBlank())
        assertTrue(profile.screen.width >= 360)
        assertTrue(profile.screen.height >= 700)
        assertTrue(profile.screen.dpr >= 1.0)
        assertTrue(profile.webgl.vendor.isNotBlank())
        assertTrue(profile.webgl.renderer.isNotBlank())
        assertTrue(profile.locale.languages.isNotEmpty())
    }

    @Test
    fun appUpdateManagerParsesBuildNumbersCorrectly() {
        assertEquals(35, com.example.data.AppUpdateManager.parseBuildCode("v1.35"))
        assertEquals(42, com.example.data.AppUpdateManager.parseBuildCode("1.42"))
        assertEquals(1, com.example.data.AppUpdateManager.parseBuildCode("v1.1"))
        assertEquals(105, com.example.data.AppUpdateManager.parseBuildCode("v1.105-release"))
    }

    @Test
    fun appUpdateManagerCleansMarkdownChangelog() {
        val raw = """
            **CloakWeb** — нативный антидетект-браузер
            
            ### Список изменений в v1.32:
            - Улучшение загрузки
            * Исправление ошибок
        """.trimIndent()

        val cleaned = com.example.data.AppUpdateManager.cleanMarkdownChangelog(raw)
        assertTrue(cleaned.contains("CloakWeb — нативный антидетект-браузер"))
        assertTrue(!cleaned.contains("**"))
        assertTrue(!cleaned.contains("###"))
        assertTrue(cleaned.contains("Список изменений в v1.32:"))
        assertTrue(cleaned.contains("• Улучшение загрузки"))
        assertTrue(cleaned.contains("• Исправление ошибок"))
    }

    @Test
    fun appUpdateManagerParsesBuildNumbersEdgeCases() {
        assertEquals(35, com.example.data.AppUpdateManager.parseBuildCode("CloakWeb-v1.35.apk"))
        assertEquals(99, com.example.data.AppUpdateManager.parseBuildCode("v1.99"))
        assertEquals(null, com.example.data.AppUpdateManager.parseBuildCode(""))
    }
}

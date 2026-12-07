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

    @Test
    fun appUpdateManagerValidatesApkHeaderAndSize() {
        val tempValid = java.io.File.createTempFile("test_valid_apk", ".apk")
        tempValid.deleteOnExit()
        tempValid.outputStream().use { out ->
            out.write(0x50) // 'P'
            out.write(0x4B) // 'K'
            // write bytes so total length > 1_048_576L
            val padding = ByteArray(1024)
            repeat(1025) { out.write(padding) }
        }

        assertTrue(com.example.data.AppUpdateManager.validateApkHeader(tempValid))
        assertTrue(com.example.data.AppUpdateManager.validateApkFile(tempValid))

        val tempInvalidHeader = java.io.File.createTempFile("test_invalid_apk", ".apk")
        tempInvalidHeader.deleteOnExit()
        tempInvalidHeader.outputStream().use { out ->
            out.write(0x00)
            out.write(0x00)
            val padding = ByteArray(1024)
            repeat(1025) { out.write(padding) }
        }
        org.junit.Assert.assertFalse(com.example.data.AppUpdateManager.validateApkHeader(tempInvalidHeader))
        org.junit.Assert.assertFalse(com.example.data.AppUpdateManager.validateApkFile(tempInvalidHeader))

        val tempSmall = java.io.File.createTempFile("test_small_apk", ".apk")
        tempSmall.deleteOnExit()
        tempSmall.outputStream().use { out ->
            out.write(0x50)
            out.write(0x4B)
        }
        assertTrue(com.example.data.AppUpdateManager.validateApkHeader(tempSmall))
        org.junit.Assert.assertFalse(com.example.data.AppUpdateManager.validateApkFile(tempSmall))
    }

    @Test
    fun languagePreferencesReturnsGenitiveFromNames() {
        assertEquals("чешского", com.example.data.LanguagePreferences.getLanguageFromDisplayName("cs"))
        assertEquals("немецкого", com.example.data.LanguagePreferences.getLanguageFromDisplayName("de"))
        assertEquals("английского", com.example.data.LanguagePreferences.getLanguageFromDisplayName("en"))
        assertEquals("китайского", com.example.data.LanguagePreferences.getLanguageFromDisplayName("zh-CN"))
        assertEquals("cs", com.example.data.LanguageDetector.detectLanguageLocal(null, "Zprávy, počasí, sport, ekonomika a všechno pro vás"))
    }
}

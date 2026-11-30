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
        assertTrue(profile.userAgent.contains(profile.model))
        assertTrue(profile.userAgent.contains("Chrome/${profile.chromeFull}"))
        assertTrue(profile.noise.canvas in 0.003..0.015)
        assertTrue(profile.noise.rects in 0.0001..0.0012)
    }

    @Test
    fun generateRandomProfileCreatesValidDevice() {
        val profile = AndroidProfileGenerator.generate(null)
        assertTrue(profile.id.isNotBlank())
        assertTrue(profile.screen.width >= 360)
        assertTrue(profile.screen.height >= 700)
        assertTrue(profile.screen.dpr >= 2.0)
        assertTrue(profile.webgl.vendor.isNotBlank())
        assertTrue(profile.webgl.renderer.isNotBlank())
        assertTrue(profile.locale.languages.isNotEmpty())
    }
}

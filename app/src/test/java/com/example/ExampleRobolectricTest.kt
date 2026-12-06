package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.AndroidProfileGenerator
import com.example.data.DeepMaskingScriptBuilder
import com.example.viewmodel.CloakViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("CloakWeb", appName)
    }

    @Test
    fun `profile generator creates valid DE profile and script`() {
        val profile = AndroidProfileGenerator.generate("DE")
        assertEquals("DE", profile.locale.countryCode)
        assertEquals("Europe/Berlin", profile.locale.timezone)
        assertEquals(8, profile.layers.activeCount)

        val script = DeepMaskingScriptBuilder.buildInjectionScript(profile)
        assertTrue(script.contains("applyDeepMasking"))
        assertTrue(script.contains("Europe/Berlin") || script.contains("Europe\\/Berlin"))
        assertTrue(script.contains("getHighEntropyValues"))
        assertTrue(script.contains("RTCPeerConnection"))
        assertTrue(script.contains("iceTransportPolicy"))
    }

    @Test
    fun `url validator blocks dangerous schemes and normalizes domains`() {
        assertNull(CloakViewModel.normalizeAndValidateUrl("javascript:alert(1)"))
        assertNull(CloakViewModel.normalizeAndValidateUrl("file:///etc/passwd"))
        assertNull(CloakViewModel.normalizeAndValidateUrl("content://com.example/data"))
        assertNull(CloakViewModel.normalizeAndValidateUrl("data:text/html,<h1>x</h1>"))
        assertEquals(
            "https://browserleaks.com/javascript",
            CloakViewModel.normalizeAndValidateUrl("browserleaks.com/javascript")
        )
        assertNotNull(CloakViewModel.normalizeAndValidateUrl("https://amiunique.org"))
    }
}

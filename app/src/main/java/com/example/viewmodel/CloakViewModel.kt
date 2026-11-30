package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AndroidProfileGenerator
import com.example.data.DeviceProfile
import com.example.data.MaskingLayers
import com.example.data.NoiseSpec
import com.example.data.ProfileStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class AppDestination {
    PROFILES,
    BROWSER,
    MASKING
}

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
    val currentDestination: AppDestination = AppDestination.PROFILES,
    val isSelfTestMode: Boolean = true,
    val browserUrl: String = SELF_TEST_URL,
    val addressBarText: String = SELF_TEST_URL,
    val isLoadingPage: Boolean = false,
    val loadProgress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val documentStartSupported: Boolean = false,
    val browserActionNonce: Long = 0L,
    val sessionWipeNonce: Long = 0L,
    val showProfileSheet: Boolean = false,
    val snackbarMessage: String? = null
) {
    val activeProfile: DeviceProfile?
        get() = profiles.firstOrNull { it.id == activeProfileId } ?: profiles.firstOrNull()

    companion object {
        const val SELF_TEST_URL = "https://cloakweb.local/fingerprint-test"
    }
}

class CloakViewModel(application: Application) : AndroidViewModel(application) {

    private val profileStore = ProfileStore(application.applicationContext)

    private val _uiState = MutableStateFlow(CloakUiState())
    val uiState: StateFlow<CloakUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val (savedProfiles, savedActiveId) = profileStore.loadState()
            if (savedProfiles.isNotEmpty()) {
                val validActiveId = savedActiveId?.takeIf { id -> savedProfiles.any { it.id == id } }
                    ?: savedProfiles.first().id
                _uiState.update {
                    it.copy(
                        profiles = savedProfiles,
                        activeProfileId = validActiveId
                    )
                }
            } else {
                val initialDe = AndroidProfileGenerator.generate("DE")
                val initialUs = AndroidProfileGenerator.generate("US")
                val initialJp = AndroidProfileGenerator.generate("JP")
                val initialList = listOf(initialDe, initialUs, initialJp)
                _uiState.update {
                    it.copy(
                        profiles = initialList,
                        activeProfileId = initialDe.id
                    )
                }
                profileStore.saveState(initialList, initialDe.id)
            }
        }
    }

    fun selectDestination(destination: AppDestination) {
        _uiState.update { it.copy(currentDestination = destination) }
    }

    fun selectCountryFilter(countryCode: String?) {
        _uiState.update { it.copy(selectedCountryCode = countryCode) }
    }

    fun generateAndActivateProfile(countryCode: String? = _uiState.value.selectedCountryCode) {
        val newProfile = AndroidProfileGenerator.generate(countryCode)
        _uiState.update { state ->
            val updated = listOf(newProfile) + state.profiles.take(19)
            state.copy(
                profiles = updated,
                activeProfileId = newProfile.id,
                browserActionNonce = state.browserActionNonce + 1L,
                snackbarMessage = "Создан профиль: ${newProfile.locale.flag} ${newProfile.label} (${newProfile.locale.countryCode})"
            )
        }
        persistCurrentState()
    }

    fun activateProfile(profileId: String) {
        val target = _uiState.value.profiles.firstOrNull { it.id == profileId } ?: return
        _uiState.update { state ->
            state.copy(
                activeProfileId = target.id,
                browserActionNonce = state.browserActionNonce + 1L,
                snackbarMessage = "Активна сессия: ${target.locale.flag} ${target.label}"
            )
        }
        persistCurrentState()
    }

    fun regenerateProfile(profileId: String) {
        val existing = _uiState.value.profiles.firstOrNull { it.id == profileId } ?: return
        val regenerated = AndroidProfileGenerator.generate(
            countryCode = existing.locale.countryCode,
            existingId = existing.id
        ).copy(layers = existing.layers)
        _uiState.update { state ->
            val updated = state.profiles.map { if (it.id == profileId) regenerated else it }
            state.copy(
                profiles = updated,
                browserActionNonce = state.browserActionNonce + 1L,
                snackbarMessage = "Отпечаток обновлён: ${regenerated.label} • Chrome ${regenerated.chromeMajor}"
            )
        }
        persistCurrentState()
    }

    fun deleteProfile(profileId: String) {
        val current = _uiState.value.profiles
        if (current.size <= 1) {
            _uiState.update { it.copy(snackbarMessage = "Должен оставаться минимум один активный профиль") }
            return
        }
        val remaining = current.filterNot { it.id == profileId }
        val nextActiveId = if (_uiState.value.activeProfileId == profileId) {
            remaining.first().id
        } else {
            _uiState.value.activeProfileId
        }
        _uiState.update { state ->
            state.copy(
                profiles = remaining,
                activeProfileId = nextActiveId,
                browserActionNonce = state.browserActionNonce + 1L
            )
        }
        persistCurrentState()
    }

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

    fun openBrowser(runSelfTest: Boolean = false) {
        _uiState.update { state ->
            if (runSelfTest) {
                state.copy(
                    currentDestination = AppDestination.BROWSER,
                    isSelfTestMode = true,
                    browserUrl = CloakUiState.SELF_TEST_URL,
                    addressBarText = CloakUiState.SELF_TEST_URL,
                    browserActionNonce = state.browserActionNonce + 1L
                )
            } else {
                state.copy(currentDestination = AppDestination.BROWSER)
            }
        }
    }

    fun updateAddressBarText(text: String) {
        _uiState.update { it.copy(addressBarText = text) }
    }

    fun navigateToInput(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return

        if (trimmed.equals(CloakUiState.SELF_TEST_URL, ignoreCase = true) ||
            trimmed.equals("self-test", ignoreCase = true)
        ) {
            openBrowser(runSelfTest = true)
            return
        }

        val normalized = normalizeAndValidateUrl(trimmed)
        if (normalized == null) {
            _uiState.update {
                it.copy(snackbarMessage = "Разрешены только безопасные адреса HTTPS/HTTP")
            }
            return
        }

        _uiState.update { state ->
            state.copy(
                currentDestination = AppDestination.BROWSER,
                isSelfTestMode = false,
                browserUrl = normalized,
                addressBarText = normalized,
                browserActionNonce = state.browserActionNonce + 1L
            )
        }
    }

    fun requestReload() {
        _uiState.update { it.copy(browserActionNonce = it.browserActionNonce + 1L) }
    }

    fun requestSessionWipe() {
        _uiState.update {
            it.copy(
                sessionWipeNonce = it.sessionWipeNonce + 1L,
                snackbarMessage = "Cookies, кеш и локальное хранилище очищены"
            )
        }
    }

    fun updateBrowserNavigationState(
        currentUrl: String?,
        isLoading: Boolean,
        progress: Int,
        canGoBack: Boolean,
        canGoForward: Boolean
    ) {
        _uiState.update { state ->
            val safeDisplay = when {
                state.isSelfTestMode -> CloakUiState.SELF_TEST_URL
                !currentUrl.isNullOrBlank() -> currentUrl
                else -> state.addressBarText
            }
            state.copy(
                addressBarText = safeDisplay,
                isLoadingPage = isLoading,
                loadProgress = progress,
                canGoBack = canGoBack,
                canGoForward = canGoForward
            )
        }
    }

    fun setDocumentStartSupported(supported: Boolean) {
        _uiState.update { it.copy(documentStartSupported = supported) }
    }

    fun setShowProfileSheet(show: Boolean) {
        _uiState.update { it.copy(showProfileSheet = show) }
    }

    fun showMessage(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun updateActiveProfile(transform: (DeviceProfile) -> DeviceProfile) {
        val activeId = _uiState.value.activeProfileId
        _uiState.update { state ->
            val updated = state.profiles.map { profile ->
                if (profile.id == activeId) transform(profile) else profile
            }
            state.copy(
                profiles = updated,
                browserActionNonce = state.browserActionNonce + 1L
            )
        }
        persistCurrentState()
    }

    private fun persistCurrentState() {
        val snapshot = _uiState.value
        if (snapshot.profiles.isEmpty() || snapshot.activeProfileId.isBlank()) return
        viewModelScope.launch {
            profileStore.saveState(snapshot.profiles, snapshot.activeProfileId)
        }
    }

    companion object {
        private val BLOCKED_SCHEMES = setOf(
            "javascript", "file", "content", "data", "intent", "vbscript", "about"
        )

        fun normalizeAndValidateUrl(raw: String): String? {
            val cleaned = raw.trim()
            if (cleaned.isEmpty() || cleaned.contains('\n') || cleaned.contains('\r')) return null

            val lower = cleaned.lowercase()
            val schemeSeparator = lower.indexOf(':')
            if (schemeSeparator > 0) {
                val scheme = lower.substring(0, schemeSeparator)
                if (scheme in BLOCKED_SCHEMES) return null
                if (scheme != "https" && scheme != "http") return null
                val parsed = Uri.parse(cleaned)
                if (parsed.host.isNullOrBlank()) return null
                return cleaned
            }

            // Bare domain or query without scheme
            val candidate = if (cleaned.contains('.') && !cleaned.contains(' ')) {
                "https://$cleaned"
            } else {
                "https://duckduckgo.com/?q=${Uri.encode(cleaned)}"
            }
            val parsed = Uri.parse(candidate)
            return if (parsed.scheme == "https" && !parsed.host.isNullOrBlank()) candidate else null
        }
    }
}

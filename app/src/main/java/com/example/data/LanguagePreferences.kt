package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class SupportedLanguage(
    val code: String,
    val name: String,
    val flag: String
)

object LanguagePreferences {
    private const val PREFS_NAME = "cloakweb_translate_prefs"
    const val KEY_TARGET_LANGUAGE = "target_language"

    val SUPPORTED_LANGUAGES = listOf(
        SupportedLanguage("ru", "Русский", "🇷🇺"),
        SupportedLanguage("en", "English", "🇬🇧"),
        SupportedLanguage("de", "Deutsch", "🇩🇪"),
        SupportedLanguage("es", "Español", "🇪🇸"),
        SupportedLanguage("fr", "Français", "🇫🇷"),
        SupportedLanguage("uk", "Українська", "🇺🇦"),
        SupportedLanguage("zh", "中文", "🇨🇳")
    )

    private val _targetLanguageFlow = MutableStateFlow("ru")
    val targetLanguageFlow: StateFlow<String> = _targetLanguageFlow.asStateFlow()

    @Volatile
    private var initialized = false

    private fun ensureInitialized(context: Context) {
        if (!initialized) {
            val saved = runCatching {
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getString(KEY_TARGET_LANGUAGE, null)
            }.getOrNull()
            if (!saved.isNullOrBlank()) {
                _targetLanguageFlow.value = saved
            } else {
                _targetLanguageFlow.value = getDefaultInitialLanguage()
            }
            initialized = true
        }
    }

    fun getTargetLanguage(context: Context): String {
        ensureInitialized(context)
        val saved = runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_TARGET_LANGUAGE, null)
        }.getOrNull()
        return saved?.takeIf { it.isNotBlank() } ?: _targetLanguageFlow.value.ifBlank { "ru" }
    }

    fun isTargetLanguageSet(context: Context): Boolean {
        ensureInitialized(context)
        return runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .contains(KEY_TARGET_LANGUAGE)
        }.getOrDefault(false)
    }

    fun setTargetLanguage(context: Context, langCode: String) {
        val normalized = langCode.trim().lowercase().ifBlank { "ru" }
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_TARGET_LANGUAGE, normalized)
                .apply()
        }
        _targetLanguageFlow.value = normalized
        initialized = true
    }

    fun getDefaultInitialLanguage(): String {
        val sysLang = runCatching { Locale.getDefault().language.lowercase() }.getOrDefault("ru")
        return if (SUPPORTED_LANGUAGES.any { it.code == sysLang }) sysLang else "ru"
    }

    /**
     * Nominative display name for settings and active translation banner (e.g. "Русский", "English").
     */
    fun getLanguageDisplayName(code: String): String {
        val norm = normalizeLangCode(code)
        SUPPORTED_LANGUAGES.firstOrNull { it.code == norm }?.let { return it.name }
        return when (norm) {
            "ru" -> "Русский"
            "en" -> "Английский"
            "de" -> "Немецкий"
            "es" -> "Испанский"
            "fr" -> "Французский"
            "uk" -> "Украинский"
            "zh" -> "Китайский"
            "ja" -> "Японский"
            "ko" -> "Корейский"
            "it" -> "Итальянский"
            "pl" -> "Польский"
            "pt" -> "Португальский"
            "tr" -> "Турецкий"
            "ar" -> "Арабский"
            "be" -> "Белорусский"
            "bg" -> "Болгарский"
            "cs" -> "Чешский"
            "nl" -> "Нидерландский"
            "el" -> "Греческий"
            "hi" -> "Хинди"
            "he", "iw" -> "Иврит"
            "id" -> "Индонезийский"
            "sv" -> "Шведский"
            "vi" -> "Вьетнамский"
            "fi" -> "Финский"
            "no", "nb" -> "Норвежский"
            "da" -> "Датский"
            "ro" -> "Румынский"
            "hu" -> "Венгерский"
            "th" -> "Тайский"
            else -> {
                val loc = Locale(norm)
                val ruLoc = Locale("ru")
                val name = loc.getDisplayLanguage(ruLoc)
                    .replaceFirstChar { if (it.isLowerCase()) it.titlecase(ruLoc) else it.toString() }
                if (name.isNotBlank() && !name.equals(norm, ignoreCase = true)) name else norm.uppercase()
            }
        }
    }

    /**
     * Genitive form for "с [языка]" in Russian prompt ("с английского", "с немецкого", etc.).
     */
    fun getLanguageFromDisplayName(code: String): String {
        return when (normalizeLangCode(code)) {
            "ru" -> "русского"
            "en" -> "английского"
            "de" -> "немецкого"
            "es" -> "испанского"
            "fr" -> "французского"
            "uk" -> "украинского"
            "zh" -> "китайского"
            "ja" -> "японского"
            "ko" -> "корейского"
            "it" -> "итальянского"
            "pl" -> "польского"
            "pt" -> "португальского"
            "tr" -> "турецкого"
            "ar" -> "арабского"
            "be" -> "белорусского"
            "bg" -> "болгарского"
            "cs" -> "чешского"
            "sk" -> "словацкого"
            "nl" -> "нидерландского"
            "el" -> "греческого"
            "hi" -> "хинди"
            "he", "iw" -> "иврита"
            "id" -> "индонезийского"
            "sv" -> "шведского"
            "vi" -> "вьетнамского"
            "fi" -> "финского"
            "no", "nb", "nn" -> "норвежского"
            "da" -> "датского"
            "ro" -> "румынского"
            "hu" -> "венгерского"
            "th" -> "тайского"
            "hr" -> "хорватского"
            "sr" -> "сербского"
            "sl" -> "словенского"
            "lt" -> "литовского"
            "lv" -> "латышского"
            "et" -> "эстонского"
            "ka" -> "грузинского"
            "hy" -> "армянского"
            "kk" -> "казахского"
            "uz" -> "узбекского"
            "az" -> "азербайджанского"
            else -> getLanguageDisplayName(code)
        }
    }

    /**
     * Accusative form for "на [язык]" in Russian prompt ("на русский", "на английский", etc.).
     */
    fun getLanguageToDisplayName(code: String): String {
        return when (normalizeLangCode(code)) {
            "ru" -> "русский"
            "en" -> "английский"
            "de" -> "немецкий"
            "es" -> "испанский"
            "fr" -> "французский"
            "uk" -> "украинский"
            "zh" -> "китайский"
            else -> getLanguageDisplayName(code)
        }
    }

    fun normalizeLangCode(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val primary = raw.trim().lowercase().split('-', '_').firstOrNull().orEmpty()
        return when (primary) {
            "iw" -> "he"
            "in" -> "id"
            "ji" -> "yi"
            else -> primary
        }
    }
}

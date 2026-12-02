package com.example.data

import android.content.SharedPreferences
import androidx.datastore.preferences.core.Preferences

/**
 * Type-safe preference readers that guard against [ClassCastException] and any
 * schema mismatch when upgrading an APK over an older installation.
 */
fun SharedPreferences.getSafeString(key: String, default: String = ""): String = try {
    getString(key, default) ?: default
} catch (_: ClassCastException) {
    try {
        all[key]?.toString() ?: default
    } catch (_: Throwable) {
        default
    }
} catch (_: Throwable) {
    default
}

fun SharedPreferences.getSafeBoolean(key: String, default: Boolean = false): Boolean = try {
    getBoolean(key, default)
} catch (_: ClassCastException) {
    try {
        when (val raw = all[key]) {
            is Boolean -> raw
            is String -> raw.equals("true", ignoreCase = true) || raw == "1"
            is Number -> raw.toInt() != 0
            else -> default
        }
    } catch (_: Throwable) {
        default
    }
} catch (_: Throwable) {
    default
}

fun SharedPreferences.getSafeInt(key: String, default: Int = 0): Int = try {
    getInt(key, default)
} catch (_: ClassCastException) {
    try {
        when (val raw = all[key]) {
            is Number -> raw.toInt()
            is String -> raw.trim().toIntOrNull() ?: default
            else -> default
        }
    } catch (_: Throwable) {
        default
    }
} catch (_: Throwable) {
    default
}

fun SharedPreferences.getSafeFloat(key: String, default: Float = 0f): Float = try {
    getFloat(key, default)
} catch (_: ClassCastException) {
    try {
        when (val raw = all[key]) {
            is Number -> raw.toFloat()
            is String -> raw.trim().toFloatOrNull() ?: default
            else -> default
        }
    } catch (_: Throwable) {
        default
    }
} catch (_: Throwable) {
    default
}

// ---- DataStore Preferences safe accessors ----

fun Preferences.getSafeString(key: Preferences.Key<String>, default: String = ""): String = try {
    this[key] ?: default
} catch (_: ClassCastException) {
    try {
        asMap().entries.firstOrNull { it.key.name == key.name }?.value?.toString() ?: default
    } catch (_: Throwable) {
        default
    }
} catch (_: Throwable) {
    default
}

fun Preferences.getSafeStringOrNull(key: Preferences.Key<String>): String? = try {
    this[key]
} catch (_: ClassCastException) {
    try {
        asMap().entries.firstOrNull { it.key.name == key.name }?.value?.toString()
    } catch (_: Throwable) {
        null
    }
} catch (_: Throwable) {
    null
}

fun Preferences.getSafeBoolean(key: Preferences.Key<Boolean>, default: Boolean = false): Boolean = try {
    this[key] ?: default
} catch (_: ClassCastException) {
    try {
        when (val raw = asMap().entries.firstOrNull { it.key.name == key.name }?.value) {
            is Boolean -> raw
            is String -> raw.equals("true", ignoreCase = true) || raw == "1"
            is Number -> raw.toInt() != 0
            else -> default
        }
    } catch (_: Throwable) {
        default
    }
} catch (_: Throwable) {
    default
}

fun Preferences.getSafeInt(key: Preferences.Key<Int>, default: Int = 0): Int = try {
    this[key] ?: default
} catch (_: ClassCastException) {
    try {
        when (val raw = asMap().entries.firstOrNull { it.key.name == key.name }?.value) {
            is Number -> raw.toInt()
            is String -> raw.trim().toIntOrNull() ?: default
            else -> default
        }
    } catch (_: Throwable) {
        default
    }
} catch (_: Throwable) {
    default
}

fun Preferences.getSafeFloat(key: Preferences.Key<Float>, default: Float = 0f): Float = try {
    this[key] ?: default
} catch (_: ClassCastException) {
    try {
        when (val raw = asMap().entries.firstOrNull { it.key.name == key.name }?.value) {
            is Number -> raw.toFloat()
            is String -> raw.trim().toFloatOrNull() ?: default
            else -> default
        }
    } catch (_: Throwable) {
        default
    }
} catch (_: Throwable) {
    default
}

package com.example.data

import android.content.Context
import android.os.Build
import android.util.Log
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Global uncaught exception handler that persists the last crash stacktrace to
 * SharedPreferences synchronously so it can be inspected and copied on next launch.
 */
object CrashReporter {
    private const val PREFS_NAME = "crash_prefs"
    private const val KEY_LAST_CRASH = "last_crash"
    private const val LEGACY_PREFS_NAME = "cloakweb_crash_log"
    private const val LEGACY_KEY = "last_uncaught_stacktrace"

    private val installed = AtomicBoolean(false)

    fun install(context: Context) {
        if (!installed.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()

        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val stackTrace = Log.getStackTraceString(throwable)
                val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                prefs.edit().putString(KEY_LAST_CRASH, stackTrace).commit()
            } catch (_: Throwable) {
                // Never throw inside the crash handler itself
            } finally {
                previousHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    fun peekLastCrashReport(context: Context): String? = runCatching {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val report = prefs.getString(KEY_LAST_CRASH, null)?.trim()?.takeIf { it.isNotEmpty() }
        if (report != null) return@runCatching report

        val legacyPrefs = context.applicationContext.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
        legacyPrefs.getString(LEGACY_KEY, null)?.trim()?.takeIf { it.isNotEmpty() }
    }.getOrNull()

    fun clearLastCrashReport(context: Context) {
        runCatching {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().remove(KEY_LAST_CRASH).commit()
            val legacyPrefs = context.applicationContext.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
            legacyPrefs.edit().remove(LEGACY_KEY).apply()
        }
    }
}

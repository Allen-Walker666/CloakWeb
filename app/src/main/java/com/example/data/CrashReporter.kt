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
    private const val PREFS_NAME = "cloakweb_crash_log"
    private const val KEY_LAST_CRASH = "last_uncaught_stacktrace"

    private val installed = AtomicBoolean(false)

    fun install(context: Context) {
        if (!installed.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()

        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                val report = buildString {
                    appendLine("CloakWeb Crash Report")
                    appendLine("Time: $timestamp")
                    appendLine("Thread: ${thread.name} (id=${thread.id})")
                    appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT})")
                    appendLine("Exception: ${throwable.javaClass.name}: ${throwable.message.orEmpty()}")
                    appendLine()
                    append(Log.getStackTraceString(throwable))
                }.take(24_000)

                val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                prefs.edit().putString(KEY_LAST_CRASH, report).commit()
            } catch (_: Throwable) {
                // Never throw inside the crash handler itself
            } finally {
                previousHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    fun peekLastCrashReport(context: Context): String? = runCatching {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.getSafeString(KEY_LAST_CRASH, "").trim().takeIf { it.isNotEmpty() }
    }.getOrNull()

    fun clearLastCrashReport(context: Context) {
        runCatching {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().remove(KEY_LAST_CRASH).apply()
        }
    }
}

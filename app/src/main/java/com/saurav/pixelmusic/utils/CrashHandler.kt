package com.saurav.pixelmusic.utils

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import android.util.Log
import com.saurav.pixelmusic.BuildConfig
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Structured data for a captured crash or ANR report displayed by [com.saurav.pixelmusic.presentation.components.CrashReportDialog].
 */
data class CrashLogData(
    val timestamp: Long,
    val formattedDate: String,
    val exceptionMessage: String,
    val stackTrace: String,
    val threadName: String = "",
    val deviceInfo: String = defaultDeviceInfo(),
) {
    fun getFullLog(): String = buildString {
        appendLine("PixelMusic Crash Report")
        appendLine("=======================")
        appendLine("Date: $formattedDate")
        appendLine("App Version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        appendLine("Device: $deviceInfo")
        if (threadName.isNotBlank()) {
            appendLine("Thread: $threadName")
        }
        appendLine()
        appendLine("Error:")
        appendLine(exceptionMessage)
        appendLine()
        appendLine("Stacktrace:")
        appendLine(stackTrace)
    }.trimEnd()

    companion object {
        fun defaultDeviceInfo(): String =
            "${Build.MANUFACTURER} ${Build.MODEL} • Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
    }
}

/**
 * Captures uncaught JVM exceptions to persistent internal storage and also checks
 * Android 11+ [ApplicationExitInfo] for ANRs / native crashes so the next launch can
 * present [com.saurav.pixelmusic.presentation.components.CrashReportDialog].
 */
object CrashHandler : Thread.UncaughtExceptionHandler {

    private const val TAG = "CrashHandler"
    private const val CRASH_LOG_FILE_NAME = "last_crash_report.json"
    private const val PREFS_NAME = "pixelmusic_crash_handler_prefs"
    private const val KEY_LAST_DISMISSED_EXIT_TS = "last_dismissed_exit_ts"
    private const val MAX_TRACE_CHARS = 16_000

    @Volatile
    private var appContext: Context? = null
    private var defaultHandler: Thread.UncaughtExceptionHandler? = null
    private val isCrashing = AtomicBoolean(false)

    /**
     * Installs this crash handler as the process default [Thread.UncaughtExceptionHandler].
     */
    fun install(context: Context) {
        appContext = context.applicationContext
        val current = Thread.getDefaultUncaughtExceptionHandler()
        if (current is CrashHandler) return
        defaultHandler = current
        Thread.setDefaultUncaughtExceptionHandler(this)
    }

    override fun uncaughtException(thread: Thread, throwable: Throwable) {
        if (!isCrashing.compareAndSet(false, true)) {
            defaultHandler?.uncaughtException(thread, throwable)
            return
        }

        runCatching {
            val ctx = appContext ?: return@runCatching
            val now = System.currentTimeMillis()
            val formattedDate = formatTimestamp(now)
            val exceptionClass = throwable.javaClass.simpleName.ifBlank { throwable.javaClass.name }
            val exceptionMessage = buildString {
                append(exceptionClass)
                val msg = throwable.message?.trim()
                if (!msg.isNullOrEmpty()) {
                    append(": ")
                    append(msg)
                }
            }
            val stackTrace = Log.getStackTraceString(throwable).ifBlank { throwable.toString() }

            val payload = JSONObject().apply {
                put("timestamp", now)
                put("formattedDate", formattedDate)
                put("exceptionMessage", exceptionMessage)
                put("stackTrace", stackTrace.take(MAX_TRACE_CHARS))
                put("threadName", thread.name)
                put("deviceInfo", CrashLogData.defaultDeviceInfo())
            }

            val crashFile = File(ctx.filesDir, CRASH_LOG_FILE_NAME)
            crashFile.writeText(payload.toString())
        }.onFailure { ex ->
            Log.e(TAG, "Failed to persist crash report", ex)
        }

        defaultHandler?.uncaughtException(thread, throwable)
    }

    fun hasCrashLog(): Boolean {
        return getCrashLog() != null
    }

    fun getCrashLog(): CrashLogData? {
        val ctx = appContext ?: return null

        // 1. Check persisted JVM uncaught exception report first
        readSavedCrashFile(ctx)?.let { return it }

        // 2. Fallback on Android 11+: check system historical exit reasons (ANR, native crash, unhandled crash)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            readRecentProcessExitCrash(ctx)?.let { return it }
        }

        return null
    }

    fun clearCrashLog() {
        val ctx = appContext ?: return
        runCatching {
            File(ctx.filesDir, CRASH_LOG_FILE_NAME).delete()
            File(ctx.cacheDir, "last_crash.log").delete()
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                val latestTs = am?.getHistoricalProcessExitReasons(ctx.packageName, 0, 5)
                    ?.maxOfOrNull { it.timestamp }
                    ?: System.currentTimeMillis()
                ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putLong(KEY_LAST_DISMISSED_EXIT_TS, maxOf(latestTs, System.currentTimeMillis()))
                    .apply()
            }
        }
    }

    private fun readSavedCrashFile(ctx: Context): CrashLogData? {
        val crashFile = File(ctx.filesDir, CRASH_LOG_FILE_NAME)
        if (!crashFile.exists() || crashFile.length() == 0L) return null
        return runCatching {
            val json = JSONObject(crashFile.readText())
            val ts = json.optLong("timestamp", crashFile.lastModified())
            CrashLogData(
                timestamp = ts,
                formattedDate = json.optString("formattedDate").ifBlank { formatTimestamp(ts) },
                exceptionMessage = json.optString("exceptionMessage").ifBlank { "Unexpected app crash" },
                stackTrace = json.optString("stackTrace").ifBlank { "No stacktrace captured." },
                threadName = json.optString("threadName"),
                deviceInfo = json.optString("deviceInfo").ifBlank { CrashLogData.defaultDeviceInfo() },
            )
        }.onFailure {
            Log.w(TAG, "Failed to parse saved crash report", it)
        }.getOrNull()
    }

    private fun readRecentProcessExitCrash(ctx: Context): CrashLogData? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return runCatching {
            val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val lastDismissedTs = prefs.getLong(KEY_LAST_DISMISSED_EXIT_TS, 0L)
            val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return null
            val reasons = am.getHistoricalProcessExitReasons(ctx.packageName, 0, 5)
            val crashExit = reasons.firstOrNull { info ->
                info.timestamp > lastDismissedTs && (
                    info.reason == ApplicationExitInfo.REASON_CRASH ||
                        info.reason == ApplicationExitInfo.REASON_CRASH_NATIVE ||
                        info.reason == ApplicationExitInfo.REASON_ANR
                    )
            } ?: return null

            val reasonLabel = when (crashExit.reason) {
                ApplicationExitInfo.REASON_ANR -> "Application Not Responding (ANR)"
                ApplicationExitInfo.REASON_CRASH_NATIVE -> "Native Crash"
                else -> "App Crash"
            }
            val desc = crashExit.description?.trim().orEmpty()
            val message = if (desc.isNotEmpty()) "$reasonLabel: $desc" else reasonLabel

            val traceText = runCatching {
                crashExit.traceInputStream?.bufferedReader()?.use { reader ->
                    val buffer = CharArray(MAX_TRACE_CHARS)
                    val read = reader.read(buffer)
                    if (read > 0) String(buffer, 0, read) else ""
                }.orEmpty()
            }.getOrDefault("")

            val stackTrace = traceText.ifBlank {
                "Process exited with $reasonLabel (status=${crashExit.status}, importance=${crashExit.importance})."
            }

            CrashLogData(
                timestamp = crashExit.timestamp,
                formattedDate = formatTimestamp(crashExit.timestamp),
                exceptionMessage = message,
                stackTrace = stackTrace,
                threadName = crashExit.processName,
                deviceInfo = CrashLogData.defaultDeviceInfo(),
            )
        }.onFailure {
            Log.w(TAG, "Failed to read historical process exit reasons", it)
        }.getOrNull()
    }

    private fun formatTimestamp(epochMs: Long): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        return formatter.format(Date(epochMs))
    }
}

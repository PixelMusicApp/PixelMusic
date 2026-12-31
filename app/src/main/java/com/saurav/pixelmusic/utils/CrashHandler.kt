package com.saurav.pixelmusic.utils

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import android.util.Log
import com.saurav.pixelmusic.BuildConfig
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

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
    private const val MAX_RAW_ANR_READ_CHARS = 512_000

    @Volatile
    private var appContext: Context? = null
    private var defaultHandler: Thread.UncaughtExceptionHandler? = null
    private val isCrashing = AtomicBoolean(false)
    private val inMemoryDismissedTs = AtomicLong(0L)
    private val ioExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "CrashHandler-IO").apply { isDaemon = true }
    }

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
        val now = System.currentTimeMillis()
        inMemoryDismissedTs.accumulateAndGet(now, ::maxOf)
        ioExecutor.execute {
            runCatching {
                File(ctx.filesDir, CRASH_LOG_FILE_NAME).delete()
                File(ctx.cacheDir, "last_crash.log").delete()
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                runCatching {
                    val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                    val latestTs = am?.getHistoricalProcessExitReasons(ctx.packageName, 0, 5)
                        ?.maxOfOrNull { it.timestamp }
                        ?: now
                    val dismissedTs = maxOf(latestTs, now)
                    inMemoryDismissedTs.accumulateAndGet(dismissedTs, ::maxOf)
                    ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        .edit()
                        .putLong(KEY_LAST_DISMISSED_EXIT_TS, dismissedTs)
                        .apply()
                }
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
            val lastDismissedTs = maxOf(
                prefs.getLong(KEY_LAST_DISMISSED_EXIT_TS, 0L),
                inMemoryDismissedTs.get()
            )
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
                val stream = crashExit.traceInputStream ?: return@runCatching ""
                when (crashExit.reason) {
                    ApplicationExitInfo.REASON_ANR -> extractRelevantAnrTrace(stream)
                    ApplicationExitInfo.REASON_CRASH_NATIVE -> extractNativeTombstoneSummary(stream)
                    else -> stream.bufferedReader().use { reader ->
                        val buffer = CharArray(MAX_TRACE_CHARS)
                        val read = reader.read(buffer)
                        if (read > 0) String(buffer, 0, read) else ""
                    }
                }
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

    /**
     * Parses an ANR trace stream and prioritizes the header, main thread, RenderThread/HWUI
     * threads, and any blocked or app-code threads so RenderThread is never truncated out.
     */
    /**
     * Android 12+ [ApplicationExitInfo.REASON_CRASH_NATIVE] trace streams contain a binary
     * Protobuf tombstone (not UTF-8 text). Reading raw bytes as text produces garbled/CJK
     * characters. This extracts clean, readable ASCII signal, abort, thread, and frame lines
     * when the stream is binary, or returns plain text as-is when already textual.
     */
    private fun extractNativeTombstoneSummary(stream: InputStream): String {
        val raw = stream.use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(8192)
            var total = 0
            val maxBytes = 256 * 1024
            while (total < maxBytes) {
                val n = input.read(buf, 0, minOf(buf.size, maxBytes - total))
                if (n <= 0) break
                out.write(buf, 0, n)
                total += n
            }
            out.toByteArray()
        }
        if (raw.isEmpty()) return ""

        // Check if the stream is already plain UTF-8 text (few control/non-ASCII bytes).
        val sampleLen = minOf(raw.size, 512)
        var nonPrintable = 0
        for (i in 0 until sampleLen) {
            val b = raw[i].toInt() and 0xFF
            val ok = b == 0x09 || b == 0x0A || b == 0x0D || (b in 0x20..0x7E)
            if (!ok) nonPrintable++
        }
        if (nonPrintable < sampleLen / 10) {
            return String(raw, Charsets.UTF_8).take(MAX_TRACE_CHARS)
        }

        // Binary protobuf tombstone: extract printable ASCII tokens cleanly.
        val tokens = ArrayList<String>(256)
        val current = StringBuilder()
        for (byte in raw) {
            val c = byte.toInt() and 0xFF
            if (c in 0x20..0x7E) {
                current.append(c.toChar())
            } else {
                if (current.length >= 4) {
                    tokens.add(current.toString().trim())
                }
                current.setLength(0)
            }
        }
        if (current.length >= 4) {
            tokens.add(current.toString().trim())
        }

        val sb = StringBuilder()
        sb.appendLine("Native tombstone summary (parsed from binary protobuf):")
        var count = 0
        val seen = HashSet<String>()
        for (token in tokens) {
            if (token.isBlank()) continue
            val interesting =
                token.startsWith("SIG") ||
                    token.startsWith("SEGV_") ||
                    token.startsWith("SI_") ||
                    token.contains("stack", ignoreCase = true) ||
                    token.contains("abort", ignoreCase = true) ||
                    token.contains("pixelmusic", ignoreCase = true) ||
                    token.contains("RenderThread", ignoreCase = true) ||
                    token.contains("hwui", ignoreCase = true) ||
                    token.contains("skia", ignoreCase = true) ||
                    token.contains(".so") ||
                    token.contains(".oat") ||
                    token.contains(".odex") ||
                    token.contains("::") ||
                    token.startsWith("android.") ||
                    token.startsWith("com.saurav.")
            if (!interesting) continue
            // Skip pure hex build-id strings
            if (token.length == 32 && token.all { it in '0'..'9' || it in 'a'..'f' }) continue
            if (seen.add(token)) {
                sb.appendLine("  $token")
                count++
                if (count >= 120 || sb.length >= MAX_TRACE_CHARS - 128) break
            }
        }
        return sb.toString().trimEnd().take(MAX_TRACE_CHARS)
    }

    private fun extractRelevantAnrTrace(stream: InputStream): String {
        val header = StringBuilder()
        val priorityBlocks = mutableListOf<String>()
        val secondaryBlocks = mutableListOf<String>()
        var inHeader = true
        var currentBlock: StringBuilder? = null
        var totalCharsRead = 0

        fun flushBlock() {
            val block = currentBlock?.toString()?.trimEnd() ?: return
            currentBlock = null
            if (block.isEmpty()) return
            val firstLine = block.substringBefore('\n')
            val isMain = firstLine.startsWith("\"main\"")
            val isRender = firstLine.startsWith("\"RenderThread\"") ||
                firstLine.contains("hwui", ignoreCase = true) ||
                firstLine.contains("Surface", ignoreCase = true) ||
                firstLine.contains("GPU", ignoreCase = true)
            val isBlockedOrApp = firstLine.contains("Blocked") ||
                block.contains("waiting to lock") ||
                block.contains("com.saurav.pixelmusic")

            when {
                isMain || isRender -> priorityBlocks.add(block)
                isBlockedOrApp && secondaryBlocks.size < 8 -> secondaryBlocks.add(block)
            }
        }

        stream.bufferedReader().use { reader ->
            while (totalCharsRead < MAX_RAW_ANR_READ_CHARS) {
                val line = reader.readLine() ?: break
                totalCharsRead += line.length + 1
                val isThreadStart = line.startsWith("\"") && line.contains("tid=")
                if (isThreadStart) {
                    inHeader = false
                    flushBlock()
                    currentBlock = StringBuilder(line).append('\n')
                } else if (inHeader) {
                    if (header.length < 3_500) {
                        header.append(line).append('\n')
                    }
                } else {
                    currentBlock?.let { block ->
                        if (block.length < 4_500) {
                            block.append(line).append('\n')
                        }
                    }
                }
            }
            flushBlock()
        }

        val result = StringBuilder(MAX_TRACE_CHARS)
        fun appendBounded(section: String) {
            if (result.length >= MAX_TRACE_CHARS) return
            val remaining = MAX_TRACE_CHARS - result.length
            if (section.length <= remaining) {
                result.append(section)
            } else {
                result.append(section.substring(0, remaining))
            }
        }

        appendBounded(header.toString().trimEnd())
        for (block in priorityBlocks) {
            appendBounded("\n\n")
            appendBounded(block)
        }
        for (block in secondaryBlocks) {
            if (result.length >= MAX_TRACE_CHARS - 256) break
            appendBounded("\n\n")
            appendBounded(block)
        }
        return result.toString().trim()
    }

    private fun formatTimestamp(epochMs: Long): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        return formatter.format(Date(epochMs))
    }
}

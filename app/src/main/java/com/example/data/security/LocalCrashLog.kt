package com.example.data.security

import android.content.Context
import android.os.Build
import com.example.BuildConfig
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Privacy-first, 100% offline crash recorder.
 * Writes ONLY technical crash diagnostics (timestamp, app version, Android API, stack trace)
 * to app-private filesDir/logs/last_crash.txt (excluded from cloud backup) with zero network
 * transmission. Redacts filesDir paths and SQL VALUES/query literals before saving.
 */
object LocalCrashLog {
    private const val LOGS_DIR = "logs"
    private const val CRASH_FILE = "last_crash.txt"
    private const val MAX_CHARS = 64 * 1024 // 65,536 UTF-16 characters (~64 KB ASCII)

    private val APP_FILES_PATH_REGEX = Regex("""/data/(?:user/\d+|data)/[^/\s]+/files(?:/[^\s'",;)\]]*)?""")
    private val SQL_INSERT_VALUES_REGEX = Regex("""(?i)\bINSERT\b[\s\S]*?\bVALUES\s*\([^)]*\)""")
    private val SQL_SELECT_WHERE_REGEX = Regex("""(?i)\bSELECT\b[^\n\r]{0,200}\bFROM\b[^\n\r]*""")
    private val SQL_QUOTED_BIND_REGEX = Regex("""'(?:[^']|'')*'""")

    @Volatile
    private var installed = false

    fun install(context: Context) {
        if (installed) return
        installed = true
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching { recordCrash(appContext, thread.name, throwable) }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun hasCrashReport(context: Context): Boolean = crashFile(context).let { it.exists() && it.length() > 0L }

    fun readCrashReport(context: Context): String? = runCatching {
        val file = crashFile(context)
        if (!file.exists()) return null
        file.readText(Charsets.UTF_8).take(MAX_CHARS)
    }.getOrNull()

    fun clearCrashReport(context: Context) {
        runCatching { crashFile(context).delete() }
    }

    internal fun formatReport(
        threadName: String,
        throwable: Throwable,
        nowMillis: Long = System.currentTimeMillis(),
        filesDirPath: String? = null
    ): String {
        val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date(nowMillis))
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        val sanitizedStack = sanitize(sw.toString(), filesDirPath)
        return buildString {
            appendLine("Chronicle ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("Android API ${Build.VERSION.SDK_INT} (${Build.MODEL})")
            appendLine("Time: $ts")
            appendLine("Thread: $threadName")
            appendLine("---")
            append(sanitizedStack)
        }.take(MAX_CHARS)
    }

    internal fun sanitize(raw: String, filesDirPath: String? = null): String {
        var out = APP_FILES_PATH_REGEX.replace(raw, "<filesDir>/<redacted>")
        if (!filesDirPath.isNullOrBlank()) {
            val dynamicFilesRegex = Regex(Regex.escape(filesDirPath) + """(?:/[^\s'",;)\]]*)?""")
            out = dynamicFilesRegex.replace(out, "<filesDir>/<redacted>")
        }
        out = SQL_INSERT_VALUES_REGEX.replace(out, "INSERT ... VALUES (<redacted>)")
        out = SQL_SELECT_WHERE_REGEX.replace(out) { match ->
            "SELECT ... FROM <redacted>"
        }
        // Only scrub quoted literals on lines containing SQL tokens so Kotlin/Java class names stay readable.
        out = out.lineSequence().joinToString("\n") { line ->
            if (line.contains("SQL", ignoreCase = true) || line.contains("VALUES", ignoreCase = true) ||
                line.contains("WHERE", ignoreCase = true)
            ) {
                SQL_QUOTED_BIND_REGEX.replace(line, "'<redacted>'")
            } else {
                line
            }
        }
        return out
    }

    private fun recordCrash(context: Context, threadName: String, throwable: Throwable) {
        val file = crashFile(context)
        file.parentFile?.let { if (!it.exists()) it.mkdirs() }
        file.writeText(
            formatReport(threadName, throwable, filesDirPath = context.filesDir.absolutePath),
            Charsets.UTF_8
        )
    }

    private fun crashFile(context: Context): File =
        File(File(context.filesDir, LOGS_DIR), CRASH_FILE)
}

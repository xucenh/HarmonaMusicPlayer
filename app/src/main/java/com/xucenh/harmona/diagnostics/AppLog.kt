package com.xucenh.harmona.diagnostics

import android.content.Context
import android.os.Build
import android.os.Process
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Persistent, crash-safe error log for Harmona.
 *
 * Entries are mirrored to logcat under the [LOGCAT_TAG] tag and appended to a size-capped file
 * in app-specific external storage (falling back to internal storage). The logger never throws:
 * a failure to write a log must not take down the app.
 */
object AppLog {
    const val LOGCAT_TAG = "Harmona"

    private const val LOG_DIR_NAME = "logs"
    private const val LOG_FILE_NAME = "harmona.log"
    private const val BACKUP_FILE_NAME = "$LOG_FILE_NAME.old"
    private const val PENDING_SHARE_FILE_NAME = "pending_share"
    private const val SHARED_LOG_DIR_NAME = "shared_logs"
    private const val MAX_LOG_BYTES = 512L * 1024L

    private val lock = Any()
    private val _pendingShare = MutableStateFlow(false)
    val pendingShare: StateFlow<Boolean> = _pendingShare.asStateFlow()
    @Volatile
    private var appContext: Context? = null
    @Volatile
    private var logDirectory: File? = null
    @Volatile
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        synchronized(lock) {
            if (initialized) return
            val app = context.applicationContext
            appContext = app
            logDirectory = resolveLogDirectory(app).also { dir ->
                _pendingShare.value = File(dir, PENDING_SHARE_FILE_NAME).isFile
            }
            initialized = true
        }
    }

    fun installCrashHandler(context: Context) {
        init(context)
        synchronized(lock) {
            val current = Thread.getDefaultUncaughtExceptionHandler()
            if (current is HarmonaUncaughtExceptionHandler) return
            Thread.setDefaultUncaughtExceptionHandler(
                HarmonaUncaughtExceptionHandler(context.applicationContext, current),
            )
        }
    }

    fun error(category: String, message: String, throwable: Throwable? = null) {
        write(Log.ERROR, category, message, throwable)
    }

    fun warn(category: String, message: String, throwable: Throwable? = null) {
        write(Log.WARN, category, message, throwable)
    }

    fun info(category: String, message: String) {
        write(Log.INFO, category, message, null)
    }

    fun read(context: Context): String = synchronized(lock) {
        readLocked(context.applicationContext)
    }

    fun prepareForSharing(context: Context): File? {
        val app = context.applicationContext
        synchronized(lock) {
            return try {
                val content = readLocked(app)
                val dir = File(app.cacheDir, SHARED_LOG_DIR_NAME)
                if (!dir.exists() && !dir.mkdirs()) {
                    Log.e(LOGCAT_TAG, "Failed to create shared log directory")
                    return null
                }
                val file = File(dir, LOG_FILE_NAME)
                val temp = File(dir, "$LOG_FILE_NAME.tmp")
                FileOutputStream(temp, false).use { it.write(content.toByteArray(Charsets.UTF_8)) }
                if (file.exists() && !file.delete()) {
                    temp.delete()
                    Log.e(LOGCAT_TAG, "Failed to replace shared log snapshot")
                    return null
                }
                if (!temp.renameTo(file)) {
                    temp.delete()
                    FileOutputStream(file, false).use { it.write(content.toByteArray(Charsets.UTF_8)) }
                }
                file
            } catch (e: Throwable) {
                Log.e(LOGCAT_TAG, "Failed to prepare log for sharing", e)
                null
            }
        }
    }

    fun clearPendingShare(context: Context) {
        synchronized(lock) {
            val dir = logDirectory ?: resolveLogDirectory(context.applicationContext).also {
                logDirectory = it
            }
            runCatching { File(dir, PENDING_SHARE_FILE_NAME).delete() }
                .onFailure { Log.e(LOGCAT_TAG, "Failed to clear pending log share marker", it) }
            _pendingShare.value = false
        }
    }

    fun clear(context: Context) {
        synchronized(lock) {
            val dir = logDirectory ?: resolveLogDirectory(context.applicationContext).also {
                logDirectory = it
            }
            runCatching {
                File(dir, LOG_FILE_NAME).delete()
                File(dir, BACKUP_FILE_NAME).delete()
                File(dir, PENDING_SHARE_FILE_NAME).delete()
            }.onFailure { Log.e(LOGCAT_TAG, "Failed to clear logs", it) }
            _pendingShare.value = false
        }
    }

    private fun readLocked(app: Context): String {
        val dir = logDirectory ?: resolveLogDirectory(app).also { logDirectory = it }
        return try {
            buildString {
                val backup = File(dir, BACKUP_FILE_NAME)
                if (backup.isFile) append(backup.readText(Charsets.UTF_8))
                val current = File(dir, LOG_FILE_NAME)
                if (current.isFile) append(current.readText(Charsets.UTF_8))
            }
        } catch (e: Throwable) {
            Log.e(LOGCAT_TAG, "Failed to read logs", e)
            ""
        }
    }

    private fun write(priority: Int, category: String, message: String, throwable: Throwable?) {
        val entry = buildEntry(priority, category, message, throwable)
        try {
            when (priority) {
                Log.ERROR -> Log.e(LOGCAT_TAG, "$category: $message", throwable)
                Log.WARN -> Log.w(LOGCAT_TAG, "$category: $message", throwable)
                else -> Log.i(LOGCAT_TAG, "$category: $message")
            }
        } catch (_: Throwable) {
            // Logcat is best-effort.
        }
        append(entry)
        if (priority >= Log.ERROR) markPendingShare()
    }

    private fun markPendingShare() {
        synchronized(lock) {
            val dir = logDirectory ?: return
            try {
                if (!dir.exists() && !dir.mkdirs()) return
                File(dir, PENDING_SHARE_FILE_NAME).writeText("error", Charsets.UTF_8)
                _pendingShare.value = true
            } catch (e: Throwable) {
                Log.e(LOGCAT_TAG, "Failed to mark pending log share", e)
            }
        }
    }

    private fun append(entry: String) {
        val dir = logDirectory ?: return
        synchronized(lock) {
            try {
                if (!dir.exists() && !dir.mkdirs()) return
                val file = File(dir, LOG_FILE_NAME)
                val bytes = entry.toByteArray(Charsets.UTF_8)
                if (file.isFile && file.length() + bytes.size > MAX_LOG_BYTES) {
                    val backup = File(dir, BACKUP_FILE_NAME)
                    backup.delete()
                    if (!file.renameTo(backup)) {
                        // Keep the old log if rotation failed; the file is capped on the next try.
                        backup.delete()
                    }
                }
                FileOutputStream(file, true).use { it.write(bytes) }
            } catch (_: Throwable) {
                // Never fail because diagnostics could not be written.
            }
        }
    }

    private fun buildEntry(
        priority: Int,
        category: String,
        message: String,
        throwable: Throwable?,
    ): String = buildString {
        val level = when (priority) {
            Log.ERROR -> 'E'
            Log.WARN -> 'W'
            else -> 'I'
        }
        append(formatTimestamp(System.currentTimeMillis()))
        append(' ')
        append(level)
        append('/')
        append(category)
        append(": ")
        append(message)
        append('\n')
        if (throwable != null) {
            append(throwable.stackTraceToString())
            if (!endsWith("\n")) append('\n')
        }
    }

    private fun formatTimestamp(timeMs: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date(timeMs))

    private fun resolveLogDirectory(context: Context): File {
        val external = try {
            context.getExternalFilesDir(null)?.let { File(it, LOG_DIR_NAME) }
        } catch (_: Throwable) {
            null
        }
        if (external != null && (external.exists() || external.mkdirs())) return external
        return File(context.filesDir, LOG_DIR_NAME)
    }

    private class HarmonaUncaughtExceptionHandler(
        private val context: Context,
        private val delegate: Thread.UncaughtExceptionHandler?,
    ) : Thread.UncaughtExceptionHandler {
        override fun uncaughtException(thread: Thread, throwable: Throwable) {
            try {
                AppLog.error(
                    category = "Crash",
                    message = buildCrashReport(thread),
                    throwable = throwable,
                )
            } catch (_: Throwable) {
                // Always delegate even if crash reporting fails.
            }
            if (delegate != null) {
                delegate.uncaughtException(thread, throwable)
            } else {
                Process.killProcess(Process.myPid())
                kotlin.system.exitProcess(10)
            }
        }

        @Suppress("DEPRECATION")
        private fun buildCrashReport(thread: Thread): String = buildString {
            append("FATAL EXCEPTION on thread ")
            append(thread.name)
            append('\n')
            append("Device: ")
            append(Build.MANUFACTURER)
            append(' ')
            append(Build.MODEL)
            append(" (Android ")
            append(Build.VERSION.RELEASE)
            append(", API ")
            append(Build.VERSION.SDK_INT)
            append(")\n")
            append("App: ")
            append(context.packageName)
            try {
                val info = context.packageManager.getPackageInfo(context.packageName, 0)
                append(" v")
                append(info.versionName)
                append(" (")
                append(info.versionCode)
                append(')')
            } catch (_: Throwable) {
                append(" vunknown")
            }
            append("\nPID: ")
            append(Process.myPid())
        }
    }
}

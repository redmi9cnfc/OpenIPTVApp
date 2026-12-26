package com.kraftplay.openiptv.util

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale

/**
 * Centralized application logger that forwards messages to Android's [Log]
 * and keeps an in-memory ring buffer (plus optional rolling file) so users
 * can export diagnostic logs from Settings.
 */
object AppLogger {
    private const val DEFAULT_TAG = "OpenIPTV"
    private const val MAX_MEMORY_ENTRIES = 500
    private const val MAX_LOG_FILE_BYTES = 512 * 1024L // 512 KB

    private val lock = Any()
    private val buffer = ArrayDeque<String>(MAX_MEMORY_ENTRIES)
    private val timestampFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)

    @Volatile
    private var logFile: File? = null

    @JvmStatic
    fun init(context: Context) {
        val dir = File(context.applicationContext.filesDir, "logs")
        if (!dir.exists()) dir.mkdirs()
        logFile = File(dir, "openiptv_diag.log")
    }

    @JvmStatic
    fun d(tag: String = DEFAULT_TAG, message: String) {
        Log.d(tag, message)
        record("D", tag, message, null)
    }

    @JvmStatic
    fun i(tag: String = DEFAULT_TAG, message: String) {
        Log.i(tag, message)
        record("I", tag, message, null)
    }

    @JvmStatic
    @JvmOverloads
    fun w(tag: String = DEFAULT_TAG, message: String, throwable: Throwable? = null) {
        if (throwable != null) Log.w(tag, message, throwable) else Log.w(tag, message)
        record("W", tag, message, throwable)
    }

    @JvmStatic
    @JvmOverloads
    fun e(tag: String = DEFAULT_TAG, message: String, throwable: Throwable? = null) {
        if (throwable != null) Log.e(tag, message, throwable) else Log.e(tag, message)
        record("E", tag, message, throwable)
    }

    @JvmStatic
    fun exportLogs(): String = synchronized(lock) {
        val file = logFile
        if (file != null && file.exists()) {
            runCatching { file.readText(Charsets.UTF_8) }.getOrNull()?.takeIf { it.isNotBlank() }
                ?: buffer.joinToString("\n")
        } else {
            buffer.joinToString("\n")
        }
    }

    @JvmStatic
    fun clearLogs() = synchronized(lock) {
        buffer.clear()
        runCatching { logFile?.writeText("", Charsets.UTF_8) }
    }

    private fun record(level: String, tag: String, message: String, throwable: Throwable?) {
        val line = buildString {
            synchronized(lock) {
                append(timestampFormat.format(Date()))
            }
            append(' ').append(level).append('/').append(tag).append(": ").append(message)
            if (throwable != null) {
                append('\n').append(Log.getStackTraceString(throwable).trimEnd())
            }
        }
        synchronized(lock) {
            if (buffer.size >= MAX_MEMORY_ENTRIES) {
                buffer.removeFirst()
            }
            buffer.addLast(line)
            val file = logFile ?: return
            runCatching {
                if (file.exists() && file.length() > MAX_LOG_FILE_BYTES) {
                    val tail = file.readLines(Charsets.UTF_8).takeLast(MAX_MEMORY_ENTRIES / 2)
                    file.writeText(tail.joinToString("\n") + "\n", Charsets.UTF_8)
                }
                file.appendText(line + "\n", Charsets.UTF_8)
            }
        }
    }
}

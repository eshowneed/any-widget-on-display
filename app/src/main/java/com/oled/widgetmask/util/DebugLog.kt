package com.oled.widgetmask.util

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

object DebugLog {
    private const val MAX_LINES = 400
    private val lines = ArrayDeque<String>(MAX_LINES)
    private val fmt = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US)
    private val ioExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "awod-debug-log").apply { isDaemon = true }
    }
    @Volatile private var writesSinceTrim = 0

    @Synchronized
    fun log(tag: String, msg: String) {
        val line = "${fmt.format(Date())} [$tag] $msg"
        if (lines.size >= MAX_LINES) lines.removeFirst()
        lines.addLast(line)
        // Best-effort async local file for bug reports; never block the UI thread.
        ioExecutor.execute {
            runCatching {
                val f = file()
                f.parentFile?.mkdirs()
                f.appendText(line + "\n")
                writesSinceTrim += 1
                if (writesSinceTrim >= 50) {
                    writesSinceTrim = 0
                    trimFile(f)
                }
            }
        }
    }

    @Synchronized
    fun dump(): String = if (lines.isEmpty()) "(no debug events yet)" else lines.joinToString("\n")

    @Synchronized
    fun clear() {
        lines.clear()
        writesSinceTrim = 0
        ioExecutor.execute { runCatching { file().delete() } }
    }

    private fun file(): File = File(appCacheDir(), "awod-debug.log")
    @Volatile private var cacheDir: File? = null
    fun init(context: Context) { cacheDir = context.applicationContext.cacheDir }
    private fun appCacheDir(): File = cacheDir ?: File(System.getProperty("java.io.tmpdir"), "awod")

    private fun trimFile(f: File) {
        runCatching {
            val l = f.readLines()
            if (l.size > MAX_LINES) f.writeText(l.takeLast(MAX_LINES).joinToString("\n") + "\n")
        }
    }
}

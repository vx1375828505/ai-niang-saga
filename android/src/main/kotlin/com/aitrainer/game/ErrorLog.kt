package com.aitrainer.game

import android.app.Activity
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import com.badlogic.gdx.ApplicationLogger
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 报错日志（需求 #17）。
 * - 记什么：闪退（没接住的异常）、libGDX 报的错、游戏里接住的错（比如音乐读不出），每次启动也记一行。
 *   每条带时间；启动行和导出文件开头带游戏版本、手机型号、安卓版本。
 * - 存哪：游戏私有目录 files/logs/error.log，超过 200KB 就把它改名成 error-old.log 重新记（最多约 400KB）。
 * - 导出：左上角「日志」→ 安卓 10 及以上存到「下载/AI训练师/」，再打开系统分享；
 *   安卓 7–9 存到 Android/data/com.aitrainer.game/files/，分享时直接发文字。
 */
class ErrorLog(private val activity: Activity) {
    private val dir = File(activity.filesDir, "logs").apply { mkdirs() }
    private val cur = File(dir, "error.log")
    private val old = File(dir, "error-old.log")

    val version: String = try {
        activity.packageManager.getPackageInfo(activity.packageName, 0).versionName ?: "?"
    } catch (e: Exception) {
        "?"
    }
    private val device = "${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"

    /** 启动时调用：接住所有闪退，并记一行启动信息 */
    fun install(tag: String = "启动") {
        synchronized(ErrorLog::class.java) {
            if (!handlerInstalled) {
                val prev = Thread.getDefaultUncaughtExceptionHandler()
                Thread.setDefaultUncaughtExceptionHandler { t, e ->
                    try {
                        write("闪退", "线程 ${t.name}", "", e)
                    } catch (_: Throwable) {
                    }
                    prev?.uncaughtException(t, e)
                }
                handlerInstalled = true
            }
        }
        write(tag, "v$version", device, null)
    }

    fun logError(where: String, error: Throwable? = null, detail: String = "") {
        write("报错", where, detail, error)
    }

    /** 把 libGDX 自己报的错也记进来，其余照旧交给原来的日志 */
    fun wrap(inner: ApplicationLogger): ApplicationLogger = object : ApplicationLogger {
        override fun log(tag: String, message: String) = inner.log(tag, message)
        override fun log(tag: String, message: String, exception: Throwable) = inner.log(tag, message, exception)
        override fun debug(tag: String, message: String) = inner.debug(tag, message)
        override fun debug(tag: String, message: String, exception: Throwable) = inner.debug(tag, message, exception)
        override fun error(tag: String, message: String) {
            inner.error(tag, message)
            write("报错", tag, message, null)
        }
        override fun error(tag: String, message: String, exception: Throwable) {
            inner.error(tag, message, exception)
            write("报错", tag, message, exception)
        }
    }

    @Synchronized
    private fun write(kind: String, where: String, detail: String, e: Throwable?) {
        try {
            if (cur.length() > MAX_BYTES) {
                old.delete()
                cur.renameTo(old)
            }
            val sb = StringBuilder()
            sb.append('[').append(now()).append("] ").append(kind)
            if (where.isNotBlank()) sb.append(" | ").append(where)
            if (detail.isNotBlank()) sb.append(" | ").append(detail)
            sb.append('\n')
            if (e != null) {
                val sw = StringWriter()
                e.printStackTrace(PrintWriter(sw))
                sw.toString().lineSequence().take(MAX_TRACE_LINES).forEach { sb.append("    ").append(it).append('\n') }
            }
            cur.appendText(sb.toString(), Charsets.UTF_8)
        } catch (_: Throwable) {
            // 记日志本身出错就算了，不能因为它让游戏闪退
        }
    }

    @Synchronized
    private fun fullText(): String {
        val sb = StringBuilder()
        sb.append("AI 训练师 报错日志\n")
        sb.append("游戏版本：v").append(version).append('\n')
        sb.append("手机：").append(device).append('\n')
        sb.append("导出时间：").append(now()).append("\n\n")
        if (old.exists()) sb.append(old.readText(Charsets.UTF_8))
        if (cur.exists()) sb.append(cur.readText(Charsets.UTF_8))
        return sb.toString()
    }

    fun exportLog() {
        val text = fullText()
        val name = "ai-trainer-log-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + ".txt"
        var uri: Uri? = null
        val where: String = try {
            if (Build.VERSION.SDK_INT >= 29) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                    put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/AI训练师")
                }
                val resolver = activity.contentResolver
                val u = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException(I18n.t("plat.noLocation"))
                resolver.openOutputStream(u)?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                    ?: throw IllegalStateException(I18n.t("plat.cantWrite"))
                uri = u
                I18n.t("log.saved", "${I18n.t("plat.downloads")}/AI训练师/$name")
            } else {
                val outDir = activity.getExternalFilesDir(null) ?: activity.filesDir
                File(outDir, name).writeText(text, Charsets.UTF_8)
                I18n.t("log.saved", "Android/data/${activity.packageName}/files/$name")
            }
        } catch (e: Throwable) {
            logError("导出日志", e)
            I18n.t("log.shareInstead")
        }

        activity.runOnUiThread {
            Toast.makeText(activity, where, Toast.LENGTH_LONG).show()
            try {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, I18n.t("log.subject"))
                    val u = uri
                    if (u != null) {
                        putExtra(Intent.EXTRA_STREAM, u)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    } else {
                        // 文字太长会发不出去，只发最后一段
                        putExtra(Intent.EXTRA_TEXT, text.takeLast(MAX_SHARE_CHARS))
                    }
                }
                activity.startActivity(Intent.createChooser(send, I18n.t("log.chooser")))
            } catch (e: Throwable) {
                logError("打开分享", e)
            }
        }
    }

    private fun now(): String = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())

    companion object {
        @Volatile
        private var handlerInstalled = false
        private const val MAX_BYTES = 200L * 1024
        private const val MAX_TRACE_LINES = 60
        private const val MAX_SHARE_CHARS = 60_000
    }
}

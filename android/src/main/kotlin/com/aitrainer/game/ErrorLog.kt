package com.aitrainer.game

import android.app.Activity
import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.system.Os
import android.system.OsConstants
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
 *   同时记录启动阶段（boot_state.txt）与最近一次闪退摘要（last_crash.txt），即使发生原生闪退或进入主界面前崩溃，
 *   下次打开片头页也能直接查看、复制和导出报错信息。
 * - 存哪：游戏私有目录 files/logs/error.log，超过 200KB 就把它改名成 error-old.log 重新记（最多约 400KB）。
 * - 导出：片头左上角或游戏左上角「日志」→ 安卓 10 及以上存到「下载/AI训练师/」，再打开系统分享；
 *   安卓 7–9 存到 Android/data/com.aitrainer.game/files/，分享时直接发文字。
 */
class ErrorLog(private val activity: Activity) {
    private val dir = File(activity.filesDir, "logs").apply { mkdirs() }
    private val cur = File(dir, "error.log")
    private val old = File(dir, "error-old.log")
    private val bootFile = File(dir, "boot_state.txt")
    private val crashFile = File(dir, "last_crash.txt")

    val version: String = try {
        activity.packageManager.getPackageInfo(activity.packageName, 0).versionName ?: "?"
    } catch (e: Exception) {
        "?"
    }
    private val pageSizeKb: Long = try {
        Os.sysconf(OsConstants._SC_PAGESIZE) / 1024L
    } catch (_: Throwable) {
        -1L
    }
    private val abis: String = Build.SUPPORTED_ABIS.joinToString(",")
    private val device = "${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}, ABI $abis, ${if (pageSizeKb > 0) "${pageSizeKb}KB页" else "页大小未知"})"

    /** 启动时调用：接住所有闪退，并记一行启动信息 */
    fun install(tag: String = "启动") {
        synchronized(ErrorLog::class.java) {
            if (!handlerInstalled) {
                val prev = Thread.getDefaultUncaughtExceptionHandler()
                val logDir = dir
                val crashOut = crashFile
                val bootIn = bootFile
                val ver = version
                val dev = device
                Thread.setDefaultUncaughtExceptionHandler { t, e ->
                    try {
                        write("闪退", "线程 ${t.name}", "", e)
                        val step = runCatching {
                            if (bootIn.exists()) bootIn.readLines(Charsets.UTF_8).firstOrNull()?.trim() else null
                        }.getOrNull() ?: "未知"
                        val sw = StringWriter()
                        e.printStackTrace(PrintWriter(sw))
                        val trace = sw.toString().lineSequence().take(28).joinToString("\n")
                        val summary = buildString {
                            append("版本：v").append(ver).append('\n')
                            append("设备：").append(dev).append('\n')
                            append("阶段：").append(step).append('\n')
                            append("线程：").append(t.name).append('\n')
                            append("时间：").append(now()).append('\n')
                            append("报错：").append(e.javaClass.name)
                            if (!e.message.isNullOrBlank()) append(": ").append(e.message)
                            append("\n\n").append(trace)
                        }
                        logDir.mkdirs()
                        crashOut.writeText(summary, Charsets.UTF_8)
                    } catch (_: Throwable) {
                    }
                    prev?.uncaughtException(t, e)
                }
                handlerInstalled = true
            }
        }
        write(tag, "v$version", device, null)
    }

    /** 记录启动阶段：即使发生 C/C++ 原生闪退或系统强杀，下次启动也能看到死在哪一步 */
    @Synchronized
    fun markBoot(step: String) {
        try {
            dir.mkdirs()
            bootFile.writeText("$step\n${now()}\n", Charsets.UTF_8)
            if (step == "ok" && crashFile.exists()) {
                crashFile.delete()
            }
        } catch (_: Throwable) {
        }
    }

    private fun readBootStep(): String? = try {
        if (bootFile.exists()) bootFile.readLines(Charsets.UTF_8).firstOrNull()?.trim()?.takeIf { it.isNotEmpty() } else null
    } catch (_: Throwable) {
        null
    }

    /** 检查上次启动是否闪退（Java 异常或进入主界面前的原生闪退/强杀）；无异常返回 null */
    fun pendingCrashReport(): String? {
        val javaCrash = try {
            if (crashFile.exists()) crashFile.readText(Charsets.UTF_8).trim().takeIf { it.isNotEmpty() } else null
        } catch (_: Throwable) {
            null
        }
        val step = readBootStep()
        val nativeOrSilentCrash = step != null && step != "ok" && step != "opening"
        if (javaCrash == null && !nativeOrSilentCrash) return null

        val exitInfo = historicalExitSummary()
        return buildString {
            if (javaCrash != null) {
                append(javaCrash)
            } else {
                append("版本：v").append(version).append('\n')
                append("设备：").append(device).append('\n')
                append("上次卡在阶段：").append(step).append('\n')
                append("说明：进入游戏时进程异常退出（可能是原生库、显卡或系统内存原因）。")
            }
            if (exitInfo.isNotBlank()) {
                append("\n\n【系统退出记录】\n").append(exitInfo)
            }
        }
    }

    fun clearCrashReport() {
        runCatching { crashFile.delete() }
        markBoot("opening")
    }

    fun copyToClipboard(text: String): Boolean = try {
        val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("AI训练师报错", text))
            true
        } else {
            false
        }
    } catch (_: Throwable) {
        false
    }

    private fun historicalExitSummary(): String {
        if (Build.VERSION.SDK_INT < 30) return ""
        return try {
            val am = activity.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return ""
            val list = am.getHistoricalProcessExitReasons(activity.packageName, 0, 3)
            if (list.isEmpty()) return ""
            list.take(2).joinToString("\n") { info ->
                val reasonName = when (info.reason) {
                    ApplicationExitInfo.REASON_CRASH -> "Java崩溃(CRASH)"
                    ApplicationExitInfo.REASON_CRASH_NATIVE -> "原生崩溃(CRASH_NATIVE)"
                    ApplicationExitInfo.REASON_ANR -> "卡死无响应(ANR)"
                    ApplicationExitInfo.REASON_LOW_MEMORY -> "内存不足被杀(LOW_MEMORY)"
                    ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "资源超限(EXCESSIVE_RESOURCE)"
                    ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "初始化失败(INIT_FAILURE)"
                    ApplicationExitInfo.REASON_SIGNALED -> "收到终止信号(SIGNALED)"
                    ApplicationExitInfo.REASON_EXIT_SELF -> "正常退出(EXIT_SELF)"
                    ApplicationExitInfo.REASON_USER_REQUESTED -> "用户关闭(USER_REQUESTED)"
                    else -> "原因码(${info.reason})"
                }
                val ts = SimpleDateFormat("MM-dd HH:mm:ss", Locale.US).format(Date(info.timestamp))
                val desc = info.description?.take(220)?.replace('\n', ' ') ?: ""
                val mem = if (info.rss > 0) " RSS=${info.rss / 1024}MB" else ""
                "[$ts] $reasonName status=${info.status}$mem" + if (desc.isNotBlank()) " | $desc" else ""
            }
        } catch (_: Throwable) {
            ""
        }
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
        sb.append("最近启动阶段：").append(readBootStep() ?: "无").append('\n')
        sb.append("导出时间：").append(now()).append("\n")
        val exits = historicalExitSummary()
        if (exits.isNotBlank()) {
            sb.append("\n【系统退出记录】\n").append(exits).append("\n")
        }
        sb.append('\n')
        if (old.exists()) sb.append(old.readText(Charsets.UTF_8))
        if (cur.exists()) sb.append(cur.readText(Charsets.UTF_8))
        return sb.toString()
    }

    private fun uiText(key: String, fallback: String, vararg args: Any?): String {
        var s = I18n.opt(key) ?: fallback
        args.forEachIndexed { i, a -> s = s.replace("{$i}", a?.toString() ?: "") }
        return s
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
                    ?: throw IllegalStateException(uiText("plat.noLocation", "找不到保存位置"))
                resolver.openOutputStream(u)?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                    ?: throw IllegalStateException(uiText("plat.cantWrite", "无法写入文件"))
                uri = u
                val downloads = uiText("plat.downloads", "下载")
                uiText("log.saved", "日志已保存到：{0}", "$downloads/AI训练师/$name")
            } else {
                val outDir = activity.getExternalFilesDir(null) ?: activity.filesDir
                File(outDir, name).writeText(text, Charsets.UTF_8)
                uiText("log.saved", "日志已保存到：{0}", "Android/data/${activity.packageName}/files/$name")
            }
        } catch (e: Throwable) {
            logError("导出日志", e)
            uiText("log.shareInstead", "正在打开分享发送日志")
        }

        activity.runOnUiThread {
            Toast.makeText(activity, where, Toast.LENGTH_LONG).show()
            try {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, uiText("log.subject", "AI训练师 报错日志"))
                    val u = uri
                    if (u != null) {
                        putExtra(Intent.EXTRA_STREAM, u)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    } else {
                        // 文字太长会发不出去，只发最后一段
                        putExtra(Intent.EXTRA_TEXT, text.takeLast(MAX_SHARE_CHARS))
                    }
                }
                activity.startActivity(Intent.createChooser(send, uiText("log.chooser", "发送报错日志")))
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

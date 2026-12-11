package com.aitrainer.game

import android.app.Activity
import android.content.ContentValues
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.backends.android.AndroidApplication
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * 安卓版的 GamePlatform：报错日志交给 ErrorLog，存档文件（需求 #18）在这里做。
 * - 保存：安卓 10+ 用 MediaStore 写到「下载/AI训练师/」（不用存储权限）；
 *   安卓 7–9 写到 Android/data/com.aitrainer.game/files/AI训练师/
 * - 读取：系统自带的选文件窗口（ACTION_OPEN_DOCUMENT），选中后读出文字交回游戏
 * - 存档出错都记进报错日志
 */
class AndroidPlatform(private val app: AndroidApplication, private val log: ErrorLog) : GamePlatform {
    private var pending: ((String?, String?) -> Unit)? = null

    init {
        app.addAndroidEventListener { requestCode, resultCode, data -> onPicked(requestCode, resultCode, data) }
    }

    override val appVersion: String get() = log.version

    override fun logError(where: String, error: Throwable?, detail: String) = log.logError(where, error, detail)

    override fun exportLog() = log.exportLog()

    override fun writeSave(fileName: String, text: String, onDone: (Boolean, String) -> Unit) {
        val bytes = text.toByteArray(Charsets.UTF_8)
        val (ok, msg) = try {
            if (Build.VERSION.SDK_INT >= 29) {
                writeDownloads(fileName, bytes)
                true to "下载/AI训练师/$fileName"
            } else {
                val dir = File(app.getExternalFilesDir(null) ?: app.filesDir, "AI训练师").apply { mkdirs() }
                File(dir, fileName).writeBytes(bytes)
                true to "Android/data/${app.packageName}/files/AI训练师/$fileName"
            }
        } catch (e: Throwable) {
            log.logError("保存存档", e, fileName)
            false to (e.message ?: e.javaClass.simpleName)
        }
        app.runOnUiThread {
            val tip = if (ok) "存档已保存到：$msg" else "存档没存成：$msg"
            Toast.makeText(app, tip, Toast.LENGTH_LONG).show()
        }
        onDone(ok, msg)
    }

    private fun writeDownloads(fileName: String, bytes: ByteArray) {
        val resolver = app.contentResolver
        fun insert(mime: String) = resolver.insert(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/AI训练师")
            }
        )
        // 个别手机不认 text/markdown，就退回通用类型，文件名后缀照样是 .md
        val first = try {
            insert("text/markdown")
        } catch (e: IllegalArgumentException) {
            null
        }
        val uri = first ?: insert("application/octet-stream") ?: throw IllegalStateException("系统没给出保存位置")
        resolver.openOutputStream(uri)?.use { it.write(bytes) } ?: throw IllegalStateException("打不开要写的文件")
    }

    override fun pickSave(onPicked: (String?, String?) -> Unit) {
        pending = onPicked
        app.runOnUiThread {
            try {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    // .md 在不同手机上类型不一样，干脆不限类型，读的时候再校验
                    type = "*/*"
                }
                app.startActivityForResult(intent, REQ_PICK)
            } catch (e: Throwable) {
                log.logError("打开选文件窗口", e)
                finish(null, "打不开选文件窗口")
            }
        }
    }

    /** 系统选文件窗口关掉后回到这里（主线程） */
    private fun onPicked(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode != REQ_PICK) return
        val uri = data?.data
        if (resultCode != Activity.RESULT_OK || uri == null) {
            finish(null, null)
            return
        }
        try {
            val input = app.contentResolver.openInputStream(uri) ?: throw IllegalStateException("打不开这个文件")
            val out = ByteArrayOutputStream()
            input.use {
                val buf = ByteArray(8192)
                while (true) {
                    val n = it.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    if (out.size() > SaveFile.MAX_BYTES) {
                        finish(null, "文件太大，不是存档文件")
                        return
                    }
                }
            }
            finish(out.toString("UTF-8"), null)
        } catch (e: Throwable) {
            log.logError("读取存档", e, uri.toString())
            finish(null, "这个文件读不出来")
        }
    }

    private fun finish(text: String?, error: String?) {
        val cb = pending ?: return
        pending = null
        Gdx.app.postRunnable { cb(text, error) }
    }

    companion object {
        private const val REQ_PICK = 7301
    }
}

package com.aitrainer.game

import android.app.Activity
import android.app.AlertDialog
import android.content.ContentValues
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.InputType
import android.widget.EditText
import android.widget.Toast
import com.aitrainer.game.director.AndroidCredentialStore
import com.aitrainer.game.director.CredentialStore
import com.aitrainer.game.director.DirectorHost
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

    override fun markBoot(step: String) = log.markBoot(step)

    override fun writeSave(fileName: String, text: String, onDone: (Boolean, String) -> Unit) {
        val bytes = text.toByteArray(Charsets.UTF_8)
        val (ok, msg) = try {
            if (Build.VERSION.SDK_INT >= 29) {
                writeDownloads(fileName, bytes)
                true to "${I18n.t("plat.downloads")}/AI训练师/$fileName"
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
            val tip = if (ok) I18n.t("plat.saved", msg) else I18n.t("save.fail", msg)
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
        val uri = first ?: insert("application/octet-stream") ?: throw IllegalStateException(I18n.t("plat.noLocation"))
        resolver.openOutputStream(uri)?.use { it.write(bytes) } ?: throw IllegalStateException(I18n.t("plat.cantWrite"))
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
                finish(null, I18n.t("plat.pickerFail"))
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
            val input = app.contentResolver.openInputStream(uri) ?: throw IllegalStateException(I18n.t("plat.unreadable"))
            val out = ByteArrayOutputStream()
            input.use {
                val buf = ByteArray(8192)
                while (true) {
                    val n = it.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    if (out.size() > SaveFile.MAX_BYTES) {
                        finish(null, I18n.t("plat.tooBig"))
                        return
                    }
                }
            }
            finish(out.toString("UTF-8"), null)
        } catch (e: Throwable) {
            log.logError("读取存档", e, uri.toString())
            finish(null, I18n.t("plat.unreadable"))
        }
    }

    private fun finish(text: String?, error: String?) {
        val cb = pending ?: return
        pending = null
        Gdx.app.postRunnable { cb(text, error) }
    }

    /**
     * AI 导演平台能力：凭据走 Keystore（[AndroidCredentialStore]），
     * 双日志/注册表快照放 app 私有目录 files/director（已排除备份），
     * 输入框用系统对话框；凭据输入为密码模式且永不预填、永不记录。
     */
    override fun directorHost(): DirectorHost = object : DirectorHost {
        override val credentialStore: CredentialStore = AndroidCredentialStore(app)
        override val storageDir: File = File(app.filesDir, "director")

        override fun promptText(
            title: String,
            hint: String,
            initial: String,
            password: Boolean,
            onDone: (String?) -> Unit
        ) {
            app.runOnUiThread {
                val input = EditText(app).apply {
                    this.hint = hint
                    inputType = if (password) {
                        InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                    } else {
                        InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
                    }
                    if (!password && initial.isNotEmpty()) {
                        setText(initial)
                        setSelection(initial.length)
                    }
                }
                AlertDialog.Builder(app)
                    .setTitle(title)
                    .setView(input)
                    .setPositiveButton(android.R.string.ok) { _, _ ->
                        val text = input.text?.toString()
                        Gdx.app.postRunnable { onDone(text) }
                    }
                    .setNegativeButton(android.R.string.cancel) { _, _ ->
                        Gdx.app.postRunnable { onDone(null) }
                    }
                    .setOnCancelListener { Gdx.app.postRunnable { onDone(null) } }
                    .show()
            }
        }
    }

    companion object {
        private const val REQ_PICK = 7301
    }
}

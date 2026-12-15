package com.aitrainer.game

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import android.widget.VideoView
import java.util.Locale

/** Separate portrait activity so the movie and game audio never play together. */
class OpeningActivity : Activity() {
    private lateinit var errorLog: ErrorLog
    private lateinit var movie: VideoView
    private var finished = false
    private var position = 0
    private var foreground = false
    private var ended = false
    private var holdingForReport = false

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        errorLog = ErrorLog(this)
        errorLog.install("片头")
        val pendingCrash = errorLog.pendingCrashReport()
        if (pendingCrash == null) {
            errorLog.markBoot("opening")
        }

        position = state?.getInt("position") ?: 0
        val prefs = getSharedPreferences("ai_trainer_save", MODE_PRIVATE)
        val lang = prefs.getString("lang", null) ?: Locale.getDefault().toLanguageTag()
        val chinese = lang.startsWith("zh")
        val traditional = listOf("Hant", "TW", "HK", "MO").any { lang.contains(it) }
        val mint = Color.rgb(111, 232, 209)
        val density = resources.displayMetrics.density
        fun dp(n: Int) = (density * n).toInt()
        val root = FrameLayout(this)
        root.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xff222143.toInt(), 0xff080f21.toInt(), 0xff14243c.toInt())
        )
        movie = VideoView(this)
        root.addView(movie, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
        val label = TextView(this).apply {
            text = if (chinese) if (traditional) "AI 娘物語" else "AI 娘物语" else "AI Niang Saga"
            textSize = 22f
            setTextColor(mint)
            letterSpacing = .12f
        }
        root.addView(
            label,
            FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
                bottomMargin = resources.displayMetrics.heightPixels / 9
            }
        )
        val logBtn = Button(this).apply {
            text = if (chinese) if (traditional) "日誌" else "日志" else "Log"
            setTextColor(0xffb1c4e2.toInt())
            textSize = 13f
            isAllCaps = false
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(0xb3151f36.toInt())
                setStroke(dp(1), 0xff48597d.toInt())
            }
            setOnClickListener { errorLog.exportLog() }
        }
        root.addView(
            logBtn,
            FrameLayout.LayoutParams(dp(64), dp(36), Gravity.TOP or Gravity.START).apply {
                topMargin = dp(48)
                marginStart = dp(18)
            }
        )
        val skip = Button(this).apply {
            text = if (chinese) if (traditional) "跳過  ›" else "跳过  ›" else "Skip  ›"
            setTextColor(Color.WHITE)
            isAllCaps = false
            background = GradientDrawable().apply {
                cornerRadius = dp(24).toFloat()
                setColor(0xe61a2542.toInt())
                setStroke(dp(1), mint)
            }
            setOnClickListener { enter() }
        }
        root.addView(
            skip,
            FrameLayout.LayoutParams(dp(94), dp(48), Gravity.TOP or Gravity.END).apply {
                topMargin = dp(42)
                marginEnd = dp(18)
            }
        )
        setContentView(root)
        movie.setOnPreparedListener { player ->
            val positionOnSlider = prefs.getFloat("musicVolume", AudioLevels.MUSIC_DEFAULT)
            val gain = if (prefs.getBoolean("music", true)) AudioLevels.musicGain(positionOnSlider) else 0f
            player.setVolume(gain, gain)
            if (position > 0) movie.seekTo(position)
            if (foreground && !finished && !holdingForReport) movie.start()
        }
        movie.setOnErrorListener { _, _, _ ->
            if (!holdingForReport) enter()
            true
        }
        movie.setOnCompletionListener {
            if (!holdingForReport) enter()
        }
        movie.setVideoURI(Uri.parse("android.resource://" + packageName + "/" + R.raw.opening))

        if (pendingCrash != null) {
            holdingForReport = true
            showCrashDialog(pendingCrash, chinese, dp(16))
        }
    }

    private fun showCrashDialog(report: String, chinese: Boolean, pad: Int) {
        val body = TextView(this).apply {
            text = report
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
            setPadding(pad, pad, pad, pad)
        }
        val scroll = ScrollView(this).apply { addView(body) }
        AlertDialog.Builder(this)
            .setTitle(if (chinese) "上次启动闪退了" else "Previous launch crashed")
            .setView(scroll)
            .setCancelable(false)
            .setPositiveButton(if (chinese) "复制报错" else "Copy") { _, _ ->
                val ok = errorLog.copyToClipboard(report)
                Toast.makeText(
                    this,
                    if (ok) (if (chinese) "已复制报错，直接粘贴发给开发者就行" else "Copied crash report")
                    else (if (chinese) "复制失败，请点导出日志或截图" else "Copy failed"),
                    Toast.LENGTH_LONG
                ).show()
                resumeAfterDialog()
            }
            .setNeutralButton(if (chinese) "导出日志" else "Export Log") { _, _ ->
                errorLog.exportLog()
                resumeAfterDialog()
            }
            .setNegativeButton(if (chinese) "关闭继续" else "Continue") { _, _ ->
                resumeAfterDialog()
            }
            .show()
    }

    private fun resumeAfterDialog() {
        errorLog.clearCrashReport()
        holdingForReport = false
        if (foreground && !finished) {
            runCatching { movie.start() }
        }
    }

    override fun onResume() {
        super.onResume()
        foreground = true
        if (holdingForReport) return
        if (ended) enter() else if (!finished) runCatching { movie.start() }
    }

    override fun onPause() {
        foreground = false
        if (!finished) {
            position = runCatching { movie.currentPosition }.getOrDefault(position).coerceAtLeast(position)
            runCatching { movie.pause() }
        }
        super.onPause()
    }

    override fun onSaveInstanceState(out: Bundle) {
        val current = runCatching { movie.currentPosition }.getOrDefault(position)
        out.putInt("position", maxOf(position, current))
        super.onSaveInstanceState(out)
    }

    private fun enter() {
        ended = true
        if (finished || !foreground || holdingForReport) return
        finished = true
        errorLog.markBoot("01:opening_enter")
        runCatching { movie.stopPlayback() }
        startActivity(Intent(this, AndroidLauncher::class.java))
        finish()
    }

    override fun onDestroy() {
        if (!finished) runCatching { movie.stopPlayback() }
        super.onDestroy()
    }
}

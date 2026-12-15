package com.aitrainer.game

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.VideoView
import java.util.Locale

/** Separate portrait activity so the movie and game audio never play together. */
class OpeningActivity : Activity() {
    private lateinit var movie: VideoView
    private var finished = false
    private var position = 0
    private var foreground = false
    private var ended = false

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        ErrorLog(this).install("片头")
        position = state?.getInt("position") ?: 0
        val prefs = getSharedPreferences("ai_trainer_save", MODE_PRIVATE)
        val lang = prefs.getString("lang",null) ?: Locale.getDefault().toLanguageTag()
        val chinese = lang.startsWith("zh")
        val traditional = listOf("Hant","TW","HK","MO").any { lang.contains(it) }
        val mint = Color.rgb(111,232,209)
        val density = resources.displayMetrics.density
        fun dp(n: Int) = (density*n).toInt()
        val root = FrameLayout(this)
        root.background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xff222143.toInt(),0xff080f21.toInt(),0xff14243c.toInt()))
        movie = VideoView(this)
        root.addView(movie,FrameLayout.LayoutParams(-1,-2,Gravity.CENTER))
        val label = TextView(this).apply {
            text = if (chinese) if (traditional) "AI 娘物語" else "AI 娘物语" else "AI Niang Saga"
            textSize = 22f
            setTextColor(mint)
            letterSpacing = .12f
        }
        root.addView(label,FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
            bottomMargin = resources.displayMetrics.heightPixels / 9
        })
        val skip = Button(this).apply {
            text = if (chinese) if (traditional) "跳過  ›" else "跳过  ›" else "Skip  ›"
            setTextColor(Color.WHITE)
            isAllCaps = false
            background = GradientDrawable().apply {
                cornerRadius = dp(24).toFloat()
                setColor(0xe61a2542.toInt())
                setStroke(dp(1),mint)
            }
            setOnClickListener { enter() }
        }
        root.addView(skip,FrameLayout.LayoutParams(dp(94),dp(48),Gravity.TOP or Gravity.END).apply {
            topMargin = dp(42)
            marginEnd = dp(18)
        })
        setContentView(root)
        movie.setOnPreparedListener { player ->
            val positionOnSlider = prefs.getFloat("musicVolume", AudioLevels.MUSIC_DEFAULT)
            val gain = if (prefs.getBoolean("music",true)) AudioLevels.musicGain(positionOnSlider) else 0f
            player.setVolume(gain,gain)
            if (position > 0) movie.seekTo(position)
            if (foreground && !finished) movie.start()
        }
        movie.setOnErrorListener { _,_,_ -> enter(); true }
        movie.setOnCompletionListener { enter() }
        movie.setVideoURI(Uri.parse("android.resource://" + packageName + "/" + R.raw.opening))
    }

    override fun onResume() {
        super.onResume()
        foreground = true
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
        out.putInt("position",maxOf(position,current))
        super.onSaveInstanceState(out)
    }

    private fun enter() {
        ended = true
        if (finished || !foreground) return
        finished = true
        runCatching { movie.stopPlayback() }
        startActivity(Intent(this, AndroidLauncher::class.java))
        finish()
    }

    override fun onDestroy() {
        if (!finished) runCatching { movie.stopPlayback() }
        super.onDestroy()
    }
}

package com.aitrainer.game

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import kotlin.math.sin

/** 野怪矢量绘制层：从 Wild 领域规则拆出，仅承担地图与战斗缩放绘制。 */
object WildRenderer {
    private val ink = Color.valueOf("241d40")
    private val visor = Color.valueOf("423866")
    private val scratchInk = Color()
    private val scratchVisor = Color()
    private val scratchBody = Color()
    private val scratchWhite = Color(Color.WHITE)

    internal fun flashTint(base: Color, flash: Float, out: Color = Color()): Color {
        val f = flash.coerceIn(0f, 0.90f)
        if (f <= 0.01f) return out.set(base)
        return out.set(base).lerp(Color.WHITE, f)
    }

    /** The same creature is drawn at map and battle scale, with independent appendage motion. */
    fun draw(s: ShapeRenderer, b: Wild.Beast, x: Float, floor: Float, r: Float, time: Float) =
        draw(s, b, x, floor, r, time, 0f)

    /** 战斗受击闪白沿用野怪自身矢量轮廓插值提亮，不覆盖圆形白遮罩且不改动既有美术。 */
    fun draw(s: ShapeRenderer, b: Wild.Beast, x: Float, floor: Float, r: Float, time: Float, flash: Float) {
        val f = flash.coerceIn(0f, 0.90f)
        val inkColor = flashTint(ink, f, scratchInk)
        val bodyColor = flashTint(b.color, f, scratchBody)
        val visorColor = flashTint(visor, f, scratchVisor)
        val eyeWhite = scratchWhite
        val beat = sin(time * 4 + b.x)
        val y = floor + r * (1.1f + beat * .09f)
        fun oval(dx: Float, dy: Float, w: Float, h: Float, color: Color) {
            s.color = color
            s.ellipse(x + (dx - w) * r, y + (dy - h) * r, 2 * w * r, 2 * h * r, 24)
        }
        fun point(dx: Float, dy: Float, w: Float, h: Float) {
            s.color = bodyColor
            s.triangle(x + (dx - w) * r, y + dy * r, x + (dx + w) * r, y + dy * r, x + dx * r, y + (dy + h) * r)
        }
        for (side in listOf(-1f, 1f)) {
            when (b.id) {
                "bug" -> {
                    oval(side * .79f, .3f + beat * .24f, .49f, .27f, eyeWhite)
                    oval(side * .5f, .87f, .13f, .27f, bodyColor)
                }
                "spam" -> oval(side * .79f, .38f, .32f, .39f, bodyColor)
                "ghost" -> point(side * .42f, -.41f, .37f, -.56f + beat * .1f)
                "miner" -> point(side * .49f, .32f, .3f, .78f)
                "flash" -> oval(side * .92f, beat * .31f, .36f, .15f, bodyColor)
                "leak" -> oval(side * .52f, -.54f, .14f, .37f + beat * .09f, bodyColor)
                "heat" -> point(side * .54f, .23f, .35f, .64f + beat * .16f)
            }
        }
        if (b.id == "heat" || b.id == "leak") point(0f, .4f, .6f, .86f + beat * .14f)
        oval(0f, 0f, .91f, .81f, inkColor)
        oval(0f, .05f, .83f, .73f, bodyColor)
        oval(0f, -.02f, .73f, .45f, visorColor)
        oval(0f, -.08f, .68f, .38f, inkColor)
        val eye = if (sin(time * 2.4f + b.y) > .985f) .035f else .18f
        if (b.id == "flash" || b.id == "miner") {
            oval(0f, 0f, .28f, eye * 1.5f, bodyColor)
            oval(.06f, .03f, .11f, eye * .7f, eyeWhite)
        } else for (side in listOf(-1f, 1f)) oval(side * .29f, 0f, .1f, eye, eyeWhite)
        oval(-.27f, .56f, .15f, .055f, eyeWhite)
        if (b.id == "flash") point(0f, .58f, .2f, .55f)
    }
}

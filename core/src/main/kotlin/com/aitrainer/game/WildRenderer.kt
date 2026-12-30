package com.aitrainer.game

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import kotlin.math.sin

/** 野怪矢量绘制层：从 Wild 领域规则拆出，仅承担地图与战斗缩放绘制。 */
object WildRenderer {
    private val ink = Color.valueOf("241d40")
    private val visor = Color.valueOf("423866")

    /** The same creature is drawn at map and battle scale, with independent appendage motion. */
    fun draw(s: ShapeRenderer, b: Wild.Beast, x: Float, floor: Float, r: Float, time: Float) {
        val beat = sin(time * 4 + b.x)
        val y = floor + r * (1.1f + beat * .09f)
        fun oval(dx: Float, dy: Float, w: Float, h: Float, color: Color) {
            s.color = color
            s.ellipse(x + (dx - w) * r, y + (dy - h) * r, 2 * w * r, 2 * h * r, 24)
        }
        fun point(dx: Float, dy: Float, w: Float, h: Float) {
            s.color = b.color
            s.triangle(x + (dx - w) * r, y + dy * r, x + (dx + w) * r, y + dy * r, x + dx * r, y + (dy + h) * r)
        }
        for (side in listOf(-1f, 1f)) {
            when (b.id) {
                "bug" -> {
                    oval(side * .79f, .3f + beat * .24f, .49f, .27f, Color.WHITE)
                    oval(side * .5f, .87f, .13f, .27f, b.color)
                }
                "spam" -> oval(side * .79f, .38f, .32f, .39f, b.color)
                "ghost" -> point(side * .42f, -.41f, .37f, -.56f + beat * .1f)
                "miner" -> point(side * .49f, .32f, .3f, .78f)
                "flash" -> oval(side * .92f, beat * .31f, .36f, .15f, b.color)
                "leak" -> oval(side * .52f, -.54f, .14f, .37f + beat * .09f, b.color)
                "heat" -> point(side * .54f, .23f, .35f, .64f + beat * .16f)
            }
        }
        if (b.id == "heat" || b.id == "leak") point(0f, .4f, .6f, .86f + beat * .14f)
        oval(0f, 0f, .91f, .81f, ink)
        oval(0f, .05f, .83f, .73f, b.color)
        oval(0f, -.02f, .73f, .45f, visor)
        oval(0f, -.08f, .68f, .38f, ink)
        val eye = if (sin(time * 2.4f + b.y) > .985f) .035f else .18f
        if (b.id == "flash" || b.id == "miner") {
            oval(0f, 0f, .28f, eye * 1.5f, b.color)
            oval(.06f, .03f, .11f, eye * .7f, Color.WHITE)
        } else for (side in listOf(-1f, 1f)) oval(side * .29f, 0f, .1f, eye, Color.WHITE)
        oval(-.27f, .56f, .15f, .055f, Color.WHITE)
        if (b.id == "flash") point(0f, .58f, .2f, .55f)
    }
}

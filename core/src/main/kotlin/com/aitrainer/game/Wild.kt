package com.aitrainer.game

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import kotlin.math.sin

/** Encounters are separate from the recruitable card pool. Only actual steps advance respawns. */
object Wild {
    data class Beast(val id: String, val x: Int, val y: Int, val type: String, val strength: Int,
                     val fx: String, val color: Color) {
        fun level(team: Int) = (team + strength - 2).coerceAtLeast(1)
    }

    val all = listOf(
        Beast("spam", 12, 18, "流量", 0, "wave", Color.valueOf("ff9063")),
        Beast("bug", 6, 17, "代码", 1, "cut", Color.valueOf("70e8aa")),
        Beast("ghost", 23, 28, "搜索", 2, "orbit", Color.valueOf("bf89ff")),
        Beast("miner", 18, 34, "代码", 3, "mesh", Color.valueOf("ffcb52")),
        Beast("flash", 16, 6, "多模态", 1, "star", Color.valueOf("ff86cd")),
        Beast("leak", 21, 12, "长文", 2, "pages", Color.valueOf("50d4ff")),
        Beast("heat", 2, 25, "流量", 3, "burst", Color.valueOf("ff594b"))
    )
    val byId = all.associateBy { it.id }

    class Field {
        private val wait = IntArray(all.size)
        var wins = 0
            private set
        fun step() { for (i in wait.indices) if (wait[i] > 0) wait[i]-- }
        fun available(b: Beast) = wait[all.indexOf(b)] == 0
        fun remaining(b: Beast) = wait[all.indexOf(b)]
        fun defeat(b: Beast) {
            if (!available(b)) return
            wait[all.indexOf(b)] = 24
            wins = minOf(1_000_000, wins + 1)
        }
        fun encode() = "$wins," + wait.joinToString(",")
        fun restore(data: String) {
            val values = data.split(',')
            wins = (values.first().toIntOrNull() ?: 0).coerceIn(0, 1_000_000)
            for (i in wait.indices) wait[i] = (values.getOrNull(i+1)?.toIntOrNull() ?: 0).coerceIn(0, 24)
        }
    }

    private val ink = Color.valueOf("241d40")
    private val visor = Color.valueOf("423866")

    /** The same creature is drawn at map and battle scale, with independent appendage motion. */
    fun draw(s: ShapeRenderer, b: Beast, x: Float, floor: Float, r: Float, time: Float) {
        val beat = sin(time * 4 + b.x)
        val y = floor + r * (1.1f + beat * .09f)
        fun oval(dx: Float, dy: Float, w: Float, h: Float, color: Color) {
            s.color = color
            s.ellipse(x + (dx - w)*r, y + (dy - h)*r, 2*w*r, 2*h*r, 24)
        }
        fun point(dx: Float, dy: Float, w: Float, h: Float) {
            s.color = b.color
            s.triangle(x+(dx-w)*r,y+dy*r,x+(dx+w)*r,y+dy*r,x+dx*r,y+(dy+h)*r)
        }
        for (side in listOf(-1f, 1f)) {
            when (b.id) {
                "bug" -> {
                    oval(side*.79f, .3f+beat*.24f, .49f, .27f, Color.WHITE)
                    oval(side*.5f, .87f, .13f, .27f, b.color)
                }
                "spam" -> oval(side*.79f, .38f, .32f, .39f, b.color)
                "ghost" -> point(side*.42f, -.41f, .37f, -.56f+beat*.1f)
                "miner" -> point(side*.49f,.32f,.3f,.78f)
                "flash" -> oval(side*.92f, beat*.31f, .36f, .15f, b.color)
                "leak" -> oval(side*.52f, -.54f, .14f, .37f+beat*.09f, b.color)
                "heat" -> point(side*.54f, .23f,.35f,.64f+beat*.16f)
            }
        }
        if (b.id == "heat" || b.id == "leak") point(0f,.4f,.6f,.86f+beat*.14f)
        oval(0f,0f,.91f,.81f,ink)
        oval(0f,.05f,.83f,.73f,b.color)
        oval(0f,-.02f,.73f,.45f,visor)
        oval(0f,-.08f,.68f,.38f,ink)
        val eye = if (sin(time*2.4f + b.y) > .985f) .035f else .18f
        if (b.id == "flash" || b.id == "miner") {
            oval(0f,0f,.28f,eye*1.5f,b.color)
            oval(.06f,.03f,.11f,eye*.7f,Color.WHITE)
        } else for (side in listOf(-1f, 1f)) oval(side*.29f,0f,.1f,eye,Color.WHITE)
        oval(-.27f,.56f,.15f,.055f,Color.WHITE)
        if (b.id == "flash") point(0f,.58f,.2f,.55f)
    }
}

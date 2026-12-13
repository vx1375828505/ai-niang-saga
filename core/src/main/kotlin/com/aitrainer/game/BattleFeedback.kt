package com.aitrainer.game

import com.aitrainer.game.battle.*
import com.badlogic.gdx.graphics.Color
import kotlin.math.sin

/** Short-lived readings on the two visible combatants. These can outlive the casting pose. */
internal class BattleFeedback {
    data class Reading(val beat: Beat, val strike: Int, val mark: String?, val label: String, var age: Float = 0f) {
        val foe = beat.targetSide == Side.FOE
        val numeric = beat.kind == BeatKind.DAMAGE || beat.kind == BeatKind.HEAL || beat.kind == BeatKind.REVIVE
        val progress get() = (age/.62f).coerceIn(0f,1f)
        val opacity get() = (1f-progress*progress).coerceIn(0f,1f)
        val x get() = if (numeric) (if (foe) 148f else 89f) else (if (foe) 226f else 42f)
        val y get() = (if (numeric) (if (foe) 342f else 280f) else (if (foe) 298f else 238f)) + progress*19f
    }

    val readings = mutableListOf<Reading>()
    fun tick(dt: Float) {
        for (r in readings) r.age += dt
        readings.removeAll { it.age >= .62f }
    }

    fun push(b: Beat, strike: Int, localize: (String) -> String) {
        val mark = when (b.kind) {
            BeatKind.DAMAGE -> if (strike>1) "spark" else null
            BeatKind.HEAL -> if (b.amount>0) "heal" else return
            BeatKind.REVIVE -> "phoenix"
            BeatKind.SHIELD_UP -> "shield"
            BeatKind.SHIELD_BREAK -> "crack"
            BeatKind.BUFF -> "rays"
            BeatKind.DEBUFF -> "rift"
            BeatKind.MISS -> "smoke"
            BeatKind.SILENCE -> "echo"
            BeatKind.STATUS -> if ("ban" in b.tags) "lock" else return
        }
        val text = when (b.kind) {
            BeatKind.DAMAGE -> "-${b.amount}" + if (strike>1) "   $strike "+localize("beat.combo") else ""
            BeatKind.HEAL, BeatKind.REVIVE -> "+${b.amount}"
            else -> localize("beat."+b.kind.name)
        }
        val next = Reading(b,strike,mark,text)
        // Retire the preceding value in this lane. A shield and a hit use different lanes.
        readings.removeAll { it.foe==next.foe && it.numeric==next.numeric }
        readings.add(next)
    }

    private val ink = Color()
    fun draw(hud: Hud, soft: Boolean) {
        for (r in readings) {
            val color = when (r.beat.kind) {
                BeatKind.HEAL, BeatKind.REVIVE, BeatKind.BUFF, BeatKind.SHIELD_UP -> hud.mint
                BeatKind.DAMAGE -> if (r.foe) hud.amber else hud.coral
                BeatKind.MISS -> Color.WHITE
                else -> hud.coral
            }
            val pop = sin(3.14159f*(r.progress*3f).coerceAtMost(1f))
            val size = (if (r.numeric) 14f else 10.5f) + pop*(if (soft) 1f else 2f)
            val width = if (r.numeric) 68f else 60f
            val x = r.x-width/2
            ink.set(hud.deep).a = r.opacity
            hud.label(r.label,x,r.y-1.2f,width,ink,size)
            hud.label(r.label,x+.6f,r.y+.6f,width,ink,size)
            ink.set(color).a = r.opacity
            hud.label(r.label,x,r.y,width,ink,size)
        }
    }
}

package com.aitrainer.game

import com.badlogic.gdx.graphics.Color
import kotlin.math.*

/** One cast at a time. Contact precedes recovery, even when the hit ends the battle. */
class SkillFx(val move: Market.Move, val tint: Color, val enemy: Boolean, val damage: Int,
              val impact: () -> Unit, val finish: () -> Unit, val signature: String? = null,
              val actor: String? = signature, val skill: String = "signature", val rank: Int = 0) {
    var time = 0f
        private set
    val duration = if (signature == null) .86f else 1.38f
    val dir = if (enemy) -1f else 1f
    val source = if (enemy) 196f else 74f
    val target = if (enemy) 74f else 196f
    val hit get() = ((time - .62f) / .38f).coerceIn(0f, 1f)
    fun advance(dt: Float): Boolean {
        val before = time
        time = min(1f, time + dt / duration)
        if (before < .62f && time >= .62f) impact()
        return time >= 1f
    }

    fun offset(isEnemy: Boolean,soft: Boolean = true): Float {
        if (enemy != isEnemy) return if (damage == 0) 0f else dir * (if(soft) 3f else 6f) * sin(hit*3.14159f)
        val lunge = if (move.fx == "cut") 13f else if (move.fx == "wave") 5f else 8f
        return dir * (if (soft) .66f else 1f) * (lunge*sin(((time-.2f)/.72f).coerceIn(0f,1f)*3.14159f) -
            3f*sin(min(time/.22f,1f)*3.14159f))
    }

}

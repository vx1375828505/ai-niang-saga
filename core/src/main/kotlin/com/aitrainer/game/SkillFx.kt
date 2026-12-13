package com.aitrainer.game

import com.aitrainer.game.battle.*
import com.badlogic.gdx.graphics.Color
import kotlin.math.*

/** A single wind-up. Extra impacts extend the contact phase without slowing the first strike. */
class SkillFx(val move: Market.Move, val tint: Color, val enemy: Boolean, val damage: Int,
              val impact: () -> Unit, val finish: () -> Unit, val signature: String? = null,
              val actor: String? = signature, val skill: String = "signature", val rank: Int = 0) {
    companion object {
        const val CONTACT = .62f
        private const val SPACING = .155f

        /** The engine owns the result. Presentation only consumes its ordered events. */
        internal fun fromCast(c: Cast, result: BattleResult, move: Market.Move, color: Color,
                              show: (Beat,Int) -> Unit, impact: () -> Unit, finish: () -> Unit): SkillFx? {
            if (c.banned) return null
            val enemy = c.side == Side.FOE
            val fx = SkillFx(move,color,enemy,c.damage,impact,finish,
                if (c.skillId=="signature") c.actorId else null,c.actorId,c.skillId,c.modelTier)
            val events = result.beatsOf(c.castId,Phase.IMPACT).sortedBy { it.index }.distinctBy { it.index }
            fx.selfDirected = events.isNotEmpty() && events.all { it.targetSide == c.side }
            val groups = mutableListOf(mutableListOf<Beat>())
            var hasDamage = false
            for (b in events) {
                if (b.kind == BeatKind.DAMAGE) {
                    if (hasDamage) groups.add(mutableListOf())
                    hasDamage = true
                }
                groups.last().add(b)
            }
            fx.groups = groups
            fx.onBeat = show
            return fx
        }
    }

    private var groups: List<List<Beat>> = listOf(emptyList())
    private var onBeat: (Beat,Int) -> Unit = { _,_ -> }
    var selfDirected = false
        private set
    private var elapsed = 0f
    private var nextContact = 0
    var time = 0f
        private set
    private val base = if (signature == null) .86f else 1.38f
    val duration get() = base + (groups.size-1)*SPACING
    internal val contacts get() = groups.size
    // Map the longer series back to the original renderer's [CONTACT,1] recovery.
    private val recovery get() = duration - base*CONTACT
    internal fun contactAt(index: Int) = CONTACT + index*SPACING*(1f-CONTACT)/recovery
    val dir = if (enemy) -1f else 1f
    val source = if (enemy) 196f else 74f
    val target = if (enemy) 74f else 196f
    val hit get() = ((time-CONTACT)/(1f-CONTACT)).coerceIn(0f,1f)
    val recoil: Float get() {
        if (nextContact==0 || damage<=0) return 0f
        val span = if (nextContact<contacts) SPACING else base*(1f-CONTACT)
        return ((elapsed-base*CONTACT-(nextContact-1)*SPACING)/span).coerceIn(0f,1f)
    }

    fun advance(dt: Float): Boolean {
        elapsed = min(duration,elapsed+dt)
        val sinceContact = elapsed-base*CONTACT
        time = when {
            elapsed>=duration -> 1f
            sinceContact<0f -> elapsed/base
            else -> CONTACT+sinceContact*(1f-CONTACT)/recovery
        }
        while (nextContact < contacts && time >= contactAt(nextContact)) {
            val index = nextContact++
            for (beat in groups[index]) onBeat(beat,index+1)
            if (nextContact == contacts) impact()
        }
        return elapsed>=duration
    }

    fun offset(isEnemy: Boolean,soft: Boolean = true): Float {
        if (enemy != isEnemy) return dir * (if (soft) 3f else 6f) * sin(recoil*3.14159f)
        val lunge = if (move.fx == "cut") 13f else if (move.fx == "wave") 5f else 8f
        return dir * (if (soft) .66f else 1f) * (lunge*sin(((time-.2f)/.72f).coerceIn(0f,1f)*3.14159f) -
            3f*sin(min(time/.22f,1f)*3.14159f))
    }
}

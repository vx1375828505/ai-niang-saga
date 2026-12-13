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
            for (beat in groups[index]) {
                // 拆拍仍逐拍触发受击与声音，飘字只计真实命中。
                val strike = if ("seg" in beat.tags || "combo" in beat.tags) beat.hit + 1 else index + 1
                onBeat(beat, strike)
            }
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

// #33 的 Beat 尚无 hit，且不产生 seg / combo。与 #35 一起编译时优先使用引擎成员。
// 等 main 含有 #35 即可删除这个兼容扩展。
@Suppress("EXTENSION_SHADOWED_BY_MEMBER")
private val Beat.hit: Int get() = 0

/** 按结算顺序播放剩余 Cast。反击与主动招可同名，只有 castId 能区分它们。 */
internal fun BattleResult.playFollowUps(
    phase: (Int, Phase) -> Unit,
    animate: (Cast, done: () -> Unit) -> Unit,
    complete: () -> Unit
) {
    val played = playerCast?.castId
    val remaining = casts.filter { it.castId != played }.iterator()
    fun next() {
        while (remaining.hasNext()) {
            val c = remaining.next()
            val id = c.castId
            phase(id, Phase.START)
            val interrupted = beatsOf(id, Phase.IMPACT).any { it.kind == BeatKind.MISS && "parried" in it.tags }
            if (interrupted || c.banned) {
                // 被打断的一招只有 MISS 提示，不创建动作与出招音效。
                if (interrupted) phase(id, Phase.IMPACT)
                phase(id, Phase.AFTER)
                continue
            }
            animate(c) {
                phase(id, Phase.AFTER)
                next()
            }
            return
        }
        complete()
    }
    next()
}

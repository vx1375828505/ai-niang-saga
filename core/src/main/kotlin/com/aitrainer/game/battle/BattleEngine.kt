package com.aitrainer.game.battle

import com.aitrainer.game.MarketMoment
import com.aitrainer.game.Support
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * 先结算，后演出。选招那一刻把整回合算完：我方出招、敌方回击、回合末辅助与 Boss 机制、预算用尽。
 * 引擎持有战斗随机数；调用顺序与旧版 AiTrainerGame 完全一致，同一个种子得到同样的伤害和费用。
 * 试招只用 [SkillSheet]，不进引擎，不消耗随机数。
 */
class BattleEngine(private val rules: BattleRules, private val random: Random) {

    data class Settlement(val result: BattleResult, val after: BattleState)

    /** 玩家选好一招。batchTimes / batchFee 只在批量专属技时给出；tactic 是主线首招的现场战术。 */
    data class PlayerMove(
        val sheet: SkillSheet,
        val batchTimes: Long? = null,
        val batchFee: Long? = null,
        val tactic: MarketMoment.Tactic? = null
    )

    /** 敌方下一招的意图（开战和每回合末各选一次）。 */
    fun planReply(foe: Fighter, recovery: Boolean, turn: Int): Int {
        val moves = foe.skills
        if (moves.isEmpty()) return 0
        val count = moves.size - if (moves.last().id == "signature") 1 else 0
        val choices = (0 until count).filter {
            moves[it].pw > 0 || (!recovery && turn > 0 && moves[it].eff != "miss")
        }
        return choices.randomOrNull(random) ?: 0
    }

    /** 我方出招一回合。budgetLeft = 本集还能花的钱（纳美元），扣费后 ≤ 0 即预算用尽。 */
    fun settleMove(state: BattleState, move: PlayerMove, budgetLeft: Long): Settlement =
        Work(state).run { playerTurn(move, budgetLeft) }

    /** 我方不出招（喝饮料等）时只结算敌方回击和回合末。 */
    fun settleReply(state: BattleState, counter: Float = 1f): Settlement =
        Work(state).run {
            reply(counter)
            finish(downCheck = true)
        }

    private inner class Work(start: BattleState) {
        val party = start.party.toMutableList()
        var active = start.active
        var foe = start.foe
        val bossId = start.bossId
        val mech = start.mech
        var bossBack = start.bossBack
        val sideFight = start.sideFight
        val turnAtStart = start.turn
        var turn = start.turn
        var intent = start.intent
        var focused = start.focused
        var guarded = start.guarded
        var exposed = start.exposed
        var shield = start.shield
        var recovery = start.recovery
        var lastMove = start.lastMove

        val casts = mutableListOf<Cast>()
        val beats = mutableListOf<Beat>()
        val log = mutableListOf<LogLine>()
        var outcome = Outcome.CONTINUE

        val me get() = party[active]
        fun supports() = party.filter { it.hp > 0 && it.id in Support.ids }.map { it.id }.toSet()
        fun dangerous() = turn % 3 == 2

        fun beat(castId: Int, phase: Phase, actor: String, targetSide: Side, kind: BeatKind,
                 amount: Int, before: Int, after: Int, vararg tags: String) {
            val target = if (targetSide == Side.FOE) foe.id else me.id
            beats += Beat(beats.size, castId, phase, actor, target, targetSide, kind, amount, before, after, tags.toSet())
        }

        fun setMe(f: Fighter) { party[active] = f }

        /** 旧版公式：训练师指挥加成（我方打出 ×1.4，挨打 ×0.65），带一点随机。0 威力不掷骰。 */
        fun calcDmg(pw: Int, src: Fighter, tgt: Fighter, allyAttacks: Boolean): Int {
            if (pw <= 0) return 0
            var d = pw * (src.atk.toFloat() / max(10, tgt.df)) * rules.dmgFactor * rules.typeMul(src.type, tgt.type)
            d *= 0.9f + random.nextFloat() * 0.16f
            d *= if (allyAttacks) 1.4f else 0.65f
            return max(1, d.roundToInt())
        }

        fun playerTurn(move: PlayerMove, budgetLeft: Long): Settlement {
            val sheet = move.sheet
            val castId = casts.size
            if (me.status == "ban") {
                casts += Cast(castId, Side.PLAYER, me.id, sheet.skillId, sheet.tier, sheet.techniqueTier,
                    sheet.effort, sheet.effect, null, banned = true)
                beat(castId, Phase.START, me.id, Side.PLAYER, BeatKind.STATUS, 0, me.hp, me.hp, "ban.clear")
                setMe(me.copy(status = null))
                log += LogLine(castId, "banned", me.id)
                reply(1f)
                return finish(downCheck = true)
            }

            val amount = move.batchFee ?: sheet.unitFee
            val charge = Charge(me.id, sheet.skillId, amount, sheet.local, move.batchTimes ?: 1L)
            if (amount >= budgetLeft) {
                casts += Cast(castId, Side.PLAYER, me.id, sheet.skillId, sheet.tier, sheet.techniqueTier,
                    sheet.effort, sheet.effect, charge)
                outcome = Outcome.BUDGET_END
                return done()
            }

            val effect = sheet.effect
            val id = me.id
            val bonus = when (effect) {
                "open" -> if (turn == 0) 1.4f else 1f
                "clutch" -> if (me.hp * 2 <= me.hpMax) 1.5f else 1f
                "press" -> if (foe.hp * 2 > foe.hpMax) 1.3f else 1f
                "counter" -> if (dangerous()) 1.35f else 1f
                "finish", "finale" -> if (foe.hp * 2 <= foe.hpMax) 1.45f else 1f
                "chain" -> if (lastMove.isNotEmpty() && lastMove != "$id.${sheet.skillId}") 1.22f else 1f
                else -> 1f
            }
            val boost = Support.bonus(supports(), turn, sheet.image, sheet.effort, id in rules.domestic)
            val shielded = shield && effect != "pierce"
            val dmg = (calcDmg(sheet.power, me, foe, true) * sheet.scale * bonus * (1f + boost) *
                (if (shielded) .65f else 1f) * (if (move.batchFee != null) 1.25f else 1f) * (move.tactic?.power ?: 1f) *
                (if (focused) 1.3f else 1f) * (if (exposed) 1.2f else 1f)).roundToInt()
            casts += Cast(castId, Side.PLAYER, id, sheet.skillId, sheet.tier, sheet.techniqueTier,
                sheet.effort, effect, charge, dmg, boost)

            if (shield) beat(castId, Phase.START, id, Side.FOE, BeatKind.SHIELD_BREAK, 0, foe.hp, foe.hp,
                *(if (shielded) arrayOf(effect) else arrayOf(effect, "pierce")))
            shield = false
            focused = effect == "focus" || effect == "brace"
            exposed = effect == "break" || effect == "finale"
            guarded = effect == "guard" || effect == "brace"
            lastMove = "$id.${sheet.skillId}"

            if (effect == "mend") {
                val healed = min(me.hpMax, me.hp + max(1, me.hpMax * 8 / 100))
                beat(castId, Phase.IMPACT, id, Side.PLAYER, BeatKind.HEAL, healed - me.hp, me.hp, healed, effect)
                setMe(me.copy(hp = healed))
            }
            val left = max(0, foe.hp - dmg)
            beat(castId, Phase.IMPACT, id, Side.FOE, BeatKind.DAMAGE, dmg, foe.hp, left, effect)
            foe = foe.copy(hp = left)
            if (focused) beat(castId, Phase.IMPACT, id, Side.PLAYER, BeatKind.BUFF, 0, me.hp, me.hp, effect, "focus")
            if (guarded) beat(castId, Phase.IMPACT, id, Side.PLAYER, BeatKind.SHIELD_UP, 0, me.hp, me.hp, effect, "guard")
            if (exposed) beat(castId, Phase.IMPACT, id, Side.FOE, BeatKind.DEBUFF, 0, foe.hp, foe.hp, effect, "exposed")

            if (foe.hp <= 0) {
                if (mech == "comeback" && !bossBack) {
                    bossBack = true
                    beat(castId, Phase.AFTER, foe.id, Side.FOE, BeatKind.REVIVE, foe.hpMax, 0, foe.hpMax, "comeback")
                    foe = foe.copy(hp = foe.hpMax)
                    log += LogLine(castId, "comeback", bossId)
                    outcome = Outcome.BOSS_COMEBACK
                    endTurn()
                    return done()
                }
                outcome = Outcome.FOE_DOWN
                return done()
            }
            if (move.tactic == MarketMoment.Tactic.PAUSE) {
                guarded = false
                log += LogLine(castId, "paused")
                endTurn()
                return done()
            }
            reply(move.tactic?.counter ?: 1f)
            return finish(downCheck = true)
        }

        /** 敌方回击：辅助沉默、Boss 忙碌、出招三选一，之后回合末。 */
        fun reply(counter: Float) {
            if (Support.silence(supports(), turn)) {
                guarded = false
                log += LogLine(-1, "silenced", "unisound")
                beat(-1, Phase.TURN_END, "unisound", Side.FOE, BeatKind.SILENCE, 0, foe.hp, foe.hp, "unisound")
                endTurn()
                return
            }
            if (mech == "busy" && random.nextFloat() < 0.3f) {
                log += LogLine(-1, "busy", foe.id)
                beat(-1, Phase.TURN_END, foe.id, Side.FOE, BeatKind.MISS, 0, foe.hp, foe.hp, "busy")
                endTurn()
                return
            }
            val castId = casts.size
            val sk = foe.skills[intent]
            recovery = sk.pw == 0
            val power = (if (dangerous()) 1.35f else 1f) * (if (sideFight && bossId != null) 1.25f else 1f)
            var dmg = (calcDmg(sk.pw, foe, me, false) * counter * power).roundToInt()
            val accused = mech == "distill" && me.id in rules.accused
            if (accused) dmg = (dmg * 1.5f).roundToInt()
            val blocked = guarded
            if (guarded) dmg = (dmg * .55f).roundToInt()
            guarded = false
            val effect = when {
                sk.pw == 0 && sk.eff == "heal" -> "heal"
                sk.pw == 0 -> "guard"
                else -> "hit"
            }
            casts += Cast(castId, Side.FOE, foe.id, sk.id, 0, null, 0, effect, null, dmg)
            if (sk.pw == 0) {
                if (sk.eff == "heal") {
                    val healed = min(foe.hpMax, foe.hp + max(1, foe.hpMax / 10))
                    beat(castId, Phase.IMPACT, foe.id, Side.FOE, BeatKind.HEAL, healed - foe.hp, foe.hp, healed, "heal")
                    foe = foe.copy(hp = healed)
                } else {
                    shield = true
                    beat(castId, Phase.IMPACT, foe.id, Side.FOE, BeatKind.SHIELD_UP, 0, foe.hp, foe.hp, "guard")
                }
            } else {
                if (blocked) beat(castId, Phase.IMPACT, foe.id, Side.PLAYER, BeatKind.SHIELD_BREAK, 0, me.hp, me.hp, "guard")
                val left = max(0, me.hp - dmg)
                beat(castId, Phase.IMPACT, foe.id, Side.PLAYER, BeatKind.DAMAGE, dmg, me.hp, left,
                    *(if (accused) arrayOf("hit", "distill") else arrayOf("hit")))
                setMe(me.copy(hp = left))
            }
            if (accused && sk.pw > 0 && me.hp > 0 && me.status == null && random.nextFloat() < 0.4f) {
                beat(castId, Phase.AFTER, foe.id, Side.PLAYER, BeatKind.STATUS, 0, me.hp, me.hp, "ban")
                setMe(me.copy(status = "ban"))
                log += LogLine(castId, "distill", me.id)
            }
            endTurn()
        }

        /** 回合末：辅助回血、回合数 +1、敌方定下一招、Boss 越打越强 / 越打越弱。 */
        fun endTurn() {
            val allies = supports()
            var healed = 0
            for (i in party.indices) {
                val unit = party[i]
                val amount = Support.heal(allies, turn, unit.hp, unit.hpMax)
                if (amount > 0) {
                    beat(-1, Phase.TURN_END, "suno", Side.PLAYER, BeatKind.HEAL, amount, unit.hp, unit.hp + amount, "suno")
                    beats[beats.lastIndex] = beats.last().copy(targetId = unit.id)
                }
                party[i] = unit.copy(hp = unit.hp + amount)
                healed += amount
            }
            if (healed > 0) log += LogLine(-1, "suno", "suno", healed)
            turn++
            intent = planReply(foe, recovery, turn)
            if (foe.hp <= 0) return
            when (mech) {
                "viral" -> {
                    val atk = (foe.atk * 1.04f).roundToInt()
                    beat(-1, Phase.TURN_END, foe.id, Side.FOE, BeatKind.BUFF, atk - foe.atk, foe.hp, foe.hp, "viral")
                    foe = foe.copy(atk = atk)
                    if (turn % 2 == 0) log += LogLine(-1, "viral", foe.id)
                }
                "statute" -> {
                    val atk = max(20, (foe.atk * 0.9f).roundToInt())
                    beat(-1, Phase.TURN_END, foe.id, Side.FOE, BeatKind.DEBUFF, atk - foe.atk, foe.hp, foe.hp, "statute")
                    foe = foe.copy(atk = atk)
                    if (turn % 2 == 0) log += LogLine(-1, "statute", foe.id)
                }
            }
        }

        fun finish(downCheck: Boolean): Settlement {
            if (downCheck && me.hp <= 0 && party.none { it.hp > 0 }) outcome = Outcome.PARTY_WIPE
            return done()
        }

        fun done(): Settlement {
            val after = BattleState(party.toList(), active, foe, bossId, mech, bossBack, sideFight, turn, intent,
                focused, guarded, exposed, shield, recovery, lastMove)
            return Settlement(BattleResult(turnAtStart, casts.toList(), beats.toList(), outcome, log.toList()), after)
        }
    }
}

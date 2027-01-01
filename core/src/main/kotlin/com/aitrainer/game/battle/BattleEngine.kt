package com.aitrainer.game.battle

import com.aitrainer.game.Skill
import com.aitrainer.game.MarketMoment
import com.aitrainer.game.Support
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * 先结算，后演出。选招那一刻把整回合算完：我方出招、敌方回击、回合末辅助与 Boss 机制、预算用尽。
 * 引擎持有战斗随机数；调用顺序与旧版战斗流程完全一致，同一个种子得到同样的伤害和费用。
 * 试招只用 [SkillSheet]，不进引擎，不消耗随机数。
 */
/**
 * AI 导演 stage3 接线参数：只作用于敌方决策/数值执行点（planReply 选招、
 * capitalCheck 阈值、bossHit 伤害分支），不碰演出层。默认值逐项等于旧硬编码
 * 基线（周期 3、变卦 0.35、觉醒 20%、倍率 1.0、权重全 1.0），未配置导演时
 * 行为与随机序列与旧版完全一致（等权时走原 randomOrNull 路径）。
 */
data class EnemyDirectorParams(
    val ultPeriodTurns: Int = 3,
    val fickleUltChance: Float = 0.35f,
    val capitalThresholdPct: Int = BattleEngine.CAPITAL_AT_PCT,
    val bossHitMultiplier: Float = 1f,
    /** moveId -> 权重；缺省 1.0（等权）。 */
    val moveWeights: Map<String, Float> = emptyMap(),
    /** 开战时套在敌方 hpMax/hp、atk、df 上。 */
    val hpMul: Float = 1f,
    val atkMul: Float = 1f,
    val defMul: Float = 1f,
    /** 大招伤害倍率（reply 的 ult 分支）。 */
    val ultPowerMul: Float = 1f,
    /** 敌方回复倍率（heal 招 / drain / regen）。 */
    val healMul: Float = 1f
) {
    fun weightOf(moveId: String): Float = moveWeights[moveId]?.coerceIn(1f, 4f) ?: 1f
}

class BattleEngine(
    private val rules: BattleRules,
    private val random: Random,
    private val director: EnemyDirectorParams = EnemyDirectorParams()
) {

    data class Settlement(val result: BattleResult, val after: BattleState)

    /** 玩家选好一招。batchTimes / batchFee 只在批量专属技时给出；tactic 是主线首招的现场战术。 */
    data class PlayerMove(
        val sheet: SkillSheet,
        val batchTimes: Long? = null,
        val batchFee: Long? = null,
        val tactic: MarketMoment.Tactic? = null
    )

    /** 敌方下一招的意图（开战和每回合末各选一次）。 */
    fun planReply(foe: Fighter, recovery: Boolean, turn: Int, mech: String? = null): Int {
        val moves = foe.skills
        if (moves.isEmpty()) return 0
        // 「变卦」型老板：大招不按 3 回合一放，每回合 35% 随机放（不会第 0 回合就放）。
        if (mech == FICKLE) {
            val u = moves.indexOfFirst { it.eff == ULT }
            if (u >= 0 && turn > 0 && random.nextFloat() < director.fickleUltChance) return u
            val sig = if (moves.last().id == "signature") moves.lastIndex else -1
            val pool = moves.indices.filter { it != u && it != sig && (moves[it].pw > 0 || (!recovery && moves[it].eff != "miss")) }
            return weightedPick(pool, moves) ?: 0
        }
        // Boss 大招（eff = ult）只在强攻回合（turn % 3 == 2）放，其余回合不进随机池。没有大招的对手和旧版完全一样。
        val ult = moves.indexOfFirst { it.eff == ULT }
        val period = director.ultPeriodTurns.coerceIn(1, 3)
        if (ult >= 0 && turn % period == period - 1) return ult
        val count = moves.size - if (moves.last().id == "signature") 1 else 0
        val choices = (0 until count).filter {
            it != ult && (moves[it].pw > 0 || (!recovery && turn > 0 && moves[it].eff != "miss"))
        }
        return weightedPick(choices, moves) ?: 0
    }

    /** 等权时与旧版 randomOrNull 完全一致（同随机序列）；有权重时按权重抽一次。 */
    private fun weightedPick(pool: List<Int>, moves: List<com.aitrainer.game.Skill>): Int? {
        if (pool.isEmpty()) return null
        if (pool.all { director.weightOf(moves[it].id) == 1f }) return pool.randomOrNull(random)
        val total = pool.sumOf { director.weightOf(moves[it].id).toDouble() }
        var roll = random.nextFloat() * total
        for (idx in pool) {
            roll -= director.weightOf(moves[idx].id)
            if (roll < 0) return idx
        }
        return pool.last()
    }

    companion object {
        /** Boss 大招的效果名。伤害 = 出战角色最大体力 × pw%（不看攻防和克制），防御照常减伤。 */
        const val ULT = "ult"
        // AI 老板专属机制（AiBosses），和主线的 viral / comeback / busy / distill / statute 并列
        /** 回合末回 3% 血（hpMax / 33） */
        const val REGEN = "regen"
        /** 每隔一回合架盾（我方伤害 ×0.65，pierce 无视） */
        const val FORTRESS = "fortress"
        /** 血量第一次掉到一半：攻击 ×1.3 */
        const val ENRAGE = "enrage"
        /** 普通招打中我方后回复造成伤害的 25%（大招不回） */
        const val DRAIN = "drain"
        /** 我方每次打中它，反弹 10% 伤害（不会弹死） */
        const val THORNS = "thorns"
        /** 大招随机放（见 planReply） */
        const val FICKLE = "fickle"

        // 市值觉醒（老板 12-15）：开启后，老板血量第一次掉到 20% 以下，把公司市值换成战斗数值，每场一次。
        // 强度 p = 0..1 来自 AiBosses.capitalPower（按市值取对数，封顶）。
        const val CAPITAL_AT_PCT = 20
        /** 回血 = 最大血量 × (5% + 10%·p)，最多 15% */
        fun capitalHealPct(p: Float) = 5f + 10f * p
        /** 攻击 × (1.05 + 0.15·p)，最多 ×1.20 */
        fun capitalAtk(p: Float) = 1.05f + 0.15f * p
        /** 防御 × (1 + 0.10·p)，最多 ×1.10 */
        fun capitalDef(p: Float) = 1f + 0.10f * p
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
        var parry = start.parry
        val capital = start.capital
        val bossHit = start.bossHit
        val bossAtk0 = start.bossAtk0
        var capitalUsed = start.capitalUsed
        val weather = start.weather
        val indoor = start.indoor
        val unitBuffs: MutableMap<String, BattleBuffs> = start.unitBuffs.toMutableMap().also { m ->
            if (m.isEmpty() && !start.buffs.isEmpty()) {
                start.party.getOrNull(start.active)?.id?.let { m[it] = start.buffs }
            }
        }
        var buffs: BattleBuffs
            get() = party.getOrNull(active)?.id?.let { unitBuffs[it] } ?: BattleBuffs()
            set(value) {
                val id = party.getOrNull(active)?.id ?: return
                if (value.isEmpty()) unitBuffs.remove(id) else unitBuffs[id] = value
            }

        /** 天气倍率（[WeatherBattle]）：按出手一方的属性算，不掷骰。没有天气、室内、老板战都是 1。 */
        fun weatherMul(attackerType: String): Float =
            WeatherBattle.mul(rules.weather, weather, indoor, bossId != null, attackerType)

        /** 市值觉醒：血量 ≤ 20% 时触发一次（打死了就不触发）。 */
        fun capitalCheck() {
            if (capital < 0 || capitalUsed || foe.hp <= 0 || foe.hp * 100 > foe.hpMax * director.capitalThresholdPct.coerceIn(CAPITAL_AT_PCT, 50)) return
            capitalUsed = true
            val p = capital.coerceIn(0, 1000) / 1000f
            val healed = min(foe.hpMax, foe.hp + (foe.hpMax * capitalHealPct(p) / 100f).roundToInt())
            beat(-1, Phase.TURN_END, foe.id, Side.FOE, BeatKind.HEAL, healed - foe.hp, foe.hp, healed, "capital")
            val atk = (foe.atk * capitalAtk(p)).roundToInt()
            val df = (foe.df * capitalDef(p)).roundToInt()
            beat(-1, Phase.TURN_END, foe.id, Side.FOE, BeatKind.BUFF, atk - foe.atk, healed, healed, "capital")
            foe = foe.copy(hp = healed, atk = atk, df = df)
            log += LogLine(-1, "capital", foe.id)
        }

        val casts = mutableListOf<Cast>()
        val beats = mutableListOf<Beat>()
        val log = mutableListOf<LogLine>()
        var outcome = Outcome.CONTINUE

        val me get() = party[active]
        fun supports() = party.filter { it.hp > 0 && it.id in Support.ids }.map { it.id }.toSet()
        fun dangerous() = turn % director.ultPeriodTurns.coerceIn(1, 3) == director.ultPeriodTurns.coerceIn(1, 3) - 1

        fun beat(castId: Int, phase: Phase, actor: String, targetSide: Side, kind: BeatKind,
                 amount: Int, before: Int, after: Int, vararg tags: String, hit: Int = 0, seg: Int = 0, segs: Int = 1) {
            val target = if (targetSide == Side.FOE) foe.id else me.id
            beats += Beat(beats.size, castId, phase, actor, target, targetSide, kind, amount, before, after, tags.toSet(),
                hit, seg, segs)
        }

        /** 一下伤害拆成 n 拍：前 d % n 拍各多 1 点，总和不变。伤害不足 n 点时少拆几拍。 */
        fun split(d: Int, n: Int): List<Int> {
            val k = if (n <= 1) 1 else min(n, max(1, d))
            return List(k) { d / k + if (it < d % k) 1 else 0 }
        }

        /** 连击里真正播得出的几下：对手血量打到 0 后余下的不播。 */
        fun landed(hits: List<Int>, hp: Int): List<Int> {
            var left = hp
            val out = mutableListOf<Int>()
            for (h in hits) {
                if (left <= 0) break
                out += h
                left -= h
            }
            return out
        }

        /** 我方一招打在对手身上：按连击和分段逐拍扣血，每拍首尾相接。 */
        fun strikeFoe(castId: Int, phase: Phase, actor: String, hits: List<Int>, segments: Int, vararg tags: String) {
            val extra = (if (hits.size > 1) arrayOf("combo") else emptyArray()) + (if (segments > 1) arrayOf("seg") else emptyArray())
            for ((i, h) in hits.withIndex()) {
                val parts = split(h, segments)
                for ((j, part) in parts.withIndex()) {
                    val left = max(0, foe.hp - part)
                    beat(castId, phase, actor, Side.FOE, BeatKind.DAMAGE, part, foe.hp, left, *tags, *extra,
                        hit = i, seg = j, segs = parts.size)
                    foe = foe.copy(hp = left)
                    if (left <= 0) return
                }
            }
        }

        fun setMe(f: Fighter) { party[active] = f }

        /** 旧版公式：训练师指挥加成（我方打出 ×1.4，挨打 ×0.65），带一点随机。0 威力不掷骰。 */
        fun calcDmg(pw: Int, src: Fighter, tgt: Fighter, allyAttacks: Boolean, defMul: Float = 1f): Int {
            if (pw <= 0) return 0
            val effDef = max(10, (tgt.df * defMul).roundToInt())
            var d = pw * (src.atk.toFloat() / effDef) * rules.dmgFactor * rules.typeMul(src.type, tgt.type)
            d *= 0.9f + random.nextFloat() * 0.16f
            d *= weatherMul(src.type)
            d *= if (allyAttacks) 1.4f else 0.65f
            return max(1, d.roundToInt())
        }

        /** 自动修复模块：自己行动回合回复 10% 最大生命（仅存活有效，不超过上限，不复活） */
        fun tickAutoRepair(castId: Int) {
            if (buffs.autoRepairTurns <= 0) return
            if (me.hp > 0 && me.hp < me.hpMax) {
                val gain = max(1, (me.hpMax * 0.10f).roundToInt())
                val healed = min(me.hpMax, me.hp + gain)
                beat(castId, Phase.START, me.id, Side.PLAYER, BeatKind.HEAL, healed - me.hp, me.hp, healed, "auto_repair")
                setMe(me.copy(hp = healed))
            }
            buffs = buffs.copy(autoRepairTurns = buffs.autoRepairTurns - 1)
        }

        fun playerTurn(move: PlayerMove, budgetLeft: Long): Settlement {
            val sheet = move.sheet
            val castId = casts.size
            tickAutoRepair(castId)
            if (me.status == "ban") {
                casts += Cast(castId, Side.PLAYER, me.id, sheet.skillId, sheet.tier, sheet.techniqueTier,
                    sheet.effort, sheet.effect, null, banned = true)
                beat(castId, Phase.START, me.id, Side.PLAYER, BeatKind.STATUS, 0, me.hp, me.hp, "ban.clear")
                setMe(me.copy(status = null))
                log += LogLine(castId, "banned", me.id)
                buffs = buffs.copy(
                    overclockTurns = max(0, buffs.overclockTurns - 1),
                    weaknessTurns = max(0, buffs.weaknessTurns - 1),
                    ultimateTurns = max(0, buffs.ultimateTurns - 1)
                )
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
            val atkMul = if (buffs.overclockTurns > 0) 1.20f else 1f
            val defMul = if (buffs.weaknessTurns > 0 && sheet.power > 0) 0.80f else 1f
            val ultSkillMul = if (buffs.ultimateTurns > 0 && sheet.power > 0) 1.35f else 1f
            fun hitDamage(pw: Int) = (calcDmg(pw, me, foe, true, defMul) * sheet.scale * bonus * (1f + boost) *
                atkMul * ultSkillMul *
                (if (shielded) .65f else 1f) * (if (move.batchFee != null) 1.25f else 1f) * (move.tactic?.power ?: 1f) *
                (if (focused) 1.3f else 1f) * (if (exposed) 1.2f else 1f)).roundToInt()
            val kit = sheet.kit
            // 连击每下各掷一次骰，先全部掷完，随机数用量固定为 combo 次。普通招只有一下，和旧版一样。
            val rolled = if (kit.combo > 1) {
                val pw = if (sheet.power <= 0) 0 else max(1, (sheet.power * kit.comboScale).roundToInt())
                List(kit.combo) { hitDamage(pw) }
            } else listOf(hitDamage(sheet.power))
            val hits = if (rolled.size > 1) landed(rolled, foe.hp) else rolled
            val dmg = hits.sum()
            // 消耗/递减临时进攻类战斗道具增益（仅在有效命中时立刻消耗弱点扫描器/极限推理器）
            buffs = buffs.copy(
                overclockTurns = max(0, buffs.overclockTurns - 1),
                weaknessTurns = if (sheet.power > 0 && dmg > 0 && buffs.weaknessTurns > 0) 0 else max(0, buffs.weaknessTurns - 1),
                ultimateTurns = if (sheet.power > 0 && dmg > 0 && buffs.ultimateTurns > 0) 0 else max(0, buffs.ultimateTurns - 1)
            )
            casts += Cast(castId, Side.PLAYER, id, sheet.skillId, sheet.tier, sheet.techniqueTier,
                sheet.effort, effect, charge, dmg, boost, hits = hits.size)

            if (shield) beat(castId, Phase.START, id, Side.FOE, BeatKind.SHIELD_BREAK, 0, foe.hp, foe.hp,
                *(if (shielded) arrayOf(effect) else arrayOf(effect, "pierce")))
            shield = false
            focused = effect == "focus" || effect == "brace"
            exposed = effect == "break" || effect == "finale"
            guarded = effect == "guard" || effect == "brace"
            parry = if (guarded) kit.parry?.let {
                ParryReady(id, sheet.skillId, sheet.tier, sheet.techniqueTier, sheet.effort, it.power, sheet.scale, it.block)
            } else null
            lastMove = "$id.${sheet.skillId}"

            if (effect == "mend") {
                val healed = min(me.hpMax, me.hp + max(1, me.hpMax * 8 / 100))
                beat(castId, Phase.IMPACT, id, Side.PLAYER, BeatKind.HEAL, healed - me.hp, me.hp, healed, effect)
                setMe(me.copy(hp = healed))
            }
            strikeFoe(castId, Phase.IMPACT, id, hits, kit.segments, effect)
            if (mech == THORNS && dmg > 0 && foe.hp > 0 && me.hp > 1) {
                val back = min(me.hp - 1, max(1, dmg / 10))
                beat(castId, Phase.AFTER, foe.id, Side.PLAYER, BeatKind.DAMAGE, back, me.hp, me.hp - back, "thorns")
                setMe(me.copy(hp = me.hp - back))
            }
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
                parry = null
                log += LogLine(castId, "paused")
                endTurn()
                return done()
            }
            reply(move.tactic?.counter ?: 1f)
            return finish(downCheck = true)
        }

        /** 敌方回击：辅助沉默、Boss 忙碌、出招三选一，之后回合末。 */
        fun reply(counter: Float) {
            capitalCheck()
            if (Support.silence(supports(), turn)) {
                guarded = false
                parry = null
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
            val sk = foe.skills[intent]
            recovery = sk.pw == 0
            val power = (if (dangerous()) 1.35f else 1f) * (if (sideFight && bossId != null) 1.25f else 1f)
            val wf = weatherMul(foe.type)
            var dmg = if (sk.eff == ULT) (me.hpMax * sk.pw / 100f * director.ultPowerMul.coerceIn(1f, 1.3f) * (0.95f + random.nextFloat() * 0.1f) * counter * wf).roundToInt()
                else if (bossHit > 0 && sk.pw > 0) {
                    val grow = if (bossAtk0 > 0) foe.atk.toFloat() / bossAtk0 else 1f
                    max(1, (me.hpMax * bossHit / 100f * (sk.pw / 50f) * grow * director.bossHitMultiplier.coerceIn(1f, 2f) * (0.9f + random.nextFloat() * 0.16f) * counter * power * wf).roundToInt())
                }
                else (calcDmg(sk.pw, foe, me, false) * counter * power).roundToInt()
            val accused = mech == "distill" && me.id in rules.accused
            if (accused) dmg = (dmg * 1.5f).roundToInt()
            val blocked = guarded
            val ready = parry?.takeIf { blocked && sk.pw > 0 && it.actorId == me.id }
            if (guarded) dmg = (dmg * (ready?.block ?: Parry.BLOCK)).roundToInt()
            guarded = false
            parry = null
            // 防御协议：有效敌方攻击伤害减免 25%（按受击次数消耗）
            var defProtoUsed = false
            if (sk.pw > 0 && dmg > 0 && buffs.defenseHits > 0) {
                dmg = max(1, (dmg * 0.75f).roundToInt())
                buffs = buffs.copy(defenseHits = buffs.defenseHits - 1)
                defProtoUsed = true
            }
            // 算力护盾：吸收剩余敌方攻击伤害
            var absorbed = 0
            if (sk.pw > 0 && dmg > 0 && buffs.hasShield()) {
                absorbed = min(dmg, buffs.computeShieldHp)
                dmg -= absorbed
                val leftShield = buffs.computeShieldHp - absorbed
                buffs = buffs.copy(
                    computeShieldHp = leftShield,
                    computeShieldTurns = if (leftShield <= 0) 0 else buffs.computeShieldTurns
                )
            }
            val effect = when {
                sk.pw == 0 && sk.eff == "heal" -> "heal"
                sk.pw == 0 -> "guard"
                else -> "hit"
            }
            if (ready != null && parried(ready, sk.id)) return
            val castId = casts.size
            casts += Cast(castId, Side.FOE, foe.id, sk.id, 0, null, 0, effect, null, dmg)
            if (sk.pw == 0) {
                if (sk.eff == "heal") {
                    val healed = min(foe.hpMax, foe.hp + max(1, (foe.hpMax / 10 * director.healMul.coerceIn(1f, 2f)).roundToInt()))
                    beat(castId, Phase.IMPACT, foe.id, Side.FOE, BeatKind.HEAL, healed - foe.hp, foe.hp, healed, "heal")
                    foe = foe.copy(hp = healed)
                } else {
                    shield = true
                    beat(castId, Phase.IMPACT, foe.id, Side.FOE, BeatKind.SHIELD_UP, 0, foe.hp, foe.hp, "guard")
                }
            } else {
                if (blocked) beat(castId, Phase.IMPACT, foe.id, Side.PLAYER, BeatKind.SHIELD_BREAK, 0, me.hp, me.hp,
                    *(if (ready != null) arrayOf("guard", "parry") else arrayOf("guard")))
                if (defProtoUsed) beat(castId, Phase.IMPACT, me.id, Side.PLAYER, BeatKind.SHIELD_BREAK, 0, me.hp, me.hp, "defense_protocol")
                if (absorbed > 0) beat(castId, Phase.IMPACT, me.id, Side.PLAYER, BeatKind.SHIELD_BREAK, absorbed, me.hp, me.hp, "compute_shield")
                val left = max(0, me.hp - dmg)
                beat(castId, Phase.IMPACT, foe.id, Side.PLAYER, BeatKind.DAMAGE, dmg, me.hp, left,
                    *(if (accused) arrayOf("hit", "distill") else arrayOf("hit")))
                setMe(me.copy(hp = left))
                if (mech == DRAIN && dmg > 0 && sk.eff != ULT && foe.hp < foe.hpMax) {
                    val healed = min(foe.hpMax, foe.hp + max(1, (dmg / 4 * director.healMul.coerceIn(1f, 2f)).roundToInt()))
                    beat(castId, Phase.AFTER, foe.id, Side.FOE, BeatKind.HEAL, healed - foe.hp, foe.hp, healed, "drain")
                    foe = foe.copy(hp = healed)
                }
            }
            if (accused && sk.pw > 0 && me.hp > 0 && me.status == null && random.nextFloat() < 0.4f) {
                if (buffs.sandboxTurns > 0) {
                    buffs = buffs.copy(sandboxTurns = 0)
                    beat(castId, Phase.AFTER, me.id, Side.PLAYER, BeatKind.SHIELD_BREAK, 0, me.hp, me.hp, "isolation_sandbox")
                    log += LogLine(castId, "sandbox.block", me.id)
                } else {
                    beat(castId, Phase.AFTER, foe.id, Side.PLAYER, BeatKind.STATUS, 0, me.hp, me.hp, "ban")
                    setMe(me.copy(status = "ban"))
                    log += LogLine(castId, "distill", me.id)
                }
            }
            endTurn()
        }

        /**
         * 格挡反击：对手这一招（伤害已按格挡算好）打来前，我方先上盾、反击。反击不收费，多用一次随机数（在对手那一掷之后）。
         * 反击 Cast 排在对手 Cast 前面，counterOf 指向对手那一招。打倒对手时对手这一招被打断（伤害 0），返回 true。
         */
        fun parried(ready: ParryReady, foeSkill: String): Boolean {
            val counterId = casts.size
            val foeId = counterId + 1
            val cdmg = (calcDmg(ready.power, me, foe, true) * ready.scale * (if (shield) .65f else 1f)).roundToInt()
            casts += Cast(counterId, Side.PLAYER, me.id, ready.skillId, ready.modelTier, ready.techniqueTier, ready.effort,
                "parry", null, cdmg, counterOf = foeId)
            beat(counterId, Phase.START, me.id, Side.PLAYER, BeatKind.SHIELD_UP, 0, me.hp, me.hp, "parry")
            strikeFoe(counterId, Phase.IMPACT, me.id, listOf(cdmg), 1, "parry", "counter")
            if (foe.hp > 0) return false
            casts += Cast(foeId, Side.FOE, foe.id, foeSkill, 0, null, 0, "hit", null, 0)
            beat(foeId, Phase.IMPACT, foe.id, Side.PLAYER, BeatKind.MISS, 0, me.hp, me.hp, "parried")
            if (mech == "comeback" && !bossBack) {
                bossBack = true
                beat(counterId, Phase.AFTER, foe.id, Side.FOE, BeatKind.REVIVE, foe.hpMax, 0, foe.hpMax, "comeback")
                foe = foe.copy(hp = foe.hpMax)
                log += LogLine(counterId, "comeback", bossId)
                outcome = Outcome.BOSS_COMEBACK
                endTurn()
            } else {
                outcome = Outcome.FOE_DOWN
            }
            return true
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
            if (buffs.sandboxTurns > 0) {
                buffs = buffs.copy(sandboxTurns = buffs.sandboxTurns - 1)
            }
            if (buffs.computeShieldTurns > 0) {
                val leftTurns = buffs.computeShieldTurns - 1
                buffs = buffs.copy(
                    computeShieldTurns = leftTurns,
                    computeShieldHp = if (leftTurns <= 0) 0 else buffs.computeShieldHp
                )
            }
            turn++
            intent = planReply(foe, recovery, turn, mech)
            if (foe.hp <= 0) return
            capitalCheck()
            when (mech) {
                REGEN -> if (foe.hp < foe.hpMax) {
                    val healed = min(foe.hpMax, foe.hp + max(1, (foe.hpMax / 33 * director.healMul.coerceIn(1f, 2f)).roundToInt()))
                    beat(-1, Phase.TURN_END, foe.id, Side.FOE, BeatKind.HEAL, healed - foe.hp, foe.hp, healed, "regen")
                    foe = foe.copy(hp = healed)
                }
                FORTRESS -> if (turn % 2 == 0 && !shield) {
                    shield = true
                    beat(-1, Phase.TURN_END, foe.id, Side.FOE, BeatKind.SHIELD_UP, 0, foe.hp, foe.hp, "fortress")
                }
                ENRAGE -> if (foe.hp * 2 <= foe.hpMax && foe.status != "enraged") {
                    val atk = (foe.atk * 1.3f).roundToInt()
                    beat(-1, Phase.TURN_END, foe.id, Side.FOE, BeatKind.BUFF, atk - foe.atk, foe.hp, foe.hp, "enrage")
                    foe = foe.copy(atk = atk, status = "enraged")
                }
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
                focused, guarded, exposed, shield, recovery, lastMove, parry, capital, capitalUsed, bossHit, bossAtk0,
                weather, indoor, buffs, unitBuffs.toMap())
            return Settlement(BattleResult(turnAtStart, casts.toList(), beats.toList(), outcome, log.toList()), after)
        }
    }
}

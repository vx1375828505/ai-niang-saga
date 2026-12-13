package com.aitrainer.game.battle

/**
 * 一回合的结算结果。选招那一刻由 [BattleEngine] 一次算完，之后只读不改。
 * 演出层（动画、血条、飘字、音效）只按这里的顺序播放，不再自己算伤害、扣血或扣费。
 *
 * 播放顺序：按 casts 顺序逐个出招；每个出招依次播放 phase = START → IMPACT → AFTER 的 beats；
 * 全部出招播完后播放 castId = -1、phase = TURN_END 的 beats（回合末辅助回血、Boss 机制）。
 * 每个 beat 都带 hpBefore / hpAfter：显示时直接把血量设成 hpAfter，重复播放也不会多扣。
 */
data class BattleResult(
    val turn: Int,
    val casts: List<Cast>,
    val beats: List<Beat>,
    val outcome: Outcome,
    val log: List<LogLine>
) {
    fun beatsOf(castId: Int, phase: Phase) = beats.filter { it.castId == castId && it.phase == phase }
    fun has(key: String) = log.any { it.key == key }
    /** 我方主动出的那一招（有反击时也不是反击）。 */
    val playerCast get() = casts.firstOrNull { it.side == Side.PLAYER && it.counterOf == null }
    /** 敌方回击的那一招。 */
    val foeCast get() = casts.firstOrNull { it.side == Side.FOE }
    /** 所有我方 Cast，按播放顺序（含格挡反击）。 */
    val playerCasts get() = casts.filter { it.side == Side.PLAYER }
    /** 所有敌方 Cast，按播放顺序。 */
    val foeCasts get() = casts.filter { it.side == Side.FOE }
    /** 格挡反击 Cast（counterOf 不为空），按播放顺序。 */
    val counters get() = casts.filter { it.counterOf != null }
    /** 演出应按这个顺序逐个播放 casts，不要只播 playerCast / foeCast。 */
    fun beatsOf(cast: Cast) = beats.filter { it.castId == cast.castId }
    /**
     * 对手在哪个 Cast 里被打到 0 血（FOE_DOWN，或 Boss 复活前那一下）；没倒下为 null。
     * 可能是我方主动出的那一招，也可能是回击段里的格挡反击。
     */
    val downCastId: Int? get() =
        if (outcome != Outcome.FOE_DOWN && outcome != Outcome.BOSS_COMEBACK) null
        else beats.firstOrNull { it.kind == BeatKind.DAMAGE && it.targetSide == Side.FOE && it.hpAfter <= 0 }?.castId
    /** 对手倒在格挡反击里：演出要先播完回击段（对手起手 → 反击 → 被打断），再判胜负或 Boss 复活。 */
    val downOnCounter: Boolean get() = downCastId.let { id -> id != null && counters.any { it.castId == id } }
}

enum class Side { PLAYER, FOE }

/**
 * 一次出招。敌方回击也是一个 Cast，charge 为 null。
 * modelTier：出招前的模型档位（报价用这一档）。techniqueTier：历代招式 art.N 学会时的档位，其他招式为 null。
 * effort：出招时的思考档 0–3。effect：招式效果（focus / guard / pierce / mend ……；敌方为 hit / guard / heal / miss）。
 * damage：这一招打出的伤害（无伤招为 0）。boost：辅助被动加成（0.25 = +25%），只用于账单旁的提示。
 * banned：被「蒸馏指控」禁招，这一招没有出手、不收费、不播动画。
 * hits：连击实际打中的下数（默认 1）。damage 是这几下之和。
 * counterOf：格挡反击。这个 Cast 是我方对 castId = counterOf 那一招的反击：effect = "parry"，charge 为 null，
 *   在 casts 里排在被反击的那一招之前（先格挡反击，再吃减伤伤害）；演出可先播被反击那一招的 START 再播它。
 */
data class Cast(
    val castId: Int,
    val side: Side,
    val actorId: String,
    val skillId: String,
    val modelTier: Int,
    val techniqueTier: Int?,
    val effort: Int,
    val effect: String,
    val charge: Charge?,
    val damage: Int = 0,
    val boost: Float = 0f,
    val banned: Boolean = false,
    val hits: Int = 1,
    val counterOf: Int? = null
)

/**
 * 一次真实扣费。每次玩家真实出招最多一条；批量专属技（job.run）也只有一条，batchTimes = 次数。
 * amountNanoUsd 与 Market.USD = 1_000_000_000 同单位。local = 本地 / 辅助模型：不记个人账本，
 * 但金额（目前恒为 0）照常计入累计消费。
 */
data class Charge(
    val unitId: String,
    val skillId: String,
    val amountNanoUsd: Long,
    val local: Boolean,
    val batchTimes: Long = 1L
)

enum class Phase { START, IMPACT, AFTER, TURN_END }

enum class BeatKind { DAMAGE, HEAL, SHIELD_UP, SHIELD_BREAK, BUFF, DEBUFF, MISS, SILENCE, REVIVE, STATUS }

/**
 * 一拍演出。actor == target 且 kind = SHIELD_UP 表示给自己上护盾。
 * targetSide 区分同名角色（例如我方和敌方都是 gpt）。
 * tags 说明来源：effect 名、"pierce"、"suno"、"viral"、"statute"、"ban"、"ban.clear"、"comeback" 等；
 * 连击带 "combo"，分段带 "seg"，格挡反击带 "parry"（反击伤害另带 "counter"，被反击打断的对手招带 "parried"）。
 * hit：连击第几下（从 0 起）。seg / segs：这一下拆成 segs 拍，这是第 seg 拍（从 0 起）。普通招 0 / 0 / 1。
 * 同一目标的 DAMAGE beat 首尾相接：后一拍的 hpBefore = 前一拍的 hpAfter。
 */
data class Beat(
    val index: Int,
    val castId: Int,
    val phase: Phase,
    val actorId: String,
    val targetId: String,
    val targetSide: Side,
    val kind: BeatKind,
    val amount: Int,
    val hpBefore: Int,
    val hpAfter: Int,
    val tags: Set<String> = emptySet(),
    val hit: Int = 0,
    val seg: Int = 0,
    val segs: Int = 1
)

enum class Outcome { CONTINUE, FOE_DOWN, BOSS_COMEBACK, PARTY_WIPE, BUDGET_END }

/**
 * 战报事件，按发生顺序。key 是事件名，不是界面文案；unitId / amount 是原始数据，由显示层翻译。
 * castId = -1 表示回合末。
 * key：banned / comeback / paused / silenced / busy / distill / suno / viral / statute
 */
data class LogLine(val castId: Int, val key: String, val unitId: String? = null, val amount: Int = 0)

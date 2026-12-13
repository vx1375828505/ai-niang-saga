package com.aitrainer.game.battle

import com.badlogic.gdx.utils.JsonValue

/**
 * 一招的附加效果，按招配置：写在 content/market.json 招式数组的第 5 项（可省略），
 * 读进 Market.Move.kit，再由 SkillSheet.kit 带进引擎。
 *
 * 默认 [NONE]：三种效果全部关闭，结算、伤害、随机数顺序与旧版逐位一致。目前没有任何真实招式打开。
 *
 * combo / comboScale：连击。一次出招打 combo 下，每下按 power × comboScale 各掷一次骰（共 combo 次随机数），
 *   其余倍率（档位、思考、条件、辅助、护盾、战术、专注、破绽）每下都照算。对手倒下后余下几下不播。
 * segments：分段受击。每一下的伤害拆成 segments 拍播放，总伤害与不拆时完全相同，不多用随机数。
 * parry：格挡反击。只对 guard / brace 招生效，见 [Parry]。
 *
 * json 例："think": [16000, 6000, "orbit", "focus", {"combo": 3, "comboScale": 0.45, "segments": 2,
 *   "parry": {"power": 40, "block": 0.55}}]（现有真实招式都只有前 4 项）。
 */
data class MoveKit(
    val combo: Int = 1,
    val comboScale: Float = 1f,
    val segments: Int = 1,
    val parry: Parry? = null
) {
    init {
        require(combo in 1..MAX) { "combo $combo" }
        require(segments in 1..MAX) { "segments $segments" }
        require(comboScale > 0f) { "comboScale $comboScale" }
    }

    val plain get() = combo == 1 && segments == 1 && parry == null

    companion object {
        const val MAX = 8
        val NONE = MoveKit()

        /** 读 market.json 招式数组的第 5 项；没有或不是对象时返回 [NONE]。 */
        fun parse(v: JsonValue?): MoveKit {
            if (v == null || !v.isObject) return NONE
            val p = v.get("parry")
            val kit = MoveKit(
                v.getInt("combo", 1),
                v.getFloat("comboScale", 1f),
                v.getInt("segments", 1),
                p?.let { Parry(it.getInt("power"), it.getFloat("block", Parry.BLOCK)) }
            )
            return if (kit == NONE) NONE else kit
        }
    }
}

/**
 * 格挡反击：我方用 guard / brace 招后，对手的下一次攻击（威力 > 0）打来时，
 * 先格挡并反击（power 为反击的基础威力，按出招时的档位 × 思考倍率），再吃 ×block 的减伤伤害。
 * 反击打倒对手时，对手这一招被打断，不造成伤害。对手用无伤招时不触发，格挡照常消失。
 */
data class Parry(val power: Int, val block: Float = BLOCK) {
    init {
        require(power >= 0) { "parry power $power" }
        require(block in 0f..1f) { "parry block $block" }
    }

    companion object {
        /** 旧版普通防御的减伤倍率。 */
        const val BLOCK = .55f
    }
}

/**
 * 已架好的格挡反击，记在 [BattleState.parry]。出招那一刻的档位、思考档和倍率一起记下，
 * 反击不收费，按这一份结算。对手回击（不论打没打）之后清掉。
 */
data class ParryReady(
    val actorId: String,
    val skillId: String,
    val modelTier: Int,
    val techniqueTier: Int?,
    val effort: Int,
    val power: Int,
    val scale: Float,
    val block: Float
)

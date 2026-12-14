package com.aitrainer.game.battle

import com.aitrainer.game.AiTrainerGame
import com.aitrainer.game.Market
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 一招的说明书：试招（预演）和实战共用。只读报价，不扣费，不碰战斗随机数。
 * power 是基础威力（专属技、GPT 生图已按档位换算），scale 是模型档位 × 思考档的倍率。
 * kit 是连击 / 分段受击 / 格挡反击配置（[MoveKit]，默认全关）。shownDamage 和 damageRange 仍按单下计算。
 */
data class SkillSheet(
    val unitId: String,
    val skillId: String,
    val effort: Int,
    val tier: Int,
    val model: String,
    val unitFee: Long,
    val inputTokens: Long,
    val outputTokens: Long,
    val local: Boolean,
    val power: Int,
    val scale: Float,
    val effect: String,
    val move: Market.Move,
    val image: Boolean,
    val techniqueTier: Int?,
    val kit: MoveKit = MoveKit.NONE
) {
    /** 试招画面显示的伤害数字（不含克制、随机、对手防御）。 */
    val shownDamage get() = (power * scale).roundToInt()

    /**
     * 对指定对手的基础伤害范围：克制、攻防比、±随机和训练师加成都算进去，
     * 但不含招式条件加成、辅助加成、护盾和战术。不消耗随机数。
     */
    fun damageRange(atk: Int, df: Int, typeMul: Float, dmgFactor: Float): IntRange {
        if (power <= 0) return 0..0
        val base = power * (atk.toFloat() / max(10, df)) * dmgFactor * typeMul
        fun hit(roll: Float) = (max(1, (base * roll * 1.4f).roundToInt()) * scale).roundToInt()
        return hit(.9f)..hit(1.06f)
    }

    companion object {
        /** 威力换算：专属技随档位涨；GPT 的生图招替换了旧的 0 威力防御。 */
        fun power(id: String, skill: AiTrainerGame.Skill, rank: Int): Int = when {
            skill.id == "signature" -> 92 + rank * 6
            id == "gpt" && skill.id == "guard" -> 68
            else -> skill.pw
        }

        fun isImage(id: String, skillId: String) =
            id == "stability" || id == "comfyui" || (id == "gpt" && skillId == "guard")

        fun from(id: String, skill: AiTrainerGame.Skill, q: Market.Quote, effort: Int) = SkillSheet(
            unitId = id,
            skillId = skill.id,
            effort = effort,
            tier = q.tier,
            model = q.model,
            unitFee = q.fee,
            inputTokens = q.input.toLong(),
            outputTokens = q.output.toLong(),
            local = q.local,
            power = power(id, skill, q.tier),
            scale = q.power,
            effect = q.move.effect,
            move = q.move,
            image = isImage(id, skill.id),
            techniqueTier = if (skill.id.startsWith("art.")) skill.id.substringAfter('.').toIntOrNull() else null,
            kit = q.move.kit
        )

        fun of(market: Market, id: String, skill: AiTrainerGame.Skill, rank: Int, optimize: Boolean) =
            from(id, skill, market.quote(id, skill.id, rank, optimize), market.effort)
    }
}

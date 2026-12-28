package com.aitrainer.game.battle

import com.aitrainer.game.Mon
import kotlin.math.max

/**
 * 纯 Kotlin 战斗计费、营地回血、Boss 退款、受击反馈档位与敌方招式意图/特效映射规则（零 libGDX 依赖）。
 * 保持与原 AiTrainerGame 逐项数值与边界一致。
 */
object BattleBilling {
    const val NANO_USD = 1_000_000_000L
    const val CAMP_HEAL_COST_PER_UNIT = 30

    data class SpendResult(
        val totalSpend: Int,
        val fraction: Long,
        val exceeded: Boolean
    )

    data class CampHealResult(
        val healedCount: Int,
        val cost: Int,
        val totalSpend: Int,
        val exceeded: Boolean
    )

    data class RefundResult(
        val totalSpend: Int,
        val fraction: Long
    )

    data class HitFeedbackSpec(
        val hitStopT: Float,
        val flash: Float,
        val shakeDur: Float,
        val shakeAmp: Float
    )

    /** 计算当前剩余可用预算（单位：纳美元）。 */
    fun remainingNano(budgetCap: Int, totalSpend: Int, fraction: Long): Long =
        (budgetCap - totalSpend) * NANO_USD - fraction

    /** 累加单次出招扣费（纳美元）并返回更新后的美元整数额、余数与是否超预算。 */
    fun applySpend(totalSpend: Int, fraction: Long, amountNano: Long, budgetCap: Int): SpendResult {
        val nextRaw = fraction + amountNano
        val nextTotal = totalSpend + (nextRaw / NANO_USD).toInt()
        val nextFraction = nextRaw % NANO_USD
        return SpendResult(nextTotal, nextFraction, nextTotal >= budgetCap)
    }

    /** 营地回血结算：仅对未满血队员按每人 30 美元扣费并回满。 */
    fun applyCampHeal(
        party: List<Mon>,
        totalSpend: Int,
        budgetCap: Int,
        costPerUnit: Int = CAMP_HEAL_COST_PER_UNIT
    ): CampHealResult {
        val need = party.filter { it.hp < it.hpMax }
        if (need.isEmpty()) return CampHealResult(0, 0, totalSpend, false)
        val cost = costPerUnit * need.size
        need.forEach { it.hp = it.hpMax }
        val nextTotal = totalSpend + cost
        return CampHealResult(need.size, cost, nextTotal, nextTotal >= budgetCap)
    }

    /** Boss 战胜利退款结算：退款大于当前累计消费时同步清零小数余额。 */
    fun applyBossRefund(totalSpend: Int, fraction: Long, refund: Int): RefundResult {
        if (refund <= 0) return RefundResult(totalSpend, fraction)
        val nextFraction = if (totalSpend < refund) 0L else fraction
        val nextTotal = max(0, totalSpend - refund)
        return RefundResult(nextTotal, nextFraction)
    }

    /** 判定当前出战角色是否允许发起批量项目（大活）。 */
    fun canStartProject(projectFits: Boolean, projectUsed: Boolean, actorStatus: String?): Boolean =
        !projectUsed && actorStatus != "ban" && projectFits

    /** 按思考强度与设置计算受击顿帧、闪白与震屏参数。 */
    fun hitFeedbackSpec(
        effort: Int,
        isUlt: Boolean,
        soft: Boolean,
        fast: Boolean,
        motion: Boolean
    ): HitFeedbackSpec {
        val tier = (if (isUlt) 3 else effort).coerceIn(0, 3)
        val scale = if (soft) 0.55f else 1f
        val hitStop = listOf(0.02f, 0.045f, 0.07f, 0.095f)[tier] * (if (fast) 0.5f else 1f)
        val flash = listOf(0.32f, 0.50f, 0.68f, 0.85f)[tier] * scale
        val shakeDur = if (motion) listOf(0.06f, 0.12f, 0.18f, 0.24f)[tier] else 0f
        val shakeAmp = if (motion) listOf(1.6f, 3.2f, 5.2f, 7.6f)[tier] * scale else 0f
        return HitFeedbackSpec(hitStop, flash, shakeDur, shakeAmp)
    }

    /** 解析敌方招式在缺少自定义配置时的默认特效类型键。 */
    fun resolveEnemyFxKey(skillId: String, beastFx: String?): String {
        if (beastFx != null && skillId == "pulse") return beastFx
        return when (skillId) {
            "price", "busy", "tweet", "vision" -> "wave"
            "sue", "letter", "oss", "keynote" -> "pages"
            "crush", "launch", "grok" -> "mesh"
            "butch", "rocket" -> "cut"
            "ult" -> "burst"
            else -> "seal"
        }
    }

    /** 解析敌方下回合意图提示文案键。 */
    fun incomingIntentKey(
        silenced: Boolean,
        skillPower: Int,
        skillEff: String?,
        dangerous: Boolean
    ): String = when {
        silenced -> "combat.silence"
        skillPower == 0 && skillEff == "heal" -> "combat.heal"
        skillPower == 0 -> "combat.guard"
        skillEff == BattleEngine.ULT -> "combat.ult"
        dangerous -> "combat.heavy"
        else -> "combat.normal"
    }
}

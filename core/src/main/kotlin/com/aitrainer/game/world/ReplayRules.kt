package com.aitrainer.game.world

import com.aitrainer.game.Campaign
import com.aitrainer.game.Story

/**
 * 已击败 Boss 的反复挑战规则（2026-12-15 系统侧默认值，等老板确认）：
 * - 随时可回去打，没有冷却。
 * - 等级：max(剧情原等级, 队伍等级 + 4 + min(已重打赢的次数, 5))，越打越硬，最多再 +5。
 * - 不收服：after = null，Boss 掉落的伙伴只在剧情第一次给，绝不重复加入队伍。
 * - 不退款：refund = 0（梁文锋战的 $100 退款只给一次）。
 * - 奖励：第一次重打赢给 2 罐能量饮料，之后每次 1 罐，饮料上限 99；再加一次胜场记录（SeasonRecord.win）。
 */
object ReplayRules {
    const val MAX_EXTRA_LV = 5
    const val FIRST_DRINKS = 2
    const val REPEAT_DRINKS = 1
    const val DRINK_CAP = 99

    data class Reward(val drinks: Int, val recruit: String? = null, val refund: Int = 0)

    fun opponent(questId: String, starter: String, teamLv: Int, wins: Int): Story.Boss {
        val q = Story.QUESTS.first { it.id == questId }
        val base = Campaign.replayBoss(q, starter, teamLv)
        val lv = maxOf(base.lv, teamLv + 4 + wins.coerceIn(0, MAX_EXTRA_LV))
        return base.copy(lv = lv, after = null, refund = 0)
    }

    /** @param wins 这次之前已经重打赢了几次 */
    fun reward(wins: Int, drinks: Int): Reward {
        val give = if (wins <= 0) FIRST_DRINKS else REPEAT_DRINKS
        return Reward((DRINK_CAP - drinks).coerceIn(0, give))
    }
}

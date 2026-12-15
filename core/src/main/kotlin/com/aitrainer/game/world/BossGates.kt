package com.aitrainer.game.world

import com.aitrainer.game.Market
import com.aitrainer.game.Story

/**
 * 主线大厦 Boss 的门槛表（身价、星级来自 AiBosses，公司估值 × 1/1000 万）。
 * - 2026-12-15 老板定「两套体系」：门槛 = 门票，从玩家总金额（所有 AI 娘消费之和）的余额里扣，每次挑战都扣；
 *   打败后重刷 20%。AI 娘个人消费只管版本，不会被扣。详见 Economy、docs/ITEMS.md、docs/BOSS_TABLE.md。
 * - WorldState.unlocked 只是「到过门口」的记录，不再免门票；v1.5.0 老存档正站在门口的那位有一次免票（WorldState.passes）。
 * - 节奏模拟见 BossBalanceTest（攒够每张门票要打多少场）。
 */
object BossGates {
    data class Gate(
        val nodeId: String,
        val questId: String,
        val foe: String,
        /** 身价：整数美元 */
        val thresholdUsd: Long,
        /** 难度 1–5 星 */
        val stars: Int,
        /** 推荐队伍等级 = 剧情里这位 Boss 的等级 */
        val recommendedLv: Int
    ) {
        val thresholdNano get() = thresholdUsd * Market.USD
    }

    enum class Status {
        /** 主线还没走到这位 Boss */
        STORY_LOCKED,
        /** 主线到了，但余额不够门票 */
        NEED_SPEND,
        /** 可以挑战（第一次） */
        READY,
        /** 已击败，可反复挑战 */
        CLEARED
    }

    data class Check(
        val gate: Gate,
        val status: Status,
        val canChallenge: Boolean,
        val spentNano: Long,
        val thresholdNano: Long,
        /** 还差多少（纳美元，>= 0），显示用 Market.money(gapNano) */
        val gapNano: Long,
        val isReplay: Boolean
    )


    val TABLE: List<Gate> by lazy {
        WorldTree.NODES.filter { it.bossQuest != null }.map { n ->
            val q = Story.QUESTS.first { it.id == n.bossQuest }
            val (usd, stars) = AiBosses.of(n.id)?.let { it.thresholdUsd to it.stars } ?: (0L to 1)
            Gate(n.id, q.id, q.boss!!.foe, usd, stars, q.boss.lv)
        }.sortedBy { questIndex(it.questId) }
    }

    fun gate(nodeId: String): Gate? = TABLE.firstOrNull { it.nodeId == nodeId }

    fun questIndex(questId: String) = Story.QUESTS.indexOfFirst { it.id == questId }

    /**
     * 大厦内部 / 导览牌统一用这个判定。
     * 2026-12-15 起按门票算（老板「两套体系」）：余额 = 玩家总金额 − 已花掉的（WorldState.paidNano），
     * 余额 ≥ 门票才能进。没打败前门票 = 身价，打败后重刷 = 身价 × 20%。真正扣钱用 Economy.enterBoss。
     * @param questIdx 当前主线进度（AiTrainerGame.questIdx）
     * @param spentNano 玩家累计消费总金额（纳美元），推荐 Market.total()
     * spentNano 字段 = 当前余额；thresholdNano = 这次门票；gapNano = 还差多少。
     */
    fun check(nodeId: String, questIdx: Int, spentNano: Long, world: WorldState): Check? {
        val g = gate(nodeId) ?: return null
        val idx = questIndex(g.questId)
        val cleared = questIdx > idx || nodeId in world.cleared || nodeId in world.beaten
        val ticket = Economy.ticketNano(nodeId, world, cleared)
        val balance = Economy.balance(spentNano.coerceAtLeast(0L), world)
        val gap = (ticket - balance).coerceAtLeast(0L)
        val status = when {
            cleared -> Status.CLEARED
            questIdx < idx -> Status.STORY_LOCKED
            gap == 0L -> Status.READY
            else -> Status.NEED_SPEND
        }
        val can = (status == Status.READY || status == Status.CLEARED) && gap == 0L
        return Check(g, status, can, balance, ticket, gap, status == Status.CLEARED)
    }

    /** 中央广场排行榜 / 副本导览牌：全部 Boss，按身价从低到高 */
    fun board(questIdx: Int, spentNano: Long, world: WorldState): List<Check> =
        TABLE.sortedBy { it.thresholdUsd }.mapNotNull { check(it.nodeId, questIdx, spentNano, world) }
}

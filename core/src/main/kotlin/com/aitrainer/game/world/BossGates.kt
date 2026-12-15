package com.aitrainer.game.world

import com.aitrainer.game.Market
import com.aitrainer.game.Story

/**
 * Boss 身价（挑战消费门槛）与难度表（2026-12-15 按实测消费节奏上调，等老板确认）。
 * - 衡量口径：全队累计总消费 = totalSpend × Market.USD + fraction，也就是 HUD 上显示的账单。
 *   用总账单而不是单个角色：单角色消费已经用来解锁出战版本，再拿来卡 Boss 会逼玩家只练一个人。
 * - 门槛只在「第一次挑战」时检查；达标后写进 WorldState.unlocked，之后退款（如梁文锋战退 $100）也不会再锁回去。
 * - 已通关的 Boss 永久开放，反复挑战不看门槛。
 * - 节奏（BossBalanceTest.spendPacing）：只打仗不开批量，到最后一位 Boss 门口也就 $2k–4k，几乎全是营地回血；
 *   每场野战开一次中批量，到门口能有 $10 万–30 万多。门槛定在「常开批量的人到门口刚好够、或还差一点」。
 * - 最高一档 $300,000 = 爆卡线（$1,200,000）的四分之一。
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
        /** 主线到了，但总消费没到身价 */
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

    /** 节点 → (身价美元, 星级)。主线顺序上严格递增 */
    private val defaults = linkedMapOf(
        "launch" to (0L to 1),
        "hq" to (3_000L to 2),
        "datacenter" to (20_000L to 3),
        "valley" to (50_000L to 3),
        "xhq" to (150_000L to 4),
        "exchange" to (300_000L to 5)
    )

    val TABLE: List<Gate> by lazy {
        WorldTree.NODES.filter { it.bossQuest != null }.map { n ->
            val q = Story.QUESTS.first { it.id == n.bossQuest }
            val (usd, stars) = defaults[n.id] ?: (0L to 1)
            Gate(n.id, q.id, q.boss!!.foe, usd, stars, q.boss.lv)
        }.sortedBy { questIndex(it.questId) }
    }

    fun gate(nodeId: String): Gate? = TABLE.firstOrNull { it.nodeId == nodeId }

    fun questIndex(questId: String) = Story.QUESTS.indexOfFirst { it.id == questId }

    /**
     * 大厦内部 / 导览牌统一用这个判定。
     * @param questIdx 当前主线进度（AiTrainerGame.questIdx）
     * @param spentNano 全队总消费（纳美元）
     */
    fun check(nodeId: String, questIdx: Int, spentNano: Long, world: WorldState): Check? {
        val g = gate(nodeId) ?: return null
        val idx = questIndex(g.questId)
        val spent = spentNano.coerceAtLeast(0L)
        val cleared = questIdx > idx || nodeId in world.cleared
        val status = when {
            cleared -> Status.CLEARED
            questIdx < idx -> Status.STORY_LOCKED
            nodeId in world.unlocked || spent >= g.thresholdNano -> Status.READY
            else -> Status.NEED_SPEND
        }
        val gap = if (status == Status.NEED_SPEND || status == Status.STORY_LOCKED) (g.thresholdNano - spent).coerceAtLeast(0L) else 0L
        return Check(g, status, status == Status.READY || status == Status.CLEARED, spent, g.thresholdNano, gap, status == Status.CLEARED)
    }

    /** 中央广场排行榜 / 副本导览牌：全部 Boss，按身价从低到高 */
    fun board(questIdx: Int, spentNano: Long, world: WorldState): List<Check> =
        TABLE.sortedBy { it.thresholdUsd }.mapNotNull { check(it.nodeId, questIdx, spentNano, world) }
}

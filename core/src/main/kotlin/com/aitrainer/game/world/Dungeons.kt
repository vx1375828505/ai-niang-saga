package com.aitrainer.game.world

import com.aitrainer.game.Campaign
import com.aitrainer.game.Story

/**
 * 副本与收服（系统侧，2026-12-15，老板原话「初始就三个 ai，其他 ai 全部做成副本」「打败他们就能收服」）。
 *
 * - 开局三个搭档：Kimi、千问、豆包（STARTERS，和 Campaign.starters 同一份）。开局三个都给（可改，见 docs/ROADMAP.md）。
 * - 其余 26 个 AI 娘每人一个副本，副本入口按主线进度开门（unlockQuest = 主线走到第几段，Story.QUESTS 下标）。
 * - 进副本：先打本图精英怪守门，再打她本人。第一次打赢收服；以后随时重打，越打越难，只给奖励不再收服。
 * - 四种副本：
 *   MAIN  主线大厦 Boss 本人就是 AI 娘（GPT、Claude）：入口 = 那张图的大厦门，打的就是主线那一战；
 *   STORY 主线剧情里的一战（DeepSeek，主线「ds2025」）：有自己的副本门，主线目标指向这扇门；
 *   BOSS  大副本（Gemini、Grok）：大门楼，Boss 级数值，带必杀大招；
 *   NORMAL 普通副本：其余 22 个。
 * - 数值都按「Boss 不能弱」定：见 Tuning。主线 Boss 的加强在 BossTuning（PR #46）。
 * - 存档：WorldState.dungeons（已收服过的副本）+ dungeonWins（重打赢的次数）。老存档里已经有的 AI 娘，副本直接算通关。
 */
object Dungeons {
    val STARTERS: List<String> get() = Campaign.starters

    enum class Kind { MAIN, STORY, BOSS, NORMAL }

    /** 对手数值倍率（套在她本人的基础数值上）；ult = 有必杀大招（战斗引擎 ULT 合进 main 后生效） */
    data class Tuning(val hpMul: Float, val atkMul: Float, val defMul: Float, val ult: Boolean)

    object Tunings {
        val NORMAL = Tuning(2.2f, 1.25f, 1.15f, ult = false)
        val BOSS = Tuning(3.6f, 1.45f, 1.3f, ult = true)
        /** 主线 Boss 由主线战（BossTuning）负责，这里不再叠倍率 */
        val MAIN = Tuning(1f, 1f, 1f, ult = false)
        /** 守门精英怪 */
        val ELITE = Tuning(1.8f, 1.2f, 1.1f, ult = false)
    }

    data class Dungeon(
        /** 副本 id = AI 娘 id（cards.json / market.json） */
        val id: String,
        /** 入口所在地图（WorldTree.WORLD 的 id） */
        val nodeId: String,
        val kind: Kind,
        /** 主线走到第几段（questIdx >= 这个数）才开门 */
        val unlockQuest: Int,
        /** 第一次挑战时她本人的等级 */
        val lv: Int,
        /** MAIN/STORY：对应的主线段 id */
        val mainQuest: String? = null
    ) {
        val tuning get() = when (kind) {
            Kind.MAIN -> Tunings.MAIN
            Kind.BOSS -> Tunings.BOSS
            else -> Tunings.NORMAL
        }
    }

    private fun q(id: String) = Story.QUESTS.indexOfFirst { it.id == id }.also { require(it >= 0) { id } }
    private fun lvFor(unlock: Int, kind: Kind) =
        Story.START_LV + unlock * Story.LV_PER_QUEST + if (kind == Kind.BOSS) 6 else 3

    private fun normal(id: String, node: String, unlock: Int) = Dungeon(id, node, Kind.NORMAL, unlock, lvFor(unlock, Kind.NORMAL))
    private fun boss(id: String, node: String, unlock: Int) = Dungeon(id, node, Kind.BOSS, unlock, lvFor(unlock, Kind.BOSS))
    private fun main(id: String, node: String, quest: String): Dungeon {
        val i = q(quest)
        val b = Story.QUESTS[i].boss
        return Dungeon(id, node, Kind.MAIN, i, b?.lv ?: lvFor(i, Kind.MAIN), quest)
    }

    /** 2022 = 主线第 1 段起，2023 = 第 2 段起，2025 = 第 4 段起（和 Story.NPCS 的 fromQ 一致，按真实发布年份） */
    private const val Y2022 = 1
    private const val Y2023 = 2
    private const val Y2025 = 4

    /** 顺序：剧情图在前，新的只往后加；id 永远不改（存档里存的是 id） */
    val ALL: List<Dungeon> by lazy {
        listOf(
            main("gpt", "launch", "launch2022"),
            main("claude", "valley", "distill2026"),
            Dungeon("deepseek", "datacenter", Kind.STORY, q("ds2025"), lvFor(q("ds2025"), Kind.STORY), "ds2025"),
            boss("grok", "xhq", q("musk2026")),
            boss("gemini", "google", 3),
            normal("nemotron", "exchange", Y2025),
            normal("cohere", "cohere", Y2023),
            normal("cursor", "cursor", Y2023),
            normal("ascend", "huawei", Y2023),
            normal("llama", "meta", Y2023),
            normal("mistral", "mistral", Y2023),
            normal("glm", "zhipu", Y2023),
            normal("ollama", "workshop", Y2023),
            normal("rwkv", "workshop", Y2023),
            normal("moss", "workshop", Y2023),
            normal("ernie", "baidu", Y2023),
            normal("hunyuan", "tencent", Y2023),
            normal("ling", "ant", Y2025),
            normal("longcat", "meituan", Y2025),
            normal("mimo", "xiaomi", Y2025),
            normal("minimax", "minimax", Y2023),
            normal("stepfun", "stepfun", Y2025),
            normal("unisound", "unisound", Y2023),
            normal("comfyui", "studio", Y2023),
            normal("stability", "stability", Y2022),
            normal("suno", "suno", Y2023)
        )
    }

    private val byId by lazy { ALL.associateBy { it.id } }
    fun of(id: String): Dungeon? = byId[id]
    fun on(nodeId: String) = ALL.filter { it.nodeId == nodeId }
    /** 主线目标指向哪个副本（MAIN/STORY） */
    fun forQuest(questId: String) = ALL.firstOrNull { it.mainQuest == questId }

    enum class Status { STORY_LOCKED, READY, CLEARED }

    fun status(d: Dungeon, questIdx: Int, state: WorldState): Status = when {
        d.id in state.dungeons -> Status.CLEARED
        questIdx < d.unlockQuest -> Status.STORY_LOCKED
        else -> Status.READY
    }

    /** 一场副本挑战：先打守门精英怪，再打她本人 */
    data class Run(val dungeon: Dungeon, val guard: String, val guardLv: Int, val foe: String, val foeLv: Int,
                   val tuning: Tuning, val isReplay: Boolean)

    /** 等级：第一次 = max(副本等级, 队伍等级 + 1)；重打 = max(副本等级, 队伍等级 + 3 + min(胜场, 5)) */
    fun run(d: Dungeon, teamLv: Int, state: WorldState): Run {
        val replay = d.id in state.dungeons
        val wins = state.dungeonWins[d.id] ?: 0
        val lv = if (replay) maxOf(d.lv, teamLv + 3 + wins.coerceIn(0, ReplayRules.MAX_EXTRA_LV)) else maxOf(d.lv, teamLv + 1)
        val guard = Spawns.eliteOf(d.nodeId)
        return Run(d, guard, maxOf(1, lv - 2), d.id, lv, d.tuning, replay)
    }

    data class Win(val state: WorldState, val recruit: String?, val reward: ReplayRules.Reward)

    /**
     * 打赢副本。owned = 现在队里+候补已有的 AI 娘。
     * 第一次打赢且还没有她 → recruit = 她；已经有了（老存档、开局搭档）不重复加。
     * 重打 → 不收服，奖励照 ReplayRules（第一次重打 2 罐饮料，之后 1 罐）。
     */
    fun win(d: Dungeon, state: WorldState, owned: Set<String>, drinks: Int): Win {
        val first = d.id !in state.dungeons
        return if (first) {
            Win(state.clearDungeon(d.id), d.id.takeIf { it !in owned }, ReplayRules.Reward(0))
        } else {
            val wins = state.dungeonWins[d.id] ?: 0
            Win(state.winDungeon(d.id), null, ReplayRules.reward(wins, drinks))
        }
    }
}

/**
 * 野怪和精英怪（2026-12-15）：每张图一到两个普通刷新区 + 一个精英区，区域在 MapLayouts 里。
 * 怪的样子沿用 Wild.Beast（7 种），精英 = 同一种怪的强化版（更大、发光、名字前加「精英」）。
 * 都不能收服，只给经验/钱；普通怪走 24 步刷新，精英 120 步。
 */
object Spawns {
    const val RESPAWN_STEPS = 24
    const val ELITE_RESPAWN_STEPS = 120
    const val ELITE_EXTRA_LV = 4

    /** 普通野怪等级 = 队伍等级 + 怪自身强度 - 2 + 地图层数；精英再 +4 */
    fun level(teamLv: Int, strength: Int, depth: Int, elite: Boolean) =
        (teamLv + strength - 2 + depth + if (elite) ELITE_EXTRA_LV else 0).coerceAtLeast(1)

    fun zones(nodeId: String): List<SpawnZone> = Layouts.of(nodeId)?.spawns.orEmpty()

    /** 本图精英怪（副本守门也用它） */
    fun eliteOf(nodeId: String): String = zones(nodeId).firstOrNull { it.elite }?.beasts?.firstOrNull() ?: "spam"
}

package com.aitrainer.game.world

import com.aitrainer.game.Story

/**
 * 多地图存档字段（2026-12-15）。存成一行文本：手机本地 Preferences 的 "world" 键，和 .md 存档里的 "world" 字段。
 * - currentMapId / inInterior / mapX, mapY：玩家现在在哪张图、是不是在大厦里、图上坐标（-1 = 用这张图的默认入口）。
 * - unlocked：身价门槛达标过的 Boss 节点（粘住，不因退款再锁）。
 * - cleared：已击败的 Boss 节点。主线 Boss 以 questIdx 为准，每次读档 reconcile 一遍。
 * - replayWins：每个节点重打赢了几次（决定重打等级和奖励）。
 * - dungeons：已经第一次打赢过的副本（= 已收服过那位 AI 娘）；dungeonWins：副本重打赢了几次。
 *   老存档没有这两项 → 读档时按「队里+候补已有的 AI 娘」补成已通关（reconcile 的 owned）。
 *   v1.5.0 的旧代码读到新存档会忽略不认识的 dg/dw 两项，回退安装也不会坏档。
 * 兼容 v1.5.0：老存档没有这个字段 → decode 按主线进度和老坐标推出来；当前主线那位 Boss 直接视为已解锁，不会被新门槛卡住。
 * 解析容错：未知节点 id、坏数字一律丢掉，不会读档失败。
 */
data class WorldState(
    val currentMapId: String = WorldTree.PLAZA,
    val inInterior: Boolean = false,
    val mapX: Int = -1,
    val mapY: Int = -1,
    val unlocked: Set<String> = emptySet(),
    val cleared: Set<String> = emptySet(),
    val replayWins: Map<String, Int> = emptyMap(),
    val dungeons: Set<String> = emptySet(),
    val dungeonWins: Map<String, Int> = emptyMap()
) {
    /** 走进某张图（从广场或相邻节点），坐标交给前端放到入口 */
    fun enter(nodeId: String, x: Int = -1, y: Int = -1): WorldState =
        if (!WorldTree.has(nodeId)) this else copy(currentMapId = nodeId, inInterior = false, mapX = x, mapY = y)

    fun moveTo(x: Int, y: Int) = copy(mapX = x, mapY = y)

    /** 进当前图的大厦；野外图没有大厦，不变 */
    fun enterInterior(): WorldState =
        if (WorldTree.interiorOf(currentMapId) == null) this else copy(inInterior = true)

    fun leaveInterior() = copy(inInterior = false)

    /** 第一次挑战时身价达标，记下来 */
    fun unlock(nodeId: String) = if (BossGates.gate(nodeId) == null) this else copy(unlocked = unlocked + nodeId)

    fun clear(nodeId: String) = if (BossGates.gate(nodeId) == null) this else copy(unlocked = unlocked + nodeId, cleared = cleared + nodeId)

    fun wins(nodeId: String) = replayWins[nodeId] ?: 0

    fun winReplay(nodeId: String): WorldState =
        if (BossGates.gate(nodeId) == null) this
        else copy(replayWins = replayWins + (nodeId to (wins(nodeId) + 1).coerceAtMost(MAX_WINS)))

    /** 第一次打赢副本（收服） */
    fun clearDungeon(id: String) = if (Dungeons.of(id) == null) this else copy(dungeons = dungeons + id)

    /** 副本重打赢一次 */
    fun winDungeon(id: String): WorldState =
        if (id !in dungeons) this
        else copy(dungeonWins = dungeonWins + (id to ((dungeonWins[id] ?: 0) + 1).coerceAtMost(MAX_WINS)))

    /**
     * 以主线进度为准补齐：打过的主线 Boss 算通关，正在打的这位算已解锁（老存档不被新门槛卡住）。
     * owned = 队里+候补已有的 AI 娘：她们的副本算已通关（老存档、开局搭档都不会被要求再打一次才算收服）。
     * 主线那几场（MAIN/STORY 副本）打过了也算通关。
     */
    fun reconcile(questIdx: Int, owned: Set<String> = emptySet()): WorldState {
        val done = BossGates.TABLE.filter { BossGates.questIndex(it.questId) < questIdx }.map { it.nodeId }
        val current = BossGates.TABLE.filter { BossGates.questIndex(it.questId) == questIdx }.map { it.nodeId }
        val dg = Dungeons.ALL.filter { d ->
            d.id in owned || (d.mainQuest != null && Story.QUESTS.indexOfFirst { it.id == d.mainQuest } < questIdx)
        }.map { it.id }
        return copy(unlocked = unlocked + done + current, cleared = cleared + done, dungeons = dungeons + dg)
    }

    fun encode(): String = buildString {
        append("v").append(VERSION)
        append("|map=").append(currentMapId)
        append("|in=").append(if (inInterior) 1 else 0)
        append("|x=").append(mapX)
        append("|y=").append(mapY)
        append("|unlocked=").append(unlocked.sorted().joinToString(","))
        append("|cleared=").append(cleared.sorted().joinToString(","))
        append("|wins=").append(replayWins.toSortedMap().entries.joinToString(",") { "${it.key}:${it.value}" })
        append("|dg=").append(dungeons.sorted().joinToString(","))
        append("|dw=").append(dungeonWins.toSortedMap().entries.joinToString(",") { "${it.key}:${it.value}" })
    }

    companion object {
        const val VERSION = 1
        const val MAX_WINS = 9999

        /** v1.5.0 老存档迁移：没有 world 字段时用 */
        fun migrate(questIdx: Int, legacyX: Int, legacyY: Int, owned: Set<String> = emptySet()): WorldState {
            val onMap = legacyX >= 0 && legacyY >= 0 && Story.walkable(Story.tile(legacyX, legacyY))
            val node = if (onMap) WorldTree.nodeForLegacy(legacyX, legacyY) else WorldTree.PLAZA
            return WorldState(currentMapId = node).reconcile(questIdx, owned)
        }

        /**
         * 读档入口：raw 为空或不认识 → 按老存档迁移；认得 → 解析后再 reconcile。
         * legacyX/legacyY 是老 28×40 大图上的坐标（Preferences 的 px/py、.md 的 pos）。
         */
        fun decode(raw: String?, questIdx: Int, legacyX: Int = -1, legacyY: Int = -1, owned: Set<String> = emptySet()): WorldState {
            val text = raw?.trim().orEmpty()
            if (!text.startsWith("v")) return migrate(questIdx, legacyX, legacyY, owned)
            val parts = text.split('|')
            val ver = parts.first().drop(1).toIntOrNull() ?: return migrate(questIdx, legacyX, legacyY, owned)
            if (ver < 1) return migrate(questIdx, legacyX, legacyY, owned)
            val kv = parts.drop(1).associate { it.substringBefore('=') to it.substringAfter('=', "") }
            fun ids(key: String) = kv[key].orEmpty().split(',').filter { BossGates.gate(it) != null }.toSet()
            val map = kv["map"].orEmpty().takeIf { WorldTree.has(it) } ?: WorldTree.PLAZA
            val inside = kv["in"] == "1" && WorldTree.interiorOf(map) != null
            val wins = kv["wins"].orEmpty().split(',').mapNotNull { e ->
                val id = e.substringBefore(':')
                val n = e.substringAfter(':', "").toIntOrNull() ?: return@mapNotNull null
                if (BossGates.gate(id) == null || n <= 0) null else id to n.coerceAtMost(MAX_WINS)
            }.toMap()
            val dg = kv["dg"].orEmpty().split(',').filter { Dungeons.of(it) != null }.toSet()
            val dw = kv["dw"].orEmpty().split(',').mapNotNull { e ->
                val id = e.substringBefore(':')
                val n = e.substringAfter(':', "").toIntOrNull() ?: return@mapNotNull null
                if (id !in dg || n <= 0) null else id to n.coerceAtMost(MAX_WINS)
            }.toMap()
            return WorldState(
                currentMapId = map,
                inInterior = inside,
                mapX = kv["x"]?.toIntOrNull()?.coerceAtLeast(-1) ?: -1,
                mapY = kv["y"]?.toIntOrNull()?.coerceAtLeast(-1) ?: -1,
                unlocked = ids("unlocked"),
                cleared = ids("cleared"),
                replayWins = wins,
                dungeons = dg,
                dungeonWins = dw
            ).reconcile(questIdx, owned)
        }
    }
}

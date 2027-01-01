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
    val dungeonWins: Map<String, Int> = emptyMap(),
    /** 打败过的 AI 老板（地图 id）：这栋楼归玩家，广场排行榜显示玩家名字 */
    val beaten: Set<String> = emptySet(),
    /** 每位老板连输几次（打赢清零），每次 +10% 血攻，最多 5 层 */
    val bossLosses: Map<String, Int> = emptyMap(),
    /** 背包（v1.5.0 老存档没有：读档时用老的能量饮料数补） */
    val bag: Bag = Bag(),
    /** 玩家总金额里已经花掉的（商店、门票），纳美元。可用余额 = Market.total() − paidNano − convertedNano（Economy.balance） */
    val paidNano: Long = 0L,
    /** 已兑换成金币的累计显示金额（纳游戏美元，50 显示金额 = 20_000L 纳游戏美元 = 1 金币）。 */
    val convertedNano: Long = 0L,
    /** 独立金币钱包余额（由累计显示金额兑换得来，不与 $ 混用）。 */
    val gold: Long = 0L,
    /** 每位 AI 娘的战斗记录（数值面板用），key = AI 娘 id */
    val records: Map<String, Record> = emptyMap(),
    /** 免门票一次的老板（v1.5.0 老存档迁移时正站在门口的那位主线 Boss）；进场时用掉 */
    val passes: Set<String> = emptySet(),
    /** 市值觉醒开启后打败的老板：公司市值记为玩家资产（只显示，不能花，AiBosses.assetsUsd） */
    val captured: Set<String> = emptySet(),
    /** 卡 3：临时信标坐标（格式 mapId:x:y，空串表示未登记） */
    val beacon: String = "",
    /** 路线索引剩余步数与目标 id */
    val routeSteps: Int = 0,
    val routeTarget: String = "",
    /** 区域测绘包：永久测绘过的地图 id */
    val surveyedMaps: Set<String> = emptySet(),
    /** 野怪探测器剩余步数 */
    val detectorSteps: Int = 0,
    /** 信号隔离器剩余步数 */
    val isolatorSteps: Int = 0,
    /** 诱敌信号本周期已使用过的野怪区域 id */
    val luredZones: Set<String> = emptySet(),
    /** 队伍编组U盘：永久新增预设位（0..3） */
    val presetSlots: Int = 0,
    /** 角色记忆芯片：已解锁回忆档案的角色 id */
    val memoryArchives: Set<String> = emptySet(),
    /** 公司访问证：已解锁资料档案的公司/老板节点 id */
    val companyArchives: Set<String> = emptySet(),
    /** 发布会回顾券：已记录可回顾的已完成发布会 id */
    val keynoteRecaps: Set<String> = emptySet(),
    /** 战斗复盘报告：最近一场战斗快照（dmg:cost:won） */
    val lastBattleReport: String = "",
    /** 传送台激活核心：已永久激活的预留传送台节点 id */
    val activatedPortals: Set<String> = emptySet(),
    /** 仓库扩展模块：功能道具 id → 扩展次数（0..2，每次 +10） */
    val stackExt: Map<String, Int> = emptyMap()
) {
    /** 某道具的当前有效堆叠上限（含仓库扩展模块加成） */
    fun effectiveStackCap(itemId: String): Int {
        val base = Items.def(itemId)?.stackCap ?: return 0
        val ext = (stackExt[itemId] ?: 0).coerceIn(0, 2)
        return base + ext * 10
    }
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

    fun losses(nodeId: String) = bossLosses[nodeId] ?: 0

    /** 挑战 AI 老板输了（全员阵亡）：下次更强 */
    fun loseBoss(nodeId: String): WorldState =
        if (AiBosses.of(nodeId) == null) this
        else copy(bossLosses = bossLosses + (nodeId to (losses(nodeId) + 1).coerceAtMost(AiBosses.MAX_LOSS_STACKS)))

    /** 打败 AI 老板：归玩家所有，连输记录清零；市值觉醒已开启的话，公司市值记进玩家资产 */
    fun beatBoss(nodeId: String): WorldState =
        if (AiBosses.of(nodeId) == null) this
        else copy(beaten = beaten + nodeId, bossLosses = bossLosses - nodeId,
            unlocked = if (BossGates.gate(nodeId) != null) unlocked + nodeId else unlocked,
            captured = if (AiBosses.capitalOn(this)) captured + nodeId else captured)

    fun withBag(b: Bag) = copy(bag = b)

    fun record(id: String) = records[id] ?: Record()

    /**
     * 一场仗打完记一笔。fielded = 这场真正上过场的 AI 娘（换上场过的都算）；
     * damage / kos = 每位打出的伤害、打倒的对手数。玩家本人不上场，不记。
     */
    fun recordFight(fielded: Collection<String>, won: Boolean, damage: Map<String, Long> = emptyMap(),
                    kos: Map<String, Int> = emptyMap()): WorldState {
        if (fielded.isEmpty()) return this
        val next = records.toMutableMap()
        for (id in fielded.toSet()) {
            if (id.isBlank() || id.any { it == ',' || it == ':' || it == '|' }) continue
            val r = record(id)
            next[id] = r.copy(
                battles = (r.battles + 1).coerceAtMost(Record.CAP),
                wins = (r.wins + if (won) 1 else 0).coerceAtMost(Record.CAP),
                losses = (r.losses + if (won) 0 else 1).coerceAtMost(Record.CAP),
                damage = (r.damage + (damage[id] ?: 0L).coerceAtLeast(0L)).coerceAtMost(Long.MAX_VALUE / 2),
                kos = (r.kos + (kos[id] ?: 0).coerceAtLeast(0)).coerceAtMost(Record.CAP)
            )
        }
        return copy(records = next)
    }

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
        return copy(unlocked = unlocked + done + current, cleared = cleared + done, dungeons = dungeons + dg, beaten = beaten + done)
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
        append("|cb=").append(beaten.sorted().joinToString(","))
        append("|bl=").append(bossLosses.toSortedMap().entries.joinToString(",") { "${it.key}:${it.value}" })
        append("|bag=").append(bag.encode())
        append("|paid=").append(paidNano)
        append("|cnv=").append(convertedNano)
        append("|gold=").append(gold)
        append("|pass=").append(passes.sorted().joinToString(","))
        append("|cap=").append(captured.sorted().joinToString(","))
        append("|rec=").append(records.toSortedMap().entries.joinToString(",") { "${it.key}:${it.value.encode()}" })
        if (beacon.isNotEmpty()) append("|bcn=").append(beacon)
        if (routeSteps > 0) append("|rt=").append(routeSteps).append(":").append(routeTarget)
        if (surveyedMaps.isNotEmpty()) append("|srv=").append(surveyedMaps.sorted().joinToString(","))
        if (detectorSteps > 0) append("|det=").append(detectorSteps)
        if (isolatorSteps > 0) append("|iso=").append(isolatorSteps)
        if (luredZones.isNotEmpty()) append("|lure=").append(luredZones.sorted().joinToString(","))
        if (presetSlots > 0) append("|psl=").append(presetSlots.coerceIn(0, 3))
        if (memoryArchives.isNotEmpty()) append("|mem=").append(memoryArchives.sorted().joinToString(","))
        if (companyArchives.isNotEmpty()) append("|cmp=").append(companyArchives.sorted().joinToString(","))
        if (keynoteRecaps.isNotEmpty()) append("|knr=").append(keynoteRecaps.sorted().joinToString(","))
        if (lastBattleReport.isNotEmpty()) append("|lbr=").append(lastBattleReport)
        if (activatedPortals.isNotEmpty()) append("|prt=").append(activatedPortals.sorted().joinToString(","))
        if (stackExt.isNotEmpty()) append("|ext=").append(stackExt.toSortedMap().entries.joinToString(",") { "${it.key}:${it.value}" })
    }

    companion object {
        const val VERSION = 1
        const val MAX_WINS = 9999

        /** v1.5.0 老存档迁移：没有 world 字段时用 */
        fun migrate(questIdx: Int, legacyX: Int, legacyY: Int, owned: Set<String> = emptySet(), legacyDrinks: Int = Story.DRINKS): WorldState {
            val onMap = legacyX >= 0 && legacyY >= 0 && Story.walkable(Story.tile(legacyX, legacyY))
            val node = if (onMap) WorldTree.nodeForLegacy(legacyX, legacyY) else WorldTree.PLAZA
            val current = BossGates.TABLE.filter { BossGates.questIndex(it.questId) == questIdx }.map { it.nodeId }.toSet()
            return WorldState(currentMapId = node, bag = Bag.fromLegacy(legacyDrinks), passes = current).reconcile(questIdx, owned)
        }

        /**
         * 读档入口：raw 为空或不认识 → 按老存档迁移；认得 → 解析后再 reconcile。
         * legacyX/legacyY 是老 28×40 大图上的坐标（Preferences 的 px/py、.md 的 pos）。
         */
        /** @param legacyDrinks 存档里老的能量饮料数：world 字段里还没有背包（v1.5.0 或 #47 的存档）时并进背包 */
        fun decode(raw: String?, questIdx: Int, legacyX: Int = -1, legacyY: Int = -1, owned: Set<String> = emptySet(),
                   legacyDrinks: Int = Story.DRINKS): WorldState {
            val text = raw?.trim().orEmpty()
            if (!text.startsWith("v")) return migrate(questIdx, legacyX, legacyY, owned, legacyDrinks)
            val parts = text.split('|')
            val ver = parts.first().drop(1).toIntOrNull() ?: return migrate(questIdx, legacyX, legacyY, owned, legacyDrinks)
            if (ver < 1) return migrate(questIdx, legacyX, legacyY, owned, legacyDrinks)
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
            val cb = kv["cb"].orEmpty().split(',').filter { AiBosses.of(it) != null }.toSet()
            val bl = kv["bl"].orEmpty().split(',').mapNotNull { e ->
                val id = e.substringBefore(':')
                val n = e.substringAfter(':', "").toIntOrNull() ?: return@mapNotNull null
                if (AiBosses.of(id) == null || n <= 0) null else id to n.coerceAtMost(AiBosses.MAX_LOSS_STACKS)
            }.toMap()
            val extMap = kv["ext"].orEmpty().split(',').mapNotNull { e ->
                val id = e.substringBefore(':')
                val n = e.substringAfter(':', "").toIntOrNull()?.coerceIn(1, 2) ?: return@mapNotNull null
                if (id !in Items.UTILITY_IDS) null else id to n
            }.toMap()
            val bag = if ("bag" in kv) Bag.decode(kv["bag"], extMap) else Bag.fromLegacy(legacyDrinks)
            val paid = kv["paid"]?.toLongOrNull()?.coerceIn(0L, Long.MAX_VALUE / 2) ?: 0L
            val converted = kv["cnv"]?.toLongOrNull()?.coerceIn(0L, Long.MAX_VALUE / 2) ?: 0L
            val gold = kv["gold"]?.toLongOrNull()?.coerceIn(0L, Long.MAX_VALUE / 2) ?: 0L
            val rec = kv["rec"].orEmpty().split(',').mapNotNull { e ->
                val id = e.substringBefore(':')
                val r = Record.decode(e.substringAfter(':', "")) ?: return@mapNotNull null
                if (id.isBlank()) null else id to r
            }.toMap()
            val rtRaw = kv["rt"].orEmpty()
            val rtSteps = rtRaw.substringBefore(':').toIntOrNull()?.coerceIn(0, 120) ?: 0
            val rtTarget = if (rtSteps > 0) rtRaw.substringAfter(':', "") else ""
            return WorldState(
                currentMapId = map,
                inInterior = inside,
                mapX = kv["x"]?.toIntOrNull()?.coerceAtLeast(-1) ?: -1,
                mapY = kv["y"]?.toIntOrNull()?.coerceAtLeast(-1) ?: -1,
                unlocked = ids("unlocked"),
                cleared = ids("cleared"),
                replayWins = wins,
                dungeons = dg,
                dungeonWins = dw,
                beaten = cb,
                bossLosses = bl,
                bag = bag,
                paidNano = paid,
                convertedNano = converted,
                gold = gold,
                records = rec,
                passes = kv["pass"].orEmpty().split(',').filter { AiBosses.of(it) != null }.toSet(),
                captured = kv["cap"].orEmpty().split(',').filter { it in cb }.toSet(),
                beacon = kv["bcn"].orEmpty(),
                routeSteps = rtSteps,
                routeTarget = rtTarget,
                surveyedMaps = kv["srv"].orEmpty().split(',').filter { WorldTree.has(it) }.toSet(),
                detectorSteps = kv["det"]?.toIntOrNull()?.coerceIn(0, 120) ?: 0,
                isolatorSteps = kv["iso"]?.toIntOrNull()?.coerceIn(0, 24) ?: 0,
                luredZones = kv["lure"].orEmpty().split(',').filter { it.isNotBlank() }.toSet(),
                presetSlots = kv["psl"]?.toIntOrNull()?.coerceIn(0, 3) ?: 0,
                memoryArchives = kv["mem"].orEmpty().split(',').filter { it.isNotBlank() }.toSet(),
                companyArchives = kv["cmp"].orEmpty().split(',').filter { AiBosses.of(it) != null }.toSet(),
                keynoteRecaps = kv["knr"].orEmpty().split(',').filter { it.isNotBlank() }.toSet(),
                lastBattleReport = kv["lbr"].orEmpty(),
                activatedPortals = kv["prt"].orEmpty().split(',').filter { WorldTree.has(it) }.toSet(),
                stackExt = extMap
            ).reconcile(questIdx, owned)
        }
    }
}

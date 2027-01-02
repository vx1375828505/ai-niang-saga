package com.aitrainer.game.world

import com.aitrainer.game.Story
import com.aitrainer.game.WildRules

/**
 * 纯 Kotlin 地图落点判定、NPC 碰撞筛选与退格校验（零 libGDX 依赖）。
 * 保持 32 张地图行走后的事件触发优先级（传送门 > 主线目标 > 副本门 > 建筑门 > 榜单 > 营地 > 野怪）与原实现完全一致。
 */
object MapStepResolver {

    sealed interface ArrivalEvent {
        data class PortalHit(val portal: Portal) : ArrivalEvent
        data class QuestJoinCard(val quest: Story.Quest) : ArrivalEvent
        data class EnterBuilding(val nodeId: String) : ArrivalEvent
        data class OpenDungeonGate(val dungeonId: String) : ArrivalEvent
        data class AssocDoor(val joinQuest: Story.Quest?) : ArrivalEvent
        object OpenPlazaBoard : ArrivalEvent
        object CampHeal : ArrivalEvent
        data class WildSpawn(val zone: SpawnZone, val beastId: String) : ArrivalEvent
        object None : ArrivalEvent
    }

    /** 查询指定坐标上的可见 NPC（劲敌仅在 arena2023 主线阶段出现）。 */
    fun npcAt(layout: MapLayout, x: Int, y: Int, currentQuestId: String?): NpcSpot? =
        layout.npcs.firstOrNull { spot ->
            spot.at.x == x && spot.at.y == y && (spot.id != "rival" || currentQuestId == "arena2023")
        }

    /** 查询指定坐标上当前可触发的刷怪区与野怪规格。 */
    fun spawnSpecAt(
        layout: MapLayout,
        x: Int,
        y: Int,
        partyEmpty: Boolean,
        spawnCooldowns: Map<String, Int>,
        spawnPicks: Map<String, Int>
    ): Pair<SpawnZone, WildRules.Spec>? {
        if (partyEmpty) return null
        for (z in layout.spawns) {
            if ((spawnCooldowns[z.id] ?: 0) > 0) continue
            val anchor = MapNavigation.zoneAnchor(layout, z) ?: continue
            if (anchor.first == x && anchor.second == y) {
                val beastId = MapNavigation.zoneBeastId(z, spawnPicks) ?: continue
                val spec = WildRules.byId[beastId] ?: continue
                return z to spec
            }
        }
        return null
    }

    /** 按既有优先级解析玩家走到 (x, y) 后触发的世界交互事件。 */
    fun resolveArrival(
        layout: MapLayout,
        x: Int,
        y: Int,
        pathEmpty: Boolean,
        currentQuest: Story.Quest?,
        autoQuestId: String?,
        partyEmpty: Boolean,
        spawnCooldowns: Map<String, Int>,
        spawnPicks: Map<String, Int>
    ): ArrivalEvent {
        layout.portalAt(x, y)?.let { return ArrivalEvent.PortalHit(it) }

        if (currentQuest != null) {
            val (qNode, qCell) = MapNavigation.questLocation(currentQuest)
            if (qNode == layout.id && qCell.x == x && qCell.y == y && pathEmpty) {
                when {
                    currentQuest.id == "join" -> return ArrivalEvent.QuestJoinCard(currentQuest)
                    currentQuest.boss != null &&
                        (AiBosses.of(layout.id) != null || WorldTree.interiorOf(layout.id) != null) ->
                        return ArrivalEvent.EnterBuilding(layout.id)
                    currentQuest.id == "ds2025" -> return ArrivalEvent.OpenDungeonGate("deepseek")
                }
            }
        }

        val gate = layout.gateAt(x, y)
        if (gate != null && pathEmpty) {
            return ArrivalEvent.OpenDungeonGate(gate.dungeon)
        }

        val ch = layout.tile(x, y)
        if (ch == 'D' && pathEmpty) {
            if (layout.assoc?.door?.let { it.x == x && it.y == y } == true) {
                return ArrivalEvent.AssocDoor(if (currentQuest?.id == "join") currentQuest else null)
            }
            if (layout.building?.door?.let { it.x == x && it.y == y } == true &&
                (AiBosses.of(layout.id) != null || WorldTree.interiorOf(layout.id) != null)
            ) {
                return ArrivalEvent.EnterBuilding(layout.id)
            }
        }

        if (layout.board?.use?.let { it.x == x && it.y == y } == true && pathEmpty) {
            return ArrivalEvent.OpenPlazaBoard
        }

        if (ch == 'H' && (pathEmpty || layout.camp == Cell(x, y))) {
            return ArrivalEvent.CampHeal
        }

        if (autoQuestId == null) {
            spawnSpecAt(layout, x, y, partyEmpty, spawnCooldowns, spawnPicks)?.let { (zone, spec) ->
                return ArrivalEvent.WildSpawn(zone, spec.id)
            }
        }

        return ArrivalEvent.None
    }

    /** 校验取消场景卡或战败退后一格时目标格是否可安全站立。 */
    fun canStepBack(
        layout: MapLayout,
        x: Int,
        y: Int,
        currentQuestId: String?,
        checkGate: Boolean = false
    ): Boolean {
        if (!layout.walkable(x, y)) return false
        if (npcAt(layout, x, y, currentQuestId) != null) return false
        if (checkGate && layout.gateAt(x, y) != null) return false
        return true
    }
}

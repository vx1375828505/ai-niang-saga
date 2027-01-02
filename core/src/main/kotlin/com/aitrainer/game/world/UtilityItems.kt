package com.aitrainer.game.world

import com.aitrainer.game.battle.Fighter
import kotlin.math.roundToInt

/**
 * 20 种金币商城功能道具（卡 3）：全部仅限战斗外安全状态使用。
 * 任何失败守卫都不扣金币、不消耗背包道具。
 * 传送台激活只允许已合法到达并满足既有条件的节点，不绕剧情/门票/新地图。
 */
object UtilityItems {
    enum class Fail {
        IN_BATTLE, UNKNOWN, NOT_UTILITY, NONE_LEFT, BAD_TARGET, NOT_REACHED,
        NO_BEACON, FULL_HP, MAX_SLOTS, ALREADY_UNLOCKED, MAX_EXTENDED,
        ALREADY_LURED, NOT_DEFEATED, NO_REPORT, NO_CLUES
    }

    data class Context(
        val inBattle: Boolean = false,
        val mapId: String = WorldTree.PLAZA,
        val x: Int = 14,
        val y: Int = 14,
        val targetId: String = "",
        val ownedIds: Set<String> = emptySet(),
        val completedQuests: Set<String> = emptySet(),
        val openClues: List<String> = emptyList(),
        val party: List<Fighter> = emptyList(),
        val reachedNodes: Set<String> = setOf(WorldTree.PLAZA)
    )

    data class Result(
        val world: WorldState,
        val party: List<Fighter> = emptyList(),
        val teleportTo: Triple<String, Int, Int>? = null,
        val info: String = "",
        val fail: Fail? = null,
        val sandboxFoeId: String? = null,
        val triggerCampHeal: Boolean = false,
        val lureReduceSteps: Int = 0
    )

    /** 地图每走一步递减功能道具持续步数 */
    fun stepWorld(w: WorldState): WorldState = w.copy(
        routeSteps = (w.routeSteps - 1).coerceAtLeast(0),
        routeTarget = if (w.routeSteps <= 1) "" else w.routeTarget,
        detectorSteps = (w.detectorSteps - 1).coerceAtLeast(0),
        isolatorSteps = (w.isolatorSteps - 1).coerceAtLeast(0)
    )

    /** 解码已登记的临时信标 */
    fun parseBeacon(raw: String): Triple<String, Int, Int>? {
        if (raw.isBlank()) return null
        val p = raw.split(':')
        if (p.size != 3) return null
        val mapId = p[0]
        if (!WorldTree.has(mapId)) return null
        val x = p[1].toIntOrNull() ?: return null
        val y = p[2].toIntOrNull() ?: return null
        if (x < 0 || y < 0) return null
        return Triple(mapId, x, y)
    }

    fun use(itemId: String, w: WorldState, ctx: Context): Result {
        fun fail(f: Fail) = Result(w, ctx.party, fail = f)
        if (ctx.inBattle) return fail(Fail.IN_BATTLE)
        val def = Items.def(itemId) ?: return fail(Fail.UNKNOWN)
        if (def.kind == Items.Kind.BATTLE) return fail(Fail.NOT_UTILITY)
        if (!w.bag.has(itemId)) return fail(Fail.NONE_LEFT)
        val spent = w.withBag(w.bag.take(itemId)!!)

        return when (itemId) {
            Items.GUILD_RETURN -> {
                Result(
                    world = spent.enter(WorldTree.PLAZA, 14, 14),
                    party = ctx.party,
                    teleportTo = Triple(WorldTree.PLAZA, 14, 14),
                    info = "guild_return"
                )
            }
            Items.WARP_CHIP -> {
                val dest = ctx.targetId
                if (dest.isBlank() || !WorldTree.has(dest)) return fail(Fail.BAD_TARGET)
                if (dest != WorldTree.PLAZA && dest !in w.activatedPortals) return fail(Fail.NOT_REACHED)
                Result(
                    world = spent.enter(dest, -1, -1),
                    party = ctx.party,
                    teleportTo = Triple(dest, -1, -1),
                    info = dest
                )
            }
            Items.TEMP_BEACON -> {
                if (!WorldTree.has(ctx.mapId) || ctx.x < 0 || ctx.y < 0) return fail(Fail.BAD_TARGET)
                val enc = "${ctx.mapId}:${ctx.x}:${ctx.y}"
                Result(spent.copy(beacon = enc), ctx.party, info = enc)
            }
            Items.BEACON_RETURN -> {
                val dest = parseBeacon(w.beacon) ?: return fail(Fail.NO_BEACON)
                Result(
                    world = spent.copy(beacon = "").enter(dest.first, dest.second, dest.third),
                    party = ctx.party,
                    teleportTo = dest,
                    info = "${dest.first}:${dest.second}:${dest.third}"
                )
            }
            Items.ROUTE_INDEX -> {
                if (ctx.targetId.isBlank()) return fail(Fail.BAD_TARGET)
                Result(spent.copy(routeSteps = 120, routeTarget = ctx.targetId), ctx.party, info = ctx.targetId)
            }
            Items.AREA_SURVEY -> {
                if (!WorldTree.has(ctx.mapId)) return fail(Fail.BAD_TARGET)
                if (ctx.mapId in w.surveyedMaps) return fail(Fail.ALREADY_UNLOCKED)
                Result(spent.copy(surveyedMaps = w.surveyedMaps + ctx.mapId), ctx.party, info = ctx.mapId)
            }
            Items.WILD_DETECTOR -> {
                Result(spent.copy(detectorSteps = 120), ctx.party, info = "120")
            }
            Items.SIGNAL_ISOLATOR -> {
                Result(spent.copy(isolatorSteps = 24), ctx.party, info = "24")
            }
            Items.LURE_SIGNAL -> {
                val zone = ctx.targetId.ifBlank { return fail(Fail.BAD_TARGET) }
                if (zone in w.luredZones) return fail(Fail.ALREADY_LURED)
                Result(spent.copy(luredZones = w.luredZones + zone), ctx.party, info = zone, lureReduceSteps = 12)
            }
            Items.FIELD_MEDKIT -> {
                if (ctx.party.none { it.hp in 1 until it.hpMax }) return fail(Fail.FULL_HP)
                val healedParty = ctx.party.map { f ->
                    if (f.hp in 1 until f.hpMax) {
                        val gain = (f.hpMax * 0.20f).roundToInt().coerceAtLeast(1)
                        f.copy(hp = (f.hp + gain).coerceAtMost(f.hpMax))
                    } else f
                }
                Result(spent, healedParty, info = "healed")
            }
            Items.CAMP_PERMIT -> {
                if (ctx.party.none { it.hp < it.hpMax }) return fail(Fail.FULL_HP)
                Result(spent, ctx.party, info = "camp_heal", triggerCampHeal = true)
            }
            Items.SQUAD_USB -> {
                if (w.presetSlots >= 3) return fail(Fail.MAX_SLOTS)
                Result(spent.copy(presetSlots = w.presetSlots + 1), ctx.party, info = "${w.presetSlots + 1}")
            }
            Items.MEMORY_CHIP -> {
                val charId = ctx.targetId
                if (charId.isBlank() || charId !in ctx.ownedIds) return fail(Fail.NOT_REACHED)
                if (charId in w.memoryArchives) return fail(Fail.ALREADY_UNLOCKED)
                Result(spent.copy(memoryArchives = w.memoryArchives + charId), ctx.party, info = charId)
            }
            Items.COMPANY_PASS -> {
                val bossNode = ctx.targetId
                if (bossNode.isBlank() || bossNode !in w.beaten) return fail(Fail.NOT_DEFEATED)
                if (bossNode in w.companyArchives) return fail(Fail.ALREADY_UNLOCKED)
                Result(spent.copy(companyArchives = w.companyArchives + bossNode), ctx.party, info = bossNode)
            }
            Items.KEYNOTE_TICKET -> {
                val questId = ctx.targetId
                if (questId.isBlank() || questId !in ctx.completedQuests) return fail(Fail.NOT_REACHED)
                Result(spent.copy(keynoteRecaps = w.keynoteRecaps + questId), ctx.party, info = questId)
            }
            Items.BATTLE_REVIEW -> {
                if (w.lastBattleReport.isBlank()) return fail(Fail.NO_REPORT)
                Result(spent, ctx.party, info = w.lastBattleReport)
            }
            Items.CLUE_CARD -> {
                if (ctx.openClues.isEmpty()) return fail(Fail.NO_CLUES)
                Result(spent, ctx.party, info = ctx.openClues.joinToString(" · "))
            }
            Items.PORTAL_CORE -> {
                val nodeId = ctx.targetId.ifBlank { ctx.mapId }
                if (!WorldTree.has(nodeId)) return fail(Fail.BAD_TARGET)
                // 守卫：只允许已合法到达的节点激活预留传送台，绝不提前开放新地图
                if (nodeId !in ctx.reachedNodes && nodeId != ctx.mapId && nodeId !in w.unlocked && nodeId !in w.cleared) {
                    return fail(Fail.NOT_REACHED)
                }
                if (nodeId in w.activatedPortals) return fail(Fail.ALREADY_UNLOCKED)
                Result(spent.copy(activatedPortals = w.activatedPortals + nodeId), ctx.party, info = nodeId)
            }
            Items.SIM_LICENSE -> {
                val foeId = ctx.targetId
                if (foeId.isBlank() || (foeId !in w.beaten && foeId !in w.cleared && foeId !in w.dungeons)) {
                    return fail(Fail.NOT_DEFEATED)
                }
                // 隔离沙盒演练：零API/消费/金币/掉落/战绩回写
                Result(spent, ctx.party, info = foeId, sandboxFoeId = foeId)
            }
            Items.WAREHOUSE_EXT -> {
                val targetItem = ctx.targetId
                if (targetItem !in Items.UTILITY_IDS) return fail(Fail.BAD_TARGET)
                val cur = w.stackExt[targetItem] ?: 0
                if (cur >= 2) return fail(Fail.MAX_EXTENDED)
                Result(spent.copy(stackExt = w.stackExt + (targetItem to cur + 1)), ctx.party, info = targetItem)
            }
            else -> fail(Fail.UNKNOWN)
        }
    }
}

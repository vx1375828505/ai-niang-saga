package com.aitrainer.game

import com.aitrainer.game.world.MapLayout
import com.aitrainer.game.world.WorldState

/**
 * 纯 Kotlin 进度/存档恢复规则（零 libGDX 依赖）：
 * 负责队伍与候补重建、旧档兼容（无 story 字段时安全回退）、去重与范围裁剪，
 * 以及世界坐标有效性校验。
 */
object ProgressRestorer {

    /** 从手机进度编码串重建单支队伍（出战或候补），自动过滤非法 ID 并去重。 */
    fun restoreMembersFromProgress(
        raw: String,
        cards: Map<String, CardDef>,
        previewIds: Collection<String>,
        teamLv: Int,
        seenIds: MutableSet<String>
    ): List<Mon> {
        val out = mutableListOf<Mon>()
        ProgressCodec.decodeMembers(raw).forEach { member ->
            if (member.id in previewIds && seenIds.add(member.id)) {
                val lv = member.levelText.toIntOrNull()?.coerceIn(1, 999) ?: teamLv
                val mon = UnitStats.resolveUnit(cards, member.id, lv)
                mon.hp = member.hpText.toIntOrNull()?.coerceIn(0, mon.hpMax) ?: mon.hpMax
                out.add(mon)
            }
        }
        return out
    }

    /** 从 Markdown 存档文件成员列表重建队伍或候补，保证与原有数值公式与旧档规则一致。 */
    fun restoreMembersFromSave(
        saved: List<SaveFile.Member>,
        cards: Map<String, CardDef>,
        previewIds: Collection<String>,
        excludeIds: Set<String> = emptySet()
    ): List<Mon> {
        val seen = excludeIds.toMutableSet()
        val out = mutableListOf<Mon>()
        for (m in saved) {
            if (m.id !in previewIds || !seen.add(m.id)) continue
            val mon = UnitStats.resolveUnit(cards, m.id, m.lv.coerceIn(1, 999))
            mon.hp = m.hp.coerceIn(0, mon.hpMax)
            out.add(mon)
        }
        return out
    }

    /** 校验存档中的世界坐标是否落在当前地图可行走格内，否则回退地图入口。 */
    fun resolveWorldPosition(
        rawWorld: String,
        world: WorldState,
        layout: MapLayout
    ): Pair<Int, Int> {
        val hasNewCoords = rawWorld.contains("|map=") &&
            world.mapX in 0 until layout.w &&
            world.mapY in 0 until layout.h &&
            layout.walkable(world.mapX, world.mapY)
        return if (hasNewCoords) {
            world.mapX to world.mapY
        } else {
            layout.entry.x to layout.entry.y
        }
    }
}

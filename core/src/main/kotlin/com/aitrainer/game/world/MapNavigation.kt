package com.aitrainer.game.world

import com.aitrainer.game.Campaign
import com.aitrainer.game.Story

/**
 * 纯 Kotlin 地图寻路、主线目标定位与刷怪点锚点计算。
 * 零 libGDX 依赖，保证 32 张地图与自动寻路规则与原实现逐项一致。
 */
object MapNavigation {

    /** 把主线节点映射到 32 张新图中的准确地点。 */
    fun questLocation(q: Story.Quest): Pair<String, Cell> {
        if (q.id == "join") {
            val pl = Layouts.of(WorldTree.PLAZA)!!
            return WorldTree.PLAZA to (pl.assoc?.door ?: pl.entry)
        }
        if (q.id == "arena2023") {
            val pl = Layouts.of(WorldTree.PLAZA)!!
            return WorldTree.PLAZA to (pl.npcs.firstOrNull { it.id == "rival" }?.at ?: pl.entry)
        }
        Dungeons.forQuest(q.id)?.let { d ->
            val l = Layouts.of(d.nodeId)
            if (l != null) {
                val cell = if (d.kind == Dungeons.Kind.MAIN) l.building?.door else l.gateOf(d.id)?.at
                if (cell != null) return d.nodeId to cell
            }
        }
        val node = WorldTree.nodeForQuest(q.id)
        if (node != null) {
            val l = Layouts.of(node.id)
            if (l != null) return node.id to (l.building?.door ?: l.entry)
        }
        return WorldTree.PLAZA to Layouts.of(WorldTree.PLAZA)!!.entry
    }

    /** 推进刷怪区步数冷却，归零时移除条目。 */
    fun stepSpawnCooldowns(cooldowns: MutableMap<String, Int>) {
        val iter = cooldowns.entries.iterator()
        while (iter.hasNext()) {
            val e = iter.next()
            if (e.value <= 1) iter.remove() else e.setValue(e.value - 1)
        }
    }

    /** 计算刷怪区的可行走锚点，优先中心点，不可走则取区域内首个可行走格。 */
    fun zoneAnchor(layout: MapLayout, zone: SpawnZone): Pair<Int, Int>? {
        val cx = zone.rect.x + zone.rect.w / 2
        val cy = zone.rect.y + zone.rect.h / 2
        if (layout.walkable(cx, cy)) return cx to cy
        return zone.rect.cells().firstOrNull { layout.walkable(it.x, it.y) }?.let { it.x to it.y }
    }

    /** 按刷怪区哈希与轮换次数选出当前野怪 ID。 */
    fun zoneBeastId(zone: SpawnZone, spawnPicks: Map<String, Int>): String? {
        if (zone.beasts.isEmpty()) return null
        val idx = ((zone.id.hashCode().ushr(1)) + (spawnPicks[zone.id] ?: 0)) % zone.beasts.size
        return zone.beasts[idx]
    }

    /** 计算世界树中从 from 走向 to 的下一跳节点 ID。 */
    fun nextMapToward(from: String, to: String): String? {
        if (from == to) return null
        val a = WorldTree.pathFromPlaza(from)
        val b = WorldTree.pathFromPlaza(to)
        if (a.isEmpty() || b.isEmpty()) return null
        var k = 0
        while (k < a.size && k < b.size && a[k] == b[k]) k++
        return if (k < a.size) WorldTree.parentOf(from) else b.getOrNull(k)
    }

    /** 单张地图内 BFS 寻路，支持避开营地、传送点、NPC 与刷怪点。 */
    fun layoutRoute(
        layout: MapLayout,
        from: Campaign.Cell,
        to: Campaign.Cell,
        avoidSpawns: Boolean = true,
        isNpcAt: (Int, Int) -> Boolean,
        isSpawnAt: (Int, Int) -> Boolean
    ): List<Campaign.Cell> {
        if (from == to) return emptyList()
        val prev = HashMap<Campaign.Cell, Campaign.Cell>()
        val seen = HashSet<Campaign.Cell>()
        val q = ArrayDeque<Campaign.Cell>()
        seen.add(from)
        q.add(from)
        val dirs = listOf(0 to -1, 0 to 1, -1 to 0, 1 to 0)
        while (q.isNotEmpty()) {
            val cur = q.removeFirst()
            if (cur == to) {
                val out = ArrayList<Campaign.Cell>()
                var p: Campaign.Cell? = cur
                while (p != null && p != from) {
                    out.add(p)
                    p = prev[p]
                }
                out.reverse()
                return out
            }
            for ((dx, dy) in dirs) {
                val nx = cur.x + dx
                val ny = cur.y + dy
                if (nx !in 0 until layout.w || ny !in 0 until layout.h) continue
                val cell = Campaign.Cell(nx, ny)
                if (!seen.add(cell)) continue
                val isGoal = nx == to.x && ny == to.y
                if (!isGoal) {
                    if (!layout.walkable(nx, ny)) continue
                    if (isNpcAt(nx, ny)) continue
                    val ch = layout.tile(nx, ny)
                    if (ch == 'H' || ch == 'P') continue
                    if (avoidSpawns && isSpawnAt(nx, ny)) continue
                } else {
                    if (!layout.walkable(nx, ny) && !isNpcAt(nx, ny) && layout.gateAt(nx, ny) == null) continue
                }
                prev[cell] = cur
                q.add(cell)
            }
        }
        return emptyList()
    }
}

package com.aitrainer.game.world

import com.aitrainer.game.Story
import kotlin.math.cos
import kotlin.math.sin

/**
 * 多地图拓扑（2026-12-15，系统侧）：中央广场是唯一枢纽，其余区域按「无根径向系统发育树」向外长。
 * - 每个节点 = 一张独立地图；有 Boss 的节点一图一 Boss，并有一栋可走进去的大厦（BuildingInterior）。
 * - 野外节点（bossQuest == null）只放路人和野生 AI 娘，用来连到更深一层的分支。
 * - 节点 id 沿用老区域名（plaza/jungle/…），老背景图 art/bg/<id>.jpg 能直接用。
 * - 往后跟着真实 AI 发展史加新分支：在 NODES 末尾追加，parent 指向已有节点即可，旧节点 id 永远不改（存档里存的是 id）。
 * 坐标约定：angleDeg 以正北为 0°、顺时针；depth 广场为 0，向外每层 +1。
 */
data class ArtKeys(
    /** 节点地图整图，GPT 交付前前端用占位 */
    val map: String,
    /** 大厦外观（在节点地图上画） */
    val exterior: String,
    /** 大厦内部场景背景 */
    val interior: String,
    /** 守关 Boss 立绘 */
    val boss: String,
    /** 现成的区域背景（场景卡、战斗背景），过渡期可直接用 */
    val legacyBg: String
)

data class RegionNode(
    val id: String,
    val parent: String?,
    val depth: Int,
    val angleDeg: Int,
    /** 所属分支（AI 发展史里的流派/阵营），导览牌按分支分组 */
    val branch: String,
    /** 这张图唯一的 Boss 对应的主线段 id（Story.QUESTS），野外节点为 null */
    val bossQuest: String?,
    /** 大厦内部场景 id，野外节点为 null */
    val interior: String?,
    /** 发生在这张图上的主线段（含不打 Boss 的剧情段），前端用来放任务目标 */
    val storyQuests: List<String>,
    val art: ArtKeys
)

data class BuildingInterior(
    val id: String,
    val nodeId: String,
    val bossQuest: String,
    /** 守关者：Story.PEOPLE 里的真人 id，或 cards.json 的 AI 娘 id */
    val bossFoe: String,
    val art: ArtKeys
)

object WorldTree {
    const val PLAZA = "plaza"

    private fun art(id: String, foe: String?, bg: String = id) = ArtKeys(
        map = "map/$id",
        exterior = "building/$id/outside",
        interior = "building/$id/inside",
        boss = if (foe == null) "" else "boss/$foe",
        legacyBg = "art/bg/$bg.jpg"
    )

    private fun node(id: String, parent: String?, depth: Int, angle: Int, branch: String, quest: String?, story: List<String>, bg: String = id): RegionNode {
        val foe = quest?.let { q -> Story.QUESTS.first { it.id == q }.boss?.foe }
        return RegionNode(id, parent, depth, angle, branch, quest, if (quest != null) id else null, story, art(id, foe, bg))
    }

    /** 顺序 = 主线顺序附近的出场顺序；新分支只往后加 */
    val NODES: List<RegionNode> by lazy {
        listOf(
            node(PLAZA, null, 0, 0, "hub", null, listOf("join", "arena2023")),
            node("launch", PLAZA, 1, 0, "openai", "launch2022", listOf("launch2022")),
            node("hq", PLAZA, 1, 60, "openai", "board2023", listOf("board2023")),
            node("jungle", PLAZA, 1, 270, "opensource", null, listOf("ds2025")),
            node("datacenter", "jungle", 2, 240, "opensource", "deepseek2025", listOf("deepseek2025")),
            node("valley", PLAZA, 1, 120, "frontier", "distill2026", listOf("distill2026")),
            // 原来 hq 一栋楼有两个 Boss（Altman、Musk），拆出 xhq 保证一图一 Boss；背景先借 hq
            node("xhq", "hq", 2, 80, "openai", "musk2026", listOf("musk2026"), bg = "hq"),
            node("exchange", PLAZA, 1, 180, "compute", "jensen2026", listOf("jensen2026"))
        )
    }

    val INTERIORS: List<BuildingInterior> by lazy {
        NODES.filter { it.bossQuest != null }.map { n ->
            val q = Story.QUESTS.first { it.id == n.bossQuest }
            BuildingInterior(n.interior!!, n.id, q.id, q.boss!!.foe, n.art)
        }
    }

    private val byId by lazy { NODES.associateBy { it.id } }

    fun node(id: String): RegionNode? = byId[id]
    fun has(id: String) = id in byId
    fun children(id: String) = NODES.filter { it.parent == id }
    fun parentOf(id: String) = byId[id]?.parent

    /** 从广场走到这个节点要经过的图（含广场和自己）；未知 id 返回空 */
    fun pathFromPlaza(id: String): List<String> {
        if (id !in byId) return emptyList()
        val out = ArrayList<String>()
        var at: String? = id
        while (at != null) { out.add(at); at = byId[at]?.parent }
        return out.asReversed()
    }

    /** 径向布局坐标（单位：层），x 向右、y 向上；导览牌/小地图按这个画辐射线 */
    fun position(id: String): Pair<Double, Double> {
        val n = byId[id] ?: return 0.0 to 0.0
        val a = Math.toRadians(n.angleDeg.toDouble())
        return n.depth * sin(a) to n.depth * cos(a)
    }

    /** 八方位（N/NE/E/SE/S/SW/W/NW），导览牌「往哪走」用 */
    fun direction(id: String): String {
        val n = byId[id] ?: return ""
        if (n.depth == 0) return ""
        val dirs = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        return dirs[((n.angleDeg.mod(360) + 22) / 45) % 8]
    }

    /** 某段主线发生在哪张图 */
    fun nodeForQuest(questId: String): RegionNode? = NODES.firstOrNull { questId in it.storyQuests }

    fun interiorOf(nodeId: String): BuildingInterior? = INTERIORS.firstOrNull { it.nodeId == nodeId }

    /** 老版本 28×40 大图上的坐标落到哪张新图（存档迁移用） */
    fun nodeForLegacy(x: Int, y: Int): String {
        val r = Story.regionAt(x, y)
        return if (r in byId) r else PLAZA
    }
}

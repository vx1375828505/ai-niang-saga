package com.aitrainer.game.world

/**
 * 一张独立地图的布局（系统侧，2026-12-15）。数据在 MapLayouts.kt，由 tools/world_layout.py 生成。
 * 坐标：格子，x 向右、y 向下（第 0 行在最上面），和老地图 Story.kt 一样。每格 MapLayouts.TILE_PX 像素，
 * 地图底图 art/world/map/<id>.jpg 尺寸 = w×TILE_PX × h×TILE_PX，格子 (x,y) 对应底图像素 (x*60..x*60+59, y*60..y*60+59)。
 * 图例见 docs/WORLD_MAP_SPEC.md。
 */
data class Cell(val x: Int, val y: Int)

data class Rect(val x: Int, val y: Int, val w: Int, val h: Int) {
    fun contains(c: Cell) = c.x in x until x + w && c.y in y until y + h
    fun cells(): List<Cell> = (y until y + h).flatMap { yy -> (x until x + w).map { Cell(it, yy) } }
}

/** 传送点：踩上 (x,y) 传到 to 那张图，落在那张图「通往本图的传送点」的 arrive 格 */
data class Portal(val x: Int, val y: Int, val to: String, val arrive: Cell)

/** 主线大厦（或广场的训练师协会）：rect 不可走，door 可走，踩上进大厦 */
data class Building(val rect: Rect, val door: Cell)

/** 副本入口：踩上 at 进副本；门楼画在 at 正上方（big = 大副本，门楼 3 宽 2 高） */
data class DungeonGate(val dungeon: String, val at: Cell, val big: Boolean)

/** 野怪/精英怪的刷新区：怪在区内可走格子上转；beasts 是 Wild.Beast 的 id */
data class SpawnZone(val id: String, val rect: Rect, val beasts: List<String>, val elite: Boolean)

data class NpcSpot(val id: String, val at: Cell)

/** 排行榜/导览大屏：rect 不可走，站在 use 点开 */
data class Board(val rect: Rect, val use: Cell)

/** 预留传送台（以后的新分支），angle 是它在世界树上大致的方位 */
data class ReservedPad(val at: Cell, val angle: Int)

data class MapLayout(
    val id: String,
    val w: Int,
    val h: Int,
    /** 没有传送点可落时（读档、从星图直接去）站的格子 */
    val entry: Cell,
    val rows: List<String>,
    val portals: List<Portal>,
    val building: Building?,
    val gates: List<DungeonGate>,
    val spawns: List<SpawnZone>,
    val npcs: List<NpcSpot>,
    val camp: Cell?,
    val board: Board?,
    val assoc: Building?,
    val reservedPads: List<ReservedPad>
) {
    val pixelW get() = w * MapLayouts.TILE_PX
    val pixelH get() = h * MapLayouts.TILE_PX

    fun tile(x: Int, y: Int): Char = rows.getOrNull(y)?.getOrNull(x) ?: '#'
    fun tile(c: Cell) = tile(c.x, c.y)
    fun walkable(x: Int, y: Int) = tile(x, y) in WALKABLE
    fun portalAt(x: Int, y: Int) = portals.firstOrNull { it.x == x && it.y == y }
    fun gateAt(x: Int, y: Int) = gates.firstOrNull { it.at.x == x && it.at.y == y }
    /** 从 from 那张图传过来时落在哪；没有对应传送点就用 entry */
    fun arrivalFrom(from: String): Cell = portals.firstOrNull { it.to == from }?.arrive ?: entry
    fun gateOf(dungeon: String) = gates.firstOrNull { it.dungeon == dungeon }

    companion object {
        /** 可走：地面、大路、小路、广场地砖、大厦门、副本入口、传送点、营地 */
        const val WALKABLE = ".=,oDGPH"
    }
}

object Layouts {
    private val byId by lazy { MapLayouts.ALL.associateBy { it.id } }
    fun of(id: String): MapLayout? = byId[id]
    /** 副本门在哪张图的哪一格 */
    fun gateOf(dungeon: String): Pair<MapLayout, DungeonGate>? =
        MapLayouts.ALL.firstNotNullOfOrNull { m -> m.gateOf(dungeon)?.let { m to it } }
    /** 从 from 走 from→to 的传送点后，站在 to 图的哪一格 */
    fun teleport(from: String, to: String): Cell? {
        val src = of(from) ?: return null
        if (src.portals.none { it.to == to }) return null
        return of(to)?.arrivalFrom(from)
    }
}

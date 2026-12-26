package com.aitrainer.game

/** 手机进度的键值读写。实现可以是 libGDX Preferences，测试里用内存表。 */
interface ProgressBag {
    fun getInt(key: String, default: Int): Int
    fun getLong(key: String, default: Long): Long
    fun getString(key: String, default: String): String
    fun putInt(key: String, value: Int)
    fun putLong(key: String, value: Long)
    fun putString(key: String, value: String)
    fun flush()
}

data class SavedProgress(
    val episode: Int,
    val totalSpend: Int,
    val fraction: Long,
    val ledger: String,
    val field: String,
    val season: String,
    val questIdx: Int,
    val teamLv: Int,
    val starter: String,
    val drinks: Int,
    val px: Int,
    val py: Int,
    val party: String,
    val bench: String,
    val activeIdx: Int,
    val world: String,
    val weather: String,
    val zoneSpawns: String
)

/**
 * 手机进度的键名和缺省值。读取后的范围裁剪、队伍重建仍由游戏流程处理。
 */
object ProgressStore {
    const val PREFS = "ai_trainer_save"

    fun read(bag: ProgressBag): SavedProgress = SavedProgress(
        episode = bag.getInt("ep", 1),
        totalSpend = bag.getInt("total", 0),
        fraction = bag.getLong("fraction", 0L),
        ledger = bag.getString("ledger", ""),
        field = bag.getString("field", ""),
        season = bag.getString("season", ""),
        questIdx = bag.getInt("q", 0),
        teamLv = bag.getInt("teamLv", Story.START_LV),
        starter = bag.getString("starter", ""),
        drinks = bag.getInt("drinks", Story.DRINKS),
        px = bag.getInt("px", -1),
        py = bag.getInt("py", -1),
        party = bag.getString("party", ""),
        bench = bag.getString("bench", ""),
        activeIdx = bag.getInt("active", 0),
        world = bag.getString("world", ""),
        weather = bag.getString("weather", ""),
        zoneSpawns = bag.getString("zoneSpawns", "")
    )

    fun write(bag: ProgressBag, saved: SavedProgress) {
        bag.putInt("ep", saved.episode)
        bag.putInt("total", saved.totalSpend)
        bag.putLong("fraction", saved.fraction)
        bag.putString("ledger", saved.ledger)
        bag.putString("field", saved.field)
        bag.putString("season", saved.season)
        bag.putInt("q", saved.questIdx)
        bag.putInt("teamLv", saved.teamLv)
        bag.putString("starter", saved.starter)
        bag.putInt("drinks", saved.drinks)
        bag.putInt("px", saved.px)
        bag.putInt("py", saved.py)
        bag.putString("party", saved.party)
        bag.putString("bench", saved.bench)
        bag.putInt("active", saved.activeIdx)
        bag.putString("world", saved.world)
        bag.putString("weather", saved.weather)
        bag.putString("zoneSpawns", saved.zoneSpawns)
        bag.flush()
    }
}

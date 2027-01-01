package com.aitrainer.game.world

import com.aitrainer.game.battle.BattleBuffs
import com.aitrainer.game.battle.Fighter
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * 背包和特殊道具（2026-12-15，老板原话：「复活卡是从副本奖励或者野怪掉落」「增加一个背包系统和特殊道具系统，
 * 以后有别的特殊道具我会告诉你」「没有使用上限」）。全部数据驱动：加新道具 = 在 DEFS 加一行 + 掉落表加概率 + 三语 item.<id>。
 * 卡 2 扩展：保留能量饮料与复活卡，新增 8 种仅限战斗掉落的增益/净化/护盾道具，共 10 种战斗道具。
 */
object Items {
    enum class Kind {
        /** 战斗中用，用掉一个回合（敌人照常出手） */
        BATTLE,
        /** 只在战斗外用 */
        FIELD,
        /** 不能主动用（钥匙、收藏品…） */
        KEY
    }

    sealed class Effect {
        /** 给当前出战的 AI 娘回体力：最大体力 × pct%（能量饮料，沿用旧算法 40%） */
        data class Heal(val pct: Int) : Effect()
        /** 复活一位已倒下的 AI 娘，回到最大体力 × pct% */
        data class Revive(val pct: Int) : Effect()
        /** 净化存活队友身上的 1 个可清除负面状态；无效果则不消耗 */
        object Cleanse : Effect()
        /** 施加临时战斗增益（同类不无限叠加，战后清空） */
        data class Buff(val kind: String, val amount: Int = 3) : Effect()
        /** 施加临时算力护盾（吸收最大生命 pct%，持续 turns 回合） */
        data class Shield(val pct: Int, val turns: Int) : Effect()
        object None : Effect()
    }

    data class ItemDef(
        val id: String,
        val kind: Kind,
        val effect: Effect,
        /** 背包里最多堆几个 */
        val stackCap: Int,
        /** 每场战斗最多用几个；0 = 不限（老板：复活卡没有使用上限） */
        val perFight: Int = 0,
        /** 从哪来（写给人看，掉率在 Loot） */
        val sources: List<String> = emptyList()
    ) {
        val nameKey get() = "item.$id"
        val descKey get() = "item.$id.desc"
    }

    const val DRINK = "drink"
    const val REVIVE = "revive"
    const val OVERCLOCK_CHIP = "overclock_chip"
    const val DEFENSE_PROTOCOL = "defense_protocol"
    const val ANTIVIRUS_PATCH = "antivirus_patch"
    const val ISOLATION_SANDBOX = "isolation_sandbox"
    const val AUTO_REPAIR = "auto_repair"
    const val COMPUTE_SHIELD = "compute_shield"
    const val WEAKNESS_SCANNER = "weakness_scanner"
    const val ULTIMATE_REASONER = "ultimate_reasoner"

    // 卡 3：20 种金币商城功能道具（战斗外使用）
    const val GUILD_RETURN = "guild_return"
    const val WARP_CHIP = "warp_chip"
    const val TEMP_BEACON = "temp_beacon"
    const val BEACON_RETURN = "beacon_return"
    const val ROUTE_INDEX = "route_index"
    const val AREA_SURVEY = "area_survey"
    const val WILD_DETECTOR = "wild_detector"
    const val SIGNAL_ISOLATOR = "signal_isolator"
    const val LURE_SIGNAL = "lure_signal"
    const val FIELD_MEDKIT = "field_medkit"
    const val CAMP_PERMIT = "camp_permit"
    const val SQUAD_USB = "squad_usb"
    const val MEMORY_CHIP = "memory_chip"
    const val COMPANY_PASS = "company_pass"
    const val KEYNOTE_TICKET = "keynote_ticket"
    const val BATTLE_REVIEW = "battle_review"
    const val CLUE_CARD = "clue_card"
    const val PORTAL_CORE = "portal_core"
    const val SIM_LICENSE = "sim_license"
    const val WAREHOUSE_EXT = "warehouse_ext"

    val UTILITY_IDS: List<String> = listOf(
        GUILD_RETURN, WARP_CHIP, TEMP_BEACON, BEACON_RETURN, ROUTE_INDEX,
        AREA_SURVEY, WILD_DETECTOR, SIGNAL_ISOLATOR, LURE_SIGNAL, FIELD_MEDKIT,
        CAMP_PERMIT, SQUAD_USB, MEMORY_CHIP, COMPANY_PASS, KEYNOTE_TICKET,
        BATTLE_REVIEW, CLUE_CARD, PORTAL_CORE, SIM_LICENSE, WAREHOUSE_EXT
    )

    val BATTLE_EXTRA_IDS: List<String> = listOf(
        OVERCLOCK_CHIP,
        DEFENSE_PROTOCOL,
        ANTIVIRUS_PATCH,
        ISOLATION_SANDBOX,
        AUTO_REPAIR,
        COMPUTE_SHIELD,
        WEAKNESS_SCANNER,
        ULTIMATE_REASONER
    )

    val DEFS: List<ItemDef> = listOf(
        ItemDef(DRINK, Kind.BATTLE, Effect.Heal(40), stackCap = 99, sources = listOf("开局 3 罐", "野怪/精英怪掉落", "副本和 Boss 奖励")),
        ItemDef(REVIVE, Kind.BATTLE, Effect.Revive(50), stackCap = 99, sources = listOf("野怪/精英怪掉落", "副本首胜和重打", "AI 老板首胜和重打")),
        ItemDef(OVERCLOCK_CHIP, Kind.BATTLE, Effect.Buff("overclock", 3), stackCap = 99, sources = listOf("战斗胜利额外掉落")),
        ItemDef(DEFENSE_PROTOCOL, Kind.BATTLE, Effect.Buff("defense", 3), stackCap = 99, sources = listOf("战斗胜利额外掉落")),
        ItemDef(ANTIVIRUS_PATCH, Kind.BATTLE, Effect.Cleanse, stackCap = 99, sources = listOf("战斗胜利额外掉落")),
        ItemDef(ISOLATION_SANDBOX, Kind.BATTLE, Effect.Buff("sandbox", 3), stackCap = 99, sources = listOf("战斗胜利额外掉落")),
        ItemDef(AUTO_REPAIR, Kind.BATTLE, Effect.Buff("auto_repair", 3), stackCap = 99, sources = listOf("战斗胜利额外掉落")),
        ItemDef(COMPUTE_SHIELD, Kind.BATTLE, Effect.Shield(20, 3), stackCap = 99, sources = listOf("战斗胜利额外掉落")),
        ItemDef(WEAKNESS_SCANNER, Kind.BATTLE, Effect.Buff("weakness", 3), stackCap = 99, sources = listOf("战斗胜利额外掉落")),
        ItemDef(ULTIMATE_REASONER, Kind.BATTLE, Effect.Buff("ultimate", 3), stackCap = 99, sources = listOf("战斗胜利额外掉落")),
        ItemDef(GUILD_RETURN, Kind.FIELD, Effect.None, stackCap = 20, sources = listOf("金币商城")),
        ItemDef(WARP_CHIP, Kind.FIELD, Effect.None, stackCap = 20, sources = listOf("金币商城")),
        ItemDef(TEMP_BEACON, Kind.FIELD, Effect.None, stackCap = 10, sources = listOf("金币商城")),
        ItemDef(BEACON_RETURN, Kind.FIELD, Effect.None, stackCap = 20, sources = listOf("金币商城")),
        ItemDef(ROUTE_INDEX, Kind.FIELD, Effect.None, stackCap = 20, sources = listOf("金币商城")),
        ItemDef(AREA_SURVEY, Kind.FIELD, Effect.None, stackCap = 10, sources = listOf("金币商城")),
        ItemDef(WILD_DETECTOR, Kind.FIELD, Effect.None, stackCap = 20, sources = listOf("金币商城")),
        ItemDef(SIGNAL_ISOLATOR, Kind.FIELD, Effect.None, stackCap = 20, sources = listOf("金币商城")),
        ItemDef(LURE_SIGNAL, Kind.FIELD, Effect.None, stackCap = 20, sources = listOf("金币商城")),
        ItemDef(FIELD_MEDKIT, Kind.FIELD, Effect.None, stackCap = 20, sources = listOf("金币商城")),
        ItemDef(CAMP_PERMIT, Kind.FIELD, Effect.None, stackCap = 20, sources = listOf("金币商城")),
        ItemDef(SQUAD_USB, Kind.FIELD, Effect.None, stackCap = 3, sources = listOf("金币商城")),
        ItemDef(MEMORY_CHIP, Kind.FIELD, Effect.None, stackCap = 10, sources = listOf("金币商城")),
        ItemDef(COMPANY_PASS, Kind.FIELD, Effect.None, stackCap = 10, sources = listOf("金币商城")),
        ItemDef(KEYNOTE_TICKET, Kind.FIELD, Effect.None, stackCap = 10, sources = listOf("金币商城")),
        ItemDef(BATTLE_REVIEW, Kind.FIELD, Effect.None, stackCap = 20, sources = listOf("金币商城")),
        ItemDef(CLUE_CARD, Kind.FIELD, Effect.None, stackCap = 20, sources = listOf("金币商城")),
        ItemDef(PORTAL_CORE, Kind.KEY, Effect.None, stackCap = 10, sources = listOf("金币商城")),
        ItemDef(SIM_LICENSE, Kind.FIELD, Effect.None, stackCap = 20, sources = listOf("金币商城")),
        ItemDef(WAREHOUSE_EXT, Kind.FIELD, Effect.None, stackCap = 10, sources = listOf("金币商城"))
    )

    private val byId = DEFS.associateBy { it.id }
    fun def(id: String): ItemDef? = byId[id]
}

/** 背包：道具 id → 数量。不认识的 id 读档时丢掉；数量按 stackCap 截断。 */
data class Bag(val counts: Map<String, Int> = emptyMap()) {
    fun count(id: String) = counts[id] ?: 0
    fun has(id: String) = count(id) > 0

    /** 加道具，超出上限的部分丢掉；返回新背包和实际加了几个（支持仓库扩展模块提升上限） */
    fun add(id: String, n: Int = 1, extraCap: Int = 0): Pair<Bag, Int> {
        val def = Items.def(id) ?: return this to 0
        val cap = def.stackCap + extraCap.coerceAtLeast(0)
        val now = count(id)
        val added = n.coerceAtLeast(0).coerceAtMost(cap - now).coerceAtLeast(0)
        return if (added == 0) this to 0 else Bag(counts + (id to now + added)) to added
    }

    fun addAll(drops: List<Loot.Drop>): Pair<Bag, List<Loot.Drop>> {
        var b = this
        val got = drops.mapNotNull { d -> val (nb, n) = b.add(d.item, d.count); b = nb; if (n > 0) Loot.Drop(d.item, n) else null }
        return b to got
    }

    fun take(id: String, n: Int = 1): Bag? {
        val now = count(id)
        if (n <= 0 || now < n) return null
        return Bag(if (now == n) counts - id else counts + (id to now - n))
    }

    fun encode(): String = counts.toSortedMap().entries.joinToString(",") { "${it.key}:${it.value}" }

    companion object {
        fun decode(raw: String?, stackExt: Map<String, Int> = emptyMap()): Bag = Bag(raw.orEmpty().split(',').mapNotNull { e ->
            val id = e.substringBefore(':')
            val n = e.substringAfter(':', "").toIntOrNull() ?: return@mapNotNull null
            val def = Items.def(id) ?: return@mapNotNull null
            val cap = def.stackCap + (stackExt[id] ?: 0).coerceIn(0, 2) * 10
            if (n <= 0) null else id to n.coerceAtMost(cap)
        }.toMap())

        /** v1.5.0 老存档：只有能量饮料数（Preferences「drinks」/ .md 存档 story.drinks），并进背包 */
        fun fromLegacy(drinks: Int) = Bag().add(Items.DRINK, drinks).first
    }
}

/** 掉落表。概率都在这里，调数值只改这一处。 */
object Loot {
    data class Drop(val item: String, val count: Int)
    data class Chance(val item: String, val pct: Int, val min: Int = 1, val max: Int = min)
    data class WeightedItem(val item: String, val weight: Int)

    enum class Source { WILD, ELITE, DUNGEON_FIRST, DUNGEON_REPLAY, BOSS_FIRST, BOSS_REPLAY }

    val TABLE: Map<Source, List<Chance>> = mapOf(
        Source.WILD to listOf(Chance(Items.DRINK, 30), Chance(Items.REVIVE, 4)),
        Source.ELITE to listOf(Chance(Items.DRINK, 70, 1, 2), Chance(Items.REVIVE, 25)),
        Source.DUNGEON_FIRST to listOf(Chance(Items.DRINK, 100, 2), Chance(Items.REVIVE, 100, 1)),
        Source.DUNGEON_REPLAY to listOf(Chance(Items.DRINK, 100, 1), Chance(Items.REVIVE, 35)),
        Source.BOSS_FIRST to listOf(Chance(Items.DRINK, 100, 3), Chance(Items.REVIVE, 100, 2)),
        Source.BOSS_REPLAY to listOf(Chance(Items.DRINK, 100, 1), Chance(Items.REVIVE, 60))
    )

    /** 新增 8 种战斗道具的额外单次触发概率（每场胜利最多额外掉 1 件） */
    val EXTRA_DROP_PCT: Map<Source, Int> = mapOf(
        Source.WILD to 20,
        Source.ELITE to 45,
        Source.DUNGEON_FIRST to 100,
        Source.BOSS_FIRST to 100,
        Source.DUNGEON_REPLAY to 50,
        Source.BOSS_REPLAY to 50
    )

    /** 额外掉落池权重（按阶梯分配，总权重 100） */
    val EXTRA_POOL: List<WeightedItem> = listOf(
        WeightedItem(Items.OVERCLOCK_CHIP, 16),
        WeightedItem(Items.DEFENSE_PROTOCOL, 16),
        WeightedItem(Items.ANTIVIRUS_PATCH, 16),
        WeightedItem(Items.AUTO_REPAIR, 16),
        WeightedItem(Items.ISOLATION_SANDBOX, 10),
        WeightedItem(Items.COMPUTE_SHIELD, 10),
        WeightedItem(Items.WEAKNESS_SCANNER, 10),
        WeightedItem(Items.ULTIMATE_REASONER, 6)
    )

    private val extraTotalWeight = EXTRA_POOL.sumOf { it.weight }

    private fun rollExtra(source: Source, random: Random): Drop? {
        val pct = EXTRA_DROP_PCT[source] ?: 0
        if (pct <= 0 || random.nextInt(100) >= pct) return null
        var pick = random.nextInt(extraTotalWeight)
        for (entry in EXTRA_POOL) {
            pick -= entry.weight
            if (pick < 0) return Drop(entry.item, 1)
        }
        return Drop(EXTRA_POOL.last().item, 1)
    }

    fun roll(source: Source, random: Random): List<Drop> {
        val base = TABLE.getValue(source).mapNotNull { c ->
            if (random.nextInt(100) >= c.pct) null else Drop(c.item, if (c.max > c.min) random.nextInt(c.min, c.max + 1) else c.min)
        }
        val extra = rollExtra(source, random)
        return if (extra == null) base else base + extra
    }

    /** 期望值（文档和测试用） */
    fun expected(source: Source, item: String): Double {
        val base = TABLE.getValue(source).filter { it.item == item }
            .sumOf { it.pct / 100.0 * (it.min + it.max) / 2.0 }
        val extraEntry = EXTRA_POOL.firstOrNull { it.item == item }
        val extra = if (extraEntry == null) 0.0 else (EXTRA_DROP_PCT[source] ?: 0) / 100.0 * (extraEntry.weight.toDouble() / extraTotalWeight)
        return base + extra
    }
}

/**
 * 战斗中用道具。用掉一个回合：前端调 use / useWithBuffs 拿到新队伍和增益，再让敌人出手（BattleEngine.settleReply）。
 * 输赢不变：出战 AI 娘全部阵亡才算输；复活卡只能救已倒下的，不能在全灭后用（全灭即结束）。
 */
object BattleItems {
    enum class Fail { NONE_LEFT, UNKNOWN, NOT_BATTLE, LIMIT, NO_TARGET, FULL_HP, NO_EFFECT, ALREADY_ACTIVE }

    /** 可被杀毒补丁清除或被隔离沙箱抵挡的常规负面状态（不含剧本强制机制） */
    val REMOVABLE_DEBUFFS: Set<String> = setOf("ban", "slow", "burn", "poison", "weaken", "corrupt", "debuff")

    data class Result(
        val party: List<Fighter>,
        val bag: Bag,
        val used: Map<String, Int>,
        val healed: Int,
        val fail: Fail? = null,
        val buffs: BattleBuffs = BattleBuffs(),
        val cleansed: String? = null
    )

    /** 判断某单位是否带有可清除的负面状态 */
    fun hasRemovableDebuff(f: Fighter): Boolean = f.hp > 0 && f.status in REMOVABLE_DEBUFFS

    /** 能用的目标：复活卡选已倒下的；饮料选还站着且没满血的当前出战者；杀毒补丁选带可清除负面的存活队友；其余作用当前出战者 */
    fun targets(itemId: String, party: List<Fighter>, active: Int): List<Int> = when (Items.def(itemId)?.effect) {
        is Items.Effect.Revive -> party.indices.filter { party[it].hp <= 0 }
        is Items.Effect.Heal -> listOf(active).filter { party.getOrNull(it)?.let { f -> f.hp in 1 until f.hpMax } == true }
        is Items.Effect.Cleanse -> party.indices.filter { hasRemovableDebuff(party[it]) }
        is Items.Effect.Buff, is Items.Effect.Shield -> listOf(active).filter { party.getOrNull(it)?.let { f -> f.hp > 0 } == true }
        else -> emptyList()
    }

    /** 兼容旧调用签名（仅饮料/复活卡等无增益道具） */
    fun use(itemId: String, party: List<Fighter>, target: Int, bag: Bag, used: Map<String, Int>): Result =
        useWithBuffs(itemId, party, target, target, bag, used, BattleBuffs())

    /**
     * 完整战斗道具使用接口（支持 10 种战斗道具与临时增益）。
     * 任何失败守卫都不扣除背包道具，也不计入本场已用次数。
     */
    fun useWithBuffs(
        itemId: String,
        party: List<Fighter>,
        active: Int,
        target: Int,
        bag: Bag,
        used: Map<String, Int>,
        buffs: BattleBuffs
    ): Result {
        fun fail(f: Fail) = Result(party, bag, used, 0, f, buffs)
        val def = Items.def(itemId) ?: return fail(Fail.UNKNOWN)
        if (def.kind != Items.Kind.BATTLE) return fail(Fail.NOT_BATTLE)
        if (!bag.has(itemId)) return fail(Fail.NONE_LEFT)
        if (def.perFight > 0 && (used[itemId] ?: 0) >= def.perFight) return fail(Fail.LIMIT)

        return when (val e = def.effect) {
            is Items.Effect.Revive -> {
                val f = party.getOrNull(target) ?: return fail(Fail.NO_TARGET)
                if (f.hp > 0) return fail(Fail.NO_TARGET)
                val hp = (f.hpMax * e.pct / 100f).roundToInt().coerceAtLeast(1)
                val healed = hp
                val p = party.toMutableList().also { it[target] = f.copy(hp = hp, status = null, statusTurn = 0) }
                Result(p, bag.take(itemId)!!, used + (itemId to (used[itemId] ?: 0) + 1), healed, null, buffs)
            }
            is Items.Effect.Heal -> {
                val f = party.getOrNull(target) ?: return fail(Fail.NO_TARGET)
                if (f.hp <= 0) return fail(Fail.NO_TARGET)
                if (f.hp >= f.hpMax) return fail(Fail.FULL_HP)
                val hp = (f.hp + (f.hpMax * e.pct / 100f).roundToInt()).coerceAtMost(f.hpMax)
                val healed = hp - f.hp
                val p = party.toMutableList().also { it[target] = f.copy(hp = hp, status = null, statusTurn = 0) }
                Result(p, bag.take(itemId)!!, used + (itemId to (used[itemId] ?: 0) + 1), healed, null, buffs)
            }
            is Items.Effect.Cleanse -> {
                val f = party.getOrNull(target) ?: return fail(Fail.NO_TARGET)
                if (f.hp <= 0) return fail(Fail.NO_TARGET)
                if (f.status !in REMOVABLE_DEBUFFS) return fail(Fail.NO_EFFECT)
                val old = f.status
                val p = party.toMutableList().also { it[target] = f.copy(status = null, statusTurn = 0) }
                Result(p, bag.take(itemId)!!, used + (itemId to (used[itemId] ?: 0) + 1), 0, null, buffs, cleansed = old)
            }
            is Items.Effect.Buff -> {
                val me = party.getOrNull(active) ?: return fail(Fail.NO_TARGET)
                if (me.hp <= 0) return fail(Fail.NO_TARGET)
                val nextBuffs = when (e.kind) {
                    "overclock" -> if (buffs.overclockTurns > 0) return fail(Fail.ALREADY_ACTIVE) else buffs.copy(overclockTurns = e.amount)
                    "defense" -> if (buffs.defenseHits > 0) return fail(Fail.ALREADY_ACTIVE) else buffs.copy(defenseHits = e.amount)
                    "sandbox" -> if (buffs.sandboxTurns > 0) return fail(Fail.ALREADY_ACTIVE) else buffs.copy(sandboxTurns = e.amount)
                    "auto_repair" -> if (buffs.autoRepairTurns > 0) return fail(Fail.ALREADY_ACTIVE) else buffs.copy(autoRepairTurns = e.amount)
                    "weakness" -> if (buffs.weaknessTurns > 0) return fail(Fail.ALREADY_ACTIVE) else buffs.copy(weaknessTurns = e.amount)
                    "ultimate" -> if (buffs.ultimateTurns > 0) return fail(Fail.ALREADY_ACTIVE) else buffs.copy(ultimateTurns = e.amount)
                    else -> return fail(Fail.UNKNOWN)
                }
                Result(party, bag.take(itemId)!!, used + (itemId to (used[itemId] ?: 0) + 1), 0, null, nextBuffs)
            }
            is Items.Effect.Shield -> {
                val me = party.getOrNull(active) ?: return fail(Fail.NO_TARGET)
                if (me.hp <= 0) return fail(Fail.NO_TARGET)
                if (buffs.hasShield()) return fail(Fail.ALREADY_ACTIVE)
                val shieldHp = (me.hpMax * e.pct / 100f).roundToInt().coerceAtLeast(1)
                val nextBuffs = buffs.copy(computeShieldHp = shieldHp, computeShieldTurns = e.turns)
                Result(party, bag.take(itemId)!!, used + (itemId to (used[itemId] ?: 0) + 1), 0, null, nextBuffs)
            }
            Items.Effect.None -> fail(Fail.NOT_BATTLE)
        }
    }
}

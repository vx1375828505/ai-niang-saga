package com.aitrainer.game.world

import com.aitrainer.game.battle.Fighter
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * 背包和特殊道具（2026-12-15，老板原话：「复活卡是从副本奖励或者野怪掉落」「增加一个背包系统和特殊道具系统，
 * 以后有别的特殊道具我会告诉你」「没有使用上限」）。全部数据驱动：加新道具 = 在 DEFS 加一行 + 掉落表加概率 + 三语 item.<id>。
 * 界面（背包页、战斗里用道具的按钮）归前端，接口见 docs/ITEMS.md。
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

    val DEFS: List<ItemDef> = listOf(
        ItemDef(DRINK, Kind.BATTLE, Effect.Heal(40), stackCap = 99, sources = listOf("开局 3 罐", "野怪/精英怪掉落", "副本和 Boss 奖励")),
        ItemDef(REVIVE, Kind.BATTLE, Effect.Revive(50), stackCap = 99, sources = listOf("野怪/精英怪掉落", "副本首胜和重打", "AI 老板首胜和重打"))
    )

    private val byId = DEFS.associateBy { it.id }
    fun def(id: String): ItemDef? = byId[id]
}

/** 背包：道具 id → 数量。不认识的 id 读档时丢掉；数量按 stackCap 截断。 */
data class Bag(val counts: Map<String, Int> = emptyMap()) {
    fun count(id: String) = counts[id] ?: 0
    fun has(id: String) = count(id) > 0

    /** 加道具，超出上限的部分丢掉；返回新背包和实际加了几个 */
    fun add(id: String, n: Int = 1): Pair<Bag, Int> {
        val def = Items.def(id) ?: return this to 0
        val now = count(id)
        val added = n.coerceAtLeast(0).coerceAtMost(def.stackCap - now).coerceAtLeast(0)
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
        fun decode(raw: String?): Bag = Bag(raw.orEmpty().split(',').mapNotNull { e ->
            val id = e.substringBefore(':')
            val n = e.substringAfter(':', "").toIntOrNull() ?: return@mapNotNull null
            val def = Items.def(id) ?: return@mapNotNull null
            if (n <= 0) null else id to n.coerceAtMost(def.stackCap)
        }.toMap())

        /** v1.5.0 老存档：只有能量饮料数（Preferences「drinks」/ .md 存档 story.drinks），并进背包 */
        fun fromLegacy(drinks: Int) = Bag().add(Items.DRINK, drinks).first
    }
}

/** 掉落表。概率都在这里，调数值只改这一处。 */
object Loot {
    data class Drop(val item: String, val count: Int)
    data class Chance(val item: String, val pct: Int, val min: Int = 1, val max: Int = min)

    enum class Source { WILD, ELITE, DUNGEON_FIRST, DUNGEON_REPLAY, BOSS_FIRST, BOSS_REPLAY }

    val TABLE: Map<Source, List<Chance>> = mapOf(
        Source.WILD to listOf(Chance(Items.DRINK, 30), Chance(Items.REVIVE, 4)),
        Source.ELITE to listOf(Chance(Items.DRINK, 70, 1, 2), Chance(Items.REVIVE, 25)),
        Source.DUNGEON_FIRST to listOf(Chance(Items.DRINK, 100, 2), Chance(Items.REVIVE, 100, 1)),
        Source.DUNGEON_REPLAY to listOf(Chance(Items.DRINK, 100, 1), Chance(Items.REVIVE, 35)),
        Source.BOSS_FIRST to listOf(Chance(Items.DRINK, 100, 3), Chance(Items.REVIVE, 100, 2)),
        Source.BOSS_REPLAY to listOf(Chance(Items.DRINK, 100, 1), Chance(Items.REVIVE, 60))
    )

    fun roll(source: Source, random: Random): List<Drop> = TABLE.getValue(source).mapNotNull { c ->
        if (random.nextInt(100) >= c.pct) null else Drop(c.item, if (c.max > c.min) random.nextInt(c.min, c.max + 1) else c.min)
    }

    /** 期望值（文档和测试用） */
    fun expected(source: Source, item: String) = TABLE.getValue(source).filter { it.item == item }
        .sumOf { it.pct / 100.0 * (it.min + it.max) / 2.0 }
}

/**
 * 战斗中用道具。用掉一个回合：前端调 use 拿到新队伍，再让敌人出手（BattleEngine.settleReply）。
 * 输赢不变：出战 AI 娘全部阵亡才算输；复活卡只能救已倒下的，不能在全灭后用（全灭即结束）。
 */
object BattleItems {
    enum class Fail { NONE_LEFT, UNKNOWN, NOT_BATTLE, LIMIT, NO_TARGET, FULL_HP }

    data class Result(val party: List<Fighter>, val bag: Bag, val used: Map<String, Int>, val healed: Int, val fail: Fail? = null)

    /** 能救的人：已倒下的（复活卡）或还站着且没满血的当前出战者（饮料） */
    fun targets(itemId: String, party: List<Fighter>, active: Int): List<Int> = when (Items.def(itemId)?.effect) {
        is Items.Effect.Revive -> party.indices.filter { party[it].hp <= 0 }
        is Items.Effect.Heal -> listOf(active).filter { party[it].hp in 1 until party[it].hpMax }
        else -> emptyList()
    }

    /**
     * @param used 本场每种道具已经用了几个（perFight 限制用；复活卡 perFight = 0 不限）
     * @param target 队伍下标：复活卡选倒下的那位；饮料给当前出战者
     */
    fun use(itemId: String, party: List<Fighter>, target: Int, bag: Bag, used: Map<String, Int>): Result {
        fun fail(f: Fail) = Result(party, bag, used, 0, f)
        val def = Items.def(itemId) ?: return fail(Fail.UNKNOWN)
        if (def.kind != Items.Kind.BATTLE) return fail(Fail.NOT_BATTLE)
        if (!bag.has(itemId)) return fail(Fail.NONE_LEFT)
        if (def.perFight > 0 && (used[itemId] ?: 0) >= def.perFight) return fail(Fail.LIMIT)
        val f = party.getOrNull(target) ?: return fail(Fail.NO_TARGET)
        val hp = when (val e = def.effect) {
            is Items.Effect.Revive -> if (f.hp > 0) return fail(Fail.NO_TARGET) else (f.hpMax * e.pct / 100f).roundToInt().coerceAtLeast(1)
            is Items.Effect.Heal -> if (f.hp <= 0) return fail(Fail.NO_TARGET) else if (f.hp >= f.hpMax) return fail(Fail.FULL_HP)
                else (f.hp + (f.hpMax * e.pct / 100f).roundToInt()).coerceAtMost(f.hpMax)
            Items.Effect.None -> return fail(Fail.NOT_BATTLE)
        }
        val healed = hp - f.hp.coerceAtLeast(0)
        val p = party.toMutableList().also { it[target] = f.copy(hp = hp, status = null, statusTurn = 0) }
        return Result(p, bag.take(itemId)!!, used + (itemId to (used[itemId] ?: 0) + 1), healed)
    }
}

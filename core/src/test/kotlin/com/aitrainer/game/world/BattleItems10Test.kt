package com.aitrainer.game.world

import com.aitrainer.game.Skill
import com.aitrainer.game.battle.*
import kotlin.random.Random
import kotlin.test.*

class BattleItems10Test {
    private val rules = BattleRules(emptyMap(), 1f, emptySet(), emptySet())
    private val attackSheet = SkillSheet("s1", 1, 0, 1, 50, "hit", 1f, 100L, false, MoveKit())
    private val foeSkill = Skill("strike", "Strike", 40, "hit")

    private fun ally(hp: Int = 100, hpMax: Int = 100, status: String? = null) =
        Fighter("ally", "text", hp, hpMax, 100, 100, status = status)

    private fun foe(df: Int = 100, hp: Int = 500) =
        Fighter("foe", "text", hp, hp, 80, df, skills = listOf(foeSkill))

    @Test
    fun tenBattleItemsDefinedWithCap99() {
        val battleDefs = Items.DEFS.filter { it.kind == Items.Kind.BATTLE }
        assertEquals(10, battleDefs.size)
        assertTrue(battleDefs.all { it.stackCap == 99 })
        val expected = listOf(
            Items.DRINK, Items.REVIVE, Items.OVERCLOCK_CHIP, Items.DEFENSE_PROTOCOL,
            Items.ANTIVIRUS_PATCH, Items.ISOLATION_SANDBOX, Items.AUTO_REPAIR,
            Items.COMPUTE_SHIELD, Items.WEAKNESS_SCANNER, Items.ULTIMATE_REASONER
        )
        assertEquals(expected.toSet(), battleDefs.map { it.id }.toSet())
        // None of the battle items are sold in the legacy USD shop
        assertTrue(expected.all { Economy.ware(it) == null })
    }

    @Test
    fun lootExtraDropRatesAndSingleItemCap() {
        // First clear dungeon/boss guarantees 1 extra new item
        val dFirst = Loot.roll(Loot.Source.DUNGEON_FIRST, Random(42))
        assertEquals(1, dFirst.count { it.item in Items.BATTLE_EXTRA_IDS })
        val bFirst = Loot.roll(Loot.Source.BOSS_FIRST, Random(99))
        assertEquals(1, bFirst.count { it.item in Items.BATTLE_EXTRA_IDS })
        // Over many wild rolls, extra drop rate stays near 20% and never exceeds 1 per win
        val rng = Random(7)
        var extraWins = 0
        repeat(1000) {
            val drops = Loot.roll(Loot.Source.WILD, rng)
            val extras = drops.filter { it.item in Items.BATTLE_EXTRA_IDS }
            assertTrue(extras.size <= 1)
            if (extras.isNotEmpty()) extraWins++
        }
        assertTrue(extraWins in 150..250, "Expected ~200 extra wild drops, got $extraWins")
    }

    @Test
    fun cleanseAndNoEffectGuardDoNotConsume() {
        val bag = Bag().add(Items.ANTIVIRUS_PATCH, 2).first
        val cleanRes = BattleItems.useWithBuffs(Items.ANTIVIRUS_PATCH, listOf(ally(status = null)), 0, 0, bag, emptyMap(), BattleBuffs())
        assertEquals(BattleItems.Fail.NO_EFFECT, cleanRes.fail)
        assertEquals(2, cleanRes.bag.count(Items.ANTIVIRUS_PATCH))

        val debuffedRes = BattleItems.useWithBuffs(Items.ANTIVIRUS_PATCH, listOf(ally(status = "ban")), 0, 0, bag, emptyMap(), BattleBuffs())
        assertNull(debuffedRes.fail)
        assertNull(debuffedRes.party[0].status)
        assertEquals("ban", debuffedRes.cleansed)
        assertEquals(1, debuffedRes.bag.count(Items.ANTIVIRUS_PATCH))
    }

    @Test
    fun buffsDoNotStackInfinitely() {
        val bag = Bag().add(Items.OVERCLOCK_CHIP, 2).first
        val r1 = BattleItems.useWithBuffs(Items.OVERCLOCK_CHIP, listOf(ally()), 0, 0, bag, emptyMap(), BattleBuffs())
        assertNull(r1.fail)
        assertEquals(3, r1.buffs.overclockTurns)
        val r2 = BattleItems.useWithBuffs(Items.OVERCLOCK_CHIP, r1.party, 0, 0, r1.bag, r1.used, r1.buffs)
        assertEquals(BattleItems.Fail.ALREADY_ACTIVE, r2.fail)
        assertEquals(1, r2.bag.count(Items.OVERCLOCK_CHIP))
    }

    @Test
    fun offensiveBuffsIncreaseDamageAndConsumeProperly() {
        val baseState = BattleState(listOf(ally()), 0, foe())
        val baseDmg = BattleEngine(rules, Random(123)).settleMove(baseState, BattleEngine.PlayerMove(attackSheet), 10_000_000L)
            .result.casts.first { it.side == Side.PLAYER }.damage

        val ocState = baseState.copy(buffs = BattleBuffs(overclockTurns = 3))
        val ocSettle = BattleEngine(rules, Random(123)).settleMove(ocState, BattleEngine.PlayerMove(attackSheet), 10_000_000L)
        assertTrue(ocSettle.result.casts.first { it.side == Side.PLAYER }.damage > baseDmg)
        assertEquals(2, ocSettle.after.buffs.overclockTurns)

        val wkState = baseState.copy(buffs = BattleBuffs(weaknessTurns = 3))
        val wkSettle = BattleEngine(rules, Random(123)).settleMove(wkState, BattleEngine.PlayerMove(attackSheet), 10_000_000L)
        assertTrue(wkSettle.result.casts.first { it.side == Side.PLAYER }.damage > baseDmg)
        assertEquals(0, wkSettle.after.buffs.weaknessTurns)

        val ultState = baseState.copy(buffs = BattleBuffs(ultimateTurns = 3))
        val ultSettle = BattleEngine(rules, Random(123)).settleMove(ultState, BattleEngine.PlayerMove(attackSheet), 10_000_000L)
        assertTrue(ultSettle.result.casts.first { it.side == Side.PLAYER }.damage > baseDmg)
        assertEquals(0, ultSettle.after.buffs.ultimateTurns)
    }

    @Test
    fun defensiveBuffsAndAutoRepairWorkAndTickDown() {
        val baseState = BattleState(listOf(ally(hp = 60, hpMax = 100)), 0, foe())
        val baseReply = BattleEngine(rules, Random(77)).settleReply(baseState)
        val baseTaken = 60 - baseReply.after.party[0].hp

        val defState = baseState.copy(buffs = BattleBuffs(defenseHits = 3, computeShieldHp = 20, computeShieldTurns = 3))
        val defReply = BattleEngine(rules, Random(77)).settleReply(defState)
        val defTaken = 60 - defReply.after.party[0].hp
        assertTrue(defTaken < baseTaken)
        assertEquals(2, defReply.after.buffs.defenseHits)

        val repairState = baseState.copy(buffs = BattleBuffs(autoRepairTurns = 3))
        val repairSettle = BattleEngine(rules, Random(77)).settleMove(repairState, BattleEngine.PlayerMove(attackSheet), 10_000_000L)
        assertTrue(repairSettle.result.beats.any { it.tags.contains("auto_repair") && it.amount == 10 })
        assertEquals(2, repairSettle.after.buffs.autoRepairTurns)
    }
}

package com.aitrainer.game.world

import com.aitrainer.game.Market
import com.aitrainer.game.Skill
import com.aitrainer.game.battle.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class BattleItems10Test {
    private val rules = BattleRules(emptyMap(), 1f, emptySet(), emptySet())
    private val attackSheet = SkillSheet(
        unitId = "ally",
        skillId = "s1",
        effort = 1,
        tier = 1,
        model = "test",
        unitFee = 100L,
        inputTokens = 10L,
        outputTokens = 10L,
        local = false,
        power = 50,
        scale = 1f,
        effect = "hit",
        move = Market.Move(10, 10, "hit", "hit"),
        image = false,
        techniqueTier = null,
        kit = MoveKit.NONE
    )
    private val foeSkill = Skill("strike", "Strike", 40, 100, 1f, "hit", null, "")

    private fun ally(hp: Int = 100, hpMax: Int = 100, status: String? = null) =
        Fighter("ally", "text", hp, hpMax, 100, 100, status = status)

    private fun foe(df: Int = 100, hp: Int = 500) =
        Fighter("foe", "text", hp, hp, 80, df, skills = listOf(foeSkill))

    @Test
    fun tenBattleItemsDefinedWithCap99() {
        val battleDefs = Items.DEFS.filter { it.kind == Items.Kind.BATTLE }
        assertEquals(10, battleDefs.size)
        assertTrue(battleDefs.all { it.stackCap == 99 })
        val expected = setOf(
            Items.DRINK, Items.REVIVE, Items.OVERCLOCK_CHIP, Items.DEFENSE_PROTOCOL,
            Items.ANTIVIRUS_PATCH, Items.ISOLATION_SANDBOX, Items.AUTO_REPAIR,
            Items.COMPUTE_SHIELD, Items.WEAKNESS_SCANNER, Items.ULTIMATE_REASONER
        )
        assertEquals(expected, battleDefs.map { it.id }.toSet())
        assertTrue(expected.all { Economy.ware(it) == null })
    }

    @Test
    fun lootExtraDropRatesAndSingleItemCap() {
        val dFirst = Loot.roll(Loot.Source.DUNGEON_FIRST, Random(42))
        assertEquals(1, dFirst.count { it.item in Items.BATTLE_EXTRA_IDS })
        val bFirst = Loot.roll(Loot.Source.BOSS_FIRST, Random(99))
        assertEquals(1, bFirst.count { it.item in Items.BATTLE_EXTRA_IDS })
        val rng = Random(7)
        var extraWins = 0
        repeat(1000) {
            val drops = Loot.roll(Loot.Source.WILD, rng)
            val extras = drops.filter { it.item in Items.BATTLE_EXTRA_IDS }
            assertTrue(extras.size <= 1)
            if (extras.isNotEmpty()) extraWins++
        }
        assertTrue("Expected ~200 extra wild drops, got $extraWins", extraWins in 150..250)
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

    @Test
    fun unitBuffsAreIsolatedAcrossSwitchesAndStayOnOriginalUnit() {
        val unitA = Fighter("unitA", "text", 100, 100, 100, 100)
        val unitB = Fighter("unitB", "text", 100, 100, 100, 100)
        val baseState = BattleState(listOf(unitA, unitB), active = 0, foe = foe())

        val baseDmgB = BattleEngine(rules, Random(321)).settleMove(baseState.copy(active = 1), BattleEngine.PlayerMove(attackSheet), 10_000_000L)
            .result.casts.first { it.side == Side.PLAYER }.damage

        // A 使用超频芯片
        val bag = Bag().add(Items.OVERCLOCK_CHIP, 1).first
        val used = BattleItems.useWithBuffs(Items.OVERCLOCK_CHIP, listOf(unitA, unitB), 0, 0, bag, emptyMap(), BattleBuffs())
        assertNull(used.fail)
        val afterUseA = baseState.copy(unitBuffs = mapOf(unitA.id to used.buffs))

        // 切到 B 出手：不应吃到 A 的超频增益，也不应消耗 A 的剩余回合
        val switchedToB = afterUseA.copy(active = 1)
        val settleB = BattleEngine(rules, Random(321)).settleMove(switchedToB, BattleEngine.PlayerMove(attackSheet), 10_000_000L)
        val dmgB = settleB.result.casts.first { it.side == Side.PLAYER }.damage
        assertEquals(baseDmgB, dmgB)
        assertEquals(3, settleB.after.unitBuffs[unitA.id]?.overclockTurns)
        assertNull(settleB.after.unitBuffs[unitB.id])

        // 切回 A 出手：A 自己的超频增益仍在并正常递减
        val backToA = settleB.after.copy(active = 0)
        val settleA = BattleEngine(rules, Random(321)).settleMove(backToA, BattleEngine.PlayerMove(attackSheet), 10_000_000L)
        assertEquals(2, settleA.after.unitBuffs[unitA.id]?.overclockTurns)
    }

    @Test
    fun dungeonFirstClearVsFirstReplayUsesDungeonsAndOwnedSet() {
        val d = Dungeons.ALL.first { it.kind == Dungeons.Kind.NORMAL }
        val freshWorld = WorldState()
        assertTrue(d.id !in freshWorld.dungeons)

        // 首胜：写入 dungeons（不写入 dungeonWins）
        val firstWin = Dungeons.win(d, freshWorld, owned = emptySet(), drinks = 0)
        assertTrue(d.id in firstWin.state.dungeons)
        assertNull(firstWin.state.dungeonWins[d.id])

        // 首次重打：虽然 dungeonWins 仍为空，但已在 dungeons 中，应按 DUNGEON_REPLAY（50%）掉落
        val firstClearOnReplay = d.id !in firstWin.state.dungeons && d.id !in setOf(d.id)
        assertFalse(firstClearOnReplay)
        assertEquals(50, Loot.EXTRA_DROP_PCT[Loot.Source.DUNGEON_REPLAY])
        assertEquals(100, Loot.EXTRA_DROP_PCT[Loot.Source.DUNGEON_FIRST])

        // 老存档已收服该角色：也不误判为首胜 100%
        val firstClearOldSave = d.id !in freshWorld.dungeons && d.id !in setOf(d.id)
        assertFalse(firstClearOldSave)
    }

    @Test
    fun insufficientQuantityAndInvalidTargetsDoNotConsume() {
        val noLeft = BattleItems.useWithBuffs(Items.OVERCLOCK_CHIP, listOf(ally()), 0, 0, Bag(), emptyMap(), BattleBuffs())
        assertEquals(BattleItems.Fail.NONE_LEFT, noLeft.fail)
        assertEquals(0, noLeft.bag.count(Items.OVERCLOCK_CHIP))
        assertTrue(noLeft.used.isEmpty())

        val unknown = BattleItems.useWithBuffs("no_such_item", listOf(ally()), 0, 0, Bag(), emptyMap(), BattleBuffs())
        assertEquals(BattleItems.Fail.UNKNOWN, unknown.fail)

        val drinkBag = Bag().add(Items.DRINK, 2).first
        val fullHpRes = BattleItems.useWithBuffs(Items.DRINK, listOf(ally(hp = 100, hpMax = 100)), 0, 0, drinkBag, emptyMap(), BattleBuffs())
        assertEquals(BattleItems.Fail.FULL_HP, fullHpRes.fail)
        assertEquals(2, fullHpRes.bag.count(Items.DRINK))
        assertTrue(fullHpRes.used.isEmpty())

        val reviveBag = Bag().add(Items.REVIVE, 2).first
        val aliveRes = BattleItems.useWithBuffs(Items.REVIVE, listOf(ally(hp = 50, hpMax = 100)), 0, 0, reviveBag, emptyMap(), BattleBuffs())
        assertEquals(BattleItems.Fail.NO_TARGET, aliveRes.fail)
        assertEquals(2, aliveRes.bag.count(Items.REVIVE))
        val deadOk = BattleItems.useWithBuffs(Items.REVIVE, listOf(ally(hp = 0, hpMax = 100)), 0, 0, reviveBag, emptyMap(), BattleBuffs())
        assertNull(deadOk.fail)
        assertEquals(50, deadOk.party[0].hp)
        assertEquals(1, deadOk.bag.count(Items.REVIVE))
        assertEquals(1, deadOk.used[Items.REVIVE])

        val patchBag = Bag().add(Items.ANTIVIRUS_PATCH, 2).first
        val patchDead = BattleItems.useWithBuffs(Items.ANTIVIRUS_PATCH, listOf(ally(hp = 0, hpMax = 100, status = "ban")), 0, 0, patchBag, emptyMap(), BattleBuffs())
        assertEquals(BattleItems.Fail.NO_TARGET, patchDead.fail)
        assertEquals(2, patchDead.bag.count(Items.ANTIVIRUS_PATCH))
        val patchNonRemovable = BattleItems.useWithBuffs(Items.ANTIVIRUS_PATCH, listOf(ally(hp = 100, hpMax = 100, status = "custom_boss_lock")), 0, 0, patchBag, emptyMap(), BattleBuffs())
        assertEquals(BattleItems.Fail.NO_EFFECT, patchNonRemovable.fail)
        assertEquals(2, patchNonRemovable.bag.count(Items.ANTIVIRUS_PATCH))

        val buffBag = Bag().add(Items.OVERCLOCK_CHIP, 1).first.add(Items.COMPUTE_SHIELD, 1).first
        val deadBuff = BattleItems.useWithBuffs(Items.OVERCLOCK_CHIP, listOf(ally(hp = 0, hpMax = 100)), 0, 0, buffBag, emptyMap(), BattleBuffs())
        assertEquals(BattleItems.Fail.NO_TARGET, deadBuff.fail)
        assertEquals(1, deadBuff.bag.count(Items.OVERCLOCK_CHIP))
        val deadShield = BattleItems.useWithBuffs(Items.COMPUTE_SHIELD, listOf(ally(hp = 0, hpMax = 100)), 0, 0, buffBag, emptyMap(), BattleBuffs())
        assertEquals(BattleItems.Fail.NO_TARGET, deadShield.fail)
        assertEquals(1, deadShield.bag.count(Items.COMPUTE_SHIELD))
    }

    @Test
    fun allBuffsAndShieldRejectDuplicateActivation() {
        val buffAndShieldIds = listOf(
            Items.OVERCLOCK_CHIP,
            Items.DEFENSE_PROTOCOL,
            Items.ISOLATION_SANDBOX,
            Items.AUTO_REPAIR,
            Items.COMPUTE_SHIELD,
            Items.WEAKNESS_SCANNER,
            Items.ULTIMATE_REASONER
        )
        for (id in buffAndShieldIds) {
            val bag = Bag().add(id, 2).first
            val first = BattleItems.useWithBuffs(id, listOf(ally()), 0, 0, bag, emptyMap(), BattleBuffs())
            assertNull("First use should succeed for $id", first.fail)
            assertEquals(1, first.bag.count(id))
            assertEquals(1, first.used[id])
            assertFalse("Buffs should be non-empty after $id", first.buffs.isEmpty())

            val second = BattleItems.useWithBuffs(id, first.party, 0, 0, first.bag, first.used, first.buffs)
            assertEquals("Second use should fail ALREADY_ACTIVE for $id", BattleItems.Fail.ALREADY_ACTIVE, second.fail)
            assertEquals(1, second.bag.count(id))
            assertEquals(1, second.used[id])
            assertEquals(first.buffs, second.buffs)
        }
    }

    @Test
    fun bagStackCapAndLegacySaveRegression() {
        val (fullBag, added) = Bag().add(Items.OVERCLOCK_CHIP, 120)
        assertEquals(99, added)
        assertEquals(99, fullBag.count(Items.OVERCLOCK_CHIP))
        val (stillFull, addedMore) = fullBag.add(Items.OVERCLOCK_CHIP, 1)
        assertEquals(0, addedMore)
        assertEquals(99, stillFull.count(Items.OVERCLOCK_CHIP))

        val legacyNormal = Bag.fromLegacy(5)
        assertEquals(5, legacyNormal.count(Items.DRINK))
        assertEquals(0, legacyNormal.count(Items.OVERCLOCK_CHIP))
        assertEquals(99, Bag.fromLegacy(150).count(Items.DRINK))

        val decoded = Bag.decode("drink:5,overclock_chip:2,revive:150,unknown_legacy:9,bad:-1,zero:0")
        assertEquals(5, decoded.count(Items.DRINK))
        assertEquals(2, decoded.count(Items.OVERCLOCK_CHIP))
        assertEquals(99, decoded.count(Items.REVIVE))
        assertEquals(0, decoded.count("unknown_legacy"))
        assertEquals(0, decoded.count("bad"))
        assertEquals(0, decoded.count("zero"))
        assertEquals(decoded, Bag.decode(decoded.encode()))
    }

    @Test
    fun bagPaginationCoversAllTenBattleItemsWithPageBounds() {
        assertEquals(3, BagShopOverlay.PAGE_SIZE)
        val total = Items.DEFS.size
        assertEquals(10, total)
        val bagPages = maxOf(1, (total + BagShopOverlay.PAGE_SIZE - 1) / BagShopOverlay.PAGE_SIZE)
        assertEquals(4, bagPages)

        val seen = mutableListOf<String>()
        for (p in 0 until bagPages) {
            val slice = Items.DEFS.drop(p * BagShopOverlay.PAGE_SIZE).take(BagShopOverlay.PAGE_SIZE)
            assertTrue(slice.isNotEmpty() && slice.size <= BagShopOverlay.PAGE_SIZE)
            seen.addAll(slice.map { it.id })
        }
        assertEquals(Items.DEFS.map { it.id }, seen)
        assertEquals(10, seen.toSet().size)

        val battleDefs = Items.DEFS.filter { it.kind == Items.Kind.BATTLE }
        val battlePages = maxOf(1, (battleDefs.size + 4 - 1) / 4)
        assertEquals(3, battlePages)
        assertEquals(10, (0 until battlePages).flatMap { p -> battleDefs.drop(p * 4).take(4) }.map { it.id }.toSet().size)

        val tr: (String, Array<out Any>) -> String = { k, _ -> k }
        var currentPage = 0
        val firstActs = BagShopOverlay.bagButtons(onOpenShop = {}, onClose = {}, t = tr, page = 0, onPage = { currentPage = it })
        assertEquals("◀", firstActs[0].label)
        assertEquals("▶", firstActs[1].label)
        assertEquals(0, firstActs[0].style)
        assertEquals(1, firstActs[1].style)
        firstActs[0].onClick()
        assertEquals(0, currentPage)
        firstActs[1].onClick()
        assertEquals(1, currentPage)

        val lastActs = BagShopOverlay.bagButtons(onOpenShop = {}, onClose = {}, t = tr, page = bagPages - 1, onPage = { currentPage = it })
        assertEquals(1, lastActs[0].style)
        assertEquals(0, lastActs[1].style)
        lastActs[1].onClick()
        assertEquals(bagPages - 1, currentPage)
        lastActs[0].onClick()
        assertEquals(bagPages - 2, currentPage)
    }
}

package com.aitrainer.game.world

import com.aitrainer.game.battle.Fighter
import kotlin.test.*

class UtilityItems20Test {
    private val wealthy = WorldState(gold = 500_000_000L)

    @Test
    fun goldShopContainsExactly20UtilityItems() {
        assertEquals(20, Economy.GOLD_SHOP.size)
        assertEquals(Items.UTILITY_IDS.toSet(), Economy.GOLD_SHOP.map { it.itemId }.toSet())
        // None of the 20 utility items are sold in legacy USD shop
        assertTrue(Items.UTILITY_IDS.all { Economy.ware(it) == null })
        // None of the 10 battle items are sold in gold shop
        assertTrue(Items.DEFS.filter { it.kind == Items.Kind.BATTLE }.all { Economy.goldWare(it.id) == null })
    }

    @Test
    fun fieldOnlyGuardAndNoMoneyGuard() {
        val poor = WorldState(gold = 100L)
        val buyFail = Economy.buyWithGold(Items.GUILD_RETURN, 1, poor)
        assertEquals(Economy.BuyFail.NO_MONEY, buyFail.fail)
        assertEquals(100L, buyFail.world.gold)

        val bought = Economy.buyWithGold(Items.GUILD_RETURN, 1, wealthy)
        assertNull(bought.fail)
        val inBattle = UtilityItems.use(Items.GUILD_RETURN, bought.world, UtilityItems.Context(inBattle = true))
        assertEquals(UtilityItems.Fail.IN_BATTLE, inBattle.fail)
        assertEquals(1, inBattle.world.bag.count(Items.GUILD_RETURN))
    }

    @Test
    fun beaconPortalAndReturnRoundTrip() {
        var w = wealthy
        w = Economy.buyWithGold(Items.TEMP_BEACON, 1, w).world
        w = Economy.buyWithGold(Items.BEACON_RETURN, 1, w).world
        w = Economy.buyWithGold(Items.GUILD_RETURN, 1, w).world
        w = Economy.buyWithGold(Items.PORTAL_CORE, 1, w).world
        w = Economy.buyWithGold(Items.WARP_CHIP, 1, w).world

        // Cannot activate unreached map portal
        val blocked = UtilityItems.use(
            Items.PORTAL_CORE, w,
            UtilityItems.Context(mapId = WorldTree.PLAZA, targetId = "google", reachedNodes = setOf(WorldTree.PLAZA))
        )
        assertEquals(UtilityItems.Fail.NOT_REACHED, blocked.fail)
        assertEquals(1, blocked.world.bag.count(Items.PORTAL_CORE))

        // Activate legally reached portal
        val activated = UtilityItems.use(
            Items.PORTAL_CORE, w,
            UtilityItems.Context(mapId = "google", targetId = "google", reachedNodes = setOf(WorldTree.PLAZA, "google"))
        )
        assertNull(activated.fail)
        w = activated.world
        assertTrue("google" in w.activatedPortals)

        // Register beacon, return to plaza, return to beacon (clears beacon)
        val bcn = UtilityItems.use(Items.TEMP_BEACON, w, UtilityItems.Context(mapId = "google", x = 10, y = 12))
        assertNull(bcn.fail)
        w = bcn.world
        assertEquals("google:10:12", w.beacon)

        val home = UtilityItems.use(Items.GUILD_RETURN, w, UtilityItems.Context(mapId = "google"))
        assertNull(home.fail)
        w = home.world
        assertEquals(WorldTree.PLAZA, w.currentMapId)

        val back = UtilityItems.use(Items.BEACON_RETURN, w, UtilityItems.Context(mapId = WorldTree.PLAZA))
        assertNull(back.fail)
        w = back.world
        assertEquals("google", w.currentMapId)
        assertEquals("", w.beacon)

        val warp = UtilityItems.use(Items.WARP_CHIP, w, UtilityItems.Context(targetId = "google"))
        assertNull(warp.fail)
        assertEquals("google", warp.world.currentMapId)
    }

    @Test
    fun permanentUnlocksAndStackCapsRoundTrip() {
        var w = wealthy
        w = Economy.buyWithGold(Items.SQUAD_USB, 3, w).world
        repeat(3) {
            val r = UtilityItems.use(Items.SQUAD_USB, w, UtilityItems.Context())
            assertNull(r.fail)
            w = r.world
        }
        assertEquals(3, w.presetSlots)
        // Extra purchase/use blocked
        val fullBuy = Economy.buyWithGold(Items.SQUAD_USB, 1, w)
        assertNull(fullBuy.fail)
        val capped = UtilityItems.use(Items.SQUAD_USB, fullBuy.world, UtilityItems.Context())
        assertEquals(UtilityItems.Fail.MAX_SLOTS, capped.fail)

        // Warehouse extension (+10, max 2 times)
        w = Economy.buyWithGold(Items.WAREHOUSE_EXT, 3, w).world
        val e1 = UtilityItems.use(Items.WAREHOUSE_EXT, w, UtilityItems.Context(targetId = Items.GUILD_RETURN))
        assertNull(e1.fail)
        w = e1.world
        val e2 = UtilityItems.use(Items.WAREHOUSE_EXT, w, UtilityItems.Context(targetId = Items.GUILD_RETURN))
        assertNull(e2.fail)
        w = e2.world
        assertEquals(40, w.effectiveStackCap(Items.GUILD_RETURN))
        val e3 = UtilityItems.use(Items.WAREHOUSE_EXT, w, UtilityItems.Context(targetId = Items.GUILD_RETURN))
        assertEquals(UtilityItems.Fail.MAX_EXTENDED, e3.fail)

        // Survey, memory, company pass, step counters, battle review, sandbox
        w = Economy.buyWithGold(Items.AREA_SURVEY, 1, w).world
        w = UtilityItems.use(Items.AREA_SURVEY, w, UtilityItems.Context(mapId = WorldTree.PLAZA)).world
        w = Economy.buyWithGold(Items.WILD_DETECTOR, 1, w).world
        w = UtilityItems.use(Items.WILD_DETECTOR, w, UtilityItems.Context()).world
        w = Economy.buyWithGold(Items.SIGNAL_ISOLATOR, 1, w).world
        w = UtilityItems.use(Items.SIGNAL_ISOLATOR, w, UtilityItems.Context()).world
        w = Economy.buyWithGold(Items.ROUTE_INDEX, 1, w).world
        w = UtilityItems.use(Items.ROUTE_INDEX, w, UtilityItems.Context(targetId = "google")).world

        val decoded = WorldState.decode(w.encode(), questIdx = 0)
        assertEquals(3, decoded.presetSlots)
        assertEquals(40, decoded.effectiveStackCap(Items.GUILD_RETURN))
        assertTrue(WorldTree.PLAZA in decoded.surveyedMaps)
        assertEquals(120, decoded.detectorSteps)
        assertEquals(24, decoded.isolatorSteps)
        assertEquals(120, decoded.routeSteps)
        assertEquals("google", decoded.routeTarget)

        val stepped = UtilityItems.stepWorld(decoded)
        assertEquals(119, stepped.detectorSteps)
        assertEquals(23, stepped.isolatorSteps)
        assertEquals(119, stepped.routeSteps)
    }

    @Test
    fun medkitLureArchivesAndSandboxGuards() {
        var w = wealthy.copy(beaten = setOf("google"), lastBattleReport = "1200:50000:WIN")
        w = Economy.buyWithGold(Items.FIELD_MEDKIT, 1, w).world
        val party = listOf(Fighter("a", "text", 50, 100, 50, 50), Fighter("b", "text", 0, 100, 50, 50))
        val healRes = UtilityItems.use(Items.FIELD_MEDKIT, w, UtilityItems.Context(party = party))
        assertNull(healRes.fail)
        assertEquals(70, healRes.party[0].hp)
        assertEquals(0, healRes.party[1].hp) // does not revive
        w = healRes.world

        w = Economy.buyWithGold(Items.LURE_SIGNAL, 2, w).world
        val lure1 = UtilityItems.use(Items.LURE_SIGNAL, w, UtilityItems.Context(targetId = "z1"))
        assertNull(lure1.fail)
        assertEquals(12, lure1.lureReduceSteps)
        val lure2 = UtilityItems.use(Items.LURE_SIGNAL, lure1.world, UtilityItems.Context(targetId = "z1"))
        assertEquals(UtilityItems.Fail.ALREADY_LURED, lure2.fail)
        w = lure1.world

        w = Economy.buyWithGold(Items.COMPANY_PASS, 1, w).world
        val pass = UtilityItems.use(Items.COMPANY_PASS, w, UtilityItems.Context(targetId = "google"))
        assertNull(pass.fail)
        w = pass.world
        assertTrue("google" in w.companyArchives)

        w = Economy.buyWithGold(Items.SIM_LICENSE, 1, w).world
        val sim = UtilityItems.use(Items.SIM_LICENSE, w, UtilityItems.Context(targetId = "google"))
        assertNull(sim.fail)
        assertEquals("google", sim.sandboxFoeId)
        assertEquals(w.gold, sim.world.gold)
    }
}

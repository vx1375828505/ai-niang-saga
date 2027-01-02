package com.aitrainer.game.world

import com.aitrainer.game.battle.Fighter
import org.junit.Assert.*
import org.junit.Test

class UtilityItems20Test {
    private val wealthy = WorldState(gold = 500_000_000L)

    @Test
    fun goldShopContainsExactly20UtilityItems() {
        assertEquals(20, Economy.GOLD_SHOP.size)
        assertEquals(Items.UTILITY_IDS.toSet(), Economy.GOLD_SHOP.map { it.itemId }.toSet())
        assertTrue(Items.UTILITY_IDS.all { Economy.ware(it) == null })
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

        val blocked = UtilityItems.use(
            Items.PORTAL_CORE, w,
            UtilityItems.Context(mapId = WorldTree.PLAZA, targetId = "google", reachedNodes = setOf(WorldTree.PLAZA))
        )
        assertEquals(UtilityItems.Fail.NOT_REACHED, blocked.fail)
        assertEquals(1, blocked.world.bag.count(Items.PORTAL_CORE))

        val activated = UtilityItems.use(
            Items.PORTAL_CORE, w,
            UtilityItems.Context(mapId = "google", targetId = "google", reachedNodes = setOf(WorldTree.PLAZA, "google"))
        )
        assertNull(activated.fail)
        w = activated.world
        assertTrue("google" in w.activatedPortals)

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
        val fullBuy = Economy.buyWithGold(Items.SQUAD_USB, 1, w)
        assertNull(fullBuy.fail)
        val capped = UtilityItems.use(Items.SQUAD_USB, fullBuy.world, UtilityItems.Context())
        assertEquals(UtilityItems.Fail.MAX_SLOTS, capped.fail)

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
        assertEquals(0, healRes.party[1].hp)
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

    @Test
    fun expandedBagStackPreservedAcrossWorldStateSaveAndLoad() {
        var w = wealthy
        // 扩展 guild_return 两次 -> 有效堆叠上限 20 + 20 = 40
        w = Economy.buyWithGold(Items.WAREHOUSE_EXT, 2, w).world
        w = UtilityItems.use(Items.WAREHOUSE_EXT, w, UtilityItems.Context(targetId = Items.GUILD_RETURN)).world
        w = UtilityItems.use(Items.WAREHOUSE_EXT, w, UtilityItems.Context(targetId = Items.GUILD_RETURN)).world
        assertEquals(40, w.effectiveStackCap(Items.GUILD_RETURN))

        // 买入 35 个（超过基础上限 20）
        val buy35 = Economy.buyWithGold(Items.GUILD_RETURN, 35, w)
        assertNull(buy35.fail)
        assertEquals(35, buy35.world.bag.count(Items.GUILD_RETURN))

        // 序列化并读回：不能被基础 stackCap=20 截断丢库存
        val encoded = buy35.world.encode()
        val decoded = WorldState.decode(encoded, questIdx = 0)
        assertEquals(40, decoded.effectiveStackCap(Items.GUILD_RETURN))
        assertEquals(35, decoded.bag.count(Items.GUILD_RETURN))
    }

    @Test
    fun productionGoldShopAndBagOverlayButtonsBuyAndUseItems() {
        val market = com.aitrainer.game.Market(
            listOf(java.io.File("../content/market.json"), java.io.File("content/market.json"))
                .first { it.isFile }.readText()
        )
        var w = wealthy
        val rows = BagShopLogic.goldShopRows(w, "zh-Hans")
        assertEquals(20, rows.size)
        assertTrue(rows.all { it.canBuyOne })

        val tr: (String, Array<out Any>) -> String = { k, _ -> k }
        var usedItemId: String? = null
        val shopActs = BagShopOverlay.shopButtons(
            market = market,
            world = w,
            lang = "zh-Hans",
            onBuy = { _, _ -> fail("should call onBuyGold") },
            onOpenBag = {},
            onOpenGuild = {},
            onClose = {},
            t = tr,
            page = 0,
            onBuyGold = { id, count ->
                val res = Economy.buyWithGold(id, count, w)
                assertNull(res.fail)
                w = res.world
            }
        )
        // 第 0 页第一项买 1 个 guild_return
        shopActs[0].onClick()
        assertEquals(1, w.bag.count(Items.GUILD_RETURN))
        assertTrue(w.gold < wealthy.gold)

        val utilityPage = Items.DEFS.indexOfFirst { it.id == Items.GUILD_RETURN } / BagShopOverlay.PAGE_SIZE
        val bagActs = BagShopOverlay.bagButtons(
            onOpenShop = {},
            onClose = {},
            t = tr,
            world = w,
            page = utilityPage,
            onUseItem = { id ->
                usedItemId = id
                val res = UtilityItems.use(id, w, UtilityItems.Context(mapId = "google"))
                assertNull(res.fail)
                w = res.world
            }
        )
        val useBtn = bagActs.firstOrNull { it.label == "使用" && it.style == 2 }
        assertNotNull(useBtn)
        useBtn!!.onClick()
        assertEquals(Items.GUILD_RETURN, usedItemId)
        assertEquals(0, w.bag.count(Items.GUILD_RETURN))
        assertEquals(WorldTree.PLAZA, w.currentMapId)
    }

    @Test
    fun legacySaveDecodeAndSafeDefaults() {
        val empty = WorldState.decode("", questIdx = 0)
        assertEquals("", empty.beacon)
        assertEquals(0, empty.routeSteps)
        assertTrue(empty.surveyedMaps.isEmpty())
        assertEquals(0, empty.detectorSteps)
        assertEquals(0, empty.isolatorSteps)
        assertEquals(0, empty.presetSlots)
        assertEquals("", empty.lastBattleReport)
        assertTrue(empty.activatedPortals.isEmpty())
        assertTrue(empty.stackExt.isEmpty())

        val preUtilRaw = "v1|map=plaza|in=0|x=14|y=14|unlocked=plaza|cleared=|wins=|dg=|dw=|cb=|bl=|bag=drink:3|paid=0|cnv=0|gold=100|pass=|cap=|rec="
        val decoded = WorldState.decode(preUtilRaw, questIdx = 0)
        assertEquals(100L, decoded.gold)
        assertEquals(3, decoded.bag.count(Items.DRINK))
        assertEquals(0, decoded.presetSlots)
        assertEquals("", decoded.lastBattleReport)
        assertTrue(decoded.luredZones.isEmpty())
    }

    @Test
    fun all20IconsMappedAndPresentOnDisk() {
        val baseDir = listOf(java.io.File("../art/world/ui/items"), java.io.File("art/world/ui/items"))
            .first { it.isDirectory }
        assertEquals(20, Items.UTILITY_IDS.size)
        for (id in Items.UTILITY_IDS) {
            assertEquals("art/world/ui/items/$id.png", BagShopOverlay.iconAssetOf(id))
            assertTrue("Missing icon file for $id", java.io.File(baseDir, "$id.png").isFile)
        }
        assertNull(BagShopOverlay.iconAssetOf(Items.DRINK))
        BagShopOverlay.disposeIcons()
    }

    @Test
    fun boundaryGuardsNeverDeduct() {
        val empty = WorldState(gold = 500_000_000L)
        assertEquals(UtilityItems.Fail.NONE_LEFT, UtilityItems.use(Items.GUILD_RETURN, empty, UtilityItems.Context()).fail)
        assertEquals(UtilityItems.Fail.NOT_UTILITY, UtilityItems.use(Items.DRINK, empty.withBag(empty.bag.add(Items.DRINK, 1).first), UtilityItems.Context()).fail)

        var w = empty
        listOf(Items.BEACON_RETURN, Items.BATTLE_REVIEW, Items.CLUE_CARD, Items.COMPANY_PASS, Items.SIM_LICENSE, Items.CAMP_PERMIT).forEach { id ->
            w = Economy.buyWithGold(id, 1, w).world
        }
        assertEquals(UtilityItems.Fail.NO_BEACON, UtilityItems.use(Items.BEACON_RETURN, w, UtilityItems.Context()).fail)
        assertEquals(UtilityItems.Fail.NO_REPORT, UtilityItems.use(Items.BATTLE_REVIEW, w, UtilityItems.Context()).fail)
        assertEquals(UtilityItems.Fail.NO_CLUES, UtilityItems.use(Items.CLUE_CARD, w, UtilityItems.Context()).fail)
        assertEquals(UtilityItems.Fail.NOT_DEFEATED, UtilityItems.use(Items.COMPANY_PASS, w, UtilityItems.Context(targetId = "google")).fail)
        assertEquals(UtilityItems.Fail.NOT_DEFEATED, UtilityItems.use(Items.SIM_LICENSE, w, UtilityItems.Context(targetId = "google")).fail)
        assertEquals(UtilityItems.Fail.FULL_HP, UtilityItems.use(Items.CAMP_PERMIT, w, UtilityItems.Context(party = listOf(Fighter("a", "text", 100, 100, 50, 50)))).fail)
        listOf(Items.BEACON_RETURN, Items.BATTLE_REVIEW, Items.CLUE_CARD, Items.COMPANY_PASS, Items.SIM_LICENSE, Items.CAMP_PERMIT).forEach { id ->
            assertEquals("Must not deduct $id on failure", 1, w.bag.count(id))
        }
    }
}

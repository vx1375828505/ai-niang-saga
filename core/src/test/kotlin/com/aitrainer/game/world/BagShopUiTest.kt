package com.aitrainer.game.world

import com.aitrainer.game.Market
import com.aitrainer.game.battle.Fighter
import com.badlogic.gdx.utils.JsonReader
import java.io.File
import org.junit.Assert.*
import org.junit.Test

/** T35 / T37 背包、商店、AI 娘个人消费面板与买门票确认弹窗逻辑单元测试。 */
class BagShopUiTest {
    private fun loadMarket(): Market {
        val f = listOf(File("../content/market.json"), File("content/market.json"))
            .firstOrNull { it.isFile }
            ?: error("找不到 content/market.json")
        return Market(f.readText())
    }

    private fun readLang(code: String): Set<String> {
        val f = listOf(File("../content/lang/$code.json"), File("content/lang/$code.json"))
            .firstOrNull { it.isFile }
            ?: error("找不到 content/lang/$code.json")
        val root = JsonReader().parse(f.readText())
        val keys = mutableSetOf<String>()
        var child = root.child
        while (child != null) {
            if (!child.name.isNullOrBlank()) keys += child.name
            child = child.next
        }
        return keys
    }

    @Test fun i18nKeysPresentAcrossAllThreeLanguages() {
        val required = listOf(
            "bag.title", "bag.hint", "bag.noFallen", "bag.pickRevive", "bag.reviveOk",
            "bag.fullHp", "bag.out", "bag.dropSuffix",
            "shop.title", "shop.rule", "shop.hint", "shop.buy1", "shop.buy5",
            "shop.buyOk", "shop.noMoney", "shop.bagFull",
            "panel.btn", "panel.title", "panel.tier", "panel.spent", "panel.nextGate",
            "panel.maxTier", "panel.personalNote", "panel.recordTitle", "panel.battles",
            "panel.damage", "panel.fieldNote", "panel.prev", "panel.next",
            "ticket.title", "ticket.kindFull", "ticket.kindReplay", "ticket.kindPass",
            "ticket.cost", "ticket.balance", "ticket.after", "ticket.noRefund",
            "ticket.confirm", "ticket.noMoney", "ticket.cancel"
        )
        for (lang in listOf("zh-Hans", "zh-Hant", "en")) {
            val keys = readLang(lang)
            for (k in required) {
                assertTrue("$lang 缺少 key: $k", k in keys)
            }
        }
    }

    @Test fun panelSummaryShowsRealScaleSpendAndRecordWithoutDecreasingOnShopSpend() {
        val market = loadMarket()
        val aiId = "kimi"
        repeat(6) { market.charge(aiId, market.quote(aiId, "signature").fee) }
        val spentBefore = market.spent(aiId)
        assertTrue(spentBefore > 0L)

        val world = WorldState().recordFight(listOf(aiId), won = true, damage = mapOf(aiId to 1200L), kos = mapOf(aiId to 2))
        val p1 = BagShopLogic.panelSummary(market, aiId, world, "zh-Hans")
        assertEquals(aiId, p1.id)
        assertEquals(Economy.fmtRealZh(spentBefore), p1.spentText)
        assertEquals(1, p1.record.battles)
        assertEquals(1, p1.record.wins)
        assertEquals(1200L, p1.record.damage)
        assertEquals(2, p1.record.kos)
        assertTrue(p1.progress in 0f..1f)

        val richWorld = world.copy(paidNano = 0L)
        val paid = Economy.pay(market.total() + 100L * Market.USD, richWorld, 50L * Market.USD)
        assertNotNull(paid)
        val p2 = BagShopLogic.panelSummary(market, aiId, paid!!, "zh-Hans")
        assertEquals(p1.spentText, p2.spentText)
        assertEquals(p1.version, p2.version)
    }

    @Test fun shopRowsReflectPriceBalanceAndStackCap() {
        val market = loadMarket()
        val emptyWorld = WorldState()
        val rowsPoor = BagShopLogic.shopRows(market, emptyWorld, "zh-Hans")
        assertEquals(Economy.SHOP.size, rowsPoor.size)
        assertTrue("零余额时不能买", rowsPoor.all { !it.canBuyOne && !it.canBuyFive })

        val buyRes = Economy.buy(Items.REVIVE, 2, 10_000L * Market.USD, emptyWorld)
        assertNull(buyRes.fail)
        assertEquals(2, buyRes.bought)
        assertEquals(2, buyRes.world.bag.count(Items.REVIVE))
        assertEquals(4_000L * Market.USD, buyRes.costNano)

        assertTrue(BagShopLogic.formatMoney(Economy.toNano(5_000_000_000L), "en").contains("B"))
        assertTrue(BagShopLogic.formatMoney(Economy.toNano(5_000_000_000L), "zh-Hans").contains("亿"))
    }

    @Test fun ticketPreviewComputesFullReplayAndFreePassAccurately() {
        val boss = AiBosses.ALL.first { it.storyQuest == null && it.worthB > 0.0 }
        val fullTicket = boss.thresholdNano
        val richTotal = fullTicket * 2

        val fullPreview = BagShopLogic.ticketPreview(boss.nodeId, questIdx = 99, totalNano = richTotal, world = WorldState(), lang = "zh-Hans")
        assertNotNull(fullPreview)
        assertFalse(fullPreview!!.isReplay)
        assertFalse(fullPreview.isFreePass)
        assertTrue(fullPreview.check.canChallenge)
        assertEquals(Economy.fmtRealZh(fullTicket), fullPreview.ticketText)
        assertEquals(Economy.fmtRealZh(richTotal - fullTicket), fullPreview.afterBalanceText)

        val passWorld = WorldState(passes = setOf(boss.nodeId))
        val passPreview = BagShopLogic.ticketPreview(boss.nodeId, questIdx = 99, totalNano = 0L, world = passWorld, lang = "zh-Hans")
        assertNotNull(passPreview)
        assertTrue(passPreview!!.isFreePass)
        assertEquals(0L, passPreview.check.ticketNano)

        val beatenWorld = WorldState(beaten = setOf(boss.nodeId))
        val replayPreview = BagShopLogic.ticketPreview(boss.nodeId, questIdx = 99, totalNano = richTotal, world = beatenWorld, lang = "zh-Hans")
        assertNotNull(replayPreview)
        assertTrue(replayPreview!!.isReplay)
        assertEquals(fullTicket * Economy.REPLAY_TICKET_PCT / 100, replayPreview.check.ticketNano)
    }

    @Test fun battleItemsReviveUnlimitedPerFightAndHealWorks() {
        val party = listOf(
            Fighter("kimi", "长文", 50, 100, 20, 10, null, 0, emptyList()),
            Fighter("qwen", "代码", 0, 120, 22, 12, "ban", 2, emptyList())
        )
        var bag = Bag().add(Items.DRINK, 2).first.add(Items.REVIVE, 3).first
        var used = emptyMap<String, Int>()

        val healRes = BattleItems.use(Items.DRINK, party, 0, bag, used)
        assertNull(healRes.fail)
        assertEquals(90, healRes.party[0].hp)
        assertEquals(1, healRes.bag.count(Items.DRINK))
        bag = healRes.bag
        used = healRes.used

        val rev1 = BattleItems.use(Items.REVIVE, healRes.party, 1, bag, used)
        assertNull(rev1.fail)
        assertEquals(60, rev1.party[1].hp)
        assertNull(rev1.party[1].status)
        assertEquals(2, rev1.bag.count(Items.REVIVE))

        val downedAgain = rev1.party.toMutableList().also { it[1] = it[1].copy(hp = 0) }
        val rev2 = BattleItems.use(Items.REVIVE, downedAgain, 1, rev1.bag, rev1.used)
        assertNull(rev2.fail)
        assertEquals(60, rev2.party[1].hp)
        assertEquals(1, rev2.bag.count(Items.REVIVE))
    }
}

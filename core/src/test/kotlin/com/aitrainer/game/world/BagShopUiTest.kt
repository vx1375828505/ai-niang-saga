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
            "ticket.confirm", "ticket.noMoney", "ticket.cancel",
            "guild.title", "guild.rate", "guild.totalUsd", "guild.availUsd", "guild.goldWallet",
            "guild.maxCan", "guild.previewCost", "guild.afterUsd", "guild.afterGold",
            "guild.ticketWarn", "guild.hint", "guild.all", "guild.confirm", "guild.ok",
            "guild.noMoney", "guild.overflow"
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
        val rows = BagShopLogic.shopRows(market, emptyWorld, "zh-Hans")
        assertEquals(Economy.SHOP.size, rows.size)
        assertTrue("旧美元商店不再售卖战斗道具", rows.isEmpty())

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

    @Test fun guildAllButtonSelectsMaxWithoutDeductingAndConfirmDeductsAt50To1() {
        val market = loadMarket()
        val aiId = "kimi"
        repeat(4) { market.charge(aiId, market.quote(aiId, "signature").fee) }
        val spentBefore = market.spent(aiId)
        val totalNano = Economy.toNano(275L)
        var world = WorldState(paidNano = Economy.toNano(20L), gold = 3L)
        var selectedQty = 1L
        var cancelled = false
        val tr: (String, Array<out Any>) -> String = { k, _ -> k }

        val initialPreview = BagShopLogic.guildPreview(totalNano, world, selectedQty, "zh-Hans")
        assertEquals(totalNano, initialPreview.totalNano)
        assertEquals(Economy.toNano(255L), initialPreview.balanceNano)
        assertNotEquals(initialPreview.totalText, initialPreview.balanceText)
        assertEquals(5L, initialPreview.maxGold)

        val acts1 = BagShopOverlay.guildButtons(
            preview = initialPreview,
            onSelectQty = { q -> selectedQty = q },
            onConfirm = {
                val res = Economy.exchangeGold(totalNano, world, selectedQty)
                if (res.fail == null) world = res.world
            },
            onCancel = { cancelled = true },
            t = tr
        )
        // 点击「全部」仅选择最多可兑数量，不扣款、不加金币
        acts1[3].onClick()
        assertEquals(5L, selectedQty)
        assertEquals(Economy.toNano(20L), world.paidNano)
        assertEquals(0L, world.convertedNano)
        assertEquals(3L, world.gold)

        val selectedPreview = BagShopLogic.guildPreview(totalNano, world, selectedQty, "zh-Hans")
        assertEquals(5L, selectedPreview.selectedGold)
        assertEquals(Economy.toNano(250L), selectedPreview.costNano)
        assertEquals(Economy.fmtRealZh(Economy.toNano(5L)), selectedPreview.afterBalanceText)
        assertEquals(Economy.fmtGoldZh(8L), selectedPreview.afterGoldText)
        assertEquals(Economy.fmtRealZh(Economy.toNano(5L)), selectedPreview.remainderText)

        // 取消不扣款
        val acts2 = BagShopOverlay.guildButtons(
            preview = selectedPreview,
            onSelectQty = { q -> selectedQty = q },
            onConfirm = {
                val res = Economy.exchangeGold(totalNano, world, selectedQty)
                if (res.fail == null) world = res.world
            },
            onCancel = { cancelled = true },
            t = tr
        )
        assertEquals(2, acts2[3].style)
        acts2[5].onClick()
        assertTrue(cancelled)
        assertEquals(Economy.toNano(20L), world.paidNano)
        assertEquals(0L, world.convertedNano)
        assertEquals(3L, world.gold)

        // 确认才按 50:1 实际扣款，历史个人 AI 成长不倒退
        acts2[4].onClick()
        assertEquals(Economy.toNano(20L), world.paidNano)
        assertEquals(Economy.toNano(250L), world.convertedNano)
        assertEquals(8L, world.gold)
        assertEquals(Economy.toNano(5L), Economy.balance(totalNano, world))
        assertEquals(spentBefore, market.spent(aiId))
    }

    @Test fun guildSingleConfirmConsumesIntentAndAllowsExplicitRepeat() {
        val totalNano = Economy.toNano(200L) // 足够兑换 4 金币
        var world = WorldState()
        val guard = GuildConfirmGuard()
        val tr: (String, Array<out Any>) -> String = { k, _ -> k }

        fun acts() = BagShopOverlay.guildButtons(
            preview = BagShopLogic.guildPreview(totalNano, world, guard.qty, "zh-Hans"),
            onSelectQty = { q -> guard.select(q) },
            onConfirm = {
                val res = guard.confirm(totalNano, world)
                if (res != null && res.fail == null) world = res.world
            },
            onCancel = {},
            t = tr,
            confirmArmed = guard.armed
        )

        // 余额足够时，单次确认快速双击只扣一次
        val b1 = acts()
        assertEquals(2, b1[4].style)
        b1[4].onClick()
        assertEquals(1L, world.gold)
        assertEquals(Economy.toNano(50L), world.convertedNano)
        assertFalse(guard.armed)

        // 未重新选择数量前的第二次点击（含同帧快速双击）必须零扣款
        b1[4].onClick()
        val bAfter = acts()
        assertEquals(0, bAfter[4].style)
        bAfter[4].onClick()
        assertEquals(1L, world.gold)
        assertEquals(Economy.toNano(50L), world.convertedNano)

        // 显式再次选择数量（即使仍是 +1）后恢复可确认，可正常进行下一笔合法兑换
        bAfter[0].onClick()
        assertTrue(guard.armed)
        val bReArmed = acts()
        assertEquals(2, bReArmed[4].style)
        bReArmed[4].onClick()
        assertEquals(2L, world.gold)
        assertEquals(Economy.toNano(100L), world.convertedNano)
        assertFalse(guard.armed)

        // 余额不足的失败确认保留 armed，不锁死操作
        guard.select(10L)
        assertTrue(guard.armed)
        val failRes = guard.confirm(totalNano, world)
        assertEquals(Economy.ExchangeFail.NO_MONEY, failRes?.fail)
        assertTrue(guard.armed)
        assertEquals(2L, world.gold)
    }
}

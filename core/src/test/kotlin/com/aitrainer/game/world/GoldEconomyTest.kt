package com.aitrainer.game.world

import com.aitrainer.game.Market
import com.aitrainer.game.SaveFile
import com.badlogic.gdx.utils.JsonReader
import java.io.File
import org.junit.Assert.*
import org.junit.Test

/** 金币系统、50:1 累计显示金额兑换、双账本隔离、公会 NPC 与存档迁移单元测试。 */
class GoldEconomyTest {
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

    @Test fun exchangeRateFiftyToOneAndRemainderPreserved() {
        assertEquals(400L, Economy.NANO_PER_REAL_USD)
        assertEquals(20_000L, Economy.NANO_PER_GOLD)

        // 5000 显示金额 -> 100 金币，余额归 0
        val total5000 = Economy.toNano(5_000L)
        val res = Economy.exchangeAllGold(total5000, WorldState())
        assertNull(res.fail)
        assertEquals(100L, res.goldGained)
        assertEquals(total5000, res.costNano)
        assertEquals(100L, res.world.gold)
        assertEquals(total5000, res.world.convertedNano)
        assertEquals(0L, Economy.balance(total5000, res.world))

        // 5049 显示金额 -> 100 金币，余数 49 保留
        val total5049 = Economy.toNano(5_049L)
        val rem = Economy.exchangeAllGold(total5049, WorldState())
        assertNull(rem.fail)
        assertEquals(100L, rem.goldGained)
        assertEquals(Economy.toNano(49L), Economy.balance(total5049, rem.world))

        // 再次全部兑换：余数不足 50 失败且不扣减
        val again = Economy.exchangeAllGold(total5049, rem.world)
        assertEquals(Economy.ExchangeFail.NO_MONEY, again.fail)
        assertEquals(0L, again.goldGained)
        assertEquals(rem.world, again.world)
    }

    @Test fun exchangeGuardsBadCountInsufficientAndOverflow() {
        val w0 = WorldState()
        val total = Economy.toNano(100L)
        assertEquals(Economy.ExchangeFail.BAD_COUNT, Economy.exchangeGold(total, w0, 0L).fail)
        assertEquals(Economy.ExchangeFail.BAD_COUNT, Economy.exchangeGold(total, w0, -5L).fail)
        assertEquals(Economy.ExchangeFail.NO_MONEY, Economy.exchangeGold(total, w0, 3L).fail)
        assertEquals(w0, Economy.exchangeGold(total, w0, 3L).world)

        val overflow = Economy.exchangeGold(Long.MAX_VALUE, w0, Long.MAX_VALUE / Economy.NANO_PER_GOLD + 1L)
        assertEquals(Economy.ExchangeFail.OVERFLOW, overflow.fail)
        assertEquals(w0, overflow.world)

        val nearFullGold = WorldState(gold = Economy.MAX_SAFE_AMOUNT)
        assertEquals(Economy.ExchangeFail.OVERFLOW, Economy.exchangeGold(Economy.toNano(100L), nearFullGold, 1L).fail)
    }

    @Test fun balanceUsesSequentialSafeSubtractionOnExtremeLedgers() {
        val m = Economy.MAX_SAFE_AMOUNT
        // 复现 Dot 驳回用例：total = M + 100000, paid = M - 1, converted = 100000，真实余额应为 1，不可多兑金币
        val repro = WorldState(paidNano = m - 1L, convertedNano = 100_000L)
        val totalRepro = m + 100_000L
        assertEquals(1L, Economy.balance(totalRepro, repro))
        assertEquals(0L, Economy.exchangeableGold(totalRepro, repro))
        val exFail = Economy.exchangeGold(totalRepro, repro, 1L)
        assertEquals(Economy.ExchangeFail.NO_MONEY, exFail.fail)
        assertEquals(repro, exFail.world)

        // total = Long.MAX_VALUE = 2*M + 1，双扣款各 M 后剩余 1
        val bothHalf = WorldState(paidNano = m, convertedNano = m)
        assertEquals(1L, Economy.balance(Long.MAX_VALUE, bothHalf))
        assertEquals(0L, Economy.exchangeableGold(Long.MAX_VALUE, bothHalf))

        // 双方均超额扣款：不溢出且归 0
        val maxed = WorldState(paidNano = Long.MAX_VALUE, convertedNano = Long.MAX_VALUE)
        assertEquals(0L, Economy.balance(Long.MAX_VALUE, maxed))
        assertEquals(0L, Economy.balance(100L, maxed))

        // 负总额/损坏负扣款字段边界
        assertEquals(0L, Economy.balance(-100L, WorldState()))
        assertEquals(1_000L, Economy.balance(1_000L, WorldState(paidNano = -500L, convertedNano = -200L)))
    }

    @Test fun marketTotalSaturatesWithoutOverflowAcrossMultipleCharacters() {
        val halfMax = Long.MAX_VALUE / 2
        val market = loadMarket()
        val ids = market.profiles.keys.filter { it !in com.aitrainer.game.Support.ids }.take(3)
        assertTrue("需要至少 3 位非辅助角色", ids.size == 3)

        // 2 位角色各自达到 Long.MAX_VALUE / 2：精确求和无溢出
        market.restore("${ids[0]}:$halfMax|${ids[1]}:$halfMax")
        assertEquals(halfMax * 2L, market.total())

        // 3 位角色各自达到 Long.MAX_VALUE / 2：安全饱和封顶到 Long.MAX_VALUE
        market.restore("${ids[0]}:$halfMax|${ids[1]}:$halfMax|${ids[2]}:$halfMax")
        assertEquals(Long.MAX_VALUE, market.total())

        // charge 极值饱和不溢出
        market.charge(ids[0], Long.MAX_VALUE)
        assertEquals(Long.MAX_VALUE, market.spent(ids[0]))
        assertEquals(Long.MAX_VALUE, market.total())

        // 结合双扣款余额查询仍安全不溢出
        val w = WorldState(paidNano = halfMax, convertedNano = halfMax)
        assertEquals(1L, Economy.balance(market, w))
    }

    @Test fun goldEconomyAssetsPresentAndValidPng() {
        val required = listOf(
            "art/world/ui/icon_gold.png",
            "art/world/ui/npc_guild_marker.png",
            "art/world/npcs/npc_guild.png"
        )
        val pngMagic = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        for (rel in required) {
            val f = listOf(File("../$rel"), File(rel)).firstOrNull { it.isFile }
            assertNotNull("缺少正式资产: $rel", f)
            val bytes = f!!.readBytes()
            assertTrue("PNG 文件过小: $rel", bytes.size > 100)
            assertArrayEquals("PNG 文件头无效: $rel", pngMagic, bytes.copyOfRange(0, 8))
        }
    }

    @Test fun personalAiGrowthNeverRollsBackAndBossTicketsShareBalance() {
        val market = loadMarket()
        val id = "kimi"
        val gate = Market.gates[1] * Market.USD
        market.charge(id, gate)
        val spentBefore = market.spent(id)
        val tierBefore = market.tier(id)
        val totalBefore = market.total()

        val ex = Economy.exchangeGold(totalBefore, WorldState(), 10L)
        assertNull(ex.fail)
        assertEquals(spentBefore, market.spent(id))
        assertEquals(tierBefore, market.tier(id))
        assertEquals(totalBefore, market.total())
        assertEquals(totalBefore - 10L * Economy.NANO_PER_GOLD, Economy.balance(market, ex.world))

        // 老板门票使用同一可用余额（扣掉 paidNano + convertedNano）
        val boss = AiBosses.of("google")!!
        val ticket = boss.thresholdNano
        val totalForBoth = ticket + 5L * Economy.NANO_PER_GOLD
        val afterEx = Economy.exchangeGold(totalForBoth, WorldState(), 5L).world
        assertEquals(ticket, Economy.balance(totalForBoth, afterEx))
        val entered = Economy.enterBoss("google", boss.storyUnlock, totalForBoth, afterEx)
        assertNotNull(entered)
        assertEquals(0L, Economy.balance(totalForBoth, entered!!))
        assertEquals(5L, entered.gold)
    }

    @Test fun worldStateAndMarkdownSaveRoundTripAndOldSaveDefaults() {
        val w = WorldState(paidNano = 123_456L, convertedNano = 40_000L, gold = 2L)
        val encoded = w.encode()
        assertTrue(encoded.contains("|cnv=40000"))
        assertTrue(encoded.contains("|gold=2"))

        val decoded = WorldState.decode(encoded, questIdx = 1)
        assertEquals(123_456L, decoded.paidNano)
        assertEquals(40_000L, decoded.convertedNano)
        assertEquals(2L, decoded.gold)

        // 旧存档缺少 cnv/gold 字段 → 默认为 0
        val legacyRaw = encoded.substringBefore("|cnv=")
        val legacy = WorldState.decode(legacyRaw, questIdx = 1)
        assertEquals(0L, legacy.convertedNano)
        assertEquals(0L, legacy.gold)

        // SaveFile .md 往返保持 world 字段完整
        val data = SaveFile.Data(
            playerName = "测试",
            playerId = "p1",
            saveCode = "C1",
            savedAt = "2026-12-31",
            version = "1.5.0",
            episode = 1,
            totalSpend = 0,
            fraction = 0L,
            ledger = "",
            field = "",
            season = "",
            hairStyle = 0,
            hairColor = 0,
            clothColor = 0,
            px = 14,
            py = 23,
            party = emptyList(),
            bench = emptyList(),
            activeIdx = 0,
            freeBalls = 0,
            maxBalls = 0,
            story = SaveFile.StoryState(1, 5, "kimi", 3),
            world = encoded
        )
        val md = SaveFile.toMarkdown(data, "", "")
        val parsed = SaveFile.parse(md)
        assertTrue(parsed is SaveFile.Result.Ok)
        val back = WorldState.decode((parsed as SaveFile.Result.Ok).data.world, questIdx = 1)
        assertEquals(40_000L, back.convertedNano)
        assertEquals(2L, back.gold)
    }

    @Test fun goldFormattingAndUnifiedGoldShopHookAndLegacyShopCleared() {
        // 无 $ 符号，万/亿缩写
        assertFalse(Economy.fmtGoldZh(123L).contains("$"))
        assertEquals("123", Economy.fmtGoldZh(123L))
        assertTrue(Economy.fmtGoldZh(250_000L).contains("万"))
        assertTrue(Economy.fmtGoldZh(300_000_000L).contains("亿"))
        assertFalse(Economy.fmtGold(250_000L).contains("$"))

        // 旧美元商店不再售卖战斗道具
        assertTrue(Economy.SHOP.isEmpty())
        assertNull(Economy.ware(Items.DRINK))
        assertNull(Economy.ware(Items.REVIVE))

        // 金币支付与商城统一接口（供卡 3 接入）
        val w = WorldState(gold = 500L)
        assertNull(Economy.payGold(w, 501L))
        val catalog = listOf(Economy.GoldWare(Items.DRINK, 100L))
        val bought = Economy.buyWithGold(Items.DRINK, 2, w, catalog)
        assertNull(bought.fail)
        assertEquals(2, bought.bought)
        assertEquals(300L, bought.world.gold)
        assertEquals(2, bought.world.bag.count(Items.DRINK))
    }

    @Test fun plazaGuildNpcWalkableAndI18nPresent() {
        val plaza = Layouts.of(WorldTree.PLAZA)!!
        val guild = plaza.npcs.firstOrNull { it.id == "guild" }
        assertNotNull("广场缺少 guild NPC", guild)
        assertTrue("guild NPC 必须在可走地格", plaza.walkable(guild!!.at.x, guild.at.y))

        val required = listOf(
            "npc.guild", "gold.balance", "shop.legacyEmpty", "shop.toGuild",
            "guild.title", "guild.rate", "guild.availUsd", "guild.goldWallet",
            "guild.maxCan", "guild.previewCost", "guild.afterUsd", "guild.afterGold",
            "guild.ticketWarn", "guild.hint", "guild.all", "guild.confirm",
            "guild.ok", "guild.noMoney", "guild.overflow"
        )
        for (lang in listOf("zh-Hans", "zh-Hant", "en")) {
            val keys = readLang(lang)
            for (k in required) assertTrue("$lang 缺少 key: $k", k in keys)
        }
    }

    @Test fun duplicateOpsAndCorruptOldSaveBoundaries() {
        // 连续重复兑换：第二次余额不足必须保持世界状态不变
        val total = Economy.toNano(60L)
        val first = Economy.exchangeGold(total, WorldState(), 1L)
        assertNull(first.fail)
        assertEquals(1L, first.world.gold)
        assertEquals(Economy.toNano(10L), Economy.balance(total, first.world))
        val second = Economy.exchangeGold(total, first.world, 1L)
        assertEquals(Economy.ExchangeFail.NO_MONEY, second.fail)
        assertEquals(first.world, second.world)

        // 连续重复金币扣款：超额或负值不改变余额
        val wPaid = Economy.payGold(first.world, 1L)
        assertNotNull(wPaid)
        assertEquals(0L, wPaid!!.gold)
        assertNull(Economy.payGold(wPaid, 1L))
        assertNull(Economy.payGold(wPaid, -1L))

        // 金币购买边界：非法数量、负单价、溢出单价、背包已满
        val catalog = listOf(Economy.GoldWare(Items.DRINK, 10L))
        assertEquals(Economy.BuyFail.BAD_COUNT, Economy.buyWithGold(Items.DRINK, 0, WorldState(gold = 100L), catalog).fail)
        assertEquals(Economy.BuyFail.BAD_COUNT, Economy.buyWithGold(Items.DRINK, 100, WorldState(gold = 100L), catalog).fail)
        assertEquals(Economy.BuyFail.NO_MONEY, Economy.buyWithGold(Items.DRINK, 1, WorldState(gold = 100L), listOf(Economy.GoldWare(Items.DRINK, -5L))).fail)
        assertEquals(Economy.BuyFail.NO_MONEY, Economy.buyWithGold(Items.DRINK, 2, WorldState(gold = Economy.MAX_SAFE_AMOUNT), listOf(Economy.GoldWare(Items.DRINK, Economy.MAX_SAFE_AMOUNT))).fail)
        val fullBag = Bag().add(Items.DRINK, Items.def(Items.DRINK)!!.stackCap).first
        val fullRes = Economy.buyWithGold(Items.DRINK, 1, WorldState(bag = fullBag, gold = 100L), catalog)
        assertEquals(Economy.BuyFail.BAG_FULL, fullRes.fail)
        assertEquals(100L, fullRes.world.gold)

        // 损坏旧档：负值、非数字、超界 cnv/gold/paid 安全归零或钳位
        val corruptNeg = WorldState.decode("v1|map=plaza|paid=-99|cnv=-500|gold=-12", questIdx = 1)
        assertEquals(0L, corruptNeg.paidNano)
        assertEquals(0L, corruptNeg.convertedNano)
        assertEquals(0L, corruptNeg.gold)
        val corruptBad = WorldState.decode("v1|map=plaza|paid=abc|cnv=NaN|gold=xyz", questIdx = 1)
        assertEquals(0L, corruptBad.paidNano)
        assertEquals(0L, corruptBad.convertedNano)
        assertEquals(0L, corruptBad.gold)
        val corruptHuge = WorldState.decode("v1|map=plaza|paid=${Long.MAX_VALUE}|cnv=${Long.MAX_VALUE}|gold=${Long.MAX_VALUE}", questIdx = 1)
        assertEquals(Long.MAX_VALUE / 2, corruptHuge.paidNano)
        assertEquals(Long.MAX_VALUE / 2, corruptHuge.convertedNano)
        assertEquals(Long.MAX_VALUE / 2, corruptHuge.gold)
    }
}

package com.aitrainer.game.world

import com.aitrainer.game.Market
import com.aitrainer.game.battle.Fighter
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * T34 / T36 经济、门票余额边界、复活卡消耗、重刷掉落与个人消费隔离回归测试。
 */
class EconomyItemRegressionTest {

    private fun loadMarket(): Market = Market(File("../content/market.json").readText())

    @Test fun shopAndTicketBalanceBoundaries() {
        val w = WorldState()
        val revivePrice = Economy.ware(Items.REVIVE)!!.priceNano

        // 商店余额差 1 失败，恰好成功且余额归 0
        val shortBuy = Economy.buy(Items.REVIVE, 1, revivePrice - 1L, w)
        assertEquals(Economy.BuyFail.NO_MONEY, shortBuy.fail)
        assertEquals(0, shortBuy.bought)
        assertEquals(0L, shortBuy.costNano)
        assertEquals(0, shortBuy.world.bag.count(Items.REVIVE))

        val exactBuy = Economy.buy(Items.REVIVE, 1, revivePrice, w)
        assertNull(exactBuy.fail)
        assertEquals(1, exactBuy.bought)
        assertEquals(revivePrice, exactBuy.costNano)
        assertEquals(1, exactBuy.world.bag.count(Items.REVIVE))
        assertEquals(0L, Economy.balance(revivePrice, exactBuy.world))

        // 未知商品 / 非法数量
        assertEquals(Economy.BuyFail.NOT_SOLD, Economy.buy("unknown", 1, revivePrice * 10, w).fail)
        assertEquals(Economy.BuyFail.BAD_COUNT, Economy.buy(Items.REVIVE, 0, revivePrice * 10, w).fail)
        assertEquals(Economy.BuyFail.BAD_COUNT, Economy.buy(Items.REVIVE, 100, revivePrice * 100, w).fail)

        // 背包堆叠上限 99：剩 1 格时买 5 个只成交 1 个，也只扣 1 个的钱；满包拒绝
        val nearFull = w.withBag(Bag().add(Items.REVIVE, 98).first)
        val partial = Economy.buy(Items.REVIVE, 5, revivePrice * 10, nearFull)
        assertNull(partial.fail)
        assertEquals(1, partial.bought)
        assertEquals(revivePrice, partial.costNano)
        assertEquals(99, partial.world.bag.count(Items.REVIVE))

        val full = Economy.buy(Items.REVIVE, 1, revivePrice * 10, partial.world)
        assertEquals(Economy.BuyFail.BAG_FULL, full.fail)
        assertEquals(0, full.bought)
        assertEquals(0L, full.costNano)

        // 老板门票余额边界：差 1 禁止，恰好扣到 0
        val boss = AiBosses.of("google")!!
        val ticket = boss.thresholdNano
        assertNull(Economy.enterBoss("google", boss.storyUnlock, ticket - 1L, w))
        val entered = Economy.enterBoss("google", boss.storyUnlock, ticket, w)
        assertNotNull(entered)
        assertEquals(0L, Economy.balance(ticket, entered!!))
    }

    @Test fun personalSpendingAndTierAreIsolatedFromTotalBalanceSpending() {
        val market = loadMarket()
        val id = "kimi"
        val gate = Market.gates[1] * Market.USD
        market.charge(id, gate)
        val spentBefore = market.spent(id)
        val tierBefore = market.tier(id)
        val totalBefore = market.total()
        assertTrue(tierBefore >= 1)

        // 商店消费 + 老板门票消费都只增 WorldState.paidNano，不影响个人消费 / 版本 / 累计总额
        val buyRes = Economy.buy(Items.REVIVE, 1, totalBefore, WorldState())
        assertNull(buyRes.fail)
        val boss = AiBosses.of("google")!!
        val afterBoss = Economy.enterBoss("google", boss.storyUnlock, totalBefore, buyRes.world)
        assertNotNull(afterBoss)

        assertEquals(spentBefore, market.spent(id))
        assertEquals(tierBefore, market.tier(id))
        assertEquals(totalBefore, market.total())
        assertTrue(Economy.balance(market, afterBoss!!) < totalBefore)
        assertEquals(
            totalBefore - buyRes.costNano - boss.thresholdNano,
            Economy.balance(market, afterBoss)
        )
    }

    @Test fun reviveCardConsumptionAndFailureGuards() {
        val alive = Fighter("kimi", "长文", 80, 100, 20, 10)
        val dead = Fighter("doubao", "流量", 0, 120, 22, 12, status = "ban", statusTurn = 2)
        val party = listOf(alive, dead)

        // 背包为空 -> NONE_LEFT
        val noStock = BattleItems.use(Items.REVIVE, party, 1, Bag(), emptyMap())
        assertEquals(BattleItems.Fail.NONE_LEFT, noStock.fail)
        assertEquals(0, noStock.party[1].hp)

        // 对存活目标使用复活卡 -> NO_TARGET 且不扣卡
        val oneCard = Bag().add(Items.REVIVE, 1).first
        val wrongTarget = BattleItems.use(Items.REVIVE, party, 0, oneCard, emptyMap())
        assertEquals(BattleItems.Fail.NO_TARGET, wrongTarget.fail)
        assertEquals(1, wrongTarget.bag.count(Items.REVIVE))

        // 合法目标 -> 复活至 50% 最大血量、清空异常状态、扣 1 张、计数 +1
        val ok = BattleItems.use(Items.REVIVE, party, 1, oneCard, emptyMap())
        assertNull(ok.fail)
        assertEquals(60, ok.party[1].hp)
        assertNull(ok.party[1].status)
        assertEquals(0, ok.bag.count(Items.REVIVE))
        assertEquals(1, ok.used[Items.REVIVE])
        assertEquals(60, ok.healed)

        // 再次用完 -> NONE_LEFT
        val againDown = ok.party.toMutableList().also { it[1] = it[1].copy(hp = 0) }
        assertEquals(BattleItems.Fail.NONE_LEFT, BattleItems.use(Items.REVIVE, againDown, 1, ok.bag, ok.used).fail)
        assertFalse(ok.bag.has(Items.REVIVE))
    }

    @Test fun rerunDropsAndBagStackCap() {
        // 首次与重刷掉落概率表完整性校验
        assertEquals(1.0, Loot.expected(Loot.Source.DUNGEON_REPLAY, Items.DRINK), 0.0001)
        assertEquals(0.35, Loot.expected(Loot.Source.DUNGEON_REPLAY, Items.REVIVE), 0.0001)
        assertEquals(1.0, Loot.expected(Loot.Source.BOSS_REPLAY, Items.DRINK), 0.0001)
        assertEquals(0.60, Loot.expected(Loot.Source.BOSS_REPLAY, Items.REVIVE), 0.0001)
        assertEquals(3.0, Loot.expected(Loot.Source.BOSS_FIRST, Items.DRINK), 0.0001)
        assertEquals(2.0, Loot.expected(Loot.Source.BOSS_FIRST, Items.REVIVE), 0.0001)

        // 随机掉落重刷 200 次：必定掉饮料，且复活卡会实际掉落
        val rng = Random(1234)
        var reviveHits = 0
        repeat(200) {
            val drops = Loot.roll(Loot.Source.BOSS_REPLAY, rng)
            assertTrue(drops.any { it.item == Items.DRINK && it.count == 1 })
            if (drops.any { it.item == Items.REVIVE && it.count == 1 }) reviveHits++
        }
        assertTrue("expected some revive drops on BOSS_REPLAY, got $reviveHits", reviveHits > 0)

        // Bag.addAll 遵循 stackCap = 99
        val almostFull = Bag().add(Items.DRINK, 98).first
        val (after, got) = almostFull.addAll(listOf(Loot.Drop(Items.DRINK, 3), Loot.Drop(Items.REVIVE, 2)))
        assertEquals(99, after.count(Items.DRINK))
        assertEquals(2, after.count(Items.REVIVE))
        assertEquals(listOf(Loot.Drop(Items.DRINK, 1), Loot.Drop(Items.REVIVE, 2)), got)
    }
}

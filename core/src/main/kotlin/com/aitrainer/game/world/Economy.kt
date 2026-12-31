package com.aitrainer.game.world

import com.aitrainer.game.Market

/**
 * 经济系统（2026-12-15「两套体系」+ 金币分账）：
 * ① 每位 AI 娘自己的个人累计消费：只有她在场出战、出招时才累计（Market.charge），只涨不减，决定版本 / 形态（Market.tier）。
 * ② 玩家累计显示金额（Market.total）可用于两处：
 *    - 老板门票：记在 WorldState.paidNano
 *    - 公会兑换金币：记在 WorldState.convertedNano（50 显示金额 = 1 金币，实际扣除、不回退个人成长）
 *    可用余额 = max(0, Market.total() − paidNano − convertedNano)。
 * ③ 独立金币钱包：WorldState.gold，用于金币商城功能道具；格式使用万/亿缩写，不带 $ 符号。
 * 老存档没有 paid / cnv / gold → 全部默认为 0。
 */
object Economy {
    // ---------- 真实量级 ----------

    /** 1 游戏美元 = 250 万真实美元。内部仍用 Market 的纳美元 Long（不溢出）。 */
    const val SCALE = 2_500_000L
    /** 1 真实美元（显示金额）= 400 纳游戏美元 */
    const val NANO_PER_REAL_USD = Market.USD / SCALE
    /** 金币兑换比例：50 累计显示金额 = 1 金币 */
    const val GOLD_RATE_USD = 50L
    /** 1 金币对应的内部纳游戏美元（50 × 400 = 20_000L） */
    const val NANO_PER_GOLD = GOLD_RATE_USD * NANO_PER_REAL_USD
    /** 账本安全上限，防止 Long 加法溢出 */
    const val MAX_SAFE_AMOUNT = Long.MAX_VALUE / 2

    /** 真实美元 → 内部纳美元 */
    fun toNano(realUsd: Long): Long = realUsd * NANO_PER_REAL_USD
    /** 内部纳美元 → 真实美元（向下取整） */
    fun realUsd(nano: Long): Long = nano / NANO_PER_REAL_USD

    /** 真实量级的短格式：$916.3B / $1.2T / $25.0M / $3,200（英文界面）。中文界面用 [fmtRealZh]。 */
    fun fmtReal(nano: Long): String = fmtUsd(realUsd(nano))
    fun fmtUsd(usd: Long): String {
        val a = kotlin.math.abs(usd); val sign = if (usd < 0) "-" else ""
        fun d(x: Double) = String.format(java.util.Locale.ROOT, "%.1f", x)
        return sign + when {
            a >= 1_000_000_000_000L -> "$" + d(a / 1e12) + "T"
            a >= 1_000_000_000L -> "$" + d(a / 1e9) + "B"
            a >= 1_000_000L -> "$" + d(a / 1e6) + "M"
            a >= 10_000L -> "$" + d(a / 1e3) + "K"
            else -> "$" + a
        }
    }
    /** 中文：$9163 亿 / $3.1 万亿 / $250 万 */
    fun fmtRealZh(nano: Long): String = fmtUsdZh(realUsd(nano))
    fun fmtUsdZh(usd: Long): String {
        val a = kotlin.math.abs(usd); val sign = if (usd < 0) "-" else ""
        fun d(x: Double) = String.format(java.util.Locale.ROOT, "%.1f", x).removeSuffix(".0")
        return sign + when {
            a >= 1_000_000_000_000L -> "$" + d(a / 1e12) + " 万亿"
            a >= 100_000_000L -> "$" + d(a / 1e8) + " 亿"
            a >= 10_000L -> "$" + d(a / 1e4) + " 万"
            else -> "$" + a
        }
    }

    /** 金币短格式（英文界面）：无 $ 符号，使用 K/M/B/T 缩写 */
    fun fmtGold(gold: Long): String {
        val a = kotlin.math.abs(gold); val sign = if (gold < 0) "-" else ""
        fun d(x: Double) = String.format(java.util.Locale.ROOT, "%.1f", x).removeSuffix(".0")
        return sign + when {
            a >= 1_000_000_000_000L -> d(a / 1e12) + "T"
            a >= 1_000_000_000L -> d(a / 1e9) + "B"
            a >= 1_000_000L -> d(a / 1e6) + "M"
            a >= 10_000L -> d(a / 1e3) + "K"
            else -> a.toString()
        }
    }

    /** 金币短格式（中文界面）：无 $ 符号，使用万/亿/万亿缩写 */
    fun fmtGoldZh(gold: Long): String {
        val a = kotlin.math.abs(gold); val sign = if (gold < 0) "-" else ""
        fun d(x: Double) = String.format(java.util.Locale.ROOT, "%.1f", x).removeSuffix(".0")
        return sign + when {
            a >= 1_000_000_000_000L -> d(a / 1e12) + "万亿"
            a >= 100_000_000L -> d(a / 1e8) + "亿"
            a >= 10_000L -> d(a / 1e4) + "万"
            else -> a.toString()
        }
    }

    /** 可用余额（纳美元）：总金额 − 门票已花 − 已兑换金币 */
    fun balance(totalNano: Long, w: WorldState): Long {
        val spent = safeAdd(w.paidNano.coerceAtLeast(0L), w.convertedNano.coerceAtLeast(0L))
        return (totalNano - spent).coerceAtLeast(0L)
    }
    fun balance(m: Market, w: WorldState): Long = balance(m.total(), w)

    private fun safeAdd(a: Long, b: Long): Long =
        if (a > MAX_SAFE_AMOUNT - b) MAX_SAFE_AMOUNT else a + b

    /** 扣钱（门票等）；余额不够或溢出返回 null（什么都不变） */
    fun pay(totalNano: Long, w: WorldState, amountNano: Long): WorldState? {
        if (amountNano < 0L) return null
        if (balance(totalNano, w) < amountNano) return null
        if (w.paidNano > MAX_SAFE_AMOUNT - amountNano) return null
        return w.copy(paidNano = w.paidNano + amountNano)
    }

    // ---------- 公会兑换：50 累计显示金额 → 1 金币 ----------

    enum class ExchangeFail { BAD_COUNT, NO_MONEY, OVERFLOW }
    data class ExchangeResult(
        val world: WorldState,
        val goldGained: Long,
        val costNano: Long,
        val fail: ExchangeFail?
    )

    /** 当前可用显示余额最多可兑换的金币数量（余数不足 50 保留在余额中） */
    fun exchangeableGold(totalNano: Long, w: WorldState): Long =
        (balance(totalNano, w) / NANO_PER_GOLD).coerceAtLeast(0L)

    /** 按指定金币数量原子兑换；失败时 world 原样返回且零扣减 */
    fun exchangeGold(totalNano: Long, w: WorldState, goldCount: Long): ExchangeResult {
        if (goldCount <= 0L) return ExchangeResult(w, 0L, 0L, ExchangeFail.BAD_COUNT)
        if (goldCount > MAX_SAFE_AMOUNT / NANO_PER_GOLD) return ExchangeResult(w, 0L, 0L, ExchangeFail.OVERFLOW)
        val costNano = goldCount * NANO_PER_GOLD
        if (balance(totalNano, w) < costNano) return ExchangeResult(w, 0L, 0L, ExchangeFail.NO_MONEY)
        if (w.convertedNano > MAX_SAFE_AMOUNT - costNano) return ExchangeResult(w, 0L, 0L, ExchangeFail.OVERFLOW)
        if (w.gold > MAX_SAFE_AMOUNT - goldCount) return ExchangeResult(w, 0L, 0L, ExchangeFail.OVERFLOW)
        return ExchangeResult(
            world = w.copy(convertedNano = w.convertedNano + costNano, gold = w.gold + goldCount),
            goldGained = goldCount,
            costNano = costNano,
            fail = null
        )
    }

    /** 全部兑换：向下取整，不足 50 的余数保留在可用余额中 */
    fun exchangeAllGold(totalNano: Long, w: WorldState): ExchangeResult {
        val maxGold = exchangeableGold(totalNano, w)
        if (maxGold <= 0L) return ExchangeResult(w, 0L, 0L, ExchangeFail.NO_MONEY)
        val cappedGold = minOf(maxGold, (MAX_SAFE_AMOUNT - w.gold).coerceAtLeast(0L))
        if (cappedGold <= 0L) return ExchangeResult(w, 0L, 0L, ExchangeFail.OVERFLOW)
        return exchangeGold(totalNano, w, cappedGold)
    }

    // ---------- 独立金币支付与金币商城统一接口（供卡 3 功能道具接入） ----------

    fun payGold(w: WorldState, costGold: Long): WorldState? {
        if (costGold < 0L) return null
        if (w.gold < costGold) return null
        return w.copy(gold = w.gold - costGold)
    }

    data class GoldWare(val itemId: String, val priceGold: Long, val perPurchaseCap: Int = 99)

    /** 金币商城货架（卡 3：20 种功能道具，建议初始金币价格，单位为整数金币） */
    val GOLD_SHOP: List<GoldWare> = listOf(
        GoldWare(Items.GUILD_RETURN, 2_500_000L),
        GoldWare(Items.WARP_CHIP, 5_000_000L),
        GoldWare(Items.TEMP_BEACON, 10_000_000L),
        GoldWare(Items.BEACON_RETURN, 5_000_000L),
        GoldWare(Items.ROUTE_INDEX, 2_500_000L),
        GoldWare(Items.AREA_SURVEY, 10_000_000L),
        GoldWare(Items.WILD_DETECTOR, 3_000_000L),
        GoldWare(Items.SIGNAL_ISOLATOR, 5_000_000L),
        GoldWare(Items.LURE_SIGNAL, 8_000_000L),
        GoldWare(Items.FIELD_MEDKIT, 6_000_000L),
        GoldWare(Items.CAMP_PERMIT, 4_000_000L),
        GoldWare(Items.SQUAD_USB, 20_000_000L, perPurchaseCap = 3),
        GoldWare(Items.MEMORY_CHIP, 12_000_000L),
        GoldWare(Items.COMPANY_PASS, 15_000_000L),
        GoldWare(Items.KEYNOTE_TICKET, 12_000_000L),
        GoldWare(Items.BATTLE_REVIEW, 3_000_000L),
        GoldWare(Items.CLUE_CARD, 4_000_000L),
        GoldWare(Items.PORTAL_CORE, 30_000_000L),
        GoldWare(Items.SIM_LICENSE, 10_000_000L),
        GoldWare(Items.WAREHOUSE_EXT, 25_000_000L)
    )
    fun goldWare(itemId: String, catalog: List<GoldWare> = GOLD_SHOP): GoldWare? =
        catalog.firstOrNull { it.itemId == itemId }

    data class GoldBuy(val world: WorldState, val bought: Int, val costGold: Long, val fail: BuyFail?)

    /** 使用金币购买功能道具；背包装不下的部分不买、不扣金币 */
    fun buyWithGold(
        itemId: String,
        n: Int,
        w: WorldState,
        catalog: List<GoldWare> = GOLD_SHOP
    ): GoldBuy {
        val ware = goldWare(itemId, catalog) ?: return GoldBuy(w, 0, 0L, BuyFail.NOT_SOLD)
        if (n <= 0 || n > ware.perPurchaseCap) return GoldBuy(w, 0, 0L, BuyFail.BAD_COUNT)
        val def = Items.def(itemId) ?: return GoldBuy(w, 0, 0L, BuyFail.NOT_SOLD)
        val room = (w.effectiveStackCap(itemId) - w.bag.count(itemId)).coerceAtLeast(0)
        val k = minOf(n, room)
        if (k == 0) return GoldBuy(w, 0, 0L, BuyFail.BAG_FULL)
        if (ware.priceGold > MAX_SAFE_AMOUNT / k) return GoldBuy(w, 0, 0L, BuyFail.NO_MONEY)
        val cost = ware.priceGold * k
        val paid = payGold(w, cost) ?: return GoldBuy(w, 0, 0L, BuyFail.NO_MONEY)
        val extraCap = (w.effectiveStackCap(itemId) - def.stackCap).coerceAtLeast(0)
        return GoldBuy(paid.withBag(paid.bag.add(itemId, k, extraCap).first), k, cost, null)
    }

    // ---------- AI 老板门票 ----------

    /** 已经打败过的老板，再刷一次的门票 = 身价 × 20%（还掉道具）。没打败前每次挑战都是全价。 */
    const val REPLAY_TICKET_PCT = 20
    /** 输了要不要退一部分门票：0 = 不退（老板说门票就是门票） */
    const val LOSS_REFUND_PCT = 0

    /** @param beaten 打败过（主线以 questIdx 为准，调用方算好传进来） */
    fun ticketNano(nodeId: String, w: WorldState, beaten: Boolean = nodeId in w.beaten): Long {
        val b = AiBosses.of(nodeId) ?: return 0L
        return when {
            beaten -> b.thresholdNano * REPLAY_TICKET_PCT / 100
            nodeId in w.passes -> 0L
            else -> b.thresholdNano
        }
    }

    /** 买票进场：扣门票。主线剧情没到、余额不够 → null。 */
    fun enterBoss(nodeId: String, questIdx: Int, totalNano: Long, w: WorldState): WorldState? {
        val c = AiBosses.check(nodeId, questIdx, totalNano, w) ?: return null
        if (!c.canChallenge) return null
        return pay(totalNano, w, c.ticketNano)?.let { it.copy(passes = it.passes - nodeId) }
    }

    // ---------- 旧美元商店（已移除战斗道具，避免与掉落/金币商城重复售卖） ----------

    data class Ware(val itemId: String, val priceUsd: Long, val perPurchaseCap: Int = 99) {
        val priceNano get() = priceUsd * Market.USD
    }

    /** 战斗道具改为战斗掉落（卡 2），功能道具迁入金币商城（卡 3），旧美元商店不再售卖战斗道具。 */
    val SHOP: List<Ware> = emptyList()
    private val shopById by lazy { SHOP.associateBy { it.itemId } }
    fun ware(itemId: String) = shopById[itemId]

    enum class BuyFail { NOT_SOLD, BAD_COUNT, NO_MONEY, BAG_FULL }
    data class Buy(val world: WorldState, val bought: Int, val costNano: Long, val fail: BuyFail?)

    /** 买 n 个：背包装不下的部分不买、不扣钱 */
    fun buy(itemId: String, n: Int, totalNano: Long, w: WorldState): Buy {
        val ware = ware(itemId) ?: return Buy(w, 0, 0, BuyFail.NOT_SOLD)
        if (n <= 0 || n > ware.perPurchaseCap) return Buy(w, 0, 0, BuyFail.BAD_COUNT)
        val room = (Items.def(itemId)!!.stackCap - w.bag.count(itemId)).coerceAtLeast(0)
        val k = minOf(n, room)
        if (k == 0) return Buy(w, 0, 0, BuyFail.BAG_FULL)
        val cost = ware.priceNano * k
        val paid = pay(totalNano, w, cost) ?: return Buy(w, 0, 0, BuyFail.NO_MONEY)
        return Buy(paid.withBag(paid.bag.add(itemId, k).first), k, cost, null)
    }

    // ---------- 每位 AI 娘的数值记录面板 ----------

    data class Panel(
        val id: String,
        /** 个人累计消费（纳美元），只涨不减 */
        val spentNano: Long,
        /** 当前版本档位 0..11（Market.gates 的下标） */
        val version: Int,
        /** 下一版本门槛（美元）；满级为 null */
        val nextGateUsd: Long?,
        /** 离下一版本还差多少（纳美元）；满级 0 */
        val gapNano: Long,
        val record: Record
    )

    fun panel(m: Market, id: String, w: WorldState): Panel {
        val spent = m.spent(id)
        val tier = m.tier(id)
        val next = Market.gates.getOrNull(tier + 1)
        return Panel(id, spent, tier, next, next?.let { (it * Market.USD - spent).coerceAtLeast(0L) } ?: 0L, w.record(id))
    }
}

/** 一位 AI 娘的战斗记录：出战场次、胜、负、累计伤害、打倒对手数 */
data class Record(val battles: Int = 0, val wins: Int = 0, val losses: Int = 0, val damage: Long = 0L, val kos: Int = 0) {
    fun encode() = "$battles.$wins.$losses.$damage.$kos"

    companion object {
        const val CAP = 999_999_999

        fun decode(raw: String): Record? {
            val p = raw.split('.')
            if (p.size != 5) return null
            val n = p.map { it.toLongOrNull() ?: return null }
            if (n.any { it < 0 }) return null
            return Record(n[0].coerceAtMost(CAP.toLong()).toInt(), n[1].coerceAtMost(CAP.toLong()).toInt(),
                n[2].coerceAtMost(CAP.toLong()).toInt(), n[3], n[4].coerceAtMost(CAP.toLong()).toInt())
        }
    }
}

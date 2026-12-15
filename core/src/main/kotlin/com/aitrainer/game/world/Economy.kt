package com.aitrainer.game.world

import com.aitrainer.game.Market

/**
 * 经济系统（2026-12-15，老板原话「两套体系」）：
 * ① 每位 AI 娘自己的累计消费：只有她在场出战、出招时才累计（Market.charge），只涨不减，决定版本 / 形态（Market.tier）。
 * ② 玩家累计消费总金额 = 所有 AI 娘个人消费之和（Market.total）。这是货币：商店、AI 老板门票从这里扣。
 *    扣钱只记在 WorldState.paidNano，不碰任何 AI 娘的个人记录，已解锁的版本永远不掉。
 *    可用余额 = 总金额 − 已花掉的。界面上显示的「玩家总金额」用 balance()。
 * 不另设钱包；野怪、副本只掉道具。打野怪 / 副本要不要也加总金额：老板还没定，先不加。
 * 老存档没有 paid → 0，等于老存档的全部总消费都能花。
 */
object Economy {
    // ---------- 真实量级（老板 12-15：「真实数字」） ----------

    /**
     * 1 游戏美元 = 250 万真实美元。内部仍用 Market 的纳美元 Long（不溢出），所有金额显示时换成真实量级：
     * AI 娘消费、玩家总金额、门票、商店价格、账单上限、版本门槛都用 [realUsd] / [fmtReal] 显示。
     * 例：版本门槛 $10k → $250 亿；账单上限 $1.2M → $3 万亿；马斯克门票 $9163 亿 → 内部 $36.65 万。
     */
    const val SCALE = 2_500_000L
    /** 1 真实美元 = 400 纳游戏美元 */
    const val NANO_PER_REAL_USD = Market.USD / SCALE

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

    /** 可用余额（纳美元） */
    fun balance(totalNano: Long, w: WorldState): Long = (totalNano - w.paidNano).coerceAtLeast(0L)
    fun balance(m: Market, w: WorldState): Long = balance(m.total(), w)

    /** 扣钱；余额不够返回 null（什么都不变） */
    fun pay(totalNano: Long, w: WorldState, amountNano: Long): WorldState? {
        if (amountNano < 0L) return null
        if (balance(totalNano, w) < amountNano) return null
        return w.copy(paidNano = w.paidNano + amountNano)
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

    // ---------- 商店（数据驱动，加货只改这张表） ----------

    data class Ware(val itemId: String, val priceUsd: Long, val perPurchaseCap: Int = 99) {
        val priceNano get() = priceUsd * Market.USD
    }

    /** 价格待老板确认。复活卡定价 ≈ 一张中档公司老板门票的零头，打黄仁勋要带好几张。 */
    val SHOP: List<Ware> = listOf(
        Ware(Items.DRINK, 50),
        Ware(Items.REVIVE, 2_000)
    )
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

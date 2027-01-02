package com.aitrainer.game.world

import com.aitrainer.game.Hud
import com.aitrainer.game.Market
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.utils.Align

/**
 * 背包、商店、AI 娘个人消费面板、买门票确认弹窗与公会金币兑换（T35 / T37 / 金币分账）。
 */
enum class BagShopMode { BAG, SHOP, PANEL, TICKET, GUILD }

data class TicketConfirmSpec(
    val nodeId: String,
    val onConfirm: (WorldState) -> Unit
)

data class PanelViewData(
    val id: String,
    val spentText: String,
    val version: Int,
    val nextGateText: String?,
    val gapText: String,
    val progress: Float,
    val record: Record,
    val balanceText: String
)

data class ShopRowData(
    val ware: Economy.Ware,
    val owned: Int,
    val stackCap: Int,
    val priceText: String,
    val canBuyOne: Boolean,
    val canBuyFive: Boolean
)

data class TicketPreviewData(
    val nodeId: String,
    val boss: AiBosses.AiBoss,
    val check: AiBosses.Check,
    val ticketText: String,
    val balanceText: String,
    val afterBalanceText: String,
    val isFreePass: Boolean,
    val isReplay: Boolean
)

data class GuildPreviewData(
    val totalNano: Long,
    val totalText: String,
    val balanceNano: Long,
    val balanceText: String,
    val gold: Long,
    val goldText: String,
    val maxGold: Long,
    val maxGoldText: String,
    val selectedGold: Long,
    val selectedGoldText: String,
    val costNano: Long,
    val costText: String,
    val afterBalanceText: String,
    val afterGoldText: String,
    val remainderText: String,
    val canExchange: Boolean
)

/** 纯计算与格式化逻辑（全量单测覆盖）。 */
object BagShopLogic {
    fun formatMoney(nano: Long, lang: String): String =
        if (lang == "en") Economy.fmtReal(nano) else Economy.fmtRealZh(nano)

    fun formatUsd(usd: Long, lang: String): String =
        if (lang == "en") Economy.fmtUsd(usd) else Economy.fmtUsdZh(usd)

    fun formatGold(gold: Long, lang: String): String =
        if (lang == "en") Economy.fmtGold(gold) else Economy.fmtGoldZh(gold)

    fun balanceText(market: Market, world: WorldState, lang: String): String =
        formatMoney(Economy.balance(market, world), lang)

    fun goldText(world: WorldState, lang: String): String =
        formatGold(world.gold, lang)

    fun guildPreview(totalNano: Long, world: WorldState, selectedGold: Long, lang: String): GuildPreviewData {
        val bal = Economy.balance(totalNano, world)
        val maxG = Economy.exchangeableGold(totalNano, world)
        val qty = selectedGold.coerceAtLeast(1L)
        val canEx = maxG >= qty &&
            qty <= Economy.MAX_SAFE_AMOUNT / Economy.NANO_PER_GOLD &&
            world.gold <= Economy.MAX_SAFE_AMOUNT - qty
        val costNano = if (qty <= Economy.MAX_SAFE_AMOUNT / Economy.NANO_PER_GOLD) qty * Economy.NANO_PER_GOLD else Economy.MAX_SAFE_AMOUNT
        val afterBal = if (canEx) (bal - costNano).coerceAtLeast(0L) else bal
        val afterGold = if (canEx) world.gold + qty else world.gold
        val remNano = bal % Economy.NANO_PER_GOLD
        return GuildPreviewData(
            totalNano = totalNano,
            totalText = formatMoney(totalNano, lang),
            balanceNano = bal,
            balanceText = formatMoney(bal, lang),
            gold = world.gold,
            goldText = formatGold(world.gold, lang),
            maxGold = maxG,
            maxGoldText = formatGold(maxG, lang),
            selectedGold = qty,
            selectedGoldText = formatGold(qty, lang),
            costNano = costNano,
            costText = formatMoney(costNano, lang),
            afterBalanceText = formatMoney(afterBal, lang),
            afterGoldText = formatGold(afterGold, lang),
            remainderText = formatMoney(remNano, lang),
            canExchange = canEx
        )
    }

    fun panelSummary(market: Market, id: String, world: WorldState, lang: String): PanelViewData {
        val p = Economy.panel(market, id, world)
        val prevGateNano = Market.gates.getOrNull(p.version)?.times(Market.USD) ?: 0L
        val nextGateNano = p.nextGateUsd?.times(Market.USD)
        val progress = if (nextGateNano == null) {
            1f
        } else {
            val span = (nextGateNano - prevGateNano).coerceAtLeast(1L)
            ((p.spentNano - prevGateNano).toFloat() / span.toFloat()).coerceIn(0f, 1f)
        }
        return PanelViewData(
            id = id,
            spentText = formatMoney(p.spentNano, lang),
            version = p.version,
            nextGateText = nextGateNano?.let { formatMoney(it, lang) },
            gapText = formatMoney(p.gapNano, lang),
            progress = progress,
            record = p.record,
            balanceText = balanceText(market, world, lang)
        )
    }

    fun shopRows(market: Market, world: WorldState, lang: String): List<ShopRowData> {
        val bal = Economy.balance(market, world)
        return Economy.SHOP.map { ware ->
            val def = Items.def(ware.itemId)
            val cap = def?.stackCap ?: 99
            val owned = world.bag.count(ware.itemId)
            val room = (cap - owned).coerceAtLeast(0)
            ShopRowData(
                ware = ware,
                owned = owned,
                stackCap = cap,
                priceText = formatMoney(ware.priceNano, lang),
                canBuyOne = room >= 1 && bal >= ware.priceNano,
                canBuyFive = room >= 1 && bal >= ware.priceNano * minOf(5, room)
            )
        }
    }

    fun ticketPreview(
        nodeId: String,
        questIdx: Int,
        totalNano: Long,
        world: WorldState,
        lang: String
    ): TicketPreviewData? {
        val boss = AiBosses.of(nodeId) ?: return null
        val check = AiBosses.check(nodeId, questIdx, totalNano, world) ?: return null
        val bal = Economy.balance(totalNano, world)
        val after = (bal - check.ticketNano).coerceAtLeast(0L)
        val isReplay = check.status == AiBosses.Status.BEATEN
        val isFreePass = !isReplay && check.ticketNano == 0L && nodeId in world.passes
        return TicketPreviewData(
            nodeId = nodeId,
            boss = boss,
            check = check,
            ticketText = formatMoney(check.ticketNano, lang),
            balanceText = formatMoney(bal, lang),
            afterBalanceText = formatMoney(after, lang),
            isFreePass = isFreePass,
            isReplay = isReplay
        )
    }
}

/**
 * 公会兑换单次确认守卫：
 * - 打开界面或显式选择数量（+1 / +10 / +100 / 全部）后 armed = true；
 * - 确认成功立即消费本次确认意图（armed = false），余额足够时快速双击也不会重复扣款；
 * - 玩家显式再次选择数量后恢复 armed = true，可继续发起下一笔合法兑换；
 * - 兑换失败时保留 armed，便于调整或重试。
 */
class GuildConfirmGuard(initialQty: Long = 1L, initialArmed: Boolean = true) {
    var qty: Long = initialQty.coerceAtLeast(1L)
        private set
    var armed: Boolean = initialArmed
        private set

    fun reset(defaultQty: Long = 1L) {
        qty = defaultQty.coerceAtLeast(1L)
        armed = true
    }

    fun select(nextQty: Long) {
        qty = nextQty.coerceAtLeast(1L)
        armed = true
    }

    fun confirm(totalNano: Long, world: WorldState): Economy.ExchangeResult? {
        if (!armed) return null
        val res = Economy.exchangeGold(totalNano, world, qty)
        if (res.fail == null) {
            armed = false
        }
        return res
    }
}

/** 渲染与按钮生成（供 AiTrainerGame 挂载）。 */
object BagShopOverlay {
    data class Action(val rect: Rectangle, val label: String, val style: Int = 1, val onClick: () -> Unit)

    // ==================== T35 背包界面 ====================

    fun bagButtons(
        onOpenShop: () -> Unit,
        onClose: () -> Unit,
        t: (String, Array<out Any>) -> String
    ): List<Action> = listOf(
        Action(Rectangle(16f, 22f, 114f, 34f), t("shop.title", emptyArray()), 2, onOpenShop),
        Action(Rectangle(140f, 22f, 114f, 34f), t("btn.back", emptyArray()), 0, onClose)
    )

    fun drawBag(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        hud: Hud,
        market: Market,
        world: WorldState,
        lang: String,
        statusMsg: String,
        t: (String, Array<out Any>) -> String,
        goldIcon: Texture? = null
    ) {
        val balText = BagShopLogic.balanceText(market, world, lang)
        val goldText = BagShopLogic.goldText(world, lang)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        hud.pill(10f, 12f, 250f, 456f, hud.deep, 12f)
        hud.pill(16f, 404f, 238f, 56f, hud.panel, 8f)
        Items.DEFS.forEachIndexed { i, _ ->
            val y = 316f - i * 86f
            if (y >= 110f) hud.pill(16f, y, 238f, 78f, hud.raised, 8f)
        }
        hud.pill(16f, 64f, 238f, 42f, hud.panel, 6f)
        shapes.end()

        batch.begin()
        if (goldIcon != null) {
            val old = batch.packedColor
            batch.color = Color.WHITE
            batch.draw(goldIcon, 224f, 422f, 22f, 22f)
            batch.packedColor = old
        }
        hud.label(t("bag.title", emptyArray()), 24f, 450f, 196f, hud.mint, 14f, Align.left)
        hud.label("${t("aiboss.balance", emptyArray())}：$balText · ${t("gold.balance", arrayOf(goldText))}", 24f, 422f, 196f, hud.amber, 10f, Align.left)
        Items.DEFS.forEachIndexed { i, def ->
            val y = 316f - i * 86f
            if (y >= 110f) {
                val cnt = world.bag.count(def.id)
                hud.label(t(def.nameKey, emptyArray()), 24f, y + 66f, 150f, Color.WHITE, 12f, Align.left)
                hud.label("×$cnt / ${def.stackCap}", 176f, y + 66f, 70f, if (cnt > 0) hud.mint else hud.muted, 12f, Align.right)
                hud.paragraph(t(def.descKey, emptyArray()), 24f, y + 48f, 222f, 38f, 10f)
            }
        }
        hud.paragraph(statusMsg.ifBlank { t("bag.hint", emptyArray()) }, 24f, 100f, 222f, 34f, 10f)
        batch.end()
    }

    // ==================== T37 商店界面（旧美元商店已下架战斗道具，引导至公会兑换） ====================

    fun shopButtons(
        market: Market,
        world: WorldState,
        lang: String,
        onBuy: (itemId: String, count: Int) -> Unit,
        onOpenBag: () -> Unit,
        onOpenGuild: () -> Unit,
        onClose: () -> Unit,
        t: (String, Array<out Any>) -> String
    ): List<Action> {
        val out = mutableListOf<Action>()
        val rows = BagShopLogic.shopRows(market, world, lang)
        if (rows.isEmpty()) {
            out += Action(Rectangle(24f, 168f, 222f, 36f), t("shop.toGuild", emptyArray()), 2, onOpenGuild)
        } else {
            rows.forEachIndexed { i, row ->
                val y = 296f - i * 94f
                if (y >= 110f) {
                    out += Action(Rectangle(24f, y + 8f, 104f, 26f), t("shop.buy1", emptyArray()), if (row.canBuyOne) 2 else 0) {
                        onBuy(row.ware.itemId, 1)
                    }
                    out += Action(Rectangle(142f, y + 8f, 104f, 26f), t("shop.buy5", emptyArray()), if (row.canBuyFive) 1 else 0) {
                        onBuy(row.ware.itemId, 5)
                    }
                }
            }
        }
        out += Action(Rectangle(16f, 22f, 114f, 34f), t("bag.title", emptyArray()), 1, onOpenBag)
        out += Action(Rectangle(140f, 22f, 114f, 34f), t("btn.back", emptyArray()), 0, onClose)
        return out
    }

    fun drawShop(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        hud: Hud,
        market: Market,
        world: WorldState,
        lang: String,
        statusMsg: String,
        t: (String, Array<out Any>) -> String,
        goldIcon: Texture? = null
    ) {
        val balText = BagShopLogic.balanceText(market, world, lang)
        val goldText = BagShopLogic.goldText(world, lang)
        val rows = BagShopLogic.shopRows(market, world, lang)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        hud.pill(10f, 12f, 250f, 456f, hud.deep, 12f)
        hud.pill(16f, 398f, 238f, 62f, hud.panel, 8f)
        if (rows.isEmpty()) {
            hud.pill(16f, 214f, 238f, 174f, hud.raised, 8f)
        } else {
            rows.forEachIndexed { i, _ ->
                val y = 296f - i * 94f
                if (y >= 110f) hud.pill(16f, y, 238f, 88f, hud.raised, 8f)
            }
        }
        hud.pill(16f, 64f, 238f, 42f, hud.panel, 6f)
        shapes.end()

        batch.begin()
        if (goldIcon != null) {
            val old = batch.packedColor
            batch.color = Color.WHITE
            batch.draw(goldIcon, 224f, 422f, 22f, 22f)
            batch.packedColor = old
        }
        hud.label(t("shop.title", emptyArray()), 24f, 452f, 196f, hud.amber, 14f, Align.left)
        hud.label("${t("aiboss.balance", emptyArray())}：$balText · ${t("gold.balance", arrayOf(goldText))}", 24f, 430f, 196f, hud.mint, 10f, Align.left)
        hud.label(t("shop.rule", emptyArray()), 24f, 410f, 222f, hud.muted, 9.5f, Align.left)
        if (rows.isEmpty()) {
            hud.paragraph(t("shop.legacyEmpty", emptyArray()), 26f, 370f, 218f, 140f, 10.5f)
        } else {
            rows.forEachIndexed { i, row ->
                val y = 296f - i * 94f
                if (y >= 110f) {
                    val def = Items.def(row.ware.itemId)
                    val title = def?.let { t(it.nameKey, emptyArray()) } ?: row.ware.itemId
                    val desc = def?.let { t(it.descKey, emptyArray()) } ?: ""
                    hud.label(title, 24f, y + 76f, 126f, Color.WHITE, 12f, Align.left)
                    hud.label("${row.priceText} · ${row.owned}/${row.stackCap}", 148f, y + 76f, 98f, hud.amber, 10.5f, Align.right)
                    hud.paragraph(desc, 24f, y + 60f, 222f, 24f, 9.5f)
                }
            }
        }
        hud.paragraph(statusMsg.ifBlank { t("shop.hint", emptyArray()) }, 24f, 100f, 222f, 34f, 10f)
        batch.end()
    }

    // ==================== 公会兑换界面（50 累计显示金额 = 1 金币） ====================

    fun guildButtons(
        preview: GuildPreviewData,
        onSelectQty: (Long) -> Unit,
        onConfirm: () -> Unit,
        onCancel: () -> Unit,
        t: (String, Array<out Any>) -> String,
        confirmArmed: Boolean = true
    ): List<Action> = listOf(
        Action(Rectangle(20f, 162f, 54f, 28f), "+1", if (preview.selectedGold == 1L) 2 else 1) { onSelectQty(1L) },
        Action(Rectangle(79f, 162f, 54f, 28f), "+10", if (preview.selectedGold == 10L) 2 else 1) { onSelectQty(10L) },
        Action(Rectangle(138f, 162f, 54f, 28f), "+100", if (preview.selectedGold == 100L) 2 else 1) { onSelectQty(100L) },
        Action(
            Rectangle(197f, 162f, 53f, 28f),
            t("guild.all", emptyArray()),
            if (preview.maxGold <= 0L) 0 else if (preview.selectedGold == preview.maxGold) 2 else 1
        ) {
            if (preview.maxGold > 0L) onSelectQty(preview.maxGold)
        },
        Action(
            Rectangle(20f, 118f, 230f, 34f),
            if (preview.canExchange) t("guild.confirm", arrayOf(preview.selectedGoldText)) else t("guild.noMoney", emptyArray()),
            if (preview.canExchange && confirmArmed) 2 else 0,
            onConfirm
        ),
        Action(Rectangle(20f, 22f, 230f, 34f), t("btn.back", emptyArray()), 0, onCancel)
    )

    fun drawGuild(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        hud: Hud,
        preview: GuildPreviewData,
        statusMsg: String,
        t: (String, Array<out Any>) -> String,
        goldIcon: Texture? = null
    ) {
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        hud.pill(10f, 12f, 250f, 456f, hud.deep, 12f)
        hud.pill(16f, 404f, 238f, 56f, hud.panel, 8f)
        hud.pill(16f, 200f, 238f, 196f, hud.raised, 8f)
        hud.pill(16f, 64f, 238f, 46f, hud.panel, 6f)
        if (goldIcon == null) {
            // 金币视觉徽记兜底（贴图缺失时使用清晰矢量金章）
            shapes.color = hud.amber
            shapes.circle(232f, 432f, 11f, 24)
            shapes.color = hud.deep
            shapes.circle(232f, 432f, 7.5f, 24)
            shapes.color = hud.amber
            shapes.circle(232f, 432f, 4f, 16)
        }
        shapes.end()

        batch.begin()
        if (goldIcon != null) {
            val old = batch.packedColor
            batch.color = Color.WHITE
            batch.draw(goldIcon, 220f, 420f, 24f, 24f)
            batch.packedColor = old
        }
        hud.label(t("guild.title", emptyArray()), 24f, 450f, 196f, hud.amber, 14f, Align.left)
        hud.label(t("guild.rate", emptyArray()), 24f, 422f, 196f, hud.mint, 10f, Align.left)

        hud.label(t("guild.totalUsd", arrayOf(preview.totalText)), 24f, 382f, 222f, hud.muted, 10f, Align.left)
        hud.label(t("guild.availUsd", arrayOf(preview.balanceText)), 24f, 362f, 222f, Color.WHITE, 10.8f, Align.left)
        hud.label(t("guild.goldWallet", arrayOf(preview.goldText)), 24f, 342f, 222f, hud.amber, 11f, Align.left)
        hud.label(t("guild.maxCan", arrayOf(preview.maxGoldText)), 24f, 322f, 222f, hud.mint, 10f, Align.left)
        hud.label(t("guild.previewCost", arrayOf(preview.costText, preview.selectedGoldText)), 24f, 298f, 222f, hud.amber, 10.2f, Align.left)
        hud.label(t("guild.afterUsd", arrayOf(preview.afterBalanceText)), 24f, 278f, 222f, Color.WHITE, 9.8f, Align.left)
        hud.label(t("guild.afterGold", arrayOf(preview.afterGoldText)), 24f, 258f, 222f, hud.mint, 9.8f, Align.left)
        hud.paragraph(t("guild.ticketWarn", arrayOf(preview.remainderText)), 24f, 236f, 222f, 32f, 9f)

        hud.paragraph(statusMsg.ifBlank { t("guild.hint", emptyArray()) }, 24f, 104f, 222f, 38f, 9.8f)
        batch.end()
    }

    // ==================== T37 AI 娘个人消费与战绩面板 ====================

    fun panelButtons(
        canCycle: Boolean,
        onPrev: () -> Unit,
        onNext: () -> Unit,
        onClose: () -> Unit,
        t: (String, Array<out Any>) -> String
    ): List<Action> {
        val out = mutableListOf<Action>()
        if (canCycle) {
            out += Action(Rectangle(16f, 64f, 114f, 32f), "◀ " + t("panel.prev", emptyArray()), 0, onPrev)
            out += Action(Rectangle(140f, 64f, 114f, 32f), t("panel.next", emptyArray()) + " ▶", 0, onNext)
        }
        out += Action(Rectangle(16f, 22f, 238f, 34f), t("btn.back", emptyArray()), 2, onClose)
        return out
    }

    fun drawPanel(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        hud: Hud,
        market: Market,
        world: WorldState,
        aiId: String,
        aiName: String,
        lang: String,
        t: (String, Array<out Any>) -> String
    ) {
        val data = BagShopLogic.panelSummary(market, aiId, world, lang)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        hud.pill(10f, 12f, 250f, 456f, hud.deep, 12f)
        hud.pill(16f, 404f, 238f, 56f, hud.panel, 8f)
        hud.pill(16f, 274f, 238f, 122f, hud.raised, 8f)
        hud.bar(26f, 312f, 218f, data.progress, data.progress, hud.mint)
        hud.pill(16f, 152f, 238f, 114f, hud.raised, 8f)
        hud.pill(16f, 104f, 238f, 40f, hud.panel, 6f)
        shapes.end()

        batch.begin()
        hud.label(t("panel.title", arrayOf(aiName)), 24f, 448f, 222f, hud.mint, 14f, Align.left)
        hud.label(t("panel.tier", arrayOf(data.version)), 24f, 422f, 222f, hud.amber, 11.5f, Align.left)

        hud.label(t("panel.spent", arrayOf(data.spentText)), 24f, 382f, 222f, Color.WHITE, 11.5f, Align.left)
        val nextLine = if (data.nextGateText != null) {
            t("panel.nextGate", arrayOf(data.nextGateText, data.gapText))
        } else {
            t("panel.maxTier", emptyArray())
        }
        hud.label(nextLine, 24f, 356f, 222f, hud.amber, 10.5f, Align.left)
        hud.label(t("panel.personalNote", emptyArray()), 24f, 294f, 222f, hud.muted, 9.5f, Align.left)

        hud.label(t("panel.recordTitle", emptyArray()), 24f, 252f, 222f, hud.mint, 11.5f, Align.left)
        val r = data.record
        hud.label(t("panel.battles", arrayOf(r.battles, r.wins, r.losses)), 24f, 226f, 222f, Color.WHITE, 10.5f, Align.left)
        hud.label(t("panel.damage", arrayOf(r.damage, r.kos)), 24f, 200f, 222f, Color.WHITE, 10.5f, Align.left)
        hud.label(t("panel.fieldNote", emptyArray()), 24f, 172f, 222f, hud.muted, 9.5f, Align.left)

        hud.label("${t("aiboss.balance", emptyArray())}：${data.balanceText}", 24f, 126f, 222f, hud.amber, 11f, Align.left)
        batch.end()
    }

    // ==================== T37 买门票确认弹窗 ====================

    fun ticketConfirmButtons(
        preview: TicketPreviewData,
        onConfirm: () -> Unit,
        onCancel: () -> Unit,
        t: (String, Array<out Any>) -> String
    ): List<Action> = listOf(
        Action(
            Rectangle(24f, 124f, 222f, 36f),
            t(if (preview.check.canChallenge) "ticket.confirm" else "ticket.noMoney", emptyArray()),
            if (preview.check.canChallenge) 2 else 0,
            onConfirm
        ),
        Action(Rectangle(24f, 80f, 222f, 34f), t("ticket.cancel", emptyArray()), 0, onCancel)
    )

    fun drawTicketConfirm(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        hud: Hud,
        preview: TicketPreviewData,
        t: (String, Array<out Any>) -> String
    ) {
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        hud.pill(14f, 68f, 242f, 344f, hud.deep, 12f)
        hud.pill(22f, 170f, 226f, 232f, hud.panel, 8f)
        shapes.end()

        batch.begin()
        hud.label(t("ticket.title", emptyArray()), 30f, 388f, 210f, hud.amber, 14f, Align.left)
        val bossName = t("aiboss.${preview.boss.nodeId}", emptyArray())
        hud.label("$bossName · ${preview.boss.company}", 30f, 360f, 210f, Color.WHITE, 11.5f, Align.left)
        val kindKey = when {
            preview.isFreePass -> "ticket.kindPass"
            preview.isReplay -> "ticket.kindReplay"
            else -> "ticket.kindFull"
        }
        hud.label(t(kindKey, emptyArray()), 30f, 336f, 210f, hud.mint, 10.5f, Align.left)
        hud.label(t("ticket.cost", arrayOf(preview.ticketText)), 30f, 304f, 210f, hud.amber, 12f, Align.left)
        hud.label(t("ticket.balance", arrayOf(preview.balanceText)), 30f, 276f, 210f, Color.WHITE, 11f, Align.left)
        hud.label(t("ticket.after", arrayOf(preview.afterBalanceText)), 30f, 250f, 210f, hud.mint, 11f, Align.left)
        hud.paragraph(t("ticket.noRefund", emptyArray()), 30f, 224f, 210f, 44f, 9.5f)
        batch.end()
    }
}

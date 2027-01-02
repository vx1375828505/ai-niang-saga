package com.aitrainer.game.world

import com.aitrainer.game.Hud
import com.aitrainer.game.Market
import com.badlogic.gdx.Gdx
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

data class GoldShopRowData(
    val ware: Economy.GoldWare,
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

    fun goldShopRows(world: WorldState, lang: String): List<GoldShopRowData> =
        Economy.GOLD_SHOP.map { ware ->
            val cap = world.effectiveStackCap(ware.itemId)
            val owned = world.bag.count(ware.itemId)
            val room = (cap - owned).coerceAtLeast(0)
            val buyFiveQty = minOf(5, room, ware.perPurchaseCap)
            val canOne = room >= 1 && ware.perPurchaseCap >= 1 && world.gold >= ware.priceGold
            val canFive = buyFiveQty >= 1 &&
                ware.priceGold <= Economy.MAX_SAFE_AMOUNT / buyFiveQty &&
                world.gold >= ware.priceGold * buyFiveQty
            GoldShopRowData(
                ware = ware,
                owned = owned,
                stackCap = cap,
                priceText = formatGold(ware.priceGold, lang),
                canBuyOne = canOne,
                canBuyFive = canFive
            )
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

/** 渲染与按钮生成（供 AiTrainerGame 挂载）。 */
object BagShopOverlay {
    data class Action(val rect: Rectangle, val label: String, val style: Int = 1, val onClick: () -> Unit)

    // ==================== T35 / 卡 3 分页背包界面（支持战斗外使用 20 种功能道具） ====================

    const val PAGE_SIZE = 3

    private val itemIconTextures = mutableMapOf<String, Texture?>()

    internal fun iconAssetOf(itemId: String): String? =
        if (itemId in Items.UTILITY_IDS) "art/world/ui/items/$itemId.png" else null

    private fun itemTexture(itemId: String): Texture? {
        val path = iconAssetOf(itemId) ?: return null
        return itemIconTextures.getOrPut(path) {
            runCatching {
                val file = Gdx.files?.internal(path) ?: return@runCatching null
                if (!file.exists()) return@runCatching null
                Texture(file).apply {
                    setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
                }
            }.getOrNull()
        }
    }

    fun disposeIcons() {
        itemIconTextures.values.filterNotNull().forEach {
            runCatching { it.dispose() }
        }
        itemIconTextures.clear()
    }

    fun bagButtons(
        onOpenShop: () -> Unit,
        onClose: () -> Unit,
        t: (String, Array<out Any>) -> String,
        world: WorldState = WorldState(),
        page: Int = 0,
        onPage: (Int) -> Unit = {},
        onUseItem: (String) -> Unit = {}
    ): List<Action> {
        val out = mutableListOf<Action>()
        val pages = maxOf(1, (Items.DEFS.size + PAGE_SIZE - 1) / PAGE_SIZE)
        val safePage = page.coerceIn(0, pages - 1)
        val slice = Items.DEFS.drop(safePage * PAGE_SIZE).take(PAGE_SIZE)
        slice.forEachIndexed { i, def ->
            val y = 316f - i * 86f
            if (def.kind != Items.Kind.BATTLE) {
                val owned = world.bag.count(def.id)
                out += Action(
                    Rectangle(184f, y + 8f, 62f, 24f),
                    "使用",
                    if (owned > 0) 2 else 0
                ) { onUseItem(def.id) }
            }
        }
        if (pages > 1) {
            out += Action(Rectangle(16f, 62f, 74f, 24f), "◀", if (safePage > 0) 1 else 0) {
                onPage((safePage - 1).coerceAtLeast(0))
            }
            out += Action(Rectangle(180f, 62f, 74f, 24f), "▶", if (safePage < pages - 1) 1 else 0) {
                onPage((safePage + 1).coerceAtMost(pages - 1))
            }
        }
        out += Action(Rectangle(16f, 22f, 114f, 34f), t("shop.title", emptyArray()), 2, onOpenShop)
        out += Action(Rectangle(140f, 22f, 114f, 34f), t("btn.back", emptyArray()), 0, onClose)
        return out
    }

    fun drawBag(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        hud: Hud,
        market: Market,
        world: WorldState,
        lang: String,
        statusMsg: String,
        t: (String, Array<out Any>) -> String,
        page: Int = 0
    ) {
        val balText = BagShopLogic.balanceText(market, world, lang)
        val goldText = BagShopLogic.goldText(world, lang)
        val pages = maxOf(1, (Items.DEFS.size + PAGE_SIZE - 1) / PAGE_SIZE)
        val safePage = page.coerceIn(0, pages - 1)
        val slice = Items.DEFS.drop(safePage * PAGE_SIZE).take(PAGE_SIZE)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        hud.pill(10f, 12f, 250f, 456f, hud.deep, 12f)
        hud.pill(16f, 404f, 238f, 56f, hud.panel, 8f)
        slice.forEachIndexed { i, def ->
            val y = 316f - i * 86f
            hud.pill(16f, y, 238f, 78f, hud.raised, 8f)
            if (iconAssetOf(def.id) != null) {
                hud.pill(22f, y + 42f, 30f, 30f, hud.panel, 6f)
            }
        }
        hud.pill(16f, 92f, 238f, 42f, hud.panel, 6f)
        shapes.end()

        batch.begin()
        hud.label("${t("bag.title", emptyArray())} (${safePage + 1}/$pages)", 24f, 450f, 222f, hud.mint, 14f, Align.left)
        hud.label("${t("aiboss.balance", emptyArray())}：$balText · ${t("gold.balance", arrayOf(goldText))}", 24f, 422f, 222f, hud.amber, 10f, Align.left)
        slice.forEachIndexed { i, def ->
            val y = 316f - i * 86f
            val cnt = world.bag.count(def.id)
            val cap = world.effectiveStackCap(def.id)
            val hasIcon = iconAssetOf(def.id) != null
            if (hasIcon) {
                val tex = itemTexture(def.id)
                if (tex != null) {
                    batch.color = Color.WHITE
                    batch.draw(tex, 23f, y + 43f, 28f, 28f)
                } else {
                    hud.label("◆", 22f, y + 63f, 30f, hud.muted, 11f, Align.center)
                }
            }
            val textX = if (hasIcon) 56f else 24f
            val titleW = if (hasIcon) 118f else 150f
            val descW = if (hasIcon) {
                if (def.kind != Items.Kind.BATTLE) 120f else 190f
            } else {
                if (def.kind != Items.Kind.BATTLE) 152f else 222f
            }
            hud.label(t(def.nameKey, emptyArray()), textX, y + 66f, titleW, Color.WHITE, 12f, Align.left)
            hud.label("×$cnt / $cap", 176f, y + 66f, 70f, if (cnt > 0) hud.mint else hud.muted, 12f, Align.right)
            hud.paragraph(t(def.descKey, emptyArray()), textX, y + 48f, descW, 38f, 9.5f)
        }
        hud.paragraph(statusMsg.ifBlank { t("bag.hint", emptyArray()) }, 24f, 128f, 222f, 34f, 9.5f)
        batch.end()
    }

    // ==================== 金币商城界面（20 种功能道具，独立金币结算） ====================

    fun shopButtons(
        market: Market,
        world: WorldState,
        lang: String,
        onBuy: (itemId: String, count: Int) -> Unit,
        onOpenBag: () -> Unit,
        onOpenGuild: () -> Unit,
        onClose: () -> Unit,
        t: (String, Array<out Any>) -> String,
        page: Int = 0,
        onPage: (Int) -> Unit = {},
        onBuyGold: (itemId: String, count: Int) -> Unit = onBuy
    ): List<Action> {
        val out = mutableListOf<Action>()
        val rows = BagShopLogic.goldShopRows(world, lang)
        val pages = maxOf(1, (rows.size + PAGE_SIZE - 1) / PAGE_SIZE)
        val safePage = page.coerceIn(0, pages - 1)
        val slice = rows.drop(safePage * PAGE_SIZE).take(PAGE_SIZE)
        if (slice.isEmpty()) {
            out += Action(Rectangle(24f, 168f, 222f, 36f), t("shop.toGuild", emptyArray()), 2, onOpenGuild)
        } else {
            slice.forEachIndexed { i, row ->
                val y = 304f - i * 88f
                out += Action(Rectangle(24f, y + 8f, 104f, 24f), t("shop.buy1", emptyArray()), if (row.canBuyOne) 2 else 0) {
                    onBuyGold(row.ware.itemId, 1)
                }
                out += Action(Rectangle(142f, y + 8f, 104f, 24f), t("shop.buy5", emptyArray()), if (row.canBuyFive) 1 else 0) {
                    onBuyGold(row.ware.itemId, 5)
                }
            }
        }
        if (pages > 1) {
            out += Action(Rectangle(16f, 62f, 64f, 24f), "◀", if (safePage > 0) 1 else 0) {
                onPage((safePage - 1).coerceAtLeast(0))
            }
            out += Action(Rectangle(86f, 62f, 98f, 24f), t("shop.toGuild", emptyArray()), 2, onOpenGuild)
            out += Action(Rectangle(190f, 62f, 64f, 24f), "▶", if (safePage < pages - 1) 1 else 0) {
                onPage((safePage + 1).coerceAtMost(pages - 1))
            }
        } else {
            out += Action(Rectangle(86f, 62f, 98f, 24f), t("shop.toGuild", emptyArray()), 2, onOpenGuild)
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
        page: Int = 0
    ) {
        val balText = BagShopLogic.balanceText(market, world, lang)
        val goldText = BagShopLogic.goldText(world, lang)
        val rows = BagShopLogic.goldShopRows(world, lang)
        val pages = maxOf(1, (rows.size + PAGE_SIZE - 1) / PAGE_SIZE)
        val safePage = page.coerceIn(0, pages - 1)
        val slice = rows.drop(safePage * PAGE_SIZE).take(PAGE_SIZE)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        hud.pill(10f, 12f, 250f, 456f, hud.deep, 12f)
        hud.pill(16f, 398f, 238f, 62f, hud.panel, 8f)
        if (slice.isEmpty()) {
            hud.pill(16f, 214f, 238f, 174f, hud.raised, 8f)
        } else {
            slice.forEachIndexed { i, row ->
                val y = 304f - i * 88f
                hud.pill(16f, y, 238f, 82f, hud.raised, 8f)
                if (iconAssetOf(row.ware.itemId) != null) {
                    hud.pill(22f, y + 44f, 30f, 30f, hud.panel, 6f)
                }
            }
        }
        hud.pill(16f, 92f, 238f, 34f, hud.panel, 6f)
        shapes.end()

        batch.begin()
        hud.label("${t("shop.title", emptyArray())} (${safePage + 1}/$pages)", 24f, 452f, 222f, hud.amber, 14f, Align.left)
        hud.label("${t("gold.balance", arrayOf(goldText))} · ${t("aiboss.balance", emptyArray())}：$balText", 24f, 430f, 222f, hud.mint, 9.5f, Align.left)
        hud.label(t("shop.rule", emptyArray()), 24f, 410f, 222f, hud.muted, 9.2f, Align.left)
        if (slice.isEmpty()) {
            hud.paragraph(t("shop.legacyEmpty", emptyArray()), 26f, 370f, 218f, 140f, 10.5f)
        } else {
            slice.forEachIndexed { i, row ->
                val y = 304f - i * 88f
                val def = Items.def(row.ware.itemId)
                val title = def?.let { t(it.nameKey, emptyArray()) } ?: row.ware.itemId
                val desc = def?.let { t(it.descKey, emptyArray()) } ?: ""
                val hasIcon = iconAssetOf(row.ware.itemId) != null
                if (hasIcon) {
                    val tex = itemTexture(row.ware.itemId)
                    if (tex != null) {
                        batch.color = Color.WHITE
                        batch.draw(tex, 23f, y + 45f, 28f, 28f)
                    } else {
                        hud.label("◆", 22f, y + 65f, 30f, hud.muted, 11f, Align.center)
                    }
                }
                val textX = if (hasIcon) 56f else 24f
                val titleW = if (hasIcon) 92f else 126f
                val descW = if (hasIcon) 190f else 222f
                hud.label(title, textX, y + 72f, titleW, Color.WHITE, 11.5f, Align.left)
                hud.label("${row.priceText} · ${row.owned}/${row.stackCap}", 148f, y + 72f, 98f, hud.amber, 9.8f, Align.right)
                hud.paragraph(desc, textX, y + 56f, descW, 22f, 9.0f)
            }
        }
        hud.paragraph(statusMsg.ifBlank { t("shop.hint", emptyArray()) }, 24f, 122f, 222f, 28f, 9.2f)
        batch.end()
    }

    // ==================== 公会兑换界面（50 累计显示金额 = 1 金币） ====================

    fun guildButtons(
        preview: GuildPreviewData,
        onSelectQty: (Long) -> Unit,
        onConfirm: () -> Unit,
        onCancel: () -> Unit,
        t: (String, Array<out Any>) -> String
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
            if (preview.canExchange) 2 else 0,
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
        t: (String, Array<out Any>) -> String
    ) {
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        hud.pill(10f, 12f, 250f, 456f, hud.deep, 12f)
        hud.pill(16f, 404f, 238f, 56f, hud.panel, 8f)
        hud.pill(16f, 200f, 238f, 196f, hud.raised, 8f)
        hud.pill(16f, 64f, 238f, 46f, hud.panel, 6f)
        // 金币视觉徽记（无生图配额时使用清晰矢量金章）
        shapes.color = hud.amber
        shapes.circle(232f, 432f, 11f, 24)
        shapes.color = hud.deep
        shapes.circle(232f, 432f, 7.5f, 24)
        shapes.color = hud.amber
        shapes.circle(232f, 432f, 4f, 16)
        shapes.end()

        batch.begin()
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

    // ==================== 功能道具目标选择 / 取消子面板 ====================

    const val PICK_PAGE_SIZE = 4

    fun pickerButtons(
        candidates: List<Pair<String, String>>,
        page: Int,
        onPage: (Int) -> Unit,
        onPick: (String) -> Unit,
        onCancel: () -> Unit,
        t: (String, Array<out Any>) -> String
    ): List<Action> {
        val out = mutableListOf<Action>()
        val pages = maxOf(1, (candidates.size + PICK_PAGE_SIZE - 1) / PICK_PAGE_SIZE)
        val safePage = page.coerceIn(0, pages - 1)
        val slice = candidates.drop(safePage * PICK_PAGE_SIZE).take(PICK_PAGE_SIZE)
        slice.forEachIndexed { i, (id, label) ->
            val y = 326f - i * 52f
            out += Action(Rectangle(22f, y, 226f, 42f), label, 1) { onPick(id) }
        }
        if (pages > 1) {
            out += Action(Rectangle(22f, 74f, 72f, 26f), "◀", if (safePage > 0) 1 else 0) {
                onPage((safePage - 1).coerceAtLeast(0))
            }
            out += Action(Rectangle(176f, 74f, 72f, 26f), "▶", if (safePage < pages - 1) 1 else 0) {
                onPage((safePage + 1).coerceAtMost(pages - 1))
            }
        }
        out += Action(Rectangle(22f, 26f, 226f, 36f), t("btn.back", emptyArray()), 0, onCancel)
        return out
    }

    fun drawPicker(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        hud: Hud,
        title: String,
        candidates: List<Pair<String, String>>,
        page: Int,
        statusMsg: String
    ) {
        val pages = maxOf(1, (candidates.size + PICK_PAGE_SIZE - 1) / PICK_PAGE_SIZE)
        val safePage = page.coerceIn(0, pages - 1)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        hud.pill(10f, 12f, 250f, 456f, hud.deep, 12f)
        hud.pill(16f, 398f, 238f, 62f, hud.panel, 8f)
        hud.pill(16f, 108f, 238f, 34f, hud.panel, 6f)
        shapes.end()

        batch.begin()
        hud.label("$title (${safePage + 1}/$pages)", 24f, 448f, 222f, hud.mint, 13f, Align.left)
        hud.label("请选择目标（取消不消耗道具）", 24f, 420f, 222f, hud.amber, 10f, Align.left)
        hud.paragraph(statusMsg.ifBlank { "点击任意目标立即使用，或点下方返回取消。" }, 24f, 136f, 222f, 28f, 9.2f)
        batch.end()
    }
}

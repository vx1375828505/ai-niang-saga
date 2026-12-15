package com.aitrainer.game.world

import com.aitrainer.game.Hud
import com.aitrainer.game.Market
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.utils.Align
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 老板大厅与进门（T33）、26 行排行榜与大厦门面市值（T41）、身价血条与玩家资产（T44）。
 *
 * 拆分为独立模块：
 * - [BossBoardLogic]：无任何 libGDX 渲染上下文依赖的纯逻辑与排字坐标计算，便于单元测试。
 * - [BossBoardOverlay]：270×480 画布上的排行榜、老板大厅、强行开战警示弹窗与战斗身价提示渲染，
 *   最大限度降低对 AiTrainerGame.kt 的改动并避开 T35/T37 区域。
 */
object BossBoardLogic {
    const val BOARD_PAGE_SIZE = 6

    data class RectBox(val x: Float, val y: Float, val w: Float, val h: Float)

    data class BoardSlice(
        val rows: List<AiBosses.Row>,
        val page: Int,
        val pageCount: Int,
        val heldCount: Int,
        val totalCount: Int
    )

    data class RiskAssessment(
        val isWeak: Boolean,
        val hitPct: Int,
        val ultPct: Int,
        val atkMul: Float,
        val bossLv: Int,
        val maxPartyLv: Int
    )

    fun formatUsd(usd: Long, lang: String): String =
        if (lang == "en") Economy.fmtUsd(usd) else Economy.fmtUsdZh(usd)

    fun formatMoney(nano: Long, lang: String): String =
        if (lang == "en") Economy.fmtReal(nano) else Economy.fmtRealZh(nano)

    fun formatTicket(ticketNano: Long, est: Boolean, lang: String, freeLabel: String, estTag: String): String {
        if (ticketNano <= 0L) return freeLabel
        val base = formatMoney(ticketNano, lang)
        return if (est) "$base$estTag" else base
    }

    fun formatTicketUsd(usd: Long, est: Boolean, lang: String, freeLabel: String, estTag: String): String {
        if (usd <= 0L) return freeLabel
        val base = formatUsd(usd, lang)
        return if (est) "$base$estTag" else base
    }

    fun sliceLeaderboard(rows: List<AiBosses.Row>, requestedPage: Int, pageSize: Int = BOARD_PAGE_SIZE): BoardSlice {
        val safeSize = max(1, pageSize)
        val total = rows.size
        val pageCount = max(1, ceil(total.toDouble() / safeSize).toInt())
        val page = requestedPage.coerceIn(0, pageCount - 1)
        val from = page * safeSize
        val to = minOf(total, from + safeSize)
        val slice = if (from < to) rows.subList(from, to) else emptyList()
        return BoardSlice(
            rows = slice,
            page = page,
            pageCount = pageCount,
            heldCount = rows.count { it.playerHolds },
            totalCount = total
        )
    }

    /**
     * T33 战力弱提示评估：
     * - 老板普攻 hitPct >= 95% 或大招 >= 100%（有被秒风险）
     * - 队伍消费加成 <= 1.05 且平均等级落后 >= 2，或最高等级落后 >= 3
     * 注：新手战（thresholdUsd == 0）不弹弱提示，避免打断教学。
     */
    fun assessRisk(nodeId: String, world: WorldState, partyLevels: List<Int>, teamNano: Long): RiskAssessment {
        val boss = AiBosses.of(nodeId) ?: return RiskAssessment(false, 0, 0, 1f, 1, partyLevels.maxOrNull() ?: 1)
        val hitPct = AiBosses.hitPct(nodeId, world)
        val ultPct = AiBosses.tuneFor(nodeId, world)?.ultPct ?: 0
        val atkMul = AiBosses.partyAtkMul(nodeId, teamNano)
        val maxLv = partyLevels.maxOrNull() ?: 1
        val avgLv = if (partyLevels.isEmpty()) 1 else (partyLevels.sum().toFloat() / partyLevels.size).roundToInt()
        val isWeak = boss.thresholdUsd > 0L && (
            hitPct >= 95 ||
                ultPct >= 100 ||
                (atkMul <= 1.05f && boss.level - avgLv >= 2) ||
                (boss.level - maxLv >= 3)
            )
        return RiskAssessment(isWeak, hitPct, ultPct, atkMul, boss.level, maxLv)
    }

    /**
     * T41 GPT 招牌排字安全区（依据世界美术图册说明）：
     * - `art/world/building/<id>/sign.png`（768×136）：深色框在 x=182..585、y=54..87（顶起算）
     * - `art/world/ui/valuation.png`（640×124）：通用居中深色框
     */
    fun signSafeBox(x: Float, y: Float, w: Float, h: Float, hasBuildingSign: Boolean): RectBox {
        return if (hasBuildingSign) {
            val sx = x + w * (182f / 768f)
            val sw = w * ((585f - 182f) / 768f)
            val sy = y + h * ((136f - 87f) / 136f)
            val sh = h * ((87f - 54f) / 136f)
            RectBox(sx, sy, sw, sh)
        } else {
            RectBox(x + w * 0.08f, y + h * 0.22f, w * 0.84f, h * 0.56f)
        }
    }

    fun battleMoneyBarText(nodeId: String, hp: Int, hpMax: Int, awakened: Boolean, lang: String, t: (String, Array<out Any>) -> String): String {
        val barUsd = AiBosses.moneyBar(nodeId, hp, hpMax, awakened)
        val money = formatUsd(barUsd, lang)
        return t(if (awakened) "aiboss.worthAwakened" else "aiboss.worthBar", arrayOf(money))
    }
}

object BossBoardOverlay {
    data class Action(
        val rect: Rectangle,
        val label: String,
        val style: Int,
        val onClick: () -> Unit
    )

    private val cardRowColors = Color()

    fun drawSignage(
        batch: SpriteBatch,
        hud: Hud,
        nodeId: String,
        company: String,
        capUsd: Long,
        lang: String,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        tex: (String) -> Texture?,
        t: (String, Array<out Any>) -> String
    ) {
        val signTex = tex("building/$nodeId/sign")
        val plaqueTex = signTex ?: tex("ui/valuation")
        val hasSign = signTex != null
        val box = BossBoardLogic.signSafeBox(x, y, w, h, hasSign)
        if (plaqueTex != null) {
            batch.color = Color.WHITE
            batch.draw(plaqueTex, x, y, w, h)
        }
        val capStr = BossBoardLogic.formatUsd(capUsd, lang)
        val text = "$company · ${t("aiboss.capShort", arrayOf(capStr))}"
        hud.label(
            text,
            box.x + 2f,
            box.y + box.h * 0.5f,
            box.w - 4f,
            if (hasSign) Color.WHITE else hud.amber,
            max(7.2f, box.h * 0.58f),
            Align.center
        )
    }

    fun boardButtons(
        slice: BossBoardLogic.BoardSlice,
        onSelectBoss: (String) -> Unit,
        onPrevPage: () -> Unit,
        onNextPage: () -> Unit,
        onOpenTree: () -> Unit,
        onClose: () -> Unit,
        t: (String, Array<out Any>) -> String
    ): List<Action> {
        val out = mutableListOf<Action>()
        slice.rows.forEachIndexed { i, row ->
            val y = 342f - i * 48f
            out += Action(Rectangle(14f, y, 242f, 42.5f), "", -1) {
                onSelectBoss(row.boss.nodeId)
            }
        }
        if (slice.page > 0) {
            out += Action(Rectangle(16f, 58f, 84f, 24f), t("aiboss.pageUp", emptyArray()), 0, onPrevPage)
        }
        if (slice.page < slice.pageCount - 1) {
            out += Action(Rectangle(170f, 58f, 84f, 24f), t("aiboss.pageDown", emptyArray()), 1, onNextPage)
        }
        out += Action(Rectangle(16f, 20f, 114f, 30f), t("world.treeBtn", emptyArray()), 1, onOpenTree)
        out += Action(Rectangle(140f, 20f, 114f, 30f), t("btn.back", emptyArray()), 0, onClose)
        return out
    }

    fun drawBoard(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        hud: Hud,
        questIdx: Int,
        totalNano: Long,
        world: WorldState,
        playerName: String,
        page: Int,
        lang: String,
        tex: (String) -> Texture?,
        drawPortrait: (String, Float, Float, Float, Float) -> Unit,
        drawCustomText: (String, Float, Float, Float, Color, Float, Int) -> Unit,
        cardName: (String) -> String,
        t: (String, Array<out Any>) -> String
    ) {
        val allRows = AiBosses.leaderboard(questIdx, totalNano, world)
        val slice = BossBoardLogic.sliceLeaderboard(allRows, page)
        val balNano = Economy.balance(totalNano, world)
        val assetsUsd = AiBosses.assetsUsd(world)
        val freeLbl = t("aiboss.freeTicket", emptyArray())
        val estTag = t("aiboss.estTag", emptyArray())
        val illustrated = tex("ui/plaza-board-bg") != null

        if (!illustrated) {
            batch.begin()
            tex("ui/leaderboard")?.let {
                batch.color = Color.WHITE
                batch.draw(it, 0f, 0f, 270f, 480f)
            }
            batch.end()
        }

        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        val gold = Color.valueOf("FFD48C")
        val ice = Color.valueOf("8FD9FF")
        val glass = Color.valueOf("1B1450")
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        if (illustrated) hud.glassPlate(12f, 397f, 246f, 70f, gold, glass, .78f, 14f)
        slice.rows.forEachIndexed { i, row ->
            val y = 342f - i * 48f
            val edge = when {
                row.playerHolds -> hud.mint
                row.check.status == AiBosses.Status.READY -> hud.amber
                row.check.status == AiBosses.Status.NEED_MONEY -> hud.coral
                else -> if (illustrated) ice else hud.line
            }
            if (illustrated) {
                hud.glassPlate(14f, y - 2f, 242f, 46.5f, edge, glass,
                    if (row.playerHolds) .86f else .78f, 10f)
                hud.pill(31f, y + 2.5f, 42f, 36f, gold, 8f)
                hud.pill(32.3f, y + 3.8f, 39.4f, 33.4f, Color.valueOf("1A1B4D"), 7f)
            }
            if (row.playerHolds) {
                shapes.color = cardRowColors.set(hud.mint).apply { a = 0.09f }
                shapes.rect(54f, y + 2.5f, 198f, 37.5f)
            }
            if (!illustrated) {
                shapes.color = edge
                shapes.rect(14.5f, y + 3.5f, 2.5f, 35.5f)
            }
        }
        if (illustrated) hud.glassPlate(98f, 62f, 74f, 18f, ice, glass, .78f, 9f)
        shapes.end()

        batch.begin()
        hud.label(t("world.boardTitle", emptyArray()), 16f, 443f, 174f, hud.amber, 13.5f, Align.center)
        val statsLine = t(
            "aiboss.boardStats",
            arrayOf(BossBoardLogic.formatMoney(balNano, lang), BossBoardLogic.formatUsd(assetsUsd, lang))
        )
        hud.label(statsLine, 16f, 421.5f, 238f, hud.mint, 9.8f, Align.center)
        hud.label(
            t("aiboss.boardCount", arrayOf(slice.totalCount, slice.heldCount)),
            16f,
            409.5f,
            238f,
            hud.muted,
            8.2f,
            Align.center
        )

        slice.rows.forEachIndexed { i, row ->
            val y = 342f - i * 48f
            val b = row.boss
            val chk = row.check
            drawPortrait(b.foe, 35f, y + 4.5f, 33.5f, 30f)

            val bossName = t(b.nameKey, emptyArray())
            val titleX = 56f
            val titleW = 131f
            if (row.playerHolds) {
                val safeOwner = playerName.ifBlank { bossName }
                drawCustomText("${row.rank}. $safeOwner · ${b.company}", titleX, y + 37.5f, titleW, hud.mint, 0.72f, Align.left)
            } else {
                hud.label("${row.rank}. $bossName · ${b.company}", titleX, y + 32f, titleW, Color.WHITE, 9.2f, Align.left)
            }

            val ticketStr = BossBoardLogic.formatTicketUsd(b.ticketRealUsd, b.worthEstimate, lang, freeLbl, estTag)
            val capStr = BossBoardLogic.formatUsd(b.companyCapUsd, lang)
            hud.label(
                "${t("aiboss.ticketShort", arrayOf(ticketStr))} · ${t("aiboss.capShort", arrayOf(capStr))}",
                56f,
                y + 15.5f,
                131f,
                hud.amber,
                7.8f,
                Align.left
            )

            for (star in 0 until 5) {
                val starKey = if (star < b.stars) "ui/star-on" else "ui/star-off"
                tex(starKey)?.let {
                    batch.color = Color.WHITE
                    batch.draw(it, 56f + star * 9f, y + 3.5f, 8.2f, 8.2f)
                }
            }
            if (!row.playerHolds && cardName(b.foe) != bossName) {
                hud.label("Lv.${b.level}", 104f, y + 7.5f, 83f, hud.muted, 7.8f, Align.left)
            } else if (row.playerHolds) {
                hud.label("★ ${t("aiboss.held", emptyArray())}", 104f, y + 7.5f, 83f, hud.mint, 7.8f, Align.left)
            }

            val iconKey = when {
                row.playerHolds -> "ui/cleared"
                chk.status == AiBosses.Status.READY -> "ui/ready"
                else -> "ui/locked"
            }
            tex(iconKey)?.let {
                batch.color = Color.WHITE
                batch.draw(it, 215.5f, y + 22.5f, 14f, 14f)
            }
            val (badge, col) = when (chk.status) {
                AiBosses.Status.BEATEN -> {
                    val w = world.wins(b.nodeId)
                    (if (w > 0) t("world.wins", arrayOf(w)) else t("aiboss.held", emptyArray())) to hud.mint
                }
                AiBosses.Status.READY -> t("world.status.READY", emptyArray()) to hud.amber
                AiBosses.Status.NEED_MONEY -> t("world.status.NEED_SPEND", arrayOf(BossBoardLogic.formatMoney(chk.gapNano, lang))) to hud.coral
                AiBosses.Status.STORY_LOCKED -> t("world.status.STORY_LOCKED", emptyArray()) to hud.muted
            }
            hud.label(badge, 192f, y + 11f, 61f, col, 8.0f, Align.center)
        }

        hud.label(
            t("aiboss.pageInfo", arrayOf(slice.page + 1, slice.pageCount)),
            104f,
            70f,
            62f,
            hud.muted,
            10f,
            Align.center
        )
        batch.end()
    }

    fun bossHallButtons(
        nodeId: String,
        chk: AiBosses.Check,
        weakWarnActive: Boolean,
        risk: BossBoardLogic.RiskAssessment,
        lang: String,
        onChallenge: () -> Unit,
        onForceFight: () -> Unit,
        onCancelWeak: () -> Unit,
        onBlockedMoney: () -> Unit,
        onOpenBoard: () -> Unit,
        onLeaveHall: () -> Unit,
        onOpenTree: () -> Unit,
        t: (String, Array<out Any>) -> String
    ): List<Action> {
        if (weakWarnActive) {
            return listOf(
                Action(Rectangle(24f, 174f, 222f, 36f), t("aiboss.forceFight", emptyArray()), 2, onForceFight),
                Action(Rectangle(24f, 130f, 222f, 34f), t("aiboss.trainMore", emptyArray()), 0, onCancelWeak)
            )
        }
        val out = mutableListOf<Action>()
        when (chk.status) {
            AiBosses.Status.READY, AiBosses.Status.BEATEN -> {
                if (chk.canChallenge) {
                    val label = if (chk.status == AiBosses.Status.BEATEN) {
                        t("world.replay", emptyArray())
                    } else {
                        t("scene.enterBoss", emptyArray())
                    }
                    out += Action(Rectangle(16f, 94f, 238f, 34f), label, 2, onChallenge)
                } else {
                    val gap = BossBoardLogic.formatMoney(chk.gapNano, lang)
                    out += Action(Rectangle(16f, 94f, 238f, 34f), t("aiboss.needMoneyBtn", arrayOf(gap)), 0, onBlockedMoney)
                }
                out += Action(Rectangle(16f, 58f, 114f, 30f), t("world.openBoard", emptyArray()), 1, onOpenBoard)
                out += Action(Rectangle(140f, 58f, 114f, 30f), t("world.leaveBld", emptyArray()), 0, onLeaveHall)
            }
            AiBosses.Status.NEED_MONEY -> {
                val gap = BossBoardLogic.formatMoney(chk.gapNano, lang)
                out += Action(Rectangle(16f, 94f, 238f, 34f), t("aiboss.needMoneyBtn", arrayOf(gap)), 0, onBlockedMoney)
                out += Action(Rectangle(16f, 58f, 114f, 30f), t("world.openBoard", emptyArray()), 1, onOpenBoard)
                out += Action(Rectangle(140f, 58f, 114f, 30f), t("world.leaveBld", emptyArray()), 0, onLeaveHall)
            }
            AiBosses.Status.STORY_LOCKED -> {
                out += Action(Rectangle(16f, 94f, 238f, 34f), t("world.openBoard", emptyArray()), 1, onOpenBoard)
                out += Action(Rectangle(16f, 58f, 238f, 30f), t("world.leaveBld", emptyArray()), 0, onLeaveHall)
            }
        }
        out += Action(Rectangle(16f, 20f, 238f, 34f), t("world.treeBtn", emptyArray()), 0, onOpenTree)
        return out
    }

    fun drawBossHall(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        hud: Hud,
        nodeId: String,
        chk: AiBosses.Check,
        totalNano: Long,
        world: WorldState,
        risk: BossBoardLogic.RiskAssessment,
        weakWarnActive: Boolean,
        reviveCount: Int,
        animT: Float,
        lang: String,
        tex: (String) -> Texture?,
        drawHallBg: (String, Float, Float, Float, Float) -> Unit,
        drawBossSprite: (String, Float, Float, Float, Float) -> Unit,
        cardName: (String) -> String,
        unlockTitle: String,
        starsText: String,
        t: (String, Array<out Any>) -> String
    ) {
        val boss = chk.boss
        val held = chk.status == AiBosses.Status.BEATEN
        val balNano = Economy.balance(totalNano, world)
        val freeLbl = t("aiboss.freeTicket", emptyArray())
        val estTag = t("aiboss.estTag", emptyArray())

        batch.begin()
        drawHallBg(nodeId, 12f, 224f, 246f, 186f)
        batch.end()

        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.setColor(0.03f, 0.05f, 0.12f, 0.08f)
        shapes.rect(12f, 224f, 246f, 186f)
        shapes.setColor(0.42f, 0.78f, 0.88f, 0.22f)
        shapes.ellipse(52f, 234f, 166f, 34f, 48)
        val plateRim = when {
            held -> hud.mint
            chk.canChallenge -> hud.amber
            else -> hud.coral
        }
        hud.glassPlate(22f, 419f, 226f, 48f, Color.valueOf("FFD48C"), Color.valueOf("1B1450"), .78f, 14f)
        hud.glassPlate(12f, 134f, 246f, 84f, plateRim, Color.valueOf("1B1450"), .80f, 12f)
        shapes.end()

        batch.begin()
        val header = if (held) {
            "${t("region.$nodeId", emptyArray())} · ★ ${t("aiboss.held", emptyArray())}"
        } else {
            t("world.interiorTitle", arrayOf(t("region.$nodeId", emptyArray())))
        }
        hud.label(header, 12f, 438f, 246f, if (held) hud.mint else hud.amber, 13.0f, Align.center)

        val bossName = t(boss.nameKey, emptyArray())
        val foeName = cardName(boss.foe)
        val sub = if (foeName != bossName && boss.storyQuest == null) {
            "${t("aiboss.standIn", arrayOf(bossName, foeName))} · Lv.${boss.level}"
        } else {
            "$bossName · Lv.${boss.level}"
        }
        hud.label(sub, 16f, 421f, 238f, Color.WHITE, 10.5f, Align.center)

        val bob = kotlin.math.sin(animT * 2.4f) * 2.5f
        drawBossSprite(boss.foe, 135f, 234f + bob, 132f, 106f)

        // T41 大厦门面公司市值招牌（优先 sign.png，无则 valuation.png）
        drawSignage(batch, hud, nodeId, boss.company, boss.companyCapUsd, lang, 18f, 366f, 234f, 41f, tex, t)

        val ticketStr = BossBoardLogic.formatTicket(chk.ticketNano, boss.worthEstimate, lang, freeLbl, estTag)
        val balStr = BossBoardLogic.formatMoney(balNano, lang)
        hud.label("${t("aiboss.ticket", arrayOf())}: $ticketStr  $starsText", 20f, 206f, 230f, hud.amber, 10f, Align.left)
        val lossNote = if (chk.losses > 0) " · ${t("aiboss.lossesBadge", arrayOf(chk.losses * 10))}" else ""
        hud.label("${t("aiboss.balance", arrayOf())}: $balStr$lossNote", 20f, 190f, 230f, hud.mint, 9.5f, Align.left)

        val kit = BossKits.of(nodeId)
        val mechLine = if (kit != null) {
            "${t("aiboss.$nodeId.mech", emptyArray())}: ${kit.mechDesc}"
        } else ""
        hud.label(mechLine, 20f, 174f, 230f, hud.muted, 8.8f, Align.left)

        val detail = when (chk.status) {
            AiBosses.Status.STORY_LOCKED -> t("aiboss.storyLockedDetail", arrayOf(unlockTitle, ticketStr))
            AiBosses.Status.NEED_MONEY -> t("aiboss.needMoneyDetail", arrayOf(BossBoardLogic.formatMoney(chk.gapNano, lang)))
            AiBosses.Status.READY -> {
                val boostStr = String.format(java.util.Locale.ROOT, "%.2f", risk.atkMul)
                t("aiboss.readyDetail", arrayOf(kit?.counter ?: "", boostStr))
            }
            AiBosses.Status.BEATEN -> if (chk.canChallenge) {
                t("aiboss.replayDetail", arrayOf(ticketStr, chk.losses * 10))
            } else {
                t("aiboss.needMoneyDetail", arrayOf(BossBoardLogic.formatMoney(chk.gapNano, lang)))
            }
        }
        hud.paragraph(detail, 20f, 164f, 230f, 28f, 8.8f)
        batch.end()

        if (weakWarnActive) {
            Gdx.gl.glEnable(GL20.GL_BLEND)
            Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
            shapes.begin(ShapeRenderer.ShapeType.Filled)
            shapes.setColor(0f, 0f, 0f, 0.64f)
            shapes.rect(0f, 0f, 270f, 480f)
            hud.plate(16f, 118f, 238f, 250f, hud.coral, hud.deep)
            hud.pill(22f, 224f, 226f, 110f, hud.panel, 8f)
            shapes.end()

            batch.begin()
            hud.label(t("aiboss.weakWarnTitle", emptyArray()), 24f, 352f, 222f, hud.coral, 13f, Align.center)
            val boostStr = String.format(java.util.Locale.ROOT, "%.2f", risk.atkMul)
            val body = t(
                "aiboss.weakWarnBody",
                arrayOf(bossName, risk.bossLv, risk.hitPct, risk.ultPct, boostStr, reviveCount)
            )
            hud.paragraph(body, 28f, 326f, 214f, 98f, 9.6f)
            batch.end()
        }
    }

    /** T44 战斗中老板身价血条数字 + 20% 市值觉醒变身提示横幅。 */
    fun drawBattleBossMoney(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        hud: Hud,
        nodeId: String,
        hp: Int,
        hpMax: Int,
        awakened: Boolean,
        capitalAlertT: Float,
        topY: Float,
        skyOffset: Float,
        lang: String,
        t: (String, Array<out Any>) -> String
    ) {
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        hud.pill(9f, topY - 17f, 134f, 15f, hud.deep, 6f)
        hud.pill(9.8f, topY - 16.2f, 132.4f, 13.4f, hud.panel, 5.5f)
        if (capitalAlertT > 0f) {
            hud.plate(12f, 310f + skyOffset * 0.4f, 246f, 26f, hud.amber, hud.deep)
        }
        shapes.end()

        batch.begin()
        val label = BossBoardLogic.battleMoneyBarText(nodeId, hp, hpMax, awakened, lang, t)
        hud.label(label, 13f, topY - 9.5f, 126f, if (awakened) hud.coral else hud.amber, 8.4f, Align.center)
        if (capitalAlertT > 0f) {
            val b = AiBosses.of(nodeId)
            if (b != null) {
                val capStr = BossBoardLogic.formatUsd(b.companyCapUsd, lang)
                hud.label(
                    t("aiboss.capitalBanner", arrayOf(b.company, capStr)),
                    18f,
                    323f + skyOffset * 0.4f,
                    234f,
                    hud.amber,
                    9.8f,
                    Align.center
                )
            }
        }
        batch.end()
    }
}

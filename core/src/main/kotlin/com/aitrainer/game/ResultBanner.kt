package com.aitrainer.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Disposable
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * T65 结算横幅、结算底图与收服卡框的数据布局与动画数学（纯逻辑，无 GL 依赖，供单测直接覆盖）。
 */
internal object ResultBanner {
    enum class Kind(
        val bannerAsset: String,
        val bgAsset: String,
        val titleKey: String,
        val hasCardFrame: Boolean = false
    ) {
        VICTORY(
            bannerAsset = "art/world/ui/banner-victory.png",
            bgAsset = "art/world/ui/result-victory-bg.jpg",
            titleKey = "result.banner.victory"
        ),
        DEFEAT(
            bannerAsset = "art/world/ui/banner-defeat.png",
            bgAsset = "art/world/ui/result-defeat-bg.jpg",
            titleKey = "result.banner.defeat"
        ),
        RECRUIT(
            bannerAsset = "art/world/ui/banner-recruit.png",
            bgAsset = "art/world/ui/result-recruit-bg.jpg",
            titleKey = "result.banner.recruit",
            hasCardFrame = true
        ),
        CONQUER(
            bannerAsset = "art/world/ui/banner-conquer.png",
            bgAsset = "art/world/ui/result-victory-bg.jpg",
            titleKey = "result.banner.conquer"
        );

        companion object {
            const val CARD_FRAME_ASSET = "art/world/ui/recruit-card-frame.png"
        }
    }

    data class RectF(val x: Float, val y: Float, val w: Float, val h: Float) {
        val right: Float get() = x + w
        val top: Float get() = y + h
        val cx: Float get() = x + w * 0.5f
        val cy: Float get() = y + h * 0.5f
    }

    data class Layout(
        val banner: RectF,
        val bannerText: RectF,
        val cardFrame: RectF?,
        val portrait: RectF,
        val nameplate: RectF?,
        val dialog: RectF
    )

    /**
     * 计算小屏（270x480, topPad=0）与全面屏均不裁边、不遮挡顶部按钮与底部继续按钮的布局。
     * 底部继续按钮占 y=40..100，顶部系统按钮占 y=451..477。
     */
    fun layout(vw: Float = 270f, vh: Float = 480f, topPad: Float = 0f, hasCardFrame: Boolean = false): Layout {
        val marginX = 11f
        val bannerW = (vw - marginX * 2f).coerceAtMost(248f)
        val bannerH = bannerW * 0.25f // 800x200 (4:1)
        val topLimit = vh - 36f // 避开 y=451 起的顶部按钮栏
        val bannerY = (topLimit - bannerH).coerceAtLeast(378f)
        val banner = RectF((vw - bannerW) * 0.5f, bannerY, bannerW, bannerH)

        // 横幅中央深蓝写字区（对应 800x200 实物约 x 19%~81%, y 26%~66%）
        val bannerText = RectF(
            x = banner.x + banner.w * 0.19f,
            y = banner.y + banner.h * 0.26f,
            w = banner.w * 0.62f,
            h = banner.h * 0.40f
        )

        val dialog = RectF(16f, 108f, vw - 32f, 86f)
        val stageBottom = dialog.top + 8f // 202f
        val stageTop = banner.y - 6f      // ~376f
        val stageH = (stageTop - stageBottom).coerceAtLeast(120f)

        return if (hasCardFrame) {
            // recruit-card-frame.png 720x960 (3:4)
            val cardH = min(stageH, 172f)
            val cardW = cardH * 0.75f
            val cardX = (vw - cardW) * 0.5f
            val cardY = stageBottom + (stageH - cardH) * 0.5f
            val card = RectF(cardX, cardY, cardW, cardH)
            // 透明内窗放立绘，底部深蓝名牌写名字
            val portrait = RectF(
                x = card.x + card.w * 0.17f,
                y = card.y + card.h * 0.165f,
                w = card.w * 0.66f,
                h = card.h * 0.64f
            )
            val nameplate = RectF(
                x = card.x + card.w * 0.21f,
                y = card.y + card.h * 0.062f,
                w = card.w * 0.58f,
                h = card.h * 0.080f
            )
            Layout(banner, bannerText, card, portrait, nameplate, dialog)
        } else {
            val portH = min(stageH - 6f, 158f)
            val portW = min(vw - 44f, 168f)
            val portrait = RectF(
                x = (vw - portW) * 0.5f,
                y = stageBottom + (stageH - portH) * 0.5f,
                w = portW,
                h = portH
            )
            Layout(banner, bannerText, null, portrait, null, dialog)
        }
    }

    /** 横幅入场缩放：0.72 -> 1.05 回弹 -> 1.00（关闭动效时直接 1.0）。 */
    fun scaleAt(elapsed: Float, motion: Boolean): Float {
        if (!motion || elapsed >= 0.36f) return 1f
        val t = elapsed.coerceIn(0f, 0.36f)
        return if (t < 0.22f) {
            val u = t / 0.22f
            val ease = 1f - (1f - u) * (1f - u)
            0.72f + 0.33f * ease // 0.72 -> 1.05
        } else {
            val u = (t - 0.22f) / 0.14f
            1.05f - 0.05f * u    // 1.05 -> 1.00
        }
    }

    /** 横幅光扫进度 [0, 1]，非激活期返回 -1f（入场 0.16~0.76s 扫一次，之后每 2.6s 轻扫一次）。 */
    fun sweepAt(elapsed: Float, motion: Boolean): Float {
        if (!motion || elapsed < 0.16f) return -1f
        if (elapsed <= 0.76f) return ((elapsed - 0.16f) / 0.60f).coerceIn(0f, 1f)
        val cycle = (elapsed - 0.76f) % 2.6f
        return if (cycle in 1.9f..2.5f) ((cycle - 1.9f) / 0.60f).coerceIn(0f, 1f) else -1f
    }
}

/**
 * T65 结算界面渲染器：按需加载并缓存 art/world/ui/ 贴图，缺图自动回退矢量底板，不崩溃。
 */
internal class ResultBannerRenderer : Disposable {
    private val textures = mutableMapOf<String, Texture?>()
    private val tintColor = Color()
    private var energy3Tex: Texture? = null
    private var energy3Failed = false
    private val energy3Regions = mutableMapOf<String, TextureRegion>()
    private var energy4Tex: Texture? = null
    private var energy4Failed = false
    private val energy4Regions = mutableMapOf<String, TextureRegion>()
    private val teamLevelUpShow = TeamLevelUpShow()
    private val energyIndex: EnergyArt.AtlasIndex by lazy {
        EnergyArt.loadIndex({ name ->
            Gdx.files?.internal("art/vfx/$name")?.takeIf { it.exists() }?.readString("UTF-8")
        })
    }

    private fun ensureEnergy3(): Boolean {
        if (energy3Tex != null) return true
        if (energy3Failed) return false
        val png = Gdx.files?.internal("art/vfx/energy3.png")
        if (png == null || !png.exists()) {
            energy3Failed = true
            return false
        }
        val t = Texture(png).apply { setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear) }
        energy3Tex = t
        val cw = t.width / 4
        val ch = t.height / 4
        val cells = energyIndex.pages["energy3"] ?: emptyList()
        cells.forEachIndexed { idx, key ->
            if (key != null && idx in 0 until 16) {
                energy3Regions[key] = TextureRegion(t, (idx % 4) * cw, (idx / 4) * ch, cw, ch)
            }
        }
        return true
    }

    private fun ensureEnergy4(): Boolean {
        if (energy4Tex != null) return true
        if (energy4Failed) return false
        val png = Gdx.files?.internal("art/vfx/energy4.png")
        if (png == null || !png.exists()) {
            energy4Failed = true
            return false
        }
        val t = Texture(png).apply { setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear) }
        energy4Tex = t
        val cw = t.width / 4
        val ch = t.height / 4
        val cells = energyIndex.pages["energy4"] ?: emptyList()
        cells.forEachIndexed { idx, key ->
            if (key != null && idx in 0 until 16) {
                energy4Regions[key] = TextureRegion(t, (idx % 4) * cw, (idx / 4) * ch, cw, ch)
            }
        }
        return true
    }

    private fun drawSettlementEvent(
        kind: ResultBanner.Kind,
        elapsed: Float,
        motion: Boolean,
        soft: Boolean,
        hasCoinReward: Boolean,
        teamLeveledUp: Boolean,
        cx: Float,
        bottomY: Float,
        h: Float,
        batch: SpriteBatch
    ) {
        val showKind = ResultBannerShow.showKindFor(kind)
        val progress = if (showKind != null) ResultBannerShow.progressAt(kind, elapsed, motion) else null
        val extras = if (motion && elapsed > 0f && elapsed < ResultBannerShow.DURATION) {
            ResultBannerShow.extraEventsFor(kind, hasCoinReward, teamLeveledUp)
        } else emptyList()
        val hasMain = showKind != null && progress != null && ensureEnergy3()
        val hasExtras = extras.isNotEmpty() && ensureEnergy4()
        if (!hasMain && !hasExtras) return
        val oldColor = batch.packedColor
        val src = batch.blendSrcFunc
        val dst = batch.blendDstFunc
        val sa = batch.blendSrcFuncAlpha
        val da = batch.blendDstFuncAlpha
        batch.setBlendFunctionSeparate(GL20.GL_SRC_ALPHA, GL20.GL_ONE, GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA)
        batch.begin()
        if (hasMain && showKind != null && progress != null) {
            val entries = EnergyMappings.bossShowEntries(showKind, index = energyIndex)
                .mapNotNull { energy3Regions[it.key] }
            val fade = ResultBannerShow.alphaAt(kind, elapsed, motion, soft)
            if (fade > 0.01f) {
                entries.forEachIndexed { idx, reg ->
                    val scale = if (idx == 0) (0.85f + 0.35f * progress) else (0.65f + 0.58f * progress)
                    val size = h * scale * ResultBannerShow.scaleFactor(soft)
                    batch.setColor(1f, 1f, 1f, (fade * if (idx == 0) 1f else 0.80f).coerceIn(0f, 1f))
                    batch.draw(reg, cx - size * 0.5f, bottomY - size * 0.14f, size, size)
                }
            }
        }
        if (hasExtras) {
            val p = (elapsed / ResultBannerShow.DURATION).coerceIn(0f, 1f)
            val fade = ResultBannerShow.extraAlphaAt(elapsed, motion, soft)
            if (fade > 0.01f) {
                for (ek in extras) {
                    val entries = EnergyMappings.bossShowEntries(ek, index = energyIndex)
                        .mapNotNull { energy4Regions[it.key] }
                    entries.forEach { reg ->
                        val size = h * (0.90f + 0.32f * p) * ResultBannerShow.scaleFactor(soft)
                        batch.setColor(1f, 1f, 1f, fade)
                        batch.draw(reg, cx - size * 0.5f, bottomY - size * 0.10f, size, size)
                    }
                }
            }
        }
        batch.end()
        batch.packedColor = oldColor
        batch.setBlendFunctionSeparate(src, dst, sa, da)
    }

    private fun tex(path: String): Texture? = textures.getOrPut(path) {
        val fh = Gdx.files.internal(path)
        if (!fh.exists()) null else Texture(fh).also {
            it.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        }
    }

    fun draw(
        kind: ResultBanner.Kind,
        title: String,
        nameplateText: String?,
        elapsed: Float,
        motion: Boolean,
        soft: Boolean,
        vw: Float,
        vh: Float,
        topPad: Float,
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        hud: Hud,
        drawBodyText: (x: Float, top: Float, w: Float, h: Float) -> Unit,
        drawPortrait: (cx: Float, bottomY: Float, h: Float, maxW: Float) -> Unit,
        hasCoinReward: Boolean = false,
        teamLeveledUp: Boolean = false
    ) {
        val lay = ResultBanner.layout(vw, vh, topPad, kind.hasCardFrame)
        val accent = when (kind) {
            ResultBanner.Kind.VICTORY -> hud.amber
            ResultBanner.Kind.DEFEAT -> hud.coral
            ResultBanner.Kind.RECRUIT -> hud.sakura
            ResultBanner.Kind.CONQUER -> Color.GOLD
        }

        // 1. 全屏结算底图（等比居中裁剪铺满，无图则用暗紫底）
        val bg = tex(kind.bgAsset)
        if (bg != null) {
            val fullY = -topPad
            val fullH = vh + topPad * 2f
            val tw = bg.width.toFloat()
            val th = bg.height.toFloat()
            var sw = tw
            var sh = tw * fullH / vw
            if (sh > th) {
                sh = th
                sw = th * vw / fullH
            }
            val sx0 = ((tw - sw) * 0.5f).toInt()
            val sy0 = ((th - sh) * 0.5f).toInt()
            batch.begin()
            if (kind == ResultBanner.Kind.CONQUER) batch.setColor(1f, 0.94f, 0.80f, 1f)
            else batch.color = Color.WHITE
            batch.draw(bg, 0f, fullY, vw, fullH, sx0, sy0, sw.toInt(), sh.toInt(), false, false)
            batch.color = Color.WHITE
            batch.end()
        } else {
            shapes.begin(ShapeRenderer.ShapeType.Filled)
            shapes.color = hud.deep
            shapes.rect(0f, -topPad, vw, vh + topPad * 2f)
            shapes.end()
        }

        // 2. 轻微暗幕 + 飘动星光粒子，突出中央立绘与横幅
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.setColor(0.04f, 0.03f, 0.10f, if (kind == ResultBanner.Kind.DEFEAT) 0.42f else 0.24f)
        shapes.rect(0f, -topPad, vw, vh + topPad * 2f)
        if (motion) {
            val count = if (kind == ResultBanner.Kind.DEFEAT) 6 else 12
            for (i in 0 until count) {
                val seed = i * 1.73f
                val px = ((seed * 53f + elapsed * (8f + (i % 3) * 5f)) % (vw - 16f)) + 8f
                val py = if (kind == ResultBanner.Kind.DEFEAT) {
                    vh - ((elapsed * (18f + (i % 4) * 6f) + seed * 37f) % (vh - 80f))
                } else {
                    120f + ((elapsed * (22f + (i % 4) * 7f) + seed * 41f) % (vh - 150f))
                }
                val pulse = 0.35f + 0.45f * sin(elapsed * 3.5f + seed).coerceAtLeast(0f)
                shapes.setColor(accent.r, accent.g, accent.b, pulse * 0.65f)
                shapes.circle(px, py, 1.2f + (i % 3) * 0.6f, 10)
            }
        }
        shapes.end()

        // 3. 中央展示区：收服/占领光柱演出 + 可选金币雨/升级光环 + 收服卡框 + 立绘，或结算立绘
        drawSettlementEvent(kind, elapsed, motion, soft, hasCoinReward, teamLeveledUp, lay.portrait.cx, lay.portrait.y, lay.portrait.h, batch)
        val card = lay.cardFrame
        if (card != null) {
            shapes.begin(ShapeRenderer.ShapeType.Filled)
            shapes.setColor(accent.r, accent.g, accent.b, 0.18f)
            shapes.rect(card.x + card.w * 0.12f, card.y + card.h * 0.14f, card.w * 0.76f, card.h * 0.72f)
            shapes.end()

            batch.begin()
            drawPortrait(lay.portrait.cx, lay.portrait.y, lay.portrait.h, lay.portrait.w)
            val frameTex = tex(ResultBanner.Kind.CARD_FRAME_ASSET)
            if (frameTex != null) {
                batch.color = Color.WHITE
                batch.draw(frameTex, card.x, card.y, card.w, card.h)
            }
            val np = lay.nameplate
            if (np != null && !nameplateText.isNullOrBlank()) {
                hud.label(nameplateText, np.x, np.cy, np.w, hud.cream, 11f, Align.center)
            }
            batch.end()
        } else {
            batch.begin()
            drawPortrait(lay.portrait.cx, lay.portrait.y, lay.portrait.h, lay.portrait.w)
            batch.end()
        }

        // 4. 顶部横幅（入场缩放 + 光扫 + 三语标题）
        val scale = ResultBanner.scaleAt(elapsed, motion)
        val bw = lay.banner.w * scale
        val bh = lay.banner.h * scale
        val bx = lay.banner.cx - bw * 0.5f
        val by = lay.banner.cy - bh * 0.5f
        val bannerTex = tex(kind.bannerAsset)
        if (bannerTex != null) {
            batch.begin()
            batch.color = Color.WHITE
            batch.draw(bannerTex, bx, by, bw, bh)
            batch.end()
        } else {
            shapes.begin(ShapeRenderer.ShapeType.Filled)
            hud.glassPlate(bx + 12f, by + 10f, bw - 24f, bh - 20f, accent, hud.glass, 0.88f, 10f)
            shapes.end()
        }

        // 光扫效果（限定在横幅深蓝区范围）
        val sweep = ResultBanner.sweepAt(elapsed, motion)
        if (sweep >= 0f) {
            Gdx.gl.glEnable(GL20.GL_BLEND)
            Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE)
            shapes.begin(ShapeRenderer.ShapeType.Filled)
            val bandW = bw * 0.14f
            val sx = bx + bw * 0.18f + (bw * 0.64f - bandW) * sweep
            val sy = by + bh * 0.25f
            val sh = bh * 0.42f
            val alpha = sin(sweep * PI.toFloat()).coerceIn(0f, 1f) * 0.36f
            shapes.setColor(1f, 0.96f, 0.82f, alpha)
            shapes.rect(sx, sy, bandW, sh)
            shapes.setColor(1f, 1f, 1f, alpha * 0.75f)
            shapes.rect(sx + bandW * 0.28f, sy, bandW * 0.44f, sh)
            shapes.end()
            Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        }

        // 横幅三语标题（严格落在深蓝写字区，hud.label 自动等比缩字防溢出）
        val tx = lay.banner.cx - (lay.bannerText.w * scale) * 0.5f
        val tw = lay.bannerText.w * scale
        val tcy = lay.banner.cy + (lay.bannerText.cy - lay.banner.cy) * scale
        val fontSize = (18f * scale).coerceIn(12f, 20f)
        batch.begin()
        tintColor.set(hud.deep).a = 0.85f
        hud.label(title, tx, tcy - 1.1f, tw, tintColor, fontSize, Align.center)
        hud.label(title, tx, tcy, tw, hud.cream, fontSize, Align.center)
        batch.end()

        // 5. 底部结算玻璃面板 + 战报/文案
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        hud.glassPlate(lay.dialog.x, lay.dialog.y, lay.dialog.w, lay.dialog.h, accent, hud.glass, 0.84f, 10f)
        val tip = lay.dialog.y + 6f + 1.3f * cos(elapsed * 5f)
        shapes.color = hud.amber
        shapes.triangle(lay.dialog.right - 14f, tip + 4f, lay.dialog.right - 7f, tip + 4f, lay.dialog.right - 10.5f, tip)
        shapes.end()
        Gdx.gl.glDisable(GL20.GL_BLEND)

        batch.begin()
        drawBodyText(lay.dialog.x + 10f, lay.dialog.top - 7f, lay.dialog.w - 20f, lay.dialog.h - 14f)
        batch.end()
    }

    /** 在 completeQuest() 真实提升 teamLv 后调用：仅 newLv > prevLv 且开启 motion 时触发一次升级光环。 */
    fun triggerTeamLevelUp(prevLv: Int, newLv: Int, motion: Boolean, soft: Boolean): Boolean =
        teamLevelUpShow.onLevelChanged(prevLv, newLv, motion, soft)

    fun clearTeamLevelUp() {
        teamLevelUpShow.clear()
    }

    /** 顶层叠加渲染单次队伍升级光环（energy4 team-levelup）；未激活、关闭动效或缺少 energy4.png 时安全静默跳过。 */
    fun tickAndDrawTeamLevelUp(dt: Float, vw: Float, vh: Float, batch: SpriteBatch) {
        teamLevelUpShow.tick(dt)
        val cur = teamLevelUpShow.active ?: return
        val progress = teamLevelUpShow.progress() ?: return
        val fade = teamLevelUpShow.alpha()
        if (fade <= 0.01f || !ensureEnergy4()) return
        val entries = EnergyMappings.bossShowEntries(EnergyMappings.BossShowKind.TEAM_LEVELUP, index = energyIndex)
            .mapNotNull { energy4Regions[it.key] }
        if (entries.isEmpty()) return
        val oldColor = batch.packedColor
        val src = batch.blendSrcFunc
        val dst = batch.blendDstFunc
        val sa = batch.blendSrcFuncAlpha
        val da = batch.blendDstFuncAlpha
        batch.setBlendFunctionSeparate(GL20.GL_SRC_ALPHA, GL20.GL_ONE, GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA)
        batch.begin()
        val size = min(vw, vh) * (0.58f + 0.22f * progress) * ResultBannerShow.scaleFactor(cur.soft)
        val cx = vw * 0.5f
        val cy = vh * 0.52f
        entries.forEach { reg ->
            batch.setColor(1f, 1f, 1f, fade)
            batch.draw(reg, cx - size * 0.5f, cy - size * 0.5f, size, size)
        }
        batch.end()
        batch.packedColor = oldColor
        batch.setBlendFunctionSeparate(src, dst, sa, da)
    }

    override fun dispose() {
        textures.values.filterNotNull().forEach { it.dispose() }
        textures.clear()
        energy3Tex?.dispose()
        energy3Tex = null
        energy3Regions.clear()
        energy3Failed = false
        energy4Tex?.dispose()
        energy4Tex = null
        energy4Regions.clear()
        energy4Failed = false
        teamLevelUpShow.clear()
    }
}

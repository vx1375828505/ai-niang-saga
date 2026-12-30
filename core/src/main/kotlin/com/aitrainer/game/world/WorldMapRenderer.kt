package com.aitrainer.game.world

import com.aitrainer.game.ArtBook
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.utils.Disposable
import kotlin.math.*

/**
 * 32 张独立地图的网格与 HD-2D 分层渲染器（与 MapLayouts.TILE_PX = 60 一比一对齐）：
 * - 若已放入 `art/world/map/<id>.jpg`、`art/world/building/<id>/outside.png` 或 `art/world/hd2d/...`，
 *   自动按单图 -> 阵营 -> 广场兜底链按需加载；
 * - 切图时自动释放单图局部 HD-2D 纹理，角色四向序列帧采用有界 LRU 显存预算，避免 Android 常驻浪费。
 */
internal class WorldMapRenderer : Disposable {
    companion object {
        const val TILE = 24f
    }

    private var cx = 0f
    private var cy = 0f
    private var activeMapId: String? = null
    private var lastFrameTime = -1f
    private var lastDt = 0f
    private val canopyFades = mutableMapOf<Long, Hd2dSceneRules.OcclusionFadeState>()
    private val eavesFades = mutableMapOf<String, Hd2dSceneRules.OcclusionFadeState>()
    private val perfSampler = Hd2dSceneRules.FramePerfSampler(120)
    private var qualityTier = Hd2dSceneRules.QualityTier.MID
    private var paving: TextureRegion? = null
    private val mapTextures = mutableMapOf<String, Texture?>()
    private val exteriorTextures = mutableMapOf<String, Texture?>()
    private val hd2dMapTextures = mutableMapOf<String, Texture?>()
    private val hd2dSharedTextures = mutableMapOf<String, Texture?>()
    private val hd2dActorTextures = mutableMapOf<String, Texture?>()
    private val actorLru = Hd2dSceneRules.LruKeyTracker(Hd2dSceneRules.ACTOR_TEXTURE_LRU_CAPACITY)
    private val legacyLandmarks = listOf("assoc", "launch", "hq", "valley", "datacenter", "exchange")

    fun setQualityTier(tier: Hd2dSceneRules.QualityTier) {
        qualityTier = tier
    }

    fun perfSnapshot(): Hd2dSceneRules.FramePerfSnapshot = perfSampler.snapshot()

    fun center(px: Float, py: Float) {
        cx = px
        cy = py
    }

    fun x(col: Float): Float = 135f + (col - cx) * TILE
    fun y(row: Float): Float = 249f - (row - cy) * TILE
    fun at(screenX: Float, screenY: Float): Cell = Cell(
        ((screenX - 135f) / TILE + cx).roundToInt(),
        ((249f - screenY) / TILE + cy).roundToInt()
    )

    private fun onMapChanged(newMapId: String) {
        if (activeMapId == newMapId) return
        activeMapId = newMapId
        canopyFades.clear()
        eavesFades.clear()
        hd2dMapTextures.values.filterNotNull().forEach { it.dispose() }
        hd2dMapTextures.clear()
    }

    private fun loadOptional(cache: MutableMap<String, Texture?>, relNoExt: String): Texture? {
        if (relNoExt in cache) return cache[relNoExt]
        val jpg = Gdx.files.internal("$relNoExt.jpg")
        val png = Gdx.files.internal("$relNoExt.png")
        val handle = when {
            png.exists() -> png
            jpg.exists() -> jpg
            else -> null
        }
        val tex = handle?.let {
            Texture(it).apply { setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear) }
        }
        cache[relNoExt] = tex
        return tex
    }

    private fun loadHd2dProp(exactPath: String): Texture? {
        val cache = if (Hd2dSceneRules.isMapScopedAsset(exactPath)) hd2dMapTextures else hd2dSharedTextures
        if (exactPath in cache) return cache[exactPath]
        val handle = Gdx.files.internal(exactPath)
        val tex = if (handle.exists()) {
            Texture(handle).apply { setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear) }
        } else null
        cache[exactPath] = tex
        return tex
    }

    internal fun loadFirstHd2dProp(candidates: List<String>): Texture? {
        for (path in candidates) {
            val tex = loadHd2dProp(path)
            if (tex != null) return tex
        }
        return null
    }

    private val CLAUDE_LEFT = arrayOf("left_00","left_01","right_02","right_03","right_04","right_05")
    private val CLAUDE_RIGHT = arrayOf("right_00","left_03","left_04","left_05","up_04","up_05")
    private val CLAUDE_UP = arrayOf("up_00","up_01","up_02","up_00","up_01","up_02")
    private val GEMINI_DOWN = arrayOf("down_00","down_01","down_02","down_04","down_02","down_01")
    private val GEMINI_LEFT = arrayOf("left_00","left_01","left_02","down_03","right_04","down_05")
    private val GEMINI_RIGHT = arrayOf("right_00","right_01","right_02","left_03","left_04","left_05")

    private fun loadActorSprite(exactPath: String): Texture? {
        if (exactPath in hd2dActorTextures) {
            val existing = hd2dActorTextures[exactPath]
            if (existing != null) actorLru.touch(exactPath)
            return existing
        }
        val handle = Gdx.files.internal(exactPath)
        val tex = if (handle.exists()) {
            Texture(handle).apply { setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear) }
        } else null
        hd2dActorTextures[exactPath] = tex
        if (tex != null) {
            val evicted = actorLru.touch(exactPath)
            for (oldKey in evicted) {
                hd2dActorTextures.remove(oldKey)?.dispose()
            }
        }
        return tex
    }

    /**
     * 尝试绘制高清四向 Q 版行走精灵（脚底贴底边对齐锚点，有界 LRU 显存管理）。
     * 若该角色序列帧尚未入库，返回 false 由调用方无缝回退既有绘制。
     */
    fun drawHd2dActor(
        batch: SpriteBatch,
        actorId: String,
        facing: Hd2dSceneRules.FacingDir,
        frameIndex: Int,
        footCenterX: Float,
        footY: Float,
        targetHeight: Float
    ): Boolean {
        // ART-02: the P0 sheets have mixed directions. Keep source PNGs intact.
        val index = frameIndex.coerceIn(0, 5)
        val dir = Hd2dSceneRules.facingDirKey(facing)
        val source = when (actorId) {
            "claude" -> when (dir) {
                "left" -> CLAUDE_LEFT[index]
                "right" -> CLAUDE_RIGHT[index]
                "up" -> CLAUDE_UP[index]
                else -> null
            }
            "gemini" -> when (dir) {
                "down" -> GEMINI_DOWN[index]
                "left" -> GEMINI_LEFT[index]
                "right" -> GEMINI_RIGHT[index]
                else -> null
            }
            else -> null
        }
        val path = source?.let { "art/world/hd2d/chars/$actorId/walk_$it.png" }
            ?: Hd2dSceneRules.walkSpritePath(actorId, facing, frameIndex)
        val fallbackTex = if (source == null && frameIndex != 0) {
            loadActorSprite(Hd2dSceneRules.walkSpritePath(actorId, facing, 0))
        } else null
        val tex = loadActorSprite(path) ?: fallbackTex ?: return false
        val aspect = if (tex.height > 0) tex.width.toFloat() / tex.height.toFloat() else 1f
        val drawW = targetHeight * aspect
        batch.color = Color.WHITE
        batch.draw(tex, footCenterX - drawW * 0.5f, footY, drawW, targetHeight)
        return true
    }

    internal fun mapTexture(id: String): Texture? {
        val jpg = "art/world/map/$id.jpg"
        val png = "art/world/map/$id.png"
        val key = "art/world/map/$id"
        if (key in mapTextures) return mapTextures[key]
        // 32 张高清地图不应常驻显存。副本预览也复用当前地图。
        mapTextures.values.filterNotNull().forEach { it.dispose() }
        mapTextures.clear()
        val handle = when {
            Gdx.files.internal(jpg).exists() -> Gdx.files.internal(jpg)
            Gdx.files.internal(png).exists() -> Gdx.files.internal(png)
            else -> null
        }
        val tex = handle?.let {
            Texture(it).apply { setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear) }
        }
        mapTextures[key] = tex
        return tex
    }

    private fun branchTint(branch: String): Color = when (branch) {
        "hub" -> Color(0.84f, 0.90f, 1.00f, 1f)
        "openai" -> Color(0.80f, 0.94f, 0.96f, 1f)
        "opensource" -> Color(0.76f, 0.94f, 0.84f, 1f)
        "frontier" -> Color(0.95f, 0.88f, 0.80f, 1f)
        "compute" -> Color(0.86f, 0.84f, 0.98f, 1f)
        "cn_bigtech" -> Color(0.82f, 0.88f, 0.98f, 1f)
        "cn_startup" -> Color(0.92f, 0.84f, 0.96f, 1f)
        else -> Color(0.94f, 0.84f, 0.90f, 1f)
    }

    fun draw(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        art: ArtBook,
        layout: MapLayout,
        node: RegionNode,
        px: Float,
        py: Float,
        time: Float,
        dungeonStatus: (String) -> Dungeons.Status,
        hasSpawnAt: (SpawnZone) -> Boolean
    ) {
        onMapChanged(layout.id)
        center(px, py)
        val dt = if (lastFrameTime < 0f || time < lastFrameTime) 0f else (time - lastFrameTime).coerceAtMost(0.1f)
        lastFrameTime = time
        lastDt = dt
        perfSampler.record(dt)
        val hd2dActive = Hd2dSceneRules.isHd2dEnabled(layout.id)
        val profile = Hd2dSceneRules.profileForBranch(node.branch)
        val ground = paving ?: TextureRegion(Texture(Gdx.files.internal("art/edition/packed/district.jpg")).apply {
            setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        }).also { paving = it }
        val customBg = mapTexture(layout.id)

        batch.begin()
        if (customBg != null) {
            // The camera follows the player even at portals. Extend only the
            // decorative paving under exposed edges, without moving the hit grid.
            val left = x(-0.5f)
            val bottom = y(layout.h - 0.5f)
            val right = left + layout.w * TILE
            val top = y(-0.5f)
            val view = batch.projectionMatrix
            val halfW = 1f / abs(view.getValues()[0])
            val halfH = 1f / abs(view.getValues()[5])
            val minX = (-1f - view.getValues()[12]) * halfW
            val minY = (-1f - view.getValues()[13]) * halfH
            val maxX = minX + 2f * halfW
            val maxY = minY + 2f * halfH
            if (left > minX || bottom > minY || right < maxX || top < maxY) {
                val tint = branchTint(node.branch)
                batch.setColor(tint.r * .48f, tint.g * .48f, tint.b * .55f, 1f)
                val block = TILE * 9f
                val startX = left + floor((minX - left) / block) * block
                val startY = bottom + floor((minY - bottom) / block) * block
                for (c in 0 until ceil((maxX - startX) / block).toInt()) {
                    for (r in 0 until ceil((maxY - startY) / block).toInt()) {
                        val tx = startX + c * block
                        val ty = startY + r * block
                        if (tx < left || ty < bottom || tx + block > right || ty + block > top)
                            batch.draw(ground, tx, ty, block, block)
                    }
                }
            }
            // 与 MapLayouts.TILE_PX=60 一比一对齐整个底图矩形
            batch.color = Color.WHITE
            batch.draw(customBg, x(-0.5f), y(layout.h - 0.5f), layout.w * TILE, layout.h * TILE)
        } else {
            val tint = branchTint(node.branch)
            batch.setColor(tint.r * 0.72f, tint.g * 0.72f, tint.b * 0.78f, 1f)
            val block = TILE * 9f
            val cols = (layout.w / 9) + 1
            val rows = (layout.h / 9) + 1
            val x0 = x(-0.5f)
            val yTop = y(-0.5f)
            for (r in 0..rows) for (c in 0..cols) {
                batch.draw(ground, x0 + c * block, yTop - (r + 1) * block, block, block)
            }
            batch.color = Color.WHITE
        }
        batch.end()

        val cMin = max(0, cx.toInt() - 8)
        val cMax = min(layout.w - 1, cx.toInt() + 8)
        val rMin = max(0, cy.toInt() - 12)
        val rMax = min(layout.h - 1, cy.toInt() + 12)

        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        if (customBg == null) {
            for (row in rMin..rMax) for (col in cMin..cMax) {
                val sx = x(col.toFloat())
                val sy = y(row.toFloat())
                val k = layout.tile(col, row)
                when (k) {
                    'o' -> {
                        shapes.setColor(0.11f, 0.17f, 0.30f, 0.65f)
                        shapes.rect(sx - TILE * 0.48f, sy - TILE * 0.48f, TILE * 0.96f, TILE * 0.96f)
                        shapes.setColor(0.38f, 0.74f, 0.96f, 0.22f)
                        shapes.rect(sx - TILE * 0.48f, sy - TILE * 0.48f, TILE * 0.96f, 1.2f)
                    }
                    '=' -> {
                        val ns = layout.tile(col, row - 1) == '=' || layout.tile(col, row + 1) == '='
                        shapes.setColor(0.04f, 0.07f, 0.15f, 0.72f)
                        shapes.rect(sx - TILE * 0.49f, sy - TILE * 0.49f, TILE * 0.98f, TILE * 0.98f)
                        shapes.setColor(0.98f, 0.76f, 0.42f, 0.62f)
                        if (ns) shapes.rect(sx - 0.7f, sy - 4f, 1.4f, 8f)
                        else shapes.rect(sx - 4f, sy - 0.7f, 8f, 1.4f)
                        shapes.setColor(0.36f, 0.84f, 1f, 0.32f)
                        if (ns) {
                            shapes.rect(sx - TILE * 0.46f, sy - TILE * 0.5f, 1.1f, TILE)
                            shapes.rect(sx + TILE * 0.46f - 1.1f, sy - TILE * 0.5f, 1.1f, TILE)
                        } else {
                            shapes.rect(sx - TILE * 0.5f, sy - TILE * 0.46f, TILE, 1.1f)
                            shapes.rect(sx - TILE * 0.5f, sy + TILE * 0.46f - 1.1f, TILE, 1.1f)
                        }
                    }
                    ',' -> {
                        shapes.setColor(0.18f, 0.16f, 0.22f, 0.56f)
                        shapes.rect(sx - TILE * 0.42f, sy - TILE * 0.42f, TILE * 0.84f, TILE * 0.84f)
                        shapes.setColor(0.75f, 0.60f, 0.42f, 0.35f)
                        shapes.circle(sx - 4f, sy + 2f, 1.5f, 8)
                        shapes.circle(sx + 5f, sy - 3f, 1.2f, 8)
                    }
                    '~' -> {
                        shapes.setColor(0.05f, 0.36f, 0.54f, 0.85f)
                        shapes.rect(sx - TILE * 0.5f, sy - TILE * 0.5f, TILE, TILE)
                        val wave = sin(time * 3f + col + row) * 2.5f
                        shapes.setColor(0.34f, 0.86f, 1f, 0.55f)
                        shapes.rect(sx - 6f + wave * 0.4f, sy + 1f, 12f, 1.2f)
                    }
                    '#' -> {
                        shapes.setColor(0.02f, 0.03f, 0.08f, 0.55f)
                        shapes.ellipse(sx - 10f, sy - 8f, 20f, 9f, 16)
                    }
                    'H' -> {
                        shapes.setColor(0.08f, 0.28f, 0.24f, 0.55f)
                        shapes.ellipse(sx - 11f, sy - 8f, 22f, 12f, 20)
                    }
                    'F' -> {
                        shapes.setColor(0.12f, 0.55f, 0.90f, 0.28f)
                        shapes.ellipse(sx - 12f, sy - 10f, 24f, 20f, 24)
                    }
                    'S' -> {
                        shapes.setColor(0.07f, 0.14f, 0.28f, 0.95f)
                        shapes.rect(sx - TILE * 0.48f, sy - TILE * 0.48f, TILE * 0.96f, TILE * 0.96f)
                        shapes.setColor(0.98f, 0.78f, 0.26f, 0.85f)
                        shapes.rect(sx - TILE * 0.44f, sy + TILE * 0.32f, TILE * 0.88f, 2.2f)
                    }
                    'B' -> {
                        shapes.setColor(0.09f, 0.13f, 0.24f, 0.92f)
                        shapes.rect(sx - TILE * 0.49f, sy - TILE * 0.49f, TILE * 0.98f, TILE * 0.98f)
                        shapes.setColor(0.35f, 0.72f, 0.96f, 0.28f)
                        shapes.rect(sx - 6f, sy - 4f, 12f, 8f)
                    }
                    'g' -> {
                        shapes.setColor(0.10f, 0.12f, 0.25f, 0.90f)
                        shapes.rect(sx - TILE * 0.45f, sy - TILE * 0.45f, TILE * 0.90f, TILE * 0.90f)
                    }
                }
            }
        }

        // 刷怪区地标（普通浅青圈 / 精英红金光环），无论是否有底图都轻绘以便识别
        for (z in layout.spawns) {
            if (!hasSpawnAt(z)) continue
            val zx = x(z.rect.x + (z.rect.w - 1) * 0.5f)
            val zy = y(z.rect.y + (z.rect.h - 1) * 0.5f)
            if (zx !in -40f..310f || zy !in 30f..470f) continue
            val pulse = 0.55f + 0.35f * sin(time * 3.8f)
            if (z.elite) {
                shapes.setColor(0.96f, 0.28f, 0.24f, 0.26f * pulse)
                shapes.ellipse(zx - 17f, zy - 9f, 34f, 18f, 28)
            } else {
                shapes.setColor(0.28f, 0.82f, 0.74f, 0.18f * pulse)
                shapes.ellipse(zx - 12f, zy - 7f, 24f, 14f, 24)
            }
        }

        // 预留传送台 R
        for (pad in layout.reservedPads) {
            val px1 = x(pad.at.x.toFloat())
            val py1 = y(pad.at.y.toFloat())
            if (px1 !in -30f..300f || py1 !in 30f..470f) continue
            shapes.setColor(0.22f, 0.26f, 0.38f, 0.68f)
            shapes.circle(px1, py1, 9f, 20)
            shapes.setColor(0.45f, 0.52f, 0.70f, 0.35f)
            shapes.circle(px1, py1, 6f, 16)
        }

        // 传送阵 P（始终叠加发光环，确保触控点一眼看清）
        for (p in layout.portals) {
            val px1 = x(p.x.toFloat())
            val py1 = y(p.y.toFloat())
            if (px1 !in -30f..300f || py1 !in 30f..470f) continue
            val pulse = 0.72f + 0.28f * sin(time * 4.2f + p.x)
            shapes.setColor(0.24f, 0.86f, 1f, 0.35f * pulse)
            shapes.circle(px1, py1, 11.5f, 24)
            shapes.setColor(0.98f, 0.82f, 0.32f, 0.78f * pulse)
            shapes.circle(px1, py1, 7.5f, 20)
            shapes.setColor(0.08f, 0.16f, 0.32f, 0.92f)
            shapes.circle(px1, py1, 4.2f, 16)
        }

        // 大厦门口 D
        listOfNotNull(layout.building, layout.assoc).forEach { b ->
            val dx = x(b.door.x.toFloat())
            val dy = y(b.door.y.toFloat())
            if (dx in -30f..300f && dy in 30f..470f) {
                shapes.setColor(0.98f, 0.76f, 0.24f, 0.42f)
                shapes.ellipse(dx - 11f, dy - 6f, 22f, 12f, 24)
            }
        }

        // 副本入口 G（按状态高亮：已通关青绿 / 可挑战琥珀 / 剧情未到灰紫）
        for (g in layout.gates) {
            val gx = x(g.at.x.toFloat())
            val gy = y(g.at.y.toFloat())
            if (gx !in -40f..310f || gy !in 30f..470f) continue
            val st = dungeonStatus(g.dungeon)
            val (r, gr, bCol) = when (st) {
                Dungeons.Status.CLEARED -> Triple(0.28f, 0.92f, 0.68f)
                Dungeons.Status.READY -> Triple(0.98f, 0.76f, 0.24f)
                Dungeons.Status.STORY_LOCKED -> Triple(0.55f, 0.58f, 0.70f)
            }
            val wScale = if (g.big) 1.35f else 1f
            shapes.setColor(r, gr, bCol, 0.34f)
            shapes.ellipse(gx - 12f * wScale, gy - 7f, 24f * wScale, 14f, 24)
            shapes.setColor(r, gr, bCol, 0.88f)
            shapes.rectLine(gx - 9f * wScale, gy + 10f, gx + 9f * wScale, gy + 10f, if (g.big) 3f else 2f)
        }

        // 第二阶段（全地图 HD-2D 扩展）：接触阴影 + 阵营化斜俯视暖光/冷影层次（零每帧贴图/FBO 分配）
        if (hd2dActive && qualityTier.enableContactShadows) {
            for (row in rMin..rMax) for (col in cMin..cMax) {
                if (layout.tile(col, row) == '#') {
                    val shadow = Hd2dSceneRules.contactShadow(
                        x(col.toFloat()),
                        y(row.toFloat()) - 5f,
                        22f,
                        10f,
                        profile.shadowAlpha
                    )
                    shapes.setColor(0.02f, 0.04f, 0.10f, shadow.alpha)
                    shapes.ellipse(shadow.x, shadow.y, shadow.width, shadow.height, 18)
                }
            }
            if (Hd2dSceneRules.isHd2dSampleMap(layout.id)) {
                val fountainShadow = Hd2dSceneRules.contactShadow(x(14.5f), y(19.5f) - 14f, 72f, 26f, 0.28f)
                shapes.setColor(0.02f, 0.05f, 0.12f, fountainShadow.alpha)
                shapes.ellipse(fountainShadow.x, fountainShadow.y, fountainShadow.width, fountainShadow.height, 28)
            }

            listOfNotNull(layout.building, layout.assoc).forEach { b ->
                val bx = x(b.door.x.toFloat())
                val by = y(b.door.y.toFloat())
                if (bx in -90f..360f && by in -60f..540f) {
                    val bShadow = Hd2dSceneRules.contactShadow(
                        bx,
                        by + 2f,
                        b.rect.w * TILE * 0.96f,
                        16f,
                        (profile.shadowAlpha - 0.04f).coerceAtLeast(0.18f)
                    )
                    shapes.setColor(0.02f, 0.04f, 0.11f, bShadow.alpha)
                    shapes.ellipse(bShadow.x, bShadow.y, bShadow.width, bShadow.height, 24)
                }
            }
        }
        if (hd2dActive && qualityTier.enableObliqueLighting) {
            val shimmer = profile.obliqueLightAlpha + 0.02f * sin(time * 2.1f)
            if (Hd2dSceneRules.isHd2dSampleMap(layout.id)) {
                shapes.setColor(profile.obliqueLightR, profile.obliqueLightG, profile.obliqueLightB, shimmer)
                shapes.ellipse(x(14.5f) - 48f, y(19.5f) - 24f, 96f, 48f, 28)
            } else {
                val cxMap = x(layout.entry.x.toFloat())
                val cyMap = y(layout.entry.y.toFloat())
                if (cxMap in -60f..330f && cyMap in -40f..520f) {
                    shapes.setColor(profile.obliqueLightR, profile.obliqueLightG, profile.obliqueLightB, shimmer)
                    shapes.ellipse(cxMap - 42f, cyMap - 21f, 84f, 42f, 24)
                }
            }
            listOfNotNull(layout.building, layout.assoc).forEach { b ->
                val dx = x(b.door.x.toFloat())
                val dy = y(b.door.y.toFloat())
                if (dx in -40f..310f && dy in 20f..480f) {
                    shapes.setColor(profile.doorGlowR, profile.doorGlowG, profile.doorGlowB, profile.doorGlowAlpha)
                    shapes.ellipse(dx - 18f, dy - 9f, 36f, 18f, 24)
                }
            }
        }

        shapes.end()

        batch.begin()
        val hd2dTrunkTex = if (hd2dActive) {
            loadFirstHd2dProp(Hd2dSceneRules.treeTrunkCandidates(layout.id, node.branch))
        } else null
        if (hd2dTrunkTex != null) {
            for (row in rMin..rMax) for (col in cMin..cMax) {
                if (layout.tile(col, row) != '#') continue
                val sx = x(col.toFloat())
                val sy = y(row.toFloat())
                batch.color = Color.WHITE
                batch.draw(hd2dTrunkTex, sx - 16f, sy - 10f, 32f, 32f)
            }
        }
        if (customBg == null) {
            val outdoorTrees = profile.organicCanopyFallback ||
                layout.id in setOf("alibaba", "ant", "xiaomi", "moonshot")
            for (row in rMin..rMax) for (col in cMin..cMax) {
                val sx = x(col.toFloat())
                val sy = y(row.toFloat())
                when (layout.tile(col, row)) {
                    '#' -> {
                        if (hd2dActive && qualityTier.enableCanopyFade &&
                            Hd2dSceneRules.isCanopyInFrontOfPlayer(py, row.toFloat())
                        ) {
                            // 南侧前景树冠延后到角色之后绘制，实现真实前景遮挡与平滑淡出
                        } else {
                            val sprite = if (outdoorTrees) {
                                val k = (col * 17 + row * 23) % 5
                                art.cell("objects", if (k == 0) 3 else 1)
                            } else {
                                art.cell("objects", 4)
                            }
                            art.paint(sprite, sx, sy - 6f, 26f, 24f)
                        }
                    }
                    'H' -> art.paint(art.cell("objects", 2), sx, sy - 4f, 28f, 26f)
                    'F' -> if (layout.id != WorldTree.PLAZA && (col + row) % 3 == 0) {
                        art.paint(art.cell("objects", 5), sx, sy - 6f, 26f, 24f)
                    }
                }
            }
            if (layout.id == WorldTree.PLAZA) {
                // 广场中心大喷泉
                art.paint(art.cell("objects", 0), x(14.5f), y(19.5f) - 18f, 76f, 76f)
            }
            layout.camp?.let { camp ->
                if (camp.x in cMin..cMax && camp.y in rMin..rMax) {
                    art.paint(art.cell("objects", 2), x(camp.x.toFloat()), y(camp.y.toFloat()) - 4f, 28f, 26f)
                }
            }
        }

        // 主线大厦 & 协会外观（优先加载 art/world/building/<id>/outside.png）
        fun drawBuildingArt(id: String, b: Building) {
            val dx = x(b.door.x.toFloat())
            val dy = y(b.door.y.toFloat())
            if (dx !in -90f..360f || dy !in -80f..560f) return
            val eavesAlpha = if (hd2dActive && qualityTier.enableCanopyFade) {
                val under = Hd2dSceneRules.isPlayerUnderBuildingEaves(
                    px, py, b.door.x, b.door.y, b.rect.x, b.rect.y, b.rect.w, b.rect.h
                )
                val next = Hd2dSceneRules.stepOcclusionFade(
                    eavesFades[id] ?: Hd2dSceneRules.OcclusionFadeState(),
                    occluded = under,
                    dtSec = dt
                )
                if (next.alpha >= 1f && next.recoveryTimerSec == 0f) eavesFades.remove(id) else eavesFades[id] = next
                next.alpha
            } else 1f
            val customExt = loadOptional(exteriorTextures, "art/world/building/$id/outside")
            if (customExt != null) {
                val w = b.rect.w * TILE * 1.1f
                val h = b.rect.h * TILE * 1.2f
                batch.setColor(1f, 1f, 1f, eavesAlpha)
                batch.draw(customExt, x(b.rect.x.toFloat()) - TILE * 0.5f, y((b.rect.y + b.rect.h - 1).toFloat()) - 4f, w, h)
                batch.color = Color.WHITE
                return
            }
            val legacyKey = when (id) {
                "association" -> "assoc"
                "xhq" -> "hq"
                else -> id
            }
            val idx = legacyLandmarks.indexOf(legacyKey)
            if (idx >= 0) {
                val width = b.rect.w * TILE * 0.96f
                if (id == "xhq") batch.setColor(0.86f, 0.88f, 1.0f, eavesAlpha)
                else batch.setColor(1f, 1f, 1f, eavesAlpha)
                art.paint(art.cell("landmarks", idx), dx, dy + 2f, width, width)
                batch.color = Color.WHITE
            }
        }
        // 正式底图已经按门的位置画好建筑，备用贴图只在无底图时绘制。
        if (customBg == null) {
            layout.assoc?.let { drawBuildingArt("association", it) }
            layout.building?.let { drawBuildingArt(layout.id, it) }
        }

        // 副本入口站着对应 AI 娘缩略像，提示里面是谁
        for (g in layout.gates) {
            val gx = x(g.at.x.toFloat())
            val gy = y(g.at.y.toFloat())
            if (gx !in -30f..300f || gy !in 20f..470f) continue
            val bob = sin(time * 3.2f + g.at.x) * 1.5f
            art.paint(art.field(g.dungeon), gx, gy + 11f + bob, if (g.big) 32f else 25f, 26f)
        }

        batch.end()
    }

    /**
     * 第二阶段全地图 HD-2D 前景遮挡层：在 Y 排序角色之后绘制南侧树冠与建筑/协会屋檐，
     * 当玩家行至树冠/屋檐后方时按 120ms 平滑淡出至 30% 不透明度（离开 100ms 后恢复）。
     */
    fun drawForegroundCanopy(
        batch: SpriteBatch,
        art: ArtBook,
        layout: MapLayout,
        node: RegionNode,
        px: Float,
        py: Float
    ) {
        if (!Hd2dSceneRules.isHd2dEnabled(layout.id) || !qualityTier.enableCanopyFade) return
        val hasCustomBg = mapTexture(layout.id) != null
        val canopyTex = loadFirstHd2dProp(Hd2dSceneRules.treeCanopyCandidates(layout.id, node.branch))
        val assocEavesTex = layout.assoc?.let {
            loadFirstHd2dProp(Hd2dSceneRules.buildingEavesCandidates("association", layout.id, node.branch))
        }
        val buildingEavesTex = layout.building?.let {
            loadFirstHd2dProp(Hd2dSceneRules.buildingEavesCandidates(layout.id, layout.id, node.branch))
        }
        val hasAnyEaves = assocEavesTex != null || buildingEavesTex != null
        if (!Hd2dSceneRules.shouldDrawForegroundLayer(hasCustomBg, canopyTex != null, hasAnyEaves)) return

        val cMin = max(0, cx.toInt() - 8)
        val cMax = min(layout.w - 1, cx.toInt() + 8)
        val rMin = max(0, cy.toInt() - 12)
        val rMax = min(layout.h - 1, cy.toInt() + 12)
        val profile = Hd2dSceneRules.profileForBranch(node.branch)
        val outdoorTrees = profile.organicCanopyFallback ||
            layout.id in setOf("alibaba", "ant", "xiaomi", "moonshot")

        batch.begin()
        if (canopyTex != null || !hasCustomBg) {
            for (row in rMin..rMax) {
                if (!Hd2dSceneRules.isCanopyInFrontOfPlayer(py, row.toFloat())) continue
                for (col in cMin..cMax) {
                    if (layout.tile(col, row) != '#') continue
                    val sx = x(col.toFloat())
                    val sy = y(row.toFloat())
                    val key = (col.toLong() shl 32) or (row.toLong() and 0xffffffffL)
                    val occluded = Hd2dSceneRules.isPlayerOccludedByCanopy(px, py, col.toFloat(), row.toFloat())
                    val nextFade = Hd2dSceneRules.stepOcclusionFade(
                        canopyFades[key] ?: Hd2dSceneRules.OcclusionFadeState(),
                        occluded = occluded,
                        dtSec = lastDt
                    )
                    if (nextFade.alpha >= 1f && nextFade.recoveryTimerSec == 0f) {
                        canopyFades.remove(key)
                    } else {
                        canopyFades[key] = nextFade
                    }
                    batch.setColor(1f, 1f, 1f, nextFade.alpha)
                    if (canopyTex != null) {
                        batch.draw(canopyTex, sx - 18f, sy - 6f, 36f, 36f)
                    } else {
                        val sprite = if (outdoorTrees) {
                            val k = (col * 17 + row * 23) % 5
                            art.cell("objects", if (k == 0) 3 else 1)
                        } else {
                            art.cell("objects", 4)
                        }
                        art.paint(sprite, sx, sy - 6f, 26f, 24f)
                    }
                    batch.color = Color.WHITE
                }
            }
        }

        fun drawEavesOverlay(fadeKey: String, b: Building, eavesTex: Texture) {
            val dx = x(b.door.x.toFloat())
            val dy = y(b.door.y.toFloat())
            if (dx !in -90f..360f || dy !in -80f..560f) return
            val under = Hd2dSceneRules.isPlayerUnderBuildingEaves(
                px, py, b.door.x, b.door.y, b.rect.x, b.rect.y, b.rect.w, b.rect.h
            )
            val next = Hd2dSceneRules.stepOcclusionFade(
                eavesFades[fadeKey] ?: Hd2dSceneRules.OcclusionFadeState(),
                occluded = under,
                dtSec = lastDt
            )
            if (next.alpha >= 1f && next.recoveryTimerSec == 0f) {
                eavesFades.remove(fadeKey)
            } else {
                eavesFades[fadeKey] = next
            }
            val eavesW = b.rect.w * TILE * 1.08f
            val eavesH = eavesW * 0.5f
            batch.setColor(1f, 1f, 1f, next.alpha)
            batch.draw(eavesTex, dx - eavesW * 0.5f, dy + 2f, eavesW, eavesH)
            batch.color = Color.WHITE
        }

        if (assocEavesTex != null) {
            layout.assoc?.let { drawEavesOverlay("association", it, assocEavesTex) }
        }
        if (buildingEavesTex != null) {
            layout.building?.let { drawEavesOverlay(layout.id, it, buildingEavesTex) }
        }
        batch.end()
    }

    override fun dispose() {
        paving?.texture?.dispose()
        paving = null
        mapTextures.values.filterNotNull().forEach { it.dispose() }
        mapTextures.clear()
        exteriorTextures.values.filterNotNull().forEach { it.dispose() }
        exteriorTextures.clear()
        hd2dMapTextures.values.filterNotNull().forEach { it.dispose() }
        hd2dMapTextures.clear()
        hd2dSharedTextures.values.filterNotNull().forEach { it.dispose() }
        hd2dSharedTextures.clear()
        hd2dActorTextures.values.filterNotNull().forEach { it.dispose() }
        hd2dActorTextures.clear()
        actorLru.clear()
        canopyFades.clear()
        eavesFades.clear()
    }
}

package com.aitrainer.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.utils.Disposable
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * T63 通用粒子、烟尘、法阵图集索引（particles / dust / runes）与 7 套动作模板法阵映射。
 * 纯数据无 GL 依赖，供单测直接覆盖。
 */
internal object VfxAtlas {
    enum class Sheet(val png: String, val keysTxt: String, val cols: Int, val rows: Int, val additive: Boolean) {
        PARTICLES("art/vfx/particles.png", "art/vfx/particles.keys.txt", 4, 4, true),
        DUST("art/vfx/dust.png", "art/vfx/dust.keys.txt", 4, 1, false),
        RUNES("art/vfx/runes.png", "art/vfx/runes.keys.txt", 4, 4, true)
    }

    private val INDEX_PREFIX = Regex("""^\d+\s+""")

    fun parseKeys(raw: String): List<String> = raw
        .lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("#") }
        .map { it.replace(INDEX_PREFIX, "").trim() }
        .toList()

    /** M1–M7 七套动作模板对应 runes.png 的法阵键名。 */
    fun runeFor(motion: Staging.Motion): String = when (motion) {
        Staging.Motion.dash -> "circle-m1-dash"
        Staging.Motion.chant -> "circle-m2-chant"
        Staging.Motion.summon -> "circle-m3-summon"
        Staging.Motion.slam -> "circle-m4-slam"
        Staging.Motion.sweep -> "circle-m5-sweep"
        Staging.Motion.hex -> "circle-m6-hex"
        Staging.Motion.ward -> "circle-m7-ward"
    }

    /** 治疗/复活/护盾替换为 particles.png 新图。 */
    fun markOverride(mark: String): String? = when (mark) {
        "heal" -> "heal"
        "phoenix" -> "revive-pillar"
        "shield" -> "shield-bubble"
        else -> null
    }
}

/**
 * 固定容量对象池（零每帧分配），确保低端机高并发出招不抖动、不掉帧；
 * soft 模式自动将发射数量减半。
 */
internal class VfxParticlePool(val capacity: Int = 96) {
    class Particle {
        var active = false
        var sheet = VfxAtlas.Sheet.PARTICLES
        var key = ""
        var x = 0f
        var y = 0f
        var vx = 0f
        var vy = 0f
        var gravity = 0f
        var rot = 0f
        var vRot = 0f
        var size0 = 10f
        var size1 = 10f
        var age = 0f
        var life = 0.5f
        var alpha = 1f
        var r = 1f
        var g = 1f
        var b = 1f
    }

    val items: Array<Particle> = Array(capacity) { Particle() }
    private var cursor = 0
    var onDownImpact: ((x: Float, y: Float, soft: Boolean) -> Unit)? = null

    val activeCount: Int get() = items.count { it.active }

    fun emitCount(base: Int, soft: Boolean): Int = if (soft) max(1, base / 2) else base

    fun emit(
        sheet: VfxAtlas.Sheet,
        key: String,
        x: Float,
        y: Float,
        vx: Float = 0f,
        vy: Float = 0f,
        gravity: Float = 0f,
        rot: Float = 0f,
        vRot: Float = 0f,
        size0: Float = 16f,
        size1: Float = 24f,
        life: Float = 0.45f,
        alpha: Float = 0.9f,
        r: Float = 1f,
        g: Float = 1f,
        b: Float = 1f
    ) {
        var slot: Particle? = null
        for (i in 0 until capacity) {
            val idx = (cursor + i) % capacity
            if (!items[idx].active) {
                slot = items[idx]
                cursor = (idx + 1) % capacity
                break
            }
        }
        val p = slot ?: items[cursor].also { cursor = (cursor + 1) % capacity }
        p.active = true
        p.sheet = sheet
        p.key = key
        p.x = x
        p.y = y
        p.vx = vx
        p.vy = vy
        p.gravity = gravity
        p.rot = rot
        p.vRot = vRot
        p.size0 = size0
        p.size1 = size1
        p.age = 0f
        p.life = max(0.05f, life)
        p.alpha = alpha
        p.r = r
        p.g = g
        p.b = b
    }

    fun update(dt: Float) {
        if (dt <= 0f) return
        for (p in items) {
            if (!p.active) continue
            p.age += dt
            if (p.age >= p.life) {
                p.active = false
                continue
            }
            p.vy += p.gravity * dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.rot += p.vRot * dt
        }
    }

    fun emitHitBurst(x: Float, y: Float, r: Float, g: Float, b: Float, soft: Boolean) {
        emit(VfxAtlas.Sheet.PARTICLES, "hit-spark-burst", x, y, size0 = 26f, size1 = 68f, life = 0.28f, alpha = 0.95f, r = r, g = g, b = b)
        val n = emitCount(4, soft)
        for (i in 0 until n) {
            val ang = i * (6.28318f / n) + 0.35f
            val spd = 42f + (i % 2) * 24f
            emit(
                VfxAtlas.Sheet.PARTICLES, "hit-spark-stars",
                x, y,
                vx = cos(ang) * spd, vy = sin(ang) * spd, gravity = -36f,
                rot = ang * 57.2958f, vRot = 140f,
                size0 = 14f, size1 = 22f, life = 0.36f, alpha = 0.88f, r = 1f, g = 0.96f, b = 0.82f
            )
        }
    }

    fun emitDashDust(x: Float, y: Float, dir: Float, soft: Boolean) {
        val n = emitCount(3, soft)
        for (i in 0 until n) {
            emit(
                VfxAtlas.Sheet.DUST, "dust-dash",
                x - dir * (6f + i * 7f), y + 4f + (i % 2) * 4f,
                vx = -dir * (18f + i * 10f), vy = 10f + i * 5f,
                size0 = 18f, size1 = 36f, life = 0.38f, alpha = 0.62f
            )
        }
    }

    fun emitSlamLand(x: Float, y: Float, soft: Boolean) {
        emit(VfxAtlas.Sheet.PARTICLES, "land-ring", x, y + 6f, size0 = 32f, size1 = 92f, life = 0.36f, alpha = 0.88f, r = 1f, g = 0.9f, b = 0.7f)
        val n = emitCount(2, soft)
        for (i in 0 until n) {
            val side = if (i % 2 == 0) -1f else 1f
            emit(
                VfxAtlas.Sheet.DUST, "dust-ring",
                x + side * 8f, y + 8f,
                vx = side * 16f, vy = 6f,
                size0 = 30f, size1 = 64f, life = 0.44f, alpha = 0.66f
            )
        }
    }

    /** C1 倒下演出配套冲击 + 烟尘。 */
    fun emitDownImpact(x: Float, y: Float, soft: Boolean) {
        emit(VfxAtlas.Sheet.PARTICLES, "down-impact", x, y + 10f, size0 = 34f, size1 = 98f, life = 0.42f, alpha = 0.92f)
        emit(VfxAtlas.Sheet.DUST, "dust-down", x, y + 12f, vy = 8f, size0 = 38f, size1 = 78f, life = 0.56f, alpha = 0.72f)
        if (!soft) {
            emit(VfxAtlas.Sheet.DUST, "smoke-fade", x - 10f, y + 18f, vx = -10f, vy = 20f, size0 = 26f, size1 = 56f, life = 0.64f, alpha = 0.52f)
            emit(VfxAtlas.Sheet.DUST, "smoke-fade", x + 10f, y + 16f, vx = 10f, vy = 22f, size0 = 26f, size1 = 58f, life = 0.68f, alpha = 0.50f)
        }
        onDownImpact?.invoke(x, y, soft)
    }

    fun clear() {
        for (p in items) p.active = false
        cursor = 0
    }
}

/**
 * T63 图集渲染器：按需加载 particles / dust / runes 并切片缓存；
 * dust 使用透明普通混合，particles / runes 使用加色混合。缺图安全跳过。
 */
internal class VfxEmitter : Disposable {
    private val textures = mutableMapOf<VfxAtlas.Sheet, Texture?>()
    private val regions = mutableMapOf<Pair<VfxAtlas.Sheet, String>, TextureRegion>()
    private val failed = mutableSetOf<VfxAtlas.Sheet>()

    private fun ensureSheet(sheet: VfxAtlas.Sheet): Boolean {
        if (sheet in failed) return false
        if (sheet in textures) return textures[sheet] != null
        return try {
            val png = Gdx.files?.internal(sheet.png)
            val txt = Gdx.files?.internal(sheet.keysTxt)
            if (png == null || txt == null || !png.exists() || !txt.exists()) {
                failed += sheet
                textures[sheet] = null
                false
            } else {
                val tex = Texture(png).apply { setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear) }
                textures[sheet] = tex
                val cw = tex.width / sheet.cols
                val ch = tex.height / sheet.rows
                VfxAtlas.parseKeys(txt.readString("UTF-8")).forEachIndexed { idx, key ->
                    if (key == "empty" || key == "(empty)") return@forEachIndexed
                    val c = idx % sheet.cols
                    val r = idx / sheet.cols
                    if (r < sheet.rows) {
                        regions[sheet to key] = TextureRegion(tex, c * cw + 2, r * ch + 2, cw - 4, ch - 4)
                    }
                }
                true
            }
        } catch (_: Throwable) {
            failed += sheet
            textures[sheet] = null
            false
        }
    }

    fun region(sheet: VfxAtlas.Sheet, key: String): TextureRegion? {
        if (!ensureSheet(sheet)) return null
        return regions[sheet to key]
    }

    fun drawRune(batch: SpriteBatch, motion: Staging.Motion, x: Float, y: Float, h: Float, t: Float, soft: Boolean) {
        val reg = region(VfxAtlas.Sheet.RUNES, VfxAtlas.runeFor(motion)) ?: return
        val pulse = sin((t / 0.8f).coerceIn(0f, 1f) * 3.14159f)
        val alpha = pulse * (if (soft) 0.56f else 0.84f)
        if (alpha <= 0.01f) return
        val w = h * 0.92f
        val lh = h * 0.30f
        val oldShader = batch.shader
        val oldColor = batch.packedColor
        val src = batch.blendSrcFunc
        val dst = batch.blendDstFunc
        val sa = batch.blendSrcFuncAlpha
        val da = batch.blendDstFuncAlpha
        batch.shader = null
        batch.setBlendFunctionSeparate(GL20.GL_SRC_ALPHA, GL20.GL_ONE, GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA)
        batch.begin()
        batch.setColor(1f, 1f, 1f, alpha)
        batch.draw(reg, x - w * 0.5f, y - lh * 0.42f, w * 0.5f, lh * 0.5f, w, lh, 1f, 1f, t * 22f)
        // 手边汇聚 spark-dot / photon-stream
        val converge = region(VfxAtlas.Sheet.PARTICLES, if (soft) "spark-dot" else "photon-stream")
        if (converge != null) {
            val count = if (soft) 3 else 6
            val handY = y + h * 0.48f
            for (i in 0 until count) {
                val u = ((t * 2.2f + i / count.toFloat()) % 1f)
                val rad = (1f - u) * h * 0.34f
                val ang = u * 4.5f + i * (6.28318f / count)
                val sz = (12f + (1f - u) * 14f)
                batch.setColor(1f, 0.95f, 0.85f, alpha * (1f - u * 0.4f))
                batch.draw(converge, x + cos(ang) * rad - sz * 0.5f, handY + sin(ang) * rad * 0.6f - sz * 0.5f, sz, sz)
            }
        }
        batch.end()
        batch.packedColor = oldColor
        batch.shader = oldShader
        batch.setBlendFunctionSeparate(src, dst, sa, da)
    }

    fun drawAwakenAura(batch: SpriteBatch, x: Float, y: Float, h: Float, t: Float, soft: Boolean) {
        val reg = region(VfxAtlas.Sheet.PARTICLES, "awaken-aura") ?: return
        val alpha = (0.58f + 0.22f * sin(t * 5.2f)) * (if (soft) 0.72f else 1f)
        val size = h * 1.18f
        val oldShader = batch.shader
        val oldColor = batch.packedColor
        val src = batch.blendSrcFunc
        val dst = batch.blendDstFunc
        val sa = batch.blendSrcFuncAlpha
        val da = batch.blendDstFuncAlpha
        batch.shader = null
        batch.setBlendFunctionSeparate(GL20.GL_SRC_ALPHA, GL20.GL_ONE, GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA)
        batch.begin()
        batch.setColor(1f, 0.90f, 0.58f, alpha)
        batch.draw(reg, x - size * 0.5f, y - size * 0.08f, size, size)
        batch.end()
        batch.packedColor = oldColor
        batch.shader = oldShader
        batch.setBlendFunctionSeparate(src, dst, sa, da)
    }

    /** 渲染状态标记（heal / revive-pillar / shield-bubble），返回 true 表示已用新图画出。 */
    fun drawMark(batch: SpriteBatch, mark: String, x: Float, y: Float, size: Float, alpha: Float): Boolean {
        val key = VfxAtlas.markOverride(mark) ?: return false
        val reg = region(VfxAtlas.Sheet.PARTICLES, key) ?: return false
        val oldShader = batch.shader
        val oldColor = batch.packedColor
        val src = batch.blendSrcFunc
        val dst = batch.blendDstFunc
        val sa = batch.blendSrcFuncAlpha
        val da = batch.blendDstFuncAlpha
        batch.flush()
        batch.shader = null
        batch.setBlendFunctionSeparate(GL20.GL_SRC_ALPHA, GL20.GL_ONE, GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA)
        batch.setColor(1f, 1f, 1f, alpha.coerceIn(0f, 1f))
        val h = if (key == "revive-pillar") size * 1.55f else size
        batch.draw(reg, x - size * 0.5f, y - h * 0.5f, size, h)
        batch.flush()
        batch.packedColor = oldColor
        batch.shader = oldShader
        batch.setBlendFunctionSeparate(src, dst, sa, da)
        return true
    }

    fun drawPool(batch: SpriteBatch, pool: VfxParticlePool) {
        if (pool.activeCount == 0) return
        val oldShader = batch.shader
        val oldColor = batch.packedColor
        val src = batch.blendSrcFunc
        val dst = batch.blendDstFunc
        val sa = batch.blendSrcFuncAlpha
        val da = batch.blendDstFuncAlpha
        batch.shader = null
        for (passAdditive in listOf(false, true)) {
            var started = false
            for (p in pool.items) {
                if (!p.active || p.sheet.additive != passAdditive) continue
                val reg = region(p.sheet, p.key) ?: continue
                if (!started) {
                    if (passAdditive) {
                        batch.setBlendFunctionSeparate(GL20.GL_SRC_ALPHA, GL20.GL_ONE, GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA)
                    } else {
                        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
                    }
                    batch.begin()
                    started = true
                }
                val u = (p.age / p.life).coerceIn(0f, 1f)
                val sz = p.size0 + (p.size1 - p.size0) * u
                val fade = (1f - u * u) * p.alpha
                batch.setColor(p.r, p.g, p.b, fade.coerceIn(0f, 1f))
                batch.draw(reg, p.x - sz * 0.5f, p.y - sz * 0.5f, sz * 0.5f, sz * 0.5f, sz, sz, 1f, 1f, p.rot)
            }
            if (started) batch.end()
        }
        batch.packedColor = oldColor
        batch.shader = oldShader
        batch.setBlendFunctionSeparate(src, dst, sa, da)
    }

    override fun dispose() {
        textures.values.filterNotNull().forEach { it.dispose() }
        textures.clear()
        regions.clear()
        failed.clear()
    }
}

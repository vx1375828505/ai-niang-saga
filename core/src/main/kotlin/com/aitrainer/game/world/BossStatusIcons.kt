package com.aitrainer.game.world

import com.aitrainer.game.Hud
import com.aitrainer.game.battle.BattleEngine
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.utils.Disposable
import kotlin.math.PI
import kotlin.math.sin

/**
 * T66 老板机制状态图标（12 枚）映射、布局、点击命中与触发闪烁计算。
 * 纯逻辑无 GL 依赖，供单测直接覆盖；绘制由 [BossStatusRenderer] 承担。
 */
internal object BossStatusIcons {
    const val CAPITAL = "capital"
    const val FLASH_DURATION = 0.85f
    const val TIP_DURATION = 3.8f

    val ICON_ASSETS: Map<String, String> = linkedMapOf(
        BattleEngine.DRAIN to "art/world/ui/status/status-lifesteal.png",
        BattleEngine.THORNS to "art/world/ui/status/status-reflect.png",
        BattleEngine.REGEN to "art/world/ui/status/status-regen.png",
        "viral" to "art/world/ui/status/status-ramp-atk.png",
        "statute" to "art/world/ui/status/status-lawsuit-debuff.png",
        "busy" to "art/world/ui/status/status-server-busy.png",
        BattleEngine.FICKLE to "art/world/ui/status/status-random-ult.png",
        BattleEngine.FORTRESS to "art/world/ui/status/status-shield-cycle.png",
        BattleEngine.ENRAGE to "art/world/ui/status/status-enrage.png",
        CAPITAL to "art/world/ui/status/status-awaken.png",
        "distill" to "art/world/ui/status/status-distill-mark.png",
        "comeback" to "art/world/ui/status/status-phase2.png"
    )

    data class Slot(val mech: String, val x: Float, val y: Float, val size: Float) {
        val cx: Float get() = x + size * 0.5f
        val cy: Float get() = y + size * 0.5f
    }

    fun assetOf(mech: String?): String? = mech?.let { ICON_ASSETS[it] }

    /** 当前老板血条旁需要显示的机制图标列表；20% 市值觉醒后追加 [CAPITAL]（不重复）。 */
    fun activeMechs(bossMech: String?, capitalAwakened: Boolean): List<String> {
        val list = mutableListOf<String>()
        if (bossMech != null && bossMech in ICON_ASSETS) list += bossMech
        if (capitalAwakened && CAPITAL !in list) list += CAPITAL
        return list
    }

    /** 紧靠老板血条胶囊（x=9..133, y=barTopY..barTopY+35）右侧排列图标。 */
    fun layout(bossMech: String?, capitalAwakened: Boolean, barTopY: Float): List<Slot> {
        val size = 22f
        val y = barTopY + 6.5f
        return activeMechs(bossMech, capitalAwakened).mapIndexed { i, mech ->
            Slot(mech, x = 138f + i * 25f, y = y, size = size)
        }
    }

    /** 点击命中检测（含 3px 触控容差），未命中返回 null。 */
    fun hitTest(bossMech: String?, capitalAwakened: Boolean, barTopY: Float, tx: Float, ty: Float): String? {
        val pad = 3f
        return layout(bossMech, capitalAwakened, barTopY).firstOrNull { s ->
            tx in (s.x - pad)..(s.x + s.size + pad) && ty in (s.y - pad)..(s.y + s.size + pad)
        }?.mech
    }

    /** 机制触发闪烁时的缩放倍率；关闭动效或未闪烁时恒为 1.0。 */
    fun flashScale(flashT: Float, motion: Boolean): Float {
        if (!motion || flashT <= 0f) return 1f
        val p = (flashT / FLASH_DURATION).coerceIn(0f, 1f)
        return 1f + 0.18f * sin(p * PI.toFloat())
    }
}

/**
 * T66 老板机制状态图标渲染器：按需加载缓存贴图，缺图回退金框圆点，支持触发闪烁与说明气泡。
 */
internal class BossStatusRenderer : Disposable {
    private val textures = mutableMapOf<String, Texture?>()

    private fun tex(path: String): Texture? = textures.getOrPut(path) {
        try {
            val fh = Gdx.files?.internal(path) ?: return@getOrPut null
            if (!fh.exists()) null else Texture(fh).also {
                it.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun draw(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        hud: Hud,
        bossMech: String?,
        capitalAwakened: Boolean,
        barTopY: Float,
        flashMech: String?,
        flashT: Float,
        tipMech: String?,
        tipT: Float,
        tipText: String?,
        motion: Boolean
    ) {
        val slots = BossStatusIcons.layout(bossMech, capitalAwakened, barTopY)
        if (slots.isEmpty()) return

        // 1. 触发闪烁光环或缺失贴图兜底圆框
        var needShapes = false
        for (s in slots) {
            val activeFlash = s.mech == flashMech && flashT > 0f
            val path = BossStatusIcons.assetOf(s.mech)
            if (activeFlash || path == null || tex(path) == null) {
                needShapes = true
                break
            }
        }
        if (needShapes) {
            Gdx.gl.glEnable(GL20.GL_BLEND)
            Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
            shapes.begin(ShapeRenderer.ShapeType.Filled)
            for (s in slots) {
                val activeFlash = s.mech == flashMech && flashT > 0f
                val path = BossStatusIcons.assetOf(s.mech)
                if (activeFlash) {
                    val p = (flashT / BossStatusIcons.FLASH_DURATION).coerceIn(0f, 1f)
                    val pulse = sin(p * PI.toFloat()).coerceIn(0f, 1f)
                    shapes.setColor(1f, 0.88f, 0.38f, 0.55f * pulse)
                    shapes.circle(s.cx, s.cy, s.size * 0.62f + 2.5f * pulse, 20)
                }
                if (path == null || tex(path) == null) {
                    shapes.color = hud.amber
                    shapes.circle(s.cx, s.cy, s.size * 0.48f, 16)
                    shapes.color = hud.panel
                    shapes.circle(s.cx, s.cy, s.size * 0.36f, 16)
                }
            }
            shapes.end()
        }

        // 2. 绘制圆形金框状态图标
        batch.begin()
        for (s in slots) {
            val path = BossStatusIcons.assetOf(s.mech) ?: continue
            val t = tex(path) ?: continue
            val activeFlash = s.mech == flashMech && flashT > 0f
            val scale = if (activeFlash) BossStatusIcons.flashScale(flashT, motion) else 1f
            val drawSize = s.size * scale
            batch.color = Color.WHITE
            batch.draw(t, s.cx - drawSize * 0.5f, s.cy - drawSize * 0.5f, drawSize, drawSize)
        }
        batch.color = Color.WHITE
        batch.end()

        // 3. 点击弹出的机制说明气泡
        if (tipMech != null && tipT > 0f && !tipText.isNullOrBlank()) {
            val bx = 12f
            val by = barTopY - 56f
            val bw = 246f
            val bh = 34f
            Gdx.gl.glEnable(GL20.GL_BLEND)
            Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
            shapes.begin(ShapeRenderer.ShapeType.Filled)
            hud.glassPlate(bx, by, bw, bh, hud.amber, hud.glass, 0.90f, 8f)
            shapes.end()
            batch.begin()
            hud.paragraph(tipText, bx + 8f, by + bh - 5f, bw - 16f, bh - 10f, 8.8f, hud.cream)
            batch.end()
        }
    }

    override fun dispose() {
        textures.values.filterNotNull().forEach { it.dispose() }
        textures.clear()
    }
}

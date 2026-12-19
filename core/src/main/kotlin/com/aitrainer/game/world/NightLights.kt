package com.aitrainer.game.world

import kotlin.math.max
import kotlin.math.sin

/**
 * T67 夜景灯光（路灯、暖色窗光、青/粉霓虹招牌光）的纯数据与数学逻辑。
 * 无 GL 依赖，供单测直接覆盖；渲染由 [WeatherOverlay.drawNightLights] 承担。
 */
internal object NightLights {
    enum class Kind(val assetPath: String, val baseAlpha: Float) {
        STREETLIGHT("art/world/night/night-streetlight.png", 0.56f),
        WINDOW_WARM("art/world/night/night-window-warm.png", 0.52f),
        SIGN_CYAN("art/world/night/night-sign-cyan.png", 0.58f),
        SIGN_PINK("art/world/night/night-sign-pink.png", 0.54f)
    }

    data class Light(
        val kind: Kind,
        val col: Float,
        val row: Float,
        val widthTiles: Float,
        val heightTiles: Float,
        val phase: Float,
        val alphaScale: Float = 1f
    )

    /** 基于真实地图格子布局生成夜景光晕点位（重点覆盖 plaza 与 6 座主线大厦门口）。 */
    fun lightsFor(layout: MapLayout): List<Light> {
        val out = mutableListOf<Light>()
        var idx = 0
        fun add(kind: Kind, col: Float, row: Float, w: Float, h: Float, alphaScale: Float = 1f) {
            out += Light(kind, col, row, w, h, phase = idx * 1.17f, alphaScale = alphaScale)
            idx++
        }

        fun addBuildingLights(b: Building) {
            val r = b.rect
            val cx = r.x + (r.w - 1) * 0.5f
            val doorX = b.door.x.toFloat()
            val doorY = b.door.y.toFloat()
            // 门口左右两盏路灯
            add(Kind.STREETLIGHT, doorX - 1.15f, doorY + 0.12f, 2.4f, 2.4f)
            add(Kind.STREETLIGHT, doorX + 1.15f, doorY + 0.12f, 2.4f, 2.4f)
            // 立面两排暖色窗光（横向拉伸成条）
            val winW = max(1.8f, r.w * 0.85f)
            add(Kind.WINDOW_WARM, cx, r.y + r.h * 0.36f, winW, 0.78f, alphaScale = 0.92f)
            add(Kind.WINDOW_WARM, cx, r.y + r.h * 0.66f, winW, 0.78f, alphaScale = 0.88f)
            // 顶部青/粉双色招牌光晕
            add(Kind.SIGN_CYAN, r.x + r.w * 0.25f, r.y + 0.22f, 2.1f, 1.35f)
            add(Kind.SIGN_PINK, r.x + r.w * 0.75f, r.y + 0.22f, 2.1f, 1.35f)
        }

        layout.assoc?.let(::addBuildingLights)
        layout.building?.let(::addBuildingLights)

        layout.board?.let { brd ->
            val cx = brd.rect.x + (brd.rect.w - 1) * 0.5f
            val cy = brd.rect.y + (brd.rect.h - 1) * 0.5f
            add(Kind.SIGN_CYAN, cx, cy, max(2.2f, brd.rect.w * 1.15f), 1.65f, alphaScale = 0.95f)
            add(Kind.STREETLIGHT, brd.use.x.toFloat(), brd.use.y + 0.25f, 2.1f, 2.1f, alphaScale = 0.78f)
        }

        if (layout.id == WorldTree.PLAZA) {
            val ex = layout.entry.x.toFloat()
            val ey = layout.entry.y.toFloat()
            add(Kind.STREETLIGHT, ex - 2.6f, ey - 1.2f, 2.4f, 2.4f, alphaScale = 0.85f)
            add(Kind.STREETLIGHT, ex + 2.6f, ey - 1.2f, 2.4f, 2.4f, alphaScale = 0.85f)
            add(Kind.STREETLIGHT, ex - 2.6f, ey + 2.2f, 2.4f, 2.4f, alphaScale = 0.85f)
            add(Kind.STREETLIGHT, ex + 2.6f, ey + 2.2f, 2.4f, 2.4f, alphaScale = 0.85f)
            add(Kind.SIGN_PINK, ex - 4.2f, ey + 0.4f, 2.2f, 1.4f, alphaScale = 0.68f)
            add(Kind.SIGN_CYAN, ex + 4.2f, ey + 0.4f, 2.2f, 1.4f, alphaScale = 0.68f)
            // 广场主传送口柔和路灯引导
            for (p in layout.portals.take(6)) {
                add(Kind.STREETLIGHT, p.x.toFloat(), p.y.toFloat(), 2.1f, 2.1f, alphaScale = 0.66f)
            }
        }

        for (g in layout.gates) {
            add(Kind.SIGN_PINK, g.at.x.toFloat(), g.at.y - 0.85f, if (g.big) 2.8f else 2.0f, 1.3f, alphaScale = 0.72f)
        }

        return out
    }

    /** 夜晚且非室内时返回 [0.45, 1.0] 强度的夜景光晕系数；白天与室内严格返回 0。 */
    fun nightIntensity(visuals: WeatherVisuals, curBrightness: Float): Float {
        if (visuals.indoorSheltered || visuals.phase != DayPhase.NIGHT) return 0f
        return ((1f - curBrightness) / 0.35f).coerceIn(0.45f, 1f)
    }

    /** 单盏灯柔和呼吸后的透明度，严格封顶 0.82 避免刺眼。 */
    fun pulseAlpha(
        kind: Kind,
        nightIntensity: Float,
        clock: Float,
        phase: Float,
        motion: Boolean,
        soft: Boolean,
        alphaScale: Float = 1f
    ): Float {
        if (nightIntensity <= 0.005f) return 0f
        val breathe = if (motion) (0.84f + 0.16f * sin(clock * 2.1f + phase)) else 0.90f
        val softMul = if (soft) 0.72f else 1f
        return (kind.baseAlpha * alphaScale * nightIntensity * breathe * softMul).coerceIn(0f, 0.82f)
    }
}

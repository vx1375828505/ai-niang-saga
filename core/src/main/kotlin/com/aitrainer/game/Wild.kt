package com.aitrainer.game

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.glutils.ShapeRenderer

/**
 * 野怪兼容门面：数据与刷新冷却委托给纯 Kotlin 的 [WildRules]，矢量绘制委托给 [WildRenderer]。
 * 保持原有公开签名与存档格式不变，供渲染层和既有调用方平滑兼容。
 */
object Wild {
    data class Beast(
        val id: String,
        val x: Int,
        val y: Int,
        val type: String,
        val strength: Int,
        val fx: String,
        val color: Color
    ) {
        fun level(team: Int) = (team + strength - 2).coerceAtLeast(1)
    }

    val all: List<Beast> = WildRules.all.map { spec ->
        Beast(spec.id, spec.x, spec.y, spec.type, spec.strength, spec.fx, Color.valueOf(spec.hexColor))
    }
    val byId: Map<String, Beast> = all.associateBy { it.id }

    class Field {
        private val state = WildRules.FieldState()
        val wins: Int
            get() = state.wins

        fun step() = state.step()
        fun available(b: Beast) = state.available(b.id)
        fun remaining(b: Beast) = state.remaining(b.id)
        fun defeat(b: Beast) = state.defeat(b.id)
        fun encode() = state.encode()
        fun restore(data: String) = state.restore(data)
    }

    /** The same creature is drawn at map and battle scale, with independent appendage motion. */
    fun draw(s: ShapeRenderer, b: Beast, x: Float, floor: Float, r: Float, time: Float) =
        WildRenderer.draw(s, b, x, floor, r, time)

    fun draw(s: ShapeRenderer, b: Beast, x: Float, floor: Float, r: Float, time: Float, flash: Float) =
        WildRenderer.draw(s, b, x, floor, r, time, flash)
}

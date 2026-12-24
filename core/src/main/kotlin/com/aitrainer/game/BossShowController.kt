package com.aitrainer.game

/**
 * T64 老板战演出状态控制器（纯逻辑，无 GL 依赖，供单测直接覆盖真实调用链）：
 * - 每场战斗同一演出类型只触发一次（fire-once）
 * - 支持点击跳过（skip，保留已触发记录防止重复弹出）与退场清理（clear，重置本场状态）
 * - 严格遵守关闭动效（motion=false 不播动画）与温和模式（soft=true）
 */
internal class BossShowController {
    data class ActiveShow(
        val kind: EnergyMappings.BossShowKind,
        val bossNodeId: String?,
        val x: Float,
        val y: Float,
        val h: Float,
        val duration: Float,
        val soft: Boolean,
        val motion: Boolean,
        var elapsed: Float = 0f
    ) {
        fun progress(): Float? {
            if (!motion || duration <= 0f) return null
            val p = elapsed / duration
            return if (p > 0f && p < 1f) p else null
        }
    }

    var active: ActiveShow? = null
        private set

    private val fired = mutableSetOf<EnergyMappings.BossShowKind>()

    fun hasFired(kind: EnergyMappings.BossShowKind): Boolean = kind in fired

    fun trigger(
        kind: EnergyMappings.BossShowKind,
        x: Float,
        y: Float,
        h: Float,
        soft: Boolean,
        motion: Boolean = true,
        bossNodeId: String? = null,
        duration: Float = defaultDuration(kind)
    ): Boolean {
        if (kind in fired) return false
        fired += kind
        if (!motion) {
            active = null
            return false
        }
        active = ActiveShow(
            kind = kind,
            bossNodeId = bossNodeId,
            x = x,
            y = y,
            h = h,
            duration = duration,
            soft = soft,
            motion = motion,
            elapsed = 0.001f
        )
        return true
    }

    fun tick(dt: Float) {
        val cur = active ?: return
        if (dt <= 0f) return
        cur.elapsed += dt
        if (cur.elapsed >= cur.duration) {
            active = null
        }
    }

    /** 点击跳过：立刻结束当前演出，但保留已触发记录避免同场重复触发。 */
    fun skip() {
        active = null
    }

    /** 战斗退出/重置：清空当前演出与已触发记录。 */
    fun clear() {
        active = null
        fired.clear()
    }

    fun shouldDraw(cast: Boolean, readings: Boolean, particles: Int) =
        cast || readings || particles > 0 || active != null

    companion object {
        fun isBossDown(foeHit: Boolean, node: String?) = foeHit && node != null

        fun defaultDuration(kind: EnergyMappings.BossShowKind): Float = when (kind) {
            EnergyMappings.BossShowKind.INTRO -> 1.0f
            EnergyMappings.BossShowKind.PHASE2 -> 1.1f
            EnergyMappings.BossShowKind.DEFEAT_STORY,
            EnergyMappings.BossShowKind.DEFEAT_COMPANY -> 0.95f
            EnergyMappings.BossShowKind.RECRUIT,
            EnergyMappings.BossShowKind.CONQUER -> 1.15f
            else -> 0.9f
        }
    }
}

/**
 * T64 结算界面（ResultBanner）收服/占领光效时序辅助：
 * 入场单次播放（0..1.15s），关闭动效时返回 null，不循环、不阻塞交互。
 */
internal object ResultBannerShow {
    const val DURATION = 1.15f

    fun showKindFor(kind: ResultBanner.Kind): EnergyMappings.BossShowKind? = when (kind) {
        ResultBanner.Kind.RECRUIT -> EnergyMappings.BossShowKind.RECRUIT
        ResultBanner.Kind.CONQUER -> EnergyMappings.BossShowKind.CONQUER
        else -> null
    }

    fun scaleFactor(soft: Boolean) = if (soft) 0.82f else 1f

    fun alphaAt(kind: ResultBanner.Kind, elapsed: Float, motion: Boolean, soft: Boolean): Float {
        val progress = progressAt(kind, elapsed, motion) ?: return 0f
        return kotlin.math.sin(progress * kotlin.math.PI.toFloat()).coerceIn(0f, 1f) *
            (if (soft) 0.48f else 0.86f)
    }

    fun progressAt(kind: ResultBanner.Kind, elapsed: Float, motion: Boolean): Float? {
        if (!motion || showKindFor(kind) == null) return null
        if (elapsed <= 0f || elapsed >= DURATION) return null
        return (elapsed / DURATION).coerceIn(0f, 1f)
    }
}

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

    /** 独立轻叠层槽位：供 NAME_SWEEP 在 INTRO 期间/之后并行或接续播放，不覆盖 INTRO。 */
    var sweepActive: ActiveShow? = null
        private set

    private var sweepDelay: Float = 0f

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

    /** 仅真 Boss 登场（bossNodeId != null）时调度名牌扫光，不覆盖 active 中的 INTRO。 */
    fun scheduleNameSweep(
        bossNodeId: String?,
        x: Float,
        y: Float,
        h: Float,
        soft: Boolean,
        motion: Boolean = true,
        delay: Float = 0.25f,
        duration: Float = defaultDuration(EnergyMappings.BossShowKind.NAME_SWEEP)
    ): Boolean {
        val kind = EnergyMappings.BossShowKind.NAME_SWEEP
        if (bossNodeId.isNullOrBlank() || kind in fired) return false
        fired += kind
        if (!motion) {
            sweepActive = null
            sweepDelay = 0f
            return false
        }
        sweepDelay = delay.coerceAtLeast(0f)
        sweepActive = ActiveShow(
            kind = kind,
            bossNodeId = bossNodeId,
            x = x,
            y = y,
            h = h,
            duration = duration,
            soft = soft,
            motion = motion,
            elapsed = if (sweepDelay > 0f) 0f else 0.001f
        )
        return true
    }

    fun tick(dt: Float) {
        if (dt <= 0f) return
        active?.let { cur ->
            cur.elapsed += dt
            if (cur.elapsed >= cur.duration) {
                active = null
            }
        }
        sweepActive?.let { sw ->
            if (sweepDelay > 0f) {
                val remain = sweepDelay - dt
                if (remain > 0f) {
                    sweepDelay = remain
                } else {
                    sweepDelay = 0f
                    sw.elapsed += (-remain).coerceAtLeast(0.001f)
                }
            } else {
                sw.elapsed += dt
            }
            if (sw.elapsed >= sw.duration) {
                sweepActive = null
                sweepDelay = 0f
            }
        }
    }

    /** 点击跳过：立刻结束当前演出与名牌扫光，但保留已触发记录避免同场重复触发。 */
    fun skip() {
        active = null
        sweepActive = null
        sweepDelay = 0f
    }

    /** 战斗退出/重置：清空当前演出、名牌扫光与已触发记录。 */
    fun clear() {
        active = null
        sweepActive = null
        sweepDelay = 0f
        fired.clear()
    }

    fun shouldDraw(cast: Boolean, readings: Boolean, particles: Int) =
        cast || readings || particles > 0 || active != null || (sweepActive?.progress() != null)

    companion object {
        fun isBossDown(foeHit: Boolean, node: String?) = foeHit && node != null

        fun defaultDuration(kind: EnergyMappings.BossShowKind): Float = when (kind) {
            EnergyMappings.BossShowKind.INTRO -> 1.0f
            EnergyMappings.BossShowKind.PHASE2 -> 1.1f
            EnergyMappings.BossShowKind.DEFEAT_STORY,
            EnergyMappings.BossShowKind.DEFEAT_COMPANY -> 0.95f
            EnergyMappings.BossShowKind.RECRUIT,
            EnergyMappings.BossShowKind.CONQUER -> 1.15f
            EnergyMappings.BossShowKind.NAME_SWEEP -> 0.85f
            EnergyMappings.BossShowKind.COIN_RAIN -> 1.15f
            EnergyMappings.BossShowKind.TEAM_LEVELUP -> 1.15f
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

    /** 可选 energy4 结算附加演出：仅在对应奖励/升级实际发生且非失败结算时返回。 */
    fun extraEventsFor(
        kind: ResultBanner.Kind,
        hasCoinReward: Boolean,
        teamLeveledUp: Boolean
    ): List<EnergyMappings.BossShowKind> {
        if (kind == ResultBanner.Kind.DEFEAT) return emptyList()
        return buildList {
            if (hasCoinReward && (kind == ResultBanner.Kind.VICTORY || kind == ResultBanner.Kind.CONQUER)) {
                add(EnergyMappings.BossShowKind.COIN_RAIN)
            }
            if (teamLeveledUp) {
                add(EnergyMappings.BossShowKind.TEAM_LEVELUP)
            }
        }
    }

    fun scaleFactor(soft: Boolean) = if (soft) 0.82f else 1f

    fun alphaAt(kind: ResultBanner.Kind, elapsed: Float, motion: Boolean, soft: Boolean): Float {
        val progress = progressAt(kind, elapsed, motion) ?: return 0f
        return kotlin.math.sin(progress * kotlin.math.PI.toFloat()).coerceIn(0f, 1f) *
            (if (soft) 0.48f else 0.86f)
    }

    fun extraAlphaAt(elapsed: Float, motion: Boolean, soft: Boolean): Float {
        if (!motion || elapsed <= 0f || elapsed >= DURATION) return 0f
        val progress = (elapsed / DURATION).coerceIn(0f, 1f)
        return kotlin.math.sin(progress * kotlin.math.PI.toFloat()).coerceIn(0f, 1f) *
            (if (soft) 0.44f else 0.78f)
    }

    fun progressAt(kind: ResultBanner.Kind, elapsed: Float, motion: Boolean): Float? {
        if (!motion || showKindFor(kind) == null) return null
        if (elapsed <= 0f || elapsed >= DURATION) return null
        return (elapsed / DURATION).coerceIn(0f, 1f)
    }
}

/**
 * 队伍真实升档（completeQuest 导致 teamLv 递增）的单次 UI 光环控制器（纯逻辑，无 GL 依赖）：
 * - 仅在 newLv > prevLv 时触发一次，绝不把战斗胜利（storyWin）误当升级
 * - 遵守关闭动效（motion=false 静默跳过）与温和模式（soft=true 降透明/缩尺）
 * - 自动播完清零，支持读档/重置时 clear()
 */
internal class TeamLevelUpShow {
    data class Active(
        val fromLv: Int,
        val toLv: Int,
        val duration: Float,
        val soft: Boolean,
        var elapsed: Float = 0.001f
    )

    var active: Active? = null
        private set

    fun onLevelChanged(
        prevLv: Int,
        newLv: Int,
        motion: Boolean,
        soft: Boolean,
        duration: Float = BossShowController.defaultDuration(EnergyMappings.BossShowKind.TEAM_LEVELUP)
    ): Boolean {
        if (newLv <= prevLv) return false
        if (!motion || duration <= 0f) {
            active = null
            return false
        }
        active = Active(fromLv = prevLv, toLv = newLv, duration = duration, soft = soft, elapsed = 0.001f)
        return true
    }

    fun tick(dt: Float) {
        if (dt <= 0f) return
        val cur = active ?: return
        cur.elapsed += dt
        if (cur.elapsed >= cur.duration) {
            active = null
        }
    }

    fun progress(): Float? {
        val cur = active ?: return null
        if (cur.duration <= 0f) return null
        val p = cur.elapsed / cur.duration
        return if (p > 0f && p < 1f) p else null
    }

    fun alpha(): Float {
        val cur = active ?: return 0f
        return ResultBannerShow.extraAlphaAt(cur.elapsed, motion = true, soft = cur.soft)
    }

    fun clear() {
        active = null
    }
}

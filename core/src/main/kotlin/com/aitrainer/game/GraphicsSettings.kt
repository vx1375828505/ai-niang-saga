package com.aitrainer.game

import com.aitrainer.game.world.Hd2dSceneRules
import kotlin.math.roundToInt

/**
 * 纯领域画质与性能设置状态逻辑（无 libGDX / AiTrainerGame 依赖）。
 * 复用既有 [Hd2dSceneRules.QualityTier] 与偏好键 `hd2dQuality` / `hd2dPerf`，不重复定义档位或采样器。
 */
object GraphicsSettings {
    const val KEY_QUALITY = "hd2dQuality"
    const val KEY_PERF_SAMPLING = "hd2dPerf"

    val DEFAULT_TIER: Hd2dSceneRules.QualityTier = Hd2dSceneRules.QualityTier.MID
    const val DEFAULT_PERF_SAMPLING: Boolean = false

    data class State(
        val qualityTier: Hd2dSceneRules.QualityTier = DEFAULT_TIER,
        val perfSamplingEnabled: Boolean = DEFAULT_PERF_SAMPLING
    )

    data class FeatureSummary(
        val targetFps: Int,
        val targetShortSidePx: Int,
        val contactShadows: Boolean,
        val obliqueLighting: Boolean,
        val canopyFade: Boolean
    )

    sealed interface PerfDisplay {
        data object Disabled : PerfDisplay
        data object Waiting : PerfDisplay
        data class Active(
            val samples: Int,
            val avgFps: String,
            val p95Ms: String,
            val maxMs: String
        ) : PerfDisplay
    }

    /** 兼容旧存档与异常值：无法识别时安全回退到 [DEFAULT_TIER]。 */
    fun parseTier(raw: String?): Hd2dSceneRules.QualityTier {
        if (raw.isNullOrBlank()) return DEFAULT_TIER
        val normalized = raw.trim().uppercase()
        return Hd2dSceneRules.QualityTier.entries.firstOrNull { it.name == normalized } ?: DEFAULT_TIER
    }

    /** 在 LOW -> MID -> HIGH -> LOW 间循环切换。 */
    fun nextTier(current: Hd2dSceneRules.QualityTier): Hd2dSceneRules.QualityTier {
        val entries = Hd2dSceneRules.QualityTier.entries
        return entries[(current.ordinal + 1) % entries.size]
    }

    fun tierLabelKey(tier: Hd2dSceneRules.QualityTier): String = "graphics.tier.${tier.name}"

    fun describeTier(tier: Hd2dSceneRules.QualityTier): FeatureSummary = FeatureSummary(
        targetFps = tier.targetFps,
        targetShortSidePx = tier.targetShortSidePx,
        contactShadows = tier.enableContactShadows,
        obliqueLighting = tier.enableObliqueLighting,
        canopyFade = tier.enableCanopyFade
    )

    fun load(
        getString: (key: String, default: String) -> String?,
        getBoolean: (key: String, default: Boolean) -> Boolean
    ): State = State(
        qualityTier = parseTier(getString(KEY_QUALITY, DEFAULT_TIER.name)),
        perfSamplingEnabled = getBoolean(KEY_PERF_SAMPLING, DEFAULT_PERF_SAMPLING)
    )

    fun save(
        state: State,
        putString: (key: String, value: String) -> Unit,
        putBoolean: (key: String, value: Boolean) -> Unit,
        flush: () -> Unit
    ) {
        putString(KEY_QUALITY, state.qualityTier.name)
        putBoolean(KEY_PERF_SAMPLING, state.perfSamplingEnabled)
        flush()
    }

    fun perfDisplay(
        enabled: Boolean,
        snapshot: Hd2dSceneRules.FramePerfSnapshot
    ): PerfDisplay = when {
        !enabled -> PerfDisplay.Disabled
        snapshot.sampleCount <= 0 -> PerfDisplay.Waiting
        else -> PerfDisplay.Active(
            samples = snapshot.sampleCount,
            avgFps = formatOneDecimal(snapshot.avgFps),
            p95Ms = formatOneDecimal(snapshot.p95FrameMs),
            maxMs = formatOneDecimal(snapshot.maxFrameMs)
        )
    }

    internal fun formatOneDecimal(value: Float): String {
        val safe = if (value.isFinite() && value >= 0f) value else 0f
        val tenths = (safe * 10f).roundToInt()
        return "${tenths / 10}.${tenths % 10}"
    }
}

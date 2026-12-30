package com.aitrainer.game.director

/**
 * 纯 Kotlin 导演设置页状态机（零 libGDX 依赖）：
 * 管理启用开关、明文 HTTP 二次确认流、修改 URL 撤销同意、预算档位切换与自动运行冷却。
 */
object DirectorUiState {

    const val DEFAULT_AUTO_RUN_INTERVAL_MS: Long = 10L * 60L * 1000L

    data class EnableToggleResult(
        val config: DirectorConfig,
        val plaintextConsentPending: Boolean,
        val noticeKey: String?,
        val noticeArg: String? = null,
        val shouldSave: Boolean
    )

    /** 切换导演启用状态，严格保留明文 HTTP 二次确认与配置校验逻辑。 */
    fun toggleEnabled(
        current: DirectorConfig,
        hasCredential: Boolean,
        consentPending: Boolean
    ): EnableToggleResult {
        if (current.enabled) {
            return EnableToggleResult(
                config = current.copy(enabled = false),
                plaintextConsentPending = false,
                noticeKey = null,
                shouldSave = true
            )
        }
        val candidate = current.copy(enabled = true)
        val v = DirectorSettings.validate(candidate, hasCredential)
        val consentOnly = v.errors == listOf(DirectorSettings.ERROR_PLAINTEXT_HTTP_CONSENT_REQUIRED)
        return when {
            consentOnly && !consentPending -> EnableToggleResult(
                config = current,
                plaintextConsentPending = true,
                noticeKey = "director.plaintextConsentPrompt",
                shouldSave = false
            )
            consentOnly -> EnableToggleResult(
                config = candidate.copy(plaintextHttpConsent = true),
                plaintextConsentPending = false,
                noticeKey = "director.plaintextWarn",
                shouldSave = true
            )
            v.errors.isNotEmpty() -> EnableToggleResult(
                config = current,
                plaintextConsentPending = false,
                noticeKey = "director.invalid",
                noticeArg = v.errors.joinToString(","),
                shouldSave = false
            )
            else -> EnableToggleResult(
                config = candidate,
                plaintextConsentPending = false,
                noticeKey = if (v.warnings.isNotEmpty()) "director.plaintextWarn" else null,
                shouldSave = true
            )
        }
    }

    /** 修改 API 地址：立即关闭导演并撤销旧端点的明文 HTTP 同意。 */
    fun onApiUrlChanged(current: DirectorConfig, rawUrl: String): DirectorConfig =
        current.copy(
            apiBaseUrl = rawUrl.trim(),
            enabled = false,
            plaintextHttpConsent = false
        )

    /** 切换下一档预算预设，返回 (新档位索引, 更新后的配置)。 */
    fun nextBudgetPreset(current: DirectorConfig, currentIdx: Int): Pair<Int, DirectorConfig> {
        val nextIdx = (currentIdx + 1) % DirectorSettings.budgetPresets.size
        return nextIdx to DirectorSettings.withBudgetPreset(current, nextIdx)
    }

    /** 自动运行冷却判定（默认 10 分钟内最多一次）。 */
    fun shouldAutoRun(
        isActive: Boolean,
        lastAutoRunMs: Long,
        nowMs: Long,
        minIntervalMs: Long = DEFAULT_AUTO_RUN_INTERVAL_MS
    ): Boolean = isActive && (nowMs - lastAutoRunMs >= minIntervalMs)
}

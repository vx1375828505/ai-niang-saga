package com.aitrainer.game

import com.aitrainer.game.director.DirectorConfig
import com.aitrainer.game.director.DirectorSettings
import com.aitrainer.game.world.Hd2dSceneRules
import com.badlogic.gdx.Gdx
import kotlin.random.Random

/**
 * 程序整合卡（bp_01a2d15c-91c6-7252-91c7-a8c34fe2b045）真实 GL 联合回归检查：
 * 在同一组运行中的 AiTrainerGame + OpenGL 上下文中串联验证：
 * 1) #103 设置 -> 画质子页真实按钮点击、滑块防误触隔离、档位/采样开关与地图实际渲染采样；
 * 2) 清理并重建 AiTrainerGame 实例模拟重启后画质/采样偏好持久化还原；
 * 3) 老版本旧档（无 playerId、非法/缺失 hd2dQuality、无 hd2dPerf、保留 ledger/q）兼容回退；
 * 4) 设置页 AI 导演入口共存、默认关闭与未授权明文 HTTP fail-closed 红线。
 */
internal object ProgramIntegrationSmoke {
    fun verify(files: GamePlatform, currentGame: AiTrainerGame): AiTrainerGame {
        currentGame.dispose()

        val prefs = Gdx.app.getPreferences("ai_trainer_save")
        val directorPrefs = Gdx.app.getPreferences("ai_trainer_director")
        directorPrefs.clear()
        directorPrefs.flush()

        prefs.clear()
        prefs.putString("lang", "zh-Hans")
            .putString("name", "整合测试员")
            .putString("playerId", "integ-001")
            .putInteger("ep", 1)
            .putInteger("q", 9)
            .putInteger("teamLv", 24)
            .putString("starter", "doubao")
            .putString("party", "doubao:24:120|gpt:24:120")
            .putFloat("musicVolume", 0.35f)
            .putBoolean("music", false)
            .flush()

        var game = AiTrainerGame(files, Random(20270101))
        game.create()
        game.resize(540, 960)

        fun draw(dt: Float = 0.05f) {
            game.renderFrame(dt)
            check(Gdx.gl.glGetError() == 0) { "GL error during integration smoke draw" }
        }

        fun tap(x: Int, y: Int) {
            val input = Gdx.input.inputProcessor
            check(input.touchDown(x * 2, 960 - y * 2, 0, 0)) { "No button at $x,$y" }
            input.touchUp(x * 2, 960 - y * 2, 0, 0)
            draw()
        }

        fun tapBtn(label: String) {
            val controls = game.availableControls()
            val btn = controls.firstOrNull { it.label == label }
                ?: error("Missing button '$label' among ${controls.map { it.label }}")
            val r = btn.rect
            tap((r.x + r.width / 2f).toInt(), (r.y + r.height / 2f).toInt())
        }

        draw()
        tapBtn(I18n.t("live.resume"))
        check(game.hd2dQualityTier() == Hd2dSceneRules.QualityTier.MID) {
            "Expected default tier MID, got ${game.hd2dQualityTier()}"
        }
        check(!game.isHd2dPerfSamplingEnabled()) { "Expected default perf sampling disabled" }

        // 1. Open Settings -> Graphics subpage and verify slider drag isolation.
        tapBtn(I18n.t("prefs.short"))
        val volumeBefore = prefs.getFloat("musicVolume", -1f)
        check(kotlin.math.abs(volumeBefore - 0.35f) < 0.001f) { "Unexpected initial musicVolume: $volumeBefore" }
        tapBtn(I18n.t("graphics.short"))
        check(game.availableControls().any { it.label == I18n.t("graphics.tier.MID") }) {
            "Expected MID tier button on graphics page"
        }
        check(game.availableControls().any { it.label == I18n.t("prefs.off") }) {
            "Expected OFF perf toggle on graphics page"
        }
        val input = Gdx.input.inputProcessor
        check(!input.touchDown(100 * 2, 960 - 331 * 2, 0, 0)) {
            "Slider drag area must remain blocked on graphics subpage"
        }
        check(!input.touchDragged(200 * 2, 960 - 331 * 2, 0)) {
            "Slider drag motion must remain blocked on graphics subpage"
        }
        input.touchUp(200 * 2, 960 - 331 * 2, 0, 0)
        draw()
        check(kotlin.math.abs(prefs.getFloat("musicVolume", -1f) - volumeBefore) < 0.001f) {
            "musicVolume changed while interacting on graphics subpage"
        }

        // Toggle MID -> HIGH and perf sampling OFF -> ON, verify immediate persistence.
        tapBtn(I18n.t("graphics.tier.MID"))
        check(game.hd2dQualityTier() == Hd2dSceneRules.QualityTier.HIGH) {
            "Expected tier cycled to HIGH"
        }
        check(prefs.getString(GraphicsSettings.KEY_QUALITY, "") == "HIGH") {
            "Expected HIGH saved in preferences"
        }
        tapBtn(I18n.t("prefs.off"))
        check(game.isHd2dPerfSamplingEnabled()) { "Expected perf sampling enabled" }
        check(prefs.getBoolean(GraphicsSettings.KEY_PERF_SAMPLING, false)) {
            "Expected hd2dPerf=true saved in preferences"
        }

        // Return to MAP, render frames with sampling enabled, inspect active perf stats, then switch to LOW.
        tapBtn(I18n.t("btn.back"))
        tapBtn(I18n.t("btn.back"))
        repeat(8) { draw(0.016f) }
        check(game.hd2dPerfSnapshot().sampleCount > 0) {
            "Expected WorldMapRenderer to collect perf samples when enabled"
        }
        tapBtn(I18n.t("prefs.short"))
        tapBtn(I18n.t("graphics.short"))
        draw()
        tapBtn(I18n.t("graphics.tier.HIGH"))
        check(game.hd2dQualityTier() == Hd2dSceneRules.QualityTier.LOW) {
            "Expected tier cycled to LOW"
        }
        tapBtn(I18n.t("btn.back"))
        tapBtn(I18n.t("btn.back"))
        repeat(4) { draw(0.016f) }

        // 2. Simulate full restart and verify LOW + perfSampling=true persist cleanly.
        game.dispose()
        game = AiTrainerGame(files, Random(20270101))
        game.create()
        game.resize(540, 960)
        draw()
        check(game.hd2dQualityTier() == Hd2dSceneRules.QualityTier.LOW) {
            "Expected persisted tier LOW after restart, got ${game.hd2dQualityTier()}"
        }
        check(game.isHd2dPerfSamplingEnabled()) {
            "Expected persisted perf sampling true after restart"
        }

        // 3. Old-save compatibility: missing playerId & hd2dPerf + invalid legacy hd2dQuality string.
        game.dispose()
        prefs.clear()
        prefs.putString("lang", "zh-Hans")
            .putString("name", "老玩家")
            .putString("playerId", "")
            .putInteger("ep", 1)
            .putInteger("q", 9)
            .putInteger("teamLv", 18)
            .putString("starter", "doubao")
            .putString("party", "doubao:18:100|gpt:18:100")
            .putString("ledger", "doubao:2000000000")
            .putString("world", "")
            .putBoolean("music", false)
            .putString(GraphicsSettings.KEY_QUALITY, "LEGACY_INVALID")
            .flush()

        game = AiTrainerGame(files, Random(20270101))
        game.create()
        game.resize(540, 960)
        draw()
        check(prefs.getString("playerId", "").isNotBlank()) {
            "Expected blank legacy playerId backfilled cleanly"
        }
        check(game.hd2dQualityTier() == Hd2dSceneRules.QualityTier.MID) {
            "Expected invalid legacy hd2dQuality to fall back to MID, got ${game.hd2dQualityTier()}"
        }
        check(!game.isHd2dPerfSamplingEnabled()) {
            "Expected missing hd2dPerf in old save to default to false"
        }
        check(prefs.getInteger("q", 0) == 9 && prefs.getString("ledger", "") == "doubao:2000000000") {
            "Expected legacy quest & ledger preserved across old-save reload"
        }
        tapBtn(I18n.t("live.resume"))
        check(game.availableControls().any { it.label == I18n.t("world.boardBtn") }) {
            "Expected old save to enter MAP scene smoothly"
        }

        // 4. Verify Director UI coexists alongside Graphics UI and remains fail-closed.
        tapBtn(I18n.t("prefs.short"))
        check(game.availableControls().any { it.label == I18n.t("graphics.short") }) {
            "Expected graphics.short button on settings page"
        }
        tapBtn(I18n.t("director.title"))
        check(game.availableControls().any { it.label == I18n.t("prefs.off") }) {
            "Expected Director disabled by default when unconfigured"
        }
        val redline = DirectorSettings.validate(
            DirectorConfig(
                enabled = true,
                apiBaseUrl = "http://example.com/v1",
                model = "test-model",
                credentialRef = "modelApiKey",
                maxRequestsPerRun = 1,
                maxTokensPerRun = 2000L,
                maxCostMicrosPerRun = 50_000L,
                plaintextHttpConsent = false
            ),
            hasCredential = true
        )
        check(redline.errors == listOf(DirectorSettings.ERROR_PLAINTEXT_HTTP_CONSENT_REQUIRED)) {
            "Expected Director plaintext HTTP guard intact, got ${redline.errors}"
        }
        tapBtn(I18n.t("btn.back"))
        tapBtn(I18n.t("btn.back"))
        draw()

        println("INTEGRATION PASS: #102 + #103 joint graphics UI/prefs/restart, old-save fallback, and Director coexistence verified in GL")
        return game
    }
}

package com.aitrainer.game

import com.aitrainer.game.director.DirectorConfig
import com.aitrainer.game.director.DirectorSettings
import com.aitrainer.game.world.Hd2dSceneRules
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 程序整合卡（bp_01a2d15c-91c6-7252-91c7-a8c34fe2b045）联合回归单测：
 * 验证在 #101 固定基线上同时合流 #102（T73 工程修复）与 #103（画质设置页与接线）后，
 * 双方核心接线、纯 Kotlin 分层约束、旧档回退、Director 安全红线以及未合入 #104-#106 隔离边界均完整保留。
 */
class ProgramIntegrationTest {
    private val blockComment = Regex("""/\*.*?\*/""", setOf(RegexOption.DOT_MATCHES_ALL))
    private val lineComment = Regex("""//[^\n]*""")

    private fun coreMainDir(): File = listOf(
        File("src/main/kotlin/com/aitrainer/game"),
        File("core/src/main/kotlin/com/aitrainer/game")
    ).first { it.isDirectory }

    private fun repoRoot(): File = listOf(File("."), File("..")).first { File(it, "settings.gradle").isFile }

    private fun stripComments(source: String): String =
        source.replace(blockComment, "").replace(lineComment, "")

    @Test
    fun aiTrainerGamePreservesBothT73FixesAndGraphicsSettingsWiring() {
        val src = File(coreMainDir(), "AiTrainerGame.kt").readText()
        // #102 T73 engineering fixes in AiTrainerGame.kt
        assertTrue(src.contains("worldMap.mapTexture(artKey.substringAfter(\"/\"), batch)"))
        assertTrue(src.contains("DepthPassOrder.execute("))
        assertTrue(src.contains("Wild.draw(shapes, it, bx, 305f, if (foeElite) 48f else 39f, animT, flash)"))

        // #103 graphics settings UI & preference persistence in AiTrainerGame.kt
        assertTrue(src.contains("private var graphicsPage = false"))
        assertTrue(src.contains("private fun graphicsButtons()"))
        assertTrue(src.contains("private fun drawGraphicsSettings()"))
        assertTrue(src.contains("GraphicsSettings.load("))
        assertTrue(src.contains("GraphicsSettings.KEY_QUALITY"))
        assertTrue(src.contains("GraphicsSettings.KEY_PERF_SAMPLING"))
        assertTrue(src.contains("if (settings && !directorPage && !graphicsPage &&"))
    }

    @Test
    fun integrationUtilityModulesStayPureKotlin() {
        val root = coreMainDir()
        for (name in listOf("ArtPageCache.kt", "DepthPassOrder.kt", "GraphicsSettings.kt")) {
            val file = File(root, name)
            assertTrue("Missing $name", file.isFile)
            val code = stripComments(file.readText())
            assertFalse("$name must not depend on AiTrainerGame", code.contains("AiTrainerGame"))
            assertFalse("$name must not depend on libGDX", code.contains("com.badlogic.gdx"))
        }
    }

    @Test
    fun graphicsRestartAndLegacySaveFallbackPreserveDefaults() {
        val store = mutableMapOf<String, Any>(
            GraphicsSettings.KEY_QUALITY to "LEGACY_UNKNOWN_VALUE"
        )
        val legacyLoaded = GraphicsSettings.load(
            getString = { k, d -> store[k] as? String ?: d },
            getBoolean = { k, d -> store[k] as? Boolean ?: d }
        )
        assertEquals(Hd2dSceneRules.QualityTier.MID, legacyLoaded.qualityTier)
        assertFalse(legacyLoaded.perfSamplingEnabled)

        val next = GraphicsSettings.State(
            qualityTier = GraphicsSettings.nextTier(Hd2dSceneRules.QualityTier.HIGH),
            perfSamplingEnabled = true
        )
        assertEquals(Hd2dSceneRules.QualityTier.LOW, next.qualityTier)
        GraphicsSettings.save(
            state = next,
            putString = { k, v -> store[k] = v },
            putBoolean = { k, v -> store[k] = v },
            flush = {}
        )
        val restarted = GraphicsSettings.load(
            getString = { k, d -> store[k] as? String ?: d },
            getBoolean = { k, d -> store[k] as? Boolean ?: d }
        )
        assertEquals(next, restarted)
    }

    @Test
    fun directorRedlineAndUnapprovedEconomyBoundaryStayIntact() {
        val cfg = DirectorConfig(
            enabled = true,
            apiBaseUrl = "http://example.com/v1",
            model = "test-model",
            credentialRef = "modelApiKey",
            maxRequestsPerRun = 1,
            maxTokensPerRun = 2000L,
            maxCostMicrosPerRun = 50_000L,
            plaintextHttpConsent = false
        )
        val validation = DirectorSettings.validate(cfg, hasCredential = true)
        assertEquals(listOf(DirectorSettings.ERROR_PLAINTEXT_HTTP_CONSENT_REQUIRED), validation.errors)

        val root = repoRoot()
        val gameSrc = File(coreMainDir(), "AiTrainerGame.kt").readText()
        assertFalse("Unaccepted #104 gold exchange logic must not enter candidate prematurely", gameSrc.contains("exchangeAllGold"))
        assertTrue("check_apk_assets.py must remain intact", File(root, "tools/check_apk_assets.py").isFile)
    }
}

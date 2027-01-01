package com.aitrainer.game

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 第一阶段分层架构门禁：锁住已解耦的纯领域层，禁止反向依赖 AiTrainerGame 或 libGDX 图形/运行时。
 */
class LayerArchitectureTest {
    private val blockComment = Regex("""/\*.*?\*/""", setOf(RegexOption.DOT_MATCHES_ALL))
    private val lineComment = Regex("""//[^\n]*""")

    private fun coreMainDir(): File = listOf(
        File("src/main/kotlin/com/aitrainer/game"),
        File("core/src/main/kotlin/com/aitrainer/game")
    ).first { it.isDirectory }

    private fun stripComments(source: String): String =
        source.replace(blockComment, "").replace(lineComment, "")

    private fun assertPureKotlinFile(file: File) {
        assertTrue("Missing file: ${file.path}", file.isFile)
        val code = stripComments(file.readText())
        assertFalse("${file.name} must not depend on AiTrainerGame", code.contains("AiTrainerGame"))
        assertFalse("${file.name} must not depend on libGDX", code.contains("com.badlogic.gdx"))
    }

    @Test
    fun directorPackageStaysPureKotlin() {
        val dir = File(coreMainDir(), "director")
        val files = dir.listFiles { f -> f.extension == "kt" }.orEmpty()
        assertTrue("Expected kotlin sources in director/", files.isNotEmpty())
        files.forEach(::assertPureKotlinFile)

        val catalogCode = stripComments(File(dir, "DirectorEnemyCatalog.kt").readText())
        assertFalse(
            "DirectorEnemyCatalog.kt should use WildRules instead of rendering facade Wild",
            catalogCode.contains("Wild.")
        )
    }

    @Test
    fun battlePackageStaysDecoupledFromGameScreenAndGraphics() {
        val files = File(coreMainDir(), "battle").listFiles { f -> f.extension == "kt" }.orEmpty()
        assertTrue("Expected kotlin sources in battle/", files.isNotEmpty())
        for (file in files) {
            val code = stripComments(file.readText())
            assertFalse("${file.name} must not depend on AiTrainerGame", code.contains("AiTrainerGame"))
            if (file.name == "MoveKit.kt") {
                // MoveKit.parse 仅借用非图形数据类 JsonValue，禁止任何图形/音频/运行时依赖
                assertFalse("${file.name} must not depend on libGDX graphics", code.contains("com.badlogic.gdx.graphics"))
                assertFalse("${file.name} must not depend on libGDX Gdx", code.contains("com.badlogic.gdx.Gdx"))
                assertFalse("${file.name} must not depend on libGDX audio", code.contains("com.badlogic.gdx.audio"))
            } else {
                assertFalse("${file.name} must not depend on libGDX", code.contains("com.badlogic.gdx"))
            }
        }
    }

    @Test
    fun worldDomainModelsStayDecoupledFromRenderingAndGameScreen() {
        val worldDir = File(coreMainDir(), "world")
        val pureWorldFiles = listOf(
            "WorldTree.kt",
            "WorldState.kt",
            "AiBosses.kt",
            "BossGates.kt",
            "BossKits.kt",
            "BossTuning.kt",
            "Dungeons.kt",
            "Economy.kt",
            "Items.kt",
            "MapLayout.kt",
            "MapLayouts.kt",
            "MapNavigation.kt",
            "MapStepResolver.kt",
            "Hd2dSceneRules.kt",
            "ReplayRules.kt"
        )
        pureWorldFiles.forEach { name -> assertPureKotlinFile(File(worldDir, name)) }
    }

    @Test
    fun rootDomainModulesStayDecoupledFromRenderingAndGameScreen() {
        val root = coreMainDir()
        val pureRootFiles = listOf(
            "Cards.kt",
            "PartyRoster.kt",
            "ProgressCodec.kt",
            "ProgressRestorer.kt",
            "ProgressStore.kt",
            "Story.kt",
            "Campaign.kt",
            "WildRules.kt",
            "Support.kt",
            "UnitStats.kt",
            "GamePlatform.kt",
            "GraphicsSettings.kt",
            "AudioLevels.kt",
            "MarketMoment.kt"
        )
        pureRootFiles.forEach { name -> assertPureKotlinFile(File(root, name)) }

        val campaignCode = stripComments(File(root, "Campaign.kt").readText())
        assertFalse("Campaign.kt should use WildRules instead of rendering facade Wild", campaignCode.contains("Wild."))
    }
}

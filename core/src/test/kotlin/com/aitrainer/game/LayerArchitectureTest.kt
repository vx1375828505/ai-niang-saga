package com.aitrainer.game

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 第一阶段分层架构门禁：锁住已解耦的纯领域层，禁止反向依赖 AiTrainerGame 或 libGDX。
 */
class LayerArchitectureTest {
    private val blockComment = Regex("/\\*.*?\\*/", setOf(RegexOption.DOT_MATCHES_ALL))
    private val lineComment = Regex("//[^\\n]*")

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
    fun battleAndDirectorPackagesStayPureKotlin() {
        val root = coreMainDir()
        for (pkg in listOf("battle", "director")) {
            val files = File(root, pkg).listFiles { f -> f.extension == "kt" }.orEmpty()
            assertTrue("Expected kotlin sources in $pkg/", files.isNotEmpty())
            files.forEach(::assertPureKotlinFile)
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
            "ReplayRules.kt"
        )
        pureWorldFiles.forEach { name -> assertPureKotlinFile(File(worldDir, name)) }
    }

    @Test
    fun rootDomainModulesStayDecoupledFromRenderingAndGameScreen() {
        val root = coreMainDir()
        val pureRootFiles = listOf(
            "Cards.kt",
            "ProgressCodec.kt",
            "ProgressStore.kt",
            "Story.kt",
            "Campaign.kt",
            "WildRules.kt",
            "GamePlatform.kt",
            "AudioLevels.kt",
            "MarketMoment.kt"
        )
        pureRootFiles.forEach { name -> assertPureKotlinFile(File(root, name)) }

        val campaignCode = stripComments(File(root, "Campaign.kt").readText())
        assertFalse("Campaign.kt should use WildRules instead of rendering facade Wild", campaignCode.contains("Wild."))
    }
}

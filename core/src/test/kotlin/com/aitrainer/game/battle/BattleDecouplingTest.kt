package com.aitrainer.game.battle

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 战斗规则不能再依赖画面类 AiTrainerGame。 */
class BattleDecouplingTest {
    @Test
    fun battleSourcesDoNotImportTheGameScreen() {
        val dir = listOf(
            File("src/main/kotlin/com/aitrainer/game/battle"),
            File("core/src/main/kotlin/com/aitrainer/game/battle")
        ).first { it.isDirectory }
        val sources = dir.listFiles { file -> file.extension == "kt" }.orEmpty()
        assertTrue(sources.isNotEmpty())
        for (file in sources) {
            val text = file.readText()
            assertFalse("${file.name} still depends on AiTrainerGame", text.contains("AiTrainerGame"))
        }
    }
}

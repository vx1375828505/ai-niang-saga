package com.aitrainer.game

import com.aitrainer.game.world.AiBosses
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * T60 EnergyArt 多图集索引与 20 位公司老板大招映射单元测试。
 * 兼容 main 带序号 + (empty) 老格式、PR #66 无序号 + empty 新格式，以及旧版 energy.png 回退。
 */
class EnergyArtIndexTest {

    @Test fun parseKeysHandlesLegacyPrefixedAndCleanEmptyFormats() {
        val legacyMain = """
            00 ult-mistral
            01 ult-mimo
            02 (empty)
            03 ult-cursor
            
            # comment line
            04 (EMPTY)
        """.trimIndent()
        assertEquals(
            listOf("ult-mistral", "ult-mimo", null, "ult-cursor", null),
            EnergyArt.parseKeys(legacyMain)
        )

        val cleanPr66 = """
            boss-name-sweep
            boss-coin-rain
            team-levelup
            empty
            EMPTY
        """.trimIndent()
        assertEquals(
            listOf("boss-name-sweep", "boss-coin-rain", "team-levelup", null, null),
            EnergyArt.parseKeys(cleanPr66)
        )
    }

    @Test fun buildIndexAlwaysIncludesLegacyFallback() {
        val index = EnergyArt.buildIndex(emptyMap())
        assertEquals(EnergyArt.keys, index.pages[EnergyArt.LEGACY_ATLAS])
        assertEquals(EnergyArt.Entry("energy", 0, "ult-gpt"), index.lookup("ult-gpt"))
        assertEquals(EnergyArt.Entry("energy", 5, "ult-jensen"), index.lookup("ult-jensen"))
        assertEquals(EnergyArt.Entry("energy", 15, "hit-wake"), index.lookup("hit-wake"))
        assertNull(index.lookup("ult-google"))
    }

    @Test fun loadIndexReadsRealRepoAtlasesAndResolvesCollisions() {
        val root = File("../art/vfx")
        val index = EnergyArt.loadIndex({ name -> root.resolve(name).takeIf { it.exists() }?.readText() })

        // 旧版 energy 仍在索引里
        assertEquals("energy", index.atlasOf("ult-jensen"))
        assertEquals(5, index.cellOf("ult-jensen"))

        // 20 位公司老板大招都能在 energy2 / energy3 中精确命中，且不被 energy-ai1/ai2 同名键覆盖
        val companyBosses = AiBosses.ALL.filter { it.storyQuest == null }
        assertEquals(20, companyBosses.size)
        assertEquals(companyBosses.map { it.nodeId }.toSet(), EnergyArt.bossUltimates.keys)

        for (boss in companyBosses) {
            assertNull("non-ult must be null: ${boss.nodeId}", EnergyArt.bossUltimate(boss.nodeId, "hit", index))
            val expected = EnergyArt.bossUltEntries.getValue(boss.nodeId)
            val resolved = EnergyArt.bossUltimate(boss.nodeId, "ult", index)
            assertNotNull("missing ult for ${boss.nodeId}", resolved)
            assertEquals(expected, resolved)
            assertEquals(expected.key, EnergyArt.bossUltimateKey(boss.nodeId, "ult"))
        }

        // 重名键（例如 ult-stepfun / ult-suno / ult-cohere）可按图集区分老板与 AI 娘
        val stepfunAll = index.allOf("ult-stepfun").map { it.atlas }.toSet()
        assertTrue("energy3" in stepfunAll && "energy-ai1" in stepfunAll)
        assertEquals("energy3", index.atlasOf("ult-stepfun", EnergyArt.BOSS_ATLASES))
        assertEquals("energy-ai1", index.lookup("ult-stepfun", atlas = "energy-ai1")?.atlas)

        // 6 位主线老板仍回退到 legacy energy
        val storyFoes = listOf("gpt", "altman", "liang", "claude", "musk", "jensen")
        storyFoes.forEachIndexed { i, foe ->
            assertEquals(EnergyArt.Entry("energy", i, "ult-$foe"), EnergyArt.bossUltimate(foe, "ult", index))
            assertEquals("ult-$foe", EnergyArt.bossUltimateKey(foe, "ult"))
        }
    }

    @Test fun staticFallbackWorksWithoutLoadedIndex() {
        assertEquals(EnergyArt.Entry("energy2", 0, "ult-google"), EnergyArt.bossUltimate("google", "ult"))
        assertEquals(EnergyArt.Entry("energy3", 3, "ult-stability"), EnergyArt.bossUltimate("stability", "ult"))
        assertEquals(EnergyArt.Entry("energy", 3, "ult-claude"), EnergyArt.bossUltimate("claude", "ult"))
        assertNull(EnergyArt.bossUltimate("unknown", "ult"))
        assertNull(EnergyArt.bossUltimate("google", "signature"))
    }
}

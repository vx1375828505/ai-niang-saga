package com.aitrainer.game

import com.aitrainer.game.world.BossKits
import com.badlogic.gdx.utils.JsonReader
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * T62（27 位 AI 娘大招）、T61（60 个老板普通招）、T64（老板战演出事件）映射单元测试。
 */
class EnergyMappingsTest {
    private val vfxRoot = File("../art/vfx")

    private fun loadRealIndex(): EnergyArt.AtlasIndex =
        EnergyArt.loadIndex({ name -> vfxRoot.resolve(name).takeIf { it.exists() }?.readText() })

    @Test fun allTwentySevenAiUltimatesMatchAtlasesAndCards() {
        val index = loadRealIndex()
        assertEquals(27, EnergyMappings.aiUltEntries.size)

        val cards = JsonReader().parse(File("../content/cards.json").readText()).get("cards")
        val cardIds = cards.map { it.getString("id") }.toSet()
        // 27 张新图集卡 + gpt/claude（旧版 energy 图集）覆盖全部 29 张卡
        assertEquals(cardIds, EnergyMappings.aiUltEntries.keys + setOf("gpt", "claude"))

        for ((id, expected) in EnergyMappings.aiUltEntries) {
            assertEquals(id, expected, EnergyMappings.aiUltimate(id, "ult", index))
            assertNull(id, EnergyMappings.aiUltimate(id, "signature", index))
        }
        assertEquals(EnergyArt.Entry("energy", 0, "ult-gpt"), EnergyMappings.aiUltimate("gpt", "ult", index))
        assertEquals(EnergyArt.Entry("energy", 3, "ult-claude"), EnergyMappings.aiUltimate("claude", "ult", index))
        assertNull(EnergyMappings.aiUltimate("nonexistent", "ult", index))
    }

    @Test fun allSixtyBossNormalMovesMatchBossKitsAndAtlases() {
        val index = loadRealIndex()
        val allKitMoves = BossKits.KITS.values.flatMap { it.moves }.map { it.id }.toSet()
        assertEquals(60, allKitMoves.size)
        assertEquals(allKitMoves, EnergyMappings.bossMoveEntries.keys)

        for ((moveId, expected) in EnergyMappings.bossMoveEntries) {
            assertEquals(moveId, expected, EnergyMappings.bossMove(moveId, index))
            assertEquals(moveId, expected, EnergyMappings.bossMove(moveId))
        }
        assertNull(EnergyMappings.bossMove("missing_move", index))
    }

    @Test fun stagingEventsMatchEnergy3AndHandleOptionalEnergy4() {
        val index = loadRealIndex()
        val coreKeys = EnergyMappings.eventEntries.keys - EnergyMappings.optionalEnergy4Keys
        assertEquals(12, coreKeys.size)
        for (key in coreKeys) {
            val expected = EnergyMappings.eventEntries.getValue(key)
            assertEquals(key, expected, EnergyMappings.event(key, index))
        }

        // 二阶段映射：萨姆/黄仁勋/李彦宏专属，其余回退通用爆发
        assertEquals("phase2-altman", EnergyMappings.phase2Entry("hq", index).key)
        assertEquals("phase2-jensen", EnergyMappings.phase2Entry("exchange", index).key)
        assertEquals("phase2-baidu", EnergyMappings.phase2Entry("baidu", index).key)
        assertEquals("phase2-burst", EnergyMappings.phase2Entry("google", index).key)

        // 当 energy4.keys.txt 存在（PR #66 合入后）可精确命中；未合入时安全返回 null
        val withEnergy4 = EnergyArt.buildIndex(
            mapOf("energy4" to "boss-name-sweep\nboss-coin-rain\nteam-levelup\nempty\n")
        )
        assertEquals(EnergyArt.Entry("energy4", 0, "boss-name-sweep"), EnergyMappings.event("boss-name-sweep", withEnergy4))
        assertEquals(EnergyArt.Entry("energy4", 1, "boss-coin-rain"), EnergyMappings.event("boss-coin-rain", withEnergy4))
        assertEquals(EnergyArt.Entry("energy4", 2, "team-levelup"), EnergyMappings.event("team-levelup", withEnergy4))

        val withoutEnergy4 = EnergyArt.buildIndex(emptyMap())
        assertNull(EnergyMappings.event("boss-name-sweep", withoutEnergy4))
        assertNotNull(EnergyMappings.event("boss-name-sweep"))
        assertTrue(EnergyMappings.eventEntries.size == 15)
    }
}

package com.aitrainer.game

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VfxAtlasTest {
    private fun keysOf(sheet: VfxAtlas.Sheet): List<String> =
        VfxAtlas.parseKeys(File("../${sheet.keysTxt}").readText())

    @Test fun allThreeAtlasesAndKeysExistAndParse() {
        for (sheet in VfxAtlas.Sheet.entries) {
            assertTrue("Missing png: ${sheet.png}", File("../${sheet.png}").isFile)
            assertTrue("Missing keys: ${sheet.keysTxt}", File("../${sheet.keysTxt}").isFile)
            val keys = keysOf(sheet)
            assertEquals("Expected ${sheet.cols * sheet.rows} keys in ${sheet.keysTxt}", sheet.cols * sheet.rows, keys.size)
        }
    }

    @Test fun allSevenMotionsMapToValidRuneKeys() {
        val runeKeys = keysOf(VfxAtlas.Sheet.RUNES).toSet()
        val mapped = Staging.Motion.entries.map { VfxAtlas.runeFor(it) }
        assertEquals(7, mapped.toSet().size)
        for (k in mapped) {
            assertTrue("Missing rune key in runes.keys.txt: $k", k in runeKeys)
        }
    }

    @Test fun allRequiredT63KeysExist() {
        val pKeys = keysOf(VfxAtlas.Sheet.PARTICLES).toSet()
        for (k in listOf(
            "spark-dot", "photon-stream", "hit-spark-burst", "hit-spark-stars",
            "down-impact", "land-ring", "heal", "revive-pillar", "shield-bubble", "awaken-aura"
        )) {
            assertTrue("Missing particle key: $k", k in pKeys)
        }
        val dKeys = keysOf(VfxAtlas.Sheet.DUST).toSet()
        for (k in listOf("dust-down", "dust-ring", "dust-dash", "smoke-fade")) {
            assertTrue("Missing dust key: $k", k in dKeys)
        }
    }

    @Test fun particlePoolReusesSlotsAndHalvesInSoftMode() {
        val pool = VfxParticlePool(capacity = 8)
        repeat(20) {
            pool.emit(VfxAtlas.Sheet.PARTICLES, "spark-dot", 10f, 20f, life = 0.25f)
        }
        assertEquals(8, pool.activeCount)

        pool.update(0.30f)
        assertEquals(0, pool.activeCount)

        assertEquals(4, pool.emitCount(8, soft = true))
        assertEquals(8, pool.emitCount(8, soft = false))

        pool.emitDownImpact(74f, 220f, soft = true)
        assertTrue(pool.activeCount in 1..4)
        pool.clear()
        assertEquals(0, pool.activeCount)
    }
}

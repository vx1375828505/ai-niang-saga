package com.aitrainer.game

import org.junit.Assert.*
import org.junit.Test

class EnergyArtTest {
    private class Probe: SpellLayers {
        val layers = mutableListOf<String>()
        override fun show(id: String, u: Float, dy: Float, width: Float, opacity: Float,
                          turn: Float, height: Float, flip: Boolean) {
            assertTrue(id in EnergyArt.keys)
            assertTrue(u in 0f..1f && opacity in 0f..1f)
            assertTrue(width > 0f && height > 0f && dy.isFinite() && turn.isFinite())
            if (opacity > 0f) layers.add(id)
        }
    }

    @Test fun sixDistinctUltimates() {
        assertEquals(16,EnergyArt.keys.toSet().size)
        val actors = listOf("gpt","altman","liang","claude","musk","jensen")
        for ((index,actor) in actors.withIndex()) {
            assertNull(EnergyArt.ultimate(actor,"signature"))
            assertEquals(index,EnergyArt.ultimate(actor,"ult"))
            for (soft in listOf(false,true)) {
                val p = Probe()
                for (i in 0..100) p.ultimateArt(index,i/100f,soft)
                assertEquals(setOf("ult-$actor"),p.layers.toSet())
            }
        }
        assertNull(EnergyArt.ultimate("other","ult"))
    }

    @Test fun fourGradesAndContactWindow() {
        var previous = 0f
        for (level in 0..3) {
            assertEquals("aura-$level",EnergyArt.keys[EnergyArt.aura(level)])
            val strength = EnergyArt.strength(level)
            assertTrue(strength > previous && strength <= 1f)
            previous = strength
            val p = Probe()
            p.contactArt(level,-.001f,false)
            p.contactArt(level,1f,false)
            assertTrue(p.layers.isEmpty())
            p.contactArt(level,0f,false)
            assertEquals(level+1,p.layers.size)
            val reduced = Probe()
            reduced.contactArt(level,.2f,true)
            assertFalse("hit-shards" in reduced.layers)
        }
    }
}

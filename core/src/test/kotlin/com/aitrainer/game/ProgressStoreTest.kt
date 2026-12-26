package com.aitrainer.game

import org.junit.Assert.assertEquals
import org.junit.Test

class ProgressStoreTest {
    private class MemoryBag : ProgressBag {
        val ints = mutableMapOf<String, Int>()
        val longs = mutableMapOf<String, Long>()
        val strings = mutableMapOf<String, String>()
        var flushes = 0
        override fun getInt(key: String, default: Int) = ints[key] ?: default
        override fun getLong(key: String, default: Long) = longs[key] ?: default
        override fun getString(key: String, default: String) = strings[key] ?: default
        override fun putInt(key: String, value: Int) { ints[key] = value }
        override fun putLong(key: String, value: Long) { longs[key] = value }
        override fun putString(key: String, value: String) { strings[key] = value }
        override fun flush() { flushes++ }
    }

    @Test
    fun emptyBagUsesTheOldDefaults() {
        val saved = ProgressStore.read(MemoryBag())
        assertEquals(1, saved.episode)
        assertEquals(0, saved.totalSpend)
        assertEquals(0L, saved.fraction)
        assertEquals(0, saved.questIdx)
        assertEquals(Story.START_LV, saved.teamLv)
        assertEquals(Story.DRINKS, saved.drinks)
        assertEquals(-1, saved.px)
        assertEquals(-1, saved.py)
        assertEquals("", saved.party)
        assertEquals("", saved.world)
    }

    @Test
    fun writeKeepsTheOldPreferenceKeys() {
        val bag = MemoryBag()
        val saved = SavedProgress(
            episode = 3,
            totalSpend = 12,
            fraction = 40L,
            ledger = "gpt:1",
            field = "2,3",
            season = "1|",
            questIdx = 2,
            teamLv = 8,
            starter = "gpt",
            drinks = 4,
            px = 5,
            py = 6,
            party = "gpt:8:40",
            bench = "claude:7:30",
            activeIdx = 0,
            world = "v1",
            weather = "clear",
            zoneSpawns = "z:2"
        )
        ProgressStore.write(bag, saved)
        assertEquals(saved, ProgressStore.read(bag))
        assertEquals(1, bag.flushes)
        assertEquals(3, bag.ints["ep"])
        assertEquals("gpt:8:40", bag.strings["party"])
        assertEquals("z:2", bag.strings["zoneSpawns"])
    }
}

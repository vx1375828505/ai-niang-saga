package com.aitrainer.game

import org.junit.Assert.assertEquals
import org.junit.Test

class ProgressCodecTest {
    @Test
    fun memberTextKeepsTheOldSaveFormat() {
        val cards = CardDef("gpt", "GPT", "代码", "", 100, 10, 10, 10, emptyList())
        val members = listOf(
            Mon(cards, 7, 42, 100, 10, 10),
            Mon(cards.copy(id = "claude"), 3, 8, 90, 9, 9)
        )
        assertEquals("gpt:7:42|claude:3:8", ProgressCodec.encodeMembers(members))
        assertEquals(
            listOf(
                ProgressCodec.SavedMember("gpt", "7", "42"),
                ProgressCodec.SavedMember("claude", "3", "8"),
                ProgressCodec.SavedMember("bad", "x", "1")
            ),
            ProgressCodec.decodeMembers("gpt:7:42|claude:3:8|skip|bad:x:1")
        )
    }

    @Test
    fun spawnCooldownsDropEmptyAndNonPositiveEntries() {
        assertEquals("a:2,b:1", ProgressCodec.encodeSpawns(linkedMapOf("a" to 2, "b" to 1)))
        assertEquals(mapOf("a" to 2), ProgressCodec.decodeSpawns("a:2,:4,b:0,c:x,"))
    }
}

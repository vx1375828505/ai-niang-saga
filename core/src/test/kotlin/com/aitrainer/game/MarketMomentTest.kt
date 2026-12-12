package com.aitrainer.game

import com.badlogic.gdx.utils.JsonReader
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class MarketMomentTest {
    @Test fun sideBattlesAndFutureChaptersAreExcluded() {
        assertNull(MarketMoment.forQuest(null, "kimi"))
        assertNull(MarketMoment.forQuest("join", "kimi"))
        for (progress in 0..Story.QUESTS.size) {
            val replay = MarketMoment.unlocked(progress, "kimi")
            assertEquals(Story.QUESTS.take(progress).drop(1).map { it.id }, replay.map { it.id })
        }
        assertEquals("qianwen", MarketMoment.forQuest("arena2023", "doubao")?.speaker)
        assertEquals("doubao", MarketMoment.forQuest("arena2023", "qianwen")?.speaker)
    }

    @Test fun aTacticCanBeSpentOnlyOncePerFight() {
        for (beat in MarketMoment.unlocked(9, "doubao")) {
            assertEquals(2, beat.options.distinct().size)
            assertNull(beat.choose(-1))
            assertNull(beat.choose(2))
            assertEquals(beat.options[1], beat.choose(1))
            assertNull(beat.choose(0))
            assertEquals(1, beat.selected)
            assertNull(MarketMoment.forQuest(beat.id, "doubao")?.selected)
        }
        assertEquals(1.5f, MarketMoment.Tactic.PUSH.power, 0f)
        assertEquals(0f, MarketMoment.Tactic.PAUSE.counter, 0f)
        assertEquals(.5f, MarketMoment.Tactic.SPLIT.counter, 0f)
    }

    @Test fun eachBranchHasDialogueInEveryLanguage() {
        for (lang in I18n.Lang.entries) {
            val copy = JsonReader().parse(File("../content/lang/${lang.code}.json").readText())
            val beats = MarketMoment.unlocked(Story.QUESTS.size, "kimi")
            assertEquals(8, beats.size)
            for (beat in beats) {
                val key = "live.${beat.id}"
                for (suffix in listOf("title", "ask", "pick0", "pick1", "end0", "end1")) {
                    assertTrue("$lang $key.$suffix", copy.getString("$key.$suffix").isNotBlank())
                }
                assertNotEquals(copy.getString("$key.end0"), copy.getString("$key.end1"))
                for (opt in beat.options) assertTrue(copy.has("live.${opt.name}"))
                assertTrue(File("../art/hd_android/${beat.speaker}.png").exists())
            }
        }
    }
}

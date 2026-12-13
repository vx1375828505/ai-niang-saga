package com.aitrainer.game

import java.io.File
import org.junit.Test
import org.junit.Assert.*

class SpellScoreTest {
    @Test fun allSkillsHaveDistinctCues() {
        val assets = File("../art/vfx")
        val score = SpellScore(assets.resolve("sheets.txt").readText(), assets.resolve("score.txt").readText())
        for (i in score.pages.indices) assertTrue(assets.resolve("sheet$i.png").isFile)
        val market = Market(File("../content/market.json").readText())
        val used = mutableSetOf<Triple<String,Motion,String>>()
        fun verify(actor: String, skill: String, rank: Int = 0) {
            val s = score.resolve(actor,skill,rank)
            assertTrue("$actor $skill $rank", used.add(Triple(s.crest,s.motion,s.subject)))
            if (skill.startsWith("art.")) assertEquals(s,score.resolve(actor,skill,Market.gates.lastIndex))
        }
        for ((id,p) in market.profiles) {
            if (p.skills.isEmpty()) continue
            for (skill in p.skills.keys - "signature") verify(id,skill)
            for (rank in Market.gates.indices) {
                verify(id,"signature",rank)
                verify(id,"art.$rank",rank)
            }
        }
        for (boss in Story.PEOPLE) for (skill in boss.skills) verify(boss.id,skill.id)
        for (beast in Wild.all) for (skill in listOf("pulse","surge")) verify(beast.id,skill)
        assertEquals(795,used.size)
        assertEquals(used.size,score.size)
        assertEquals(Motion.entries.toSet(),used.map { it.second }.toSet())
    }
}

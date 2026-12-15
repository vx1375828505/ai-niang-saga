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
            for (soft in listOf(true,false)) {
                var sampled = false
                for (sample in 16..62 step 2) {
                    val t = sample/100f
                    val probe = object : SpellLayers {
                        override fun show(id:String,u:Float,dy:Float,width:Float,opacity:Float,
                                          turn:Float,height:Float,flip:Boolean) {
                            if (id != s.particleSubject() || opacity < .04f || height < 1f || width < 1f) return
                            for (lane in 0..3) {
                                val point=CastParticles.trail(t,.35f,lane,u,dy,width,13)
                                assertTrue(point.u.isFinite() && point.dy.isFinite())
                                assertTrue(point.alpha in 0f..1f && point.size in .3f..4f)
                            }
                            sampled=true
                        }
                    }
                    probe.animate(s,t,skill=="signature",soft,1f)
                }
                assertTrue("Missing particle source: $actor/$skill/$rank",sampled)
            }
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

    @Test fun bossUltsBorrowACue() {
        val assets = File("../art/vfx")
        val score = SpellScore(assets.resolve("sheets.txt").readText(), assets.resolve("score.txt").readText())
        for (actor in listOf("gpt","altman","liang","claude","musk","jensen"))
            for (rank in Market.gates.indices) assertNotNull(score.resolve(actor,"ult",rank))
        assertEquals(score.resolve("gpt","signature",Market.gates.lastIndex), score.resolve("gpt","ult",0))
        assertEquals(score.resolve("musk","rocket",0), score.resolve("musk","ult",0))
    }
}

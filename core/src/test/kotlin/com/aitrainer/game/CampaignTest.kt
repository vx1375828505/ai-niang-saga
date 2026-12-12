package com.aitrainer.game

import com.badlogic.gdx.utils.JsonReader
import java.io.File
import org.junit.Test
import org.junit.Assert.*

class CampaignTest {
    private fun data(name: String) = File("../content/$name.json").readText()
    private val market = Market(data("market"))

    @Test fun everyStarterCanFindEveryCardWithoutPayingForCamp() {
        val ids = market.profiles.filterValues { it.skills.isNotEmpty() }.keys
        assertEquals(28,ids.size)
        for (starter in Campaign.starters) {
            val found = mutableSetOf<String>()
            var start = Campaign.Cell(Story.START_X,Story.START_Y)
            fun walk(x: Int, y: Int, progress: Int): List<Campaign.Cell> {
                val goal = Campaign.Cell(x,y)
                val path = Campaign.route(start,goal,progress,found::contains)
                assertTrue("$starter chapter $progress @ $goal",path.isNotEmpty())
                assertEquals(goal,path.last())
                var prev = start
                for (p in path) {
                    assertEquals(1,kotlin.math.abs(prev.x-p.x)+kotlin.math.abs(prev.y-p.y))
                    assertNotEquals('H',Story.tile(p.x,p.y))
                    if (p != goal) {
                        assertTrue(Story.walkable(Story.tile(p.x,p.y)))
                        assertFalse(Story.NPCS.any { it.x==p.x && it.y==p.y && Campaign.visible(it,progress,found::contains) })
                    }
                    prev = p
                }
                return path
            }
            Story.QUESTS.forEachIndexed { i, q ->
                val path = walk(q.atX,q.atY,i)
                start = if (q.npc != null) path.dropLast(1).lastOrNull() ?: start else path.last()
                if (q.npc == null) walk(q.atX,q.atY,i)
                Campaign.reward(q,starter)?.let { assertTrue(found.add(it)) }
            }
            val side = Story.NPCS.filter { it.recruit && Campaign.visible(it,9,found::contains) }
            for (npc in side) walk(npc.x,npc.y,9)
            for (b in Wild.all) walk(b.x,b.y,9)
            assertEquals(ids,found+side.map { it.id })
        }
    }

    @Test fun projectsUseActualPreUpgradePricesAtAllTiers() {
        for ((id,p) in market.profiles) {
            if (p.skills.isEmpty()) continue
            if (id in Support.ids) {
                assertNull(market.project(id,false,1))
                continue
            }
            for (tier in 0..10) {
                val spent = Market.gates[tier] * Market.USD
                val goal = Market.gates[tier+1] * Market.USD
                market.restore("$id:$spent")
                for (effort in 0..3) for (opt in listOf(false,true)) for (size in 0..2) {
                    market.effort = effort
                    val batch = requireNotNull(market.project(id,opt,size))
                    val single = market.quote(id,"signature",tier,opt)
                    assertEquals(batch.times*single.fee,batch.fee)
                    assertEquals(batch.times*single.input,batch.input)
                    assertEquals(batch.times*single.output,batch.output)
                    assertTrue(batch.input >= 0L && batch.output >= 0L && batch.times > 0L)
                    assertTrue(spent + batch.fee - single.fee < goal)
                    assertEquals(spent,market.spent(id))
                    assertFalse(batch.fits(batch.fee))
                    assertTrue(batch.fits(batch.fee+1))
                }
                market.charge(id,goal-spent-1)
                val last = requireNotNull(market.project(id,false,2))
                assertEquals(1L,last.times)
                market.charge(id,last.fee)
                assertEquals(tier+1,market.tier(id))
            }
            assertNull(market.project(id,true,2))
        }
    }

    @Test fun rematchesDoNotPayStoryRewardsAndRecordsRoundTrip() {
        val record = SeasonRecord()
        for (q in Story.QUESTS.drop(1)) {
            val b = Campaign.replayBoss(q,"doubao",24)
            assertNull(b.after)
            assertEquals(0,b.refund)
            assertTrue(b.lv>=28)
            repeat(2) { record.win(q.id) }
        }
        assertEquals(8,record.medals.size)
        assertEquals(16,record.victories)
        record.restore(record.encode(),2)
        assertEquals(setOf("launch2022"),record.medals)
        record.restore("",9)
        assertTrue(record.medals.isEmpty())
        assertEquals(0,record.victories)
    }

    @Test fun threeLanguageSaveExportRestoresBenchLedgerAndMedals() {
        I18n.load({ File("../$it").readText() })
        val member = SaveFile.Member("doubao",12,100,400,100,80)
        val d = SaveFile.Data("小明","P123","TEST-TEST","time","1.0.0",2,2100,101L,"doubao:2100000000101",
            "3,0,1,2,3,4,5,6",0,0,0,14,18,listOf(member),0,0,0,
            SaveFile.StoryState(3,12,"doubao",3),listOf(member.copy(id="gpt")),"8|launch2022")
        for (lang in I18n.Lang.entries) {
            I18n.set(lang)
            val raw = SaveFile.toMarkdown(d,"team")
            val ok = SaveFile.parse(raw.replace("\n","\r\n")) as SaveFile.Result.Ok
            assertEquals(d,ok.data)
            assertTrue(SaveFile.parse(raw.replace("8|launch2022","10|launch2022")) is SaveFile.Result.Bad)
            val copy = JsonReader().parse(data("lang/${lang.code}"))
            for (n in Story.NPCS.filter { it.recruit }) {
                assertTrue(n.id,copy.has("side.${n.id}.win"))
                assertTrue(n.id,n.lines>0 || copy.has("side.${n.id}.hi"))
            }
        }
    }
}

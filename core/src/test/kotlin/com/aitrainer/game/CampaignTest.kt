package com.aitrainer.game

import com.aitrainer.game.world.Dungeons
import com.aitrainer.game.world.Layouts
import com.aitrainer.game.world.MapLayout
import com.aitrainer.game.world.Cell as WorldCell
import com.aitrainer.game.world.WorldTree
import com.badlogic.gdx.utils.JsonReader
import java.io.File
import org.junit.Test
import org.junit.Assert.*

class CampaignTest {
    private fun data(name: String) = File("../content/$name.json").readText()
    private val market = Market(data("market"))

    private fun layoutReachable(l: MapLayout, target: WorldCell): Boolean {
        val seen = HashSet<WorldCell>()
        val q = ArrayDeque<WorldCell>()
        seen.add(l.entry)
        q.add(l.entry)
        val dirs = listOf(0 to -1, 0 to 1, -1 to 0, 1 to 0)
        while (q.isNotEmpty()) {
            val c = q.removeFirst()
            if (c == target) return true
            for ((dx, dy) in dirs) {
                val nx = c.x + dx
                val ny = c.y + dy
                if (nx !in 0 until l.w || ny !in 0 until l.h) continue
                val next = WorldCell(nx, ny)
                if (!seen.add(next)) continue
                val isGoal = next == target
                if (!isGoal && !l.walkable(nx, ny)) continue
                if (!isGoal && l.tile(nx, ny) == 'H') continue
                if (isGoal || l.walkable(nx, ny)) q.add(next)
            }
        }
        return false
    }

    @Test fun everyStarterCanFindEveryCardWithoutPayingForCamp() {
        val ids = market.profiles.filterValues { it.skills.isNotEmpty() }.keys
        assertEquals(28, ids.size)

        // T18 / T21: musk2026 no longer grants grok; arena2023 fights ernie instead of recruiting a second partner.
        assertNull(Story.QUESTS.first { it.id == "musk2026" }.boss?.after)
        for (starter in Campaign.starters) {
            assertNull(Campaign.reward(Story.QUESTS.first { it.id == "arena2023" }, starter))
            assertEquals("ernie", Campaign.replayBoss(Story.QUESTS.first { it.id == "arena2023" }, starter, 10).foe)
        }

        val storyFound = Campaign.starters.toMutableSet()
        for (q in Story.QUESTS) {
            Campaign.reward(q, Campaign.starters.first())?.let { storyFound.add(it) }
        }
        val dungeonFound = Dungeons.ALL.map { it.id }.filter { it in ids }.toSet()
        assertTrue("grok" in dungeonFound)
        assertEquals(ids, storyFound + dungeonFound)

        // All 32 WorldTree maps must be connected by portals and internally walkable without camp tiles.
        val mapSeen = HashSet<String>()
        val mapQueue = ArrayDeque<String>()
        mapSeen.add(WorldTree.PLAZA)
        mapQueue.add(WorldTree.PLAZA)
        while (mapQueue.isNotEmpty()) {
            val id = mapQueue.removeFirst()
            val l = Layouts.of(id)!!
            for (p in l.portals) {
                if (mapSeen.add(p.to)) mapQueue.add(p.to)
            }
        }
        assertEquals(32, mapSeen.size)

        for (node in WorldTree.WORLD) {
            val l = requireNotNull(Layouts.of(node.id))
            l.building?.let { assertTrue("${node.id} building door", layoutReachable(l, it.door)) }
            l.assoc?.let { assertTrue("${node.id} assoc door", layoutReachable(l, it.door)) }
            l.board?.let { assertTrue("${node.id} board", layoutReachable(l, it.use)) }
            for (p in l.portals) assertTrue("${node.id} portal -> ${p.to}", layoutReachable(l, WorldCell(p.x, p.y)))
            for (g in l.gates) assertTrue("${node.id} gate ${g.dungeon}", layoutReachable(l, g.at))
            for (n in l.npcs) assertTrue("${node.id} npc ${n.id}", layoutReachable(l, n.at))
            for (s in l.spawns) {
                val anchor = s.rect.cells().firstOrNull { l.walkable(it.x, it.y) }
                assertNotNull("${node.id} spawn ${s.id} walkable", anchor)
                assertTrue("${node.id} spawn ${s.id} reachable", layoutReachable(l, anchor!!))
            }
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

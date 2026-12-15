package com.aitrainer.game.world

import com.aitrainer.game.Market
import com.aitrainer.game.Story
import com.aitrainer.game.Wild
import java.io.File
import org.junit.Assert.*
import org.junit.Test

/** 32 张图 + 26 个副本 + 野怪精英怪（2026-12-15）的框架检查 */
class WorldLayoutTest {
    private val market = Market(File("../content/market.json").readText())

    @Test fun everyWorldNodeHasExactlyOneLayout() {
        val world = WorldTree.WORLD.map { it.id }
        assertEquals(world.size, world.toSet().size)
        assertEquals(world.toSet(), MapLayouts.ALL.map { it.id }.toSet())
        assertEquals(MapLayouts.ALL.size, MapLayouts.ALL.map { it.id }.toSet().size)
        assertTrue("至少 30 张图", world.size >= 30)
        // 主线 8 张图原样保留
        assertEquals(WorldTree.STORY_MAPS.toSet(), WorldTree.NODES.map { it.id }.toSet())
        for (l in MapLayouts.ALL) {
            assertEquals(l.id, l.h, l.rows.size)
            l.rows.forEach { assertEquals(l.id, l.w, it.length) }
            assertTrue(l.id, l.walkable(l.entry.x, l.entry.y))
        }
    }

    @Test fun worldTreeIsConnectedFromPlaza() {
        assertEquals(WorldTree.PLAZA, WorldTree.WORLD.single { it.parent == null }.id)
        for (n in WorldTree.WORLD) {
            val path = WorldTree.pathFromPlaza(n.id)
            assertEquals(n.id, WorldTree.PLAZA, path.first())
            assertEquals(n.id, n.depth + 1, path.size)
            assertTrue(n.angleDeg in 0..359)
        }
    }

    @Test fun portalsFollowTheTreeAndLandOnWalkableTiles() {
        for (l in MapLayouts.ALL) {
            val n = WorldTree.node(l.id)!!
            val expected = (listOfNotNull(n.parent) + WorldTree.children(l.id).map { it.id }).toSet()
            assertEquals(l.id, expected, l.portals.map { it.to }.toSet())
            for (p in l.portals) {
                assertTrue("${l.id}->${p.to}", l.tile(p.x, p.y) == 'P')
                assertTrue("${l.id}->${p.to} arrive", l.walkable(p.arrive.x, p.arrive.y))
                // 传送过去，落在对面那张图通回来的门旁边
                val back = Layouts.teleport(l.id, p.to)!!
                assertTrue("${l.id}->${p.to} 落点", Layouts.of(p.to)!!.walkable(back.x, back.y))
            }
        }
    }

    @Test fun plazaIsTheGrandHub() {
        val plaza = Layouts.of(WorldTree.PLAZA)!!
        assertTrue(plaza.w * plaza.h >= MapLayouts.ALL.filter { it.id != WorldTree.PLAZA }.maxOf { it.w * it.h })
        assertNotNull(plaza.board)
        assertNotNull(plaza.assoc)
        assertNotNull(plaza.camp)
        assertTrue(plaza.portals.size >= 8)
        assertTrue(plaza.reservedPads.isNotEmpty())
    }

    @Test fun startersPlusDungeonsCoverEveryAiExactlyOnce() {
        val all = market.profiles.keys
        val starters = Dungeons.STARTERS.toSet()
        val dg = Dungeons.ALL.map { it.id }
        assertEquals(3, starters.size)
        assertEquals(dg.size, dg.toSet().size)
        assertTrue((starters intersect dg.toSet()).isEmpty())
        assertEquals(all, starters + dg)
        assertEquals(all.size - 3, dg.size)
    }

    @Test fun everyDungeonHasAnEntranceOnItsMap() {
        for (d in Dungeons.ALL) {
            val l = Layouts.of(d.nodeId)
            assertNotNull(d.id, l)
            if (d.kind == Dungeons.Kind.MAIN) {
                // 主线 Boss 副本 = 走进这张图的大楼
                assertNotNull(d.id, l!!.building)
                assertNotNull(d.id, d.mainQuest)
            } else {
                val gate = l!!.gateOf(d.id)
                assertNotNull("${d.id} 没有入口", gate)
                assertEquals('G', l.tile(gate!!.at))
                assertEquals(d.kind == Dungeons.Kind.BOSS, gate.big)
                assertEquals(d.id, d.nodeId, Layouts.gateOf(d.id)!!.first.id)
            }
            assertTrue(d.id, d.unlockQuest in Story.QUESTS.indices)
            assertTrue(d.id, d.lv >= Story.START_LV)
        }
        // 门不能指向不存在的副本
        MapLayouts.ALL.flatMap { it.gates }.forEach { assertNotNull(it.dungeon, Dungeons.of(it.dungeon)) }
        assertEquals("claude 和 gemini 都是 Boss 副本",
            setOf(Dungeons.Kind.MAIN, Dungeons.Kind.BOSS),
            setOf(Dungeons.of("claude")!!.kind, Dungeons.of("gemini")!!.kind))
    }

    @Test fun dungeonsAreNotWeakAndBossesAreTougher() {
        val n = Dungeons.Tunings.NORMAL
        val b = Dungeons.Tunings.BOSS
        assertTrue(n.hpMul >= 2f && n.atkMul > 1f && n.defMul > 1f)
        assertTrue(b.hpMul > n.hpMul && b.atkMul > n.atkMul && b.defMul > n.defMul && b.ult)
        val s = WorldState()
        for (d in Dungeons.ALL) {
            val r = Dungeons.run(d, teamLv = 6, state = s)
            assertFalse(r.isReplay)
            assertTrue(d.id, r.foeLv > 6)
            assertTrue(d.id, r.guard in Wild.byId)
        }
    }

    @Test fun firstWinRecruitsOnceAndReplayNeverRecruits() {
        val d = Dungeons.of("gemini")!!
        val s0 = WorldState()
        assertEquals(Dungeons.Status.STORY_LOCKED, Dungeons.status(d, 0, s0))
        assertEquals(Dungeons.Status.READY, Dungeons.status(d, d.unlockQuest, s0))
        val w1 = Dungeons.win(d, s0, owned = setOf("kimi"), drinks = 0)
        assertEquals("gemini", w1.recruit)
        assertEquals(Dungeons.Status.CLEARED, Dungeons.status(d, d.unlockQuest, w1.state))
        val w2 = Dungeons.win(d, w1.state, owned = setOf("kimi", "gemini"), drinks = 0)
        assertNull(w2.recruit)
        assertTrue(w2.reward.drinks > 0)
        val w3 = Dungeons.win(d, w2.state, owned = setOf("kimi", "gemini"), drinks = 0)
        assertTrue(w3.reward.drinks <= w2.reward.drinks)
        // 重打越来越难，有上限
        val lv1 = Dungeons.run(d, 20, w1.state).foeLv
        val lvMax = Dungeons.run(d, 20, w1.state.copy(dungeonWins = mapOf("gemini" to 999))).foeLv
        assertTrue(lvMax > lv1)
        assertEquals(20 + 3 + ReplayRules.MAX_EXTRA_LV, lvMax)
        // 已经有她（老存档）→ 第一次打赢也不重复加
        assertNull(Dungeons.win(Dungeons.of("cohere")!!, s0, setOf("cohere"), 0).recruit)
    }

    @Test fun oldSavesKeepEveryoneTheyOwn() {
        val owned = setOf("kimi", "gpt", "suno", "deepseek")
        val s = WorldState().reconcile(questIdx = 5, owned = owned)
        assertTrue("suno" in s.dungeons)
        assertTrue("gpt" in s.dungeons)      // launch2022 已打过
        assertTrue("deepseek" in s.dungeons) // ds2025 已过
        assertFalse("claude" in s.dungeons)  // distill2026 还没到
        assertFalse("kimi" in s.dungeons)    // 开局搭档没有副本
        // 存档往返 + 乱码容错
        val w = s.winDungeon("suno").winDungeon("suno")
        val back = WorldState.decode(w.encode(), 5)
        assertEquals(w.dungeons, back.dungeons)
        assertEquals(w.dungeonWins, back.dungeonWins)
        val junk = WorldState.decode(w.encode() + "|dg=nope,gemini|dw=nope:3,gemini:-1", 5)
        assertFalse("nope" in junk.dungeons)
        assertFalse("nope" in junk.dungeonWins)
        // 1.5.0 存档没有 dg/dw 字段也能读
        val old = WorldState.decode(WorldState().encode().substringBefore("|dg="), 5).reconcile(5, owned)
        assertTrue("suno" in old.dungeons)
    }

    @Test fun everyMapHasWildAndEliteMonsters() {
        for (l in MapLayouts.ALL) {
            assertTrue(l.id, l.spawns.any { !it.elite })
            assertEquals(l.id, 1, l.spawns.count { it.elite })
            for (z in l.spawns) {
                assertTrue(z.id, z.beasts.isNotEmpty() && z.beasts.all { it in Wild.byId })
                assertTrue(z.id, z.rect.cells().any { l.walkable(it.x, it.y) })
            }
        }
        assertTrue(Spawns.level(10, 1, 2, elite = true) > Spawns.level(10, 1, 2, elite = false))
    }

    @Test fun everyNewMapHasNamesInAllLanguages() {
        for (lang in listOf("zh-Hans", "zh-Hant", "en")) {
            val text = File("../content/lang/$lang.json").readText()
            for (n in WorldTree.WORLD) {
                assertTrue("$lang region.${n.id}", "\"region.${n.id}\"" in text)
            }
        }
    }
}

package com.aitrainer.game.world

import com.aitrainer.game.I18n
import com.aitrainer.game.Market
import com.aitrainer.game.SaveFile
import com.aitrainer.game.Story
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class WorldTest {
    private val bossQuests = Story.QUESTS.filter { it.boss != null }

    // ---------- 1 拓扑 ----------

    @Test fun treeIsConnectedAndRootedAtPlaza() {
        val ids = WorldTree.NODES.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertEquals(WorldTree.PLAZA, WorldTree.NODES.single { it.parent == null }.id)
        for (n in WorldTree.NODES) {
            val path = WorldTree.pathFromPlaza(n.id)
            assertEquals(WorldTree.PLAZA, path.first())
            assertEquals(n.id, path.last())
            assertEquals(n.depth + 1, path.size)
            n.parent?.let { assertEquals(WorldTree.node(it)!!.depth + 1, n.depth) }
            assertTrue(n.angleDeg in 0..359)
        }
        assertTrue(WorldTree.pathFromPlaza("nope").isEmpty())
        assertEquals(0.0 to 0.0, WorldTree.position(WorldTree.PLAZA))
        assertEquals("N", WorldTree.direction("launch"))
        assertEquals("S", WorldTree.direction("exchange"))
        assertEquals("W", WorldTree.direction("jungle"))
    }

    @Test fun oneBossPerMapAndEveryStoryBossHasAMap() {
        val withBoss = WorldTree.NODES.filter { it.bossQuest != null }
        assertEquals(bossQuests.map { it.id }.toSet(), withBoss.map { it.bossQuest }.toSet())
        assertEquals(withBoss.size, withBoss.map { it.bossQuest }.toSet().size)
        for (n in withBoss) {
            val inside = WorldTree.interiorOf(n.id)!!
            assertEquals(n.bossQuest, inside.bossQuest)
            assertEquals(Story.QUESTS.first { it.id == n.bossQuest }.boss!!.foe, inside.bossFoe)
            assertTrue(n.art.boss.isNotEmpty())
            assertTrue("${n.art.legacyBg} 缺图", File("../" + n.art.legacyBg).exists())
        }
        WorldTree.NODES.filter { it.bossQuest == null }.forEach { assertNull(WorldTree.interiorOf(it.id)) }
        // 每段主线都落在唯一一张图上
        for (q in Story.QUESTS) assertEquals(q.id, 1, WorldTree.NODES.count { q.id in it.storyQuests })
    }

    @Test fun everyLegacyTileLandsOnAKnownMap() {
        for (y in 0 until Story.H) for (x in 0 until Story.W) assertTrue(WorldTree.has(WorldTree.nodeForLegacy(x, y)))
        assertEquals(WorldTree.PLAZA, WorldTree.nodeForLegacy(Story.START_X, Story.START_Y))
    }

    // ---------- 2 门槛 ----------

    @Test fun thresholdsRiseWithStoryAndStayFarBelowCardLimit() {
        assertEquals(bossQuests.size, BossGates.TABLE.size)
        BossGates.TABLE.zipWithNext().forEach { (a, b) ->
            assertTrue(BossGates.questIndex(a.questId) < BossGates.questIndex(b.questId))
            assertTrue(a.thresholdUsd < b.thresholdUsd)
            assertTrue(a.stars <= b.stars)
        }
        assertEquals(0L, BossGates.TABLE.first().thresholdUsd)
        BossGates.TABLE.forEach {
            assertTrue(it.stars in 1..5)
            assertTrue(it.thresholdUsd * 10 <= 1_200_000)
            assertEquals(Story.QUESTS.first { q -> q.id == it.questId }.boss!!.lv, it.recommendedLv)
        }
    }

    @Test fun checkReportsStatusAndGap() {
        val w = WorldState()
        val hq = BossGates.gate("hq")!!
        val idx = BossGates.questIndex(hq.questId)
        val locked = BossGates.check("hq", idx - 1, 0L, w)!!
        assertEquals(BossGates.Status.STORY_LOCKED, locked.status)
        assertFalse(locked.canChallenge)
        assertEquals(hq.thresholdNano, locked.gapNano)

        val short = BossGates.check("hq", idx, 30 * Market.USD + 5, w)!!
        assertEquals(BossGates.Status.NEED_SPEND, short.status)
        assertEquals(hq.thresholdNano - 30 * Market.USD - 5, short.gapNano)

        val ready = BossGates.check("hq", idx, hq.thresholdNano, w)!!
        assertEquals(BossGates.Status.READY, ready.status)
        assertTrue(ready.canChallenge)
        assertEquals(0L, ready.gapNano)
        assertFalse(ready.isReplay)

        // 达标后写进 unlocked：退款让总消费掉下去也不再锁
        val sticky = BossGates.check("hq", idx, 0L, w.unlock("hq"))!!
        assertEquals(BossGates.Status.READY, sticky.status)

        val done = BossGates.check("hq", idx + 1, 0L, w)!!
        assertEquals(BossGates.Status.CLEARED, done.status)
        assertTrue(done.canChallenge && done.isReplay)

        assertNull(BossGates.check("jungle", 0, 0L, w))
        val board = BossGates.board(idx, 0L, w)
        assertEquals(BossGates.TABLE.size, board.size)
        assertEquals(board.map { it.thresholdNano }.sorted(), board.map { it.thresholdNano })
    }

    // ---------- 3 反复挑战 ----------

    @Test fun replayScalesNeverRecruitsNeverRefunds() {
        for (q in bossQuests) {
            var last = 0
            for (wins in 0..8) {
                val b = ReplayRules.opponent(q.id, "doubao", 10, wins)
                assertNull(b.after)
                assertEquals(0, b.refund)
                assertEquals(q.boss!!.foe, b.foe)
                assertTrue(b.lv >= q.boss!!.lv && b.lv >= last)
                assertTrue(b.lv <= maxOf(q.boss!!.lv, 10 + 4 + ReplayRules.MAX_EXTRA_LV))
                last = b.lv
            }
        }
        assertEquals(2, ReplayRules.reward(0, 3).drinks)
        assertEquals(1, ReplayRules.reward(4, 3).drinks)
        assertEquals(0, ReplayRules.reward(4, 99).drinks)
        assertEquals(1, ReplayRules.reward(0, 98).drinks)
        assertNull(ReplayRules.reward(0, 0).recruit)
    }

    // ---------- 存档 ----------

    @Test fun stateRoundTripsAndToleratesJunk() {
        val idx = BossGates.questIndex("deepseek2025")
        val w = WorldState().enter("datacenter", 3, 4).enterInterior().unlock("datacenter")
            .winReplay("launch").winReplay("launch").winReplay("hq")
        assertEquals(w.reconcile(idx), WorldState.decode(w.encode(), idx))
        assertTrue(w.inInterior)
        assertEquals(2, w.wins("launch"))
        // 野外图没有大厦；未知 id 不改状态
        assertFalse(WorldState().enter("jungle").enterInterior().inInterior)
        assertEquals("plaza", WorldState().enter("mars").currentMapId)

        val junk = WorldState.decode("v1|map=mars|in=1|x=abc|unlocked=moon,hq|wins=hq:x,launch:-2,valley:3|zzz", 0)
        assertEquals(WorldTree.PLAZA, junk.currentMapId)
        assertFalse(junk.inInterior)
        assertEquals(-1, junk.mapX)
        assertEquals(setOf("hq"), junk.unlocked)
        assertEquals(mapOf("valley" to 3), junk.replayWins)
        // 将来更高版本或乱码：不崩，按老存档迁移
        assertEquals(WorldState.migrate(2, -1, -1), WorldState.decode("garbage", 2))
    }

    @Test fun legacySavesMigrateWithoutNewGatesBlockingThem() {
        for (q in 0..Story.QUESTS.size) {
            val w = WorldState.decode("", q, Story.START_X, Story.START_Y)
            assertEquals(WorldTree.PLAZA, w.currentMapId)
            assertFalse(w.inInterior)
            assertEquals(-1, w.mapX)
            for (g in BossGates.TABLE) {
                val gi = BossGates.questIndex(g.questId)
                val c = BossGates.check(g.nodeId, q, 0L, w)!!
                when {
                    gi < q -> assertEquals(BossGates.Status.CLEARED, c.status)
                    gi == q -> assertEquals("v1.5.0 正在打的 Boss 不被门槛卡住", BossGates.Status.READY, c.status)
                    else -> assertEquals(BossGates.Status.STORY_LOCKED, c.status)
                }
            }
        }
        val dc = Story.building("datacenter")
        assertEquals("datacenter", WorldState.migrate(5, dc.doorX, dc.doorY).currentMapId)
        assertEquals(WorldTree.PLAZA, WorldState.migrate(5, 0, 0).currentMapId)
    }

    @Test fun saveFileKeepsWorldAndReadsOldFiles() {
        I18n.load({ path -> File("../$path").takeIf { it.exists() }?.readText() })
        val base = SaveFile.Data("玩家", "PABCDEFGH", "ABCD-EFGH", "2026-12-15 00:00:00", "1.5.0", 1, 120, 0L,
            "", "", 0, 0, 1, Story.START_X, Story.START_Y,
            listOf(SaveFile.Member("doubao", 6, 10, 10, 5, 5)), 0, 0, 0,
            SaveFile.StoryState(3, 12, "doubao", 3))
        val w = WorldState().enter("hq").enterInterior().winReplay("launch").reconcile(3).encode()

        val withWorld = SaveFile.parse(SaveFile.toMarkdown(base.copy(world = w), "豆包 Lv6"))
        assertTrue(withWorld is SaveFile.Result.Ok)
        assertEquals(w, (withWorld as SaveFile.Result.Ok).data.world)

        // v1.5.0 写的文件：没有 world 字段
        val old = SaveFile.parse(SaveFile.toMarkdown(base, "豆包 Lv6"))
        assertTrue(old is SaveFile.Result.Ok)
        val data = (old as SaveFile.Result.Ok).data
        assertEquals("", data.world)
        assertFalse(SaveFile.toMarkdown(base, "").contains("\"world\""))
        val migrated = WorldState.decode(data.world, data.story!!.q, data.px, data.py)
        assertEquals(setOf("launch"), migrated.cleared)
        assertTrue("hq" in migrated.unlocked)
    }
}

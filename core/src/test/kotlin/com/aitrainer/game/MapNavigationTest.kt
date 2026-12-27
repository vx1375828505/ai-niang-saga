package com.aitrainer.game

import com.aitrainer.game.battle.EnemyDirectorParams
import com.aitrainer.game.world.Dungeons
import com.aitrainer.game.world.Layouts
import com.aitrainer.game.world.MapNavigation
import com.aitrainer.game.world.WorldTree
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MapNavigationTest {

    @Test
    fun unitStatsMatchesStorySixPercentPerLevelFormula() {
        val def = CardDef(
            id = "test_ai",
            name = "Test",
            type = "流量",
            art = "test_ai",
            hp = 400,
            atk = 100,
            df = 80,
            spd = 60,
            skills = emptyList()
        )
        val lv1 = UnitStats.buildUnit(def, 1)
        assertEquals(400, lv1.hpMax)
        assertEquals(400, lv1.hp)
        assertEquals(115, lv1.atk)
        assertEquals(90, lv1.df)

        val lv6 = UnitStats.buildUnit(def, 6)
        assertEquals(520, lv6.hpMax)
        assertEquals(150, lv6.atk)
        assertEquals(117, lv6.df)

        val elite = UnitStats.buildUnit(def, 1, Dungeons.Tunings.ELITE)
        assertTrue(elite.hpMax > lv1.hpMax)
        assertTrue(elite.atk >= lv1.atk)

        val baselineScaled = UnitStats.applyEnemyDirectorScaling(lv1, EnemyDirectorParams())
        assertEquals(lv1.hpMax, baselineScaled.hpMax)
        assertEquals(lv1.atk, baselineScaled.atk)
        assertEquals(lv1.atk0, baselineScaled.atk0)
        assertEquals(lv1.df, baselineScaled.df)

        val buffed = UnitStats.applyEnemyDirectorScaling(
            lv1,
            EnemyDirectorParams(hpMul = 1.5f, atkMul = 1.2f, defMul = 1.1f)
        )
        assertEquals(600, buffed.hpMax)
        assertEquals(600, buffed.hp)
        assertEquals(138, buffed.atk)
        assertEquals(138, buffed.atk0)
        assertEquals(99, buffed.df)
    }

    @Test
    fun stepSpawnCooldownsDecrementsAndRemovesExpired() {
        val map = mutableMapOf("z1" to 1, "z2" to 3)
        MapNavigation.stepSpawnCooldowns(map)
        assertTrue("z1" !in map)
        assertEquals(2, map["z2"])
    }

    @Test
    fun nextMapTowardNavigatesWorldTree() {
        assertNull(MapNavigation.nextMapToward(WorldTree.PLAZA, WorldTree.PLAZA))
        val target = WorldTree.NODES.first { it.id != WorldTree.PLAZA }.id
        val firstHop = MapNavigation.nextMapToward(WorldTree.PLAZA, target)
        assertNotNull(firstHop)
    }

    @Test
    fun questLocationResolvesEveryMainQuest() {
        for (q in Story.QUESTS) {
            val (nodeId, cell) = MapNavigation.questLocation(q)
            val layout = Layouts.of(nodeId)
            assertNotNull("Missing layout for quest ${q.id}: $nodeId", layout)
            assertTrue(cell.x in 0 until layout!!.w)
            assertTrue(cell.y in 0 until layout.h)
        }
    }

    @Test
    fun layoutRouteFindsWalkablePathOnPlaza() {
        val plaza = Layouts.of(WorldTree.PLAZA)!!
        val start = Campaign.Cell(plaza.entry.x, plaza.entry.y)
        val goal = Campaign.Cell(plaza.entry.x + 1, plaza.entry.y)
        if (plaza.walkable(goal.x, goal.y)) {
            val route = MapNavigation.layoutRoute(
                layout = plaza,
                from = start,
                to = goal,
                avoidSpawns = true,
                isNpcAt = { _, _ -> false },
                isSpawnAt = { _, _ -> false }
            )
            assertEquals(listOf(goal), route)
        }
    }
}

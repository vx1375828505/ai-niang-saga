package com.aitrainer.game

import org.junit.Test
import org.junit.Assert.*

class WildTest {
    @Test fun everyAreaHasAReachableEncounter() {
        val open = java.util.ArrayDeque<Pair<Int,Int>>()
        open.add(Story.START_X to Story.START_Y)
        val visited = mutableSetOf<Pair<Int,Int>>()
        while (open.isNotEmpty()) {
            val pos = open.removeFirst()
            val (x,y) = pos
            if (!Story.walkable(Story.tile(x,y)) || Story.NPCS.any { it.x == x && it.y == y } || !visited.add(pos)) continue
            open.add(x+1 to y)
            open.add(x-1 to y)
            open.add(x to y+1)
            open.add(x to y-1)
        }
        assertEquals(Story.REGIONS.toSet(), Wild.all.map { Story.regionAt(it.x,it.y) }.toSet())
        for (b in Wild.all) {
            assertTrue(b.id, (b.x to b.y) in visited)
            assertFalse(Story.QUESTS.any { it.atX == b.x && it.atY == b.y })
        }
    }

    @Test fun respawnSurvivesLoadAndNoDoubleReward() {
        val field = Wild.Field()
        val b = Wild.all.first()
        field.defeat(b)
        field.defeat(b)
        assertEquals(1, field.wins)
        repeat(23) { field.step() }
        val copy = Wild.Field()
        copy.restore(field.encode())
        assertFalse(copy.available(b))
        copy.step()
        assertTrue(copy.available(b))
        copy.restore("")
        assertEquals(0, copy.wins)
    }
}

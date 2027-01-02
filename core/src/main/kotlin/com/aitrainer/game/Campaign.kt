package com.aitrainer.game

/** The final step may bump an NPC. Walking through a camp would spend money without consent. */
object Campaign {
    data class Cell(val x: Int, val y: Int)
    val starters = listOf("kimi", "qianwen", "doubao")
    fun rival(starter: String) = if (starter == "doubao") "qianwen" else "doubao"
    fun reward(q: Story.Quest, starter: String): String? = when (q.id) {
        "join" -> starter
        "arena2023" -> null
        "ds2025" -> "deepseek"
        else -> q.boss?.after
    }

    fun visible(n: Story.Npc, progress: Int, recruited: (String) -> Boolean): Boolean {
        if (Story.QUESTS.any { it.npc == n.id }) return Story.QUESTS.getOrNull(progress)?.npc == n.id
        return progress >= n.fromQ && (n.art == null || !recruited(n.art))
    }

    fun route(start: Cell, goal: Cell, progress: Int, recruited: (String) -> Boolean): List<Cell> {
        val blocked = Story.NPCS.filter { visible(it, progress, recruited) }.map { Cell(it.x,it.y) }.toMutableSet()
        Story.QUESTS.getOrNull(progress)?.let { blocked.add(Cell(it.atX, it.atY)) }
        // Prefer quiet roads. On narrow paths an encounter pauses guidance for the player.
        fun find(skipWild: Boolean): List<Cell> {
            val queue = ArrayDeque<Cell>()
            val prev = mutableMapOf<Cell,Cell>()
            queue.add(start)
            while (queue.isNotEmpty()) {
                val at = queue.removeFirst()
                val (x,y) = at
                for (to in listOf(Cell(x,y-1), Cell(x+1,y), Cell(x,y+1), Cell(x-1,y))) {
                    if (to == goal) {
                        val path = mutableListOf(goal)
                        var pos = at
                        while (pos != start) {
                            path.add(pos)
                            pos = prev.getValue(pos)
                        }
                        return path.asReversed()
                    }
                    if (to == start || to in prev || to in blocked) continue
                    val tile = Story.tile(to.x, to.y)
                    if (tile == 'H' || !Story.walkable(tile)) continue
                    if (skipWild && WildRules.all.any { it.x == to.x && it.y == to.y }) continue
                    prev[to] = at
                    queue.add(to)
                }
            }
            return emptyList()
        }
        return find(true).ifEmpty { find(false) }
    }

    fun replayBoss(q: Story.Quest, starter: String, teamLv: Int): Story.Boss {
        require(q.id != "join")
        val foe = q.boss ?: Story.Boss(q.id, if (q.id == "arena2023") "ernie" else requireNotNull(reward(q, starter)), 1, 0, "")
        return foe.copy(lv = maxOf(foe.lv, teamLv + 4), after = null, refund = 0)
    }
}

class SeasonRecord {
    val medals = mutableSetOf<String>()
    var victories = 0
        private set
    fun win(quest: String?) {
        victories = minOf(victories + 1, 999999)
        if (quest != null) medals.add(quest)
    }
    fun encode() = "$victories|" + medals.joinToString(",")
    fun restore(value: String, progress: Int) {
        victories = (value.substringBefore('|').toIntOrNull() ?: 0).coerceIn(0,999999)
        medals.clear()
        val completed = Story.QUESTS.take(progress.coerceIn(0,Story.QUESTS.size)).drop(1).map { it.id }
        medals.addAll(value.substringAfter('|',"").split(',').filter { it in completed })
    }
}

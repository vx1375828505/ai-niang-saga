package com.aitrainer.game.director

import com.aitrainer.game.battle.BattleResult
import com.aitrainer.game.battle.BeatKind
import com.aitrainer.game.battle.Outcome
import com.aitrainer.game.battle.Side

/**
 * Real gameplay events into the RunLog (gap fix 1) and the summary
 * the director decision reads back.
 *
 * Only code-style identifiers and counts are recorded (enemy id,
 * actor/skill ids, damage totals, outcome, quest id) — never money,
 * inventory, player text or credentials; DirectorLog.sanitize also
 * strips anything outside [A-Za-z0-9._:-] from every code.
 *
 * Code shapes (colon-separated, parsed by [DirectorRunSummary]):
 * - BATTLE_STARTED  "<enemyId>:<eventId>"
 * - BATTLE_ACTION   "t<turn>:<PLAYER|FOE>:<actorId>:<skillId>:d<damage>:h<hits>"
 * - BATTLE_TURN     "t<turn>:<outcome>:p<playerDamage>:f<foeDamage>"
 * - BATTLE_ENDED    "<enemyId>:<WIN|LOSS|RETREAT|BUDGET>:t<turns>"
 * - STORY_PROGRESS  "<questId>:<questIndexAfter>"
 * - STORY_NODE_SHOWN "<nodeId>"
 */
class DirectorEventRecorder(private val runLog: RunLog) {

    fun battleStarted(
        enemyId: String,
        eventId: String?,
        tsEpochMs: Long,
        registryVersion: Long?,
        foeHpMax: Int? = null
    ) {
        val event = eventId?.replace(':', '.')?.ifBlank { "none" } ?: "none"
        val hp = foeHpMax?.let { ":h$it" } ?: ""
        runLog.append(
            LogKind.BATTLE_STARTED,
            "$enemyId:$event$hp",
            tsEpochMs, registryVersion = registryVersion
        )
    }

    /**
     * One settled turn: every cast (turn action) with its hit totals
     * aggregated from DAMAGE beats, then the turn outcome line.
     */
    fun battleTurn(result: BattleResult, tsEpochMs: Long, registryVersion: Long?) {
        for (cast in result.casts) {
            val hitBeats = result.beats.filter {
                it.castId == cast.castId && it.kind == BeatKind.DAMAGE
            }
            val hitDamage = hitBeats.sumOf { it.amount }
            runLog.append(
                LogKind.BATTLE_ACTION,
                "t" + result.turn + ":" + cast.side.name + ":" + cast.actorId + ":" +
                    cast.skillId + ":d" + hitDamage + ":h" + hitBeats.size,
                tsEpochMs, registryVersion = registryVersion
            )
        }
        val playerDamage = result.casts.filter { it.side == Side.PLAYER }.sumOf { it.damage }
        val foeDamage = result.casts.filter { it.side == Side.FOE }.sumOf { it.damage }
        runLog.append(
            LogKind.BATTLE_TURN,
            "t" + result.turn + ":" + result.outcome.name +
                ":p" + playerDamage + ":f" + foeDamage,
            tsEpochMs, registryVersion = registryVersion
        )
    }

    fun battleEnded(
        enemyId: String,
        outcome: String,
        turns: Int,
        tsEpochMs: Long,
        registryVersion: Long?
    ) {
        runLog.append(
            LogKind.BATTLE_ENDED,
            enemyId + ":" + outcome + ":t" + turns,
            tsEpochMs, registryVersion = registryVersion
        )
    }

    fun storyProgress(questId: String, questIndexAfter: Int, tsEpochMs: Long, registryVersion: Long?) {
        runLog.append(
            LogKind.STORY_PROGRESS,
            questId + ":" + questIndexAfter,
            tsEpochMs, registryVersion = registryVersion
        )
    }

    fun storyNodeShown(nodeId: String, tsEpochMs: Long, registryVersion: Long?) {
        runLog.append(LogKind.STORY_NODE_SHOWN, nodeId, tsEpochMs, registryVersion = registryVersion)
    }
}

/**
 * Decision-facing summary parsed back out of the RunLog. The
 * orchestrator embeds [promptText] in the model prompt, so director
 * decisions are based on what actually happened in battles and story
 * progress, not only on market excerpts.
 */
data class DirectorRunSummary(
    val battlesStarted: Int,
    val wins: Int,
    val losses: Int,
    val retreats: Int,
    val turnsPlayed: Int,
    val playerDamageDealt: Int,
    val foeDamageDealt: Int,
    /** canonical enemy id -> (wins, losses) */
    val recordByEnemy: Map<String, Pair<Int, Int>>,
    val lastEnemyId: String?,
    val lastOutcome: String?,
    val lastQuestId: String?,
    val questIndex: Int?,
    val shownStoryNodeIds: Set<String>,
    val marketSources: List<Pair<String, Long>>
) {
    fun promptText(): String = buildString {
        append("Run history from the game log: battles=").append(battlesStarted)
        append(" wins=").append(wins).append(" losses=").append(losses)
        append(" retreats=").append(retreats).append(" turns=").append(turnsPlayed)
        append(" playerDamage=").append(playerDamageDealt)
        append(" foeDamage=").append(foeDamageDealt)
        if (lastEnemyId != null) {
            append(" lastEnemy=").append(lastEnemyId)
                .append(" lastOutcome=").append(lastOutcome)
        }
        if (lastQuestId != null) {
            append(" storyQuest=").append(lastQuestId)
                .append(" questIndex=").append(questIndex)
        }
        if (recordByEnemy.isNotEmpty()) {
            append("\nPer-enemy record (wins-losses): ")
            append(recordByEnemy.entries.sortedBy { it.key }
                .joinToString(",") { it.key + "=" + it.value.first + "-" + it.value.second })
        }
        if (marketSources.isNotEmpty()) {
            append("\nMarket sources seen: ")
            append(marketSources.takeLast(5)
                .joinToString(",") { it.first + "@" + it.second })
        }
    }

    companion object {
        fun from(runLog: RunLog): DirectorRunSummary = fromLines(runLog.lines())

        fun fromLines(lines: List<String>): DirectorRunSummary {
            var started = 0
            var wins = 0
            var losses = 0
            var retreats = 0
            var turns = 0
            var playerDamage = 0
            var foeDamage = 0
            val record = mutableMapOf<String, Pair<Int, Int>>()
            var lastEnemy: String? = null
            var lastOutcome: String? = null
            var lastQuest: String? = null
            var questIndex: Int? = null
            val shown = mutableSetOf<String>()
            val market = mutableListOf<Pair<String, Long>>()
            for (line in lines) {
                val recordLine = DirectorLog.parse(line) ?: continue
                val code = recordLine.code
                when (recordLine.kind) {
                    LogKind.BATTLE_STARTED -> {
                        started++
                        lastEnemy = code.split(':').take(2).joinToString(":").ifBlank { code }
                    }
                    LogKind.BATTLE_TURN -> {
                        turns++
                        val parts = code.split(':')
                        playerDamage += parts.getOrNull(2)?.removePrefix("p")?.toIntOrNull() ?: 0
                        foeDamage += parts.getOrNull(3)?.removePrefix("f")?.toIntOrNull() ?: 0
                    }
                    LogKind.BATTLE_ENDED -> {
                        // "<kind>:<unit>:<OUTCOME>:t<turns>" (canonical id has one colon)
                        val parts = code.split(':')
                        val outcome = parts.getOrNull(parts.size - 2)
                        val enemy = parts.dropLast(2).joinToString(":")
                        lastEnemy = enemy.ifBlank { lastEnemy }
                        lastOutcome = outcome
                        val (w, l) = record[enemy] ?: (0 to 0)
                        when (outcome) {
                            "WIN" -> { wins++; record[enemy] = (w + 1) to l }
                            "LOSS" -> { losses++; record[enemy] = w to (l + 1) }
                            "RETREAT" -> retreats++
                        }
                    }
                    LogKind.STORY_PROGRESS -> {
                        lastQuest = code.substringBeforeLast(':')
                        questIndex = code.substringAfterLast(':').toIntOrNull()
                    }
                    LogKind.STORY_NODE_SHOWN -> shown += code
                    LogKind.MARKET_QUERY_OK -> {
                        val sourceId = code.substringBeforeLast(':')
                        val at = code.substringAfterLast(':').toLongOrNull()
                        market += sourceId to (at ?: recordLine.tsEpochMs)
                    }
                    else -> Unit
                }
            }
            return DirectorRunSummary(
                started, wins, losses, retreats, turns, playerDamage, foeDamage,
                record.toMap(), lastEnemy, lastOutcome, lastQuest, questIndex,
                shown.toSet(), market.toList()
            )
        }

        /** Outcome label for a settled turn that ended the battle, if any. */
        fun endedOutcome(result: BattleResult): String? = when (result.outcome) {
            Outcome.FOE_DOWN -> "WIN"
            Outcome.PARTY_WIPE -> "LOSS"
            Outcome.BUDGET_END -> "BUDGET"
            Outcome.CONTINUE, Outcome.BOSS_COMEBACK -> null
        }
    }
}

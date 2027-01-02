package com.aitrainer.game.director

import com.aitrainer.game.Story
import com.aitrainer.game.WildRules
import com.aitrainer.game.world.AiBosses
import com.aitrainer.game.world.BossKits
import com.aitrainer.game.world.BossTuning

/**
 * Legal enemy / move catalogue for the director (gap fix 4).
 *
 * Every director parameter target must resolve to an entry here;
 * anything else is rejected whole (UNKNOWN_ENEMY / UNKNOWN_MOVE /
 * PARAM_NOT_APPLICABLE). Canonical ids are kind-prefixed because raw
 * ids collide across kinds (e.g. "cursor" is both a recruitable card
 * fought as a normal enemy and a company-boss node):
 *
 * - `normal:<cardId>`  card foes (recruit fights, dungeon foes, rival)
 * - `wild:<beastId>`   wild beasts (pulse/surge moves AiTrainerGame
 *   registers for them in create())
 * - `boss:<nodeId>`    company bosses (AiBosses, BossKits moves + ult)
 * - `story:<nodeId>`   mainline story bosses (Story.QUESTS boss nodes)
 *
 * Sources are the game's own tables (Story / Wild / AiBosses /
 * BossKits / BossTuning). Card move power/effect only exist in
 * content/cards.json, so [CARD_MOVES] is a generated copy locked to
 * that file by DirectorGapsTest; regenerate it when cards change.
 */
enum class EnemyKind { NORMAL, WILD, BOSS, STORY }

data class MoveDef(val id: String, val power: Int, val effect: String?) {
    /** In BattleEngine.planReply's random pool (weightable). */
    val inRandomPool: Boolean get() = power > 0 && effect != "ult" && id != "signature"
    val isUlt: Boolean get() = effect == "ult"
    /** Foe recovery move as executed in BattleEngine.reply. */
    val isHeal: Boolean get() = power == 0 && effect == "heal"
}

data class EnemyDef(
    val canonicalId: String,
    val kind: EnemyKind,
    /** Raw unit/node id without the kind prefix. */
    val unitId: String,
    /** Card/person id actually fought. */
    val foeId: String,
    val mech: String?,
    val moves: List<MoveDef>
) {
    fun move(id: String): MoveDef? = moves.firstOrNull { it.id == id }
    val poolMoves: List<MoveDef> get() = moves.filter { it.inRandomPool }
    val hasUlt: Boolean get() = moves.any { it.isUlt }
    val hasHeal: Boolean get() = moves.any { it.isHeal } || mech == "drain" || mech == "regen"
}

class DirectorEnemyCatalog(val enemies: List<EnemyDef>) {

    private val byId: Map<String, EnemyDef> = enemies.associateBy { it.canonicalId }

    fun enemy(canonicalId: String): EnemyDef? = byId[canonicalId]

    fun byKind(kind: EnemyKind): List<EnemyDef> = enemies.filter { it.kind == kind }

    /** Actor ids a story node may reference (cards, people, NPCs, narration). */
    val actorIds: Set<String> =
        CARD_MOVES.keys + Story.PEOPLE.map { it.id } + Story.NPCS.map { it.id } +
            setOf("narrator", "chief", "rival", "player")

    /** Actors that can carry a hostile (enemy) line. */
    val hostileActorIds: Set<String> =
        Story.PEOPLE.map { it.id }.toSet() +
            Story.QUESTS.mapNotNull { it.boss?.foe } +
            AiBosses.ALL.map { it.foe }

    /**
     * Whether [entryId] can actually strengthen [enemy] at its real
     * execution point. A parameter that never executes for this enemy
     * (fickle chance on a non-fickle boss, capital threshold where
     * capital awakening is disabled, ult period with no ult, heal
     * multiplier with no recovery) is not applicable and is rejected
     * instead of silently doing nothing.
     */
    fun isApplicable(entryId: String, enemy: EnemyDef): Boolean = when (entryId) {
        "enemy.hpMul", "enemy.atkMul", "enemy.defMul" -> true
        "enemy.ultPeriodTurns", "enemy.ultPowerMul" -> enemy.hasUlt
        "enemy.fickleUltChance" -> enemy.mech == "fickle"
        // Capital awakening is disabled for the launch tutorial boss
        // and for hq itself (it is the unlock), see startStoryFight.
        "enemy.capitalThresholdPct" ->
            (enemy.kind == EnemyKind.BOSS || enemy.kind == EnemyKind.STORY) &&
                enemy.canonicalId != "story:launch" && enemy.canonicalId != "story:hq"
        // bossHit percentage damage only runs for AiBosses nodes.
        "enemy.bossHitMultiplier" ->
            enemy.kind == EnemyKind.BOSS || enemy.kind == EnemyKind.STORY
        "enemy.healMul" -> enemy.hasHeal
        "enemy.moveWeight" -> enemy.poolMoves.size >= 2
        else -> false
    }

    companion object {
        /** Canonical id for a fight, mirroring AiTrainerGame.startStoryFight. */
        fun canonicalId(bossNodeId: String?, foeId: String): String {
            if (bossNodeId != null) {
                val boss = AiBosses.of(bossNodeId)
                if (boss != null) {
                    return if (boss.storyQuest != null) "story:$bossNodeId" else "boss:$bossNodeId"
                }
            }
            return if (foeId in WildRules.byId) "wild:$foeId" else "normal:$foeId"
        }

        fun default(): DirectorEnemyCatalog {
            val out = mutableListOf<EnemyDef>()
            // Normal card foes. loadCards appends the signature move;
            // planReply excludes it from the random pool.
            for ((cardId, moves) in CARD_MOVES) {
                out += EnemyDef(
                    "normal:$cardId", EnemyKind.NORMAL, cardId, cardId, null,
                    moves + MoveDef("signature", 92, null)
                )
            }
            // Wild beasts get pulse/surge cards in AiTrainerGame.create().
            for (beast in WildRules.all) {
                out += EnemyDef(
                    "wild:${beast.id}", EnemyKind.WILD, beast.id, beast.id, null,
                    listOf(
                        MoveDef("pulse", 36 + beast.strength * 6, null),
                        MoveDef("surge", 55 + beast.strength * 8, null)
                    )
                )
            }
            for (boss in AiBosses.ALL) {
                if (boss.storyQuest == null) {
                    val kit = BossKits.of(boss.nodeId)
                    val moves = (kit?.moves ?: emptyList()).map { MoveDef(it.id, it.pw, it.eff) } +
                        MoveDef("ult", boss.base.ultPct, "ult")
                    out += EnemyDef(
                        "boss:${boss.nodeId}", EnemyKind.BOSS, boss.nodeId, boss.foe,
                        kit?.mech, moves
                    )
                } else {
                    val quest = Story.QUESTS.first { it.id == boss.storyQuest }
                    val storyBoss = quest.boss!!
                    val person = Story.PEOPLE.firstOrNull { it.id == storyBoss.foe }
                    val baseMoves = if (person != null) {
                        person.skills.map { MoveDef(it.id, it.pw, it.eff) }
                    } else {
                        CARD_MOVES[storyBoss.foe] ?: emptyList()
                    }
                    val ultPct = BossTuning.table[storyBoss.id]?.ultPct ?: 0
                    out += EnemyDef(
                        "story:${boss.nodeId}", EnemyKind.STORY, boss.nodeId, storyBoss.foe,
                        storyBoss.mech,
                        baseMoves.filter { it.id != "signature" } + MoveDef("ult", ultPct, "ult")
                    )
                }
            }
            return DirectorEnemyCatalog(out)
        }

        /**
         * Generated from content/cards.json (id -> skills id/pw/eff).
         * Locked by DirectorGapsTest.cardMoveTableMatchesCardsJson.
         */
        val CARD_MOVES: Map<String, List<MoveDef>> = linkedMapOf(
            "claude" to listOf(MoveDef("think", 80, "acc"), MoveDef("write", 66, null), MoveDef("align", 10, "conf"), MoveDef("ban", 30, "ban")),
            "doubao" to listOf(MoveDef("vid", 42, null), MoveDef("sweet", 30, "spDn"), MoveDef("push", 58, "acc"), MoveDef("free", 78, null)),
            "qianwen" to listOf(MoveDef("ctx", 50, "heal"), MoveDef("web", 46, "acc"), MoveDef("oss", 70, null), MoveDef("price", 88, null)),
            "gemini" to listOf(MoveDef("mm", 55, "acc"), MoveDef("flatter", 34, "spDn"), MoveDef("wsap", 74, null), MoveDef("ban", 20, "ban")),
            "deepseek" to listOf(MoveDef("dist", 72, null), MoveDef("gpu", 90, null), MoveDef("butch", 60, "defDn"), MoveDef("busy", 0, "miss")),
            "kimi" to listOf(MoveDef("long", 66, "heal"), MoveDef("cite", 54, "acc"), MoveDef("write", 60, null), MoveDef("hall", 0, "conf")),
            "gpt" to listOf(MoveDef("all", 62, null), MoveDef("guard", 0, "ghost"), MoveDef("voice", 58, "spDn"), MoveDef("hall", 70, "conf")),
            "grok" to listOf(MoveDef("live", 64, "acc"), MoveDef("axe", 82, null), MoveDef("slogan", 40, "spDn"), MoveDef("burn", 55, null)),
            "minimax" to listOf(MoveDef("voice", 52, "spDn"), MoveDef("hailuo", 66, null), MoveDef("overseas", 58, "heal"), MoveDef("cut", 74, null)),
            "stepfun" to listOf(MoveDef("step", 64, "acc"), MoveDef("voice", 50, "spDn"), MoveDef("star", 78, null)),
            "ernie" to listOf(MoveDef("couplet", 52, "conf"), MoveDef("baidu", 60, "acc"), MoveDef("launch", 74, null)),
            "hunyuan" to listOf(MoveDef("abacus", 58, "defDn"), MoveDef("bundle", 66, null), MoveDef("make3d", 72, "acc")),
            "ling" to listOf(MoveDef("pay", 56, "acc"), MoveDef("trillion", 76, null), MoveDef("song", 40, "spDn")),
            "llama" to listOf(MoveDef("weights", 68, null), MoveDef("spit", 44, "conf"), MoveDef("tune", 56, "heal")),
            "longcat" to listOf(MoveDef("deliver", 62, "acc"), MoveDef("flash", 70, null), MoveDef("paw", 46, "spDn")),
            "unisound" to listOf(MoveDef("fork", 48, "acc"), MoveDef("hear", 58, "spDn"), MoveDef("bell", 72, null)),
            "cohere" to listOf(MoveDef("rerank", 58, "acc"), MoveDef("rag", 66, null), MoveDef("b2b", 36, "defDn")),
            "mistral" to listOf(MoveDef("wind", 64, "spDn"), MoveDef("magnet", 70, null), MoveDef("moe", 78, "acc")),
            "mimo" to listOf(MoveDef("small", 66, "acc"), MoveDef("eco", 58, "defDn"), MoveDef("dash", 74, null)),
            "cursor" to listOf(MoveDef("tab", 56, "acc"), MoveDef("agent", 76, null), MoveDef("diff", 62, "conf")),
            "nemotron" to listOf(MoveDef("synth", 60, "heal"), MoveDef("cuda", 72, "acc"), MoveDef("reward", 50, "defDn")),
            "rwkv" to listOf(MoveDef("rnn", 60, "heal"), MoveDef("linear", 64, "acc"), MoveDef("feather", 52, "spDn")),
            "comfyui" to listOf(MoveDef("node", 58, "acc"), MoveDef("wires", 46, "conf"), MoveDef("render", 74, null)),
            "ollama" to listOf(MoveDef("pull", 52, "acc"), MoveDef("local", 60, "heal"), MoveDef("offline", 68, null)),
            "moss" to listOf(MoveDef("paper", 56, "acc"), MoveDef("crowd", 0, "miss"), MoveDef("earth", 74, null)),
            "suno" to listOf(MoveDef("song", 62, null), MoveDef("hook", 46, "conf"), MoveDef("chart", 74, "acc")),
            "stability" to listOf(MoveDef("diffuse", 66, null), MoveDef("brush", 54, "acc"), MoveDef("fingers", 40, "conf")),
            "ascend" to listOf(MoveDef("chip", 64, "defDn"), MoveDef("cluster", 76, null), MoveDef("cann", 48, "heal")),
            "glm" to listOf(MoveDef("tsinghua", 60, "acc"), MoveDef("nap", 48, "heal"), MoveDef("autoglm", 74, null))
        )
    }
}

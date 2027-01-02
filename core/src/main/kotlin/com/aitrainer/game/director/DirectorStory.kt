package com.aitrainer.game.director

import com.aitrainer.game.Story
import com.aitrainer.game.world.AiBosses
import com.aitrainer.game.world.WorldTree

/**
 * Future story-node registry (gap fix 2).
 *
 * The director may only ADD pending nodes for the future: a node
 * carries a trigger, actors, lines and branches, plus the art /
 * frontend / backend modules it needs. There is deliberately no
 * reward, unlock, item, money or quest-progress field anywhere in
 * this schema — presenting a node can only show dialogue/choices,
 * so normal unlocks and rewards are structurally unchanged.
 *
 * Validation split (design v2 section 9):
 * - Hard errors (past trigger, unknown actor/branch target, bad id,
 *   duplicate, oversized text) reject the whole ChangeSet.
 * - Missing modules are soft: that node is skipped, every missing
 *   art/frontend/backend dependency is written to the ErrorLog, and
 *   the rest of the ChangeSet still applies. A node branching to a
 *   skipped node is itself skipped for the same reason.
 */
enum class StoryNodeKind { EVENT, DIALOGUE, BRANCH, ENEMY_LINE }

enum class StoryTriggerType { STORY_PROGRESS, BATTLE_WIN, BATTLE_LOSE, ENTER_AREA, MANUAL }

data class StoryTrigger(
    val type: StoryTriggerType,
    /** Quest id / canonical enemy id / region id, by [type]. */
    val refId: String = ""
)

data class StoryLine(val speakerId: String, val text: String, val emotion: String? = null)

enum class StoryBranchCondition { ALWAYS, BATTLE_WON, BATTLE_LOST }

data class StoryBranch(val condition: StoryBranchCondition, val nextNodeId: String)

enum class ModuleKind { ART, FRONTEND, BACKEND }

data class ModuleRequirement(val kind: ModuleKind, val moduleId: String) {
    /** Key checked against the available-module set, e.g. "art:actor-portrait". */
    val key: String get() = kind.name.lowercase() + ":" + moduleId
}

data class StoryNode(
    val nodeId: String,
    val kind: StoryNodeKind,
    val trigger: StoryTrigger,
    val actors: List<String>,
    val lines: List<StoryLine>,
    val branches: List<StoryBranch> = emptyList(),
    val requiredModules: List<ModuleRequirement> = emptyList()
)

/** Modules that genuinely exist in this build and can present a node. */
object DirectorStoryModules {
    val AVAILABLE: Set<String> = setOf(
        "art:actor-portrait",       // existing card/person portraits (Step.Talk art)
        "frontend:dialogue",        // Step.Talk presentation
        "frontend:choice",          // Step.Choose presentation for branches
        "backend:story-trigger",    // quest-progress trigger check in AiTrainerGame
        "backend:battle-trigger",   // battle win/lose trigger check in AiTrainerGame
        "backend:enter-area-trigger" // real map-switch ENTER_AREA trigger check in AiTrainerGame
    )
}

object StoryNodeValidator {

    private val NODE_ID = Regex("dir\\.[a-z0-9][a-z0-9._-]{0,63}")
    private val MODULE_ID = Regex("[a-z0-9][a-z0-9._-]{0,63}")
    private val EMOTIONS = setOf("neutral", "happy", "angry", "sad", "surprised", "smug", "worried")

    const val MAX_NODES_PER_CHANGESET = 8
    const val MAX_ACTORS = 6
    const val MAX_LINES = 8
    const val MAX_LINE_CHARS = 240
    const val MAX_BRANCHES = 4
    const val MAX_MODULES = 8

    data class Outcome(
        val hardIssues: List<ChangeIssue>,
        /** Nodes that may be stored (all dependencies present). */
        val accepted: List<StoryNode>,
        /** Soft-skipped nodes with their missing dependency keys. */
        val skipped: List<Pair<StoryNode, List<String>>>
    )

    /**
     * @param existingNodeIds nodes already in the registry snapshot
     * @param currentQuestIndex Story.QUESTS index the player is on;
     *   a STORY_PROGRESS trigger before it is in the past (hard error)
     */
    fun validate(
        nodes: List<StoryNode>,
        existingNodeIds: Set<String>,
        catalog: DirectorEnemyCatalog,
        availableModules: Set<String>,
        currentQuestIndex: Int
    ): Outcome {
        val issues = mutableListOf<ChangeIssue>()
        if (nodes.size > MAX_NODES_PER_CHANGESET) {
            issues += ChangeIssue(RejectCode.STORY_NODE_INVALID, "too-many-nodes")
            return Outcome(issues, emptyList(), emptyList())
        }
        val proposedIds = nodes.map { it.nodeId }.toSet()
        val seen = mutableSetOf<String>()
        for (node in nodes) {
            fun bad(code: RejectCode, detail: String) {
                issues += ChangeIssue(code, node.nodeId + ":" + detail)
            }
            if (!NODE_ID.matches(node.nodeId)) bad(RejectCode.STORY_NODE_INVALID, "bad-id")
            if (!seen.add(node.nodeId) || node.nodeId in existingNodeIds) {
                bad(RejectCode.STORY_NODE_INVALID, "duplicate-id")
            }
            // Trigger: future only, references must exist.
            when (node.trigger.type) {
                StoryTriggerType.STORY_PROGRESS -> {
                    val idx = Story.QUESTS.indexOfFirst { it.id == node.trigger.refId }
                    if (idx < 0) bad(RejectCode.STORY_NODE_INVALID, "unknown-quest")
                    else if (idx < currentQuestIndex) bad(RejectCode.STORY_TRIGGER_PAST, node.trigger.refId)
                }
                StoryTriggerType.BATTLE_WIN, StoryTriggerType.BATTLE_LOSE -> {
                    if (catalog.enemy(node.trigger.refId) == null) {
                        bad(RejectCode.UNKNOWN_ENEMY, node.trigger.refId)
                    }
                }
                StoryTriggerType.ENTER_AREA -> {
                    if (node.trigger.refId !in Story.REGIONS &&
                        AiBosses.of(node.trigger.refId) == null &&
                        !WorldTree.has(node.trigger.refId)
                    ) {
                        bad(RejectCode.STORY_NODE_INVALID, "unknown-area")
                    }
                }
                StoryTriggerType.MANUAL -> {
                    if (node.trigger.refId.isNotEmpty()) bad(RejectCode.STORY_NODE_INVALID, "manual-ref")
                }
            }
            // Actors and lines.
            if (node.actors.isEmpty() || node.actors.size > MAX_ACTORS ||
                node.actors.distinct().size != node.actors.size
            ) {
                bad(RejectCode.STORY_NODE_INVALID, "actors")
            }
            for (actor in node.actors) {
                if (actor !in catalog.actorIds) bad(RejectCode.STORY_NODE_INVALID, "unknown-actor:$actor")
            }
            if (node.kind == StoryNodeKind.ENEMY_LINE &&
                node.actors.none { it in catalog.hostileActorIds }
            ) {
                bad(RejectCode.STORY_NODE_INVALID, "enemy-line-needs-hostile-actor")
            }
            if (node.lines.isEmpty() || node.lines.size > MAX_LINES) {
                bad(RejectCode.STORY_NODE_INVALID, "lines")
            }
            for (line in node.lines) {
                if (line.speakerId !in node.actors) {
                    bad(RejectCode.STORY_NODE_INVALID, "speaker-not-actor:${line.speakerId}")
                }
                if (line.text.isBlank() || line.text.length > MAX_LINE_CHARS ||
                    line.text.any { it.code < 0x20 || it.code == 0x7F }
                ) {
                    bad(RejectCode.STORY_NODE_INVALID, "line-text")
                }
                if (line.emotion != null && line.emotion !in EMOTIONS) {
                    bad(RejectCode.STORY_NODE_INVALID, "emotion")
                }
            }
            // Branches must land on an existing or co-proposed node.
            if (node.branches.size > MAX_BRANCHES) bad(RejectCode.STORY_NODE_INVALID, "branches")
            if (node.kind == StoryNodeKind.BRANCH && node.branches.isEmpty()) {
                bad(RejectCode.STORY_NODE_INVALID, "branch-needs-branches")
            }
            for (branch in node.branches) {
                if (branch.nextNodeId == node.nodeId ||
                    (branch.nextNodeId !in existingNodeIds && branch.nextNodeId !in proposedIds)
                ) {
                    bad(RejectCode.STORY_NODE_INVALID, "unknown-branch-target:${branch.nextNodeId}")
                }
            }
            // Module requirements must be well-formed; availability is soft.
            if (node.requiredModules.size > MAX_MODULES) bad(RejectCode.STORY_NODE_INVALID, "modules")
            for (req in node.requiredModules) {
                if (!MODULE_ID.matches(req.moduleId)) {
                    bad(RejectCode.STORY_NODE_INVALID, "bad-module:${req.key}")
                }
            }
        }
        if (issues.isNotEmpty()) return Outcome(issues, emptyList(), emptyList())

        // Soft pass: missing art/frontend/backend modules skip the node.
        val skipped = mutableListOf<Pair<StoryNode, List<String>>>()
        val accepted = mutableListOf<StoryNode>()
        for (node in nodes) {
            val missing = node.requiredModules.map { it.key }.filter { it !in availableModules }
            if (missing.isEmpty()) accepted += node else skipped += node to missing
        }
        // A node branching to a skipped node cannot be presented either.
        var changed = true
        while (changed) {
            changed = false
            val acceptedIds = accepted.map { it.nodeId }.toSet() + existingNodeIds
            val orphaned = accepted.filter { node ->
                node.branches.any { it.nextNodeId !in acceptedIds }
            }
            for (node in orphaned) {
                accepted -= node
                skipped += node to node.branches
                    .filter { it.nextNodeId !in acceptedIds }
                    .map { "backend:branch-target:" + it.nextNodeId }
                changed = true
            }
        }
        return Outcome(emptyList(), accepted, skipped)
    }
}

/** Strict JSON codec for story nodes (proposal parsing + persistence). */
object StoryNodeJson {

    private val NODE_KEYS = setOf(
        "nodeId", "kind", "trigger", "actors", "lines", "branches", "requiredModules"
    )

    fun encode(node: StoryNode): String = buildString {
        append("{\"nodeId\":").append(quoted(node.nodeId))
        append(",\"kind\":\"").append(node.kind.name).append('"')
        append(",\"trigger\":{\"type\":\"").append(node.trigger.type.name)
        append("\",\"refId\":").append(quoted(node.trigger.refId)).append('}')
        append(",\"actors\":[").append(node.actors.joinToString(",") { quoted(it) }).append(']')
        append(",\"lines\":[")
        append(node.lines.joinToString(",") { line ->
            buildString {
                append("{\"speakerId\":").append(quoted(line.speakerId))
                append(",\"text\":").append(quoted(line.text))
                if (line.emotion != null) append(",\"emotion\":").append(quoted(line.emotion))
                append('}')
            }
        })
        append("],\"branches\":[")
        append(node.branches.joinToString(",") { branch ->
            "{\"condition\":\"" + branch.condition.name +
                "\",\"nextNodeId\":" + quoted(branch.nextNodeId) + "}"
        })
        append("],\"requiredModules\":[")
        append(node.requiredModules.joinToString(",") { req ->
            "{\"kind\":\"" + req.kind.name + "\",\"moduleId\":" + quoted(req.moduleId) + "}"
        })
        append("]}")
    }

    /** Parses one node object; null on any deviation (extra keys included). */
    fun decode(value: DirectorJson): StoryNode? {
        val obj = value as? DirectorJson.Obj ?: return null
        if (obj.fields.keys.any { it !in NODE_KEYS }) return null
        val nodeId = (obj["nodeId"] as? DirectorJson.Str)?.value ?: return null
        val kind = enumOrNull<StoryNodeKind>((obj["kind"] as? DirectorJson.Str)?.value) ?: return null
        val triggerObj = obj["trigger"] as? DirectorJson.Obj ?: return null
        if (triggerObj.fields.keys.any { it != "type" && it != "refId" }) return null
        val triggerType = enumOrNull<StoryTriggerType>(
            (triggerObj["type"] as? DirectorJson.Str)?.value
        ) ?: return null
        val refId = when (val ref = triggerObj["refId"]) {
            null, DirectorJson.Null -> ""
            is DirectorJson.Str -> ref.value
            else -> return null
        }
        val actors = stringList(obj["actors"]) ?: return null
        val lineItems = (obj["lines"] as? DirectorJson.Arr)?.items ?: return null
        val lines = mutableListOf<StoryLine>()
        for (item in lineItems) {
            val lineObj = item as? DirectorJson.Obj ?: return null
            if (lineObj.fields.keys.any { it != "speakerId" && it != "text" && it != "emotion" }) {
                return null
            }
            val speaker = (lineObj["speakerId"] as? DirectorJson.Str)?.value ?: return null
            val text = (lineObj["text"] as? DirectorJson.Str)?.value ?: return null
            val emotion = when (val e = lineObj["emotion"]) {
                null, DirectorJson.Null -> null
                is DirectorJson.Str -> e.value
                else -> return null
            }
            lines += StoryLine(speaker, text, emotion)
        }
        val branches = mutableListOf<StoryBranch>()
        when (val branchNode = obj["branches"]) {
            null, DirectorJson.Null -> Unit
            is DirectorJson.Arr -> for (item in branchNode.items) {
                val branchObj = item as? DirectorJson.Obj ?: return null
                if (branchObj.fields.keys.any { it != "condition" && it != "nextNodeId" }) return null
                val condition = enumOrNull<StoryBranchCondition>(
                    (branchObj["condition"] as? DirectorJson.Str)?.value
                ) ?: return null
                val next = (branchObj["nextNodeId"] as? DirectorJson.Str)?.value ?: return null
                branches += StoryBranch(condition, next)
            }
            else -> return null
        }
        val modules = mutableListOf<ModuleRequirement>()
        when (val moduleNode = obj["requiredModules"]) {
            null, DirectorJson.Null -> Unit
            is DirectorJson.Arr -> for (item in moduleNode.items) {
                val moduleObj = item as? DirectorJson.Obj ?: return null
                if (moduleObj.fields.keys.any { it != "kind" && it != "moduleId" }) return null
                val moduleKind = enumOrNull<ModuleKind>(
                    (moduleObj["kind"] as? DirectorJson.Str)?.value
                ) ?: return null
                val moduleId = (moduleObj["moduleId"] as? DirectorJson.Str)?.value ?: return null
                modules += ModuleRequirement(moduleKind, moduleId)
            }
            else -> return null
        }
        return StoryNode(nodeId, kind, StoryTrigger(triggerType, refId), actors, lines, branches, modules)
    }

    fun decodeText(text: String): StoryNode? =
        DirectorJson.parse(text)?.let { decode(it) }

    private fun stringList(value: DirectorJson?): List<String>? {
        val items = (value as? DirectorJson.Arr)?.items ?: return null
        val out = mutableListOf<String>()
        for (item in items) {
            out += (item as? DirectorJson.Str)?.value ?: return null
        }
        return out
    }

    private inline fun <reified T : Enum<T>> enumOrNull(name: String?): T? =
        name?.let { n -> enumValues<T>().firstOrNull { it.name == n } }

    private fun quoted(raw: String): String = buildString {
        append('"')
        for (ch in raw) {
            when (ch) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (ch.code < 0x20) {
                    append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                } else {
                    append(ch)
                }
            }
        }
        append('"')
    }
}

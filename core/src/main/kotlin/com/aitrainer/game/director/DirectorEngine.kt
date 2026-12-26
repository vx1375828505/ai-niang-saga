package com.aitrainer.game.director

import kotlin.math.abs

/**
 * AI 导演 stage0/1 核心：ChangeSet 校验与应用。
 *
 * [DirectorEngine.applyChangeSet] 是唯一的高权限入口：导演（模型）只能提交 ChangeSet，
 * 不能直接改注册表。应用语义：
 * - 原子性：整集校验通过才整集生效；任一条硬错误 → 整集拒绝，版本与值不变。
 * - 版本校验：baseRegistryVersion 必须等于当前版本，否则拒绝（防基于过期快照决策）。
 * - from 校验：每条改动的 from 必须等于当前值，否则拒绝。
 * - 范围校验：to 必须落在注册条目的 [min, max] 内。
 * - 铁律一：不得削弱敌方，按每条参数的 strengthDirection 判定（两个方向都挡）。
 * - 铁律二：涉及玩家字段的改动 → 整集拒绝（哪怕其余改动合法）。
 * - 剧情软跳过：剧情条目对应的模块不存在时，该条跳过并记 ErrorLog，其余照常应用。
 * - 市场门（Dot seq672）：改动必须引用新鲜的市场数据来源；市场查询失败时暂停新改动
 *   （applyChangeSet 返回 Paused，当前/预设流程不受影响）；禁止只凭本地日志做决策。
 * - 审计：每次成功应用写 RunLog 审计行并返回 [AuditRecord]；版本 +1。
 * - 回滚：提交（持久化钩子）失败时恢复上一快照，记 ErrorLog，版本与值不变。
 *
 * 本包尚未接入游戏循环；未配置时对现有行为零影响。
 */

/** 一条参数改动。targetId：模板条目的具体目标（敌方单位 id；moveWeight 用 "unitId:moveId"）。 */
data class ParamChange(
    val entryId: String,
    val targetId: String? = null,
    val from: Double,
    val to: Double
)

/** 市场数据来源引用：导演决策必须挂靠一次真实、新鲜的市场查询。 */
data class MarketSourceRef(
    /** 来源标识（代码式 id，如查询通道名），不含金额等敏感数据。 */
    val sourceId: String,
    /** 该次市场查询的完成时间（epoch 毫秒）。 */
    val observedAtEpochMs: Long
)

/** 决策依据。LOCAL_LOG_ONLY 被市场门拒绝：禁止只凭本地日志做导演决策。 */
enum class DecisionBasis { MARKET, LOCAL_LOG_ONLY }

/** 导演提交的一整集改动（原子单位）。 */
data class ChangeSet(
    val id: String,
    val baseRegistryVersion: Long,
    val changes: List<ParamChange>,
    val marketSource: MarketSourceRef?,
    val basis: DecisionBasis = DecisionBasis.MARKET,
    /** New future story nodes to add (validated by StoryNodeValidator). */
    val storyNodes: List<StoryNode> = emptyList()
)

/** 校验/拒绝原因代码（进日志的只有代码，不含自由文本）。 */
enum class RejectCode {
    EMPTY_CHANGESET,
    VERSION_MISMATCH,
    PLAYER_FIELD_FORBIDDEN,
    UNKNOWN_ENTRY,
    MISSING_TARGET,
    DUPLICATE_CHANGE,
    FROM_MISMATCH,
    OUT_OF_RANGE,
    WEAKENING_FORBIDDEN,
    MARKET_SOURCE_MISSING,
    MARKET_SOURCE_STALE,
    MARKET_QUERY_FAILED,
    LOCAL_LOG_ONLY_FORBIDDEN,
    REGISTRY_INVALID,
    COMMIT_FAILED,
    UNKNOWN_ENEMY,
    UNKNOWN_MOVE,
    PARAM_NOT_APPLICABLE,
    MARKET_SOURCE_UNKNOWN,
    STORY_NODE_INVALID,
    STORY_TRIGGER_PAST
}

data class ChangeIssue(val code: RejectCode, val entryId: String? = null)

/** 成功应用的审计记录（同时写入 RunLog）。只含 id/版本/条目 id/市场来源 id，无金额与凭据。 */
data class AuditRecord(
    val changeSetId: String,
    val fromVersion: Long,
    val toVersion: Long,
    val appliedEntryIds: List<String>,
    val skippedEntryIds: List<String>,
    val appliedStoryNodeIds: List<String> = emptyList(),
    val skippedStoryNodeIds: List<String> = emptyList(),
    val marketSourceId: String,
    val tsEpochMs: Long
)

sealed class ApplyResult {
    data class Applied(val snapshot: RegistrySnapshot, val audit: AuditRecord) : ApplyResult()

    /** 整集拒绝：版本与值不变。 */
    data class Rejected(val issues: List<ChangeIssue>) : ApplyResult()

    /** 市场门暂停：新改动暂不接受；当前注册表与预设流程继续照常运行。 */
    data class Paused(val code: RejectCode) : ApplyResult()

    /** 提交阶段失败，已回滚到上一快照。 */
    data class FailedRolledBack(val code: RejectCode) : ApplyResult()
}

/** 市场查询状态。QUERY_FAILED 时市场门关闭，暂停一切新改动。 */
enum class MarketGateStatus { OPEN, QUERY_FAILED }

/** 市场门状态提供者，由接线层用真实市场查询结果驱动；本包不做网络/行情查询。 */
fun interface MarketGate {
    fun status(): MarketGateStatus

    /**
     * True only when [ref] is a source this gate actually observed
     * (id + observation time). The production gate (MarketGateState)
     * checks its fetched observations, so a fabricated source id or
     * timestamp cannot open the market gate. Test gates may accept all.
     */
    fun isKnownSource(ref: MarketSourceRef): Boolean = true
}

/**
 * 快照提交钩子（持久化等）。抛异常即触发回滚。
 * 默认实现什么都不做（纯内存），供 stage0/1 与测试使用。
 */
fun interface RegistryCommitter {
    fun commit(snapshot: RegistrySnapshot)
}

/** 注册表与 ChangeSet 的静态校验（无副作用，可独立测试）。 */
object RegistryValidator {

    private val PLAYER_FIELD_PREFIXES = listOf("player.", "player:", "party.", "hero.")
    private val PLAYER_FIELD_NAMES = setOf(
        "playerHp", "playerAtk", "playerDef", "playerLevel", "playerExp",
        "partyHp", "heroHp", "heroAtk"
    )

    /** 该改动是否指向玩家字段（铁律二）。按 id 前缀/已知玩家字段名识别，宁可误杀不可放过。 */
    fun isPlayerField(entryId: String): Boolean {
        val id = entryId.trim()
        if (PLAYER_FIELD_PREFIXES.any { id.startsWith(it, ignoreCase = true) }) return true
        val lastSegment = id.substringAfterLast('.').substringAfterLast(':')
        return lastSegment in PLAYER_FIELD_NAMES || id in PLAYER_FIELD_NAMES
    }

    /**
     * 校验注册表定义本身：id 唯一、无玩家条目、范围合法且包含基线、
     * 且范围不包含弱于基线的值（方向下限/上限钉在基线上）、sourceRef 非空。
     */
    fun validateRegistry(entries: List<ParamEntry>): List<ChangeIssue> {
        val issues = mutableListOf<ChangeIssue>()
        val seen = mutableSetOf<String>()
        for (e in entries) {
            if (!seen.add(e.id)) issues += ChangeIssue(RejectCode.REGISTRY_INVALID, e.id)
            if (e.unitKind == UnitKind.PLAYER || isPlayerField(e.id)) {
                issues += ChangeIssue(RejectCode.PLAYER_FIELD_FORBIDDEN, e.id)
            }
            if (e.min > e.max || e.baseline < e.min - ParamEntry.EPS || e.baseline > e.max + ParamEntry.EPS) {
                issues += ChangeIssue(RejectCode.REGISTRY_INVALID, e.id)
            }
            // 范围不得包含弱于基线的值
            when (e.strengthDirection) {
                StrengthDirection.HIGHER_IS_STRONGER ->
                    if (e.min < e.baseline - ParamEntry.EPS) {
                        issues += ChangeIssue(RejectCode.REGISTRY_INVALID, e.id)
                    }
                StrengthDirection.LOWER_IS_STRONGER ->
                    if (e.max > e.baseline + ParamEntry.EPS) {
                        issues += ChangeIssue(RejectCode.REGISTRY_INVALID, e.id)
                    }
            }
            if (e.sourceRef.isBlank() || e.param.isBlank() || e.unitId.isBlank()) {
                issues += ChangeIssue(RejectCode.REGISTRY_INVALID, e.id)
            }
            if (e.unitKind == UnitKind.STORY && e.applyScope != ApplyScope.STORY_MODULE) {
                issues += ChangeIssue(RejectCode.REGISTRY_INVALID, e.id)
            }
        }
        return issues
    }

    /**
     * 校验一个 ChangeSet 对当前快照的硬错误与剧情软跳过。
     * 返回 (硬错误, 软跳过的剧情改动)。硬错误非空 → 整集拒绝。
     * 市场门不在此处校验（见 DirectorEngine，先于本校验执行暂停语义）。
     */
    fun validateChangeSet(
        registry: DirectorRegistry,
        current: RegistrySnapshot,
        changeSet: ChangeSet,
        availableStoryModules: Set<String>,
        catalog: DirectorEnemyCatalog = DirectorEnemyCatalog.default()
    ): Pair<List<ChangeIssue>, List<ParamChange>> {
        val issues = mutableListOf<ChangeIssue>()
        val skipped = mutableListOf<ParamChange>()

        if (changeSet.changes.isEmpty() && changeSet.storyNodes.isEmpty()) {
            issues += ChangeIssue(RejectCode.EMPTY_CHANGESET)
            return issues to skipped
        }
        if (changeSet.baseRegistryVersion != current.version) {
            issues += ChangeIssue(RejectCode.VERSION_MISMATCH)
            return issues to skipped
        }

        // 铁律二优先：任一玩家字段 → 整集拒绝，不再逐条校验其余改动。
        val playerChange = changeSet.changes.firstOrNull { isPlayerField(it.entryId) }
        if (playerChange != null) {
            issues += ChangeIssue(RejectCode.PLAYER_FIELD_FORBIDDEN, playerChange.entryId)
            return issues to skipped
        }

        val seenKeys = mutableSetOf<String>()
        for (change in changeSet.changes) {
            val entry = registry.entry(change.entryId)
            if (entry == null) {
                issues += ChangeIssue(RejectCode.UNKNOWN_ENTRY, change.entryId)
                continue
            }
            if (entry.unitKind == UnitKind.PLAYER) {
                issues += ChangeIssue(RejectCode.PLAYER_FIELD_FORBIDDEN, change.entryId)
                continue
            }
            if (entry.isTemplate && change.targetId.isNullOrBlank()) {
                issues += ChangeIssue(RejectCode.MISSING_TARGET, change.entryId)
                continue
            }
            // Legal enemy/move ids + applicability + moveWeight direction.
            if (entry.unitKind == UnitKind.ENEMY) {
                val target = change.targetId!!
                if (entry.id == "enemy.moveWeight") {
                    // targetId = "<canonicalEnemyId>:<moveId>"; canonical
                    // ids themselves contain one colon.
                    val enemyId = target.split(':').take(2).joinToString(":")
                    val moveId = target.removePrefix(enemyId + ":")
                    val enemy = catalog.enemy(enemyId)
                    if (enemy == null || moveId.isEmpty() || moveId.contains(':')) {
                        issues += ChangeIssue(RejectCode.UNKNOWN_ENEMY, change.entryId)
                        continue
                    }
                    val move = enemy.move(moveId)
                    if (move == null) {
                        issues += ChangeIssue(RejectCode.UNKNOWN_MOVE, change.entryId)
                        continue
                    }
                    if (!catalog.isApplicable(entry.id, enemy) || !move.inRandomPool) {
                        // Weighting a heal/guard/miss/ult/signature move
                        // never strengthens: it is outside the random
                        // pool or dilutes damaging moves.
                        issues += ChangeIssue(RejectCode.PARAM_NOT_APPLICABLE, change.entryId)
                        continue
                    }
                    // Strength direction: raising this move's weight
                    // must not lower the pool's expected power.
                    val pool = enemy.poolMoves
                    fun expectedPower(weightOf: (MoveDef) -> Double): Double {
                        val totalWeight = pool.sumOf { weightOf(it) }
                        return pool.sumOf { weightOf(it) * it.power } / totalWeight
                    }
                    fun currentWeight(m: MoveDef): Double =
                        current.values[entry.valueKey(enemyId + ":" + m.id)] ?: entry.baseline
                    val before = expectedPower { currentWeight(it) }
                    val after = expectedPower {
                        if (it.id == moveId) change.to else currentWeight(it)
                    }
                    if (after < before - ParamEntry.EPS) {
                        issues += ChangeIssue(RejectCode.WEAKENING_FORBIDDEN, change.entryId)
                        continue
                    }
                } else {
                    val enemy = catalog.enemy(target)
                    if (enemy == null) {
                        issues += ChangeIssue(RejectCode.UNKNOWN_ENEMY, change.entryId)
                        continue
                    }
                    if (!catalog.isApplicable(entry.id, enemy)) {
                        issues += ChangeIssue(RejectCode.PARAM_NOT_APPLICABLE, change.entryId)
                        continue
                    }
                }
            }
            val key = entry.valueKey(change.targetId)
            if (!seenKeys.add(key)) {
                issues += ChangeIssue(RejectCode.DUPLICATE_CHANGE, change.entryId)
                continue
            }
            // 剧情模块缺失：软跳过（记 ErrorLog），不算硬错误。
            if (entry.unitKind == UnitKind.STORY && entry.unitId !in availableStoryModules) {
                skipped += change
                continue
            }
            val currentValue = current.valueOf(entry, change.targetId)
            if (abs(change.from - currentValue) > ParamEntry.EPS) {
                issues += ChangeIssue(RejectCode.FROM_MISMATCH, change.entryId)
                continue
            }
            if (change.to < entry.min - ParamEntry.EPS || change.to > entry.max + ParamEntry.EPS) {
                issues += ChangeIssue(RejectCode.OUT_OF_RANGE, change.entryId)
                continue
            }
            // 铁律一：不得削弱（按方向判定，覆盖 higher/lower 两种）。
            if (entry.weakens(currentValue, change.to)) {
                issues += ChangeIssue(RejectCode.WEAKENING_FORBIDDEN, change.entryId)
                continue
            }
        }
        return issues to skipped
    }
}

/**
 * 导演引擎：持有当前快照，[applyChangeSet] 为唯一高权限入口。
 *
 * @param availableStoryModules 当前存在的剧情模块 id 集合；不在其中的剧情改动软跳过。
 * @param marketGate 市场查询状态；QUERY_FAILED 时暂停新改动。
 * @param committer 快照提交钩子；抛异常触发回滚到上一快照。
 */
class DirectorEngine(
    private val registry: DirectorRegistry,
    private val config: DirectorConfig = DirectorConfig(),
    private val availableStoryModules: Set<String> = emptySet(),
    private val marketGate: MarketGate = MarketGate { MarketGateStatus.OPEN },
    private val committer: RegistryCommitter = RegistryCommitter { },
    val runLog: RunLog = RunLog(),
    val errorLog: ErrorLog = ErrorLog(),
    initialSnapshot: RegistrySnapshot? = null,
    private val enemyCatalog: DirectorEnemyCatalog = DirectorEnemyCatalog.default(),
    private val availableNodeModules: Set<String> = DirectorStoryModules.AVAILABLE
) {
    /** Player's current Story.QUESTS index; story nodes must trigger in the future. */
    @Volatile
    var currentQuestIndex: Int = 0
        private set

    fun setStoryProgress(questIndex: Int) {
        currentQuestIndex = questIndex.coerceAtLeast(0)
    }

    private var current: RegistrySnapshot = initialSnapshot ?: registry.baselineSnapshot()

    init {
        val registryIssues = RegistryValidator.validateRegistry(registry.entries)
        require(registryIssues.isEmpty()) {
            "invalid director registry: ${registryIssues.map { it.code.name + ':' + it.entryId }}"
        }
    }

    /** 当前快照（只读）。暂停/拒绝期间当前值照常供游戏流程使用。 */
    @Synchronized
    fun currentSnapshot(): RegistrySnapshot = current

    /**
     * 应用一个 ChangeSet。nowEpochMs 由调用方注入（便于测试与回放），
     * 用于市场来源新鲜度判定与日志时间戳。
     */
    @Synchronized
    fun applyChangeSet(changeSet: ChangeSet, nowEpochMs: Long): ApplyResult {
        // 市场门（Dot seq672）：先于一切校验，失败即暂停新改动，不拒绝、不改版本。
        marketGateBlock(changeSet, nowEpochMs)?.let { code ->
            errorLog.append(LogKind.MARKET_GATE_BLOCKED, code.name, nowEpochMs, changeSet.id, current.version)
            runLog.append(LogKind.CHANGESET_PAUSED, code.name, nowEpochMs, changeSet.id, current.version)
            return ApplyResult.Paused(code)
        }

        val (paramIssues, skipped) = RegistryValidator.validateChangeSet(
            registry, current, changeSet, availableStoryModules, enemyCatalog
        )
        val storyOutcome = StoryNodeValidator.validate(
            nodes = changeSet.storyNodes,
            existingNodeIds = current.storyNodes.map { it.nodeId }.toSet(),
            catalog = enemyCatalog,
            availableModules = availableNodeModules,
            currentQuestIndex = currentQuestIndex
        )
        val issues = paramIssues + storyOutcome.hardIssues
        if (issues.isNotEmpty()) {
            // 原子性：整集拒绝，当前快照原封不动。
            errorLog.append(
                LogKind.CHANGESET_REJECTED,
                issues.joinToString(",") { it.code.name },
                nowEpochMs, changeSet.id, current.version
            )
            return ApplyResult.Rejected(issues)
        }

        // 剧情软跳过：逐条记 ErrorLog，其余改动照常应用。
        for (skip in skipped) {
            errorLog.append(
                LogKind.STORY_MODULE_MISSING, skip.entryId, nowEpochMs, changeSet.id, current.version
            )
        }
        // Missing art/frontend/backend dependencies: one ErrorLog line
        // per missing module, node skipped, preset story continues.
        for ((node, missing) in storyOutcome.skipped) {
            for (dependency in missing) {
                errorLog.append(
                    LogKind.STORY_MODULE_MISSING,
                    node.nodeId + ":" + dependency,
                    nowEpochMs, changeSet.id, current.version
                )
            }
        }

        val previous = current
        val applied = changeSet.changes.filter { it !in skipped }
        val newValues = previous.values.toMutableMap()
        for (change in applied) {
            val entry = registry.entry(change.entryId)!!
            newValues[entry.valueKey(change.targetId)] = change.to
        }
        val next = RegistrySnapshot(
            previous.version + 1, newValues.toMap(),
            previous.storyNodes + storyOutcome.accepted
        )

        // 提交；失败则回滚到上一快照（内存状态从未切换，钩子侧尽力恢复）。
        try {
            committer.commit(next)
        } catch (t: Throwable) {
            runCatching { committer.commit(previous) }
            errorLog.append(
                LogKind.APPLY_FAILED_ROLLED_BACK, "COMMIT_FAILED",
                nowEpochMs, changeSet.id, previous.version
            )
            return ApplyResult.FailedRolledBack(RejectCode.COMMIT_FAILED)
        }
        current = next

        val audit = AuditRecord(
            changeSetId = changeSet.id,
            fromVersion = previous.version,
            toVersion = next.version,
            appliedEntryIds = applied.map { it.entryId },
            skippedEntryIds = skipped.map { it.entryId },
            appliedStoryNodeIds = storyOutcome.accepted.map { it.nodeId },
            skippedStoryNodeIds = storyOutcome.skipped.map { it.first.nodeId },
            marketSourceId = changeSet.marketSource!!.sourceId,
            tsEpochMs = nowEpochMs
        )
        runLog.append(
            LogKind.CHANGESET_APPLIED,
            (audit.appliedEntryIds + audit.appliedStoryNodeIds)
                .joinToString(",").ifEmpty { "NONE" },
            nowEpochMs, changeSet.id, next.version
        )
        for (nodeId in audit.appliedStoryNodeIds) {
            runLog.append(LogKind.STORY_APPLIED, nodeId, nowEpochMs, changeSet.id, next.version)
        }
        return ApplyResult.Applied(next, audit)
    }

    /** 市场门判定：返回暂停原因代码，或 null 表示放行。 */
    private fun marketGateBlock(changeSet: ChangeSet, nowEpochMs: Long): RejectCode? {
        if (changeSet.basis == DecisionBasis.LOCAL_LOG_ONLY) {
            return RejectCode.LOCAL_LOG_ONLY_FORBIDDEN
        }
        if (marketGate.status() == MarketGateStatus.QUERY_FAILED) {
            return RejectCode.MARKET_QUERY_FAILED
        }
        val source = changeSet.marketSource ?: return RejectCode.MARKET_SOURCE_MISSING
        if (!marketGate.isKnownSource(source)) return RejectCode.MARKET_SOURCE_UNKNOWN
        val age = nowEpochMs - source.observedAtEpochMs
        // 未来时间戳同样视为不新鲜（时钟异常/伪造）。
        if (age < 0 || age > config.marketFreshnessMs) return RejectCode.MARKET_SOURCE_STALE
        return null
    }
}

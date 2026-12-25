package com.aitrainer.game.director

import org.junit.Assert.*
import org.junit.Test

/**
 * AI 导演 stage0/1 核心测试：铁律一（双向防削弱）、铁律二（玩家字段整集拒绝）、
 * 版本/from 校验、原子性、市场门暂停、剧情模块缺失软跳过、提交失败回滚。
 */
class DirectorEngineTest {

    private val now = 1_000_000L

    private fun freshSource() = MarketSourceRef("market-feed", now - 1000L)

    private fun engine(
        gate: MarketGate = MarketGate { MarketGateStatus.OPEN },
        storyModules: Set<String> = emptySet(),
        committer: RegistryCommitter = RegistryCommitter { }
    ) = DirectorEngine(
        registry = DirectorRegistry.default(),
        availableStoryModules = storyModules,
        marketGate = gate,
        committer = committer
    )

    private fun changeSet(
        id: String = "cs-1",
        baseVersion: Long = 0L,
        changes: List<ParamChange>,
        source: MarketSourceRef? = freshSource(),
        basis: DecisionBasis = DecisionBasis.MARKET
    ) = ChangeSet(id, baseVersion, changes, source, basis)

    @Test fun baselineMatchesCombatCode() {
        val registry = DirectorRegistry.default()
        assertEquals(3.0, registry.entry("enemy.ultPeriodTurns")!!.baseline, 0.0)
        assertEquals(0.35, registry.entry("enemy.fickleUltChance")!!.baseline, 0.0)
        assertEquals(20.0, registry.entry("enemy.capitalThresholdPct")!!.baseline, 0.0)
        assertEquals(1.0, registry.entry("enemy.bossHitMultiplier")!!.baseline, 0.0)
        assertEquals(1.0, registry.entry("enemy.moveWeight")!!.baseline, 0.0)
        // 注册表不含玩家条目、不映射演出层
        assertTrue(registry.entries.none { it.unitKind == UnitKind.PLAYER })
        assertTrue(registry.entries.none { it.sourceRef.contains("SpellStage") })
        assertTrue(RegistryValidator.validateRegistry(registry.entries).isEmpty())
    }

    @Test fun applyStrengtheningSucceedsAndBumpsVersion() {
        val e = engine()
        val result = e.applyChangeSet(
            changeSet(
                changes = listOf(
                    ParamChange("enemy.fickleUltChance", "boss:cursor", 0.35, 0.50),
                    ParamChange("enemy.ultPeriodTurns", "boss:cursor", 3.0, 2.0)
                )
            ), now
        )
        assertTrue(result is ApplyResult.Applied)
        val applied = result as ApplyResult.Applied
        assertEquals(1L, applied.snapshot.version)
        assertEquals(0.50, applied.snapshot.values["enemy.fickleUltChance:boss:cursor"]!!, 0.0)
        assertEquals(2.0, applied.snapshot.values["enemy.ultPeriodTurns:boss:cursor"]!!, 0.0)
        assertEquals(0L, applied.audit.fromVersion)
        assertEquals(1L, applied.audit.toVersion)
        assertEquals("market-feed", applied.audit.marketSourceId)
        assertEquals(1, e.runLog.size())
        assertTrue(e.runLog.verify())
    }

    @Test fun weakeningHigherIsStrongerRejected() {
        val e = engine()
        // 先强化到 0.50，再试图降回 0.40（仍在范围内，但弱于当前值）→ 铁律一拒绝
        e.applyChangeSet(
            changeSet(changes = listOf(ParamChange("enemy.fickleUltChance", "boss:cursor", 0.35, 0.50))), now
        )
        val result = e.applyChangeSet(
            changeSet(
                id = "cs-2", baseVersion = 1L,
                changes = listOf(ParamChange("enemy.fickleUltChance", "boss:cursor", 0.50, 0.40))
            ), now
        )
        assertTrue(result is ApplyResult.Rejected)
        assertEquals(
            RejectCode.WEAKENING_FORBIDDEN,
            (result as ApplyResult.Rejected).issues.single().code
        )
        assertEquals(1L, e.currentSnapshot().version)
        assertEquals(0.50, e.currentSnapshot().values["enemy.fickleUltChance:boss:cursor"]!!, 0.0)
    }

    @Test fun weakeningLowerIsStrongerRejected() {
        val e = engine()
        // 大招周期越小越强：先 3→2，再试图 2→3（弱于当前值）→ 铁律一拒绝
        e.applyChangeSet(
            changeSet(changes = listOf(ParamChange("enemy.ultPeriodTurns", "boss:cursor", 3.0, 2.0))), now
        )
        val result = e.applyChangeSet(
            changeSet(
                id = "cs-2", baseVersion = 1L,
                changes = listOf(ParamChange("enemy.ultPeriodTurns", "boss:cursor", 2.0, 3.0))
            ), now
        )
        assertTrue(result is ApplyResult.Rejected)
        assertEquals(
            RejectCode.WEAKENING_FORBIDDEN,
            (result as ApplyResult.Rejected).issues.single().code
        )
        assertEquals(2.0, e.currentSnapshot().values["enemy.ultPeriodTurns:boss:cursor"]!!, 0.0)
    }

    @Test fun playerFieldRejectsWholeSetAtomically() {
        val e = engine()
        val result = e.applyChangeSet(
            changeSet(
                changes = listOf(
                    ParamChange("enemy.fickleUltChance", "boss:cursor", 0.35, 0.50),
                    ParamChange("player.atk", null, 100.0, 50.0)
                )
            ), now
        )
        assertTrue(result is ApplyResult.Rejected)
        assertEquals(
            RejectCode.PLAYER_FIELD_FORBIDDEN,
            (result as ApplyResult.Rejected).issues.single().code
        )
        // 原子性：合法的那条也没有生效，版本不变
        assertEquals(0L, e.currentSnapshot().version)
        assertNull(e.currentSnapshot().values["enemy.fickleUltChance:boss:cursor"])
    }

    @Test fun versionMismatchRejected() {
        val e = engine()
        val result = e.applyChangeSet(
            changeSet(
                baseVersion = 7L,
                changes = listOf(ParamChange("enemy.fickleUltChance", "boss:cursor", 0.35, 0.50))
            ), now
        )
        assertTrue(result is ApplyResult.Rejected)
        assertEquals(
            RejectCode.VERSION_MISMATCH,
            (result as ApplyResult.Rejected).issues.single().code
        )
        assertEquals(0L, e.currentSnapshot().version)
    }

    @Test fun fromMismatchRejectedAtomically() {
        val e = engine()
        val result = e.applyChangeSet(
            changeSet(
                changes = listOf(
                    ParamChange("enemy.bossHitMultiplier", "boss:cursor", 1.0, 1.5),
                    // from 与当前值（基线 0.35）不符
                    ParamChange("enemy.fickleUltChance", "boss:cursor", 0.60, 0.70)
                )
            ), now
        )
        assertTrue(result is ApplyResult.Rejected)
        assertTrue(
            (result as ApplyResult.Rejected).issues.any { it.code == RejectCode.FROM_MISMATCH }
        )
        // 原子性：第一条合法改动也不生效
        assertEquals(0L, e.currentSnapshot().version)
        assertNull(e.currentSnapshot().values["enemy.bossHitMultiplier:boss:cursor"])
    }

    @Test fun outOfRangeRejected() {
        val e = engine()
        val result = e.applyChangeSet(
            changeSet(
                changes = listOf(ParamChange("enemy.fickleUltChance", "boss:cursor", 0.35, 0.99))
            ), now
        )
        assertTrue(result is ApplyResult.Rejected)
        assertEquals(
            RejectCode.OUT_OF_RANGE,
            (result as ApplyResult.Rejected).issues.single().code
        )
    }

    @Test fun marketQueryFailurePausesNewChanges() {
        val e = engine(gate = MarketGate { MarketGateStatus.QUERY_FAILED })
        val result = e.applyChangeSet(
            changeSet(
                changes = listOf(ParamChange("enemy.fickleUltChance", "boss:cursor", 0.35, 0.50))
            ), now
        )
        assertTrue(result is ApplyResult.Paused)
        assertEquals(RejectCode.MARKET_QUERY_FAILED, (result as ApplyResult.Paused).code)
        // 暂停不改版本与当前值，当前/预设流程照常
        assertEquals(0L, e.currentSnapshot().version)
        assertTrue(e.errorLog.verify())
        assertTrue(e.runLog.verify())
    }

    @Test fun missingOrStaleMarketSourcePauses() {
        val e = engine()
        val missing = e.applyChangeSet(
            changeSet(
                changes = listOf(ParamChange("enemy.fickleUltChance", "boss:cursor", 0.35, 0.50)),
                source = null
            ), now
        )
        assertTrue(missing is ApplyResult.Paused)
        assertEquals(RejectCode.MARKET_SOURCE_MISSING, (missing as ApplyResult.Paused).code)

        val stale = e.applyChangeSet(
            changeSet(
                id = "cs-2",
                changes = listOf(ParamChange("enemy.fickleUltChance", "boss:cursor", 0.35, 0.50)),
                source = MarketSourceRef("market-feed", now - DirectorConfig.DEFAULT_MARKET_FRESHNESS_MS - 1)
            ), now
        )
        assertTrue(stale is ApplyResult.Paused)
        assertEquals(RejectCode.MARKET_SOURCE_STALE, (stale as ApplyResult.Paused).code)
        assertEquals(0L, e.currentSnapshot().version)
    }

    @Test fun localLogOnlyDecisionPaused() {
        val e = engine()
        val result = e.applyChangeSet(
            changeSet(
                changes = listOf(ParamChange("enemy.fickleUltChance", "boss:cursor", 0.35, 0.50)),
                basis = DecisionBasis.LOCAL_LOG_ONLY
            ), now
        )
        assertTrue(result is ApplyResult.Paused)
        assertEquals(RejectCode.LOCAL_LOG_ONLY_FORBIDDEN, (result as ApplyResult.Paused).code)
    }

    @Test fun missingStoryModuleSoftSkipped() {
        val e = engine(storyModules = emptySet())
        val result = e.applyChangeSet(
            changeSet(
                changes = listOf(
                    ParamChange("enemy.capitalThresholdPct", "boss:cursor", 20.0, 30.0),
                    ParamChange("story.encounterIntensity", null, 1.0, 1.5)
                )
            ), now
        )
        assertTrue(result is ApplyResult.Applied)
        val applied = result as ApplyResult.Applied
        assertEquals(listOf("enemy.capitalThresholdPct"), applied.audit.appliedEntryIds)
        assertEquals(listOf("story.encounterIntensity"), applied.audit.skippedEntryIds)
        assertEquals(30.0, applied.snapshot.values["enemy.capitalThresholdPct:boss:cursor"]!!, 0.0)
        // 剧情值未被改动（仍为基线），且 ErrorLog 有一条模块缺失记录
        assertEquals(1.0, applied.snapshot.values["story.encounterIntensity"]!!, 0.0)
        assertEquals(1, e.errorLog.size())
        assertTrue(e.errorLog.lines().single().contains("STORY_MODULE_MISSING"))
        assertTrue(e.errorLog.verify())
    }

    @Test fun presentStoryModuleApplies() {
        val e = engine(storyModules = setOf("story.encounters"))
        val result = e.applyChangeSet(
            changeSet(
                changes = listOf(ParamChange("story.encounterIntensity", null, 1.0, 1.5))
            ), now
        )
        assertTrue(result is ApplyResult.Applied)
        assertEquals(
            1.5,
            (result as ApplyResult.Applied).snapshot.values["story.encounterIntensity"]!!, 0.0
        )
    }

    @Test fun commitFailureRollsBackToPreviousSnapshot() {
        var commits = 0
        val e = engine(committer = RegistryCommitter {
            commits++
            if (commits == 1) throw IllegalStateException("disk full")
        })
        val result = e.applyChangeSet(
            changeSet(
                changes = listOf(ParamChange("enemy.moveWeight", "boss:cursor:cursor_agent", 1.0, 2.0))
            ), now
        )
        assertTrue(result is ApplyResult.FailedRolledBack)
        assertEquals(RejectCode.COMMIT_FAILED, (result as ApplyResult.FailedRolledBack).code)
        assertEquals(0L, e.currentSnapshot().version)
        assertNull(e.currentSnapshot().values["enemy.moveWeight:boss:cursor:cursor_agent"])
        assertTrue(e.errorLog.lines().single().contains("APPLY_FAILED_ROLLED_BACK"))
    }
}

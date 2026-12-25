package com.aitrainer.game.director

import com.aitrainer.game.battle.EnemyDirectorParams
import kotlin.math.roundToInt

/**
 * Stage 3 consumption adapters: registry snapshot -> actual game
 * execution points. Every value is re-clamped to its registry range
 * (defence in depth: even a hand-edited snapshot file cannot weaken
 * an enemy below baseline), and a null/disabled snapshot yields pure
 * baseline params, i.e. zero behaviour change when unconfigured.
 */
object DirectorBattleAdapter {

    fun paramsFor(
        registry: DirectorRegistry,
        snapshot: RegistrySnapshot?,
        enemyUnitId: String
    ): EnemyDirectorParams {
        if (snapshot == null) return EnemyDirectorParams()
        fun value(entryId: String, targetId: String?): Double {
            val entry = registry.entry(entryId) ?: return Double.NaN
            return snapshot.valueOf(entry, targetId).coerceIn(entry.min, entry.max)
        }
        val weights = mutableMapOf<String, Float>()
        val prefix = "enemy.moveWeight:$enemyUnitId:"
        for ((key, v) in snapshot.values) {
            if (key.startsWith(prefix)) {
                weights[key.removePrefix(prefix)] = v.toFloat().coerceIn(1f, 4f)
            }
        }
        return EnemyDirectorParams(
            ultPeriodTurns = value("enemy.ultPeriodTurns", enemyUnitId)
                .takeIf { it.isFinite() }?.roundToInt()?.coerceIn(1, 3) ?: 3,
            fickleUltChance = value("enemy.fickleUltChance", enemyUnitId)
                .takeIf { it.isFinite() }?.toFloat()?.coerceIn(0.35f, 0.80f) ?: 0.35f,
            capitalThresholdPct = value("enemy.capitalThresholdPct", enemyUnitId)
                .takeIf { it.isFinite() }?.roundToInt()?.coerceIn(20, 50) ?: 20,
            bossHitMultiplier = value("enemy.bossHitMultiplier", enemyUnitId)
                .takeIf { it.isFinite() }?.toFloat()?.coerceIn(1f, 2f) ?: 1f,
            moveWeights = weights,
            hpMul = value("enemy.hpMul", enemyUnitId)
                .takeIf { it.isFinite() }?.toFloat()?.coerceIn(1f, 1.5f) ?: 1f,
            atkMul = value("enemy.atkMul", enemyUnitId)
                .takeIf { it.isFinite() }?.toFloat()?.coerceIn(1f, 1.5f) ?: 1f,
            defMul = value("enemy.defMul", enemyUnitId)
                .takeIf { it.isFinite() }?.toFloat()?.coerceIn(1f, 1.5f) ?: 1f,
            ultPowerMul = value("enemy.ultPowerMul", enemyUnitId)
                .takeIf { it.isFinite() }?.toFloat()?.coerceIn(1f, 1.3f) ?: 1f,
            healMul = value("enemy.healMul", enemyUnitId)
                .takeIf { it.isFinite() }?.toFloat()?.coerceIn(1f, 2f) ?: 1f
        )
    }
}

/**
 * Story registry consumption. When the story module does not exist in
 * this build, the preset intensity (1.0) is used and the missing
 * module is recorded in the ErrorLog — never silently applied, never
 * blocking play.
 */
class DirectorStoryAdapter(
    private val registry: DirectorRegistry,
    private val availableStoryModules: Set<String>,
    private val runLog: RunLog,
    private val errorLog: ErrorLog
) {
    fun encounterIntensity(snapshot: RegistrySnapshot?, nowEpochMs: Long): Double {
        val entry = registry.entry("story.encounterIntensity") ?: return 1.0
        if (snapshot == null) return entry.baseline
        if (entry.unitId !in availableStoryModules) {
            errorLog.append(
                LogKind.STORY_MODULE_MISSING, entry.id, nowEpochMs,
                registryVersion = snapshot.version
            )
            return entry.baseline
        }
        val value = snapshot.valueOf(entry).coerceIn(entry.min, entry.max)
        runLog.append(
            LogKind.STORY_APPLIED, entry.id, nowEpochMs,
            registryVersion = snapshot.version
        )
        return value
    }
}

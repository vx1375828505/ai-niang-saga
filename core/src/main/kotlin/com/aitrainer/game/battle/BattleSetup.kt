package com.aitrainer.game.battle

import com.aitrainer.game.CardDef
import com.aitrainer.game.Mon
import com.aitrainer.game.UnitStats
import com.aitrainer.game.director.DirectorEnemyCatalog
import com.aitrainer.game.world.AiBosses
import com.aitrainer.game.world.BossTuning
import com.aitrainer.game.world.Dungeons
import com.aitrainer.game.world.Spawns
import com.aitrainer.game.world.WorldState
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 纯 Kotlin 战斗准备、敌方组装与战后恢复规则（零 libGDX 依赖）。
 * 保持原有 Boss 调参、AI 导演数值倍率、属性倍率与战后回血规则逐项一致。
 */
object BattleSetup {

    data class FoeSetup(
        val foe: Mon,
        val bossNodeId: String?,
        val bossMech: String?,
        val bossHit: Int,
        val bossAtk0: Int,
        val bossCapital: Int,
        val partyAtkMul: Float,
        val directorEnemyId: String
    )

    /** 解析本场战斗对应的 AI Boss 节点 ID（优先显式节点，其次按主线事件匹配）。 */
    fun resolveBossNodeId(explicitBossNodeId: String?, eventId: String?): String? =
        explicitBossNodeId ?: eventId?.let { ev ->
            AiBosses.ALL.firstOrNull { it.storyQuest == ev }?.nodeId
        }

    /** 解析 AI 导演敌方注册表规范 ID。 */
    fun resolveDirectorEnemyId(explicitBossNodeId: String?, eventId: String?, foeId: String): String =
        DirectorEnemyCatalog.canonicalId(resolveBossNodeId(explicitBossNodeId, eventId), foeId)

    /** 计算刷怪区野怪等级（叠加 AI 导演剧情强度，1.0 = 原样）。 */
    fun spawnLevel(
        teamLv: Int,
        beastStrength: Int,
        depth: Int,
        elite: Boolean,
        storyIntensity: Double
    ): Int = Spawns.level(teamLv, beastStrength, depth, elite) +
        ((storyIntensity - 1.0) * 5).roundToInt().coerceAtLeast(0)

    /** 组装敌方出场单位与 Boss / 导演战斗参数。 */
    fun prepareFoe(
        foeId: String,
        lv: Int,
        fallbackId: String?,
        tuning: Dungeons.Tuning?,
        bossId: String?,
        bossMech: String?,
        explicitBossNodeId: String?,
        eventId: String?,
        cards: Map<String, CardDef>,
        world: WorldState,
        teamTotalNano: Long,
        directorParams: EnemyDirectorParams
    ): FoeSetup {
        val bossNode = resolveBossNodeId(explicitBossNodeId, eventId)
        val directorEnemyId = DirectorEnemyCatalog.canonicalId(bossNode, foeId)
        val abDef = bossNode?.let { AiBosses.of(it) }
        val baseFoe = UnitStats.resolveUnit(cards, foeId, lv, fallbackId, tuning)
        val resolvedMech = if (abDef != null) (bossMech ?: AiBosses.mech(abDef.nodeId)) else bossMech

        val tunedFoe: Mon
        val bossHit: Int
        var bossAtk0: Int
        val bossCapital: Int
        val partyAtkMul: Float
        if (abDef != null && BossTuning.enabled) {
            tunedFoe = AiBosses.mon(baseFoe, abDef.nodeId, world)
            bossHit = AiBosses.hitPct(abDef.nodeId, world)
            bossAtk0 = if (bossHit > 0) tunedFoe.atk else 0
            bossCapital = if (abDef.nodeId == AiBosses.CAPITAL_UNLOCK || abDef.storyQuest == "launch2022") -1
                else AiBosses.capitalPower(abDef.nodeId, world)
            partyAtkMul = AiBosses.partyAtkMul(abDef.nodeId, teamTotalNano)
        } else {
            tunedFoe = BossTuning.mon(baseFoe, bossId)
            bossHit = 0
            bossAtk0 = 0
            bossCapital = -1
            partyAtkMul = 1f
        }

        val scaledFoe = UnitStats.applyEnemyDirectorScaling(tunedFoe, directorParams)
        if (bossHit > 0) bossAtk0 = scaledFoe.atk

        return FoeSetup(
            foe = scaledFoe,
            bossNodeId = abDef?.nodeId,
            bossMech = resolvedMech,
            bossHit = bossHit,
            bossAtk0 = bossAtk0,
            bossCapital = bossCapital,
            partyAtkMul = partyAtkMul,
            directorEnemyId = directorEnemyId
        )
    }

    /** 开战前整理我方状态：重置攻击、倒下队员扶起至 50%、套用 Boss 战我方攻击加成、清空异常。 */
    fun preparePartyForBattle(party: List<Mon>, partyAtkMul: Float) {
        party.forEach {
            it.atk = it.atk0
            if (it.hp <= 0) it.hp = (it.hpMax * 0.5f).roundToInt()
            if (partyAtkMul > 1f) it.atk = (it.atk0 * partyAtkMul).roundToInt().coerceAtLeast(1)
            it.status = null
            it.statusTurn = 0
        }
    }

    /** 战后胜利恢复：倒下队员扶起至 30%；若为 AI Boss 战则全队满血。 */
    fun recoverPartyAfterWin(party: List<Mon>, isAiBossNode: Boolean) {
        party.forEach { if (it.hp <= 0) it.hp = max(1, (it.hpMax * 0.3f).roundToInt()) }
        if (isAiBossNode) {
            party.forEach { it.hp = it.hpMax }
        }
    }

    /** 战败/撤退恢复：AI Boss 战全队满血；普通战低于 60% 抬至 60%。 */
    fun recoverPartyAfterLoss(party: List<Mon>, isAiBossNode: Boolean) {
        if (isAiBossNode) {
            party.forEach { it.hp = it.hpMax }
        } else {
            party.forEach {
                if (it.hp < it.hpMax * 0.6f) it.hp = max(1, (it.hpMax * 0.6f).roundToInt())
            }
        }
    }

    /** 敌方大招预警回合判定（受导演 ultPeriodTurns 控制，1..3）。 */
    fun isDangerousTurn(turn: Int, params: EnemyDirectorParams): Boolean {
        val period = params.ultPeriodTurns.coerceIn(1, 3)
        return turn % period == period - 1
    }

    /** 属性克制倍率查询，未定义返回 1.0。 */
    fun typeMultiplier(chart: Map<String, Map<String, Float>>, attackerType: String, defenderType: String): Float =
        chart[attackerType]?.get(defenderType) ?: 1f
}

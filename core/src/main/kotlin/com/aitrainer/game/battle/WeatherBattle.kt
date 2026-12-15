package com.aitrainer.game.battle

import com.aitrainer.game.world.WeatherState
import com.aitrainer.game.world.WeatherSystem

/**
 * 天气接进战斗（2026-12-15，系统侧）。
 *
 * 每次出手的伤害乘一个天气倍率：属性伤害修正 × (1 + 命中偏移)，再钳在 weather.json 的
 * damageMulMin..damageMulMax（默认 0.90..1.12）以内。
 *
 * - 引擎没有命中骰，加一颗骰会改变随机数顺序、让同种子的旧战斗结果变样，所以命中偏移按期望值折进伤害：
 *   命中 −3% 就是伤害 ×0.97。不掷骰，不消耗战斗随机数。
 * - 室内（大厦里）不受影响（affectIndoorBattles = false）。
 * - 老板战一律不受影响：老板数值 12-15 刚定，天气不去动它。
 * - 没有天气（null，老存档、旧调用）倍率 = 1，结果和以前一模一样。
 * - 敌我同样受影响，按出手一方的属性算。
 */
object WeatherBattle {
    fun mul(
        system: WeatherSystem,
        state: WeatherState?,
        indoor: Boolean,
        bossFight: Boolean,
        attackerType: String
    ): Float {
        if (state == null || bossFight) return 1f
        val mod = system.combatMod(state, indoor, attackerType)
        if (mod.isNeutral) return 1f
        val r = system.config.rules
        return (mod.damageMul * (1f + mod.accuracyDelta)).coerceIn(r.damageMulMin, r.damageMulMax)
    }

    /** 给界面用：这场战斗里某属性出手的天气倍率。 */
    fun mul(rules: BattleRules, state: BattleState, attackerType: String): Float =
        mul(rules.weather, state.weather, state.indoor, state.bossId != null, attackerType)
}

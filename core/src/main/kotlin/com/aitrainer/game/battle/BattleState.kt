package com.aitrainer.game.battle

import com.aitrainer.game.AiTrainerGame
import com.aitrainer.game.world.WeatherState
import com.aitrainer.game.world.WeatherSystem

/** 战斗中一个单位的数值快照。skills 只用于敌方按意图出招。 */
data class Fighter(
    val id: String,
    val type: String,
    val hp: Int,
    val hpMax: Int,
    val atk: Int,
    val df: Int,
    val status: String? = null,
    val statusTurn: Int = 0,
    val skills: List<AiTrainerGame.Skill> = emptyList()
)

/**
 * 结算前后的战斗状态。引擎只读入一份、返回一份新的，不碰游戏里的对象。
 * shield：敌方护盾（敌方上一招是防御）。guarded：我方防御，敌方下一击 ×0.55。
 * recovery：敌方上一招是无伤招，下回合不再连续选无伤招。
 * parry：我方架好的格挡反击（[MoveKit.parry] 的招打出后才有），随 guarded 一起在对手回击后清掉。
 */
data class BattleState(
    val party: List<Fighter>,
    val active: Int,
    val foe: Fighter,
    val bossId: String? = null,
    val mech: String? = null,
    val bossBack: Boolean = false,
    val sideFight: Boolean = false,
    val turn: Int = 0,
    val intent: Int = 0,
    val focused: Boolean = false,
    val guarded: Boolean = false,
    val exposed: Boolean = false,
    val shield: Boolean = false,
    val recovery: Boolean = false,
    val lastMove: String = "",
    val parry: ParryReady? = null,
    /** 市值觉醒强度 0..1000（AiBosses.capitalPower）；-1 = 这场没有 */
    val capital: Int = -1,
    /** 这场已经觉醒过（每场只一次） */
    val capitalUsed: Boolean = false,
    /**
     * AI 老板的普通招按百分比打（AiBosses.hitPct）：一招 pw 50 的普通招 = 出战角色最大体力 × bossHit%，
     * 按招式 pw 和老板攻击变化（激怒、市值觉醒等）同比例缩放；0 = 照旧按攻防算。大招不受影响。
     */
    val bossHit: Int = 0,
    /** 开战时老板的攻击（bossHit 的基准）；0 = 不缩放 */
    val bossAtk0: Int = 0,
    /** 开战时的天气与昼夜（T38）。null = 不受天气影响，老调用和老存档照旧。见 [WeatherBattle]。 */
    val weather: WeatherState? = null,
    /** 在大厦等室内开战：天气默认不影响（weather.json 的 affectIndoorBattles）。 */
    val indoor: Boolean = false
)

/** 不随回合变化的规则数据：属性克制表、全局伤害系数、国产标记、被指控蒸馏的角色、天气规则。 */
data class BattleRules(
    val chart: Map<String, Map<String, Float>>,
    val dmgFactor: Float,
    val domestic: Set<String>,
    val accused: Set<String>,
    /** 天气规则（content/weather.json）；不传就用内置默认值 */
    val weather: WeatherSystem = WeatherSystem()
) {
    fun typeMul(a: String, b: String) = chart[a]?.get(b) ?: 1f
}

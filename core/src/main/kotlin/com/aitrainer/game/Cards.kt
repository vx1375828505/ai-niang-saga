package com.aitrainer.game

/**
 * 卡牌、招式和出场单位。战斗规则、Boss 数值和画面都读这些数据，
 * 不再从 [AiTrainerGame] 里取类型。字段与原先嵌在游戏类里的定义一致。
 */
data class Skill(
    val id: String,
    val name: String,
    val pw: Int,
    val cost: Int,
    val acc: Float,
    val eff: String?,
    val risk: String?,
    val line: String
)

data class CardDef(
    val id: String,
    val name: String,
    val type: String,
    val art: String,
    val hp: Int,
    val atk: Int,
    val df: Int,
    val spd: Int,
    val skills: List<Skill>
)

data class Mon(
    val def: CardDef,
    var lv: Int,
    var hp: Int,
    val hpMax: Int,
    var atk: Int,
    var df: Int,
    var status: String? = null,
    var statusTurn: Int = 0,
    val atk0: Int = atk
)

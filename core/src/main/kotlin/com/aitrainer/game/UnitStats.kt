package com.aitrainer.game

import com.aitrainer.game.battle.EnemyDirectorParams
import com.aitrainer.game.world.Dungeons
import kotlin.math.roundToInt

/**
 * 纯 Kotlin 单位数值构建公式（照网页版 game.js 的 STORY 公式：每级 +6%）。
 * 零 libGDX 依赖，数值结果逐位一致。
 */
object UnitStats {

    fun buildUnit(def: CardDef, lv: Int, tuning: Dungeons.Tuning? = null): Mon {
        val g = 1f + (lv - 1) * 0.06f
        val hpBase = (def.hp * 0.25f + 300f) * g
        val hpMax = (hpBase * (tuning?.hpMul ?: 1f)).roundToInt().coerceAtLeast(1)
        val atk = (((def.atk * 0.5f + 65f) * g) * (tuning?.atkMul ?: 1f)).roundToInt().coerceAtLeast(1)
        val df = (((def.df * 0.5f + 50f) * g) * (tuning?.defMul ?: 1f)).roundToInt().coerceAtLeast(1)
        return Mon(
            def = def,
            lv = lv,
            hp = hpMax,
            hpMax = hpMax,
            atk = atk,
            df = df
        )
    }

    fun resolveUnit(
        cards: Map<String, CardDef>,
        id: String,
        lv: Int,
        fallbackId: String? = null,
        tuning: Dungeons.Tuning? = null
    ): Mon {
        val def = cards[id] ?: fallbackId?.let { cards[it] } ?: cards.values.first()
        return buildUnit(def, lv, tuning)
    }

    /**
     * AI 导演敌方数值倍率缩放（仅增强敌方 hp/atk/def，基线 1.0 = 原样）。
     */
    fun applyEnemyDirectorScaling(foe: Mon, params: EnemyDirectorParams): Mon {
        val hpMax = (foe.hpMax * params.hpMul).roundToInt().coerceAtLeast(1)
        val atk = (foe.atk * params.atkMul).roundToInt().coerceAtLeast(1)
        val df = (foe.df * params.defMul).roundToInt().coerceAtLeast(1)
        return foe.copy(hp = hpMax, hpMax = hpMax, atk = atk, atk0 = atk, df = df)
    }
}

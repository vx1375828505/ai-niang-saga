package com.aitrainer.game.world

import com.aitrainer.game.AiTrainerGame
import com.aitrainer.game.battle.BattleEngine
import com.aitrainer.game.battle.Fighter
import kotlin.math.roundToInt

/**
 * 主线 Boss 加强（2026-12-15，等老板确认数值）。主线战和反复挑战都用；路人、野怪不变。
 * - 血更厚：最大体力 × hpMul（满血开打）。有「复活」机制的 Boss 打倒一次还会满血回来。
 * - 下手更重：攻击 × atkMul。
 * - 大招：每逢强攻回合（第 3、6、9… 回合）必放，提前一回合在战斗顶栏预告。
 *   伤害 = 当时出战角色最大体力 × ultPct%，不看攻防和克制；防御招减到 ×0.55（格挡反击按它自己的减伤）。
 *   ultPct ≥ 100 时，没防御、满血也会被一招打倒。
 * 数值和胜率模拟见 core/src/test/kotlin/com/aitrainer/game/world/BossBalanceTest.kt。
 */
object BossTuning {
    data class Tune(val hpMul: Float, val atkMul: Float, val ultPct: Int, val ultName: String)

    /** 按 Story.Boss.id（主线段 id）。 */
    val table: Map<String, Tune> = linkedMapOf(
        "launch2022" to Tune(1.10f, 1.00f, 20, "爆款发布会"),
        "board2023" to Tune(1.50f, 1.10f, 45, "董事会政变"),
        "deepseek2025" to Tune(4.50f, 1.20f, 105, "开源核爆"),
        "distill2026" to Tune(2.50f, 1.20f, 85, "宪法审判"),
        "musk2026" to Tune(4.20f, 1.20f, 115, "星舰撞击"),
        "jensen2026" to Tune(3.20f, 1.25f, 150, "算力垄断")
    )

    /** 只给桌面截图检查用：自动点按的机器人不会防大招，打不过后几位 Boss。游戏里一直开着。 */
    internal var enabled = true

    fun of(bossId: String?): Tune? = if (!enabled) null else bossId?.let { table[it] }

    fun ult(t: Tune) = AiTrainerGame.Skill("ult", t.ultName, t.ultPct, 0, 1f, BattleEngine.ULT, null, "")

    /** 大招放在最后；专属技（对手本来就不用）拿掉，免得大招被当成专属技排除。 */
    fun skills(base: List<AiTrainerGame.Skill>, t: Tune) = base.filter { it.id != "signature" && it.eff != BattleEngine.ULT } + ult(t)

    fun hp(base: Int, t: Tune) = (base * t.hpMul).roundToInt()
    fun atk(base: Int, t: Tune) = (base * t.atkMul).roundToInt()

    /** 游戏里的 Boss 单位：mkUnit 之后套一次。 */
    fun mon(m: AiTrainerGame.Mon, bossId: String?): AiTrainerGame.Mon = of(bossId)?.let { mon(m, it) } ?: m

    /** 直接给一套加强（AiBosses.tuneFor 算好的：含「输了变强」「强行开战」） */
    fun mon(m: AiTrainerGame.Mon, t: Tune): AiTrainerGame.Mon {
        val hpMax = hp(m.hpMax, t)
        return m.copy(def = m.def.copy(skills = skills(m.def.skills, t)), hp = hpMax, hpMax = hpMax, atk = atk(m.atk, t))
    }

    /** 引擎 / 模拟用的同一套加强。 */
    fun fighter(f: Fighter, bossId: String?): Fighter = of(bossId)?.let { fighter(f, it) } ?: f

    fun fighter(f: Fighter, t: Tune): Fighter {
        val hpMax = hp(f.hpMax, t)
        return f.copy(hp = hpMax, hpMax = hpMax, atk = atk(f.atk, t), skills = skills(f.skills, t))
    }
}

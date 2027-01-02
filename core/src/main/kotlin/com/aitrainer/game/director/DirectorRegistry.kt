package com.aitrainer.game.director

/**
 * AI 导演 stage0/1：敌方/剧情参数注册表（纯 Kotlin，无 Android、无经济/存档依赖）。
 *
 * 注册表是导演唯一能碰的参数全集：每条参数都映射到真实的战斗决策/数值模块
 * （[ParamEntry.sourceRef]），不映射任何演出层（如 SpellStage 只负责显示，不进注册表）。
 * 本包尚未接入游戏循环；未配置时对现有行为零影响。
 */

/** 参数归属。PLAYER 只用于识别并整集拒绝导演对玩家字段的改动（铁律二），注册表里不允许出现。 */
enum class UnitKind { ENEMY, STORY, PLAYER }

/**
 * 强度方向，逐参数单独声明：数值越大越强，或数值越小越强。
 * 铁律一（不得削弱敌方）按此方向判定，两个方向都覆盖。
 */
enum class StrengthDirection { HIGHER_IS_STRONGER, LOWER_IS_STRONGER }

/** 参数生效范围。 */
enum class ApplyScope {
    /** 对所有敌方单位生效（如大招周期）。 */
    ALL_ENEMIES,

    /** 只对某个敌方单位/招式生效（配合 ParamChange.targetId）。 */
    SINGLE_UNIT,

    /** 剧情模块参数；模块不存在时软跳过（见 DirectorEngine）。 */
    STORY_MODULE
}

/**
 * 一条可调参数的注册定义。
 *
 * @param id 全局唯一 id，如 "enemy.ultPeriodTurns"。
 * @param unitId 单位 id；"*" 表示模板条目（实际目标由 ParamChange.targetId 给出，如具体招式）。
 * @param param 参数名（与 sourceRef 指向模块里的概念对应）。
 * @param baseline 现有代码里的基线值；注册表初始值即基线。
 * @param min 允许的最小值（含）。[min, max] 必须包含 baseline，且不得包含比 baseline 更弱的值：
 *   HIGHER_IS_STRONGER 时 min == baseline，LOWER_IS_STRONGER 时 max == baseline，
 *   这样范围校验本身就挡住“弱于基线”，铁律一再挡住“弱于当前值”。
 * @param sourceRef 实际执行该参数的战斗决策/数值模块引用（文件 + 符号），供审计与后续接线核对。
 */
data class ParamEntry(
    val id: String,
    val unitKind: UnitKind,
    val unitId: String,
    val param: String,
    val baseline: Double,
    val min: Double,
    val max: Double,
    val strengthDirection: StrengthDirection,
    val applyScope: ApplyScope,
    val sourceRef: String
) {
    /** 该条目是否为模板（需要 ParamChange.targetId 指定具体目标）。 */
    val isTemplate: Boolean get() = unitId == "*"

    /** 值表里的键：普通条目即 id；模板条目为 "id:targetId"。 */
    fun valueKey(targetId: String?): String =
        if (isTemplate) "$id:${requireNotNull(targetId) { "template entry $id requires targetId" }}" else id

    /** to 相对 from 是否削弱（铁律一）。相等不算削弱。 */
    fun weakens(from: Double, to: Double): Boolean = when (strengthDirection) {
        StrengthDirection.HIGHER_IS_STRONGER -> to < from - EPS
        StrengthDirection.LOWER_IS_STRONGER -> to > from + EPS
    }

    companion object { const val EPS = 1e-9 }
}

/**
 * 注册表的一份不可变快照：版本号 + 全部当前值。
 * 导演每次成功应用一个 ChangeSet，版本 +1 并产生新快照；失败则保留旧快照（回滚）。
 */
data class RegistrySnapshot(
    val version: Long,
    val values: Map<String, Double>,
    /** Director-added future story nodes (pending; shown state lives in the RunLog). */
    val storyNodes: List<StoryNode> = emptyList()
) {
    fun valueOf(entry: ParamEntry, targetId: String? = null): Double =
        values[entry.valueKey(targetId)] ?: entry.baseline
}

/** 注册表定义（条目全集）+ 初始快照。条目定义在运行期不可变，只有值随版本演进。 */
class DirectorRegistry(val entries: List<ParamEntry>) {

    private val byId: Map<String, ParamEntry> = entries.associateBy { it.id }

    fun entry(id: String): ParamEntry? = byId[id]

    /** 基线快照（version 0）：非模板条目取 baseline；模板条目无具体目标时不预置，读取时回退 baseline。 */
    fun baselineSnapshot(): RegistrySnapshot =
        RegistrySnapshot(0L, entries.filter { !it.isTemplate }.associate { it.id to it.baseline })

    companion object {
        /**
         * stage0/1 默认注册表。基线值逐一对应现有代码：
         * - 大招周期 3 回合：BattleEngine.planReply 中 `turn % 3 == 2` 放 ult。
         * - 变卦型大招概率 0.35：planReply 中 mech == FICKLE 时 `random.nextFloat() < 0.35f`。
         * - 市值觉醒阈值 20%：BattleEngine.CAPITAL_AT_PCT，capitalCheck 在 foe.hp ≤ 20% 时触发。
         * - bossHit 倍率 1.0：BattleState.bossHit 由 BattleEngine 伤害分支执行（按百分比打），
         *   导演倍率后续接线时乘在该执行点上，基线 1.0 即现状。
         * - 单招权重 1.0：planReply 随机池目前等权，导演权重后续接线时作用于该池，基线 1.0 即等权。
         * 上限为 stage0/1 的保守封顶，后续阶段按平衡数据再放宽；下限/上限按方向钉在基线上防削弱。
         */
        fun default(): DirectorRegistry = DirectorRegistry(
            listOf(
                ParamEntry(
                    id = "enemy.ultPeriodTurns",
                    unitKind = UnitKind.ENEMY,
                    unitId = "*",
                    param = "ultPeriodTurns",
                    baseline = 3.0,
                    min = 1.0,
                    max = 3.0,
                    strengthDirection = StrengthDirection.LOWER_IS_STRONGER,
                    applyScope = ApplyScope.SINGLE_UNIT,
                    sourceRef = "battle/BattleEngine.kt BattleEngine.planReply (ult on turn % period == period - 1)"
                ),
                ParamEntry(
                    id = "enemy.fickleUltChance",
                    unitKind = UnitKind.ENEMY,
                    unitId = "*",
                    param = "fickleUltChance",
                    baseline = 0.35,
                    min = 0.35,
                    max = 0.80,
                    strengthDirection = StrengthDirection.HIGHER_IS_STRONGER,
                    applyScope = ApplyScope.SINGLE_UNIT,
                    sourceRef = "battle/BattleEngine.kt BattleEngine.planReply (mech == FICKLE ult roll)"
                ),
                ParamEntry(
                    id = "enemy.capitalThresholdPct",
                    unitKind = UnitKind.ENEMY,
                    unitId = "*",
                    param = "capitalThresholdPct",
                    baseline = 20.0,
                    min = 20.0,
                    max = 50.0,
                    strengthDirection = StrengthDirection.HIGHER_IS_STRONGER,
                    applyScope = ApplyScope.SINGLE_UNIT,
                    sourceRef = "battle/BattleEngine.kt BattleEngine.CAPITAL_AT_PCT / capitalCheck"
                ),
                ParamEntry(
                    id = "enemy.bossHitMultiplier",
                    unitKind = UnitKind.ENEMY,
                    unitId = "*",
                    param = "bossHitMultiplier",
                    baseline = 1.0,
                    min = 1.0,
                    max = 2.0,
                    strengthDirection = StrengthDirection.HIGHER_IS_STRONGER,
                    applyScope = ApplyScope.SINGLE_UNIT,
                    sourceRef = "battle/BattleState.kt BattleState.bossHit executed in battle/BattleEngine.kt damage branch"
                ),
                ParamEntry(
                    id = "enemy.moveWeight",
                    unitKind = UnitKind.ENEMY,
                    unitId = "*",
                    param = "moveWeight",
                    baseline = 1.0,
                    min = 1.0,
                    max = 4.0,
                    strengthDirection = StrengthDirection.HIGHER_IS_STRONGER,
                    applyScope = ApplyScope.SINGLE_UNIT,
                    sourceRef = "battle/BattleEngine.kt BattleEngine.planReply random pool weighting"
                ),
                ParamEntry(
                    id = "enemy.hpMul",
                    unitKind = UnitKind.ENEMY,
                    unitId = "*",
                    param = "hpMul",
                    baseline = 1.0,
                    min = 1.0,
                    max = 1.5,
                    strengthDirection = StrengthDirection.HIGHER_IS_STRONGER,
                    applyScope = ApplyScope.SINGLE_UNIT,
                    sourceRef = "UnitStats.kt UnitStats.applyEnemyDirectorScaling foe hpMax scaling (all enemy kinds)"
                ),
                ParamEntry(
                    id = "enemy.atkMul",
                    unitKind = UnitKind.ENEMY,
                    unitId = "*",
                    param = "atkMul",
                    baseline = 1.0,
                    min = 1.0,
                    max = 1.5,
                    strengthDirection = StrengthDirection.HIGHER_IS_STRONGER,
                    applyScope = ApplyScope.SINGLE_UNIT,
                    sourceRef = "UnitStats.kt UnitStats.applyEnemyDirectorScaling foe atk scaling (all enemy kinds)"
                ),
                ParamEntry(
                    id = "enemy.defMul",
                    unitKind = UnitKind.ENEMY,
                    unitId = "*",
                    param = "defMul",
                    baseline = 1.0,
                    min = 1.0,
                    max = 1.5,
                    strengthDirection = StrengthDirection.HIGHER_IS_STRONGER,
                    applyScope = ApplyScope.SINGLE_UNIT,
                    sourceRef = "UnitStats.kt UnitStats.applyEnemyDirectorScaling foe df scaling (all enemy kinds)"
                ),
                ParamEntry(
                    id = "enemy.ultPowerMul",
                    unitKind = UnitKind.ENEMY,
                    unitId = "*",
                    param = "ultPowerMul",
                    baseline = 1.0,
                    min = 1.0,
                    max = 1.3,
                    strengthDirection = StrengthDirection.HIGHER_IS_STRONGER,
                    applyScope = ApplyScope.SINGLE_UNIT,
                    sourceRef = "battle/BattleEngine.kt reply ult damage branch"
                ),
                ParamEntry(
                    id = "enemy.healMul",
                    unitKind = UnitKind.ENEMY,
                    unitId = "*",
                    param = "healMul",
                    baseline = 1.0,
                    min = 1.0,
                    max = 2.0,
                    strengthDirection = StrengthDirection.HIGHER_IS_STRONGER,
                    applyScope = ApplyScope.SINGLE_UNIT,
                    sourceRef = "battle/BattleEngine.kt reply heal / drain / regen recovery"
                ),
                ParamEntry(
                    id = "story.encounterIntensity",
                    unitKind = UnitKind.STORY,
                    unitId = "story.encounters",
                    param = "encounterIntensity",
                    baseline = 1.0,
                    min = 1.0,
                    max = 2.0,
                    strengthDirection = StrengthDirection.HIGHER_IS_STRONGER,
                    applyScope = ApplyScope.STORY_MODULE,
                    sourceRef = "Story.kt story encounter pacing (director stage1, not yet wired)"
                )
            )
        )
    }
}

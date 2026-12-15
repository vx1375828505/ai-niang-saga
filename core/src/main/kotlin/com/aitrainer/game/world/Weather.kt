package com.aitrainer.game.world

import com.badlogic.gdx.utils.JsonReader
import com.badlogic.gdx.utils.JsonValue
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * 天气与昼夜系统（T38，2026-12-15，系统侧，数据驱动）。
 *
 * 设计要点：
 * - 纯 Kotlin + JsonReader，不依赖 libGDX 图形/音频/UI，方便单元测试和前端 T39 直接读取。
 * - 配置来自 content/weather.json，缺文件或解析失败时自动退回内置默认值（WeatherConfig.DEFAULT）。
 * - 室内场景（inInterior == true，例如 Boss 大厦内部）自动屏蔽室外降水/风/闪电粒子，
 *   且默认不影响室内 Boss 战数值（affectIndoorBattles = false），避免干扰 Boss 平衡。
 * - 室外战斗修正严格限制在轻度范围（伤害 0.90x~1.12x，命中 -6%~+6%），不改变 BattleEngine 随机数消耗顺序。
 */
enum class WeatherKind(val id: String) {
    CLEAR("clear"),
    RAIN("rain"),
    STORM("storm"),
    WIND("wind");

    companion object {
        fun fromId(raw: String?): WeatherKind? =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) }
    }
}

enum class DayPhase(val id: String) {
    DAY("day"),
    NIGHT("night");

    fun opposite(): DayPhase = if (this == DAY) NIGHT else DAY

    companion object {
        fun fromId(raw: String?): DayPhase? =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) }
    }
}

/** RGBA 叠色参数（0f..1f），供前端 T39 直接传给 ShapeRenderer / SpriteBatch。 */
data class RgbaTint(val r: Float, val g: Float, val b: Float, val a: Float) {
    companion object {
        val NONE = RgbaTint(1f, 1f, 1f, 0f)
    }
}

data class WeatherRuleSpec(
    val stepsPerWeatherRoll: Int = 40,
    val secondsPerWeatherRoll: Float = 90f,
    val stepsPerPhaseRoll: Int = 60,
    val secondsPerPhaseRoll: Float = 180f,
    val mapChangeWeatherRollChance: Float = 0.35f,
    val mapChangePhaseRollChance: Float = 0.25f,
    val phaseFlipChance: Float = 0.50f,
    val maxSamePhaseRolls: Int = 3,
    val damageMulMin: Float = 0.90f,
    val damageMulMax: Float = 1.12f,
    val accuracyDeltaMin: Float = -0.06f,
    val accuracyDeltaMax: Float = 0.06f
)

data class WeatherProfile(
    val kind: WeatherKind,
    val i18nKey: String,
    val rainDensity: Float,
    val windStrength: Float,
    val lightningMinSec: Float,
    val lightningMaxSec: Float,
    val brightnessMul: Float,
    val tint: RgbaTint,
    val accuracyDelta: Float,
    val typeDamageMul: Map<String, Float>
)

data class DayPhaseProfile(
    val phase: DayPhase,
    val i18nKey: String,
    val brightness: Float,
    val tint: RgbaTint,
    val accuracyDelta: Float,
    val typeDamageMul: Map<String, Float>
)

/**
 * 前端 T39 渲染接口快照：直接读这里的粒子密度、风力、闪电周期、亮度和叠色即可。
 * 走进大厦内部（inInterior == true）时，indoorSheltered = true 且所有室外粒子归零。
 */
data class WeatherVisuals(
    val weather: WeatherKind,
    val phase: DayPhase,
    val weatherI18nKey: String,
    val phaseI18nKey: String,
    val indoorSheltered: Boolean,
    val brightness: Float,
    val ambientTint: RgbaTint,
    val rainDensity: Float,
    val windStrength: Float,
    val lightningMinSec: Float,
    val lightningMaxSec: Float
)

/**
 * 战斗轻度修正快照：供 BattleEngine / 战斗结算层在算伤害和命中率时调用，不消耗战斗 RNG。
 */
data class WeatherCombatMod(
    val weather: WeatherKind,
    val phase: DayPhase,
    val active: Boolean,
    val damageMul: Float = 1f,
    val accuracyDelta: Float = 0f,
    val weatherI18nKey: String = "weather.clear",
    val phaseI18nKey: String = "time.day"
) {
    val isNeutral: Boolean
        get() = !active || (damageMul == 1f && accuracyDelta == 0f)

    /** 应用轻度伤害倍率，保证原本 >0 的伤害至少为 1。 */
    fun applyDamage(baseDamage: Int): Int {
        if (baseDamage <= 0 || !active || damageMul == 1f) return baseDamage
        return max(1, (baseDamage * damageMul).roundToInt())
    }

    /** 应用轻度命中偏移，钳制在 [0.05f, 1.0f]。 */
    fun applyHitRate(baseHitRate: Float): Float {
        if (!active || accuracyDelta == 0f) return baseHitRate
        return (baseHitRate + accuracyDelta).coerceIn(0.05f, 1f)
    }

    companion object {
        val NEUTRAL = WeatherCombatMod(WeatherKind.CLEAR, DayPhase.DAY, active = false)
    }
}

/**
 * 持久化天气与昼夜状态。
 * 独立序列化为单行文本（不修改 WorldState / SaveFile 旧字段，完全兼容 v1.5.0 老存档）。
 */
data class WeatherState(
    val weather: WeatherKind = WeatherKind.CLEAR,
    val phase: DayPhase = DayPhase.DAY,
    val stepsSinceWeather: Int = 0,
    val stepsSincePhase: Int = 0,
    val secSinceWeather: Float = 0f,
    val secSincePhase: Float = 0f,
    val samePhaseRolls: Int = 0
) {
    fun encode(): String = buildString {
        append("v").append(VERSION)
        append("|w=").append(weather.id)
        append("|p=").append(phase.id)
        append("|sw=").append(stepsSinceWeather.coerceAtLeast(0))
        append("|sp=").append(stepsSincePhase.coerceAtLeast(0))
        append("|sr=").append(samePhaseRolls.coerceAtLeast(0))
    }

    companion object {
        const val VERSION = 1

        /** 容错解析：空串、旧存档缺字段、坏值全部回退到安全默认值，绝不抛异常。 */
        fun decode(raw: String?): WeatherState {
            if (raw.isNullOrBlank()) return WeatherState()
            val kv = mutableMapOf<String, String>()
            for (part in raw.split('|')) {
                val eq = part.indexOf('=')
                if (eq > 0) kv[part.substring(0, eq).trim()] = part.substring(eq + 1).trim()
            }
            val weather = WeatherKind.fromId(kv["w"]) ?: WeatherKind.CLEAR
            val phase = DayPhase.fromId(kv["p"]) ?: DayPhase.DAY
            val sw = kv["sw"]?.toIntOrNull()?.coerceIn(0, 10000) ?: 0
            val sp = kv["sp"]?.toIntOrNull()?.coerceIn(0, 10000) ?: 0
            val sr = kv["sr"]?.toIntOrNull()?.coerceIn(0, 100) ?: 0
            return WeatherState(
                weather = weather,
                phase = phase,
                stepsSinceWeather = sw,
                stepsSincePhase = sp,
                samePhaseRolls = sr
            )
        }
    }
}

data class WeatherConfig(
    val affectIndoorBattles: Boolean = false,
    val rules: WeatherRuleSpec = WeatherRuleSpec(),
    val baseWeights: Map<WeatherKind, Int> = DEFAULT_BASE_WEIGHTS,
    val branchWeights: Map<String, Map<WeatherKind, Int>> = DEFAULT_BRANCH_WEIGHTS,
    val weathers: Map<WeatherKind, WeatherProfile> = DEFAULT_WEATHERS,
    val phases: Map<DayPhase, DayPhaseProfile> = DEFAULT_PHASES
) {
    fun weightsForBranch(branch: String?): Map<WeatherKind, Int> =
        if (branch.isNullOrBlank()) baseWeights else (branchWeights[branch] ?: baseWeights)

    fun weatherProfile(kind: WeatherKind): WeatherProfile =
        weathers[kind] ?: DEFAULT_WEATHERS.getValue(kind)

    fun phaseProfile(phase: DayPhase): DayPhaseProfile =
        phases[phase] ?: DEFAULT_PHASES.getValue(phase)

    companion object {
        private val DEFAULT_BASE_WEIGHTS = mapOf(
            WeatherKind.CLEAR to 45,
            WeatherKind.RAIN to 22,
            WeatherKind.STORM to 13,
            WeatherKind.WIND to 20
        )

        private val DEFAULT_BRANCH_WEIGHTS: Map<String, Map<WeatherKind, Int>> = mapOf(
            "hub" to mapOf(WeatherKind.CLEAR to 55, WeatherKind.RAIN to 18, WeatherKind.STORM to 7, WeatherKind.WIND to 20),
            "opensource" to mapOf(WeatherKind.CLEAR to 30, WeatherKind.RAIN to 32, WeatherKind.STORM to 20, WeatherKind.WIND to 18),
            "compute" to mapOf(WeatherKind.CLEAR to 32, WeatherKind.RAIN to 16, WeatherKind.STORM to 24, WeatherKind.WIND to 28)
        )

        private val DEFAULT_WEATHERS: Map<WeatherKind, WeatherProfile> = mapOf(
            WeatherKind.CLEAR to WeatherProfile(
                WeatherKind.CLEAR, "weather.clear", 0f, 0f, 0f, 0f, 1.0f,
                RgbaTint(1f, 1f, 1f, 0f), 0f, emptyMap()
            ),
            WeatherKind.RAIN to WeatherProfile(
                WeatherKind.RAIN, "weather.rain", 0.65f, 0.25f, 0f, 0f, 0.88f,
                RgbaTint(0.55f, 0.68f, 0.86f, 0.14f), 0f,
                mapOf("长文" to 1.06f, "搜索" to 1.06f, "流量" to 0.96f)
            ),
            WeatherKind.STORM to WeatherProfile(
                WeatherKind.STORM, "weather.storm", 1.0f, 0.55f, 4.5f, 9.0f, 0.78f,
                RgbaTint(0.38f, 0.46f, 0.68f, 0.22f), -0.04f,
                mapOf("代码" to 1.08f, "多模态" to 1.08f)
            ),
            WeatherKind.WIND to WeatherProfile(
                WeatherKind.WIND, "weather.wind", 0f, 1.0f, 0f, 0f, 0.95f,
                RgbaTint(0.82f, 0.88f, 0.94f, 0.08f), -0.03f,
                mapOf("流量" to 1.06f, "搜索" to 1.06f)
            )
        )

        private val DEFAULT_PHASES: Map<DayPhase, DayPhaseProfile> = mapOf(
            DayPhase.DAY to DayPhaseProfile(
                DayPhase.DAY, "time.day", 1.0f, RgbaTint(1f, 0.98f, 0.94f, 0f), 0f, emptyMap()
            ),
            DayPhase.NIGHT to DayPhaseProfile(
                DayPhase.NIGHT, "time.night", 0.68f, RgbaTint(0.10f, 0.16f, 0.34f, 0.34f), 0f,
                mapOf("代码" to 1.04f, "长文" to 1.04f)
            )
        )

        val DEFAULT = WeatherConfig()

        /** 从 content/weather.json 原文解析；任何字段缺失都由默认值补齐。 */
        fun parse(jsonText: String): WeatherConfig {
            val root = JsonReader().parse(jsonText) ?: return DEFAULT
            val affectIndoor = root.getBoolean("affectIndoorBattles", DEFAULT.affectIndoorBattles)

            val rulesNode = root.get("rules")
            val rules = if (rulesNode == null) DEFAULT.rules else WeatherRuleSpec(
                stepsPerWeatherRoll = rulesNode.getInt("stepsPerWeatherRoll", DEFAULT.rules.stepsPerWeatherRoll).coerceAtLeast(1),
                secondsPerWeatherRoll = rulesNode.getFloat("secondsPerWeatherRoll", DEFAULT.rules.secondsPerWeatherRoll).coerceAtLeast(1f),
                stepsPerPhaseRoll = rulesNode.getInt("stepsPerPhaseRoll", DEFAULT.rules.stepsPerPhaseRoll).coerceAtLeast(1),
                secondsPerPhaseRoll = rulesNode.getFloat("secondsPerPhaseRoll", DEFAULT.rules.secondsPerPhaseRoll).coerceAtLeast(1f),
                mapChangeWeatherRollChance = rulesNode.getFloat("mapChangeWeatherRollChance", DEFAULT.rules.mapChangeWeatherRollChance).coerceIn(0f, 1f),
                mapChangePhaseRollChance = rulesNode.getFloat("mapChangePhaseRollChance", DEFAULT.rules.mapChangePhaseRollChance).coerceIn(0f, 1f),
                phaseFlipChance = rulesNode.getFloat("phaseFlipChance", DEFAULT.rules.phaseFlipChance).coerceIn(0f, 1f),
                maxSamePhaseRolls = rulesNode.getInt("maxSamePhaseRolls", DEFAULT.rules.maxSamePhaseRolls).coerceAtLeast(1),
                damageMulMin = rulesNode.getFloat("damageMulMin", DEFAULT.rules.damageMulMin).coerceIn(0.5f, 1f),
                damageMulMax = rulesNode.getFloat("damageMulMax", DEFAULT.rules.damageMulMax).coerceIn(1f, 1.5f),
                accuracyDeltaMin = rulesNode.getFloat("accuracyDeltaMin", DEFAULT.rules.accuracyDeltaMin).coerceIn(-0.25f, 0f),
                accuracyDeltaMax = rulesNode.getFloat("accuracyDeltaMax", DEFAULT.rules.accuracyDeltaMax).coerceIn(0f, 0.25f)
            )

            val baseWeights = parseWeights(root.get("baseWeights")) ?: DEFAULT_BASE_WEIGHTS
            val branchWeights = mutableMapOf<String, Map<WeatherKind, Int>>()
            val branchesNode = root.get("branchWeights")
            if (branchesNode != null) {
                var child = branchesNode.child
                while (child != null) {
                    val parsed = parseWeights(child)
                    if (parsed != null && !child.name.isNullOrBlank()) {
                        branchWeights[child.name] = parsed
                    }
                    child = child.next
                }
            }

            val weathers = DEFAULT_WEATHERS.toMutableMap()
            val weathersNode = root.get("weathers")
            if (weathersNode != null) {
                for (kind in WeatherKind.entries) {
                    val node = weathersNode.get(kind.id) ?: continue
                    val fb = DEFAULT_WEATHERS.getValue(kind)
                    weathers[kind] = WeatherProfile(
                        kind = kind,
                        i18nKey = node.getString("i18nKey", fb.i18nKey),
                        rainDensity = node.getFloat("rainDensity", fb.rainDensity).coerceIn(0f, 1f),
                        windStrength = node.getFloat("windStrength", fb.windStrength).coerceIn(0f, 1f),
                        lightningMinSec = node.getFloat("lightningMinSec", fb.lightningMinSec).coerceAtLeast(0f),
                        lightningMaxSec = node.getFloat("lightningMaxSec", fb.lightningMaxSec).coerceAtLeast(0f),
                        brightnessMul = node.getFloat("brightnessMul", fb.brightnessMul).coerceIn(0.3f, 1.2f),
                        tint = parseTint(node.get("tint"), fb.tint),
                        accuracyDelta = node.getFloat("accuracyDelta", fb.accuracyDelta).coerceIn(-0.15f, 0.15f),
                        typeDamageMul = parseFloatMap(node.get("typeDamageMul"), fb.typeDamageMul)
                    )
                }
            }

            val phases = DEFAULT_PHASES.toMutableMap()
            val phasesNode = root.get("phases")
            if (phasesNode != null) {
                for (phase in DayPhase.entries) {
                    val node = phasesNode.get(phase.id) ?: continue
                    val fb = DEFAULT_PHASES.getValue(phase)
                    phases[phase] = DayPhaseProfile(
                        phase = phase,
                        i18nKey = node.getString("i18nKey", fb.i18nKey),
                        brightness = node.getFloat("brightness", fb.brightness).coerceIn(0.3f, 1.2f),
                        tint = parseTint(node.get("tint"), fb.tint),
                        accuracyDelta = node.getFloat("accuracyDelta", fb.accuracyDelta).coerceIn(-0.15f, 0.15f),
                        typeDamageMul = parseFloatMap(node.get("typeDamageMul"), fb.typeDamageMul)
                    )
                }
            }

            return WeatherConfig(
                affectIndoorBattles = affectIndoor,
                rules = rules,
                baseWeights = baseWeights,
                branchWeights = if (branchWeights.isEmpty()) DEFAULT_BRANCH_WEIGHTS else branchWeights,
                weathers = weathers,
                phases = phases
            )
        }

        private fun parseWeights(node: JsonValue?): Map<WeatherKind, Int>? {
            if (node == null) return null
            val out = mutableMapOf<WeatherKind, Int>()
            for (kind in WeatherKind.entries) {
                val w = node.getInt(kind.id, 0).coerceAtLeast(0)
                if (w > 0) out[kind] = w
            }
            return if (out.values.sum() > 0) out else null
        }

        private fun parseTint(node: JsonValue?, fallback: RgbaTint): RgbaTint {
            if (node == null || !node.isArray || node.size < 4) return fallback
            return RgbaTint(
                node.getFloat(0).coerceIn(0f, 1f),
                node.getFloat(1).coerceIn(0f, 1f),
                node.getFloat(2).coerceIn(0f, 1f),
                node.getFloat(3).coerceIn(0f, 1f)
            )
        }

        private fun parseFloatMap(node: JsonValue?, fallback: Map<String, Float>): Map<String, Float> {
            if (node == null) return fallback
            val out = mutableMapOf<String, Float>()
            var child = node.child
            while (child != null) {
                if (!child.name.isNullOrBlank()) {
                    out[child.name] = child.asFloat()
                }
                child = child.next
            }
            return out
        }
    }
}

/**
 * 天气与昼夜规则引擎（无状态纯函数式，所有状态保存在 [WeatherState]）。
 */
class WeatherSystem(val config: WeatherConfig = WeatherConfig.DEFAULT) {

    /** 玩家在地图上走动 [steps] 步（室内不计步触发室外天气刷新）。 */
    fun onSteps(
        state: WeatherState,
        steps: Int,
        mapId: String,
        inInterior: Boolean,
        random: Random = Random.Default
    ): WeatherState {
        if (steps <= 0 || inInterior) return state
        var next = state.copy(
            stepsSinceWeather = state.stepsSinceWeather + steps,
            stepsSincePhase = state.stepsSincePhase + steps
        )
        if (next.stepsSinceWeather >= config.rules.stepsPerWeatherRoll) {
            next = next.copy(
                weather = rollWeather(mapId, random),
                stepsSinceWeather = 0,
                secSinceWeather = 0f
            )
        }
        if (next.stepsSincePhase >= config.rules.stepsPerPhaseRoll) {
            next = rollPhase(next, random).copy(stepsSincePhase = 0, secSincePhase = 0f)
        }
        return next
    }

    /** 实时帧时间推进（秒），即使玩家原地停留也能自然切换天气与昼夜。 */
    fun onTick(
        state: WeatherState,
        deltaSec: Float,
        mapId: String,
        inInterior: Boolean,
        random: Random = Random.Default
    ): WeatherState {
        if (deltaSec <= 0f || inInterior) return state
        var next = state.copy(
            secSinceWeather = state.secSinceWeather + deltaSec,
            secSincePhase = state.secSincePhase + deltaSec
        )
        if (next.secSinceWeather >= config.rules.secondsPerWeatherRoll) {
            next = next.copy(
                weather = rollWeather(mapId, random),
                stepsSinceWeather = 0,
                secSinceWeather = 0f
            )
        }
        if (next.secSincePhase >= config.rules.secondsPerPhaseRoll) {
            next = rollPhase(next, random).copy(stepsSincePhase = 0, secSincePhase = 0f)
        }
        return next
    }

    /** 通过传送阵切换到新地图时，按概率刷新天气与昼夜。 */
    fun onMapChange(
        state: WeatherState,
        toMapId: String,
        random: Random = Random.Default
    ): WeatherState {
        var next = state
        if (random.nextFloat() < config.rules.mapChangeWeatherRollChance) {
            next = next.copy(
                weather = rollWeather(toMapId, random),
                stepsSinceWeather = 0,
                secSinceWeather = 0f
            )
        }
        if (random.nextFloat() < config.rules.mapChangePhaseRollChance) {
            next = rollPhase(next, random).copy(stepsSincePhase = 0, secSincePhase = 0f)
        }
        return next
    }

    /** 按地图所属分支权重抽取天气。 */
    fun rollWeather(mapId: String, random: Random = Random.Default): WeatherKind {
        val branch = WorldTree.node(mapId)?.branch
        val weights = config.weightsForBranch(branch)
        val total = weights.values.sum()
        if (total <= 0) return WeatherKind.CLEAR
        var pick = random.nextInt(total)
        for (kind in WeatherKind.entries) {
            val w = weights[kind] ?: 0
            if (w <= 0) continue
            if (pick < w) return kind
            pick -= w
        }
        return WeatherKind.CLEAR
    }

    /** 随机昼夜切换；连续达到 maxSamePhaseRolls 次未切换时强制翻转，避免长时间卡死在同一时段。 */
    fun rollPhase(state: WeatherState, random: Random = Random.Default): WeatherState {
        val mustFlip = state.samePhaseRolls + 1 >= config.rules.maxSamePhaseRolls
        val flip = mustFlip || random.nextFloat() < config.rules.phaseFlipChance
        return if (flip) {
            state.copy(phase = state.phase.opposite(), samePhaseRolls = 0)
        } else {
            state.copy(samePhaseRolls = state.samePhaseRolls + 1)
        }
    }

    /** 供前端 T39 渲染读取当前视觉参数（粒子密度、风速、闪电周期、昼夜亮度与叠色）。 */
    fun visuals(state: WeatherState, inInterior: Boolean): WeatherVisuals {
        val wp = config.weatherProfile(state.weather)
        val pp = config.phaseProfile(state.phase)
        if (inInterior) {
            return WeatherVisuals(
                weather = state.weather,
                phase = state.phase,
                weatherI18nKey = wp.i18nKey,
                phaseI18nKey = pp.i18nKey,
                indoorSheltered = true,
                brightness = 1f,
                ambientTint = RgbaTint.NONE,
                rainDensity = 0f,
                windStrength = 0f,
                lightningMinSec = 0f,
                lightningMaxSec = 0f
            )
        }
        val brightness = (pp.brightness * wp.brightnessMul).coerceIn(0.45f, 1.0f)
        val tint = blendTint(pp.tint, wp.tint)
        return WeatherVisuals(
            weather = state.weather,
            phase = state.phase,
            weatherI18nKey = wp.i18nKey,
            phaseI18nKey = pp.i18nKey,
            indoorSheltered = false,
            brightness = brightness,
            ambientTint = tint,
            rainDensity = wp.rainDensity,
            windStrength = wp.windStrength,
            lightningMinSec = wp.lightningMinSec,
            lightningMaxSec = wp.lightningMaxSec
        )
    }

    /**
     * 计算当前天气+昼夜对一次攻击的轻度战斗修正。
     * @param attackerType 出招角色属性（如「代码」「长文」「搜索」「流量」「多模态」），未知属性默认 1.0x。
     * @param inInterior 是否在 Boss 大厦等室内开战；默认室内不受室外天气影响。
     */
    fun combatMod(
        state: WeatherState,
        inInterior: Boolean,
        attackerType: String
    ): WeatherCombatMod {
        val wp = config.weatherProfile(state.weather)
        val pp = config.phaseProfile(state.phase)
        if (inInterior && !config.affectIndoorBattles) {
            return WeatherCombatMod(
                weather = state.weather,
                phase = state.phase,
                active = false,
                damageMul = 1f,
                accuracyDelta = 0f,
                weatherI18nKey = wp.i18nKey,
                phaseI18nKey = pp.i18nKey
            )
        }
        val wMul = wp.typeDamageMul[attackerType] ?: 1f
        val pMul = pp.typeDamageMul[attackerType] ?: 1f
        val dmgMul = (wMul * pMul).coerceIn(config.rules.damageMulMin, config.rules.damageMulMax)
        val accDelta = (wp.accuracyDelta + pp.accuracyDelta)
            .coerceIn(config.rules.accuracyDeltaMin, config.rules.accuracyDeltaMax)
        return WeatherCombatMod(
            weather = state.weather,
            phase = state.phase,
            active = true,
            damageMul = dmgMul,
            accuracyDelta = accDelta,
            weatherI18nKey = wp.i18nKey,
            phaseI18nKey = pp.i18nKey
        )
    }

    private fun blendTint(base: RgbaTint, overlay: RgbaTint): RgbaTint {
        if (overlay.a <= 0f) return base
        if (base.a <= 0f) return overlay
        val outA = (base.a + overlay.a * (1f - base.a)).coerceIn(0f, 0.55f)
        if (outA <= 0f) return RgbaTint.NONE
        val r = (overlay.r * overlay.a + base.r * base.a * (1f - overlay.a)) / outA
        val g = (overlay.g * overlay.a + base.g * base.a * (1f - overlay.a)) / outA
        val b = (overlay.b * overlay.a + base.b * base.a * (1f - overlay.a)) / outA
        return RgbaTint(r.coerceIn(0f, 1f), g.coerceIn(0f, 1f), b.coerceIn(0f, 1f), outA)
    }
}

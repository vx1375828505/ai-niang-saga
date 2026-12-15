package com.aitrainer.game.world

import java.io.File
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

/** 天气与昼夜系统（T38）单元测试：配置加载、分支权重、步数/时间触发、室内屏蔽、轻度战斗修正与存档容错。 */
class WeatherTest {
    private fun loadConfig(): WeatherConfig {
        val f = listOf(File("../content/weather.json"), File("content/weather.json"))
            .firstOrNull { it.isFile }
            ?: error("找不到 content/weather.json")
        return WeatherConfig.parse(f.readText())
    }

    @Test fun weatherJsonLoadsCleanlyAndCoversAllWorldBranches() {
        val cfg = loadConfig()
        assertFalse("默认不影响室内 Boss 战", cfg.affectIndoorBattles)
        assertEquals(WeatherKind.entries.toSet(), cfg.weathers.keys)
        assertEquals(DayPhase.entries.toSet(), cfg.phases.keys)

        val allBranches = WorldTree.WORLD.map { it.branch }.toSet()
        for (branch in allBranches) {
            val weights = cfg.branchWeights[branch]
            assertNotNull("branchWeights 缺少分支: $branch", weights)
            assertTrue("分支 $branch 权重之和必须 > 0", weights!!.values.sum() > 0)
        }

        // 轻度修正上下限约束
        assertTrue(cfg.rules.damageMulMin >= 0.85f && cfg.rules.damageMulMin <= 1.0f)
        assertTrue(cfg.rules.damageMulMax >= 1.0f && cfg.rules.damageMulMax <= 1.15f)
        assertTrue(cfg.rules.accuracyDeltaMin >= -0.10f && cfg.rules.accuracyDeltaMin <= 0f)
        assertTrue(cfg.rules.accuracyDeltaMax >= 0f && cfg.rules.accuracyDeltaMax <= 0.10f)
    }

    @Test fun rollWeatherRespectsBranchWeightsAndIsDeterministic() {
        val sys = WeatherSystem(loadConfig())
        val openSourceMap = WorldTree.WORLD.first { it.branch == "opensource" }.id

        val seq1 = List(20) { sys.rollWeather(WorldTree.PLAZA, Random(100 + it)) }
        val seq2 = List(20) { sys.rollWeather(WorldTree.PLAZA, Random(100 + it)) }
        assertEquals("同种子抽取必须可复现", seq1, seq2)

        val rngHub = Random(20261215)
        val rngOs = Random(20261215)
        var hubClear = 0
        var osClear = 0
        var hubWet = 0
        var osWet = 0
        repeat(2000) {
            when (sys.rollWeather(WorldTree.PLAZA, rngHub)) {
                WeatherKind.CLEAR -> hubClear++
                WeatherKind.RAIN, WeatherKind.STORM -> hubWet++
                WeatherKind.WIND -> Unit
            }
            when (sys.rollWeather(openSourceMap, rngOs)) {
                WeatherKind.CLEAR -> osClear++
                WeatherKind.RAIN, WeatherKind.STORM -> osWet++
                WeatherKind.WIND -> Unit
            }
        }
        assertTrue("中央广场(hub)晴天应多于开源分支(opensource): $hubClear vs $osClear", hubClear > osClear)
        assertTrue("开源分支(opensource)雨/雷雨应多于中央广场(hub): $osWet vs $hubWet", osWet > hubWet)
    }

    @Test fun stepsAndTicksTriggerTransitionsOutdoorsButNotIndoors() {
        val cfg = loadConfig()
        val sys = WeatherSystem(cfg)
        val initial = WeatherState(WeatherKind.CLEAR, DayPhase.DAY)

        // 室内不推进步数和时间
        assertEquals(initial, sys.onSteps(initial, 100, WorldTree.PLAZA, inInterior = true, random = Random(1)))
        assertEquals(initial, sys.onTick(initial, 300f, WorldTree.PLAZA, inInterior = true, random = Random(1)))

        // 室外未达阈值只累计
        val midSteps = sys.onSteps(initial, 10, WorldTree.PLAZA, inInterior = false, random = Random(1))
        assertEquals(10, midSteps.stepsSinceWeather)
        assertEquals(10, midSteps.stepsSincePhase)

        // 达到天气阈值触发天气刷新并清零天气计数
        val afterWeatherSteps = sys.onSteps(
            midSteps,
            cfg.rules.stepsPerWeatherRoll - 10,
            WorldTree.PLAZA,
            inInterior = false,
            random = Random(7)
        )
        assertEquals(0, afterWeatherSteps.stepsSinceWeather)
        assertEquals(0f, afterWeatherSteps.secSinceWeather, 0.0001f)
        assertEquals(cfg.rules.stepsPerWeatherRoll, afterWeatherSteps.stepsSincePhase)

        // 达到时间阈值同时刷新天气与昼夜
        val afterTick = sys.onTick(
            initial,
            cfg.rules.secondsPerPhaseRoll,
            WorldTree.PLAZA,
            inInterior = false,
            random = Random(9)
        )
        assertEquals(0f, afterTick.secSinceWeather, 0.0001f)
        assertEquals(0f, afterTick.secSincePhase, 0.0001f)
    }

    @Test fun phaseAntiStallGuaranteesFlipWithinMaxSamePhaseRolls() {
        val base = loadConfig()
        val strict = base.copy(rules = base.rules.copy(phaseFlipChance = 0f, maxSamePhaseRolls = 3))
        val sys = WeatherSystem(strict)

        var st = WeatherState(phase = DayPhase.DAY)
        st = sys.rollPhase(st, Random(1))
        assertEquals(DayPhase.DAY, st.phase)
        assertEquals(1, st.samePhaseRolls)

        st = sys.rollPhase(st, Random(2))
        assertEquals(DayPhase.DAY, st.phase)
        assertEquals(2, st.samePhaseRolls)

        st = sys.rollPhase(st, Random(3))
        assertEquals("连续第 3 次必须强制切换昼夜", DayPhase.NIGHT, st.phase)
        assertEquals(0, st.samePhaseRolls)
    }

    @Test fun onMapChangeRespectsConfiguredProbabilities() {
        val base = loadConfig()
        val neverSys = WeatherSystem(
            base.copy(rules = base.rules.copy(mapChangeWeatherRollChance = 0f, mapChangePhaseRollChance = 0f))
        )
        val st = WeatherState(WeatherKind.RAIN, DayPhase.NIGHT, stepsSinceWeather = 15, stepsSincePhase = 25)
        assertEquals(st, neverSys.onMapChange(st, WorldTree.PLAZA, Random(1)))

        val alwaysSys = WeatherSystem(
            base.copy(
                rules = base.rules.copy(
                    mapChangeWeatherRollChance = 1f,
                    mapChangePhaseRollChance = 1f,
                    phaseFlipChance = 1f
                )
            )
        )
        val changed = alwaysSys.onMapChange(st, WorldTree.PLAZA, Random(1))
        assertEquals(0, changed.stepsSinceWeather)
        assertEquals(0, changed.stepsSincePhase)
        assertEquals(DayPhase.DAY, changed.phase)
    }

    @Test fun visualsSheltersIndoorScenesAndBlendsOutdoorLighting() {
        val sys = WeatherSystem(loadConfig())
        val stormyNight = WeatherState(WeatherKind.STORM, DayPhase.NIGHT)

        val outdoor = sys.visuals(stormyNight, inInterior = false)
        assertFalse(outdoor.indoorSheltered)
        assertEquals(1.0f, outdoor.rainDensity, 0.0001f)
        assertTrue(outdoor.windStrength > 0f)
        assertTrue(outdoor.lightningMinSec > 0f)
        assertTrue(outdoor.lightningMaxSec >= outdoor.lightningMinSec)
        assertTrue("雷雨夜亮度应明显变暗", outdoor.brightness < 0.7f)
        assertTrue("雷雨夜应有环境叠色", outdoor.ambientTint.a > 0f)
        assertEquals("weather.storm", outdoor.weatherI18nKey)
        assertEquals("time.night", outdoor.phaseI18nKey)

        val indoor = sys.visuals(stormyNight, inInterior = true)
        assertTrue(indoor.indoorSheltered)
        assertEquals(0f, indoor.rainDensity, 0.0001f)
        assertEquals(0f, indoor.windStrength, 0.0001f)
        assertEquals(0f, indoor.lightningMinSec, 0.0001f)
        assertEquals(0f, indoor.lightningMaxSec, 0.0001f)
        assertEquals(1f, indoor.brightness, 0.0001f)
        assertEquals(RgbaTint.NONE, indoor.ambientTint)
        assertEquals(WeatherKind.STORM, indoor.weather)
        assertEquals(DayPhase.NIGHT, indoor.phase)
    }

    @Test fun combatModIsNeutralIndoorsAndMildOutdoors() {
        val cfg = loadConfig()
        val sys = WeatherSystem(cfg)
        val types = listOf("代码", "长文", "搜索", "流量", "多模态", "未知属性")

        // 室内 Boss 战完全中性
        val indoorMod = sys.combatMod(WeatherState(WeatherKind.STORM, DayPhase.NIGHT), inInterior = true, attackerType = "代码")
        assertFalse(indoorMod.active)
        assertTrue(indoorMod.isNeutral)
        assertEquals(1f, indoorMod.damageMul, 0.0001f)
        assertEquals(0f, indoorMod.accuracyDelta, 0.0001f)
        assertEquals(100, indoorMod.applyDamage(100))
        assertEquals(0.95f, indoorMod.applyHitRate(0.95f), 0.0001f)

        // 全组合室外修正严格落在轻度边界内
        for (w in WeatherKind.entries) {
            for (p in DayPhase.entries) {
                for (t in types) {
                    val mod = sys.combatMod(WeatherState(w, p), inInterior = false, attackerType = t)
                    assertTrue(mod.active)
                    assertTrue("$w/$p/$t damageMul=${mod.damageMul}", mod.damageMul in cfg.rules.damageMulMin..cfg.rules.damageMulMax)
                    assertTrue("$w/$p/$t accuracyDelta=${mod.accuracyDelta}", mod.accuracyDelta in cfg.rules.accuracyDeltaMin..cfg.rules.accuracyDeltaMax)
                }
            }
        }

        // 具体轻度特性验证
        val stormNightCode = sys.combatMod(WeatherState(WeatherKind.STORM, DayPhase.NIGHT), inInterior = false, attackerType = "代码")
        assertEquals(1.12f, stormNightCode.damageMul, 0.0001f)
        assertEquals(-0.04f, stormNightCode.accuracyDelta, 0.0001f)
        assertEquals(112, stormNightCode.applyDamage(100))
        assertEquals(1, stormNightCode.applyDamage(1))
        assertEquals(0, stormNightCode.applyDamage(0))
        assertEquals(0.05f, stormNightCode.applyHitRate(0.02f), 0.0001f)

        val rainDayLong = sys.combatMod(WeatherState(WeatherKind.RAIN, DayPhase.DAY), inInterior = false, attackerType = "长文")
        assertEquals(1.06f, rainDayLong.damageMul, 0.0001f)

        val rainDayTraffic = sys.combatMod(WeatherState(WeatherKind.RAIN, DayPhase.DAY), inInterior = false, attackerType = "流量")
        assertEquals(0.96f, rainDayTraffic.damageMul, 0.0001f)

        val clearDay = sys.combatMod(WeatherState(WeatherKind.CLEAR, DayPhase.DAY), inInterior = false, attackerType = "代码")
        assertTrue(clearDay.isNeutral)
    }

    @Test fun weatherStateEncodeDecodeRoundTripAndFaultTolerance() {
        val original = WeatherState(
            weather = WeatherKind.STORM,
            phase = DayPhase.NIGHT,
            stepsSinceWeather = 19,
            stepsSincePhase = 42,
            samePhaseRolls = 2
        )
        val encoded = original.encode()
        val decoded = WeatherState.decode(encoded)
        assertEquals(original.weather, decoded.weather)
        assertEquals(original.phase, decoded.phase)
        assertEquals(original.stepsSinceWeather, decoded.stepsSinceWeather)
        assertEquals(original.stepsSincePhase, decoded.stepsSincePhase)
        assertEquals(original.samePhaseRolls, decoded.samePhaseRolls)

        // 老存档缺失 / 损坏数据容错
        assertEquals(WeatherState(), WeatherState.decode(null))
        assertEquals(WeatherState(), WeatherState.decode(""))
        assertEquals(WeatherState(), WeatherState.decode("corrupted_legacy_payload"))
        val bad = WeatherState.decode("v1|w=blizzard|p=noon|sw=-9|sp=nan|sr=999")
        assertEquals(WeatherKind.CLEAR, bad.weather)
        assertEquals(DayPhase.DAY, bad.phase)
        assertEquals(0, bad.stepsSinceWeather)
        assertEquals(0, bad.stepsSincePhase)
        assertEquals(100, bad.samePhaseRolls)
    }
}

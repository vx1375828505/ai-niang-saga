package com.aitrainer.game

import com.aitrainer.game.world.Hd2dSceneRules
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GraphicsSettingsTest {
    private fun gameSource(): String = listOf(
        File("src/main/kotlin/com/aitrainer/game/AiTrainerGame.kt"),
        File("core/src/main/kotlin/com/aitrainer/game/AiTrainerGame.kt")
    ).first { it.isFile }.readText()

    private fun langFile(name: String): String = listOf(
        File("../content/lang/$name"),
        File("content/lang/$name")
    ).first { it.isFile }.readText()

    @Test
    fun parseTierFallsBackSafelyToMidForLegacyOrInvalidValues() {
        assertEquals(Hd2dSceneRules.QualityTier.MID, GraphicsSettings.parseTier(null))
        assertEquals(Hd2dSceneRules.QualityTier.MID, GraphicsSettings.parseTier(""))
        assertEquals(Hd2dSceneRules.QualityTier.MID, GraphicsSettings.parseTier("   "))
        assertEquals(Hd2dSceneRules.QualityTier.MID, GraphicsSettings.parseTier("ULTRA_UNKNOWN"))
        assertEquals(Hd2dSceneRules.QualityTier.LOW, GraphicsSettings.parseTier("low"))
        assertEquals(Hd2dSceneRules.QualityTier.HIGH, GraphicsSettings.parseTier(" HIGH "))
    }

    @Test
    fun nextTierCyclesThroughLowMidHighAndWraps() {
        assertEquals(Hd2dSceneRules.QualityTier.MID, GraphicsSettings.nextTier(Hd2dSceneRules.QualityTier.LOW))
        assertEquals(Hd2dSceneRules.QualityTier.HIGH, GraphicsSettings.nextTier(Hd2dSceneRules.QualityTier.MID))
        assertEquals(Hd2dSceneRules.QualityTier.LOW, GraphicsSettings.nextTier(Hd2dSceneRules.QualityTier.HIGH))
    }

    @Test
    fun describeTierReflectsActualQualityTierFlags() {
        val low = GraphicsSettings.describeTier(Hd2dSceneRules.QualityTier.LOW)
        assertEquals(30, low.targetFps)
        assertEquals(720, low.targetShortSidePx)
        assertTrue(low.contactShadows)
        assertFalse(low.obliqueLighting)
        assertTrue(low.canopyFade)

        val mid = GraphicsSettings.describeTier(Hd2dSceneRules.QualityTier.MID)
        assertEquals(60, mid.targetFps)
        assertEquals(900, mid.targetShortSidePx)
        assertTrue(mid.obliqueLighting)

        val high = GraphicsSettings.describeTier(Hd2dSceneRules.QualityTier.HIGH)
        assertEquals(60, high.targetFps)
        assertEquals(1080, high.targetShortSidePx)
        assertTrue(high.contactShadows && high.obliqueLighting && high.canopyFade)
    }

    @Test
    fun persistenceRoundTripUsesExistingPreferenceKeys() {
        val store = mutableMapOf<String, Any>()
        var flushed = false
        val saved = GraphicsSettings.State(
            qualityTier = Hd2dSceneRules.QualityTier.HIGH,
            perfSamplingEnabled = true
        )
        GraphicsSettings.save(
            state = saved,
            putString = { k, v -> store[k] = v },
            putBoolean = { k, v -> store[k] = v },
            flush = { flushed = true }
        )
        assertTrue(flushed)
        assertEquals("HIGH", store["hd2dQuality"])
        assertEquals(true, store["hd2dPerf"])

        val loaded = GraphicsSettings.load(
            getString = { k, d -> store[k] as? String ?: d },
            getBoolean = { k, d -> store[k] as? Boolean ?: d }
        )
        assertEquals(saved, loaded)
    }

    @Test
    fun perfDisplayHandlesDisabledWaitingAndActiveSnapshots() {
        val empty = Hd2dSceneRules.FramePerfSnapshot(0, 0f, 0f, 0f)
        assertEquals(GraphicsSettings.PerfDisplay.Disabled, GraphicsSettings.perfDisplay(false, empty))
        assertEquals(GraphicsSettings.PerfDisplay.Waiting, GraphicsSettings.perfDisplay(true, empty))

        val active = Hd2dSceneRules.FramePerfSnapshot(
            sampleCount = 42,
            avgFps = 59.46f,
            p95FrameMs = 18.24f,
            maxFrameMs = 27.9f
        )
        assertEquals(
            GraphicsSettings.PerfDisplay.Active(samples = 42, avgFps = "59.5", p95Ms = "18.2", maxMs = "27.9"),
            GraphicsSettings.perfDisplay(true, active)
        )
        assertEquals("0.0", GraphicsSettings.formatOneDecimal(Float.NaN))
    }

    @Test
    fun gameScreenWiresGraphicsSettingsSubPageWithoutBypassingExistingApis() {
        val src = gameSource()
        assertTrue(src.contains("private var graphicsPage = false"))
        assertTrue(src.contains("if (settings && !directorPage && !graphicsPage &&"))
        assertTrue(src.contains("private fun graphicsButtons()"))
        assertTrue(src.contains("private fun drawGraphicsSettings()"))
        assertTrue(src.contains("setHd2dQualityTier(GraphicsSettings.nextTier(hd2dQualityTier))"))
        assertTrue(src.contains("setHd2dPerfSampling(!hd2dPerfEnabled)"))
        assertTrue(src.contains("GraphicsSettings.KEY_QUALITY"))
        assertTrue(src.contains("GraphicsSettings.KEY_PERF_SAMPLING"))
        assertTrue(src.contains("GraphicsSettings.perfDisplay(hd2dPerfEnabled, hd2dPerfSnapshot())"))
    }

    @Test
    fun allLanguagesDefineRequiredGraphicsSettingsKeys() {
        val requiredKeys = listOf(
            "graphics.short",
            "graphics.title",
            "graphics.quality",
            "graphics.tier.LOW",
            "graphics.tier.MID",
            "graphics.tier.HIGH",
            "graphics.specLine",
            "graphics.shadow",
            "graphics.light",
            "graphics.canopy",
            "graphics.feature",
            "graphics.perf",
            "graphics.perfOff",
            "graphics.perfWaiting",
            "graphics.perfStats",
            "graphics.note"
        )
        for (file in listOf("zh-Hans.json", "zh-Hant.json", "en.json")) {
            val raw = langFile(file)
            for (key in requiredKeys) {
                assertTrue("Missing key $key in $file", raw.contains("\"$key\""))
            }
        }
    }
}

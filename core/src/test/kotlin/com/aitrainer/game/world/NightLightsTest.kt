package com.aitrainer.game.world

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NightLightsTest {
    private fun visuals(phase: DayPhase, indoor: Boolean) = WeatherVisuals(
        weather = WeatherKind.CLEAR,
        phase = phase,
        weatherI18nKey = "weather.clear",
        phaseI18nKey = if (phase == DayPhase.NIGHT) "phase.night" else "phase.day",
        indoorSheltered = indoor,
        brightness = if (phase == DayPhase.NIGHT) 0.65f else 1f,
        ambientTint = RgbaTint(0f, 0f, 0f, 0f),
        rainDensity = 0f,
        windStrength = 0f,
        lightningMinSec = 0f,
        lightningMaxSec = 0f
    )

    @Test fun allNightLightTexturesExist() {
        for (kind in NightLights.Kind.entries) {
            assertTrue("Missing night light texture: ${kind.assetPath}", File("../${kind.assetPath}").isFile)
        }
    }

    @Test fun daytimeAndIndoorReturnZeroIntensity() {
        assertEquals(0f, NightLights.nightIntensity(visuals(DayPhase.DAY, indoor = false), 0.5f), 0.0001f)
        assertEquals(0f, NightLights.nightIntensity(visuals(DayPhase.DAY, indoor = true), 0.5f), 0.0001f)
        assertEquals(0f, NightLights.nightIntensity(visuals(DayPhase.NIGHT, indoor = true), 0.5f), 0.0001f)
        assertEquals(0f, NightLights.pulseAlpha(NightLights.Kind.STREETLIGHT, 0f, 1.2f, 0f, true, false), 0.0001f)
    }

    @Test fun nightOutdoorProducesSoftPulsingAlpha() {
        val intensity = NightLights.nightIntensity(visuals(DayPhase.NIGHT, indoor = false), 0.65f)
        assertTrue("Expected positive night intensity, got $intensity", intensity in 0.45f..1f)

        val a1 = NightLights.pulseAlpha(NightLights.Kind.SIGN_CYAN, intensity, 0f, 0f, motion = true, soft = false)
        val a2 = NightLights.pulseAlpha(NightLights.Kind.SIGN_CYAN, intensity, 0.75f, 0f, motion = true, soft = false)
        assertTrue("Expected soft ceiling <= 0.82, got $a1 / $a2", a1 in 0.01f..0.82f && a2 in 0.01f..0.82f)
        assertTrue("Expected breathing modulation when motion=true", kotlin.math.abs(a2 - a1) > 0.01f)

        val s1 = NightLights.pulseAlpha(NightLights.Kind.SIGN_CYAN, intensity, 0f, 0f, motion = false, soft = false)
        val s2 = NightLights.pulseAlpha(NightLights.Kind.SIGN_CYAN, intensity, 0.75f, 0f, motion = false, soft = false)
        assertEquals("Expected steady alpha when motion=false", s1, s2, 0.0001f)

        val softAlpha = NightLights.pulseAlpha(NightLights.Kind.SIGN_CYAN, intensity, 0f, 0f, motion = false, soft = true)
        assertTrue("Expected soft mode dimmer than normal", softAlpha < s1)
    }

    @Test fun plazaAndMainBossMapsHaveFourLightKindsAndStretchedWindows() {
        val targets = listOf(WorldTree.PLAZA, "launch", "hq", "datacenter", "valley", "xhq", "exchange")
        for (id in targets) {
            val layout = Layouts.of(id)
            assertTrue("Missing layout for $id", layout != null)
            val lights = NightLights.lightsFor(layout!!)
            assertTrue("Expected lights on $id", lights.isNotEmpty())
            val kinds = lights.map { it.kind }.toSet()
            assertEquals("Expected all 4 light kinds on $id, got $kinds", NightLights.Kind.entries.toSet(), kinds)
            for (w in lights.filter { it.kind == NightLights.Kind.WINDOW_WARM }) {
                assertTrue("Expected horizontal stretched window glow on $id", w.widthTiles > w.heightTiles)
            }
        }
    }
}

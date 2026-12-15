package com.aitrainer.game.world

import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class WeatherOverlayTest {
    private val sys = WeatherSystem(WeatherConfig.DEFAULT)

    @Test fun snapAndUpdateFollowWeatherVisualsAndShelterIndoors() {
        val overlay = WeatherOverlay(Random(42))
        val stormNight = WeatherState(weather = WeatherKind.STORM, phase = DayPhase.NIGHT)
        val outdoor = sys.visuals(stormNight, inInterior = false)

        overlay.snap(outdoor)
        overlay.update(0.05f, outdoor, motion = true)
        val outdoorScrim = overlay.currentScrim(motion = true, soft = false)
        assertTrue("Expected readable storm scrim, got ${outdoorScrim.a}", outdoorScrim.a in 0.35f..0.56f)
        assertTrue("Night/storm tint should stay cool blue", outdoorScrim.b > outdoorScrim.r)

        val indoor = sys.visuals(stormNight, inInterior = true)
        overlay.update(0.01f, indoor, motion = true)
        val indoorScrim = overlay.currentScrim(motion = true, soft = false)
        assertEquals("Indoor shelter must clear darkness/tint immediately", 0f, indoorScrim.a, 0.0001f)
        assertEquals(0f, overlay.flashTimer, 0.0001f)
    }

    @Test fun lightningTriggerHonorsMotionAndSoftCaps() {
        val overlay = WeatherOverlay(Random(99))
        val storm = sys.visuals(WeatherState(WeatherKind.STORM, DayPhase.NIGHT), inInterior = false)
        overlay.snap(storm)
        overlay.triggerLightning(storm)
        assertTrue(overlay.flashTimer > 0f)

        val brightFlash = overlay.currentScrim(motion = true, soft = false)
        val softFlash = overlay.currentScrim(motion = true, soft = true)
        val stillFlash = overlay.currentScrim(motion = false, soft = false)

        assertTrue("Soft mode should cap flash brightness below default", brightFlash.a > softFlash.a)
        assertTrue("Motion-off should disable bright strobe flash", brightFlash.r > 0.8f && stillFlash.r < 0.3f)
    }
}

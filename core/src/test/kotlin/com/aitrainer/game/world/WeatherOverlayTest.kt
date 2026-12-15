package com.aitrainer.game.world

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WeatherOverlayTest {
    private val sys = WeatherSystem(WeatherConfig.DEFAULT)

    @Test
    fun snapAndUpdateFollowWeatherVisualsAndShelterIndoors() {
        val overlay = WeatherOverlay(Random(42))
        val stormNight = WeatherState(weather = WeatherKind.STORM, phase = DayPhase.NIGHT)
        val outdoor = sys.visuals(stormNight, inInterior = false)

        overlay.snap(outdoor)
        overlay.update(0.05f, outdoor, motion = true)
        val outdoorScrim = overlay.currentScrim(motion = true, soft = false)
        assertTrue(outdoorScrim.a in 0.35f..0.56f, "Expected readable storm scrim, got ${outdoorScrim.a}")
        assertTrue(outdoorScrim.b > outdoorScrim.r, "Night/storm tint should stay cool blue")

        val indoor = sys.visuals(stormNight, inInterior = true)
        overlay.update(0.01f, indoor, motion = true)
        val indoorScrim = overlay.currentScrim(motion = true, soft = false)
        assertEquals(0f, indoorScrim.a, "Indoor shelter must clear darkness/tint immediately")
        assertEquals(0f, overlay.flashTimer)
    }

    @Test
    fun lightningTriggerHonorsMotionAndSoftCaps() {
        val overlay = WeatherOverlay(Random(99))
        val storm = sys.visuals(WeatherState(WeatherKind.STORM, DayPhase.NIGHT), inInterior = false)
        overlay.snap(storm)
        overlay.triggerLightning(storm)
        assertTrue(overlay.flashTimer > 0f)

        val brightFlash = overlay.currentScrim(motion = true, soft = false)
        val softFlash = overlay.currentScrim(motion = true, soft = true)
        val stillFlash = overlay.currentScrim(motion = false, soft = false)

        assertTrue(brightFlash.a > softFlash.a, "Soft mode should cap flash brightness below default")
        assertTrue(brightFlash.r > 0.8f && stillFlash.r < 0.3f, "Motion-off should disable bright strobe flash")
    }
}

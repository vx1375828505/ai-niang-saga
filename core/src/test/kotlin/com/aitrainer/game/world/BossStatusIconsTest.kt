package com.aitrainer.game.world

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BossStatusIconsTest {
    @Test fun allTwelveStatusIconAssetsExist() {
        assertEquals(12, BossStatusIcons.ICON_ASSETS.size)
        for ((mech, path) in BossStatusIcons.ICON_ASSETS) {
            assertTrue("Missing status icon for $mech: $path", File("../$path").isFile)
        }
    }

    @Test fun everyBossKitMechanismHasAnIcon() {
        assertTrue("Expected non-empty BossKits.KITS", BossKits.KITS.isNotEmpty())
        for ((nodeId, kit) in BossKits.KITS) {
            assertNotNull("Boss $nodeId mech '${kit.mech}' missing icon mapping", BossStatusIcons.assetOf(kit.mech))
        }
    }

    @Test fun activeMechsAppendsCapitalWhenAwakened() {
        assertEquals(listOf("viral"), BossStatusIcons.activeMechs("viral", capitalAwakened = false))
        assertEquals(
            listOf("viral", BossStatusIcons.CAPITAL),
            BossStatusIcons.activeMechs("viral", capitalAwakened = true)
        )
        assertEquals(
            listOf(BossStatusIcons.CAPITAL),
            BossStatusIcons.activeMechs(BossStatusIcons.CAPITAL, capitalAwakened = true)
        )
        assertEquals(emptyList<String>(), BossStatusIcons.activeMechs(null, capitalAwakened = false))
        assertEquals(emptyList<String>(), BossStatusIcons.activeMechs("unknown_mech", capitalAwakened = false))
    }

    @Test fun layoutAndHitTestStayBesideHpBarWithinScreen() {
        val barTopY = 374f
        val slots = BossStatusIcons.layout("thorns", capitalAwakened = true, barTopY = barTopY)
        assertEquals(2, slots.size)
        for (s in slots) {
            assertTrue("Icon must not overlap HP bar (x<=133): ${s.x}", s.x >= 134f)
            assertTrue("Icon must stay inside 270px width: ${s.x + s.size}", s.x + s.size <= 270f)
        }
        val first = slots[0]
        val second = slots[1]
        assertEquals("thorns", BossStatusIcons.hitTest("thorns", true, barTopY, first.cx, first.cy))
        assertEquals(BossStatusIcons.CAPITAL, BossStatusIcons.hitTest("thorns", true, barTopY, second.cx, second.cy))
        assertNull(BossStatusIcons.hitTest("thorns", true, barTopY, 50f, 50f))
    }

    @Test fun flashScaleRespectsMotionSetting() {
        assertEquals(1f, BossStatusIcons.flashScale(0.4f, motion = false), 0.0001f)
        assertEquals(1f, BossStatusIcons.flashScale(0f, motion = true), 0.0001f)
        val peak = BossStatusIcons.flashScale(BossStatusIcons.FLASH_DURATION * 0.5f, motion = true)
        assertTrue("Expected flash scale > 1.05 at mid-flash, got $peak", peak > 1.05f)
    }
}

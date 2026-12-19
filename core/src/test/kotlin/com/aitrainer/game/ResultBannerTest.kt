package com.aitrainer.game

import com.badlogic.gdx.utils.JsonReader
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class ResultBannerTest {
    @Test fun allBannerAndBackgroundAssetsExist() {
        for (kind in ResultBanner.Kind.entries) {
            assertTrue("Missing banner asset: ${kind.bannerAsset}", File("../${kind.bannerAsset}").isFile)
            assertTrue("Missing bg asset: ${kind.bgAsset}", File("../${kind.bgAsset}").isFile)
        }
        assertTrue(
            "Missing recruit card frame: ${ResultBanner.Kind.CARD_FRAME_ASSET}",
            File("../${ResultBanner.Kind.CARD_FRAME_ASSET}").isFile
        )
    }

    @Test fun allBannerTitlesExistInThreeLanguages() {
        for (lang in listOf("zh-Hans", "zh-Hant", "en")) {
            val root = JsonReader().parse(File("../content/lang/$lang.json").readText())
            for (kind in ResultBanner.Kind.entries) {
                val value = root.getString(kind.titleKey, null)
                assertNotNull("$lang missing ${kind.titleKey}", value)
                assertTrue("$lang blank ${kind.titleKey}", value.isNotBlank())
            }
        }
    }

    @Test fun smallScreenLayoutHasNoClippingOrOverlap() {
        for (hasCard in listOf(false, true)) {
            val lay = ResultBanner.layout(vw = 270f, vh = 480f, topPad = 0f, hasCardFrame = hasCard)
            // 横幅不超出屏幕且不遮挡 y=451 起的顶部按钮栏
            assertTrue(lay.banner.x >= 0f)
            assertTrue(lay.banner.right <= 270f)
            assertTrue(lay.banner.top <= 448f)
            // 写字安全区完全在横幅内
            assertTrue(lay.bannerText.x >= lay.banner.x)
            assertTrue(lay.bannerText.right <= lay.banner.right)
            assertTrue(lay.bannerText.y >= lay.banner.y)
            assertTrue(lay.bannerText.top <= lay.banner.top)
            // 底部结算面板不压底部继续按钮（y=40..100），且与横幅不重叠
            assertTrue(lay.dialog.y >= 102f)
            assertTrue(lay.dialog.top < lay.banner.y)
            // 中央立绘/卡框在面板与横幅之间
            assertTrue(lay.portrait.y >= lay.dialog.top)
            assertTrue(lay.portrait.top <= lay.banner.y)
            if (hasCard) {
                val card = requireNotNull(lay.cardFrame)
                val np = requireNotNull(lay.nameplate)
                assertTrue(card.x >= 0f && card.right <= 270f)
                assertTrue(card.y >= lay.dialog.top && card.top <= lay.banner.y)
                assertTrue(np.x >= card.x && np.right <= card.right)
                assertTrue(np.y >= card.y && np.top <= lay.portrait.y)
            }
        }
    }

    @Test fun entranceScaleAndSweepRespectMotionSetting() {
        assertEquals(1f, ResultBanner.scaleAt(0f, motion = false), 0.0001f)
        assertEquals(-1f, ResultBanner.sweepAt(0.3f, motion = false), 0.0001f)

        val s0 = ResultBanner.scaleAt(0f, motion = true)
        val sPeak = ResultBanner.scaleAt(0.22f, motion = true)
        val sEnd = ResultBanner.scaleAt(0.50f, motion = true)
        assertTrue("Expected scale-in start < 0.8, got $s0", s0 < 0.8f)
        assertTrue("Expected overshoot > 1.0, got $sPeak", sPeak > 1.0f)
        assertEquals(1f, sEnd, 0.0001f)

        assertEquals(-1f, ResultBanner.sweepAt(0.05f, motion = true), 0.0001f)
        val midSweep = ResultBanner.sweepAt(0.46f, motion = true)
        assertTrue("Expected sweep in (0,1), got $midSweep", midSweep in 0.1f..0.9f)
    }
}

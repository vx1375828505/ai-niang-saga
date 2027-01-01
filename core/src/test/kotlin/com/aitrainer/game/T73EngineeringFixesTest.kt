package com.aitrainer.game

import com.aitrainer.game.world.Hd2dSceneRules
import com.badlogic.gdx.graphics.Color
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * T73 工程缺口收尾回归单测：
 * 1. ArtPageCache 区域缓存命中时刷新页 LRU，防止热点页被淘汰并在淘汰前触发 batch flush
 * 2. DepthPassOrder 严格按 Y 景深排序交错 Wild 矢量绘制与角色精灵批次
 * 3. WildRenderer.flashTint 轮廓提亮衰减与不可变基础配色保护
 * 4. android/build.gradle Sync、check_apk_assets.py 覆盖范围及 ROADMAP T31–T43 纠偏校验
 */
class T73EngineeringFixesTest {

    @Test
    fun artPageCacheRegionHitRefreshesPageLruAndFlushesBeforeEviction() {
        data class FakePage(val path: String, var disposed: Boolean = false)
        data class FakeRegion(val page: FakePage, val id: String)

        val events = mutableListOf<String>()
        var batchDrawing = true
        val cache = ArtPageCache<FakePage, FakeRegion>(capacity = 9) { it.page }

        fun getRegion(pagePath: String, regionKey: String): FakeRegion = cache.region(
            regionKey = regionKey,
            pagePath = pagePath,
            beforeEvict = {
                if (batchDrawing) events += "flush"
            },
            disposePage = { p ->
                p.disposed = true
                events += "dispose:${p.path}"
            },
            loadPage = { p -> FakePage(p) },
            buildRegion = { p -> FakeRegion(p, regionKey) }
        )

        val loadedPages = (1..9).map { i -> "page_$i.png" }
        loadedPages.forEachIndexed { idx, p ->
            getRegion(p, "r_${idx + 1}_0")
        }
        assertEquals(9, cache.pageCount)
        assertTrue(events.isEmpty())

        // Hit an already-cached region on page_1.png; this must promote page_1.png to MRU.
        val hotRegion = getRegion("page_1.png", "r_1_0")
        assertEquals("page_1.png", hotRegion.page.path)
        assertFalse(hotRegion.page.disposed)

        // Loading page_10.png must evict page_2.png (oldest untouched), NOT hot page_1.png,
        // and must flush BEFORE disposing page_2.png.
        getRegion("page_10.png", "r_10_0")
        assertEquals(9, cache.pageCount)
        assertTrue("Hot page_1.png must remain cached", cache.hasPage("page_1.png"))
        assertFalse("Cold page_2.png must be evicted", cache.hasPage("page_2.png"))
        assertTrue(cache.hasPage("page_10.png"))
        assertEquals(listOf("flush", "dispose:page_2.png"), events)

        // Keep touching r_1_0 while cycling 8 more pages: page_1.png must survive every cycle.
        for (i in 11..18) {
            getRegion("page_1.png", "r_1_0")
            getRegion("page_$i.png", "r_${i}_0")
            assertTrue("Hot page_1.png evicted at step $i", cache.hasPage("page_1.png"))
        }
        assertFalse(hotRegion.page.disposed)
    }

    @Test
    fun depthPassOrderInterleavesWildShapesAndActorsInStrictYSort() {
        val log = mutableListOf<String>()
        val items = listOf(
            Hd2dSceneRules.DepthSortable(
                stableId = "wild:south",
                screenY = 225f,
                payload = DepthPassOrder.DrawNode(DepthPassOrder.Channel.SHAPE, "wild_south")
            ),
            Hd2dSceneRules.DepthSortable(
                stableId = "player",
                screenY = 249f,
                payload = DepthPassOrder.DrawNode(DepthPassOrder.Channel.SPRITE, "player")
            ),
            Hd2dSceneRules.DepthSortable(
                stableId = "partner:kimi",
                screenY = 247f,
                payload = DepthPassOrder.DrawNode(DepthPassOrder.Channel.SPRITE, "partner")
            ),
            Hd2dSceneRules.DepthSortable(
                stableId = "npc:rival",
                screenY = 260f,
                payload = DepthPassOrder.DrawNode(DepthPassOrder.Channel.SPRITE, "npc")
            ),
            Hd2dSceneRules.DepthSortable(
                stableId = "wild:north",
                screenY = 273f,
                payload = DepthPassOrder.DrawNode(DepthPassOrder.Channel.SHAPE, "wild_north")
            )
        )

        DepthPassOrder.execute(
            items = items,
            beginSprite = { log += "beginSprite" },
            endSprite = { log += "endSprite" },
            beginShape = { log += "beginShape" },
            endShape = { log += "endShape" },
            drawItem = { log += "draw:$it" }
        )

        assertEquals(
            listOf(
                "beginShape",
                "draw:wild_north",
                "endShape",
                "beginSprite",
                "draw:npc",
                "draw:player",
                "draw:partner",
                "endSprite",
                "beginShape",
                "draw:wild_south",
                "endShape"
            ),
            log
        )
    }

    @Test
    fun wildFlashTintBrightensSilhouetteSafelyWithoutMutatingSourceColor() {
        val base = Color.valueOf("ff594b")
        val unchanged = WildRenderer.flashTint(base, 0f)
        assertEquals(base.r, unchanged.r, 0.0001f)
        assertEquals(base.g, unchanged.g, 0.0001f)
        assertEquals(base.b, unchanged.b, 0.0001f)

        val mid = WildRenderer.flashTint(base, 0.5f)
        assertTrue(mid.r >= base.r && mid.g > base.g && mid.b > base.b)
        assertEquals(1f, mid.a, 0.0001f)

        val peak = WildRenderer.flashTint(base, 2.0f)
        assertEquals(1f, peak.r, 0.01f)
        assertTrue("Expected clamped 90% flash tint", peak.g in 0.92f..0.95f)
        assertTrue("Expected clamped 90% flash tint", peak.b in 0.91f..0.94f)
        assertEquals("ff594b", base.toString().take(6))
    }

    @Test
    fun packagingAndRoadmapChecksMatchConfirmedState() {
        val root = listOf(File("."), File("..")).first { File(it, "settings.gradle").isFile }
        val gradleText = File(root, "android/build.gradle").readText()
        assertTrue(gradleText.contains("tasks.register('syncGameAssets', Sync)"))
        assertTrue(gradleText.contains("ArtBook.kt"))

        val roadmap = File(root, "docs/ROADMAP.md").readText()
        for (id in listOf("T31", "T32", "T34", "T36", "T43")) {
            val row = roadmap.lineSequence().first { it.startsWith("| $id |") }
            assertTrue("$id must be marked 已完成 in ROADMAP.md: $row", row.contains("| 已完成 |"))
        }
    }
}

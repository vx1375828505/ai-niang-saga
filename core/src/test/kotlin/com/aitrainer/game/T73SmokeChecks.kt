package com.aitrainer.game

import com.aitrainer.game.world.Dungeons
import com.aitrainer.game.world.MapLayouts
import com.aitrainer.game.world.WorldMapRenderer
import com.aitrainer.game.world.WorldTree
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer

/**
 * T73 真实 GL 生命周期与渲染回归检查（随 SeasonSmoke 在 CI xvfb 下运行）：
 * 1. ArtBook 区域命中刷新页 LRU 且淘汰前 flush
 * 2. WorldMapRenderer 32 图高频切换显存收口与 actorLru 淘汰前 flush
 * 3. Wild 全 7 种野怪带受击闪白矢量绘制无 GL 错误
 */
internal object T73SmokeChecks {
    fun verify() {
        // 1. ArtBook LRU hit refresh & mid-batch eviction flush
        val artBatch = SpriteBatch()
        val artBook = ArtBook(artBatch)
        try {
            val hotCell = artBook.cell("field", 0)
            val eightActors = listOf("kimi", "doubao", "qianwen", "gpt", "claude", "deepseek", "gemini", "grok")
            val kimiPortrait = artBook.portrait("kimi")
            eightActors.drop(1).forEach { artBook.portrait(it) }
            check(artBook.cachedPageCount() == 9) { "Expected 9 cached pages in ArtBook" }
            check(artBook.hasCachedPage("art/edition/packed/field.png")) { "Missing field.png before hit" }

            // Re-hitting cached region must refresh field.png in LRU; kimi_v3.png becomes oldest.
            artBook.cell("field", 0)
            artBatch.begin()
            artBook.paint(hotCell, 80f, 120f, 40f, 40f)
            artBook.paint(kimiPortrait, 120f, 120f, 40f, 40f)
            val tenth = artBook.portrait("glm")
            artBook.paint(tenth, 160f, 120f, 40f, 40f)
            artBatch.end()

            check(artBook.cachedPageCount() == 9) { "Expected ArtBook capacity capped at 9" }
            check(artBook.hasCachedPage("art/edition/packed/field.png")) { "Hot field.png was wrongly evicted" }
            check(!artBook.hasCachedPage("art/hd/kimi_v3.png")) { "Oldest untouched page kimi_v3.png should be evicted" }
            check(Gdx.gl.glGetError() == 0) { "GL error after ArtBook LRU eviction" }
        } finally {
            artBook.dispose()
            artBatch.dispose()
        }

        // 2. WorldMapRenderer 32-map switching & mid-batch actor LRU flush before dispose
        val renderer = WorldMapRenderer(actorCapacity = 2)
        val mapBatch = SpriteBatch()
        val mapShapes = ShapeRenderer()
        val mapBook = ArtBook(mapBatch)
        try {
            val sequence = MapLayouts.ALL + listOf(MapLayouts.ALL.first(), MapLayouts.ALL[1])
            for ((idx, layout) in sequence.withIndex()) {
                val node = WorldTree.node(layout.id) ?: WorldTree.WORLD.first()
                renderer.draw(
                    batch = mapBatch,
                    shapes = mapShapes,
                    art = mapBook,
                    layout = layout,
                    node = node,
                    px = layout.entry.x.toFloat(),
                    py = layout.entry.y.toFloat(),
                    time = idx * 0.1f,
                    dungeonStatus = { Dungeons.Status.READY },
                    hasSpawnAt = { true }
                )
                renderer.drawForegroundCanopy(
                    batch = mapBatch,
                    art = mapBook,
                    layout = layout,
                    node = node,
                    px = layout.entry.x.toFloat(),
                    py = layout.entry.y.toFloat()
                )
                val (mapCount, _, _) = renderer.liveTextureCounts()
                check(mapCount <= 1) { "mapTextures leaked across map switches ($mapCount)" }
                check(Gdx.gl.glGetError() == 0) { "GL error switching to ${layout.id}" }
            }

            val p1 = "art/world/ui/status/status-awaken.png"
            val p2 = "art/world/ui/status/status-enrage.png"
            val p3 = "art/world/ui/status/status-phase2.png"
            mapBatch.begin()
            val t1 = checkNotNull(renderer.loadActorSprite(p1, mapBatch)) { "Missing $p1" }
            mapBatch.draw(t1, 0f, 0f, 32f, 32f)
            checkNotNull(renderer.loadActorSprite(p2, mapBatch)) { "Missing $p2" }
            // Keep p2 touched and trigger eviction of p1 while SpriteBatch is actively drawing.
            val t3 = checkNotNull(renderer.loadActorSprite(p3, mapBatch)) { "Missing $p3" }
            mapBatch.draw(t3, 40f, 0f, 32f, 32f)
            mapBatch.end()

            check(!renderer.hasCachedActorTexture(p1)) { "Expected p1 evicted from bounded actor LRU" }
            check(renderer.hasCachedActorTexture(p2) && renderer.hasCachedActorTexture(p3)) { "Expected p2/p3 retained" }
            check(renderer.liveTextureCounts().third == 2) { "Expected live actor texture count == 2" }
            check(Gdx.gl.glGetError() == 0) { "GL error after mid-batch WorldMapRenderer actor eviction" }
        } finally {
            mapBook.dispose()
            mapBatch.dispose()
            mapShapes.dispose()
            renderer.dispose()
        }

        // 3. Wild.draw silhouette hit-flash rendering check
        val wildShapes = ShapeRenderer()
        try {
            wildShapes.begin(ShapeRenderer.ShapeType.Filled)
            Wild.all.forEachIndexed { idx, beast ->
                Wild.draw(wildShapes, beast, 35f + idx * 30f, 200f, 10f, 0.25f, 0f)
                Wild.draw(wildShapes, beast, 35f + idx * 30f, 140f, 10f, 0.25f, 0.85f)
            }
            wildShapes.end()
            check(Gdx.gl.glGetError() == 0) { "GL error during Wild hit-flash draw" }
        } finally {
            wildShapes.dispose()
        }
        println("T73 PASS: ArtBook LRU, WorldMapRenderer 32-map lifecycle/flush, and Wild flash verified in GL")
    }
}

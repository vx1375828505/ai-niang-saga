package com.aitrainer.game

import com.aitrainer.game.world.Cell
import com.aitrainer.game.world.Hd2dSceneRules as Rules
import com.aitrainer.game.world.MapNavigation
import com.aitrainer.game.world.Layouts
import com.aitrainer.game.world.WorldMapRenderer
import com.aitrainer.game.world.WorldTree
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Pixmap
import java.io.File
import java.security.MessageDigest

/** Desktop-only probes. No access to a user's save and no shortcuts in the shipped game. */
internal object Art02Smoke {
    fun assets() {
        val rows = listOf("ART02_SAMPLE", "ART02_P1").flatMap { name ->
            File("docs/$name.md").readLines().filter { it.startsWith("| art/") }.map {
                val fields = it.trim('|').split('|')
                fields.first().trim() to fields.last().trim()
            }
        }
        check(rows.size == 225 && rows.toMap().size == rows.size)
        val digest = MessageDigest.getInstance("SHA-256")
        for ((path, hash) in rows) {
            val actual = digest.digest(Gdx.files.internal(path).readBytes())
            check(actual.joinToString("") { (it.toInt() and 255).toString(16).padStart(2, '0') } == hash) { path }
        }
        for (id in listOf("trainer", "claude", "gemini", "deepseek", "doubao", "kimi", "qianwen", "gpt")) {
            val seen = mutableSetOf<List<Byte>>()
            for (dir in Rules.FacingDir.values()) for (frame in 0 until Rules.WALK_FRAMES_PER_DIR) {
                val path = Rules.walkSpritePath(id, dir, frame)
                val image = Pixmap(Gdx.files.internal(path))
                try {
                    check(image.width == 512 && image.height == 768) { path }
                    if (id == "gpt") checkHair(path, image)
                    digest.update(image.pixels.duplicate().apply { rewind() })
                    check(seen.add(digest.digest().toList())) { "Repeated pixels: $path" }
                    val padding = (0 until image.height).first { offset ->
                        (0 until image.width).any { x ->
                            (image.getPixel(x, image.height - 1 - offset) and 255) >= 96
                        }
                    }
                    check(kotlin.math.abs(padding - Rules.walkFootPadding(id, dir, frame)) <= 1) {
                        "$path foot margin changed to $padding"
                    }
                } finally {
                    image.dispose()
                }
            }
        }
        println("ART-02: 225 checksums and 192 walk frames verified")
    }

    private fun checkHair(path: String, image: Pixmap) {
        val rightEdge = when (path.substringAfterLast('/')) {
            "walk_left_00.png", "walk_left_01.png" -> true
            "walk_right_04.png", "walk_right_05.png", "walk_down_05.png" -> false
            else -> return
        }
        val cols = if (rightEdge) image.width - 1 downTo 0 else 0 until image.width
        fun edgePixels(x: Int) = (0 until 400).count { (image.getPixel(x, it) and 255) >= 96 }
        val edge = cols.first { edgePixels(it) > 0 }
        check(edgePixels(edge) <= 8) { "$path clipped hair at $edge" }
        println("ART-02 hair $path column=$edge pixels=${edgePixels(edge)}")
    }

    // Review through the real renderer, without registering candidate art in shipping assets.
    fun reviewReactions(sprites: com.badlogic.gdx.graphics.g2d.SpriteBatch, capture: (String) -> Unit) {
        val art = ArtBook(sprites)
        try {
            check(art.reaction("claude", true, true) == null)
            check(art.reaction("deepseek", false, false) == null)
            Gdx.gl.glClear(com.badlogic.gdx.graphics.GL20.GL_COLOR_BUFFER_BIT)
            val actors = listOf("deepseek","doubao","kimi","qianwen","gpt","deepseek")
            actors.forEachIndexed { i, id ->
                val down = i < 4
                val region = checkNotNull(art.reaction(id, down, true))
                check((region.regionWidth > region.regionHeight) == down)
                check(region.regionX + region.regionWidth <= region.texture.width)
                check(region.regionY + region.regionHeight <= region.texture.height)
                sprites.begin()
                art.paint(region, 135f + 270f*(i%2), 50f + 300f*(i/2), 220f, 232f)
                sprites.end()
            }
            capture("art02-reactions")
            // Test classpath only. Left: shipped portrait. Right: Muse batch32.
            val review = listOf("ling","minimax","hunyuan","stepfun","cohere","ascend")
            review.chunked(3).forEachIndexed { page, ids ->
                Gdx.gl.glClear(com.badlogic.gdx.graphics.GL20.GL_COLOR_BUFFER_BIT)
                ids.forEachIndexed { row, id ->
                    val candidate = com.badlogic.gdx.graphics.Texture(Gdx.files.classpath("review32/$id.png"))
                    try {
                        val y = 650f - row * 300f
                        val current = art.portrait(id)
                        val sample = com.badlogic.gdx.graphics.g2d.TextureRegion(candidate)
                        sprites.begin()
                        art.paint(current, 135f, y, 246f, 226f)
                        art.paint(sample, 405f, y, 246f, 226f)
                        sprites.end()
                    } finally {
                        candidate.dispose()
                    }
                }
                capture("art02-review32-$page")
                println("ART-02 comparison only, top to bottom $ids")
            }
            val review34 = listOf("llama","longcat","unisound","mistral","minimax","stepfun","hunyuan","altman","musk")
            check(art.defeated("kimi") === art.reaction("kimi", true, false))
            review34.chunked(3).forEachIndexed { page, ids ->
                Gdx.gl.glClear(com.badlogic.gdx.graphics.GL20.GL_COLOR_BUFFER_BIT)
                ids.forEachIndexed { row, id ->
                    val candidate = com.badlogic.gdx.graphics.Texture(Gdx.files.classpath("review34/$id.png"))
                    try {
                        val y = 650f - 300f * row
                        val live = art.defeated(id)
                        val expected = art.action(id, if (art.boss(id)) 2 else 3)
                        check(live.texture === expected.texture && live.regionX == expected.regionX && live.regionY == expected.regionY)
                        sprites.begin()
                        art.paint(art.portrait(id), 90f, y, 230f, 165f)
                        art.paint(live, 270f, y, 230f, 165f)
                        art.paint(com.badlogic.gdx.graphics.g2d.TextureRegion(candidate), 450f, y, 230f, 165f)
                        sprites.end()
                    } finally {
                        candidate.dispose()
                    }
                }
                capture("art02-review34-$page")
                println("ART-02 portrait / live KO fallback / candidate: $ids")
            }
            val rows = listOf("ascend","cohere","hunyuan","ling","minimax","stepfun","claude","deepseek","doubao","gemini","gpt","kimi","minimax","qianwen","hunyuan","ling","llama","longcat","mimo","mistral","stepfun","unisound")
            check(rows.take(6).distinct().size == 6 && rows.drop(6).distinct().size == 16 && rows.distinct().size == 18)
            rows.chunked(3).forEachIndexed { page, ids ->
                val texture = com.badlogic.gdx.graphics.Texture(Gdx.files.classpath("muse-review/page${page*3}.png"))
                try {
                    check(texture.width == 400 && texture.height == ids.size * 164)
                    Gdx.gl.glClear(com.badlogic.gdx.graphics.GL20.GL_COLOR_BUFFER_BIT)
                    ids.forEachIndexed { row, id ->
                        val y = 650f - row * 300f
                        sprites.begin()
                        art.paint(art.portrait(id), 54f, y, 196f, 100f)
                        repeat(4) { pose ->
                            val sample = com.badlogic.gdx.graphics.g2d.TextureRegion(texture, pose*100, row*164, 100, 164)
                            art.paint(sample, 162f + pose*108f, y, 196f, 100f)
                        }
                        sprites.end()
                    }
                    capture("art02-compare-$page")
                    println("ART-02 comparison $page top to bottom $ids")
                } finally { texture.dispose() }
            }
            listOf("deepseek","kimi","doubao","qianwen").forEach { id ->
                check(art.partyRest(id, 0) === art.defeated(id))
                check(art.partyRest(id, 1) == null)
            }
            check(art.partyRest("claude", 0) == null)
            println("ART-02 rendered 4 revised down frames and 2 impact poses")
        } finally {
            art.dispose()
        }
    }

    fun previewBatch8(sprites: com.badlogic.gdx.graphics.g2d.SpriteBatch, capture: (String) -> Unit) {
        val paths = File("docs/ART02_BATCH8_REVIEW.md").readLines()
            .filter { it.startsWith("| art/") }.associate {
                val fields = it.trim('|').split('|')
                fields.first().trim() to fields.last().trim()
            }
        check(paths.size == 96)
        val original = Gdx.files
        val renderer = WorldMapRenderer()
        val loaded = mutableSetOf<String>()
        val digest = MessageDigest.getInstance("SHA-256")
        val pixels = mutableSetOf<List<Byte>>()
        try {
            Gdx.files = object : com.badlogic.gdx.Files by original {
                override fun internal(path: String): com.badlogic.gdx.files.FileHandle {
                    val expected = paths[path] ?: return original.internal(path)
                    val file = original.classpath("art02-review/$path")
                    val actual = digest.digest(file.readBytes())
                    check(actual.joinToString("") { (it.toInt() and 255).toString(16).padStart(2, '0') } == expected) { path }
                    if (loaded.add(path)) {
                        val image = Pixmap(file)
                        try {
                            check(image.width == 512 && image.height == 768)
                            digest.update(image.pixels.duplicate().apply { rewind() })
                            check(pixels.add(digest.digest().toList())) { "Duplicate preview $path" }
                        } finally {
                            image.dispose()
                        }
                    }
                    return file
                }
            }
            for (id in listOf("cohere", "ernie", "glm", "grok")) {
                Gdx.gl.glClear(com.badlogic.gdx.graphics.GL20.GL_COLOR_BUFFER_BIT)
                for (dir in Rules.FacingDir.values()) for (frame in 0..5) {
                    sprites.begin()
                    val ok = renderer.drawHd2dActor(sprites, id, dir, frame,
                        45f + frame * 90f, 25f + dir.ordinal * 220f - 4f * 126f / 768f, 126f)
                    sprites.end()
                    check(ok && Rules.walkSpritePath(id, dir, frame) in loaded)
                }
                capture("art02-review-$id")
            }
            check(loaded.size == 96)
            println("ART-02 review only: 96 unique batch8 images drawn")
        } finally {
            Gdx.files = original
            renderer.dispose()
        }
    }

    /** Seed the approach, never the encounter, battle state or resulting save. */
    fun encounter(game: AiTrainerGame, press: (String) -> Boolean, capture: (String) -> Unit): Cell {
        val layout = checkNotNull(Layouts.of("plaza"))
        check(game.world.currentMapId == layout.id)
        val zone = layout.spawns.first { it.id == "plaza_w1" }
        val (x, y) = checkNotNull(MapNavigation.zoneAnchor(layout, zone))
        check((y..y + 2).all { layout.walkable(x, it) })
        val type = AiTrainerGame::class.java
        fun field(name: String) = type.getDeclaredField(name).apply { isAccessible = true }
        fun state(name: String) = field(name).get(game)
        val move = type.getDeclaredMethod("movePlayer", Integer.TYPE, Integer.TYPE).apply { isAccessible = true }
        val renderer = state("worldMap") as WorldMapRenderer
        fun draw() = game.renderFrame(.1f)
        for (key in listOf("px", "fromX")) field(key).setInt(game, x)
        for (key in listOf("py", "fromY")) field(key).setInt(game, y + 2)
        draw()
        val start = renderer.y((y + 1).toFloat())
        move.invoke(game, 0, -1)
        draw()
        val middle = renderer.y((y + 1).toFloat())
        draw()
        val end = renderer.y((y + 1).toFloat())
        check(start > middle && middle > end && renderer.at(135f, 249f) == Cell(x, y + 1)) {
            "Camera did not interpolate the approach: $start, $middle, $end"
        }
        capture("art02-wild-1-approach")
        move.invoke(game, 0, -1)
        repeat(4) { draw() }
        check(state("choice") != null && state("py") == y)
        capture("art02-wild-2-prompt")
        check(press("btn.fight")) { "Wild encounter did not offer a fight" }
        check(state("scene") == "BATTLE" && state("activeSpawnZoneId") == zone.id)
        check(state("foe") != null && (state("introT") as Float) > 0f)
        repeat(4) { draw() }
        capture("art02-wild-3-intro")
        repeat(18) { draw() }
        check(state("scene") == "BATTLE" && state("introT") == 0f)
        capture("art02-wild-4-battle")
        // Measure the desktop GL draw path with GPU completion, excluding screenshots.
        fun measure(scene: String) {
            val times = LongArray(60)
            repeat(65) { frame ->
                val startNs = System.nanoTime()
                game.renderFrame(1f/60f)
                Gdx.gl.glFinish()
                if (frame >= 5) times[frame - 5] = System.nanoTime() - startNs
            }
            check(state("scene") == scene)
            times.sort()
            println("ART-02 desktop GL $scene n=60 p50ms=${times[29]/1e6} p95ms=${times[56]/1e6}")
        }
        measure("BATTLE")
        check(press("btn.run")) { "Retreat missing" }
        repeat(4) { draw() }
        check(state("scene") == "MAP" && state("activeSpawnZoneId") == null && state("foe") == null)
        val back = Cell(x, y + 1)
        check(game.world.currentMapId == layout.id && renderer.at(135f, 249f) == back)
        check(game.world.mapX == back.x && game.world.mapY == back.y && !game.world.inInterior)
        capture("art02-wild-5-return")
        measure("MAP")
        println("ART-02 wild encounter: camera $start -> $middle -> $end, ${zone.id} -> battle -> $back")
        return back
    }

    fun maps(game: AiTrainerGame, travel: (String) -> Unit, capture: (String) -> Unit) {
        val type = AiTrainerGame::class.java
        fun field(name: String) = type.getDeclaredField(name).apply { isAccessible = true }
        val px = field("px")
        val py = field("py")
        val move = type.getDeclaredMethod("movePlayer", Integer.TYPE, Integer.TYPE).apply { isAccessible = true }
        val renderer = field("worldMap").get(game) as WorldMapRenderer
        fun fades(name: String) = renderer.javaClass.getDeclaredField(name)
            .apply { isAccessible = true }.get(renderer) as Map<*, *>
        val trees = fades("canopyFades")
        val roofs = fades("eavesFades")
        fun frames(n: Int) = repeat(n) { game.renderFrame(.1f) }
        var treeCount = 0
        var roofCount = 0
        for (node in WorldTree.WORLD) {
            val id = node.id
            val layout = checkNotNull(Layouts.of(id))
            travel(id)
            check(game.world.currentMapId == id)
            fun safe(c: Cell) = layout.walkable(c.x, c.y) && layout.tile(c) in ".=,o" &&
                layout.npcs.none { it.at == c } && layout.spawns.none { it.rect.contains(c) } &&
                layout.board?.use != c && layout.reservedPads.none { it.at == c }
            fun probe(label: String, start: Cell, end: Cell, states: Map<*, *>, key: Any) {
                // Seed only the starting cell. Both steps use real encounters, animation and rendering.
                px.setInt(game, start.x)
                py.setInt(game, start.y)
                field("fromX").setInt(game, start.x)
                field("fromY").setInt(game, start.y)
                fun alpha() = (states[key] as? Rules.OcclusionFadeState)?.alpha ?: 1f
                fun step(from: Cell, to: Cell) {
                    move.invoke(game, to.x - from.x, to.y - from.y)
                    check(px.getInt(game) == to.x && py.getInt(game) == to.y && game.world.currentMapId == id) {
                        "$label failed to move from $from to $to"
                    }
                }
                frames(4)
                check(alpha() == 1f) { "$label started faded" }
                step(start, end)
                frames(4)
                check(alpha() == Rules.OCCLUSION_MIN_ALPHA) { "$label stayed at ${alpha()} at $end" }
                capture("$label-in")
                step(end, start)
                frames(5)
                check(alpha() == 1f) { "$label failed to recover" }
                capture("$label-out")
                println("ART-02 $label $start -> $end -> $start, alpha 1 -> ${Rules.OCCLUSION_MIN_ALPHA} -> 1")
            }
            val tree = (2 until layout.h - 1).asSequence().flatMap { y ->
                (1 until layout.w - 1).asSequence().map { x -> Cell(x, y) }
            }.first { c ->
                layout.tile(c) == '#' && safe(Cell(c.x, c.y - 2)) && safe(Cell(c.x, c.y - 1))
            }
            probe("art02-$id-tree", Cell(tree.x, tree.y - 2), Cell(tree.x, tree.y - 1),
                trees, (tree.x.toLong() shl 32) or tree.y.toLong())
            treeCount++
            for (building in listOfNotNull(layout.assoc, layout.building)) {
                val door = building.door
                val (start, end) = listOf(Cell(0, 1), Cell(-1, 0), Cell(1, 0)).map { d ->
                    Cell(door.x + d.x * 2, door.y + d.y * 2) to Cell(door.x + d.x, door.y + d.y)
                }.first { safe(it.first) && safe(it.second) }
                val key = if (building == layout.assoc) "association" else id
                probe("art02-$id-eaves", start, end, roofs, key)
                roofCount++
            }
        }
        check(treeCount >= 32 && roofCount >= 7)
        println("ART-02 PASS: $treeCount maps with canopy, $roofCount eaves")
    }
}

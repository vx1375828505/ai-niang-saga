package com.aitrainer.game

import com.aitrainer.game.world.Hd2dSceneRules as ArtRules
import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Files
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.PixmapIO
import com.badlogic.gdx.graphics.glutils.FrameBuffer
import com.badlogic.gdx.utils.ScreenUtils
import java.nio.file.Files as TempFiles

/** Exercise the same game, input processor, textures and font shaders inside a virtual display. */
object SeasonSmoke {
    @JvmStatic fun main(args: Array<String>) {
        val config = Lwjgl3ApplicationConfiguration().apply {
            setWindowedMode(540,960)
            setBackBufferConfig(8,8,8,8,24,0,4)
            disableAudio(true)
            setPreferencesConfig(TempFiles.createTempDirectory("ai-saga").toString()+"/", Files.FileType.Absolute)
        }
        Lwjgl3Application(object : ApplicationAdapter() {
            private var exported = ""
            private val files = object : GamePlatform {
                override val appVersion = "1.5.0"
                override fun logError(where: String, error: Throwable?, detail: String) {
                    throw IllegalStateException(where + detail, error)
                }
                override fun exportLog() {}
                override fun writeSave(fileName: String, text: String, onDone: (Boolean,String)->Unit) {
                    exported = text
                    onDone(true,fileName)
                }
                override fun pickSave(onPicked: (String?, String?)->Unit) = onPicked(exported,null)
            }
            private var game = AiTrainerGame(files, kotlin.random.Random(20261213))
            override fun create() {
                val prefs = Gdx.app.getPreferences("ai_trainer_save")
                prefs.clear()
                prefs.putString("lang","zh-Hans").putString("name","测试员").putInteger("q",1)
                    .putString("party","doubao:8:390").putString("starter","doubao").putInteger("teamLv",8)
                    .putBoolean("music",false).flush()
                game.create()
                game.resize(540,960)
                fun draw() = game.renderFrame(.1f)
                fun tap(x: Int, y: Int) {
                    val input = Gdx.input.inputProcessor
                    check(input.touchDown(x*2,960-y*2,0,0)) { "No button at $x,$y" }
                    input.touchUp(x*2,960-y*2,0,0)
                    draw()
                }
                fun capture(name: String,height: Int=960) {
                    check(Gdx.gl.glGetError() == 0) { "Graphics failure in $name" }
                    val pixels = ScreenUtils.getFrameBufferPixels(0,0,540,height,true)
                    val frame = Pixmap(540,height,Pixmap.Format.RGBA8888)
                    frame.pixels.put(pixels)
                    frame.pixels.position(0)
                    PixmapIO.writePNG(Gdx.files.local("core/build/screens/$name.png"),frame)
                    frame.dispose()
                    println("Rendered $name")
                }
                // Record the actual renderer on review builds only. No recording code ships with the app.
                val review = System.getenv("GITHUB_EVENT_NAME")=="pull_request"
                fun sequence(name: String,frames: Int,before: (Int)->Unit = {}) {
                    for(i in 0 until frames) {
                        before(i)
                        game.renderFrame(1f/24)
                        if(review && name.startsWith("spell-")) capture("clip-$name-"+i.toString().padStart(3,'0'))
                    }
                }
                fun tall(name: String) {
                    val fb=FrameBuffer(Pixmap.Format.RGBA8888,540,1200,true)
                    fb.begin()
                    game.resize(540,1200)
                    game.renderFrame(0f)
                    capture(name,1200)
                    fb.end()
                    fb.dispose()
                    game.resize(540,960)
                }
                draw()
                check(game.readyArt) { "Missing actor or outline shader" }
                val city=City()
                city.center(14.25f,18.75f)
                for(x in 0 until Story.W) for(y in 0 until Story.H)
                    check(city.at(city.x(x.toFloat(),y.toFloat()),city.y(x.toFloat(),y.toFloat()))==Campaign.Cell(x,y))
                capture("01-title")
                // Walk through all 4 interactive onboarding guide pages from the title button.
                tap(230,351)
                tap(135,246)
                capture("30-intro-p0")
                tap(135,39)
                tap(77,246)
                tap(193,246)
                capture("31-intro-p1")
                tap(188,39)
                tap(135,246)
                tap(188,39)
                tap(188,39)
                tap(125,40)
                repeat(4) { draw() }
                capture("20-standard")
                tap(130,24)
                repeat(4) { draw() }
                capture("21-deep")
                tap(130,24)
                repeat(4) { draw() }
                capture("22-max")
                tap(130,24)
                repeat(4) { draw() }
                capture("24-quick")
                tap(191,58)
                repeat(3) { draw() }
                capture("23-art")
                val roster = Market(Gdx.files.internal("content/market.json").readString())
                    .profiles.filterValues { it.skills.isNotEmpty() }.keys.sortedBy { if (it=="gpt") "" else it }
                check(roster.size == 29)
                val featured = setOf("gpt","doubao","qianwen","deepseek","kimi","claude","gemini","suno","grok")
                for (i in 1..roster.size) {
                    tap(236,152)
                    val actor = roster[i % roster.size]
                    if (actor in featured) sequence("spell-$actor",32) else repeat(6) { draw() }
                    check(Gdx.gl.glGetError() == 0)
                }
                tap(52,120)
                sequence("spell-front",20)
                tap(178,120)
                sequence("spell-paint",20)
                tap(220,23)
                tap(130,85)
                capture("02-map")
                tall("29-long-map")
                // Verify T39 weather/day-night overlay (night storm + bolt, wind, rain, indoor shelter) and restore clear day.
                game.setWeatherForSmoke(com.aitrainer.game.world.WeatherState(com.aitrainer.game.world.WeatherKind.STORM, com.aitrainer.game.world.DayPhase.NIGHT), triggerBolt = true)
                draw()
                capture("39-weather-night-storm")
                check(game.currentWeatherVisuals(inInterior = true).indoorSheltered)
                game.setWeatherForSmoke(com.aitrainer.game.world.WeatherState(com.aitrainer.game.world.WeatherKind.WIND, com.aitrainer.game.world.DayPhase.DAY))
                draw()
                check(com.badlogic.gdx.Gdx.gl.glGetError() == 0) { "GL error during wind draw" }
                game.setWeatherForSmoke(com.aitrainer.game.world.WeatherState(com.aitrainer.game.world.WeatherKind.RAIN, com.aitrainer.game.world.DayPhase.NIGHT))
                draw()
                check(com.badlogic.gdx.Gdx.gl.glGetError() == 0) { "GL error during night rain draw" }
                game.setWeatherForSmoke(com.aitrainer.game.world.WeatherState())
                draw()
                fun tapBtn(label: String) {
                    val btn = game.availableControls().firstOrNull { it.label == label }
                        ?: error("Missing button $label among ${game.availableControls().map { it.label }}")
                    val r = btn.rect
                    tap((r.x + r.width / 2f).toInt(), (r.y + r.height / 2f).toInt())
                }
                // Verify 32-map radial world tree, Central Plaza Boss leaderboard, locked building interior, and Dungeon gate.
                tap(225,373)
                val firstChip = game.availableControls().first { it.rect.y == 90f && it.label.isNotEmpty() }
                tap((firstChip.rect.x + firstChip.rect.width / 2f).toInt(), (firstChip.rect.y + firstChip.rect.height / 2f).toInt())
                capture("35-world-tree")
                tap(73,28)
                capture("36-plaza-board")
                tap(135,315)
                check(game.availableControls().none { it.label == I18n.t("scene.enterBoss") })
                capture("37-boss-interior")
                tap(135,37)
                if (game.availableControls().none { it.label == I18n.t("world.goDungeon") }) {
                    val sub = game.availableControls().firstOrNull { it.rect.y == 90f && it.label.isNotEmpty() }
                    if (sub != null) tap((sub.rect.x + sub.rect.width / 2f).toInt(), (sub.rect.y + sub.rect.height / 2f).toInt())
                }
                if (game.availableControls().none { it.label == I18n.t("world.goDungeon") }) {
                    tap(135,312)
                    val chips = game.availableControls().filter { it.rect.y == 90f && it.label.isNotEmpty() }
                    for (c in chips) {
                        tap((c.rect.x + c.rect.width / 2f).toInt(), (c.rect.y + c.rect.height / 2f).toInt())
                        val leaf = game.availableControls().firstOrNull { it.rect.y == 90f && it.label.isNotEmpty() }
                        if (leaf != null) tap((leaf.rect.x + leaf.rect.width / 2f).toInt(), (leaf.rect.y + leaf.rect.height / 2f).toInt())
                        if (game.availableControls().any { it.label == I18n.t("world.goDungeon") }) break
                        tap(135,312)
                    }
                }
                tapBtn(I18n.t("world.goDungeon"))
                capture("38-dungeon-gate")
                tapBtn(I18n.t("btn.back"))
                tap(225,373)
                tap(135,312)
                tap(197,67)
                tap(111,244)
                draw()
                tap(159,254)
                draw()
                tap(134,29)
                capture("28-team")
                tap(135,85)
                tap(247,466)
                tap(219,277)
                check(prefs.getBoolean("effects") && !prefs.getBoolean("music"))
                // No slider was moved before this first settings save.
                check(prefs.getFloat("musicVolume") == .5f && prefs.getFloat("effectsVolume") == 1f)
                tap(84,331)
                tap(135,240)
                check(kotlin.math.abs(prefs.getFloat("musicVolume") - 52f/206f) < .001f)
                check(prefs.getFloat("effectsVolume") == .5f)
                val pointer = Gdx.input.inputProcessor
                check(pointer.touchDown(64,298,0,0))
                check(pointer.touchDragged(270,298,0))
                pointer.touchUp(270,298,0,0)
                check(kotlin.math.abs(prefs.getFloat("musicVolume") - .5f) < .001f)
                tap(244,240)
                check(prefs.getFloat("effectsVolume") == 1f)
                tap(80,83)
                tap(201,83)
                check(!prefs.getBoolean("soft") && !prefs.getBoolean("motion"))
                tap(80,83)
                tap(201,83)
                check(prefs.getBoolean("soft") && prefs.getBoolean("motion"))
                capture("19-settings")
                tap(70,157)
                check(SaveFile.parse(exported) is SaveFile.Result.Ok)
                tap(200,157)
                check(prefs.getInteger("q") == 1)
                tap(29,32)
                capture("03-roster")
                tap(52,330)
                capture("04-profile")
                check(pointer.touchDown(30,260,0,0))
                sequence("gallery",68) { i ->
                    val u=((i-6)/54f).coerceIn(0f,1f)
                    val drag=(480f*u*u*(3-2*u)).toInt()
                    check(pointer.touchDragged(30+drag,260,0))
                }
                pointer.touchUp(510,260,0,0)
                check(game.galleryPose==3)
                check(pointer.touchDown(140,260,0,0))
                check(pointer.touchDragged(310,260,0))
                pointer.touchUp(310,260,0,0)
                draw()
                check(game.galleryPose==0)
                tap(135,350)
                tap(135,350)
                check(game.galleryPose==2)
                capture("27-cast-pose")
                tap(60,59)
                repeat(4) { draw() }
                capture("05-demo")
                tap(220,23)
                tap(190,61)
                tap(205,404)
                capture("06-season")
                check(!Gdx.input.inputProcessor.touchDown(246,250,0,0))
                tap(120,404)
                capture("08-wild")
                tap(130,31)
                tap(213,417)
                sequence("city",67)
                repeat(70) { draw() }
                capture("09-venue")
                tap(110,123)
                game.availableControls().firstOrNull { it.label == I18n.t("ticket.confirm") }?.let { btn ->
                    tap((btn.rect.x + btn.rect.width * 0.5f).toInt(), (btn.rect.y + btn.rect.height * 0.5f).toInt())
                }
                while (game.availableControls().any { it.label == I18n.t("btn.next") }) tap(140,70)
                repeat(18) { draw() }
                capture("10-duel")
                tap(50,40)
                capture("11-quote")
                tap(112,80)
                capture("12-tactics")
                check(prefs.getString("ledger","").isEmpty())
                tap(130,32)
                tap(112,80)
                tap(110,126)
                sequence("cast",10)
                capture("13-cast")
                check(prefs.getString("ledger","").startsWith("doubao:"))
                sequence("hit",56) { i ->
                    if (i == 11) capture("31-contact")
                    if (i == 37) capture("32-reply")
                }
                tap(50,122)
                capture("14-moves")
                tall("30-long-duel")
                tap(195,58)
                capture("25-book")
                val ledger = prefs.getString("ledger")
                tap(70,128)
                repeat(3) { draw() }
                check(ledger != prefs.getString("ledger"))
                capture("26-throw")
                game.dispose()
                // A completed legacy save unlocks all matches with no medals claimed yet.
                prefs.putInteger("q",9).putInteger("teamLv",24)
                    .putInteger("total",1_000_000)
                    .putString("ledger","doubao:1000000000000000")
                    .putString("party","doubao:24:790|kimi:24:850|gpt:24:1000").flush()
                game = AiTrainerGame(battleRandom = kotlin.random.Random(20261213))
                game.create()
                game.resize(540,960)
                draw()
                tap(130,85)
                // Verify 26-boss Plaza Leaderboard + Boss Hall + weak-squad force-fight warning.
                tap(159,373)
                capture("36-plaza-board")
                tap(135,363)
                capture("37-boss-interior")
                val replayBtn = game.availableControls().firstOrNull { it.label == I18n.t("world.replay") }
                check(replayBtn != null) { "Expected replay button in Boss Hall for high-budget save" }
                tap((replayBtn.rect.x + replayBtn.rect.width / 2).toInt(), (replayBtn.rect.y + replayBtn.rect.height / 2).toInt())
                val forceBtn = game.availableControls().firstOrNull { it.label == I18n.t("aiboss.forceFight") }
                check(forceBtn != null) { "Expected weak-squad warning dialog before fighting top Boss" }
                capture("40-company-boss-warn")
                val trainBtn = game.availableControls().first { it.label == I18n.t("aiboss.trainMore") }
                tap((trainBtn.rect.x + trainBtn.rect.width / 2).toInt(), (trainBtn.rect.y + trainBtn.rect.height / 2).toInt())
                tap(197,82)
                tap(213,417)
                capture("15-season")
                tap(123,355)
                capture("07-challenge")
                tap(130,106)
                tap(60,80)
                capture("16-switch")
                tap(197,120)
                tap(200,78)
                tap(29,32)
                repeat(4) { tap(216,29) }
                capture("17-last-page")
                // Drive a full season by touching actual UI controls. Name and Boss-gate spend budget are pre-filled.
                game.dispose()
                prefs.clear()
                prefs.putString("lang","zh-Hans").putString("name","路测员").putBoolean("music",false)
                    .putBoolean("speed",true).putInteger("total",1_000_000)
                    .putString("ledger","doubao:1000000000000000").flush()
                game = AiTrainerGame(battleRandom = kotlin.random.Random(20261213))
                game.create()
                game.resize(540,960)
                draw()
                tap(130,85)
                val bossFrames=mutableSetOf<String>()
                var fights = 0
                var frames = 0
                val t = { key: String -> I18n.t(key) }
                while (frames++ < 4500) {
                    // 新手战 ChatGPT 保持原版 AiBosses 调优；其余主线测试仅用一键攻击的自动脚本，不切换不防大招，因此跳过高难强化验证流程。
                    com.aitrainer.game.world.BossTuning.enabled = prefs.getInteger("q",0) <= 1
                    val controls = game.availableControls()
                    if (controls.isEmpty()) {
                        draw()
                        val boss=game.activeBossPose
                        if(boss!=null && bossFrames.add(boss)) capture("boss-$boss")
                        continue
                    }
                    val byTitle = controls.associateBy { it.label }
                    if (t("guide.SEASON") in byTitle && t("btn.back") in byTitle && prefs.getInteger("q",0) == 9) break
                    val decision = listOf("aiboss.forceFight","ticket.confirm","btn.next","scene.enter","scene.enterBoss","world.enterDungeon",
                        "story.join.opt.doubao","side.no","guide.go","btn.fight").firstNotNullOfOrNull { byTitle[t(it)] }
                        ?: controls.firstOrNull { it.label.contains('\n') && it.rect.width == 238f }
                        ?: controls.firstOrNull { it.label in listOf(t("effort.1"),t("effort.2")) }
                        ?: controls.firstOrNull { it.style == 2 && it.label.contains('\n') }
                        ?: error("No action: ${byTitle.keys} chapter ${prefs.getInteger("q",0)}")
                    if (decision.rect.width == 238f && decision.label.contains('\n')) fights++
                    val r = decision.rect
                    tap((r.x+r.width/2).toInt(),(r.y+r.height/2).toInt())
                }
                check(frames < 4500 && prefs.getInteger("q",0) == 9 && fights >= 8) { "frames=$frames chapter=${prefs.getInteger("q",0)} fights=$fights" }
                check(prefs.getString("party","").split('|').size == 6)
                capture("18-complete")
                println("Completed nine chapters with $fights main duels")
                // Test real company boss fight (Meta) with full AiBosses tuning and 20% capital awakening banner.
                com.aitrainer.game.world.BossTuning.enabled = true
                fun press(labelKey: String): Boolean {
                    val btn = game.availableControls().firstOrNull { it.label == t(labelKey) } ?: return false
                    tap((btn.rect.x + btn.rect.width / 2).toInt(), (btn.rect.y + btn.rect.height / 2).toInt())
                    return true
                }
                check(press("btn.back")) { "Expected back button on Season Guide" }
                check(press("world.boardBtn")) { "Expected Leaderboard button on Plaza" }
                tap(135, 315) // Row 1: Mark Zuckerberg (Meta)
                check(press("scene.enterBoss")) { "Expected Challenge button in Meta Boss Hall" }
                if (press("aiboss.forceFight")) check(press("ticket.confirm")) { "Expected ticket confirmation after force fight" }
                else check(press("ticket.confirm")) { "Expected ticket confirmation for Meta" }
                var waitIntro = 0
                while (game.availableControls().isEmpty() && waitIntro++ < 40) draw()
                check(game.smokeShowFired(EnergyMappings.BossShowKind.INTRO))
                var capTurns = 0
                while (!game.smokeCapitalAwakened && capTurns++ < 5) {
                    game.smokeSetFoeHpPct(if (capTurns == 1) 24 else 19)
                    if (!press("btn.fight")) break
                    while (game.availableControls().any { it.label in listOf(t("effort.1"), t("effort.2"), t("effort.3")) }) {
                        val effBtn = game.availableControls().first { it.label in listOf(t("effort.1"), t("effort.2"), t("effort.3")) }
                        tap((effBtn.rect.x + effBtn.rect.width / 2).toInt(), (effBtn.rect.y + effBtn.rect.height / 2).toInt())
                    }
                    val moveBtn = game.availableControls().filter { it.label.contains('\n') && it.rect.width == 116f }.getOrNull(1)
                        ?: game.availableControls().first { it.label.contains('\n') && it.rect.width == 116f }
                    tap((moveBtn.rect.x + moveBtn.rect.width / 2).toInt(), (moveBtn.rect.y + moveBtn.rect.height / 2).toInt())
                    var anim = 0
                    while (game.availableControls().isEmpty() && anim++ < 80) {
                        draw()
                        if (game.smokeCapitalAwakened) break
                    }
                }
                check(game.smokeCapitalAwakened) { "Expected 20% capital awakening banner during company boss battle" }
                capture("41-boss-capital-battle")
                check(game.smokeShowFired(EnergyMappings.BossShowKind.PHASE2))
                // T72 wrap-up: verify retreat from Boss battle heals injured party to full,
                // increments bossLosses separately, and re-entering Boss starts fresh (not awakened).
                var waitRun = 0
                while (game.availableControls().isEmpty() && waitRun++ < 120) draw()
                if (game.availableControls().none { it.label == t("btn.run") }) press("btn.back")
                check(press("btn.run")) { "Expected retreat button in Meta battle" }
                draw()
                val fullHpById = prefs.getString("party", "").split('|')
                    .map { it.split(':') }
                    .filter { it.size == 3 }
                    .associate { it[0] to it[2].toInt() }
                check(fullHpById.isNotEmpty() && fullHpById.values.all { it > 1 }) { "Expected full HP after first Meta retreat: $fullHpById" }
                val worldAfterFirst = com.aitrainer.game.world.WorldState.decode(prefs.getString("world", ""), prefs.getInteger("q", 0))
                check(worldAfterFirst.losses("meta") == 1) { "Expected meta losses=1 after first retreat, got ${worldAfterFirst.losses("meta")}" }
                val savedBeaten = worldAfterFirst.beaten
                val savedLedger = prefs.getString("ledger", "")
                // Reload with every party member injured to hp=1 while keeping existing save data.
                val injuredParty = fullHpById.entries.joinToString("|") { "${it.key}:${prefs.getInteger("teamLv", 24)}:1" }
                game.dispose()
                prefs.putString("party", injuredParty).flush()
                game = AiTrainerGame(battleRandom = kotlin.random.Random(20261213))
                game.create()
                game.resize(540, 960)
                draw()
                tap(130, 85)
                check(press("world.boardBtn")) { "Expected Leaderboard button after injured reload" }
                tap(135, 315) // Row 1: Mark Zuckerberg (Meta)
                check(press("scene.enterBoss")) { "Expected Challenge button in Meta Boss Hall on re-entry" }
                if (press("aiboss.forceFight")) check(press("ticket.confirm")) { "Expected ticket confirmation after force fight on re-entry" }
                else check(press("ticket.confirm")) { "Expected ticket confirmation for Meta on re-entry" }
                var waitReentry = 0
                while (game.availableControls().isEmpty() && waitReentry++ < 60) draw()
                check(!game.smokeCapitalAwakened) { "Expected Meta re-entry to reset awakening/HP state" }
                check(press("btn.run")) { "Expected retreat button on Meta re-entry" }
                draw()
                val healedHpById = prefs.getString("party", "").split('|')
                    .map { it.split(':') }
                    .filter { it.size == 3 }
                    .associate { it[0] to it[2].toInt() }
                check(healedHpById == fullHpById) { "Expected injured party healed to full $fullHpById, got $healedHpById" }
                val worldAfterSecond = com.aitrainer.game.world.WorldState.decode(prefs.getString("world", ""), prefs.getInteger("q", 0))
                check(worldAfterSecond.losses("meta") == 2) { "Expected meta losses=2 after second retreat, got ${worldAfterSecond.losses("meta")}" }
                check(worldAfterSecond.beaten.containsAll(savedBeaten)) { "Expected beaten buildings preserved across reload" }
                check(prefs.getString("ledger", "") == savedLedger && savedLedger.startsWith("doubao:")) { "Expected personal ledger preserved across reload" }
                capture("42-t72-retreat-healed")
                check(!game.smokeShowFired(EnergyMappings.BossShowKind.INTRO))
                println("T72 PASS: injured party healed to full on Boss retreat, Boss re-entry reset, meta losses=2, beaten & ledger preserved")
                Art02Smoke.assets()
                // ART-02: real GL uploads and draws across the actor LRU boundary.
                val renderer = com.aitrainer.game.world.WorldMapRenderer()
                val sprites = com.badlogic.gdx.graphics.g2d.SpriteBatch()
                try {
                    for (id in listOf("trainer","claude","gemini","deepseek","doubao","kimi","qianwen","gpt","trainer")) {
                        Gdx.gl.glClear(com.badlogic.gdx.graphics.GL20.GL_COLOR_BUFFER_BIT)
                        for (dir in com.aitrainer.game.world.Hd2dSceneRules.FacingDir.values()) {
                            for (frame in 0..5) {
                                sprites.begin()
                                val drawn = renderer.drawHd2dActor(sprites, id, dir, frame,
                                    45f + frame * 90f, 25f + dir.ordinal * 220f, 126f)
                                sprites.end()
                                check(drawn) { "Missing ART-02 sprite $id $dir $frame" }
                            }
                        }
                        capture("art02-$id")
                    }
                    Art02Smoke.reviewReactions(sprites) { capture(it) }
                    Art02Smoke.previewBatch8(sprites) { capture(it) }
                    // Exercise the actual resolver and GPU loader. Compare with the expected
                    // cached texture so a plaza fallback cannot count as a passing branch.
                    val branches = listOf("openai", "opensource", "frontier", "compute", "cn_bigtech", "cn_startup", "creative", "devtools")
                    val bosses = listOf("launch", "hq", "datacenter", "valley", "xhq", "exchange")
                    val hidden = ArtRules.stepOcclusionFade(ArtRules.OcclusionFadeState(), true, 0.2f)
                    check(hidden.alpha == ArtRules.OCCLUSION_MIN_ALPHA)
                    check(ArtRules.stepOcclusionFade(hidden, false, 0.05f).alpha == hidden.alpha)
                    check(ArtRules.stepOcclusionFade(hidden, false, 0.4f).alpha == 1f)
                    fun drawProp(paths: List<String>, expected: String, col: Int, row: Int, wide: Boolean) {
                        val tex = checkNotNull(renderer.loadFirstHd2dProp(paths)) { expected }
                        check(tex === renderer.loadFirstHd2dProp(listOf(expected))) { "Fallback for $expected" }
                        check(tex.height == 512 && tex.width == (if (wide) 1024 else 512))
                        val w = if (wide) 166f else 96f
                        sprites.begin()
                        sprites.setColor(1f, 1f, 1f, if (col == 2) hidden.alpha else 1f)
                        sprites.draw(tex, 90f + col * 180f - w / 2, 840f - row * 116f, w, if (wide) 83f else 96f)
                        sprites.end()
                    }
                    Gdx.gl.glClear(com.badlogic.gdx.graphics.GL20.GL_COLOR_BUFFER_BIT)
                    branches.forEachIndexed { i, branch ->
                        val prefix = "art/world/hd2d/branches/$branch/"
                        drawProp(ArtRules.treeTrunkCandidates("sample", branch), prefix + "tree_trunk.png", 0, i, false)
                        drawProp(ArtRules.treeCanopyCandidates("sample", branch), prefix + "tree_canopy.png", 1, i, false)
                        drawProp(ArtRules.buildingEavesCandidates("sample", "sample", branch), prefix + "eaves.png", 2, i, true)
                    }
                    capture("art02-branches")
                    Gdx.gl.glClear(com.badlogic.gdx.graphics.GL20.GL_COLOR_BUFFER_BIT)
                    bosses.forEachIndexed { i, id ->
                        for (col in listOf(0, 2)) {
                            drawProp(ArtRules.buildingEavesCandidates(id, id, "openai"),
                                "art/world/hd2d/buildings/$id/eaves.png", col, i, true)
                        }
                    }
                    capture("art02-boss-eaves")
                    println("ART-02: 30 P1 textures verified with priority and fade checks")
                } finally {
                    sprites.dispose()
                    renderer.dispose()
                }
                // Invoke the production travel handler without introducing a game shortcut.
                val travel = AiTrainerGame::class.java.getDeclaredMethod("travelToNode", String::class.java)
                    .apply { isAccessible = true }
                for (target in listOf("plaza", "launch", "plaza")) {
                    travel.invoke(game, target)
                    draw()
                    check(game.world.currentMapId == target)
                    val saved = com.aitrainer.game.world.WorldState.decode(prefs.getString("world", ""), prefs.getInteger("q", 0))
                    check(saved.currentMapId == target && saved.mapX == game.world.mapX && saved.mapY == game.world.mapY)
                    capture("art02-map-$target")
                    if (target == "launch") {
                        game.dispose()
                        game = AiTrainerGame(files, kotlin.random.Random(20261213))
                        game.create()
                        game.resize(540,960)
                        draw()
                        tap(130,85)
                        check(game.world.currentMapId == target) { "Map lost after reload" }
                    }
                }
                val retreatAt = Art02Smoke.encounter(game, ::press) { capture(it) }
                val afterRetreat = com.aitrainer.game.world.WorldState.decode(
                    prefs.getString("world", ""), prefs.getInteger("q", 0))
                check(afterRetreat.currentMapId == "plaza" &&
                    afterRetreat.mapX == retreatAt.x && afterRetreat.mapY == retreatAt.y)
                game.dispose()
                game = AiTrainerGame(files, kotlin.random.Random(20261213))
                game.create()
                game.resize(540, 960)
                draw()
                tap(130, 85)
                repeat(3) { draw() }
                check(game.world.currentMapId == "plaza" && game.world.mapX == retreatAt.x &&
                    game.world.mapY == retreatAt.y && !game.world.inInterior)
                capture("art02-wild-6-reload")
                println("ART-02 PASS: wild battle, retreat and reload at $retreatAt")
                Art02Smoke.maps(game, { travel.invoke(game, it) }, { capture(it) })
                println("ART-02 PASS: GL walk cycles, map round trip and saved map reload")
                Gdx.app.exit()
            }
            override fun dispose() = game.dispose()
        },config)
    }
}

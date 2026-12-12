package com.aitrainer.game

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Files
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.PixmapIO
import com.badlogic.gdx.utils.ScreenUtils
import java.nio.file.Files as TempFiles

/** Exercise the same game, input processor, textures and font shaders inside a virtual display. */
object SeasonSmoke {
    @JvmStatic fun main(args: Array<String>) {
        val config = Lwjgl3ApplicationConfiguration().apply {
            setWindowedMode(540,960)
            disableAudio(true)
            setPreferencesConfig(TempFiles.createTempDirectory("ai-saga").toString()+"/", Files.FileType.Absolute)
        }
        Lwjgl3Application(object : ApplicationAdapter() {
            private val game = AiTrainerGame()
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
                fun capture(name: String) {
                    check(Gdx.gl.glGetError() == 0) { "Graphics failure in $name" }
                    val pixels = ScreenUtils.getFrameBufferPixels(0,0,540,960,true)
                    val frame = Pixmap(540,960,Pixmap.Format.RGBA8888)
                    frame.pixels.put(pixels)
                    frame.pixels.position(0)
                    PixmapIO.writePNG(Gdx.files.local("core/build/screens/$name.png"),frame)
                    frame.dispose()
                    println("Rendered $name")
                }
                draw()
                capture("01-title")
                tap(130,85)
                capture("02-map")
                tap(135,165)
                capture("03-roster")
                tap(52,330)
                capture("04-profile")
                tap(60,59)
                repeat(4) { draw() }
                capture("05-demo")
                tap(220,23)
                tap(190,61)
                tap(205,404)
                capture("06-season")
                tap(123,355)
                capture("07-challenge")
                tap(130,55)
                tap(120,404)
                capture("08-wild")
                tap(130,31)
                tap(51,165)
                repeat(70) { draw() }
                capture("09-venue")
                tap(110,123)
                repeat(3) { tap(140,70) }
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
                repeat(4) { draw() }
                capture("13-cast")
                check(prefs.getString("ledger","").startsWith("doubao:"))
                repeat(24) { draw() }
                tap(50,122)
                capture("14-moves")
                Gdx.app.exit()
            }
            override fun dispose() = game.dispose()
        },config)
    }
}

package com.aitrainer.game

import com.badlogic.gdx.ApplicationListener
import java.io.File

/** Opt-in only on the debug emulator. Measure callback starts before the game clamps deltaTime. */
internal fun withFrameProbe(game: AiTrainerGame, files: File): ApplicationListener {
    if (!File(files, "art02-frames").isFile) return game
    return object : ApplicationListener by game {
        override fun render() {
            val start = System.nanoTime()
            game.render()
            android.util.Log.i("Art02Frames", "frame $start ${System.nanoTime() - start}")
        }
    }
}

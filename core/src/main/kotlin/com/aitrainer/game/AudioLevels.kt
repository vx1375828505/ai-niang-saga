package com.aitrainer.game

import kotlin.math.pow

/** Saved preferences are slider positions. Share the music taper with the opening movie. */
object AudioLevels {
    const val MUSIC_DEFAULT = .5f
    const val EFFECTS_DEFAULT = 1f

    // The theme is continuous and already mastered. At midpoint it needs about
    // 13.5 dB attenuation to match the default nine-cast reference mix.
    fun musicGain(position: Float) = position.coerceIn(0f,1f).pow(2.25f)
}

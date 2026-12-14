package com.aitrainer.game

import kotlin.math.PI
import kotlin.math.sin

/** Presentation-only timeline. The contact and game clock are never changed here. */
internal enum class CastPose(val key: Int, val lean: Float) {
    READY(0,0f), GATHER(1,0f), LIFT(1,-.075f), EXTEND(2,-.078f),
    RELEASE(2,0f), RECOVER(1,.067f);

    companion object {
        fun at(t: Float) = when {
            t >= .93f -> READY
            t < .095f -> GATHER
            t < .17f -> LIFT
            t < .24f -> EXTEND
            t < .75f -> RELEASE
            t < .86f -> RECOVER
            else -> GATHER
        }
    }

    // A strip mesh bends the sleeve and torso, not the whole portrait. The face and
    // feet keep their registration across all six frames.
    fun bend(y: Float): Float {
        if (lean == 0f || y <= .08f || y >= .84f) return 0f
        val u = (y-.08f)/.76f
        val curve = sin(u*PI.toFloat())
        return lean*curve*curve
    }
}

internal object CastParticles {
    data class Mote(val u: Float, val dy: Float, val size: Float, val alpha: Float, val angle: Float)

    fun trail(t: Float, age: Float, lane: Int, u: Float, dy: Float, size: Float, salt: Int): Mote {
        val jitter = salt.and(7)*.34f
        val wave = sin(t*66f+lane*2.1f+jitter)
        val side = if(lane % 2 == 0) 1 else -1
        val scale = (size*.14f).coerceIn(3f,11f)
        val fade = (1f-age).coerceIn(0f,1f)
        return Mote(u+(.015f+.044f*age)*wave,
            dy+side*(2.5f+scale*age)*(.69f+.31f*wave)-4f*age,
            1.1f+(1f-age)*.95f+(lane%3)*.43f,
            fade*fade, 28f+lane*43f+t*140f)
    }

    fun burst(age: Float, lane: Int, center: Float, salt: Int): Mote {
        val angle = lane*2.39996f+salt.and(15)*.37f
        val distance = (1f-(1f-age)*(1f-age))*(.12f+(lane%5)*.063f)
        val dy = sin(angle)*(4f+51f*distance)-9f*age*age
        val alpha = sin(PI.toFloat()*(age+.065f).coerceAtMost(1f))
        return Mote(center+kotlin.math.cos(angle)*distance,dy,
            1.05f+(lane%4)*.58f,alpha*(1f-age*.55f),angle*57.29578f)
    }
}

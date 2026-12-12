package com.aitrainer.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import kotlin.math.*

/** One cast at a time. Contact precedes recovery, even when the hit ends the battle. */
class SkillFx(val move: Market.Move, val tint: Color, val enemy: Boolean, val damage: Int,
              val impact: () -> Unit, val finish: () -> Unit) {
    var time = 0f
    val dir = if (enemy) -1f else 1f
    val source = if (enemy) 196f else 74f
    val target = if (enemy) 74f else 196f
    val hit get() = ((time - .62f) / .38f).coerceIn(0f, 1f)
    fun advance(dt: Float): Boolean {
        val before = time
        time = min(1f, time + dt / .92f)
        if (before < .62f && time >= .62f) impact()
        return time >= 1f
    }

    fun offset(isEnemy: Boolean): Float {
        if (enemy != isEnemy) return if (damage == 0) 0f else dir * 7f * sin(hit * 6f) * (1f - hit)
        val reach = when (move.fx) { "cut" -> 24f; "burst", "frame" -> 12f; else -> 6f }
        return dir * (reach * sin(((time - .22f) / .54f).coerceIn(0f, 1f) * PI.toFloat()) -
            5f * sin(min(time / .28f, 1f) * PI.toFloat()))
    }

    fun draw(s: ShapeRenderer) {
        val t = time
        val flight = ((t - .23f) / .39f).coerceIn(0f, 1f)
        val u = flight * flight * (3f - 2f * flight)
        val y0 = if (enemy) 358f else 312f
        val dx = target - source
        val dy = dir * 46f
        val x = source + dx * u
        val arc = (move.variant % 7 - 3) * 5f
        val y = y0 + dy * u + arc * sin(u * 3.141593f)
        val fade = min(1f, t * 9f) * (1f - hit)
        val r = 6f + 9f * min(1f, t * 4f) + 16f * hit
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        s.begin(ShapeRenderer.ShapeType.Filled)
        fun ink(a: Float) = s.setColor(tint.r, tint.g, tint.b, a * fade)
        fun light() = s.setColor(1f, 1f, 1f, fade)
        fun ring(cx: Float, cy: Float, size: Float, n: Int, rot: Float) {
            for (i in 0 until n) {
                val a = rot + 6.283185f * i / n
                val b = rot + 6.283185f * (i + 1) / n
                s.rectLine(cx + size*cos(a), cy + size*sin(a), cx + size*cos(b), cy + size*sin(b), 1.15f)
            }
        }
        for (i in 1..5) {
            ink(.095f)
            s.circle(x, y, r * (.45f + i * .17f), 32)
        }
        ink(.8f)
        ring(source, y0, 18f + sin(t*7f)*4f, 6, t*4f)
        // Each spell gets a stable constellation, trajectory and wake.
        val count = 3 + move.variant % 6
        for (i in 0 until count) {
            val angle = i * 6.283185f / count + t * (3 + move.variant % 9)
            val radius = (1f - min(1f, t / .32f)) * 21f + 7f
            ink(.85f)
            s.circle(source + radius*cos(angle), y0 + radius*sin(angle), 1.35f, 10)
        }
        if (flight > 0f && hit < 1f) {
            for (i in 1..12) {
                val v = max(0f, u - i * .028f)
                val wave = sin(v * 3.141593f) * arc
                val spread = sin(i * .63f + 8f*t) * (move.variant % 5 + 2)
                ink((13-i)/17f)
                s.circle(source + dx*v, y0 + dy*v + wave + spread, (13-i)*.24f, 10)
            }
            ink(.42f)
            s.rectLine(source, y0, x, y, 3f)
            light()
            s.rectLine(source, y0, x, y, .7f)
        }
        ink(1f)
        when (move.fx) {
            "mesh", "prism" -> {
                // Rotate a wire cage in depth. Draw the far ring before the near edges.
                val sides = if (move.fx == "mesh") 4 else 3
                val angle = t * 5f
                fun vx(i: Int) = x + cos(angle + 6.283185f * i / sides) * r
                fun vy(i: Int, h: Float) = y + h * r + sin(angle + 6.283185f * i / sides) * r * .36f
                for (i in 0 until sides) {
                    if (t * 32f < i) continue
                    ink(.36f)
                    s.triangle(vx(i), vy(i,-.7f), vx(i+1), vy(i+1,-.7f), vx(i), vy(i,.7f))
                    ink(1f)
                    s.rectLine(vx(i), vy(i,-.7f), vx(i), vy(i,.7f), 1.3f)
                    for (j in -1..1) {
                        val h = j*.7f
                        s.rectLine(vx(i),vy(i,h),vx(i+1),vy(i+1,h), if (j == 0) .65f else 1.4f)
                    }
                    light()
                    s.circle(vx(i),vy(i,.7f),1.8f,10)
                    s.circle(vx(i),vy(i,-.7f),1.8f,10)
                }
            }
            "plan" -> {
                // Critical path fans into parallel tasks and rejoins at delivery.
                for (i in -2..2) {
                    val ty = y + i*8f
                    val ready = t > (i+2)*.065f
                    ink(if (ready) 1f else .25f)
                    s.rectLine(x-r*1.5f,y,x-r*.65f,ty,1.2f)
                    s.rectLine(x+r*.65f,ty,x+r*1.5f,y,1.2f)
                    s.rect(x-r*.65f,ty-2.6f,r*1.3f,5.2f)
                    light()
                    s.rect(x-r*.6f,ty-1f,r*1.2f*((t-.05f*(i+2))*3f).coerceIn(0f,1f),2f)
                }
            }
            "frame" -> {
                s.rectLine(x-r, y+r*.5f, x+r, y+r*.5f, 2f)
                ring(x, y, r*1.35f, 4, .7854f)
                light()
                for (i in 0..2) s.rect(x-r*.7f, y+r*.2f-i*4f, r*(1.2f-.25f*i), 1.5f)
            }
            "wave" -> for (i in -7..7) {
                val h = 2f + abs(sin(t*19f + i*.67f)) * (r - abs(i))
                s.rect(x+i*3f, y-h, 1.7f, 2*h)
            }
            "pages" -> for (i in -2..2) {
                val px = x + i*7f
                val py = y + sin(i + t*11f)*5f
                ink(.8f)
                s.rect(px-5f, py-8f, 10f, 16f)
                light()
                for (j in 0..2) s.rect(px-3f, py+j*3f, 6f, .9f)
            }
            "cut" -> for (i in -1..1) {
                s.rectLine(x-r+i*5f, y-r, x+r+i*5f, y+r, if (i==0) 4f else 1.5f)
            }
            "seal" -> {
                ring(x,y,r,8,t*2f)
                light()
                ring(x,y,r*.7f,4,-t*4f)
            }
            "orbit" -> for (j in 0..2) {
                ring(x,y,r+j*3f,32,0f)
                val a = t*10f+j*2.094f
                s.circle(x+(r+j*3)*cos(a),y+(r+j*3)*sin(a),2.6f,12)
            }
            "node" -> {
                ring(x,y,r,6,t*4f)
                for (i in 0..5) {
                    val a = t*4f+i*1.0472f
                    val nx=x+r*cos(a); val ny=y+r*sin(a)
                    s.rectLine(x,y,nx,ny,1f)
                    light()
                    s.circle(nx,ny,2.4f,12)
                }
            }
            else -> for (i in 0 until if (move.fx == "star") 5 else 12) {
                val a = i * 6.283185f / (if (move.fx == "star") 5 else 12) + t*5f
                s.triangle(x-4*sin(a),y+4*cos(a),x+4*sin(a),y-4*cos(a),x+r*1.5f*cos(a),y+r*1.5f*sin(a))
            }
        }
        light()
        s.circle(x,y,2.5f,12)
        if (hit > 0f) {
            ink(.92f)
            ring(x,y,5f+hit*34f,32,0f)
            for (i in 0..13) {
                val a = i*2.4f
                val d = (24f+i%4*5f)*sqrt(hit)
                s.rectLine(x+d*cos(a),y+d*sin(a),x+(d+5)*cos(a),y+(d+5)*sin(a),1.6f)
            }
        }
        s.end()
        Gdx.gl.glDisable(GL20.GL_BLEND)
    }
}

package com.aitrainer.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import kotlin.math.*

/** One cast at a time. Contact precedes recovery, even when the hit ends the battle. */
class SkillFx(val move: Market.Move, val tint: Color, val enemy: Boolean, val damage: Int,
              val impact: () -> Unit, val finish: () -> Unit, val signature: String? = null,
              val actor: String? = signature) {
    var time = 0f
        private set
    val duration = if (signature == null) .86f else 1.38f
    val dir = if (enemy) -1f else 1f
    val source = if (enemy) 196f else 74f
    val target = if (enemy) 74f else 196f
    val hit get() = ((time - .62f) / .38f).coerceIn(0f, 1f)
    fun advance(dt: Float): Boolean {
        val before = time
        time = min(1f, time + dt / duration)
        if (before < .62f && time >= .62f) impact()
        return time >= 1f
    }

    fun offset(isEnemy: Boolean,soft: Boolean = true): Float {
        if (enemy != isEnemy) return if (damage == 0) 0f else dir * (if(soft) 3f else 6f) * sin(hit*3.14159f)
        val lunge = if (move.fx == "cut") 13f else if (move.fx == "wave") 5f else 8f
        return dir * (if (soft) .66f else 1f) * (lunge*sin(((time-.2f)/.72f).coerceIn(0f,1f)*3.14159f) -
            3f*sin(min(time/.22f,1f)*3.14159f))
    }

    /** Use the negative space between the two figures. The mark starts at the hand,
     * travels through one skill-specific path, then dissolves at contact. */
    fun draw(s: ShapeRenderer, soft: Boolean = true, dummy: Boolean = false) {
        val t = time
        val fly = ((t-.2f)/.42f).coerceIn(0f,1f)
        val u = fly*fly*(3-2*fly)
        val start = source+dir*(if(enemy) 23f else 33f)
        val end = if(dummy) target else target-dir*(if(enemy) 23f else 18f)
        val y0 = if(dummy) 306f else if(enemy) 339f else 278f
        val y1 = if(dummy) 358f else if(enemy) 280f else 336f
        val arc = when(move.fx) {
            "pages" -> 24f
            "wave" -> -5f
            "cut" -> -11f
            "prism","orbit" -> 19f
            "frame","mesh","plan" -> 10f
            "seal" -> 30f
            "node" -> 0f
            else -> 14f
        }
        fun px(v: Float) = start+(end-start)*v
        fun py(v: Float) = y0+(y1-y0)*v+arc*sin(3.14159f*v)
        val x = px(u)
        val y = py(u)+hit*6f
        val alpha = min(1f,t*6f)*(1-hit*hit)
        val size = (if (signature!=null) 18f else 13.5f)*(.55f+.45f*min(1f,t*4.8f)+.17f*hit)
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE_MINUS_SRC_ALPHA)
        s.begin(ShapeRenderer.ShapeType.Filled)
        fun ink(a: Float) = s.setColor(tint.r,tint.g,tint.b,a*alpha)
        fun cream(a: Float) = s.setColor(.99f,.94f,.8f,a*alpha)
        fun dark(a: Float) = s.setColor(.064f,.078f,.17f,a*alpha)
        // Silks, sonic ripples, ink leaves, and stepped logic paths.
        val count = if(soft) 10 else 16
        for(i in 1..count) {
            val f = i.toFloat()/count
            val v = max(0f,u-.66f*f)
            val w = max(0f,u-.66f*(i-1)/count)
            val a = (1-f)*(1-hit)*if(soft) .57f else .83f
            if (w==v) break
            val ax = px(v)
            val ay = py(v)
            val bx = px(w)
            val by = py(w)
            ink(a)
            when(move.fx) {
                "pages" -> if (i%3==0) {
                    s.rect(ax-4,ay-5,8f,10f)
                    dark(a)
                    s.rect(ax-2,ay,4f,1f)
                }
                "node","plan" -> {
                    s.rectLine(ax,ay,bx,ay,1.6f)
                    s.rectLine(bx,ay,bx,by,1.6f)
                    if (i%4==0) s.circle(ax,ay,2.3f,10)
                    if (move.fx=="plan" && i%2==0) s.rect(ax-6,ay-4,12f*f,1.6f)
                }
                "cut" -> s.triangle(ax,ay,bx,by+7*(1-f),bx,by-3*(1-f))
                "prism","mesh" -> for(k in -1..1) {
                    if(k==1) cream(a*.7f)
                    s.rectLine(ax,ay+k*6f*f,bx,by+k*6f*(i-1)/count,1.5f)
                    if (i%3==0 && move.fx=="mesh") s.rectLine(ax,ay,ax,ay+k*6f*f,1f)
                }
                "star","burst" -> {
                    if (i%2==0) cream(a)
                    val h = sin(i*2.3f)*8
                    s.circle(ax,ay+h,1.3f+(1-f)*1.7f,10)
                    if(move.fx=="burst") s.rectLine(ax,ay+h,bx+dir*4,by+h,1.7f)
                }
                "wave" -> {
                    val h = 2f+abs(sin(f*11f-7*t))*8
                    s.rectLine(ax,ay-h,ax,ay+h,2.5f)
                }
                "frame" -> if(i%3==0) {
                    s.rectLine(ax,ay-6,ax,ay+6,2f)
                    s.rectLine(ax,ay+6,ax+dir*7,ay+6,2f)
                }
                "seal" -> if(i%3==0) s.circle(ax,ay,4f,4)
                else -> for(k in -1..1 step 2)
                    s.rectLine(ax,ay+k*8*sin(6f*f),bx,by+k*8*sin(6f*(i-1)/count),1.8f)
            }
        }
        // No white flashes or full-screen rays. A low-contrast halo behind the motif.
        for(i in 1..3) {
            ink(if (soft) .052f else .097f)
            s.circle(x,y,size*(1f+i*.25f),32)
        }
        if (hit>0f) {
            val n = if (soft) 4 else 7
            for(i in 0 until n) {
                val p = i*6.283185f/n+move.variant%4
                val d = size*(.84f+hit*.87f)
                cream(.8f*sin(3.14159f*hit))
                s.circle(x+d*cos(p),y+d*sin(p)*.72f,1.6f,6)
            }
        }
        // Two passes give a quiet navy keyline, legible against any map.
        for (pass in 0..1) {
            if(pass==0) dark(.92f) else ink(1f)
            val line = if(pass==0) 4.1f else 2f
            fun bar(ax: Float,ay: Float,bx: Float,by: Float) =
                s.rectLine(x+ax*size,y+ay*size,x+bx*size,y+by*size,line)
            fun bead(a: Float,b: Float,r: Float=.13f) =
                s.circle(x+a*size,y+b*size,r*size+1-pass,14)
            fun path(vararg p: Float) {
                for(i in 2 until p.size step 2) bar(p[i-2],p[i-1],p[i],p[i+1])
            }
            fun box(a: Float,b: Float,w: Float,h: Float) =
                path(a,b,a+w,b,a+w,b+h,a,b+h,a,b)
            fun spark(a: Float,b: Float,r: Float) =
                path(a,b+r,a+r*.3f,b+r*.2f,a+r*.8f,b,a+r*.24f,b-r*.2f,a,b-r,
                    a-r*.26f,b-r*.2f,a-r*.8f,b,a-r*.28f,b+r*.2f,a,b+r)
            val open = min(t*3.1f,1f)
            when(actor) {
                "gpt" -> {
                    val h = .24f+.59f*open
                    path(-.86f,.35f,0f,.78f,.86f,.35f,0f,-.08f,-.86f,.35f,-.86f,.35f-h,
                        0f,-.08f-h,.86f,.35f-h,.86f,.35f)
                    bar(0f,-.08f,0f,-.08f-h)
                    if(pass==1) cream(.91f)
                    bar(-.43f,.57f,.43f,.13f)
                    bar(.43f,.57f,-.43f,.13f)
                }
                "claude" -> {
                    for(i in 0..3) {
                        val a = -.91f+i*.34f
                        val b = .62f-i*.4f
                        bar(a,b,a+.77f*open,b)
                        bead(a,b,.1f)
                        if(i<3) bar(a+.34f,b,a+.34f,b-.4f)
                    }
                    if(pass==1) cream(.95f)
                    path(.32f,.04f,.54f,-.17f,1f,.47f)
                }
                "doubao" -> {
                    box(-.94f,-.62f,1.88f,1.23f)
                    for(i in -2..2) {
                        bead(i*.38f,.48f,.06f)
                        bead(i*.38f,-.48f,.06f)
                    }
                    if(pass==1) cream(1f)
                    path(-.2f,.29f,.33f,0f,-.2f,-.29f,-.2f,.29f)
                }
                "deepseek" -> {
                    path(-1f,.13f,-.5f,.23f,.04f,-.03f,.53f,.04f,.61f,.46f,.98f,.6f,
                        .91f,.14f,.64f,-.05f,.2f,-.51f,-.44f,-.48f,-.88f,-.2f,-1f,.13f)
                    bead(-.58f,-.04f,.08f)
                    bead(-.3f,.43f,.08f)
                    bead(-.12f,.7f,.1f)
                }
                "gemini" -> { spark(-.31f,.12f,.78f); if(pass==1) cream(.98f); spark(.55f,-.27f,.46f) }
                "qianwen" -> {
                    for(i in -3..3) bar(0f,-.78f,sin(i*.41f)*open,cos(i*.41f)-.2f)
                    bead(0f,-.72f)
                }
                "kimi" -> {
                    for(k in -1..1 step 2) {
                        val w=k*.9f*open
                        path(0f,-.65f,w,-.39f,w,.7f,0f,.47f,0f,-.65f)
                        bar(.2f*w,.18f,.79f*w,.35f)
                    }
                }
                "grok" -> { path(.22f,.95f,-.69f,-.12f,0f,-.12f,-.27f,-.94f,.73f,.21f,0f,.21f,.22f,.95f) }
                "minimax","unisound","moss" -> {
                    for(i in -4..4) {
                        val h = .14f+abs(sin(t*5+i*.83f))*.56f
                        bar(i*.22f,-h,i*.22f,h)
                    }
                    if(actor=="unisound") path(-1f,.54f,-.6f,.94f,.6f,.94f,1f,.54f)
                    if(actor=="moss") path(-.6f,-.65f,0f,-.95f,.6f,-.65f)
                }
                "longcat" -> { bead(0f,-.35f,.46f); for(i in -1..1) bead(.57f*i,.58f-abs(i)*.25f,.2f) }
                "suno" -> { path(-.36f,-.44f,-.36f,.53f,.61f,.73f,.61f,-.18f); bead(-.55f,-.44f,.25f); bead(.43f,-.2f,.25f) }
                "cursor" -> path(-.68f,.88f,.84f,-.08f,.19f,-.15f,.56f,-.72f,.21f,-.92f,-.13f,-.29f,-.59f,.05f,-.68f,.88f)
                "mistral" -> for(i in -2..2) bar(-.69f-.12f*i,i*.32f,.57f+.23f*i,i*.32f)
                "ascend","nemotron" -> {
                    box(-.62f,-.62f,1.24f,1.24f)
                    for(i in -1..1) for(k in -1..1 step 2) {
                        bar(k*.62f,i*.37f,k*.9f,i*.37f)
                        bar(i*.37f,k*.62f,i*.37f,k*.9f)
                    }
                    if(actor=="ascend") path(-.38f,-.13f,0f,.26f,.38f,-.13f) else bead(0f,0f,.28f)
                }
                "llama","ollama" -> {
                    path(-.7f,.37f,-.64f,.98f,-.35f,.36f,.35f,.36f,.64f,.98f,.7f,.37f,
                        .62f,-.44f,0f,-.76f,-.62f,-.44f,-.7f,.37f)
                    for(i in -1..1 step 2) bead(.28f*i,0f,.08f)
                    if(actor=="ollama") bar(-.32f,-.36f,.32f,-.36f)
                }
                "stability" -> { box(-.9f,-.65f,1.8f,1.3f); path(-.88f,-.42f,-.2f,.29f,.57f,-.61f); bead(.55f,.32f) }
                "cohere" -> { box(-.7f,-.22f,1f,.97f); bar(.28f,-.2f,.88f,-.78f); bead(-.21f,.25f) }
                "ling" -> { bead(0f,0f,.78f); if(pass==1) dark(.87f); path(-.34f,.38f,0f,0f,.34f,.38f); bar(0f,0f,0f,-.51f); bar(-.32f,-.17f,.32f,-.17f) }
                "stepfun" -> path(-1f,-.63f,-.46f,-.63f,-.46f,-.21f,0f,-.21f,0f,.24f,.55f,.24f,.55f,.68f,1f,.68f)
                "ernie" -> { box(-.74f,-.74f,1.48f,1.48f); bar(-.45f,.31f,.45f,.31f); path(-.46f,-.41f,0f,.29f,.46f,-.41f) }
                "mimo" -> { path(-1f,.02f,0f,.8f,1f,.02f); box(-.57f,-.69f,1.14f,.93f); bead(0f,-.26f) }
                "rwkv" -> path(0f,0f,-.5f,.42f,-.94f,0f,-.5f,-.42f,.5f,.42f,.94f,0f,.5f,-.42f,0f,0f)
                "hunyuan" -> { spark(0f,0f,.92f); bar(-.92f,-.41f,.92f,.41f) }
                "comfyui" -> for(i in -1..1) { bar(-.74f,0f,.57f,i*.65f); bead(.57f,i*.65f); bead(-.74f,0f) }
                else -> spark(0f,0f,.78f)
            }
        }
        s.end()
        Gdx.gl.glDisable(GL20.GL_BLEND)
    }
}

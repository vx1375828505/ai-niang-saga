package com.aitrainer.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.utils.Disposable
import kotlin.math.*

/** Portrait battle compositor. All positions belong to the same 270-unit camera as the actors. */
internal class SpellStage(private val batch: SpriteBatch) : Disposable {
    private fun asset(name: String) = Gdx.files.internal("art/vfx/$name")
    val score = SpellScore(asset("sheets.txt").readString(), asset("score.txt").readString())
    private val images = mutableMapOf<String, TextureRegion>()
    private val textures = score.pages.mapIndexed { page, names ->
        val tex = Texture(asset("sheet$page.png"))
        tex.setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear)
        // Round each boundary independently. The source paintings are not powers of two.
        names.forEachIndexed { i, name ->
            val x = i%4 * tex.width / 4
            val y = i/4 * tex.height / 4
            images[name] = TextureRegion(tex,x+2,y+2,(i%4+1)*tex.width/4-x-4,(i/4+1)*tex.height/4-y-4)
        }
        tex
    }

    // Recover coverage from light intensity. A partly opaque core keeps saturated strokes
    // readable on daylight stages. Feather the margins, HUD and actor faces independently.
    private val light = ShaderProgram("""
        attribute vec4 a_position;
        attribute vec4 a_color;
        attribute vec2 a_texCoord0;
        uniform mat4 u_projTrans;
        varying vec2 uv;
        varying vec2 pos;
        varying vec4 tint;
        void main() {
            pos=a_position.xy;
            uv=a_texCoord0;
            tint=a_color;
            gl_Position=u_projTrans*a_position;
        }
    ""","""
        #ifdef GL_ES
        precision mediump float;
        #endif
        varying vec2 uv;
        varying vec2 pos;
        varying vec4 tint;
        uniform sampler2D u_texture;
        uniform float u_preview;
        void main() {
            vec3 p=max(texture2D(u_texture,uv).rgb-0.018,vec3(0.0))*1.02;
            float m=max(max(p.r,p.g),p.b);
            vec2 q=abs(fract(uv*4.0)-0.5)*2.0;
            float a=tint.a*(1.0-smoothstep(0.78,0.99,max(q.x,q.y)));
            a*=smoothstep(272.0,287.0,pos.y)*(1.0-smoothstep(363.0,380.0,pos.y));
            a*=smoothstep(12.0,36.0,distance(pos,vec2(74.0,339.0+16.0*u_preview)));
            a*=mix(smoothstep(17.0,37.0,distance(pos,vec2(196.0,385.0))),1.0,u_preview);
            gl_FragColor=vec4(p*tint.rgb*a,0.94*smoothstep(0.015,0.69,m)*a);
        }
    """)
    val ready get() = light.isCompiled
    override fun dispose() {
        light.dispose()
        textures.forEach { it.dispose() }
    }

    private var direction = 1f
    private var intensity = 1f
    private var origin = 0f
    private var start = 0f
    private var reach = 0f
    private var lift = 0f
    private fun phase(x: Float) = x.coerceIn(0f,1f)
    private fun ease(x: Float): Float {
        val u = phase(x)
        return u*u*(3f-2f*u)
    }

    /** u=0 is the hand, u=1 the opponent's contact point. dy is in screen units. */
    private fun show(id: String, u: Float, dy: Float, width: Float, opacity: Float,
                     turn: Float = 0f, height: Float = width, flip: Boolean = false) {
        if (opacity < .01f || width < 1f || height < 1f) return
        val x = origin + direction*reach*u
        val y = start + lift*phase(u) + dy
        batch.setColor(1f,1f,1f,phase(opacity*intensity))
        batch.draw(images.getValue(id),x-width/2,y-height/2,width/2,height/2,width,height,
            if (flip) -direction else direction,1f,turn*direction)
    }

    fun draw(fx: SkillFx?, soft: Boolean, preview: Boolean, readings: List<BattleFeedback.Reading>) {
        intensity = if (soft) .85f else 1f
        val previous = batch.shader
        val src = batch.blendSrcFunc
        val dst = batch.blendDstFunc
        val srcAlpha = batch.blendSrcFuncAlpha
        val dstAlpha = batch.blendDstFuncAlpha
        val color = batch.packedColor
        if (ready) {
            batch.shader = light
            batch.setBlendFunction(GL20.GL_ONE,GL20.GL_ONE_MINUS_SRC_ALPHA)
        } else batch.setBlendFunction(GL20.GL_SRC_ALPHA,GL20.GL_ONE)
        batch.begin()
        if (ready) light.setUniformf("u_preview",if (preview) 1f else 0f)
        if (fx != null) {
            val spell = score.resolve(requireNotNull(fx.actor),fx.skill,fx.rank)
            direction = fx.dir
            origin = if (fx.enemy) 168f else 101f
            start = if (preview) 304f else if (fx.enemy) 335f else 289f
            reach = if (preview) 95f else 77f
            lift = if (preview) 47f else if (fx.enemy) -46f else 46f
            if (fx.selfDirected) {
                // Centre a heal or barrier on the caster. A miss still travels out.
                origin = if (fx.enemy) 196f else 74f
                reach = 0f
                lift = 0f
            }
            animate(spell,fx.time,fx.signature != null,soft)
        }
        // Recovery effects also run between casts and during the turn-end pause.
        for (r in readings) {
            val mark = r.mark ?: continue
            val t = r.progress
            direction = if (r.foe) -1f else 1f
            origin = if (r.foe) 196f else 74f
            start = (if (r.foe) 328f else 291f) + 12f*t
            reach = 0f
            lift = 0f
            val size = if (mark=="shield") 90f else if (mark=="spark") 43f else 58f
            show(mark,0f,0f,size*(.68f+.42f*ease(t*4f)),r.opacity*.76f)
        }
        batch.end()
        batch.packedColor = color
        batch.shader = previous
        batch.setBlendFunctionSeparate(src,dst,srcAlpha,dstAlpha)
    }

    private fun animate(s: Spell, t: Float, special: Boolean, soft: Boolean) {
        val item = s.subject
        val p = phase((t-.14f)/.48f)
        val u = ease(p)
        val arch = sin(p*3.141593f)
        val wind = ease(t/.19f)*(1f-ease((t-.21f)/.19f))
        val a = ease((t-.11f)/.17f)*(1f-ease((t-.56f)/.22f))
        val size = if (special) 72f else 59f
        val r = phase((t-.62f)/.38f)
        show(s.crest,.04f+.17f*p,3f+5f*wind,(.36f+.48f*wind)*size,wind,-17f+21f*wind)
        when (s.motion) {
            Motion.model -> {
                // Scan the wireframe upwards before the solid summon breaks through it.
                val change = ease((p-.29f)/.28f)
                val x = .28f+.52f*u
                show("pixel",x,-7f,85f,a*.55f,30f*p)
                show(s.crest,x,2f,85f,a*(1f-change))
                show("flare",x,56f*change-24f,95f,a*(1f-change),0f,29f)
                show(item,x,2f+6f*arch,72f+34f*change,a*change,-13f+16f*arch)
            }
            Motion.project -> {
                val h = ease(p*1.7f)
                show("scroll",.52f,-14f,94f,a,6f,44f)
                for (i in -1..1) {
                    val f = ease(p*2f-.32f*abs(i))
                    show("rays",.56f+i*.27f,-22f+19f*f,38f,a*f*.65f,0f,66f*f)
                }
                show(item,.49f+.25f*u,23f*h-20f,92f,a,0f,87f*h)
                show("gear",.47f+.52f*p*p,9f*arch,41f,a*ease(p*2f-1f),-190f*p)
            }
            Motion.library -> {
                show("book",.24f,-13f,61f,a,-5f)
                show(s.close,.78f,-2f,76f,a*ease(2f*p))
                for (i in -1..1 step 2) {
                    val f = ease((p-.36f)/.64f)
                    show(item,.2f+.66f*u+i*.25f*arch,4f+i*19f*arch,56f,a,i*(72f-70f*f),flip=i<0)
                }
            }
            Motion.flood -> {
                show(item,.29f+.61f*u,-12f,111f,a,9f,64f+23f*arch)
                show(s.close,.1f+.87f*u,arch*28f-9f,78f,a*ease(2.7f*p),32f-55f*u)
                show("plume",.57f+.35f*u,-19f,64f,a*u)
            }
            Motion.script -> {
                show("fan",.16f,-2f,78f,a,-65f+100f*u)
                show(item,.29f+.48f*u,0f,28f+79f*ease(p*2f),a,-52f+69f*u)
                show("crane",.21f+.78f*u,21f*arch,51f,a*ease(p*2.5f-.7f),8f-24f*p)
            }
            Motion.cinema -> {
                for (i in 0..2) {
                    val f = ease(2f*p-.31f*i)
                    show("film",.13f+.34f*i,-3f,48f,a*f,-42f+51f*f)
                }
                show(item,.3f+.52f*u,3f,76f,a,-165f*p)
                show("eye",.85f,0f,79f,a*ease(3f*p-2f),95f*p)
            }
            Motion.celestial -> {
                show(item,.55f,-3f,116f,a,110f*p,80f)
                for (i in -1..1 step 2) {
                    val angle = p*5.1f
                    show(if(i<0) "sun" else "moon",.58f+.36f*u+i*.45f*arch*cos(angle),
                        i*26f*arch*sin(angle),48f,a)
                }
            }
            Motion.broadcast -> {
                show(item,.54f+.21f*u,0f,84f,a,-40f+60f*u)
                for (i in 0..2) {
                    val f = phase(1.8f*p-.36f*i)
                    show("ring",.58f+.33f*f,0f,129f*f,a*(1f-f),26f-15f*i,47f*f)
                }
                show(s.close,.89f,4f,65f,a*u*u)
            }
            Motion.opera -> {
                show("stage",.61f,0f,109f,a,0f,87f)
                show(if (item=="stage") "shell" else item,.6f,-21f+21f*u,73f,a*u)
                for(i in -1..1 step 2) show("note",.62f+i*.4f*u,16f*arch-6f,31f,a,i*27f*u)
            }
            Motion.concert -> {
                show("crowd",.53f,-11f,118f,a,0f,58f)
                show(item,.34f+.48f*u,4f,76f,a,20f*arch)
                for(i in 0..4) {
                    val f=phase(2f*p-.24f*i)
                    show("note",.13f+.21f*i,-24f+48f*f,23f,a*sin(f*3.141593f),18f*i)
                }
            }
            Motion.forge -> {
                for (i in 0..3) {
                    val x = if (i%2==0) 1 else -1
                    val y = if (i<2) 1 else -1
                    show("cube",.64f+x*.39f*(1f-u),y*23f*(1f-u),33f,a*(1f-u),x*60f*p)
                }
                show(item,.59f+.26f*u,0f,size*(.3f+.95f*u),a,-18f*(1f-u))
            }
            Motion.bloom -> {
                for(i in 0..4) {
                    val angle = i*1.25664f+p
                    show("bloom",.66f+.42f*cos(angle)*u,25f*sin(angle)*u,34f,a*u,-72f*i)
                }
                show(item,.54f+.21f*u,0f,size*(.45f+.78f*arch),a,39f*(1f-u))
            }
            Motion.surge -> for(i in 2 downTo 0) {
                val f = phase(p*1.36f-.18f*i)
                show(item,f,8f*sin(f*6.28f),size*(1.25f-i*.25f),a*(1f-i*.25f),18f*direction)
            }
            Motion.fuse -> {
                for(i in 0..2) {
                    val angle = i*2.0944f+2f*p
                    show(item,.65f+.5f*(1f-u)*cos(angle),29f*(1f-u)*sin(angle),size*.59f,a*(1f-u))
                }
                show(item,.66f+.31f*u,0f,size*u,a*u)
            }
            Motion.roll -> for (i in 0..3) {
                val f=phase(1.6f*p-.2f*i)
                show(item,.12f+.25f*i,(1f-f)*22f,size*.71f,a*f,-65f+65f*f)
            }
            Motion.step -> {
                for(i in 0..3) {
                    val f=ease(4f*p-i)
                    show("flare",.12f+i*.27f,-9f,44f,a*f,0f,30f)
                    show(item,.12f+i*.27f,3f,34f,a*f)
                }
                show("glint",u,18f*abs(sin(12.56f*p)),30f,a)
            }
            Motion.split -> for(i in -1..1 step 2)
                show(item,u,i*24f*arch,size*.79f,a,i*42f*arch,flip=i<0)
            Motion.scan -> {
                show(item,.68f,0f,size*1.18f,a,-20f+33f*u)
                show("flare",.68f,33f-63f*u,109f,a,0f,46f)
                show("eye",.87f,-5f,42f,a*u,95f*u)
            }
            Motion.link -> {
                show("web",.52f,0f,112f,a*.68f,0f,72f)
                for (i in 0..3) {
                    val f=ease(3.4f*p-.78f*i)
                    show(item,i*.28f+.08f,if (i%2==0) 10f else -10f,41f,a*f)
                }
            }
            Motion.rise -> {
                show("rays",.66f,-4f,92f,a,0f,91f*u)
                show(item,.66f,45f*u-37f,size*1.2f,a)
            }
            Motion.orbit -> {
                show("ring",.59f,0f,105f,a*.72f,-18f,55f)
                for(i in -1..1 step 2) {
                    val angle=p*5.1f
                    val z = i*sin(angle)
                    show(item,.59f+i*.44f*cos(angle),z*24f,46f+14f*z,a,-20f*z)
                }
            }
            Motion.beam -> {
                show(item,.21f,0f,size,a,-22f+40f*p)
                show("tail",.18f+.48f*u,0f,132f*u,a,31f*direction,36f+30f*arch)
                show("glint",u,0f,51f,a)
            }
            Motion.stamp -> {
                val slam=ease((p-.46f)/.54f)
                show("ring",.86f,-13f,86f,a,0f,28f)
                show(item,.79f,29f-37f*slam,size*(.65f+.68f*u),a,-14f+14f*slam)
            }
            Motion.spiral -> {
                show("gale",.5f+.23f*u,-3f,99f,a*.75f,-186f*p)
                show(item,.76f+.43f*(1f-u)*cos(8f*p),30f*(1f-u)*sin(8f*p),size*(.62f+.46f*u),a,80f*p)
            }
            Motion.rush -> {
                for(i in 3 downTo 0) show(item,u*u-.17f*i,0f,size-i*8f,a*(1f-i*.27f),13f*direction)
                show("speed",u*u-.23f,0f,79f,a*.72f,28f*direction,41f)
            }
            Motion.prism -> {
                show("prism",.27f,0f,size,a)
                for(i in -1..1) show(item,.24f+.7f*u,24f*i*u,44f,a*u,i*25f*u)
            }
            Motion.veil -> {
                show("shield",.16f,0f,113f*u,a)
                show(item,.19f,15f*u-6f,size,a)
            }
            Motion.swarm -> for(i in 0..4) {
                val f=phase(1.46f*p-.115f*i)
                show(item,f,(i-2)*14f*sin(f*3.141593f),35f,a*ease(f*5f),38f*(i-2)*(1f-f))
            }
            Motion.seal -> {
                show("ring",.82f,0f,116f-54f*u,a,92f*p)
                show(item,.82f,0f,size*(1.36f-.5f*u),a,-62f+62f*u)
                show("chain",.82f,0f,81f,a*u*u)
            }
            Motion.clone -> for(i in -1..1) {
                show(item,.19f+.43f*u+i*.37f*u,4f*abs(i),size*.76f,a,17f*i*u,flip=i<0)
            }
            Motion.fall -> for(i in -1..1) {
                val f=phase(1.3f*p-abs(i)*.28f)
                show(item,.71f+.34f*i*(1f-f*.55f),42f-53f*f*f,51f,a*f,i*38f*f)
            }
            Motion.pull -> {
                show("rift",.31f,0f,91f,a,178f*p)
                for (i in 0..2) {
                    val f=phase(p*1.6f-.29f*i)
                    show(item,1f-.73f*f,18f*sin(f*6.28f),52f-28f*f,a*(1f-f*f),140f*f)
                }
            }
            Motion.warp -> {
                for (i in 0..1) {
                    val f=if(i==0) 1f-u else u
                    show("rift",.15f+i*.69f,0f,48f,a,170f*p,86f)
                    show(item,.13f+i*.74f,0f,size*f,a*f)
                }
            }
            Motion.rake -> for(i in 0..2) {
                val f=ease(2f*p-.45f*i)
                show(if(i==1) item else "claw",.35f+i*.22f,21f-32f*f,size,a*f,-22f+16f*i)
            }
            Motion.tether -> {
                show("chain",u*.49f,0f,118f*u,a,31f*direction,48f)
                show(item,u,0f,size*.87f,a,30f*sin(p*6.28f))
            }
            Motion.cross -> for(i in -1..1 step 2) {
                show("slash",.58f,0f,112f*u,a,i*47f-40f,49f)
                show(item,.16f+.86f*u,i*(u-.52f)*54f,47f,a,i*47f)
            }
            Motion.arc -> {
                show("slash",.53f,1f,117f,a*.84f,178f,74f)
                show(item,p,arch*32f,size*.88f,a,46f-75f*p)
            }
            Motion.dance -> {
                show("infinity",.56f,0f,102f,a*.63f,21f*direction)
                show(item,.54f-.43f*cos(p*9.425f),22f*sin(p*18.85f),size*.8f,a,25f*sin(p*9.425f))
            }
            Motion.twin -> for(i in -1..1 step 2) {
                for(j in 3 downTo 0) {
                    val f=phase(p-.075f*j)
                    show(if(j==0) item else "glint",f,i*21f*sin(f*9.425f),if(j==0) 48f else 17f,a,i*28f)
                }
            }
            Motion.rain -> for(i in 0..5) {
                val f = phase(1.93f*p-.18f*i)
                show(item,.33f+(i*3%7)*.114f-.2f*f,43f-66f*f,41f,a*sin(f*3.141593f),-40f*f)
            }
            Motion.burst -> {
                val f=ease((p-.21f)/.7f)
                for (i in 0..5) show(item,.65f+.43f*f*cos(i*1.0472f),30f*f*sin(i*1.0472f),32f,a*f,60f*i)
                show(item,.65f,0f,size*(1.1f-.65f*f),a)
            }
            Motion.slice -> {
                show("slash",.55f,2f,139f*ease(1.7f*p),a,-43f+32f*u,70f)
                show(item,u,-10f+18f*arch,size*.86f,a,-72f+110f*u)
            }
            Motion.pulse -> {
                for(i in 0..2) {
                    val f=phase(1.64f*p-.32f*i)
                    show("ring",.47f,0f,125f*f,a*(1f-f),0f,89f*f)
                }
                show(item,.43f+.22f*u,0f,size*(.92f+.17f*sin(18.85f*p)),a)
            }
        }
        if (r>0f) {
            val hit = ease(r*5f)*(1f-ease((r-.19f)/.81f))
            val x = if (s.motion==Motion.veil) .18f else if (s.motion==Motion.pull) .33f else .97f
            show(s.close,x,0f,size*(.54f+.99f*sqrt(r)),hit,-8f+16f*r)
            // Fragments retain the caster's image and momentum, with fewer in soft mode.
            for (i in 0 until if (soft) 3 else 6) {
                val angle = 2.4f*i+.6f
                val travel = sqrt(r)
                show(if (i%3==0) s.crest else "glint",x+cos(angle)*.58f*travel,
                    (sin(angle)*31f+11f)*travel-19f*r*r,21f-13f*r,hit*.86f,i*45f+86f*r)
            }
        }
    }
}

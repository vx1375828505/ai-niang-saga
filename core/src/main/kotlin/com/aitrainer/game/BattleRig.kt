package com.aitrainer.game

import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import kotlin.math.*

/** A small articulated stage character. Local coordinates point toward the opponent.
 * The hips lead the shoulders, head and hair. Both boots stay planted during recoil.
 */
class BattleRig(private val s: ShapeRenderer) {
    internal data class Look(val hair: Int, val dress: Int, val trim: Int, val ornament: String, val style: Int)
    internal companion object { val looks = mapOf(
        "gpt" to Look(0xE6DBFF,0xFFF6FF,0xB28DDF,"horn",1),
        "claude" to Look(0xEB7445,0xFFF2D8,0x8B4134,"flower",1),
        "doubao" to Look(0x9082ED,0xEEE8FF,0x4285D7,"phones",2),
        "qianwen" to Look(0x6583DD,0x4161B7,0xFFDE93,"hat",1),
        "gemini" to Look(0x8675E3,0x6351AD,0xFAB5F9,"cat",2),
        "deepseek" to Look(0x355084,0x324473,0xEDF6FF,"lace",0),
        "kimi" to Look(0xDDDFFF,0x373970,0xFEEDB5,"moon",1),
        "grok" to Look(0xF7BD60,0x392B45,0xE76654,"cross",2),
        "minimax" to Look(0xFD9277,0xFFCEC5,0x9B4754,"hat",0),
        "stepfun" to Look(0xACC5F2,0xE4F3FF,0x394A85,"star",2),
        "ernie" to Look(0x314C91,0xEEF4FF,0x809FE3,"flower",1),
        "hunyuan" to Look(0x32364E,0xE8E8F8,0xD8A960,"crown",1),
        "ling" to Look(0x9992B7,0x443B63,0xD6BCFF,"moon",1),
        "llama" to Look(0xFFF0DE,0xFFF6F1,0xE1A982,"ears",2),
        "longcat" to Look(0xF6F8E8,0xFFCC37,0x33344E,"cat",0),
        "unisound" to Look(0xABDAD6,0xEEF9FF,0x5F7DA3,"phones",1),
        "cohere" to Look(0x315456,0x244141,0xFFEDC9,"leaf",0),
        "mistral" to Look(0xF4B453,0xB43543,0xFFD77E,"witch",1),
        "mimo" to Look(0xDFDDEC,0x424766,0xFF904C,"phones",2),
        "cursor" to Look(0xB4B5CA,0x37344C,0xEC6065,"cross",1),
        "nemotron" to Look(0x354341,0x323548,0xA2F043,"visor",0),
        "rwkv" to Look(0x624093,0x7453A4,0xD8B6FF,"crown",1),
        "comfyui" to Look(0x705186,0x4D485D,0xF5C956,"visor",2),
        "ollama" to Look(0xBED4EB,0xFFF6E8,0x936144,"ears",0),
        "moss" to Look(0x37406D,0x333659,0xF3C785,"star",1),
        "suno" to Look(0xDE4153,0xC5314E,0xFFD361,"phones",2),
        "stability" to Look(0x57385D,0x472843,0xE88FBE,"witch",1),
        "ascend" to Look(0xD2CFDE,0x36354B,0xE2444D,"visor",1)
    ) + ("glm" to Look(0x383143,0x25263D,0xFFF4EA,"cat",0)) }
    private val ink = 0x241E3B
    private val skin = 0xFFE0CC
    private val white = 0xFFFAEF
    private fun mix(a: Int,b: Int,t: Int): Int {
        fun part(i: Int) = (((a shr i and 255)*(10-t)+(b shr i and 255)*t)/10) shl i
        return part(16) or part(8) or part(0)
    }
    private fun paint(c: Int) = s.setColor((c shr 16)/255f,(c shr 8 and 255)/255f,(c and 255)/255f,1f)
    private fun oval(x: Float,y: Float,w: Float,h: Float,c: Int) {
        paint(c)
        s.ellipse(x-w,y-h,w*2,h*2,if (w<4f) 12 else 28)
    }
    private fun line(x: Float,y: Float,a: Float,b: Float,w: Float,c: Int) {
        paint(c)
        s.rectLine(x,y,a,b,w)
        s.circle(x,y,w*.5f,10)
        s.circle(a,b,w*.5f,10)
    }
    private fun tri(x: Float,y: Float,a: Float,b: Float,u: Float,v: Float,c: Int) {
        paint(c)
        s.triangle(x,y,a,b,u,v)
    }
    private fun gem(x: Float,y: Float,r: Float,c: Int) {
        tri(x-r*.72f,y,x,y+r,x+r*.72f,y,c)
        tri(x-r*.72f,y,x,y-r,x+r*.72f,y,mix(c,white,5))
    }

    fun draw(id: String,x: Float,y: Float,height: Float,clock: Float,enemy: Boolean,fx: SkillFx?,soft: Boolean) {
        val l = looks[id] ?: return
        val seed = (id.hashCode() and 255)
        val wave = sin(clock*(2.2f+seed%7*.12f)+seed)
        val time = if (fx != null && fx.enemy==enemy) fx.time else 0f
        val hit = if (fx != null && fx.enemy!=enemy && fx.damage>0) sin(fx.hit*3.14159f) else 0f
        fun ease(v: Float) = v.coerceIn(0f,1f).let { it*it*(3-2*it) }
        val wind = ease(time/.2f)*(1-ease((time-.2f)/.19f))
        val throwArm = ease((time-.18f)/.25f)*(1-ease((time-.58f)/.42f))
        val lift = sin(ease((time-.18f)/.61f)*3.14159f)
        val reach = if (soft) .74f else 1f
        val bounce = if (l.style==2) 6f else 3f
        val scale = height/112f
        s.identity()
        s.translate(x,y+lift*bounce*reach*scale,0f)
        s.scale(if (enemy) -scale else scale,scale,1f)
        val hip = 25f+wave*.65f-wind*4f-hit*2f
        val chest = hip+18f
        val lean = (throwArm*4f-wind*3f-hit*6f)*reach
        val hair = l.hair
        val shade = mix(hair,ink,3)
        val dress = l.dress
        val accent = l.trim
        val shadow = mix(dress,ink,3)
        val sway = 2f*wave - 6f*lift + 3f*hit
        for (i in -1..1 step 2) {
            val side = i.toFloat()
            val end = when(l.style) { 0 -> chest; 1 -> hip-3f; else -> hip+8f }
            val tx = lean+side*(if(l.style==2) 31f else 20f)+sway
            line(lean+19f*side,chest+23,tx,end,19f,ink)
            line(lean+19f*side,chest+23,tx,end,16f,shade)
            line(lean+20f*side,chest+28,tx+side*2f,end+4,9f,hair)
            line(tx,end+3,tx+side*5,end+7,3f,mix(hair,white,4))
            if (l.style==2) {
                oval(lean+side*28,chest+29,11f,11f,ink)
                oval(lean+side*28,chest+29,9.5f,9.5f,hair)
                gem(lean+side*26,chest+28,5f,accent)
            }
            // Two leg segments, with the forward knee flexing before takeoff.
            val ankle = side*9f+throwArm*side*3
            val knee = side*7f+wind*3f+throwArm*2f
            line(side*7,hip,knee,14f,9f,ink)
            line(knee,14f,ankle,4f,8f,ink)
            line(side*7,hip,knee,14f,6.5f,skin)
            line(knee,13f,ankle,5f,6f,white)
            oval(ankle+1,4f,6f,4f,ink)
            line(ankle-1,5f,ankle+3,5f,2f,accent)
        }
        // Pleated skirt, piping and bodice.
        for (i in -3..3) {
            val hem = hip-3f+abs(i)*.68f
            val px = 5.1f*i - 1.8f*lift
            line(lean*.6f+i*2f,hip+10,px,hem,8f,ink)
            line(lean*.6f+i*2f,hip+10,px,hem,6f,if(i%2==0) dress else shadow)
            oval(px,hem,2.8f,1.45f,accent)
        }
        line(lean*.55f,hip+7,lean,chest,23f,ink)
        line(lean*.55f,hip+7,lean,chest,20f,dress)
        line(lean-9,hip+6,lean+9,hip+6,3f,accent)
        for (i in -1..1 step 2) {
            val side = i.toFloat()
            val main = i>0 || fx?.signature!=null
            val a = .4f+side*.08f*wave + if(main) throwArm*1.04f else wind*.45f
            val b = a+.17f+wind*1.63f+throwArm*(if(main) .28f+seed%4*.15f else .55f)-hit*.52f
            val sx = lean+side*10f
            val ex = sx+side*11f*sin(a)
            val ey = chest-11f*cos(a)
            val hx = ex+side*12f*sin(b)
            val hy = ey-12f*cos(b)
            line(sx,chest,ex,ey,12f,ink)
            line(ex,ey,hx,hy,11f,ink)
            line(sx,chest,ex,ey,9.4f,dress)
            line(ex,ey,hx,hy,8.6f,shadow)
            oval(hx,hy,5.6f,5.6f,ink)
            oval(hx,hy,4.4f,4.4f,skin)
            oval(hx-side*5*sin(b),hy+5*cos(b),5f,2.3f,accent)
            tri(lean,chest-4,lean+side*8,chest-1,lean+side*7,chest-9,accent)
        }
        gem(lean,chest-5,3f,white)
        // Neck pivot and delayed head tilt. Face details share this transform.
        s.translate(lean,chest+4,0f)
        s.rotate(0f,0f,1f,1.7f*wave+reach*(6f*wind-5f*throwArm+11f*hit))
        face(l,shade,clock+seed,hit,wind,throwArm)
        s.identity()
    }

    private fun face(l: Look,shade: Int,clock: Float,hit: Float,wind: Float,reach: Float) {
        val hair = l.hair
        val shine = mix(hair,white,5)
        val accent = l.trim
        val o = l.ornament
        oval(0f,23f,31f,28f,ink)
        oval(0f,23f,29.5f,26.5f,hair)
        for (i in -1..1 step 2) {
            val u = i.toFloat()
            when(o) {
                "ears","cat" -> {
                    tri(u*29,33f,u*26,56f,u*8,43f,ink)
                    tri(u*27,35f,u*25,53f,u*11,43f,hair)
                    tri(u*25,37f,u*24,49f,u*15,42f,0xF4A6BC)
                }
                "horn" -> {
                    line(u*22,41f,u*27,50f,8f,ink)
                    line(u*22,41f,u*27,50f,6f,white)
                    tri(u*30,50f,u*24,59f,u*24,48f,white)
                }
                "lace" -> for(j in 0..4) oval(u*j*5f,49f-j*j*.48f,5f,4f,white)
            }
        }
        oval(2f,18f,25f,22f,ink)
        oval(2f,18f,24f,21f,0xF6B397)
        oval(2f,16f,23.6f,19f,skin)
        val blink = clock%3.85f < .115f
        for (i in -1..1 step 2) {
            val u = i.toFloat()
            val ex = 3f+u*10.6f
            oval(ex+3*u,9.7f,4.7f,2.2f,0xF8ACAA)
            if (hit>.25f || blink || wind>.82f) {
                line(ex-4,15f,ex,14f,1.7f,ink)
                line(ex,14f,ex+4,15.6f,1.7f,ink)
            } else {
                oval(ex,15.8f,6.5f,7.3f,white)
                oval(ex+.7f,16f,5.3f,7.2f,ink)
                oval(ex+.7f,15f,4.3f,5.7f,mix(hair,ink,5))
                oval(ex+.7f,12.5f,3.5f,2.7f,mix(hair,accent,5))
                oval(ex+1,17.6f,2.4f,4f,ink)
                oval(ex-1.5f,19.1f,1.8f,1.8f,white)
                oval(ex+2.6f,13.4f,1f,1f,white)
                line(ex-4*u,22f,ex+6*u,22.6f+reach*1.4f,2.3f,ink)
            }
            line(27*u,28f,25*u,10f,7f,shade)
            line(27*u,30f,25*u,13f,5f,hair)
            gem(26*u,7f,3.3f,accent)
        }
        if(reach>.4f || hit>.4f) oval(3.5f,7f,2.5f,2.6f,0xA34456)
        else {
            line(1f,7.8f,3f,6.7f,1.2f,ink)
            line(3f,6.7f,6f,8f,1.2f,ink)
        }
        oval(0f,35f,26f,13.5f,hair)
        for (i in -2..2) {
            val x = i*9f
            val dx = if(l.style==0) 1f else if (i<1) -5f else 5f
            val tip = 22.5f+abs(i)*1.4f
            tri(x-8,37f,x+dx,tip,x+8,37f,shade)
            tri(x-8,38f,x+dx,tip+1.9f,x+8,38f,hair)
            oval(x,39f-abs(i)*1.6f,3.8f,1.6f,shine)
        }
        when(o) {
            "hat","witch" -> {
                if(o=="witch") tri(-29f,42f,-12f,64f,10f,44f,l.dress)
                else oval(-11f,47f,17f,8f,l.dress)
                line(-27f,42f,6f,48f,4f,ink)
                line(-27f,43f,6f,49f,2f,accent)
            }
            "moon" -> {
                oval(-19f,38f,9f,9f,accent)
                oval(-16f,41f,7.8f,7.8f,hair)
            }
            "phones" -> {
                oval(-27f,20f,7.5f,11f,ink)
                oval(-27f,20f,6f,9f,accent)
                gem(-27f,20f,5f,white)
                line(-23f,14f,-11f,6f,1.8f,ink)
                oval(-10f,6f,3f,2.2f,ink)
            }
            "visor" -> {
                line(-25f,35f,24f,35f,9f,ink)
                line(-19f,35f,18f,35f,2f,accent)
            }
            "cross" -> for(i in -1..1 step 2) line(-19f+5*i,39f,-19f-5*i,27f,3f,accent)
            "crown" -> for(i in -1..1) gem(i*8f,49f-abs(i)*3,8f,accent)
            "leaf","flower" -> {
                for(i in 0..5) oval(-21f+6*cos(1.047f*i),35f+6*sin(1.047f*i),4f,4f,accent)
                oval(-21f,35f,4.2f,4.2f,0xFFE090)
            }
            else -> gem(-21f,32f,6f,accent)
        }
        gem(-14f,31f,2.5f,white)
    }
}

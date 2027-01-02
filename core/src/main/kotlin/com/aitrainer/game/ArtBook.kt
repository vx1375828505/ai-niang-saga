package com.aitrainer.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.utils.Disposable
import com.badlogic.gdx.utils.JsonReader
import kotlin.math.*

/** Atlas coordinates are measured from each actual silhouette, not a uniform grid. */
internal class ArtBook(private val batch: SpriteBatch) : Disposable {
    private val base="art/edition/packed/"
    private val index=JsonReader().parse(Gdx.files.internal(base+"index.json"))
    private val actors=index.get("actors")
    private val frames=index.get("frames")
    private val pages=LinkedHashMap<String,Texture>(16,.75f,true)
    private val regions=mutableMapOf<String,TextureRegion>()
    private val bosses=mapOf("altman" to "board", "liang" to "board", "musk" to "market", "jensen" to "market")
    private val halo=ShaderProgram("""
        attribute vec4 a_position;
        attribute vec4 a_color;
        attribute vec2 a_texCoord0;
        uniform mat4 u_projTrans;
        varying vec2 uv;
        varying vec4 tint;
        void main() {
            uv=a_texCoord0;
            tint=a_color;
            gl_Position=u_projTrans*a_position;
        }
    ""","""
        #ifdef GL_ES
        precision mediump float;
        #endif
        varying vec2 uv;
        varying vec4 tint;
        uniform sampler2D u_texture;
        void main() {
            gl_FragColor=vec4(tint.rgb,texture2D(u_texture,uv).a*tint.a);
        }
    """)
    val ready get()=halo.isCompiled && actors.size==29 && bosses.size==4
    fun boss(id:String)=id in bosses

    private fun page(path:String):Texture = pages.getOrPut(path) {
        // Eviction is safe even if the previous page still has queued sprites.
        if(pages.size>=9) {
            if(batch.isDrawing) batch.flush()
            val tex=pages.remove(pages.keys.first())!!
            regions.entries.removeAll { it.value.texture===tex }
            tex.dispose()
        }
        Texture(Gdx.files.internal(path)).also {
            it.setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear)
        }
    }
    fun cell(file:String, n:Int):TextureRegion = regions.getOrPut("$file/$n") {
        val a=frames.get(file).get(n).asIntArray()
        TextureRegion(page(base+file+".png"),a[0],a[1],a[2],a[3])
    }
    fun field(id:String)=cell("field",actors.get(id).getInt("pixel"))
    fun portrait(id:String):TextureRegion {
        val key=if(boss(id)) "boss_$id" else actors.get(id).getString("image")
        return regions.getOrPut(key) { TextureRegion(page("art/hd/$key.png")) }
    }
    fun action(id:String, pose:Int):TextureRegion {
        val file=bosses[id]
        if(file!=null) return cell(file,(if(id=="liang" || id=="jensen") 3 else 0)+pose.coerceIn(0,2))
        if(pose==0) return portrait(id)
        val data=actors.get(id)
        return cell(data.getString("file"),data.getInt("row")*3+pose-1)
    }

    // Muse batch13/14. Crop transparent margins only. The revised fall frames
    // are landscape, so paint() constrains width and keeps the ground line.
    private val reactionBounds = mapOf(
        "gpt_hurt" to intArrayOf(248,79,272,689),
        "deepseek_hurt" to intArrayOf(116,31,536,962),
        "deepseek_down" to intArrayOf(55,48,1945,1080),
        "doubao_down" to intArrayOf(129,2,1726,1148),
        "kimi_down" to intArrayOf(25,65,1913,1026),
        "qianwen_down" to intArrayOf(170,24,1711,1103)
    )

    fun reaction(id:String, down:Boolean, hurt:Boolean):TextureRegion? {
        if (!down && !hurt) return null
        val key = id + if (down) "_down" else "_hurt"
        val rect = reactionBounds[key] ?: return null
        val path = base + key + ".png"
        return regions.getOrPut(path) {
            TextureRegion(page(path), rect[0], rect[1], rect[2], rect[3])
        }
    }

    // Preserve the character's own impact pose until KO art is approved.
    fun partyRest(id: String, hp: Int): TextureRegion? =
        if (hp > 0) null else reaction(id, true, false)

    fun defeated(id:String):TextureRegion =
        reaction(id, true, false) ?: action(id, if (boss(id)) 2 else 3)

    private val kimiCast by lazy { JsonReader().parse(Gdx.files.internal(base+"kimi-cast.json")) }

    fun kimiTransition(pose: CastPose): TextureRegion? {
        val key = when (pose) {
            CastPose.LIFT -> 0
            CastPose.EXTEND -> 1
            CastPose.RECOVER -> 2
            else -> return null
        }
        val path = base+"kimi-cast.png"
        return regions.getOrPut("$path/$key") {
            val rect = kimiCast.get(key).asIntArray()
            TextureRegion(page(path),rect[0],rect[1],rect[2],rect[3])
        }
    }

    private val strip = FloatArray(8*20)

    fun paint(r:TextureRegion, x:Float, y:Float, h:Float, maxW:Float, flip:Boolean=false,
              level:Int=-1, tone:Color=Color.WHITE, phase:Float=0f, scale:Float=1f,
              pose:CastPose=CastPose.READY, flash:Float=0f) {
        val unit=min(h/r.regionHeight,maxW/r.regionWidth)
        val height=r.regionHeight*unit
        val width=r.regionWidth*unit
        fun sprite(dx:Float,dy:Float) {
            if (pose.lean == 0f) {
                batch.draw(r.texture,x-width*.5f+dx,y+dy,width,height,r.regionX,r.regionY,r.regionWidth,r.regionHeight,flip,false)
                return
            }
            val facing = if (flip) -1f else 1f
            val left = x-width*.5f+dx
            val u0 = if (flip) r.u2 else r.u
            val u1 = if (flip) r.u else r.u2
            for (i in 0 until 8) {
                val low=i/8f
                val high=(i+1)/8f
                val xl=left+facing*height*pose.bend(low)
                val xh=left+facing*height*pose.bend(high)
                val yl=y+dy+height*low
                val yh=y+dy+height*high
                val vl=r.v2+(r.v-r.v2)*low
                val vh=r.v2+(r.v-r.v2)*high
                val off=i*20
                val tint=batch.packedColor
                strip[off]=xl; strip[off+1]=yl; strip[off+2]=tint; strip[off+3]=u0; strip[off+4]=vl
                strip[off+5]=xh; strip[off+6]=yh; strip[off+7]=tint; strip[off+8]=u0; strip[off+9]=vh
                strip[off+10]=xh+width; strip[off+11]=yh; strip[off+12]=tint; strip[off+13]=u1; strip[off+14]=vh
                strip[off+15]=xl+width; strip[off+16]=yl; strip[off+17]=tint; strip[off+18]=u1; strip[off+19]=vl
            }
            batch.draw(r.texture,strip,0,strip.size)
        }
        // A wide low-opacity penumbra + a smaller bright rim, following the *current* pose.
        // The full-colour sprite is always drawn over both, never tinted.
        if(level>=0 && halo.isCompiled) {
            val power=(.027f+.025f*level+level*level*.008f)*scale*(.96f+.04f*sin(phase))
            val radius=(1.15f+1.24f*level)*height/145f
            batch.shader=halo
            batch.setBlendFunction(GL20.GL_SRC_ALPHA,GL20.GL_ONE)
            for(layer in 1..2) {
                val inner=layer==1
                val c=if(level==3 && inner) Color.GOLD else tone
                batch.setColor(c.r,c.g,c.b,power*(if(inner)1.2f else .46f))
                for(i in 0..9) {
                    val theta=.6283185f*i
                    val reach=radius*(if(inner) .65f else 1.72f)
                    sprite(cos(theta)*reach,sin(theta)*reach+if(inner) 0f else radius*.52f)
                }
            }
            batch.shader=null
            batch.setBlendFunction(GL20.GL_SRC_ALPHA,GL20.GL_ONE_MINUS_SRC_ALPHA)
            batch.color=Color.WHITE
        }
        sprite(0f,0f)
        if (flash > 0.01f && halo.isCompiled) {
            batch.shader = halo
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE)
            batch.setColor(1f, 1f, 1f, flash.coerceIn(0f, 0.85f))
            sprite(0f, 0f)
            batch.shader = null
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
            batch.color = Color.WHITE
        }
    }
    override fun dispose() {
        pages.values.forEach { it.dispose() }
        pages.clear()
        regions.clear()
        halo.dispose()
    }
}

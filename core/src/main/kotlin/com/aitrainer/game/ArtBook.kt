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

    fun paint(r:TextureRegion, x:Float, y:Float, h:Float, maxW:Float, flip:Boolean=false,
              level:Int=-1, tone:Color=Color.WHITE, phase:Float=0f, scale:Float=1f) {
        val unit=min(h/r.regionHeight,maxW/r.regionWidth)
        val height=r.regionHeight*unit
        val width=r.regionWidth*unit
        fun sprite(dx:Float,dy:Float) {
            batch.draw(r.texture,x-width*.5f+dx,y+dy,width,height,r.regionX,r.regionY,r.regionWidth,r.regionHeight,flip,false)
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
    }
    override fun dispose() {
        pages.values.forEach { it.dispose() }
        pages.clear()
        regions.clear()
        halo.dispose()
    }
}

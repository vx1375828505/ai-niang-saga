package com.aitrainer.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Affine2
import com.badlogic.gdx.utils.Disposable
import kotlin.math.*

/** A fixed illustrated street map. Only the 2D viewport scrolls. */
internal class City: Disposable {
    private val size=27f
    private val c=cos(.34f)
    private val s=sin(.34f)
    private val f=.71f
    private var cx=0f
    private var cy=0f
    private var paving:TextureRegion?=null
    private val transform=Affine2()
    private val landmark=listOf("assoc","launch","hq","valley","datacenter","exchange")
    fun x(a:Float,b:Float)=135+size*((a-cx)*c+(b-cy)*s)
    fun y(a:Float,b:Float)=249+size*((a-cx)*s-(b-cy)*c)*f
    fun at(x:Float,y:Float):Campaign.Cell {
        val u=(x-135)/size
        val w=(y-249)/(size*f)
        return Campaign.Cell((cx+u*c+w*s).roundToInt(),(cy+u*s-w*c).roundToInt())
    }
    fun center(px:Float,py:Float) { cx=px;cy=py }
    fun draw(batch:SpriteBatch, shapes:ShapeRenderer, art:ArtBook, px:Float,py:Float) {
        center(px,py)
        val ground=paving ?: TextureRegion(Texture(Gdx.files.internal("art/edition/packed/district.jpg")).apply {
            setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear)
        }).also { paving=it }
        // Texture and street lights share the inverse used for tapping.
        batch.begin()
        for(i in -1..2) for(j in -1..3) {
            val a=i*14f-.5f
            val b=j*14f+13.5f
            transform.apply {
                m00=size*c; m01=-size*s; m02=x(a,b)
                m10=size*s*f; m11=size*c*f; m12=y(a,b)
            }
            batch.draw(ground,14.015f,14.015f,transform)
        }
        batch.end()
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE_MINUS_SRC_ALPHA)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        fun line(i:Int,j:Int,vertical:Boolean,t:Float,offset:Float,w:Float) {
            val a=i+if(vertical)offset else 0f
            val b=j+if(vertical)0f else offset
            val u=if(vertical)0f else t
            val v=if(vertical)t else 0f
            shapes.rectLine(x(a-u,b-v),y(a-u,b-v),x(a+u,b+v),y(a+u,b+v),w)
        }
        val columns=max(0,px.toInt()-12)..min(Story.W-1,px.toInt()+12)
        val rows=max(0,py.toInt()-18)..min(Story.H-1,py.toInt()+18)
        for(j in rows)for(i in columns) {
            val a=x(i.toFloat(),j.toFloat())
            val b=y(i.toFloat(),j.toFloat())
            when(val k=Story.tile(i,j)) {
                '=',',' -> {
                    val ns=Story.tile(i,j-1)==k || Story.tile(i,j+1)==k
                    shapes.setColor(.025f,.055f,.115f,.58f)
                    line(i,j,ns,.52f,0f,if(ns)22f else 17f)
                    shapes.setColor(.98f,.76f,.49f,.68f)
                    line(i,j,ns,.21f,0f,.87f)
                    for(l in listOf(-.43f,.43f)) {
                        shapes.setColor(.36f,.81f,1f,.15f)
                        line(i,j,ns,.5f,l,3.3f)
                        shapes.setColor(.53f,.91f,1f,.68f)
                        line(i,j,ns,.49f,l,.69f)
                    }
                }
                '~' -> {
                    shapes.setColor(.04f,.34f,.48f,.76f)
                    line(i,j,true,.51f,0f,26.5f)
                    shapes.setColor(.28f,.82f,.98f,.55f)
                    shapes.rect(a-5,b,10f,.78f)
                }
                'T','W','H' -> {
                    shapes.setColor(.01f,.02f,.05f,.62f)
                    shapes.ellipse(a-15,b-6,30f,13f,24)
                }
            }
        }
        val hubX=x(14f,21f)
        val hubY=y(14f,21f)
        // Inlaid directions on the plaza visually join the ends of the four avenues.
        for(i in -4..4) if(abs(i)>=2) for(ns in listOf(true,false)) {
            val a=if(ns)14 else 14+i
            val b=if(ns)21+i else 21
            for(offset in listOf(-.43f,.43f)) {
                shapes.setColor(.28f,.59f,.79f,.14f)
                line(a,b,ns,.51f,offset,3f)
                shapes.setColor(.51f,.86f,.94f,.61f)
                line(a,b,ns,.48f,offset,.55f)
            }
            shapes.setColor(.67f,.79f,.92f,.56f)
            for(delta in -1..1)line(a,b,ns,.08f,delta*.14f,1f)
        }
        for(j in 0..1) for(i in 0 until 96) if(i%24 in 2..21) {
            val a=i*.06544985f
            val b=a+.063f
            val r=60f+j*4.8f
            shapes.setColor(.45f,.84f,1f,if(j==0).55f else .3f)
            shapes.rectLine(hubX+r*cos(a),hubY+.7f*r*sin(a),hubX+r*cos(b),hubY+.7f*r*sin(b),if(j==0).7f else 1.6f)
        }
        for(i in 0..4) {
            val r=56f-i*2.25f
            shapes.setColor(.14f,.71f,1f,.035f+i*.018f)
            shapes.ellipse(hubX-r,hubY-r*.68f,2*r,1.36f*r,76)
        }
        shapes.end()
        batch.begin()
        fun prop(n:Int,a:Float,b:Float,width:Float) {
            art.paint(art.cell("objects",n),a,b,1.22f*width,width)
        }
        for(j in rows)for(i in columns) {
            val a=x(i.toFloat(),j.toFloat())
            val b=y(i.toFloat(),j.toFloat())
            if(a !in -58f..328f)continue
            when(Story.tile(i,j)) {
                'T' -> {
                    val k=(i*17+j*23+i*j)%11
                    val border=i==0 || i==27 || j==0 || j==39
                    if(k==2 && !border && i>8)prop(5,a,b-5f,37f)
                    else prop(if(k%4==0 && i>7)3 else 1,a,b-6f,if(border)39f else 26f+k*.79f)
                }
                'W' -> art.paint(art.cell("objects",4),a,b-9f,37f,31f,true)
                'H' -> prop(2,a,b-4f,35f)
            }
        }
        for(b in Story.BUILDINGS) {
            val u=b.doorX.toFloat()
            val v=b.doorY.toFloat()
            if(abs(y(u,v)-240)>480 || abs(x(u,v)-135)>330)continue
            val width=if(b.id=="launch") 247f else 149f
            val dx=when(b.id) { "assoc"->24f; "launch"->25f; "hq"->9f; else->16f }
            art.paint(art.cell("landmarks",landmark.indexOf(b.id)),x(u,v)-dx,y(u,v)+1,width,width)
        }
        prop(0,hubX,hubY-26f,79f)
        batch.end()
    }
    override fun dispose(){paving?.texture?.dispose()}
}

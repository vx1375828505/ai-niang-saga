package com.aitrainer.game

import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.Disposable
import kotlin.math.*

/** One world unit is one story cell. Inverse ground projection also drives touch navigation. */
internal class City: Disposable {
    private val pitch=43f
    private val yaw=17f
    private val size=25.5f
    private val c=cos(yaw*.017453293f)
    private val s=sin(yaw*.017453293f)
    private val f=sin(pitch*.017453293f)
    private val v=cos(pitch*.017453293f)
    private var cx=0f
    private var cy=0f
    private val view=Matrix4()
    private val chunks=mutableMapOf<Int,Mesh>()
    private var blocks: Mesh?=null
    fun x(a: Float,b: Float)=135+size*((a-cx)*c+(b-cy)*s)
    fun y(a: Float,b: Float,h: Float=0f)=249+size*((s*(a-cx)-c*(b-cy))*f+h*v)
    fun at(x: Float,y: Float): Campaign.Cell {
        val u=(x-135)/size
        val w=(y-249)/(size*f)
        return Campaign.Cell((cx+u*c+w*s).roundToInt(),(cy+u*s-w*c).roundToInt())
    }

    fun draw(stage: Stage,px: Float,py: Float) {
        cx=px
        cy=py
        view.setToTranslation(135f,249f,0f).scale(size,size,size)
            .rotate(Vector3.X,pitch).rotate(Vector3.Y,yaw).translate(-px,0f,-py)
        var clear=true
        for(i in 0..4) for(j in 0..6) {
            val x=i*6
            val z=j*6
            if(abs(px-x-2.5f)>12 || abs(py-z-2.5f)>20) continue
            val m=chunks.getOrPut(i*7+j) {
                StudioMesh(7).apply {
                    for(a in x until min(x+6,Story.W)) for(b in z until min(z+6,Story.H)) plot(a,b)
                }.mesh()
            }
            stage.scenery(m,view,clear)
            clear=false
        }
        val mesh=blocks ?: StudioMesh(10).apply {
            box(14f,-.31f,19f,55f,.085f,55f,0x4CA9C1)
            for(b in Story.BUILDINGS) building(b)
            fountain(14f,21f)
        }.mesh().also { blocks=it }
        stage.scenery(mesh,view,false)
    }

    private fun StudioMesh.plot(i: Int,j: Int) {
        val x=i.toFloat()
        val z=j.toFloat()
        val code=Story.tile(i,j)
        val k=(i*123+j*730+i*j*17)%31
        fun floor(c: Int,h: Float=0f)=box(x,h-.15f,z,.5005f,.15f,.5005f,c)
        fun shadow(dx: Float,dz: Float,r: Float,c: Int)=ball(x+dx,.009f,z+dz,r,.014f,r*.81f,c,9)
        when(code) {
            '~' -> {
                floor(0x40B8CE,-.095f)
                if(k%3==0) box(x,-.082f,z,.23f,.015f,.024f,0xABF3E5)
            }
            '=',',' -> {
                floor(if(code=='=') 0x777E9B else 0xE2BE90)
                val ns=Story.tile(i,j-1)==code || Story.tile(i,j+1)==code
                if(code=='=') {
                    if(ns) box(x,.008f,z,.029f,.01f,.24f,0xFFE5A1)
                    else box(x,.008f,z,.24f,.01f,.029f,0xFFE5A1)
                    for(u in -1..1 step 2) {
                        if(ns && Story.tile(i+u,j)!=code) box(x+u*.48f,.035f,z,.046f,.06f,.5f,0xFFECD0)
                        if(!ns && Story.tile(i,j+u)!=code) box(x,.035f,z+u*.48f,.5f,.06f,.046f,0xFFECD0)
                    }
                }
            }
            'B','o','F','D','H' -> {
                floor(0xA4AFC4)
                box(x,.013f,z,.486f,.034f,.486f,if((i+j)%2==0)0xF2DBB8 else 0xF5E6CD)
                if(code=='H') {
                    box(x,.52f,z,.46f,.48f,.44f,0xFFF7E0)
                    box(x,1.04f,z,.56f,.1f,.55f,0xCF5371)
                    box(x,.58f,z+.45f,.29f,.07f,.025f,0xEC5167)
                    box(x,.58f,z+.45f,.07f,.29f,.025f,0xEC5167)
                }
            }
            'W' -> {
                floor(0x91C686)
                box(x,.52f,z,.27f,.54f,.5f,0x697393)
                box(x,1.09f,z,.32f,.07f,.52f,0xDBE0F6)
                if(j%2==0) box(x,1.25f,z,.19f,.16f,.21f,0x526078)
            }
            else -> {
                floor(if((i+j)%2==0)0x88D4A0 else 0x8DD6A1)
                if(code=='T') {
                    shadow(.17f,.16f,.62f,0x55A886)
                    val a=if(k%4==0) 0xF0909A else if(k%3==0) 0x469878 else 0x3BC29A
                    val b=if(k%4==0) 0xFFAFA9 else if(k%3==0) 0x85C76E else 0x87DB8C
                    val h=1f+k*.015f
                    rod(x,0f,z,x,h,z,.14f,.095f,0x9B5D4E)
                    ball(x,h,z,.62f,.67f,.62f,a,10)
                    ball(x-.17f,h+.25f,z-.12f,.52f,.56f,.5f,b,9)
                    ball(x+.27f,h+.08f,z+.12f,.36f,.36f,.37f,b)
                } else if(k%4==0) {
                    for(u in 0..2) ball(x-.32f+u*.13f,.04f,z-.12f+u*.09f,.069f,.088f,.056f,
                        if(k%3==0)0xFFE676 else 0xFFF6E3,5)
                }
            }
        }
    }

    private fun StudioMesh.fountain(x: Float,z: Float) {
        ball(x,.12f,z,1.55f,.26f,1.55f,0x7585AC,36)
        ball(x,.25f,z,1.48f,.245f,1.48f,0xFFF5D6,36)
        ball(x,.36f,z,1.34f,.17f,1.34f,0x41D3E4,36)
        rod(x,.4f,z,x,1.6f,z,.31f,.16f,0xE6E7FC)
        ball(x,1.38f,z,.78f,.22f,.78f,0xFCEAC6,24)
        ball(x,1.5f,z,.68f,.17f,.68f,0x5ADBF2,24)
        finish=2
        ball(x,1.95f,z,.29f,.43f,.29f,0x72F7FF,14)
        for(i in 0..7) {
            val a=cos(i*.785398f)
            val b=sin(i*.785398f)
            rod(x+.61f*a,1.52f,z+.61f*b,x+.88f*a,.48f,z+.88f*b,.04f,.089f,0x97F3FF)
        }
        finish=0
    }

    private fun StudioMesh.building(b: Story.Building) {
        val x=b.doorX.toFloat()
        val z=b.y+(b.h-1)/2f
        val w=b.w*.5f
        val d=b.h*.5f
        val theme=b.trim.toInt(16)
        val roof=b.roof.toInt(16)
        val facade=b.wall.toInt(16)
        val floors=when(b.id) { "hq"->4; "valley","assoc"->1; else->2 }
        val h=floors*1.03f+.58f
        box(x+.24f,.052f,z+.12f,w+.03f,.035f,d+.02f,0x8B9EA1)
        box(x,h*.5f,z,w-.23f,h*.5f,d-.23f,facade)
        for(u in 0 until floors) {
            val y=.67f+u*1.03f
            for(i in 0 until b.w) {
                val xx=b.x+i+.0f
                box(xx,y,z+d-.21f,.34f,.38f,.04f,0x233655)
                box(xx,y+.06f,z+d-.16f,.28f,.28f,.025f,if((i+u)%3==0)0xFFE59D else 0x78C5DD)
                box(xx,y+.22f,z+d-.13f,.27f,.024f,.013f,0xD4FAFF)
                box(xx,y,z+d-.13f,.022f,.32f,.018f,0x385A85)
            }
            for(j in 0 until b.h) {
                box(x-w+.22f,y,b.y+j+.0f,.044f,.36f,.32f,0x416591)
                box(x-w+.17f,y+.06f,b.y+j+.0f,.026f,.24f,.27f,0x93DBEA)
            }
            box(x,y+.55f,z,w-.12f,.079f,d-.1f,roof)
        }
        box(x,h,z,w,.14f,d,roof)
        box(x,h+.174f,z,w-.13f,.04f,d-.13f,theme)
        box(x,h+.25f,z,w-.24f,.074f,d-.22f,roof)
        for(j in -1..1 step 2) {
            box(x+j*.69f,.67f,z+d-.09f,.115f,.68f,.22f,0xFFF7DB)
            box(x+j*.245f,.58f,z+d-.075f,.224f,.57f,.06f,0x29436B)
            box(x+j*.245f,.68f,z+d,.19f,.36f,.04f,0x79DBF1)
        }
        box(x,1.38f,z+d,.98f,.114f,.39f,theme)
        box(x,.085f,z+d+.09f,.91f,.09f,.29f,0xF8EACC)
        if(b.id=="assoc" || b.id=="launch") {
            ball(x,h+.23f,z,1.08f,.79f,1.08f,0xA4E6F9,20)
            ball(x,h+1.14f,z,.21f,.25f,.21f,0xFFB23D,12)
        } else {
            box(x+.52f,h+.5f,z,.78f,.25f,.55f,0xF5ECD5)
            rod(x-.94f,h+.3f,z,x-.94f,h+1.46f,z,.04f,.03f,0x354878)
            ball(x-.94f,h+1.47f,z,.14f,.14f,.14f,0xFF985C)
        }
    }
    override fun dispose() {
        chunks.values.forEach { it.dispose() }
        blocks?.dispose()
    }
}

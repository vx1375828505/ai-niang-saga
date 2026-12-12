package com.aitrainer.game

import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.VertexAttribute
import com.badlogic.gdx.graphics.VertexAttributes.Usage
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.FloatArray as Floats
import com.badlogic.gdx.utils.ShortArray as Shorts
import kotlin.math.*

/** Indexed surfaces with analytic normals. Positions are stored in rest coordinates.
 * One static VBO per model, one transform index per rigid part. */
internal class StudioMesh(val detail: Int) {
    private val v = Floats(16384)
    private val ix = Shorts(8192)
    var joint = 0
    var finish = 0
    private val n = Vector3()
    fun mesh(): Mesh {
        check(v.size / 11 < 65535)
        return Mesh(true,v.size/11,ix.size,
            VertexAttribute.Position(), VertexAttribute.Normal(),
            VertexAttribute(Usage.Generic,4,"a_paint"),
            VertexAttribute(Usage.Generic,1,"a_joint",1)).apply {
            setVertices(v.items,0,v.size)
            setIndices(ix.items,0,ix.size)
        }
    }
    private fun pt(x: Float,y: Float,z: Float,nx: Float,ny: Float,nz: Float,c: Int) {
        n.set(nx,ny,nz).nor()
        v.add(x,y,z)
        v.add(n.x,n.y,n.z)
        v.add((c shr 16 and 255)/255f,(c shr 8 and 255)/255f,(c and 255)/255f)
        v.add(finish.toFloat(),joint.toFloat())
    }
    private fun stitch(count: Int) {
        val base=v.size/11-2*count
        for(i in 0 until count) {
            val a=base+i
            val b=base+(i+1)%count
            ix.add(a.toShort(),b.toShort(),(a+count).toShort())
            ix.add(b.toShort(),(b+count).toShort(),(a+count).toShort())
        }
    }
    fun ball(x: Float,y: Float,z: Float,w: Float,h: Float,d: Float,c: Int,
             count: Int=detail,roll: Float=0f) {
        val cs=cos(roll)
        val sn=sin(roll)
        val rows=max(4,count/2)
        for(k in 0..rows) {
            val a=(k.toFloat()/rows-.5f)*3.1415927f
            val r=cos(a)
            val b=sin(a)
            for(i in 0 until count) {
                val u=6.2831853f*i/count
                val p=r*sin(u)
                val q=r*cos(u)
                pt(x+w*p*cs-h*b*sn,y+h*b*cs+w*p*sn,z+d*q,
                    p/w*cs-b/h*sn,b/h*cs+p/w*sn,q/d,c)
            }
            if(k>0) stitch(count)
        }
    }
    // A tapered sweep. Rings are perpendicular to the segment axis and can blend at the joints.
    fun rod(x: Float,y: Float,z: Float,ex: Float,ey: Float,ez: Float,r: Float,t: Float,c: Int,
            count: Int=detail) {
        val dir=Vector3(ex-x,ey-y,ez-z)
        val slope=(r-t)/dir.len().coerceAtLeast(.01f)
        dir.nor()
        val a=Vector3(dir).crs(if(abs(dir.z)<.92f) Vector3.Z else Vector3.X).nor()
        val b=Vector3(dir).crs(a)
        for(j in 0..1) {
            val width=if(j==0) r else t
            for(i in 0 until count) {
                val s=sin(6.2831853f*i/count)
                val q=cos(6.2831853f*i/count)
                val nx=a.x*s+b.x*q
                val ny=a.y*s+b.y*q
                val nz=a.z*s+b.z*q
                pt((if(j==0)x else ex)+nx*width,(if(j==0)y else ey)+ny*width,
                    (if(j==0)z else ez)+nz*width,nx+dir.x*slope,ny+dir.y*slope,nz+dir.z*slope,c)
            }
            if(j>0) stitch(count)
        }
    }
    fun skirt(y: Float,h: Float,r: Float,t: Float,c: Int,folds: Int=12) {
        val count=folds*max(4,detail/2)
        for(j in 0..3) {
            val f=j/3f
            for(i in 0 until count) {
                val a=6.2831853f*i/count
                val w=cos(a*folds)
                val width=r+(t-r)*f+1.25f*w*(1-f)
                val normal=a+.54f*sin(a*folds)*(1-f)
                pt(sin(a)*width,y+f*h-w*.65f*(1-f),cos(a)*width*.8f,
                    sin(normal),(r-t)/h,cos(normal)*1.25f,c)
            }
            if(j>0) stitch(count)
        }
    }
    fun box(x: Float,y: Float,z: Float,w: Float,h: Float,d: Float,c: Int) {
        for(axis in 0..2) for(side in -1..1 step 2) {
            val base=v.size/11
            for(i in 0..3) {
                val p=if(i==0||i==3) -1 else 1
                val q=if(i<2) -1 else 1
                pt(x+w*(if(axis==0) side else p),y+h*(if(axis==1) side else q),
                    z+d*(if(axis==2) side else if(axis==0)p else q),
                    if(axis==0)side.toFloat() else 0f,if(axis==1)side.toFloat() else 0f,
                    if(axis==2)side.toFloat() else 0f,c)
            }
            ix.add(base.toShort(),(base+1).toShort(),(base+2).toShort())
            ix.add(base.toShort(),(base+2).toShort(),(base+3).toShort())
        }
    }
}

package com.aitrainer.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.*
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.Disposable
import kotlin.math.*

/** Orthographic figurine stage. World and UI share screen coordinates, not a depth buffer. */
internal class Stage(private val camera: OrthographicCamera): Disposable {
    private val shader=ShaderProgram(VERTEX,FRAGMENT)
    private val pose=Array(13) { Matrix4() }
    private val palette=FloatArray(16*pose.size)
    private val models=LinkedHashMap<String,Mesh>(24,.75f,true)
    val ready get() = shader.isCompiled && Gdx.graphics.bufferFormat.depth>0
    init { if(!ready) Gdx.app.error("Studio","No depth buffer or shader: "+shader.log) }

    private fun cached(key: String,build: ()->Mesh): Mesh = models.getOrPut(key) {
        if(models.size>=20) models.remove(models.keys.first())?.dispose()
        build()
    }
    fun draw(id: String,x: Float,y: Float,height: Float,clock: Float,yaw: Float=0f,
             fx: SkillFx?=null,enemy: Boolean=false,soft: Boolean=true,
             custom: BattleRig.Look?=null,stride: Float=0f,effort: Int=0): Boolean {
        if(!ready || height<1f) return false
        val beast=Wild.byId[id]
        val look=custom ?: BattleRig.looks[id]
        if(look==null && beast==null) return false
        val small=height<55
        val key=if(custom==null) "$id/$small" else "$id/$small/$custom"
        val mesh=cached(key) {
            if(beast!=null) Figurines.beast(id,Color.rgb888(beast.color),small)
            else Figurines.build(id,requireNotNull(look),small)
        }
        val seed=id.hashCode() and 255
        val phase=clock*(2.3f+seed%5*.13f)+seed
        val wave=sin(phase)
        val t=if(fx!=null && fx.enemy==enemy) fx.time else 0f
        val hurt=if(fx!=null && fx.enemy!=enemy && fx.damage>0) sin(fx.hit*3.14159f) else 0f
        fun ease(z: Float)=z.coerceIn(0f,1f).let { it*it*(3-2*it) }
        val wind=ease(t/.21f)*(1-ease((t-.21f)/.2f))
        val cast=ease((t-.18f)/.24f)*(1-ease((t-.58f)/.42f))
        val lift=sin(3.14159f*ease((t-.18f)/.61f))
        val intensity=if(soft) .78f else 1f
        val unit=height/116f
        val hover=if(beast!=null) (wave*3+4) else 0f
        pose[0].setToTranslation(x,y+unit*(hover+lift*5*intensity),0f).scale(unit,unit,unit)
            .rotate(Vector3.X,5f).rotate(Vector3.Y,yaw+1.7f*wave)
        pose[1].set(pose[0]).translate(0f,33f+wave*.64f-wind*3-hurt*1.8f,0f)
            .rotate(Vector3.X,(wind*10+cast*3-hurt*11)*intensity)
            .rotate(Vector3.Z,(if(enemy)-1 else 1)*(wind*5-cast*5+hurt*7)*intensity)
            .rotate(Vector3.Y,if(enemy) 13f*wind-8*cast else 8f*cast-13*wind).translate(0f,-33f,0f)
        pose[2].set(pose[1]).translate(0f,56f,0f)
            .rotate(Vector3.Z,2.8f*wave+hurt*7-wind*5)
            .rotate(Vector3.Y,4*sin(phase*.71f)).rotate(Vector3.X,-4f-4f*cast+wind*6).translate(0f,-56f,0f)
        for(i in 0..1) {
            val u=i*2f-1f
            val main=if((i==0)==enemy || fx?.signature!=null) 1f else .26f
            val swing=cast*main
            pose[3+i].set(pose[2]).translate(u*22,81f,0f).rotate(Vector3.Z,u*(sin(phase-.8f)*3+lift*9))
                .rotate(Vector3.X,wind*7-12*lift).translate(-u*22,-81f,0f)
            val dy=if(beast==null)50f else 55f
            pose[5+i].set(pose[1]).translate(u*11,dy,0f)
                .rotate(Vector3.Z,u*(if(beast==null) 6f+wave*3+75*swing+11*wind else wave*10f+cast*22f))
                .rotate(Vector3.X,18*stride*u-29*wind-16*swing)
                .translate(-u*11,-dy,0f)
            pose[7+i].set(pose[5+i]).translate(u*14,39f,1f)
                .rotate(Vector3.X,-6f-62*wind).rotate(Vector3.Z,u*(swing*25+wave*2))
                .translate(-u*14,-39f,-1f)
            pose[9+i].set(pose[0]).translate(u*6,33f,0f).rotate(Vector3.X,u*stride*28-22*wind-11*lift)
                .translate(-u*6,-33f,0f)
            pose[11+i].set(pose[9+i]).translate(u*7,17f,0f).rotate(Vector3.X,43*wind+lift*24+max(0f,u*stride)*20)
                .translate(-u*7,-17f,0f)
        }
        val blink=max(max(wind,hurt),1-ease(abs((clock+seed*.37f)%3.53f-.14f)/.105f))
        val color=look?.let { Figurines.mix(it.hair,it.trim,4) } ?: 0
        render(mesh,color,blink,cast,effort)
        return true
    }

    fun scenery(mesh: Mesh,view: Matrix4,clear: Boolean) {
        pose[0].set(view)
        render(mesh,0,0f,0f,0,clear)
    }

    private fun render(mesh: Mesh,color: Int,blink: Float,cast: Float,level: Int,clear: Boolean=true) {
        val gl=Gdx.gl
        gl.glDepthMask(true)
        if(clear) gl.glClear(GL20.GL_DEPTH_BUFFER_BIT)
        gl.glEnable(GL20.GL_DEPTH_TEST)
        gl.glDepthFunc(GL20.GL_LEQUAL)
        gl.glDisable(GL20.GL_BLEND)
        shader.bind()
        for(i in pose.indices) pose[i].getValues().copyInto(palette,i*16)
        shader.setUniformMatrix4fv("u_pose[0]",palette,0,palette.size)
        shader.setUniformf("u_screen",camera.viewportWidth,camera.viewportHeight)
        shader.setUniformf("u_expression",blink,cast,level.toFloat())
        shader.setUniformf("u_eye",(color shr 16)/255f,(color shr 8 and 255)/255f,(color and 255)/255f)
        mesh.render(shader,GL20.GL_TRIANGLES)
        gl.glDisable(GL20.GL_DEPTH_TEST)
        gl.glEnable(GL20.GL_BLEND)
        gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE_MINUS_SRC_ALPHA)
    }

    override fun dispose() {
        shader.dispose()
        models.values.forEach { it.dispose() }
        models.clear()
    }

    private companion object {
        const val VERTEX="""
        attribute vec3 a_position;
        attribute vec3 a_normal;
        attribute vec4 a_paint;
        attribute float a_joint;
        uniform mat4 u_pose[13];
        uniform vec2 u_screen;
        varying vec4 paint;
        varying vec3 local;
        varying vec3 normal;
        void main() {
            mat4 model=u_pose[int(a_joint+0.5)];
            vec3 p=(model*vec4(a_position,1.0)).xyz;
            normal=normalize((model*vec4(a_normal,0.0)).xyz);
            local=a_position;
            paint=a_paint;
            gl_Position=vec4((p.xy-vec2(135.,240.))*2.0/u_screen,-p.z/1500.0,1.);
        }
        """
        const val FRAGMENT="""
        #ifdef GL_ES
        precision mediump float;
        #endif
        varying vec4 paint;
        varying vec3 local;
        varying vec3 normal;
        uniform vec3 u_expression;
        uniform vec3 u_eye;
        float oval(vec2 p, vec2 size) {
            return 1.-smoothstep(.92,1.05,length(p/size));
        }
        vec3 face(vec3 col) {
            vec2 p=vec2(abs(local.x),local.y-73.);
            vec2 q=p-vec2(10.35,1.5);
            vec3 ink=vec3(.135,.086,.21);
            col=mix(col,vec3(1.,.465,.45),.54*(1.-smoothstep(.08,1.,length((p-vec2(15.,-5.))/vec2(6.,3.1)))));
            float lid=1.-u_expression.x;
            vec2 e=q-vec2(0.,1.6*(1.-lid));
            float angle=q.x*(.065+.22*u_expression.y);
            e.y-=angle;
            col=mix(col,ink,oval(e-vec2(0.,.47),vec2(6.8,1.05+6.76*lid)));
            col=mix(col,vec3(1.,.975,.97),oval(e+vec2(.1,.32),vec2(6.43,.12+6.40*lid))*smoothstep(.07,.27,lid));
            if (lid>.15) {
                vec2 uv=(e+vec2(.72,.0))/vec2(5.23,6.6*lid);
                vec3 iris=mix(ink,u_eye*.92+vec3(.06,.06,.12),smoothstep(-.55,.91,-uv.y));
                iris=mix(iris,ink,smoothstep(.8,1.,length(uv)));
                iris=mix(iris,ink,oval(uv-vec2(0.,.13),vec2(.52,.66)));
                iris=mix(iris,vec3(1.),oval(uv-vec2(-.32*sign(local.x),.49),vec2(.30,.23)));
                iris+=vec3(.48,.47,.40)*oval(uv-vec2(.46,-.42),vec2(.17,.13));
                col=mix(col,iris,1.-smoothstep(.96,1.04,length(uv)));
            }
            col=mix(col,ink,oval(vec2(q.x-5.7,q.y-.53*(q.x-5.7)-6.*lid-2.),vec2(2.35,.72)));
            col=mix(col,ink,.73*oval(vec2(q.x,q.y-10.5-.14*q.x+.043*q.x*q.x),vec2(4.4,.62)));
            float smile=abs(p.y+7.5-.14*p.x*p.x);
            float mouth=(1.-smoothstep(.32,.69,smile))*(1.-smoothstep(2.0,2.9,p.x));
            col=mix(col,vec3(.54,.17,.19),max(mouth,oval(p-vec2(0.,-7.7),vec2(2.25,.12+2.6*u_expression.y))));
            return col;
        }
        void main() {
            vec3 n=normalize(normal);
            float light=dot(n,normalize(vec3(-.56,.82,.58)));
            float front=clamp(n.z,0.,1.);
            float edge=pow(1.-front,3.);
            float lit=smoothstep(-.37,.85,light);
            vec3 rgb=paint.rgb*mix(vec3(.55,.51,.71),vec3(1.08,1.045,.99),lit);
            rgb+=vec3(.052,.032,.066)*(1.-lit);
            vec3 h=normalize(vec3(-.33,.55,.84));
            float spec=max(0.,dot(n,h));
            float gloss=paint.a>1.5 ? .42 : .085;
            rgb+=vec3(1.,.91,.79)*gloss*pow(spec,29.);
            if(paint.a>2.5 && paint.a<3.5)
                rgb+=vec3(.17,.15,.19)*smoothstep(.64,.89,front)*pow(max(0.,1.-abs(n.y-.27)),18.);
            if(paint.a>.5 && paint.a<1.5) {
                rgb=paint.rgb*mix(vec3(.91,.79,.8),vec3(1.05,1.04,1.04),.39+.6*lit);
                if(local.z>4.) rgb=face(rgb);
            }
            vec3 rim=mix(vec3(.44,.67,1.),vec3(1.,.73,.29),step(2.5,u_expression.z));
            rgb+=rim*(.24+.11*u_expression.z)*edge*smoothstep(-.65,.4,n.x+n.y*.77);
            rgb*=1.-.23*smoothstep(.87,1.,edge);
            gl_FragColor=vec4(rgb,1.);
        }
        """
    }
}

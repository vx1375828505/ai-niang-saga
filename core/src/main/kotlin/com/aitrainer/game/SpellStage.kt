package com.aitrainer.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.utils.Disposable
import kotlin.math.*

/** Portrait battle compositor. All positions belong to the same 270-unit camera as the actors. */
internal class SpellStage(private val batch: SpriteBatch) : Disposable, SpellLayers {
    private fun asset(name: String) = Gdx.files.internal("art/vfx/$name")
    val score = SpellScore(asset("sheets.txt").readString(), asset("score.txt").readString())
    val vfx = VfxEmitter()
    val pool = VfxParticlePool()
    val bossShow = BossShowController()

    fun tickVfx(dt: Float) {
        pool.update(dt)
        bossShow.tick(dt)
    }

    fun clearVfx() {
        pool.clear()
        bossShow.clear()
    }

    fun triggerBossIntro(
        bossNodeId: String?,
        x: Float = 196f,
        y: Float = 328f,
        h: Float = 116f,
        soft: Boolean = false,
        motion: Boolean = true
    ): Boolean {
        val started = bossShow.trigger(
            kind = EnergyMappings.BossShowKind.INTRO,
            x = x,
            y = y,
            h = h,
            soft = soft,
            motion = motion,
            bossNodeId = bossNodeId
        )
        // 可选 energy4 名牌扫光：独立轻叠层，不覆盖 INTRO；缺图时 drawBossEvent 静默跳过
        bossShow.scheduleNameSweep(
            bossNodeId = bossNodeId,
            x = 135f,
            y = y + h * 0.42f,
            h = h * 0.72f,
            soft = soft,
            motion = motion
        )
        return started
    }

    fun triggerBossDefeat(
        storyBoss: Boolean,
        bossNodeId: String? = null,
        x: Float = 196f,
        y: Float = 328f,
        h: Float = 112f,
        soft: Boolean = false,
        motion: Boolean = true
    ): Boolean = bossShow.trigger(
        bossNodeId = bossNodeId,
        kind = if (storyBoss) EnergyMappings.BossShowKind.DEFEAT_STORY else EnergyMappings.BossShowKind.DEFEAT_COMPANY,
        x = x,
        y = y,
        h = h,
        soft = soft,
        motion = motion
    )

    fun skipBossShow() = bossShow.skip()

    fun drawAwaken(
        x: Float,
        y: Float,
        h: Float,
        t: Float,
        soft: Boolean,
        bossNodeId: String? = null,
        motion: Boolean = true
    ) {
        if (!motion) return
        vfx.drawAwakenAura(batch, x, y, h, t, soft)
        bossShow.trigger(
            kind = EnergyMappings.BossShowKind.PHASE2,
            x = x,
            y = y,
            h = h,
            soft = soft,
            motion = motion,
            bossNodeId = bossNodeId
        )
    }

    /**
     * T64 boss staging / settlement event renderer (intro, phase-2, defeat, recruit, conquer,
     * and optional energy4 sweep/coin-rain/team-levelup). Returns false safely if atlas is absent
     * so callers keep portraits, soft/motion settings, and ResultBanner intact.
     */
    fun drawBossEvent(
        kind: EnergyMappings.BossShowKind,
        x: Float,
        y: Float,
        h: Float,
        progress: Float,
        soft: Boolean,
        bossNodeId: String? = null
    ): Boolean {
        val t = progress.coerceIn(0f, 1f)
        if (t <= 0f || t >= 1f) return false
        val entries = EnergyMappings.bossShowEntries(kind, bossNodeId, energyIndex)
            .filter { hasEnergyArt(it) }
        if (entries.isEmpty()) return false
        val fade = sin(t * 3.14159f) * (if (soft) .72f else .94f)
        if (fade <= .01f) return false
        val oldShader = batch.shader
        val oldColor = batch.packedColor
        val src = batch.blendSrcFunc
        val dst = batch.blendDstFunc
        val sa = batch.blendSrcFuncAlpha
        val da = batch.blendDstFuncAlpha
        batch.shader = null
        batch.setBlendFunctionSeparate(GL20.GL_SRC_ALPHA, GL20.GL_ONE, GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA)
        batch.begin()
        entries.forEachIndexed { idx, entry ->
            val reg = imageFor(EnergyArt.atlasToken(entry))
            val scale = if (idx == 0) (.82f + .36f * t) else (.65f + .62f * t)
            val size = h * scale * (if (soft) .88f else 1f)
            val a = fade * (if (idx == 0) 1f else .82f)
            batch.setColor(1f, 1f, 1f, a.coerceIn(0f, 1f))
            batch.draw(reg, x - size * .5f, y - size * .18f, size, size)
        }
        batch.end()
        batch.packedColor = oldColor
        batch.shader = oldShader
        batch.setBlendFunctionSeparate(src, dst, sa, da)
        return true
    }
    val energyIndex: EnergyArt.AtlasIndex = EnergyArt.loadIndex({ name ->
        asset(name).takeIf { it.exists() }?.readString("UTF-8")
    })
    private val images = mutableMapOf<String, TextureRegion>()
    private val textures = mutableMapOf<Int, Texture>()
    private val energyTextures = mutableMapOf<String, Texture>()
    private val failedEnergyAtlases = mutableSetOf<String>()
    private val nameToPage: Map<String, Int> = buildMap {
        score.pages.forEachIndexed { page, names ->
            names.forEach { name -> put(name, page) }
        }
    }

    private fun ensureEnergyAtlas(atlas: String): Boolean {
        if (atlas in energyTextures) return true
        if (atlas in failedEnergyAtlases) return false
        val png = asset("$atlas.png")
        if (!png.exists()) {
            failedEnergyAtlases += atlas
            return false
        }
        val tex = Texture(png)
        tex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        energyTextures[atlas] = tex
        val cw = tex.width / 4
        val ch = tex.height / 4
        val cells = energyIndex.pages[atlas]
            ?: if (atlas == EnergyArt.LEGACY_ATLAS) EnergyArt.keys else emptyList()
        cells.forEachIndexed { i, name ->
            if (name != null && i in 0 until 16) {
                val reg = TextureRegion(tex, (i % 4) * cw, (i / 4) * ch, cw, ch)
                images["$atlas:$name"] = reg
                if (atlas == EnergyArt.LEGACY_ATLAS) images[name] = reg
            }
        }
        return true
    }

    private fun hasEnergyArt(entry: EnergyArt.Entry): Boolean =
        ensureEnergyAtlas(entry.atlas) && EnergyArt.atlasToken(entry) in images

    private fun imageFor(id: String): TextureRegion {
        images[id]?.let { return it }
        val sep = id.indexOf(':')
        if (sep > 0) {
            val atlas = id.substring(0, sep)
            if (ensureEnergyAtlas(atlas)) {
                images[id]?.let { return it }
            }
        }
        if (id in EnergyArt.keys && ensureEnergyAtlas(EnergyArt.LEGACY_ATLAS)) {
            return images.getValue(id)
        }
        val page = nameToPage.getValue(id)
        if (page !in textures) {
            val tex = Texture(asset("sheet$page.png"))
            tex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
            textures[page] = tex
            // Round each boundary independently. The source paintings are not powers of two.
            score.pages[page].forEachIndexed { i, name ->
                val x = i % 4 * tex.width / 4
                val y = i / 4 * tex.height / 4
                images[name] = TextureRegion(tex, x + 2, y + 2, (i % 4 + 1) * tex.width / 4 - x - 4, (i / 4 + 1) * tex.height / 4 - y - 4)
            }
        }
        return images.getValue(id)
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
    private val sparks = Pixmap(24,24,Pixmap.Format.RGBA8888).let { pix ->
        for (y in 0 until 24) for (x in 0 until 24) {
            val dx = (x-11.5f)/12f
            val dy = (y-11.5f)/12f
            val d = (abs(dx)*.83f+abs(dy)*1.5f)
            val value = (1f-d).coerceIn(0f,1f)
            pix.setColor(1f,1f,1f,sqrt(value))
            pix.drawPixel(x,y)
        }
        Texture(pix).also { tex ->
            tex.setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear)
            pix.dispose()
        }
    }
    private val spark = TextureRegion(sparks)
    val ready get() = light.isCompiled
    override fun dispose() {
        light.dispose()
        sparks.dispose()
        vfx.dispose()
        textures.values.forEach { it.dispose() }
        textures.clear()
        energyTextures.values.forEach { it.dispose() }
        energyTextures.clear()
        failedEnergyAtlases.clear()
        images.clear()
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

    // The particle pass reuses the original choreography as a path sampler. It
    // doesn't emit its own beam or duplicate the atlas layers.
    private var sampleSubject: String? = null
    private var sampleLimit = 0
    private var sampleLane = 0
    private var sampleTime = 0f
    private var sampleAge = 0f
    private var sampleSalt = 0

    /** u=0 is the hand, u=1 the opponent's contact point. dy is in screen units. */
    override fun show(id: String, u: Float, dy: Float, width: Float, opacity: Float,
                      turn: Float, height: Float, flip: Boolean) {
        if (opacity < .01f || width < 1f || height < 1f) return
        sampleSubject?.let { subject ->
            if (id == subject && sampleLane < sampleLimit) {
                val mote = CastParticles.trail(sampleTime,sampleAge,sampleLane++,u,dy,width,sampleSalt)
                drawSpark(mote,opacity)
            }
            return
        }
        val x = origin + direction*reach*u
        val y = start + lift*phase(u) + dy
        batch.setColor(1f,1f,1f,phase(opacity*intensity))
        batch.draw(imageFor(id),x-width/2,y-height/2,width/2,height/2,width,height,
            if (flip) -direction else direction,1f,turn*direction)
    }

    // Behind the active portrait, before labels and gauges. Black is transparent under addition.
    fun charge(x: Float, y: Float, h: Float, level: Int, t: Float, soft: Boolean, motion: Staging.Motion? = null) {
        if (t <= 0f || t >= .8f) return
        if (motion != null) vfx.drawRune(batch, motion, x, y, h, t, soft)
        val power = EnergyArt.strength(level)
        val pulse = sin(t/.8f*3.14159f)
        val opacity = power*pulse*(if (soft) .68f else 1f)
        val size = h*(.96f+.29f*power+.08f*pulse)
        val oldColor = batch.packedColor
        val src = batch.blendSrcFunc
        val dst = batch.blendDstFunc
        val a = batch.blendSrcFuncAlpha
        val b = batch.blendDstFuncAlpha
        batch.setBlendFunctionSeparate(GL20.GL_SRC_ALPHA,GL20.GL_ONE,GL20.GL_ONE,GL20.GL_ONE_MINUS_SRC_ALPHA)
        batch.begin()
        fun layer(i: Int, bottom: Float, width: Float, height: Float, alpha: Float) {
            batch.setColor(1f,1f,1f,alpha)
            batch.draw(imageFor(EnergyArt.keys[i]),x-width*.5f,bottom,width,height)
        }
        layer(EnergyArt.aura(level),y-size*.10f,size*.87f,size,opacity)
        layer(6,y-h*.09f,size*.92f,size*.24f,opacity*.82f)
        if (level >= 2) layer(7,y+h*(t*.13f-.04f),size*.78f,size*.91f,opacity*.5f)
        batch.end()
        batch.packedColor = oldColor
        batch.setBlendFunctionSeparate(src,dst,a,b)
    }

    fun draw(fx: SkillFx?, soft: Boolean, preview: Boolean, readings: List<BattleFeedback.Reading>, effort: Int, bossNodeId: String? = null) {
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
            align(fx,preview)
            when (val activeArt = resolveActiveEnergyArt(fx.enemy, fx.actor, fx.skill, bossNodeId, energyIndex, ::hasEnergyArt)) {
                is ActiveArt.Ultimate -> ultimateArt(activeArt.entry, fx.time, soft)
                is ActiveArt.BossMove -> bossMoveArt(activeArt.entry, fx.time, soft, fx.selfDirected)
                ActiveArt.Generic -> animate(score.resolve(requireNotNull(fx.actor),fx.skill,fx.rank),fx.time,fx.signature != null,soft,direction)
            }
            if (fx.damage > 0 && !fx.selfDirected) {
                for (i in (fx.contacts-1) downTo 0) {
                    val age = (fx.time-fx.contactAt(i))/.26f
                    if (age < 0f) continue
                    contactArt(effort,age,soft)
                    break
                }
            }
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
            val cx = origin + direction * 0f
            val cy = start
            if (!vfx.drawMark(batch, mark, cx, cy, size * (.68f + .42f * ease(t * 4f)), r.opacity * .86f)) {
                show(mark, 0f, 0f, size * (.68f + .42f * ease(t * 4f)), r.opacity * .76f)
            }
        }
        batch.end()
        vfx.drawPool(batch, pool)
        bossShow.active?.let { show ->
            val p = show.progress()
            if (p != null) {
                drawBossEvent(show.kind, show.x, show.y, show.h, p, soft || show.soft, show.bossNodeId)
            }
        }
        bossShow.sweepActive?.let { sweep ->
            val p = sweep.progress()
            if (p != null) {
                drawBossEvent(sweep.kind, sweep.x, sweep.y, sweep.h, p, soft || sweep.soft, sweep.bossNodeId)
            }
        }
        batch.packedColor = color
        batch.shader = previous
        batch.setBlendFunctionSeparate(src,dst,srcAlpha,dstAlpha)
    }

    private fun align(fx: SkillFx, preview: Boolean) {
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
    }

    private var sparkleR=1f
    private var sparkleG=1f
    private var sparkleB=1f

    private fun drawSpark(m: CastParticles.Mote, opacity: Float) {
        // Self-targeted spells still get a local scatter around the barrier.
        val x = origin+direction*(if(reach==0f) 26f else reach)*m.u
        val y = start+lift*phase(m.u)+m.dy
        val hudMask=ease((y-274f)/15f)*(1f-ease((y-360f)/18f))
        val alpha=m.alpha*opacity*hudMask*intensity
        if (alpha < .015f) return
        batch.setColor(sparkleR,sparkleG,sparkleB,alpha)
        val r=m.size*.5f
        batch.draw(spark,x-r,y-r,r,r,m.size,m.size,1f,1f,m.angle*direction)
    }

    /** Added particles are behind performers and below the HUD. Original SpellStage is unchanged. */
    fun drawParticles(fx: SkillFx?, soft: Boolean, preview: Boolean, bossNodeId: String? = null) {
        if (fx == null || fx.time < .16f || fx.time >= 1f) return
        if (shouldSuppressGenericParticles(fx.enemy, fx.actor, fx.skill, bossNodeId, energyIndex, ::hasEnergyArt)) return
        val spell = score.resolve(requireNotNull(fx.actor),fx.skill,fx.rank)
        val t=fx.time
        align(fx,preview)
        if (fx.selfDirected && fx.enemy) start = 313f
        val oldColor=batch.packedColor
        val src=batch.blendSrcFunc
        val dst=batch.blendDstFunc
        val srcAlpha=batch.blendSrcFuncAlpha
        val dstAlpha=batch.blendDstFuncAlpha
        intensity=if(soft) .57f else .94f
        sparkleR=.44f+.56f*fx.tint.r
        sparkleG=.48f+.52f*fx.tint.g
        sparkleB=.54f+.46f*fx.tint.b
        batch.setBlendFunctionSeparate(GL20.GL_SRC_ALPHA,GL20.GL_ONE,
            GL20.GL_ONE,GL20.GL_ONE_MINUS_SRC_ALPHA)
        batch.begin()
        sampleSalt=(spell.motion.ordinal*113+spell.subject.hashCode())
        val samples=if(soft) 4 else 8
        sampleLimit=if(soft) 2 else 4
        sampleSubject=spell.particleSubject()
        for (i in 0 until samples) {
            sampleTime=t-i*.025f
            if (sampleTime < .16f || sampleTime > SkillFx.CONTACT) continue
            sampleAge=i/samples.toFloat()
            sampleLane=0
            animate(spell,sampleTime,fx.signature!=null,soft,direction)
        }
        sampleSubject=null
        if (fx.damage > 0 || fx.selfDirected) {
            // Each real impact gets a scatter, including separated damage beats.
            val center=when {
                fx.selfDirected -> .54f
                spell.motion==Motion.veil -> .18f
                spell.motion==Motion.pull -> .33f
                else -> .97f
            }
            for (i in (fx.contacts-1) downTo 0) {
                val age=(t-fx.contactAt(i))/.26f
                if (age < 0f) continue
                if (age >= 1f) break
                val count=if(soft) 8 else 16
                for (j in 0 until count) drawSpark(CastParticles.burst(age,j,center,sampleSalt+i*13),.82f)
                // Overlapping contacts share one particle budget on Android.
                break
            }
        }
        batch.end()
        batch.packedColor=oldColor
        batch.setBlendFunctionSeparate(src,dst,srcAlpha,dstAlpha)
    }

    sealed class ActiveArt {
        data class Ultimate(val entry: EnergyArt.Entry) : ActiveArt()
        data class BossMove(val entry: EnergyArt.Entry) : ActiveArt()
        object Generic : ActiveArt()
    }

    companion object {
        /** 统一 draw 与 drawParticles 的多图集可用性判断：映射非空且实际纹理/槽位存在才接管绘制。 */
        fun resolveActiveEnergyArt(
            enemy: Boolean,
            actor: String?,
            skill: String,
            bossNodeId: String?,
            index: EnergyArt.AtlasIndex,
            hasArt: (EnergyArt.Entry) -> Boolean
        ): ActiveArt {
            val ult = if (enemy) {
                EnergyArt.resolveUltimate(actor, skill, bossNodeId, enemy = true, index = index)
            } else {
                EnergyMappings.aiUltimate(actor, skill, index)
            }
            if (ult != null && hasArt(ult)) return ActiveArt.Ultimate(ult)
            val bossMove = if (ult == null && enemy && skill != "ult") {
                EnergyMappings.bossMove(skill, index)
            } else null
            if (bossMove != null && hasArt(bossMove)) return ActiveArt.BossMove(bossMove)
            return ActiveArt.Generic
        }

        fun shouldSuppressGenericParticles(
            enemy: Boolean,
            actor: String?,
            skill: String,
            bossNodeId: String?,
            index: EnergyArt.AtlasIndex,
            hasArt: (EnergyArt.Entry) -> Boolean
        ): Boolean = resolveActiveEnergyArt(enemy, actor, skill, bossNodeId, index, hasArt) != ActiveArt.Generic
    }

}

package com.aitrainer.game.world

import com.aitrainer.game.Hud
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Disposable
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure simulation + LibGDX overlay renderer for T39 weather & day/night visuals.
 *
 * Consumes T38 [WeatherVisuals], smoothly interpolates ambient light/tint, drives
 * rain/wind particles and storm lightning flashes, and automatically loads optional
 * `art/world/weather/{rain,wind,lightning}.png` sprites when present (T40).
 */
class WeatherOverlay(private val random: Random = Random.Default) : Disposable {
    internal data class RainDrop(
        var x: Float,
        var y: Float,
        var speed: Float,
        var length: Float,
        var alpha: Float
    )

    internal data class WindWisp(
        var x: Float,
        var y: Float,
        var speed: Float,
        var length: Float,
        var phase: Float,
        var alpha: Float
    )

    internal data class Scrim(val r: Float, val g: Float, val b: Float, val a: Float)

    private var texturesLoaded = false
    private var rainTex: Texture? = null
    private var windTex: Texture? = null
    private var lightningTex: Texture? = null
    private val nightTextures = mutableMapOf<NightLights.Kind, Texture?>()

    private var curBrightness = 1f
    private var curTintR = 0f
    private var curTintG = 0f
    private var curTintB = 0f
    private var curTintA = 0f
    private var curRain = 0f
    private var curWind = 0f

    internal var flashTimer = 0f
        private set
    internal var nextLightningSec = -1f
        private set
    internal var boltSeed = 0
        private set
    private var animClock = 0f

    private val drops = List(72) {
        RainDrop(
            x = random.nextFloat() * 270f,
            y = random.nextFloat() * 480f,
            speed = 240f + random.nextFloat() * 140f,
            length = 9f + random.nextFloat() * 9f,
            alpha = 0.28f + random.nextFloat() * 0.34f
        )
    }

    private val wisps = List(28) {
        WindWisp(
            x = random.nextFloat() * 270f,
            y = random.nextFloat() * 480f,
            speed = 110f + random.nextFloat() * 120f,
            length = 16f + random.nextFloat() * 22f,
            phase = random.nextFloat() * 6.28318f,
            alpha = 0.16f + random.nextFloat() * 0.24f
        )
    }

    private fun ensureTextures() {
        if (texturesLoaded) return
        texturesLoaded = true
        rainTex = loadOptionalTexture("art/world/weather/rain.png")
        windTex = loadOptionalTexture("art/world/weather/wind.png")
        lightningTex = loadOptionalTexture("art/world/weather/lightning.png")
        for (kind in NightLights.Kind.entries) {
            nightTextures[kind] = loadOptionalTexture(kind.assetPath)
        }
    }

    private fun loadOptionalTexture(path: String): Texture? {
        return try {
            val file = Gdx.files?.internal(path) ?: return null
            if (!file.exists()) null else Texture(file).apply {
                setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
            }
        } catch (_: Throwable) {
            null
        }
    }

    /** Snaps visual interpolation directly to [visuals] (useful on map loads or smoke shots). */
    fun snap(visuals: WeatherVisuals) {
        curBrightness = visuals.brightness.coerceIn(0f, 1.2f)
        curTintR = visuals.ambientTint.r
        curTintG = visuals.ambientTint.g
        curTintB = visuals.ambientTint.b
        curTintA = visuals.ambientTint.a
        curRain = visuals.rainDensity.coerceIn(0f, 1.5f)
        curWind = visuals.windStrength.coerceIn(0f, 1.5f)
        if (visuals.indoorSheltered || visuals.lightningMaxSec <= 0f) {
            flashTimer = 0f
            nextLightningSec = -1f
        } else if (nextLightningSec <= 0f) {
            nextLightningSec = rollLightningDelay(visuals)
        }
    }

    /** Triggers a lightning flash + bolt immediately (used when storm rolls or smoke tests). */
    fun triggerLightning(visuals: WeatherVisuals) {
        if (visuals.indoorSheltered || visuals.lightningMaxSec <= 0f) return
        flashTimer = LIGHTNING_DURATION
        boltSeed = random.nextInt(1, 100_000)
        nextLightningSec = rollLightningDelay(visuals)
    }

    private fun rollLightningDelay(visuals: WeatherVisuals): Float {
        val lo = min(visuals.lightningMinSec, visuals.lightningMaxSec).coerceAtLeast(1.5f)
        val hi = max(visuals.lightningMinSec, visuals.lightningMaxSec).coerceAtLeast(lo)
        return lo + random.nextFloat() * (hi - lo)
    }

    /** Advances interpolation, particle positions, and storm lightning timers. */
    fun update(dt: Float, visuals: WeatherVisuals, motion: Boolean = true) {
        val safeDt = dt.coerceIn(0f, 0.1f)
        animClock += safeDt
        if (visuals.indoorSheltered) {
            curBrightness = 1f
            curTintR = 0f
            curTintG = 0f
            curTintB = 0f
            curTintA = 0f
            curRain = 0f
            curWind = 0f
            flashTimer = 0f
            nextLightningSec = -1f
            return
        }

        val blend = min(1f, safeDt * 3.5f)
        curBrightness += (visuals.brightness.coerceIn(0f, 1.2f) - curBrightness) * blend
        curTintR += (visuals.ambientTint.r - curTintR) * blend
        curTintG += (visuals.ambientTint.g - curTintG) * blend
        curTintB += (visuals.ambientTint.b - curTintB) * blend
        curTintA += (visuals.ambientTint.a - curTintA) * blend
        curRain += (visuals.rainDensity.coerceIn(0f, 1.5f) - curRain) * blend
        curWind += (visuals.windStrength.coerceIn(0f, 1.5f) - curWind) * blend

        if (flashTimer > 0f) {
            flashTimer = max(0f, flashTimer - safeDt)
        }

        if (visuals.lightningMaxSec > 0f) {
            if (nextLightningSec <= 0f) {
                nextLightningSec = rollLightningDelay(visuals)
            } else {
                nextLightningSec -= safeDt
                if (nextLightningSec <= 0f) {
                    triggerLightning(visuals)
                }
            }
        } else {
            nextLightningSec = -1f
        }

        val effDt = if (motion) safeDt else safeDt * 0.35f
        if (effDt <= 0f) return

        if (curRain > 0.02f) {
            val windVx = -(18f + 105f * curWind)
            val rainScaleY = 0.85f + 0.55f * curRain
            for (d in drops) {
                d.x += windVx * effDt
                d.y -= d.speed * rainScaleY * effDt
                if (d.y < -20f) d.y += 510f
                if (d.x < -16f) d.x += 298f
            }
        }

        if (curWind > 0.05f) {
            val windScale = 0.45f + 1.15f * curWind
            for (w in wisps) {
                w.x += w.speed * windScale * effDt
                w.y += sin(animClock * 2.4f + w.phase) * 14f * effDt
                if (w.x > 296f) w.x -= 320f
                if (w.y < 20f) w.y += 440f
                if (w.y > 470f) w.y -= 440f
            }
        }
    }

    internal fun currentScrim(motion: Boolean = true, soft: Boolean = false): Scrim {
        val darkness = ((1f - curBrightness) * 0.72f).coerceIn(0f, 0.52f)
        val tintA = curTintA.coerceIn(0f, 0.55f)
        val baseAlpha = max(tintA, darkness).coerceIn(0f, 0.56f)
        val flashIntensity = if (motion && flashTimer > 0f) {
            val raw = (flashTimer / LIGHTNING_DURATION).coerceIn(0f, 1f)
            (raw * raw) * (if (soft) 0.24f else 0.42f)
        } else 0f

        if (flashIntensity > 0.04f) {
            return Scrim(0.86f, 0.93f, 1f, flashIntensity)
        }
        if (baseAlpha <= 0.005f) return Scrim(0f, 0f, 0f, 0f)
        val weight = if (tintA > 0.01f) (tintA / max(baseAlpha, tintA)).coerceIn(0.35f, 1f) else 0.35f
        val r = (0.04f + curTintR * weight).coerceIn(0f, 1f)
        val g = (0.07f + curTintG * weight).coerceIn(0f, 1f)
        val b = (0.16f + curTintB * weight).coerceIn(0f, 1f)
        return Scrim(r, g, b, baseAlpha)
    }

    /**
     * Draws ambient day/night tint, optional sky lightning bolt, and rain/wind particles
     * bounded within ([x], [y], [w], [h]) **under** foreground HUD bars.
     */
    fun drawAtmosphere(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        visuals: WeatherVisuals,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        motion: Boolean = true,
        soft: Boolean = false
    ) {
        if (visuals.indoorSheltered) return
        val scrim = currentScrim(motion, soft)
        val hasRain = curRain > 0.03f
        val hasWind = curWind > 0.10f
        val hasBolt = flashTimer > 0f && visuals.lightningMaxSec > 0f
        if (scrim.a <= 0.005f && !hasRain && !hasWind && !hasBolt) return

        ensureTextures()
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)

        if (scrim.a > 0.005f) {
            shapes.begin(ShapeRenderer.ShapeType.Filled)
            shapes.setColor(scrim.r, scrim.g, scrim.b, scrim.a)
            shapes.rect(x, y, w, h)
            shapes.end()
        }

        val softMul = if (soft) 0.55f else 1f
        val rTex = rainTex
        val wTex = windTex
        val lTex = lightningTex

        if (hasRain && rTex != null) {
            val activeDrops = (drops.size * curRain.coerceIn(0f, 1.3f) * softMul).roundToInt().coerceIn(0, drops.size)
            val dx = -(18f + 105f * curWind)
            val dy = -(240f + 130f * curRain)
            val deg = (atan2(dy, dx) * 180.0 / Math.PI).toFloat() + 90f
            batch.begin()
            for (i in 0 until activeDrops) {
                val d = drops[i]
                val py = y + wrap(d.y, h)
                val px = x + wrap(d.x, w)
                batch.setColor(0.82f, 0.92f, 1f, d.alpha * (0.7f + 0.3f * curRain))
                batch.draw(rTex, px, py, 2f, d.length * 0.5f, 4f, d.length, 1f, 1f, deg, 0, 0, rTex.width, rTex.height, false, false)
            }
            batch.setColor(Color.WHITE)
            batch.end()
        }

        if (hasWind && wTex != null) {
            val activeWisps = (wisps.size * curWind.coerceIn(0f, 1.3f) * softMul).roundToInt().coerceIn(0, wisps.size)
            batch.begin()
            for (i in 0 until activeWisps) {
                val wp = wisps[i]
                val px = x + wrap(wp.x, w + 32f) - 16f
                val py = y + wrap(wp.y, h)
                batch.setColor(0.84f, 0.96f, 1f, wp.alpha * min(1f, curWind))
                batch.draw(wTex, px, py, wp.length, 5f)
            }
            batch.setColor(Color.WHITE)
            batch.end()
        }

        if (hasBolt && lTex != null) {
            val boltX = x + ((boltSeed * 73) % max(1, (w - 40f).toInt())) + 18f
            val boltAlpha = (flashTimer / LIGHTNING_DURATION).coerceIn(0f, 1f) * (if (soft) 0.72f else 0.95f)
            batch.begin()
            batch.setColor(0.92f, 0.97f, 1f, boltAlpha)
            batch.draw(lTex, boltX - 18f, y + h * 0.35f, 36f, h * 0.65f)
            batch.setColor(Color.WHITE)
            batch.end()
        }

        val drawProcRain = hasRain && rTex == null
        val drawProcWind = hasWind && wTex == null
        val drawProcBolt = hasBolt && lTex == null
        if (drawProcRain || drawProcWind || drawProcBolt) {
            shapes.begin(ShapeRenderer.ShapeType.Filled)
            if (drawProcRain) {
                val activeDrops = (drops.size * curRain.coerceIn(0f, 1.3f) * softMul).roundToInt().coerceIn(0, drops.size)
                val slantX = -(1.4f + 5.2f * curWind)
                for (i in 0 until activeDrops) {
                    val d = drops[i]
                    val px = x + wrap(d.x, w)
                    val py = y + wrap(d.y, h)
                    shapes.setColor(0.76f, 0.90f, 1f, d.alpha * (0.68f + 0.3f * curRain))
                    shapes.rectLine(px, py, px + slantX, py - d.length, 1.05f)
                    if (!soft && i % 4 == 0 && py < y + h * 0.55f) {
                        shapes.setColor(0.76f, 0.90f, 1f, d.alpha * 0.38f)
                        shapes.ellipse(px + slantX - 2.2f, py - d.length - 0.8f, 4.4f, 1.6f, 10)
                    }
                }
            }
            if (drawProcWind) {
                val activeWisps = (wisps.size * curWind.coerceIn(0f, 1.3f) * softMul).roundToInt().coerceIn(0, wisps.size)
                for (i in 0 until activeWisps) {
                    val wp = wisps[i]
                    val px = x + wrap(wp.x, w + 28f) - 14f
                    val py = y + wrap(wp.y, h)
                    val a = wp.alpha * curWind.coerceIn(0.2f, 1f)
                    shapes.setColor(0.84f, 0.96f, 0.98f, a)
                    val dy = sin(animClock * 3f + wp.phase) * 2.2f
                    shapes.rectLine(px, py, px + wp.length, py + dy, 1.1f)
                    if (!soft && i % 3 == 0) {
                        shapes.setColor(0.66f, 0.94f, 0.87f, a * 0.85f)
                        shapes.circle(px + wp.length * 0.65f, py + dy * 1.4f + 3f, 1.15f, 8)
                    }
                }
            }
            if (drawProcBolt) {
                drawProceduralBolt(shapes, x, y, w, h, soft)
            }
            shapes.end()
        }
    }

    private fun drawProceduralBolt(shapes: ShapeRenderer, x: Float, y: Float, w: Float, h: Float, soft: Boolean) {
        val k = (flashTimer / LIGHTNING_DURATION).coerceIn(0f, 1f)
        val a = (k * (if (soft) 0.72f else 0.95f)).coerceIn(0f, 1f)
        var bx = x + 28f + ((boltSeed * 53) % max(1, (w - 56f).toInt()))
        var by = y + h - 4f
        val segs = 6
        val stepY = (h * 0.56f) / segs
        for (i in 0 until segs) {
            val dir = if (((boltSeed + i * 17) % 2) == 0) 1f else -1f
            val nx = (bx + dir * (6f + ((boltSeed + i * 29) % 10))).coerceIn(x + 8f, x + w - 8f)
            val ny = by - stepY
            shapes.setColor(0.62f, 0.84f, 1f, a * 0.45f)
            shapes.rectLine(bx, by, nx, ny, 3.2f)
            shapes.setColor(0.96f, 0.99f, 1f, a)
            shapes.rectLine(bx, by, nx, ny, 1.25f)
            bx = nx
            by = ny
        }
    }

    /**
     * Draws a crisp outdoor weather & day/night HUD pill (must be drawn after [drawAtmosphere]
     * so foreground HUD remains fully lit and legible).
     */
    fun drawHudBadge(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        hud: Hud,
        visuals: WeatherVisuals,
        label: String,
        x: Float,
        y: Float,
        w: Float = 86f,
        h: Float = 18f
    ) {
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        hud.pill(x, y, w, h, hud.line, 9f)
        hud.pill(x + 0.8f, y + 0.8f, w - 1.6f, h - 1.6f, hud.panel, 8.2f)

        val ix = x + 10f
        val iy = y + h * 0.5f
        when (visuals.phase) {
            DayPhase.DAY -> {
                shapes.color = hud.amber
                shapes.circle(ix, iy, 3.6f, 14)
                if (visuals.weather == WeatherKind.CLEAR) {
                    for (r in 0..5) {
                        val ang = r * 1.0472f
                        shapes.rectLine(
                            ix + cos(ang) * 4.7f, iy + sin(ang) * 4.7f,
                            ix + cos(ang) * 6.0f, iy + sin(ang) * 6.0f,
                            0.9f
                        )
                    }
                }
            }
            DayPhase.NIGHT -> {
                shapes.setColor(0.84f, 0.90f, 1f, 1f)
                shapes.circle(ix - 0.5f, iy, 3.8f, 14)
                shapes.color = hud.panel
                shapes.circle(ix + 1.5f, iy + 1.0f, 3.1f, 14)
            }
        }
        when (visuals.weather) {
            WeatherKind.RAIN -> {
                shapes.color = hud.mint
                shapes.rectLine(ix + 4.5f, iy - 1.5f, ix + 3.2f, iy - 4.8f, 1.1f)
                shapes.rectLine(ix + 7.2f, iy - 0.5f, ix + 5.9f, iy - 3.8f, 1.1f)
            }
            WeatherKind.STORM -> {
                shapes.setColor(1f, 0.88f, 0.36f, 1f)
                shapes.rectLine(ix + 5.6f, iy + 2.5f, ix + 3.8f, iy - 0.2f, 1.2f)
                shapes.rectLine(ix + 3.8f, iy - 0.2f, ix + 6.0f, iy - 0.5f, 1.2f)
                shapes.rectLine(ix + 6.0f, iy - 0.5f, ix + 4.0f, iy - 4.2f, 1.2f)
            }
            WeatherKind.WIND -> {
                shapes.color = hud.mint
                shapes.rectLine(ix + 3.8f, iy + 1.6f, ix + 8.6f, iy + 1.6f, 1.0f)
                shapes.rectLine(ix + 4.8f, iy - 1.4f, ix + 9.2f, iy - 1.4f, 1.0f)
            }
            WeatherKind.CLEAR -> {}
        }
        shapes.end()

        val accent = when {
            visuals.weather == WeatherKind.STORM -> hud.amber
            visuals.weather == WeatherKind.RAIN || visuals.weather == WeatherKind.WIND -> hud.mint
            visuals.phase == DayPhase.NIGHT -> hud.muted
            else -> Color.WHITE
        }
        batch.begin()
        hud.label(label, x + 19f, y + h * 0.5f, w - 23f, accent, 8.8f, Align.left)
        batch.end()
    }

    /**
     * T67 夜景灯光层：仅在室外夜晚将柔光晕加色叠在路灯、窗户与招牌位置；
     * 白天、室内或缺图时直接跳过，不刺眼、无硬边。
     */
    fun drawNightLights(
        batch: SpriteBatch,
        visuals: WeatherVisuals,
        layout: MapLayout,
        screenX: (Float) -> Float,
        screenY: (Float) -> Float,
        tileSize: Float,
        viewLeft: Float,
        viewBottom: Float,
        viewRight: Float,
        viewTop: Float,
        motion: Boolean = true,
        soft: Boolean = false
    ) {
        val intensity = NightLights.nightIntensity(visuals, curBrightness)
        if (intensity <= 0.005f) return
        ensureTextures()
        if (nightTextures.values.all { it == null }) return

        val lights = NightLights.lightsFor(layout)
        if (lights.isEmpty()) return

        batch.begin()
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE)
        for (light in lights) {
            val tex = nightTextures[light.kind] ?: continue
            val lw = light.widthTiles * tileSize
            val lh = light.heightTiles * tileSize
            val sx = screenX(light.col)
            val sy = screenY(light.row)
            val left = sx - lw * 0.5f
            val bottom = sy - lh * 0.5f
            if (left > viewRight || left + lw < viewLeft || bottom > viewTop || bottom + lh < viewBottom) continue
            val alpha = NightLights.pulseAlpha(light.kind, intensity, animClock, light.phase, motion, soft, light.alphaScale)
            if (alpha <= 0.005f) continue
            batch.setColor(1f, 1f, 1f, alpha)
            batch.draw(tex, left, bottom, lw, lh)
        }
        batch.flush()
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        batch.setColor(Color.WHITE)
        batch.end()
    }

    private fun wrap(v: Float, span: Float): Float {
        if (span <= 0f) return 0f
        val m = v % span
        return if (m < 0f) m + span else m
    }

    override fun dispose() {
        rainTex?.dispose()
        windTex?.dispose()
        lightningTex?.dispose()
        nightTextures.values.filterNotNull().forEach { it.dispose() }
        nightTextures.clear()
        rainTex = null
        windTex = null
        lightningTex = null
    }

    private companion object {
        const val LIGHTNING_DURATION = 0.28f
    }
}

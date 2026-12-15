package com.aitrainer.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Disposable
import kotlin.math.min

/** High-density type for fixed UI copy. Free-form player names keep the full original font. */
class Hud(private val shapes: ShapeRenderer, private val batch: SpriteBatch) : Disposable {
    val deep = Color.valueOf("0B1022")
    val dusk = Color.valueOf("232044")
    val panel = Color.valueOf("151F36")
    val raised = Color.valueOf("263657")
    val line = Color.valueOf("48597D")
    val mint = Color.valueOf("6FE8D1")
    val amber = Color.valueOf("FFD48C")
    val coral = Color.valueOf("FF8693")
    val muted = Color.valueOf("B1C4E2")
    val sakura = Color.valueOf("FF8FC7")
    val sky = Color.valueOf("59C8FF")
    val violet = Color.valueOf("5B45B8")
    val glass = Color.valueOf("151438")
    val cream = Color.valueOf("FFF2D2")
    val animeInk = Color.valueOf("241343")
    private val layout = GlyphLayout()
    private val generator = FreeTypeFontGenerator(Gdx.files.internal("art/fonts/Hud.otf"))
    private val face = generator.generateFont(FreeTypeFontGenerator.FreeTypeFontParameter().apply {
        size = 52
        incremental = true
        kerning = false
        minFilter = Texture.TextureFilter.Linear
        magFilter = Texture.TextureFilter.Linear
    }).apply { setUseIntegerPositions(false) }

    fun label(text: String, x: Float, cy: Float, width: Float, color: Color = Color.WHITE,
              size: Float = 10f, align: Int = Align.center) {
        face.data.setScale(size / 52f)
        layout.setText(face, text)
        if (layout.width > width) {
            face.data.setScale(face.data.scaleX * width / layout.width)
            layout.setText(face, text)
        }
        face.color = color
        face.draw(batch, text, x, cy + layout.height * .5f, width, align, false)
    }

    fun paragraph(text: String, x: Float, top: Float, width: Float, height: Float, size: Float,
                  color: Color = Color.WHITE) {
        var px = size
        do {
            face.data.setScale(px / 52f)
            layout.setText(face, text, color, width, Align.left, true)
            px -= .5f
        } while (layout.height > height && px >= 6f)
        face.draw(batch, layout, x, top - (height - layout.height) * .5f)
    }

    fun pill(x: Float, y: Float, w: Float, h: Float, color: Color, radius: Float = 5f) {
        if (w <= 0f || h <= 0f) return
        val r = min(radius, min(w,h) * .5f)
        shapes.color = color
        shapes.rect(x+r, y, w-2*r, h)
        shapes.rect(x, y+r, w, h-2*r)
        shapes.circle(x+r,y+r,r,16)
        shapes.circle(x+w-r,y+r,r,16)
        shapes.circle(x+r,y+h-r,r,16)
        shapes.circle(x+w-r,y+h-r,r,16)
    }

    fun plate(x: Float, y: Float, w: Float, h: Float, edge: Color, fill: Color) {
        pill(x,y-1.5f,w,h,deep,6f)
        pill(x,y,w,h,edge,6f)
        pill(x+.8f,y+.8f,w-1.6f,h-1.6f,fill,5.2f)
    }

    /** 半透明玻璃板，压在二次元插画背景上仍保证文字可读。 */
    fun glassPlate(x: Float, y: Float, w: Float, h: Float, edge: Color,
                   tint: Color = glass, alpha: Float = .76f, radius: Float = 11f) {
        pill(x+.8f,y-2.6f,w,h,Color(.02f,.01f,.12f,.34f),radius)
        pill(x-1f,y-1f,w+2f,h+2f,edge,radius+1f)
        pill(x,y,w,h,Color(tint.r,tint.g,tint.b,alpha.coerceIn(0f,1f)),radius)
        pill(x+radius*.72f,y+h-2.2f,w-radius*1.44f,1f,
            Color(1f,.96f,.86f,.38f),.45f)
    }

    private val buttonLight=Color()
    fun button(x: Float,y: Float,w: Float,h: Float,edge: Color,fill: Color) {
        val r=min(h*.32f,10f)
        pill(x,y-1.5f,w,h,deep,r)
        pill(x,y,w,h,if(fill==amber) amber else line,r)
        val base=buttonLight.set(fill).lerp(if(fill==amber) coral else deep,.17f)
        pill(x+.65f,y+.7f,w-1.3f,h-1.4f,base,r-.5f)
        pill(x+1f,y+2.3f,w-2f,h-3.2f,fill,r-.8f)
        if (edge!=panel && h>=28f) {
            val stroke=buttonLight.set(fill).lerp(if(fill==amber) Color.WHITE else edge,.62f)
            pill(x+r,y+h-1.5f,w-2*r,.8f,stroke,.4f)
        }
    }

    fun bar(x: Float, y: Float, w: Float, hp: Float, trail: Float, accent: Color) {
        pill(x,y,w,5f,deep)
        pill(x,y,w * trail.coerceIn(0f,1f),5f,amber)
        pill(x,y,w * hp.coerceIn(0f,1f),5f,if (hp < .25f) coral else accent)
        shapes.color = panel
        for (i in 1..3) shapes.rect(x + w*i/4f, y, .65f, 5f)
    }

    override fun dispose() {
        face.dispose()
        generator.dispose()
    }
}

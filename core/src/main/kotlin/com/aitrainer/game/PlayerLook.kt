package com.aitrainer.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.utils.Disposable

/** Two registered layers in the same 3:4 frame. Palette indices are saved in games. */
object PlayerLook {
    val HAIR_STYLES = listOf("短发", "长发")
    val HAIR_COLORS = listOf(
        "黑" to "2a2433", "棕" to "6b4226", "金" to "e8c050",
        "蓝" to "3d6fd1", "粉" to "e58fb5", "白" to "e4e4ee"
    )
    val CLOTH_COLORS = listOf(
        "黑" to "35313f", "红" to "d0413a", "蓝" to "3a6fd0",
        "绿" to "3f9a4a", "紫" to "7a4ad0", "橙" to "e07a2a"
    )

    class Avatar(private val coat: Texture, private val head: Texture) : Disposable {
        fun draw(batch: SpriteBatch, cx: Float, bottom: Float, height: Float) {
            val width = height * 0.75f
            batch.draw(coat, cx - width / 2, bottom, width, height)
            batch.draw(head, cx - width / 2, bottom, width, height)
        }

        override fun dispose() {
            coat.dispose()
            head.dispose()
        }
    }

    fun build(style: Int, hair: Int, cloth: Int, back: Boolean): Avatar {
        val side = if (back) 1 else 0
        fun layer(name: String) = Texture(Gdx.files.internal("art/trainer/$name.png")).apply {
            setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        }
        return Avatar(layer("coat_${side}_$cloth"), layer("head_${side}_${style}_$hair"))
    }
}

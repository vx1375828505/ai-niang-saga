package com.aitrainer.game

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture

/**
 * 玩家（训练师）的像素形象：全部用代码画，不用任何现成角色图。
 * 发型 × 发色 × 衣服颜色 由玩家在"新建角色"界面里选。
 *
 * 字母含义：H 头发  h 头发暗部  S 皮肤  E 眼睛  W 眼睛高光  K 腮红  M 嘴  C 衣服  c 衣服暗部  P 裤子  B 鞋
 * 外面一圈黑色描边是程序自动加的（不用手画）。
 */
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

    private const val SKIN = "f5d0b0"
    private const val EYE = "2a2030"
    private const val PANTS = "3a3f5a"
    private const val SHOES = "2a2028"
    private const val OUTLINE = "1a1420"

    // 正面（地图上往下走、建角色预览用）
    private val FRONT = mapOf(
        0 to listOf(
            "...HHHHHH...",
            "..HHHHHHHH..",
            ".HHHHHHHHHH.",
            ".HHhHHHHhHH.",
            ".HhSSHHSShH.",
            ".HSSSSSSSSH.",
            ".HSEWSSEWSH.",
            "..SKSSSSKS..",
            "...SSMMSS...",
            "..CCCCCCCC..",
            ".CCCCccCCCC.",
            ".SCCCCCCCCS.",
            ".SCCCCCCCCS.",
            "..PPPPPPPP..",
            "..PPP..PPP..",
            "..BBB..BBB.."
        ),
        1 to listOf(
            "...HHHHHH...",
            "..HHHHHHHH..",
            ".HHHHHHHHHH.",
            "HHHhHHHHhHHH",
            "HHhSSHHSShHH",
            "HHSSSSSSSSHH",
            "HHSEWSSEWSHH",
            "HHSKSSSSKSHH",
            "HH.SSMMSS.HH",
            "HHCCCCCCCCHH",
            "HCCCCccCCCCH",
            ".SCCCCCCCCS.",
            ".SCCCCCCCCS.",
            "..PPPPPPPP..",
            "..PPP..PPP..",
            "..BBB..BBB.."
        )
    )

    // 背面（地图上往上走、战斗开场的背影用）
    private val BACK = mapOf(
        0 to listOf(
            "...HHHHHH...",
            "..HHHHHHHH..",
            ".HHHHHHHHHH.",
            ".HHHHhHHHHH.",
            ".HHHHHHHHHH.",
            ".SHHHHHHHHS.",
            ".hHHHHHHHHh.",
            "..hHHHHHHh..",
            "...SSSSSS...",
            "..CCCCCCCC..",
            ".CCCCccCCCC.",
            ".SCCCccCCCS.",
            ".SCCCCCCCCS.",
            "..PPPPPPPP..",
            "..PPP..PPP..",
            "..BBB..BBB.."
        ),
        1 to listOf(
            "...HHHHHH...",
            "..HHHHHHHH..",
            ".HHHHHHHHHH.",
            "HHHHHhHHHHHH",
            "HHHHHHHHHHHH",
            "HHHHHHHHHHHH",
            "HHHHHHHHHHHH",
            "HHHHHHHHHHHH",
            "HHhHHHHHHhHH",
            "HCHHHHHHHHCH",
            "HCChHHHHhCCH",
            ".SCCCccCCCS.",
            ".SCCCCCCCCS.",
            "..PPPPPPPP..",
            "..PPP..PPP..",
            "..BBB..BBB.."
        )
    )

    /** 画一张贴图。style=发型序号，hair/cloth=颜色序号，back=是否背面 */
    fun build(style: Int, hair: Int, cloth: Int, back: Boolean): Texture {
        val rows = (if (back) BACK else FRONT)[style.mod(HAIR_STYLES.size)]!!
        val hairHex = HAIR_COLORS[hair.mod(HAIR_COLORS.size)].second
        val clothHex = CLOTH_COLORS[cloth.mod(CLOTH_COLORS.size)].second
        val pal = mapOf(
            'H' to Color.valueOf(hairHex),
            'h' to dark(Color.valueOf(hairHex)),
            'S' to Color.valueOf(SKIN),
            'E' to Color.valueOf(EYE),
            'W' to Color.WHITE,
            'K' to Color.valueOf("f2a8a0"),
            'M' to Color.valueOf("c05050"),
            'C' to Color.valueOf(clothHex),
            'c' to dark(Color.valueOf(clothHex)),
            'P' to Color.valueOf(PANTS),
            'B' to Color.valueOf(SHOES)
        )
        val w = rows[0].length + 2
        val h = rows.size + 2
        val pm = Pixmap(w, h, Pixmap.Format.RGBA8888)
        pm.blending = Pixmap.Blending.None
        pm.setColor(0f, 0f, 0f, 0f)
        pm.fill()
        val solid = Array(h) { BooleanArray(w) }
        for (y in rows.indices) for (x in rows[y].indices) {
            val c = pal[rows[y][x]] ?: continue
            pm.drawPixel(x + 1, y + 1, Color.rgba8888(c))
            solid[y + 1][x + 1] = true
        }
        // 自动描边：透明格子只要挨着身体，就涂成深色
        val outline = Color.rgba8888(Color.valueOf(OUTLINE))
        for (y in 0 until h) for (x in 0 until w) {
            if (solid[y][x]) continue
            val near = (y > 0 && solid[y - 1][x]) || (y < h - 1 && solid[y + 1][x]) ||
                (x > 0 && solid[y][x - 1]) || (x < w - 1 && solid[y][x + 1])
            if (near) pm.drawPixel(x, y, outline)
        }
        val tex = Texture(pm)
        tex.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest)
        pm.dispose()
        return tex
    }

    private fun dark(c: Color): Color = Color(c.r * 0.68f, c.g * 0.68f, c.b * 0.72f, 1f)
}

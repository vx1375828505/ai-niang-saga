package com.aitrainer.game

import com.aitrainer.game.world.Hd2dSceneRules

/**
 * 大地图 Y 景深排序后的合批执行器：严格沿用 [Hd2dSceneRules.sortByDepth]，
 * 仅在相邻实体切换 SpriteBatch / ShapeRenderer 通道时切换绘制状态，
 * 让大地图野怪与 NPC、伙伴、主角及前景树冠/屋檐保持一致的前后遮挡关系。
 */
internal object DepthPassOrder {
    enum class Channel { SPRITE, SHAPE }

    data class DrawNode<T>(
        val channel: Channel,
        val payload: T
    )

    fun <T> execute(
        items: List<Hd2dSceneRules.DepthSortable<DrawNode<T>>>,
        beginSprite: () -> Unit,
        endSprite: () -> Unit,
        beginShape: () -> Unit,
        endShape: () -> Unit,
        drawItem: (T) -> Unit
    ) {
        var active: Channel? = null
        for (item in Hd2dSceneRules.sortByDepth(items)) {
            val node = item.payload
            if (active != node.channel) {
                when (active) {
                    Channel.SPRITE -> endSprite()
                    Channel.SHAPE -> endShape()
                    null -> {}
                }
                when (node.channel) {
                    Channel.SPRITE -> beginSprite()
                    Channel.SHAPE -> beginShape()
                }
                active = node.channel
            }
            drawItem(node.payload)
        }
        when (active) {
            Channel.SPRITE -> endSprite()
            Channel.SHAPE -> endShape()
            null -> {}
        }
    }
}

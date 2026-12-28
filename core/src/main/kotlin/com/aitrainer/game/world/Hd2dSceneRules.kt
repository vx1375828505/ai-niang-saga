package com.aitrainer.game.world

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * 第二阶段（AI娘-HD2D-01）纯 Kotlin 场景渲染规则模块：
 * - 零 libGDX / 画面类依赖，负责竖屏上帝视角样板区开关、画质档位预算、Y 轴景深排序、
 *   树冠/屋檐遮挡淡出状态机与死区平滑镜头跟随；
 * - 仅影响表现层参数，严禁修改碰撞、寻路、遇敌、战斗、存档或导演规则。
 */
object Hd2dSceneRules {
    const val LOGICAL_WIDTH = 270f
    const val LOGICAL_HEIGHT = 480f

    const val OCCLUSION_MIN_ALPHA = 0.30f
    const val OCCLUSION_FADE_DURATION_SEC = 0.12f
    const val OCCLUSION_RECOVERY_DELAY_SEC = 0.10f

    const val CAMERA_FOLLOW_TAU_SEC = 0.18f
    const val CAMERA_DEADZONE_TILES = 0.35f

    const val WALK_FRAMES_PER_DIR = 6
    const val PLAZA_TREE_TRUNK_PATH = "art/world/hd2d/plaza/tree_trunk.png"
    const val PLAZA_TREE_CANOPY_PATH = "art/world/hd2d/plaza/tree_canopy.png"
    const val PLAZA_ASSOC_EAVES_PATH = "art/world/hd2d/plaza/association_eaves.png"

    /**
     * 先在训练师协会中央广场样板区启用 HD-2D 分层光影与遮挡规则，其余地图保留按图 ID 回退能力。
     */
    private val enabledSampleMaps = setOf(WorldTree.PLAZA)

    fun isHd2dEnabled(mapId: String): Boolean = mapId in enabledSampleMaps

    enum class QualityTier(
        val targetShortSidePx: Int,
        val targetFps: Int,
        val enableContactShadows: Boolean,
        val enableObliqueLighting: Boolean,
        val enableCanopyFade: Boolean
    ) {
        LOW(
            targetShortSidePx = 720,
            targetFps = 30,
            enableContactShadows = true,
            enableObliqueLighting = false,
            enableCanopyFade = true
        ),
        MID(
            targetShortSidePx = 900,
            targetFps = 60,
            enableContactShadows = true,
            enableObliqueLighting = true,
            enableCanopyFade = true
        ),
        HIGH(
            targetShortSidePx = 1080,
            targetFps = 60,
            enableContactShadows = true,
            enableObliqueLighting = true,
            enableCanopyFade = true
        )
    }

    data class MotionConfig(
        val reducedMotion: Boolean = false
    ) {
        fun hudParallaxOffset(rawOffsetPx: Float): Float =
            if (reducedMotion) 0f else rawOffsetPx
    }

    data class DepthSortable<T>(
        val stableId: String,
        val screenY: Float,
        val payload: T
    )

    /**
     * 竖屏上帝视角 Y 排序：屏幕 Y 越大（越靠上/北）越先绘制，靠下/南的前景实体自然遮挡后方实体；
     * 同高度按固定 stableId 字典序稳定决胜，避免同帧闪烁。
     */
    fun <T> sortByDepth(items: List<DepthSortable<T>>): List<DepthSortable<T>> =
        items.sortedWith(
            compareByDescending<DepthSortable<T>> { it.screenY }
                .thenBy { it.stableId }
        )

    data class OcclusionFadeState(
        val alpha: Float = 1f,
        val recoveryTimerSec: Float = 0f
    )

    /**
     * 判断玩家是否处于树冠/前景屋檐后方（横向靠近且脚部位于遮挡物北侧 0.15~1.65 格内）。
     * 仅驱动半透明视觉反馈，绝不改变碰撞盒或点击命中区。
     */
    fun isPlayerOccludedByCanopy(
        playerCol: Float,
        playerRow: Float,
        canopyCol: Float,
        canopyRow: Float
    ): Boolean {
        val dx = abs(playerCol - canopyCol)
        val rowDelta = canopyRow - playerRow
        return dx <= 1.05f && rowDelta in 0.15f..1.65f
    }

    /**
     * 树冠/屋檐遮挡淡出状态机：
     * - 被遮挡时在 ~120ms 内平滑降至 30% 不透明度；
     * - 离开遮挡后先保持 100ms 延迟，再在 ~120ms 内恢复至 100%，避免边缘抖动闪烁。
     */
    fun stepOcclusionFade(
        state: OcclusionFadeState,
        occluded: Boolean,
        dtSec: Float
    ): OcclusionFadeState {
        val dt = dtSec.coerceAtLeast(0f)
        val alphaRate = (1f - OCCLUSION_MIN_ALPHA) / OCCLUSION_FADE_DURATION_SEC
        if (occluded) {
            val nextAlpha = max(OCCLUSION_MIN_ALPHA, state.alpha - alphaRate * dt)
            return OcclusionFadeState(alpha = nextAlpha, recoveryTimerSec = 0f)
        }
        if (state.alpha >= 1f) {
            return OcclusionFadeState(alpha = 1f, recoveryTimerSec = 0f)
        }
        val waited = state.recoveryTimerSec + dt
        if (waited < OCCLUSION_RECOVERY_DELAY_SEC) {
            return state.copy(recoveryTimerSec = waited)
        }
        val effectiveDt = min(dt, waited - OCCLUSION_RECOVERY_DELAY_SEC)
        val nextAlpha = min(1f, state.alpha + alphaRate * effectiveDt)
        return OcclusionFadeState(
            alpha = nextAlpha,
            recoveryTimerSec = if (nextAlpha >= 1f) 0f else OCCLUSION_RECOVERY_DELAY_SEC
        )
    }

    data class CameraFollowState(
        val x: Float,
        val y: Float
    )

    fun snapCamera(
        targetX: Float,
        targetY: Float,
        mapWidth: Int,
        mapHeight: Int,
        halfViewCols: Float = 5.6f,
        halfViewRows: Float = 10.0f
    ): CameraFollowState = clampCamera(targetX, targetY, mapWidth, mapHeight, halfViewCols, halfViewRows)

    /**
     * 竖屏平滑镜头跟随：
     * - 角色在死区内微动或停步时不额外前瞻；
     * - 走出死区后按约 0.18s 时间常数缓动跟随，并严格钳制在地图可视边界内。
     */
    fun stepCameraFollow(
        current: CameraFollowState,
        targetX: Float,
        targetY: Float,
        dtSec: Float,
        mapWidth: Int,
        mapHeight: Int,
        halfViewCols: Float = 5.6f,
        halfViewRows: Float = 10.0f,
        deadzoneTiles: Float = CAMERA_DEADZONE_TILES
    ): CameraFollowState {
        val dt = dtSec.coerceAtLeast(0f)
        val dx = targetX - current.x
        val dy = targetY - current.y
        val goalX = if (abs(dx) <= deadzoneTiles) current.x else targetX - kotlin.math.sign(dx) * deadzoneTiles
        val goalY = if (abs(dy) <= deadzoneTiles) current.y else targetY - kotlin.math.sign(dy) * deadzoneTiles
        val blend = if (dt <= 0f) 0f else 1f - exp(-dt / CAMERA_FOLLOW_TAU_SEC)
        val nx = current.x + (goalX - current.x) * blend
        val ny = current.y + (goalY - current.y) * blend
        return clampCamera(nx, ny, mapWidth, mapHeight, halfViewCols, halfViewRows)
    }

    private fun clampCamera(
        cx: Float,
        cy: Float,
        mapWidth: Int,
        mapHeight: Int,
        halfViewCols: Float,
        halfViewRows: Float
    ): CameraFollowState {
        val maxCol = (mapWidth - 1).coerceAtLeast(0).toFloat()
        val maxRow = (mapHeight - 1).coerceAtLeast(0).toFloat()
        val clampedX = if (maxCol <= halfViewCols * 2f) {
            maxCol * 0.5f
        } else {
            cx.coerceIn(halfViewCols, maxCol - halfViewCols)
        }
        val clampedY = if (maxRow <= halfViewRows * 2f) {
            maxRow * 0.5f
        } else {
            cy.coerceIn(halfViewRows, maxRow - halfViewRows)
        }
        return CameraFollowState(clampedX, clampedY)
    }

    data class ContactShadow(
        val x: Float,
        val y: Float,
        val width: Float,
        val height: Float,
        val alpha: Float
    )

    /**
     * 斜俯视接地接触阴影（轻微向右下偏移），增强景深与建筑/树木落地感。
     */
    fun contactShadow(
        centerX: Float,
        baseY: Float,
        footprintWidth: Float,
        footprintHeight: Float,
        alpha: Float = 0.34f
    ): ContactShadow = ContactShadow(
        x = centerX - footprintWidth * 0.44f + 2.5f,
        y = baseY - footprintHeight * 0.52f - 1.5f,
        width = footprintWidth,
        height = footprintHeight,
        alpha = alpha.coerceIn(0f, 1f)
    )

    enum class FacingDir { NORTH, SOUTH, EAST, WEST }

    enum class LocomotionState { IDLE, WALK, RUN }

    data class CharacterMotionSample(
        val bobY: Float,
        val swayX: Float,
        val shadowScaleX: Float,
        val shadowScaleY: Float,
        val flipX: Boolean,
        val state: LocomotionState
    )

    fun resolveFacing(dx: Int, dy: Int, previous: FacingDir): FacingDir = when {
        dy < 0 -> FacingDir.NORTH
        dy > 0 -> FacingDir.SOUTH
        dx < 0 -> FacingDir.WEST
        dx > 0 -> FacingDir.EAST
        else -> previous
    }

    fun facingDirKey(facing: FacingDir): String = when (facing) {
        FacingDir.SOUTH -> "down"
        FacingDir.NORTH -> "up"
        FacingDir.WEST -> "left"
        FacingDir.EAST -> "right"
    }

    /**
     * 计算四向行走序列帧下标（00 = 待机/起步，00..05 = 6 帧行走循环；减动效模式锁定 0）。
     */
    fun resolveWalkFrameIndex(
        stepProgress: Float,
        isMoving: Boolean,
        isRunning: Boolean,
        frameCount: Int = WALK_FRAMES_PER_DIR,
        reducedMotion: Boolean = false
    ): Int {
        if (!isMoving || reducedMotion || frameCount <= 1) return 0
        val p = stepProgress.coerceIn(0f, 0.9999f)
        val cycles = if (isRunning) 2f else 1f
        return ((p * cycles * frameCount).toInt()).mod(frameCount)
    }

    /**
     * 生成与美术 P0 规范一致的四向 Q 版行走精灵路径：
     * `art/world/hd2d/chars/<actorId>/walk_<down|up|left|right>_<00..05>.png`
     */
    fun walkSpritePath(actorId: String, facing: FacingDir, frameIndex: Int): String {
        val idx = frameIndex.coerceIn(0, WALK_FRAMES_PER_DIR - 1)
        val suffix = if (idx < 10) "0$idx" else "$idx"
        return "art/world/hd2d/chars/$actorId/walk_${facingDirKey(facing)}_$suffix.png"
    }

    /**
     * 决定中央广场是否执行前景遮挡层绘制：
     * - 一旦 P0 分层树冠或协会屋檐贴图入库，即使存在 plaza.jpg 底图也必须叠加前景遮挡；
     * - 贴图未入库前仅在无底图兜底模式下绘制旧像素树冠，保持零回归。
     */
    fun shouldDrawPlazaCanopyLayer(
        hasCustomBg: Boolean,
        hasHd2dCanopyTex: Boolean,
        hasHd2dEavesTex: Boolean
    ): Boolean = hasHd2dCanopyTex || hasHd2dEavesTex || !hasCustomBg

    /**
     * 判断树冠/前景物体是否位于角色南侧（屏幕更靠下），需要放在角色之后的前景遮挡层绘制。
     */
    fun isCanopyInFrontOfPlayer(playerRow: Float, canopyRow: Float): Boolean =
        canopyRow > playerRow + 0.05f

    /**
     * 判断角色是否处于建筑屋檐/门廊遮挡区（门口附近或建筑前景范围），
     * 仅触发屋檐半透明淡出，不改变门框碰撞与进门判定。
     */
    fun isPlayerUnderBuildingEaves(
        playerCol: Float,
        playerRow: Float,
        doorCol: Int,
        doorRow: Int,
        rectX: Int,
        rectY: Int,
        rectW: Int,
        rectH: Int
    ): Boolean {
        val nearDoor = abs(playerCol - doorCol) <= 1.25f && abs(playerRow - doorRow) <= 1.15f
        val behindOverhang = playerCol in (rectX - 0.5f)..(rectX + rectW - 0.5f) &&
            playerRow in (rectY - 0.5f)..(rectY + rectH - 0.5f)
        return nearDoor || behindOverhang
    }

    data class FramePerfSnapshot(
        val sampleCount: Int,
        val avgFps: Float,
        val p95FrameMs: Float,
        val maxFrameMs: Float
    )

    /**
     * 零每帧堆分配的环形帧耗时采样器（固定 120 帧窗口），供性能诊断与回归核验。
     */
    class FramePerfSampler(capacity: Int = 120) {
        private val frameMs = FloatArray(capacity.coerceAtLeast(1))
        private var writeIdx = 0
        private var count = 0

        fun record(dtSec: Float) {
            if (dtSec <= 0f) return
            frameMs[writeIdx] = dtSec * 1000f
            writeIdx = (writeIdx + 1) % frameMs.size
            if (count < frameMs.size) count++
        }

        fun snapshot(): FramePerfSnapshot {
            if (count == 0) return FramePerfSnapshot(0, 0f, 0f, 0f)
            val copy = FloatArray(count) { i -> frameMs[i] }
            copy.sort()
            var sum = 0f
            for (v in copy) sum += v
            val avgMs = sum / count
            val avgFps = if (avgMs > 0f) 1000f / avgMs else 0f
            val p95Idx = ((count - 1) * 95) / 100
            return FramePerfSnapshot(
                sampleCount = count,
                avgFps = avgFps,
                p95FrameMs = copy[p95Idx],
                maxFrameMs = copy[count - 1]
            )
        }
    }

    /**
     * 角色待机呼吸 / 行走步幅 / 奔跑步幅与接地阴影伸缩采样（减动效模式下归零）。
     */
    fun sampleCharacterMotion(
        timeSec: Float,
        stepProgress: Float,
        isMoving: Boolean,
        isRunning: Boolean,
        facing: FacingDir,
        reducedMotion: Boolean = false
    ): CharacterMotionSample {
        val state = when {
            !isMoving -> LocomotionState.IDLE
            isRunning -> LocomotionState.RUN
            else -> LocomotionState.WALK
        }
        val flipX = facing == FacingDir.WEST
        if (reducedMotion) {
            return CharacterMotionSample(
                bobY = 0f,
                swayX = 0f,
                shadowScaleX = 1f,
                shadowScaleY = 1f,
                flipX = flipX,
                state = state
            )
        }
        val phase = stepProgress.coerceIn(0f, 1f)
        return when (state) {
            LocomotionState.IDLE -> {
                val breath = sin(timeSec * 2.8f)
                CharacterMotionSample(
                    bobY = breath * 0.55f,
                    swayX = 0f,
                    shadowScaleX = 1f - breath * 0.03f,
                    shadowScaleY = 1f - breath * 0.02f,
                    flipX = flipX,
                    state = state
                )
            }
            LocomotionState.WALK -> {
                val stride = sin(phase * PI.toFloat())
                val sway = sin(phase * 2f * PI.toFloat()) * 0.9f
                CharacterMotionSample(
                    bobY = stride * 2.4f,
                    swayX = sway,
                    shadowScaleX = 1f - stride * 0.10f,
                    shadowScaleY = 1f - stride * 0.08f,
                    flipX = flipX,
                    state = state
                )
            }
            LocomotionState.RUN -> {
                val stride = sin(phase * PI.toFloat())
                val sway = sin(phase * 2f * PI.toFloat()) * 1.4f
                CharacterMotionSample(
                    bobY = stride * 3.4f,
                    swayX = sway,
                    shadowScaleX = 1f - stride * 0.16f,
                    shadowScaleY = 1f - stride * 0.12f,
                    flipX = flipX,
                    state = state
                )
            }
        }
    }
}

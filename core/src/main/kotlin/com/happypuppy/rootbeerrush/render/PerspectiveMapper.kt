package com.happypuppy.rootbeerrush.render

import com.badlogic.gdx.math.Vector2
import com.happypuppy.rootbeerrush.ui.HitRect

/**
 * High-angle 1-point perspective mapping matching classic 1983 Tapper layout:
 * - Swinging doors anchored along the angled left wall
 * - Chunky 3D bars ending before the right-side bartender service aisle
 * - Oak kegs mounted along the angled right wall
 */
object PerspectiveMapper {
    const val WORLD_W = 960f
    const val WORLD_H = 540f
    const val HUD_HEIGHT = 56f
    const val BACK_WALL_Y = 424f

    private const val LEFT_WALL_TOP_X = 128f
    private const val LEFT_WALL_BOT_X = 28f
    private const val RIGHT_WALL_TOP_X = 832f
    private const val RIGHT_WALL_BOT_X = 932f

    private val BAR_Y = floatArrayOf(372f, 286f, 190f, 82f)
    private val SCALE = floatArrayOf(0.75f, 0.85f, 0.96f, 1.08f)

    private val DOOR_X = FloatArray(4) { b -> leftWallFloorX(BAR_Y[b]) + 8f }
    private val KEG_X = FloatArray(4) { b -> rightWallFloorX(BAR_Y[b]) - 24f * SCALE[b] }
    private val TAP_X = FloatArray(4) { b -> KEG_X[b] - 48f * SCALE[b] }

    val tapHitRects: Array<HitRect> = Array(4) { bar ->
        val tx = TAP_X[bar]
        val y = BAR_Y[bar]
        HitRect(
            x = tx - 18f,
            y = y - 43f,
            w = 116f,
            h = 86f,
        )
    }

    val laneHitRects: Array<HitRect> = Array(4) { bar ->
        val dx = DOOR_X[bar]
        val tx = TAP_X[bar]
        val y = BAR_Y[bar]
        HitRect(
            x = dx - 20f,
            y = y - 43f,
            w = (tx - 18f) - (dx - 20f),
            h = 86f,
        )
    }

    fun leftWallFloorX(y: Float): Float {
        val t = (BACK_WALL_Y - y) / BACK_WALL_Y
        return LEFT_WALL_TOP_X + (LEFT_WALL_BOT_X - LEFT_WALL_TOP_X) * t
    }

    fun rightWallFloorX(y: Float): Float {
        val t = (BACK_WALL_Y - y) / BACK_WALL_Y
        return RIGHT_WALL_TOP_X + (RIGHT_WALL_BOT_X - RIGHT_WALL_TOP_X) * t
    }

    fun barY(barIndex: Int): Float = BAR_Y[barIndex.coerceIn(0, 3)]

    fun doorX(barIndex: Int): Float = DOOR_X[barIndex.coerceIn(0, 3)]

    fun tapX(barIndex: Int): Float = TAP_X[barIndex.coerceIn(0, 3)]

    fun kegX(barIndex: Int): Float = KEG_X[barIndex.coerceIn(0, 3)]

    fun scaleFor(barIndex: Int): Float = SCALE[barIndex.coerceIn(0, 3)]

    fun laneToWorld(barIndex: Int, normX: Float, out: Vector2): Vector2 {
        val b = barIndex.coerceIn(0, 3)
        val dx = DOOR_X[b]
        val tx = TAP_X[b]
        out.x = dx + (tx - dx) * normX
        out.y = BAR_Y[b]
        return out
    }

    fun worldXToNorm(barIndex: Int, worldX: Float): Float {
        val b = barIndex.coerceIn(0, 3)
        val dx = DOOR_X[b]
        val tx = TAP_X[b]
        return ((worldX - dx) / (tx - dx)).coerceIn(0f, 1f)
    }

    fun bonusCanCenterX(visualX: Float): Float = 175f + visualX * 122f

    fun bonusCanCenterY(visualY: Float): Float = 248f + visualY * 86f
}

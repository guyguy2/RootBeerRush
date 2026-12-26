package com.happypuppy.rootbeerrush.ui

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Zero-allocation ShapeRenderer vector iconography for Root Beer Rush HUD,
 * Classic Pad controls, settings toggle rows, and modal action buttons.
 *
 * Caller must have an active ShapeRenderer.begin(ShapeType.Filled) pass.
 */
object TapperUiIcons {
    private const val ARC_SEGMENTS_RESTART = 20
    private const val ARC_SEGMENTS_WAVE_INNER = 8
    private const val ARC_SEGMENTS_WAVE_OUTER = 10
    private const val ARC_SEGMENTS_MUG_HANDLE = 12

    private val GEAR_COS = FloatArray(8) { i -> cos(i * 45.0 * PI / 180.0).toFloat() }
    private val GEAR_SIN = FloatArray(8) { i -> sin(i * 45.0 * PI / 180.0).toFloat() }

    private val RESTART_COS = FloatArray(ARC_SEGMENTS_RESTART + 1) { i ->
        cos((-20.0 + (-290.0 * i / ARC_SEGMENTS_RESTART)) * PI / 180.0).toFloat()
    }
    private val RESTART_SIN = FloatArray(ARC_SEGMENTS_RESTART + 1) { i ->
        sin((-20.0 + (-290.0 * i / ARC_SEGMENTS_RESTART)) * PI / 180.0).toFloat()
    }
    private val RESTART_HEAD_COS = cos(50.0 * PI / 180.0).toFloat()
    private val RESTART_HEAD_SIN = sin(50.0 * PI / 180.0).toFloat()

    private val WAVE_IN_COS = FloatArray(ARC_SEGMENTS_WAVE_INNER + 1) { i ->
        cos((48.0 - 96.0 * i / ARC_SEGMENTS_WAVE_INNER) * PI / 180.0).toFloat()
    }
    private val WAVE_IN_SIN = FloatArray(ARC_SEGMENTS_WAVE_INNER + 1) { i ->
        sin((48.0 - 96.0 * i / ARC_SEGMENTS_WAVE_INNER) * PI / 180.0).toFloat()
    }
    private val WAVE_OUT_COS = FloatArray(ARC_SEGMENTS_WAVE_OUTER + 1) { i ->
        cos((52.0 - 104.0 * i / ARC_SEGMENTS_WAVE_OUTER) * PI / 180.0).toFloat()
    }
    private val WAVE_OUT_SIN = FloatArray(ARC_SEGMENTS_WAVE_OUTER + 1) { i ->
        sin((52.0 - 104.0 * i / ARC_SEGMENTS_WAVE_OUTER) * PI / 180.0).toFloat()
    }

    // Precomputed 5-point star outer/inner unit vectors (starting at top, 90 deg)
    private val STAR_OUTER_COS = FloatArray(5) { i -> cos((90.0 + i * 72.0) * PI / 180.0).toFloat() }
    private val STAR_OUTER_SIN = FloatArray(5) { i -> sin((90.0 + i * 72.0) * PI / 180.0).toFloat() }
    private val STAR_INNER_COS = FloatArray(5) { i -> cos((126.0 + i * 72.0) * PI / 180.0).toFloat() }
    private val STAR_INNER_SIN = FloatArray(5) { i -> sin((126.0 + i * 72.0) * PI / 180.0).toFloat() }

    // Precomputed right-side C-handle semicircle unit vectors (90 deg down to -90 deg)
    private val MUG_HANDLE_COS = FloatArray(ARC_SEGMENTS_MUG_HANDLE + 1) { i ->
        cos((90.0 - 180.0 * i / ARC_SEGMENTS_MUG_HANDLE) * PI / 180.0).toFloat()
    }
    private val MUG_HANDLE_SIN = FloatArray(ARC_SEGMENTS_MUG_HANDLE + 1) { i ->
        sin((90.0 - 180.0 * i / ARC_SEGMENTS_MUG_HANDLE) * PI / 180.0).toFloat()
    }

    fun drawPauseIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        scale: Float = 1f,
    ) {
        val barW = 4.6f * scale
        val barH = 16.8f * scale
        val gap = 4.4f * scale
        val half = barW + gap * 0.5f
        GameUiPrimitives.drawRoundedRectFilled(
            shapes, cx - half, cy - barH * 0.5f, barW, barH, 1.8f * scale, color,
        )
        GameUiPrimitives.drawRoundedRectFilled(
            shapes, cx + gap * 0.5f, cy - barH * 0.5f, barW, barH, 1.8f * scale, color,
        )
    }

    fun drawCloseIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        scale: Float = 1f,
    ) {
        val r = 7.4f * scale
        val thick = 2.8f * scale
        shapes.color = color
        drawThickLine(shapes, cx - r, cy - r, cx + r, cy + r, thick)
        drawThickLine(shapes, cx - r, cy + r, cx + r, cy - r, thick)
    }

    fun drawBackArrowIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        scale: Float = 1f,
    ) {
        shapes.color = color
        val tipX = cx - 8.8f * scale
        val headX = cx - 0.8f * scale
        val headHalfH = 7.0f * scale
        shapes.triangle(
            tipX, cy,
            headX, cy + headHalfH,
            headX, cy - headHalfH,
        )
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 2.4f * scale,
            cy - 2.3f * scale,
            11.4f * scale,
            4.6f * scale,
            1.6f * scale,
            color,
        )
    }

    fun drawDirectionArrowIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        dirX: Float,
        dirY: Float,
        color: Color,
        scale: Float = 1f,
    ) {
        shapes.color = color
        val tipLen = 9.0f * scale
        val backLen = 6.5f * scale
        val halfW = 8.5f * scale
        val px = -dirY
        val py = dirX
        shapes.triangle(
            cx + dirX * tipLen, cy + dirY * tipLen,
            cx - dirX * backLen + px * halfW, cy - dirY * backLen + py * halfW,
            cx - dirX * backLen - px * halfW, cy - dirY * backLen - py * halfW,
        )
    }

    fun drawSpeakerIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        muted: Boolean,
        scale: Float = 1f,
    ) {
        shapes.color = color
        shapes.rect(cx - 8.5f * scale, cy - 3.6f * scale, 4.2f * scale, 7.2f * scale)
        drawQuad(
            shapes,
            cx - 4.6f * scale, cy - 3.6f * scale,
            cx + 1.0f * scale, cy - 8.2f * scale,
            cx + 1.0f * scale, cy + 8.2f * scale,
            cx - 4.6f * scale, cy + 3.6f * scale,
        )
        if (!muted) {
            drawPrecomputedArc(shapes, cx + 1.6f * scale, cy, 3.2f * scale, 5.0f * scale, WAVE_IN_COS, WAVE_IN_SIN)
            drawPrecomputedArc(shapes, cx + 1.6f * scale, cy, 6.8f * scale, 8.6f * scale, WAVE_OUT_COS, WAVE_OUT_SIN)
        } else {
            drawThickLine(shapes, cx + 3.4f * scale, cy - 4.2f * scale, cx + 9.4f * scale, cy + 4.2f * scale, 2.2f * scale)
            drawThickLine(shapes, cx + 3.4f * scale, cy + 4.2f * scale, cx + 9.4f * scale, cy - 4.2f * scale, 2.2f * scale)
        }
    }

    fun drawMusicNoteIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        muted: Boolean,
        scale: Float = 1f,
    ) {
        shapes.color = color
        shapes.circle(cx - 5.2f * scale, cy - 5.2f * scale, 3.0f * scale, 12)
        shapes.circle(cx + 4.4f * scale, cy - 3.8f * scale, 3.0f * scale, 12)
        shapes.rect(cx - 3.2f * scale, cy - 5.2f * scale, 2.2f * scale, 12.2f * scale)
        shapes.rect(cx + 6.4f * scale, cy - 3.8f * scale, 2.2f * scale, 12.6f * scale)
        drawQuad(
            shapes,
            cx - 3.2f * scale, cy + 7.0f * scale,
            cx + 8.6f * scale, cy + 9.2f * scale,
            cx + 8.6f * scale, cy + 6.4f * scale,
            cx - 3.2f * scale, cy + 4.2f * scale,
        )
        if (muted) {
            drawThickLine(shapes, cx - 9.0f * scale, cy - 8.2f * scale, cx + 9.0f * scale, cy + 8.6f * scale, 2.4f * scale)
        }
    }

    fun drawHapticsIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        bgCutout: Color,
        muted: Boolean,
        scale: Float = 1f,
    ) {
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 4.6f * scale,
            cy - 8.2f * scale,
            9.2f * scale,
            16.4f * scale,
            2.0f * scale,
            color,
        )
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 3.0f * scale,
            cy - 5.4f * scale,
            6.0f * scale,
            10.8f * scale,
            1.0f * scale,
            bgCutout,
        )
        shapes.color = color
        if (!muted) {
            shapes.rect(cx - 7.8f * scale, cy - 5.2f * scale, 1.8f * scale, 10.4f * scale)
            shapes.rect(cx + 6.0f * scale, cy - 5.2f * scale, 1.8f * scale, 10.4f * scale)
            shapes.rect(cx - 10.6f * scale, cy - 2.8f * scale, 1.6f * scale, 5.6f * scale)
            shapes.rect(cx + 9.0f * scale, cy - 2.8f * scale, 1.6f * scale, 5.6f * scale)
        } else {
            drawThickLine(shapes, cx - 8.8f * scale, cy - 7.8f * scale, cx + 8.8f * scale, cy + 7.8f * scale, 2.3f * scale)
        }
    }

    fun drawGamepadIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        bgCutout: Color,
        scale: Float = 1f,
    ) {
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 10.4f * scale,
            cy - 6.0f * scale,
            20.8f * scale,
            12.0f * scale,
            5.2f * scale,
            color,
        )
        // Left D-pad cutout
        shapes.color = bgCutout
        shapes.rect(cx - 7.2f * scale, cy - 1.1f * scale, 6.0f * scale, 2.2f * scale)
        shapes.rect(cx - 5.3f * scale, cy - 3.0f * scale, 2.2f * scale, 6.0f * scale)
        // Right action buttons cutout
        shapes.circle(cx + 4.4f * scale, cy + 1.8f * scale, 1.55f * scale, 10)
        shapes.circle(cx + 7.2f * scale, cy - 1.4f * scale, 1.55f * scale, 10)
    }

    fun drawMotionIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        reduced: Boolean,
        scale: Float = 1f,
    ) {
        shapes.color = color
        val r = 5.4f * scale
        shapes.triangle(cx + 3.0f * scale, cy + r, cx + 3.0f * scale + r, cy, cx + 3.0f * scale, cy - r)
        shapes.triangle(cx + 3.0f * scale, cy + r, cx + 3.0f * scale - r, cy, cx + 3.0f * scale, cy - r)
        if (!reduced) {
            shapes.rect(cx - 9.4f * scale, cy + 3.2f * scale, 6.6f * scale, 2.0f * scale)
            shapes.rect(cx - 10.8f * scale, cy - 1.0f * scale, 7.6f * scale, 2.0f * scale)
            shapes.rect(cx - 8.4f * scale, cy - 5.2f * scale, 5.6f * scale, 2.0f * scale)
        } else {
            shapes.rect(cx - 9.2f * scale, cy - 1.0f * scale, 5.8f * scale, 2.0f * scale)
        }
    }

    fun drawSettingsGearIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        bgCutout: Color,
        scale: Float = 1f,
    ) {
        shapes.color = color
        val innerR = 6.2f * scale
        val outerR = 10.6f * scale
        val halfW = 2.0f * scale
        for (i in 0 until 8) {
            val ux = GEAR_COS[i]
            val uy = GEAR_SIN[i]
            val px = -uy * halfW
            val py = ux * halfW
            val x1 = cx + ux * innerR
            val y1 = cy + uy * innerR
            val x2 = cx + ux * outerR
            val y2 = cy + uy * outerR
            drawQuad(
                shapes,
                x1 - px, y1 - py,
                x1 + px, y1 + py,
                x2 + px * 0.82f, y2 + py * 0.82f,
                x2 - px * 0.82f, y2 - py * 0.82f,
            )
        }
        shapes.circle(cx, cy, 7.6f * scale, 20)
        shapes.color = bgCutout
        shapes.circle(cx, cy, 3.6f * scale, 16)
    }

    fun drawInfoIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        bgCutout: Color,
        scale: Float = 1f,
    ) {
        shapes.color = color
        shapes.circle(cx, cy, 10.0f * scale, 22)
        shapes.color = bgCutout
        shapes.circle(cx, cy, 7.9f * scale, 20)

        shapes.color = color
        shapes.circle(cx, cy + 4.2f * scale, 1.55f * scale, 12)
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 1.4f * scale,
            cy - 5.4f * scale,
            2.8f * scale,
            7.2f * scale,
            1.2f * scale,
            color,
        )
    }

    fun drawRestartIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        scale: Float = 1f,
    ) {
        val rMid = 8.4f * scale
        val halfThick = 1.75f * scale
        shapes.color = color
        drawPrecomputedArc(shapes, cx, cy, rMid - halfThick, rMid + halfThick, RESTART_COS, RESTART_SIN)

        val ux = RESTART_HEAD_COS
        val uy = RESTART_HEAD_SIN
        val tx = uy
        val ty = -ux
        val ax = cx + ux * rMid
        val ay = cy + uy * rMid
        val tipLen = 5.8f * scale
        val backLen = 1.4f * scale
        val barbHalfW = 4.8f * scale
        shapes.triangle(
            ax + tx * tipLen, ay + ty * tipLen,
            ax - tx * backLen + ux * barbHalfW, ay - ty * backLen + uy * barbHalfW,
            ax - tx * backLen - ux * barbHalfW, ay - ty * backLen - uy * barbHalfW,
        )
    }

    fun drawHomeIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        bgCutout: Color,
        scale: Float = 1f,
    ) {
        shapes.color = color
        shapes.triangle(
            cx - 10.8f * scale, cy + 0.4f * scale,
            cx + 10.8f * scale, cy + 0.4f * scale,
            cx, cy + 9.8f * scale,
        )
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 7.8f * scale,
            cy - 9.0f * scale,
            15.6f * scale,
            10.2f * scale,
            1.6f * scale,
            color,
        )
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 2.6f * scale,
            cy - 9.2f * scale,
            5.2f * scale,
            6.2f * scale,
            1.2f * scale,
            bgCutout,
        )
    }

    fun drawShieldIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        bgCutout: Color,
        scale: Float = 1f,
    ) {
        val w = 8.0f * scale
        val topY = cy + 9.4f * scale
        val midY = cy + 6.4f * scale
        val waistY = cy - 1.4f * scale
        val botY = cy - 9.4f * scale
        shapes.color = color
        shapes.triangle(cx, topY, cx - w, midY, cx + w, midY)
        shapes.rect(cx - w, waistY, w * 2f, midY - waistY)
        shapes.triangle(cx - w, waistY, cx + w, waistY, cx, botY)

        // Subtle inner cutout + checkmark bar
        val iw = 5.4f * scale
        val iTop = cy + 6.8f * scale
        val iMid = cy + 4.6f * scale
        val iWaist = cy - 1.0f * scale
        val iBot = cy - 6.4f * scale
        shapes.color = bgCutout
        shapes.triangle(cx, iTop, cx - iw, iMid, cx + iw, iMid)
        shapes.rect(cx - iw, iWaist, iw * 2f, iMid - iWaist)
        shapes.triangle(cx - iw, iWaist, cx + iw, iWaist, cx, iBot)

        shapes.color = color
        drawThickLine(shapes, cx - 3.2f * scale, cy - 0.4f * scale, cx - 0.6f * scale, cy - 3.0f * scale, 1.9f * scale)
        drawThickLine(shapes, cx - 1.0f * scale, cy - 2.8f * scale, cx + 3.6f * scale, cy + 2.4f * scale, 1.9f * scale)
    }

    fun drawMugIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        bgCutout: Color,
        scale: Float = 1f,
    ) {
        val baseY = cy - 0.9f * scale
        val bodyLeft = cx - 8.2f * scale
        val bodyW = 12.6f * scale
        val bodyBottom = baseY - 9.2f * scale
        val bodyH = 14.2f * scale

        // Curved C-handle on the right side (no cutout required)
        shapes.color = color
        drawPrecomputedArc(
            shapes,
            cx + 3.6f * scale,
            baseY - 2.6f * scale,
            3.3f * scale,
            5.7f * scale,
            MUG_HANDLE_COS,
            MUG_HANDLE_SIN,
        )

        // Mug glass body and slightly proud bottom base
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            bodyLeft,
            bodyBottom,
            bodyW,
            bodyH,
            2.0f * scale,
            color,
        )
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 8.8f * scale,
            baseY - 9.8f * scale,
            13.8f * scale,
            2.4f * scale,
            1.1f * scale,
            color,
        )

        // Dark root-beer liquid interior
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            bodyLeft + 1.8f * scale,
            bodyBottom + 2.0f * scale,
            bodyW - 3.6f * scale,
            10.6f * scale,
            1.2f * scale,
            bgCutout,
        )

        // Two crisp vertical glass flute highlights inside the liquid
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 4.2f * scale,
            baseY - 5.4f * scale,
            1.3f * scale,
            6.6f * scale,
            0.65f * scale,
            color,
        )
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 0.9f * scale,
            baseY - 5.4f * scale,
            1.3f * scale,
            6.6f * scale,
            0.65f * scale,
            color,
        )

        // Fluffy overflowing foam head + collar + upper-left foam drip
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 8.8f * scale,
            baseY + 3.0f * scale,
            13.8f * scale,
            3.4f * scale,
            1.6f * scale,
            color,
        )
        shapes.color = color
        shapes.circle(cx - 5.6f * scale, baseY + 6.4f * scale, 3.4f * scale, 14)
        shapes.circle(cx - 1.9f * scale, baseY + 7.6f * scale, 4.0f * scale, 16)
        shapes.circle(cx + 1.8f * scale, baseY + 6.4f * scale, 3.4f * scale, 14)
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 7.8f * scale,
            baseY + 0.0f * scale,
            2.6f * scale,
            4.8f * scale,
            1.3f * scale,
            color,
        )
    }

    fun drawStarIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        color: Color,
        scale: Float = 1f,
    ) {
        val outerR = 10.2f * scale
        val innerR = 4.4f * scale
        shapes.color = color
        for (i in 0 until 5) {
            val prevInner = (i + 4) % 5
            shapes.triangle(
                cx, cy,
                cx + STAR_OUTER_COS[i] * outerR, cy + STAR_OUTER_SIN[i] * outerR,
                cx + STAR_INNER_COS[i] * innerR, cy + STAR_INNER_SIN[i] * innerR,
            )
            shapes.triangle(
                cx, cy,
                cx + STAR_OUTER_COS[i] * outerR, cy + STAR_OUTER_SIN[i] * outerR,
                cx + STAR_INNER_COS[prevInner] * innerR, cy + STAR_INNER_SIN[prevInner] * innerR,
            )
        }
    }

    private fun drawPrecomputedArc(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        rIn: Float,
        rOut: Float,
        cosTable: FloatArray,
        sinTable: FloatArray,
    ) {
        for (i in 0 until cosTable.size - 1) {
            val c0 = cosTable[i]
            val s0 = sinTable[i]
            val c1 = cosTable[i + 1]
            val s1 = sinTable[i + 1]
            drawQuad(
                shapes,
                cx + c0 * rIn, cy + s0 * rIn,
                cx + c0 * rOut, cy + s0 * rOut,
                cx + c1 * rOut, cy + s1 * rOut,
                cx + c1 * rIn, cy + s1 * rIn,
            )
        }
    }

    private fun drawThickLine(
        shapes: ShapeRenderer,
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        thickness: Float,
    ) {
        val dx = x2 - x1
        val dy = y2 - y1
        val len = sqrt(dx * dx + dy * dy)
        if (len < 1e-4f) return
        val nx = -dy / len * (thickness * 0.5f)
        val ny = dx / len * (thickness * 0.5f)
        drawQuad(
            shapes,
            x1 - nx, y1 - ny,
            x1 + nx, y1 + ny,
            x2 + nx, y2 + ny,
            x2 - nx, y2 - ny,
        )
    }

    private fun drawQuad(
        shapes: ShapeRenderer,
        x1: Float, y1: Float,
        x2: Float, y2: Float,
        x3: Float, y3: Float,
        x4: Float, y4: Float,
    ) {
        shapes.triangle(x1, y1, x2, y2, x3, y3)
        shapes.triangle(x1, y1, x3, y3, x4, y4)
    }
}

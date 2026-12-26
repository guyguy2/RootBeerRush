package com.happypuppy.rootbeerrush.input

import com.badlogic.gdx.Input
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.viewport.Viewport
import com.happypuppy.rootbeerrush.render.PerspectiveMapper
import com.happypuppy.rootbeerrush.sim.BonusPhase
import com.happypuppy.rootbeerrush.sim.ControlMode
import com.happypuppy.rootbeerrush.sim.GamePhase
import com.happypuppy.rootbeerrush.sim.TapperSimulation
import com.happypuppy.rootbeerrush.ui.ClassicPadGeometry
import com.happypuppy.rootbeerrush.ui.ClassicPadLayout
import com.happypuppy.rootbeerrush.ui.GameUiPalette
import com.happypuppy.rootbeerrush.ui.GameUiPrimitives
import com.happypuppy.rootbeerrush.ui.StartupSplashController
import com.happypuppy.rootbeerrush.ui.TapperHudAndModals
import com.happypuppy.rootbeerrush.ui.TapperUiIcons
import kotlin.math.abs

/**
 * Multi-touch pointer-isolated input controller supporting:
 * - Modal / HUD overlays (consumes all touches when visible)
 * - Direct-Touch Arcade (default): tap/hold any tap handle to jump+pour; tap/drag lanes to run
 * - Classic Arcade Pad: left 4-way D-pad + right POUR button
 * - Bonus Round can selection
 * - Hardware keyboard (Arrows / WASD + Space + Esc/Back)
 */
class TapperInputController(
    private val viewport: Viewport,
    private val sim: TapperSimulation,
    private val ui: TapperHudAndModals,
    private val startupSplash: StartupSplashController,
    private val onBackPressed: () -> Unit,
    private val onSplashSkipped: () -> Unit = {},
) : InputAdapter() {

    var controlMode: ControlMode = ControlMode.DIRECT_TOUCH

    private val scratchVec = Vector2()
    private var pourPointer = -1
    private var lanePointer = -1
    private var padMovePointer = -1
    private var padDirX = 0f

    // Classic Arcade Pad geometry (dynamically anchored to viewport bounds & safe insets)
    private var padGeometry: ClassicPadGeometry = ClassicPadLayout.defaultGeometry

    private val padBgColor = Color(0.07f, 0.10f, 0.19f, 0.72f)
    private val padActiveColor = Color(0.13f, 0.83f, 0.93f, 0.45f)
    private val pourActiveColor = Color(0.96f, 0.62f, 0.04f, 0.88f)
    private val pourIdleColor = Color(0.96f, 0.62f, 0.04f, 0.62f)
    private val pourCoreColor = Color(0.71f, 0.33f, 0.04f, 0.90f)
    private val pourCoreActiveColor = Color(0.84f, 0.42f, 0.05f, 0.96f)
    private val pourLiquidColor = Color(0.32f, 0.14f, 0.03f, 1.0f)

    private var leftKeyHeld = false
    private var rightKeyHeld = false

    fun updateViewportBounds(
        visibleLeftX: Float,
        visibleBottomY: Float,
        worldW: Float,
        worldH: Float,
        safeLeft: Float = 0f,
        safeRight: Float = 0f,
        safeBottom: Float = 0f,
    ) {
        padGeometry = ClassicPadLayout.compute(
            visibleLeftX = visibleLeftX,
            visibleBottomY = visibleBottomY,
            worldW = worldW,
            worldH = worldH,
            safeLeft = safeLeft,
            safeRight = safeRight,
            safeBottom = safeBottom,
        )
    }

    fun renderClassicPadOverlay(shapes: ShapeRenderer) {
        if (controlMode != ControlMode.CLASSIC_PAD || sim.phase != GamePhase.PLAYING || ui.hasModalOpen) {
            return
        }
        val padUp = padGeometry.padUp
        val padDown = padGeometry.padDown
        val padLeft = padGeometry.padLeft
        val padRight = padGeometry.padRight
        val pourBtnCenterX = padGeometry.pourCenterX
        val pourBtnCenterY = padGeometry.pourCenterY
        val pourBtnRadius = padGeometry.pourRadius
        val isPourPressed = pourPointer != -1

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        GameUiPrimitives.drawButtonFilled(shapes, padUp, padBgColor, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, padDown, padBgColor, 10f)
        GameUiPrimitives.drawButtonFilled(
            shapes,
            padLeft,
            if (padDirX < -0.1f) padActiveColor else padBgColor,
            10f,
        )
        GameUiPrimitives.drawButtonFilled(
            shapes,
            padRight,
            if (padDirX > 0.1f) padActiveColor else padBgColor,
            10f,
        )

        // Vector directional arrows (replaces raw ASCII ^ / v / < / >)
        TapperUiIcons.drawDirectionArrowIcon(shapes, padUp.centerX, padUp.centerY, 0f, 1f, GameUiPalette.TEXT_PRIMARY)
        TapperUiIcons.drawDirectionArrowIcon(shapes, padDown.centerX, padDown.centerY, 0f, -1f, GameUiPalette.TEXT_PRIMARY)
        TapperUiIcons.drawDirectionArrowIcon(shapes, padLeft.centerX, padLeft.centerY, -1f, 0f, GameUiPalette.TEXT_PRIMARY)
        TapperUiIcons.drawDirectionArrowIcon(shapes, padRight.centerX, padRight.centerY, 1f, 0f, GameUiPalette.TEXT_PRIMARY)

        // Right pour circular button with foamy root-beer mug icon
        shapes.color = if (isPourPressed) pourActiveColor else pourIdleColor
        shapes.circle(pourBtnCenterX, pourBtnCenterY, pourBtnRadius, 28)
        shapes.color = GameUiPalette.TEXT_PRIMARY
        shapes.circle(pourBtnCenterX, pourBtnCenterY, pourBtnRadius - 4f, 28)
        shapes.color = if (isPourPressed) pourCoreActiveColor else pourCoreColor
        shapes.circle(pourBtnCenterX, pourBtnCenterY, pourBtnRadius - 7f, 28)

        TapperUiIcons.drawMugIcon(
            shapes = shapes,
            cx = pourBtnCenterX,
            cy = if (isPourPressed) pourBtnCenterY - 1.5f else pourBtnCenterY,
            color = GameUiPalette.TEXT_PRIMARY,
            bgCutout = pourLiquidColor,
            scale = if (isPourPressed) 2.08f else 1.95f,
        )

        shapes.end()
    }

    fun clearActivePointers() {
        pourPointer = -1
        lanePointer = -1
        padMovePointer = -1
        padDirX = 0f
        sim.setRunDirection(0f)
    }

    override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        if (startupSplash.isActive) {
            if (startupSplash.skip()) {
                onSplashSkipped()
            }
            return true
        }
        unproject(screenX, screenY)
        val wx = scratchVec.x
        val wy = scratchVec.y

        // 1. UI / Modals / Pause button get top priority and block gameplay passthrough
        if (ui.handleTouchDown(wx, wy, sim.phase)) {
            return true
        }

        // 2. Bonus Round picking
        if (sim.phase == GamePhase.BONUS_ROUND && sim.bonusRound.phase == BonusPhase.PICKING) {
            for (can in sim.bonusRound.cans) {
                val cx = PerspectiveMapper.bonusCanCenterX(can.visualX)
                val cy = PerspectiveMapper.bonusCanCenterY(can.visualY) + 32f
                if (abs(wx - cx) <= 44f && abs(wy - cy) <= 58f) {
                    sim.pickBonusCan(can.slotIndex)
                    return true
                }
            }
            return true
        }

        if (sim.phase != GamePhase.PLAYING) {
            return true
        }

        // 3. Gameplay input
        if (controlMode == ControlMode.CLASSIC_PAD) {
            val dx = wx - padGeometry.pourCenterX
            val dy = wy - padGeometry.pourCenterY
            if (dx * dx + dy * dy <= padGeometry.pourHitRadius * padGeometry.pourHitRadius) {
                pourPointer = pointer
                sim.beginPour()
                return true
            }
            if (padGeometry.padUp.contains(wx, wy)) {
                sim.moveBar(-1)
                return true
            }
            if (padGeometry.padDown.contains(wx, wy)) {
                sim.moveBar(1)
                return true
            }
            if (padGeometry.padLeft.contains(wx, wy)) {
                padMovePointer = pointer
                padDirX = -1f
                sim.setRunDirection(-1f)
                return true
            }
            if (padGeometry.padRight.contains(wx, wy)) {
                padMovePointer = pointer
                padDirX = 1f
                sim.setRunDirection(1f)
                return true
            }
        } else {
            // DIRECT_TOUCH mode:
            // Check right-side tap handles first
            for (bar in 0 until TapperSimulation.BAR_COUNT) {
                if (PerspectiveMapper.tapHitRects[bar].contains(wx, wy)) {
                    pourPointer = pointer
                    sim.jumpToBarAndPour(bar)
                    return true
                }
            }
            // Check bar lane body: dash to that lane & X position to grab tips / catch empty mugs
            for (bar in 0 until TapperSimulation.BAR_COUNT) {
                if (PerspectiveMapper.laneHitRects[bar].contains(wx, wy)) {
                    lanePointer = pointer
                    val normX = PerspectiveMapper.worldXToNorm(bar, wx)
                    sim.runToLanePosition(bar, normX)
                    return true
                }
            }
        }
        return false
    }

    override fun touchDragged(screenX: Int, screenY: Int, pointer: Int): Boolean {
        if (startupSplash.isActive) return true
        if (sim.phase != GamePhase.PLAYING || ui.hasModalOpen) return false
        unproject(screenX, screenY)
        val wx = scratchVec.x
        val wy = scratchVec.y

        if (controlMode == ControlMode.CLASSIC_PAD && pointer == padMovePointer) {
            padDirX = when {
                padGeometry.padLeft.contains(wx, wy) -> -1f
                padGeometry.padRight.contains(wx, wy) -> 1f
                else -> 0f
            }
            sim.setRunDirection(padDirX)
            return true
        }

        if (controlMode == ControlMode.DIRECT_TOUCH && pointer == lanePointer) {
            val bar = findNearestBar(wy)
            val normX = PerspectiveMapper.worldXToNorm(bar, wx)
            sim.runToLanePosition(bar, normX)
            return true
        }
        return false
    }

    override fun touchUp(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        if (startupSplash.isActive) return true
        if (pointer == pourPointer) {
            pourPointer = -1
            sim.releasePour()
            return true
        }
        if (pointer == padMovePointer) {
            padMovePointer = -1
            padDirX = 0f
            sim.setRunDirection(0f)
            return true
        }
        if (pointer == lanePointer) {
            lanePointer = -1
            return true
        }
        return false
    }

    override fun keyDown(keycode: Int): Boolean {
        if (startupSplash.isActive) {
            if (keycode == Input.Keys.BACK || keycode == Input.Keys.ESCAPE) {
                return false
            }
            if (keycode == Input.Keys.ENTER || keycode == Input.Keys.SPACE || keycode == Input.Keys.DPAD_CENTER) {
                if (startupSplash.skip()) {
                    onSplashSkipped()
                }
            }
            return true
        }
        when (keycode) {
            Input.Keys.BACK, Input.Keys.ESCAPE, Input.Keys.P -> {
                onBackPressed()
                return true
            }
            Input.Keys.UP, Input.Keys.W -> {
                if (sim.phase == GamePhase.PLAYING && !ui.hasModalOpen) {
                    sim.moveBar(-1)
                    return true
                }
            }
            Input.Keys.DOWN, Input.Keys.S -> {
                if (sim.phase == GamePhase.PLAYING && !ui.hasModalOpen) {
                    sim.moveBar(1)
                    return true
                }
            }
            Input.Keys.LEFT, Input.Keys.A -> {
                leftKeyHeld = true
                updateKeyboardRun()
                return true
            }
            Input.Keys.RIGHT, Input.Keys.D -> {
                rightKeyHeld = true
                updateKeyboardRun()
                return true
            }
            Input.Keys.SPACE, Input.Keys.ENTER -> {
                if (sim.phase == GamePhase.PLAYING && !ui.hasModalOpen) {
                    sim.beginPour()
                    return true
                } else if (sim.phase == GamePhase.READY && !ui.hasModalOpen) {
                    sim.startNewGame()
                    return true
                }
            }
        }
        return false
    }

    override fun keyUp(keycode: Int): Boolean {
        if (startupSplash.isActive) return true
        when (keycode) {
            Input.Keys.LEFT, Input.Keys.A -> {
                leftKeyHeld = false
                updateKeyboardRun()
                return true
            }
            Input.Keys.RIGHT, Input.Keys.D -> {
                rightKeyHeld = false
                updateKeyboardRun()
                return true
            }
            Input.Keys.SPACE, Input.Keys.ENTER -> {
                if (sim.phase == GamePhase.PLAYING) {
                    sim.releasePour()
                    return true
                }
            }
        }
        return false
    }

    private fun updateKeyboardRun() {
        val dir = (if (rightKeyHeld) 1f else 0f) - (if (leftKeyHeld) 1f else 0f)
        sim.setRunDirection(dir)
    }

    private fun findNearestBar(wy: Float): Int {
        var best = 0
        var bestDist = Float.MAX_VALUE
        for (b in 0 until TapperSimulation.BAR_COUNT) {
            val d = abs(wy - PerspectiveMapper.barY(b))
            if (d < bestDist) {
                bestDist = d
                best = b
            }
        }
        return best
    }

    private fun unproject(screenX: Int, screenY: Int) {
        scratchVec.set(screenX.toFloat(), screenY.toFloat())
        viewport.unproject(scratchVec)
    }
}

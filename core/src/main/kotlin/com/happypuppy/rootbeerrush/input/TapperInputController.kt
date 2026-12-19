package com.happypuppy.rootbeerrush.input

import com.badlogic.gdx.Input
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.viewport.Viewport
import com.happypuppy.rootbeerrush.render.PerspectiveMapper
import com.happypuppy.rootbeerrush.sim.BonusPhase
import com.happypuppy.rootbeerrush.sim.ControlMode
import com.happypuppy.rootbeerrush.sim.GamePhase
import com.happypuppy.rootbeerrush.sim.TapperSimulation
import com.happypuppy.rootbeerrush.ui.GameUiPalette
import com.happypuppy.rootbeerrush.ui.GameUiPrimitives
import com.happypuppy.rootbeerrush.ui.HitRect
import com.happypuppy.rootbeerrush.ui.StartupSplashController
import com.happypuppy.rootbeerrush.ui.TapperHudAndModals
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

    // Classic Arcade Pad geometry (in 960x540 Y-up virtual world)
    private val padUp = HitRect(76f, 146f, 52f, 52f)
    private val padDown = HitRect(76f, 32f, 52f, 52f)
    private val padLeft = HitRect(20f, 89f, 52f, 52f)
    private val padRight = HitRect(132f, 89f, 52f, 52f)
    private val pourBtnCenterX = 870f
    private val pourBtnCenterY = 104f
    private val pourBtnRadius = 46f

    private var leftKeyHeld = false
    private var rightKeyHeld = false

    fun renderClassicPadOverlay(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
    ) {
        if (controlMode != ControlMode.CLASSIC_PAD || sim.phase != GamePhase.PLAYING || ui.hasModalOpen) {
            return
        }
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        val padBg = Color(0.07f, 0.10f, 0.19f, 0.72f)
        val padActive = Color(0.13f, 0.83f, 0.93f, 0.45f)

        GameUiPrimitives.drawButtonFilled(shapes, padUp, padBg, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, padDown, padBg, 10f)
        GameUiPrimitives.drawButtonFilled(
            shapes,
            padLeft,
            if (padDirX < -0.1f) padActive else padBg,
            10f,
        )
        GameUiPrimitives.drawButtonFilled(
            shapes,
            padRight,
            if (padDirX > 0.1f) padActive else padBg,
            10f,
        )

        // Right POUR circular button
        shapes.color = if (pourPointer != -1) {
            Color(0.96f, 0.62f, 0.04f, 0.88f)
        } else {
            Color(0.96f, 0.62f, 0.04f, 0.62f)
        }
        shapes.circle(pourBtnCenterX, pourBtnCenterY, pourBtnRadius, 28)
        shapes.color = GameUiPalette.TEXT_PRIMARY
        shapes.circle(pourBtnCenterX, pourBtnCenterY, pourBtnRadius - 4f, 28)
        shapes.color = Color(0.71f, 0.33f, 0.04f, 0.90f)
        shapes.circle(pourBtnCenterX, pourBtnCenterY, pourBtnRadius - 7f, 28)

        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "^", padUp.x + 26f, padUp.y + 26f, 0.56f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "v", padDown.x + 26f, padDown.y + 26f, 0.48f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "<", padLeft.x + 26f, padLeft.y + 26f, 0.54f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, ">", padRight.x + 26f, padRight.y + 26f, 0.54f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "POUR", pourBtnCenterX, pourBtnCenterY, 0.52f)
        batch.end()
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
            val dx = wx - pourBtnCenterX
            val dy = wy - pourBtnCenterY
            if (dx * dx + dy * dy <= (pourBtnRadius + 10f) * (pourBtnRadius + 10f)) {
                pourPointer = pointer
                sim.beginPour()
                return true
            }
            if (padUp.contains(wx, wy)) {
                sim.moveBar(-1)
                return true
            }
            if (padDown.contains(wx, wy)) {
                sim.moveBar(1)
                return true
            }
            if (padLeft.contains(wx, wy)) {
                padMovePointer = pointer
                padDirX = -1f
                sim.setRunDirection(-1f)
                return true
            }
            if (padRight.contains(wx, wy)) {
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
                padLeft.contains(wx, wy) -> -1f
                padRight.contains(wx, wy) -> 1f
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

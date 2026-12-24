package com.happypuppy.rootbeerrush.ui

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.rootbeerrush.data.GameSettings
import com.happypuppy.rootbeerrush.render.PerspectiveMapper
import com.happypuppy.rootbeerrush.sim.ControlMode
import com.happypuppy.rootbeerrush.sim.GamePhase
import com.happypuppy.rootbeerrush.sim.TapperHudSnapshot
import com.happypuppy.rootbeerrush.sim.TapperSimulation

data class SafeInsets(
    var left: Float = 0f,
    var right: Float = 0f,
    var top: Float = 0f,
    var bottom: Float = 0f,
) {
    fun set(left: Float, right: Float, top: Float, bottom: Float) {
        this.left = left
        this.right = right
        this.top = top
        this.bottom = bottom
    }
}

data class AppBuildInfo(
    val versionName: String,
    val versionCode: Long,
    val systemReducedMotion: Boolean = false,
    val systemReducedMotionProvider: () -> Boolean = { systemReducedMotion },
    val storeLabel: String = "Google Play",
)

enum class ActiveSheet {
    NONE,
    SETTINGS,
    ABOUT,
    CONFIRM_RESET_BEST,
}

/**
 * HappyPuppyApps Option A dark-first HUD bar and input-isolated modal overlays.
 */
class TapperHudAndModals(
    private val buildInfo: AppBuildInfo,
    private val onStartGame: () -> Unit,
    private val onResumeGame: () -> Unit,
    private val onPauseGame: () -> Unit,
    private val onRestartGame: () -> Unit,
    private val onReturnToTitle: () -> Unit,
    private val onUpdateSettings: (GameSettings) -> Unit,
    private val onResetHighScore: () -> Unit,
    private val onRateApp: () -> Unit,
    private val onOpenPrivacyPolicy: () -> Unit,
    private val onUiClick: () -> Unit,
) {
    var activeSheet: ActiveSheet = ActiveSheet.NONE
        private set

    var settings: GameSettings = GameSettings()

    private var leftX = 0f
    private var bottomY = 0f
    private var fullW = PerspectiveMapper.WORLD_W
    private var fullH = PerspectiveMapper.WORLD_H
    private var safeInsetLeft = 0f
    private var safeInsetRight = 0f
    private var safeInsetTop = 0f

    private val splashBgColor = Color(GameUiPalette.BG_CANVAS)
    private val splashAccentColor = Color(GameUiPalette.ACCENT_WARN)
    private val splashSurfaceColor = Color(GameUiPalette.SURFACE_ELEVATED)
    private val splashTextPrimary = Color(GameUiPalette.TEXT_PRIMARY)
    private val splashTextSecondary = Color(GameUiPalette.TEXT_SECONDARY)

    private val logoTexture: Texture? = run {
        val f = Gdx.files.internal("images/happy_puppy_logo.png")
        if (f.exists()) {
            Texture(f).apply {
                setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
            }
        } else {
            null
        }
    }

    // Hit rectangles (recomputed cleanly)
    private val pauseBtnRect = HitRect()
    private val modalCard = HitRect()
    private val primaryBtn = HitRect()
    private val secondaryBtn = HitRect()
    private val tertiaryBtn = HitRect()

    // Settings rows
    private val soundRowRect = HitRect()
    private val musicRowRect = HitRect()
    private val hapticsRowRect = HitRect()
    private val controlsRowRect = HitRect()
    private val reducedMotionRowRect = HitRect()
    private val resetBestRowRect = HitRect()
    private val aboutRowRect = HitRect()
    private val closeSheetBtnRect = HitRect()

    // About buttons
    private val privacyBtnRect = HitRect()
    private val rateBtnRect = HitRect()

    val hasModalOpen: Boolean
        get() = activeSheet != ActiveSheet.NONE

    fun updateViewportBounds(
        visibleLeftX: Float,
        visibleBottomY: Float,
        worldW: Float,
        worldH: Float,
        safeLeft: Float = 0f,
        safeRight: Float = 0f,
        safeTop: Float = 0f,
    ) {
        leftX = visibleLeftX
        bottomY = visibleBottomY
        fullW = worldW
        fullH = worldH
        safeInsetLeft = safeLeft.coerceAtLeast(0f)
        safeInsetRight = safeRight.coerceAtLeast(0f)
        safeInsetTop = safeTop.coerceAtLeast(0f)
    }

    fun closeSheet() {
        activeSheet = ActiveSheet.NONE
    }

    fun render(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        snap: TapperHudSnapshot,
    ) {
        val topY = bottomY + fullH
        val hudY = topY - safeInsetTop - PerspectiveMapper.HUD_HEIGHT
        val safeLeft = leftX + maxOf(24f, safeInsetLeft + 8f)
        val safeRight = leftX + fullW - maxOf(24f, safeInsetRight + 8f)

        // 1. Top HUD Bar
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SURFACE_HUD
        shapes.rect(leftX, hudY, fullW, PerspectiveMapper.HUD_HEIGHT + safeInsetTop)
        shapes.color = GameUiPalette.BORDER_SUBTLE
        shapes.rect(leftX, hudY, fullW, 2f)

        // Life mini-mugs in HUD
        val livesStartX = 520f
        val lifeCenterY = hudY + 26f
        for (i in 0 until TapperSimulation.MAX_LIVES) {
            val mx = livesStartX + i * 24f
            if (i < snap.lives) {
                shapes.color = GameUiPalette.ACCENT_WARN
                shapes.rect(mx, lifeCenterY - 9f, 11f, 14f)
                shapes.color = GameUiPalette.TEXT_PRIMARY
                shapes.rect(mx - 1f, lifeCenterY + 5f, 13f, 4f)
            } else {
                shapes.color = GameUiPalette.BORDER_SUBTLE
                shapes.rect(mx, lifeCenterY - 9f, 11f, 14f)
            }
        }

        // Pause button (>= 48x48 virtual units)
        pauseBtnRect.set(safeRight - 88f, hudY + 4f, 88f, 48f)
        if (snap.phase == GamePhase.PLAYING || snap.phase == GamePhase.BONUS_ROUND) {
            GameUiPrimitives.drawButtonFilled(shapes, pauseBtnRect, GameUiPalette.SURFACE_ELEVATED, 10f)
        }
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawLeftText(
            batch, font, layout,
            "SCORE ${snap.score}",
            safeLeft, hudY + 28f, 0.50f, GameUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawLeftText(
            batch, font, layout,
            "BEST ${snap.highScore}",
            safeLeft + 195f, hudY + 28f, 0.44f, GameUiPalette.TEXT_SECONDARY,
        )
        GameUiPrimitives.drawLeftText(
            batch, font, layout,
            "STAGE ${snap.stageNumber}",
            390f, hudY + 28f, 0.44f, GameUiPalette.ACCENT_PRIMARY,
        )
        if (snap.phase == GamePhase.PLAYING || snap.phase == GamePhase.BONUS_ROUND) {
            GameUiPrimitives.drawCenteredText(
                batch, font, layout,
                "PAUSE",
                pauseBtnRect.x + pauseBtnRect.w * 0.5f,
                pauseBtnRect.y + pauseBtnRect.h * 0.5f,
                0.42f,
                GameUiPalette.TEXT_PRIMARY,
            )
        }
        batch.end()

        // 2. Modal Sheets or Game Phase Overlays
        when {
            activeSheet == ActiveSheet.SETTINGS -> renderSettingsModal(shapes, batch, font, layout)
            activeSheet == ActiveSheet.ABOUT -> renderAboutModal(shapes, batch, font, layout)
            activeSheet == ActiveSheet.CONFIRM_RESET_BEST -> renderConfirmResetModal(shapes, batch, font, layout)
            snap.phase == GamePhase.READY -> renderReadyModal(shapes, batch, font, layout, snap)
            snap.phase == GamePhase.PAUSED -> renderPausedModal(shapes, batch, font, layout, snap)
            snap.phase == GamePhase.STAGE_CLEAR -> renderStageClearBanner(shapes, batch, font, layout, snap)
            snap.phase == GamePhase.GAME_OVER -> renderGameOverModal(shapes, batch, font, layout, snap)
        }
    }

    fun handleTouchDown(wx: Float, wy: Float, phase: GamePhase): Boolean {
        when (activeSheet) {
            ActiveSheet.SETTINGS -> {
                when {
                    soundRowRect.contains(wx, wy) -> {
                        val next = settings.copy(soundEnabled = !settings.soundEnabled)
                        settings = next
                        onUpdateSettings(next)
                        onUiClick()
                    }
                    musicRowRect.contains(wx, wy) -> {
                        val next = settings.copy(musicEnabled = !settings.musicEnabled)
                        settings = next
                        onUpdateSettings(next)
                        onUiClick()
                    }
                    hapticsRowRect.contains(wx, wy) -> {
                        val next = settings.copy(hapticsEnabled = !settings.hapticsEnabled)
                        settings = next
                        onUpdateSettings(next)
                        onUiClick()
                    }
                    controlsRowRect.contains(wx, wy) -> {
                        val nextMode = if (settings.controlMode == ControlMode.DIRECT_TOUCH) {
                            ControlMode.CLASSIC_PAD
                        } else {
                            ControlMode.DIRECT_TOUCH
                        }
                        val next = settings.copy(controlMode = nextMode)
                        settings = next
                        onUpdateSettings(next)
                        onUiClick()
                    }
                    reducedMotionRowRect.contains(wx, wy) -> {
                        val next = settings.copy(reducedMotion = !settings.reducedMotion)
                        settings = next
                        onUpdateSettings(next)
                        onUiClick()
                    }
                    resetBestRowRect.contains(wx, wy) -> {
                        onUiClick()
                        activeSheet = ActiveSheet.CONFIRM_RESET_BEST
                    }
                    aboutRowRect.contains(wx, wy) -> {
                        onUiClick()
                        activeSheet = ActiveSheet.ABOUT
                    }
                    closeSheetBtnRect.contains(wx, wy) || !modalCard.contains(wx, wy) -> {
                        onUiClick()
                        activeSheet = ActiveSheet.NONE
                    }
                }
                return true
            }
            ActiveSheet.ABOUT -> {
                when {
                    privacyBtnRect.contains(wx, wy) -> {
                        onUiClick()
                        onOpenPrivacyPolicy()
                    }
                    rateBtnRect.contains(wx, wy) -> {
                        onUiClick()
                        onRateApp()
                    }
                    closeSheetBtnRect.contains(wx, wy) || !modalCard.contains(wx, wy) -> {
                        onUiClick()
                        activeSheet = ActiveSheet.SETTINGS
                    }
                }
                return true
            }
            ActiveSheet.CONFIRM_RESET_BEST -> {
                when {
                    secondaryBtn.contains(wx, wy) -> {
                        onUiClick()
                        onResetHighScore()
                        activeSheet = ActiveSheet.SETTINGS
                    }
                    primaryBtn.contains(wx, wy) || !modalCard.contains(wx, wy) -> {
                        onUiClick()
                        activeSheet = ActiveSheet.SETTINGS
                    }
                }
                return true
            }
            ActiveSheet.NONE -> Unit
        }

        if ((phase == GamePhase.PLAYING || phase == GamePhase.BONUS_ROUND) && pauseBtnRect.contains(wx, wy)) {
            onUiClick()
            onPauseGame()
            return true
        }

        when (phase) {
            GamePhase.READY -> {
                when {
                    primaryBtn.contains(wx, wy) -> {
                        onUiClick()
                        onStartGame()
                    }
                    secondaryBtn.contains(wx, wy) -> {
                        onUiClick()
                        activeSheet = ActiveSheet.SETTINGS
                    }
                }
                return true
            }
            GamePhase.PAUSED -> {
                when {
                    primaryBtn.contains(wx, wy) -> {
                        onUiClick()
                        onResumeGame()
                    }
                    secondaryBtn.contains(wx, wy) -> {
                        onUiClick()
                        activeSheet = ActiveSheet.SETTINGS
                    }
                    tertiaryBtn.contains(wx, wy) -> {
                        onUiClick()
                        onRestartGame()
                    }
                }
                return true
            }
            GamePhase.GAME_OVER -> {
                when {
                    primaryBtn.contains(wx, wy) -> {
                        onUiClick()
                        onStartGame()
                    }
                    secondaryBtn.contains(wx, wy) -> {
                        onUiClick()
                        onReturnToTitle()
                    }
                }
                return true
            }
            GamePhase.LIFE_LOST, GamePhase.STAGE_CLEAR -> return true
            GamePhase.PLAYING, GamePhase.BONUS_ROUND -> return false
        }
    }

    private fun renderReadyModal(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        snap: TapperHudSnapshot,
    ) {
        val cx = PerspectiveMapper.WORLD_W * 0.5f
        val cy = (PerspectiveMapper.WORLD_H - PerspectiveMapper.HUD_HEIGHT) * 0.5f + 8f
        modalCard.set(cx - 210f, cy - 154f, 420f, 308f)
        primaryBtn.set(cx - 170f, modalCard.y + 78f, 340f, 52f)
        secondaryBtn.set(cx - 170f, modalCard.y + 18f, 340f, 48f)

        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, fullW, fullH, modalCard, GameUiPalette.ACCENT_WARN)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, primaryBtn, GameUiPalette.ACCENT_WARN, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, secondaryBtn, GameUiPalette.SURFACE_ELEVATED, 12f)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "ROOT BEER RUSH", cx, modalCard.y + 266f, 0.88f, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "POUR FAST. CATCH EMPTIES. WATCH THE SHOW!", cx, modalCard.y + 224f, 0.36f, GameUiPalette.TEXT_SECONDARY)
        val hint = if (settings.controlMode == ControlMode.DIRECT_TOUCH) {
            "TAP RIGHT KEGS TO POUR  |  TAP LANES TO DASH"
        } else {
            "CLASSIC PAD: MOVE WITH D-PAD  |  HOLD POUR TO SLIDE"
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, hint, cx, modalCard.y + 188f, 0.34f, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "HIGH SCORE: ${snap.highScore}", cx, modalCard.y + 154f, 0.44f, GameUiPalette.TEXT_PRIMARY)

        GameUiPrimitives.drawCenteredText(batch, font, layout, "START SHIFT", cx, primaryBtn.y + 26f, 0.56f, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SETTINGS & ABOUT", cx, secondaryBtn.y + 24f, 0.46f, GameUiPalette.TEXT_PRIMARY)
        batch.end()
    }

    private fun renderPausedModal(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        snap: TapperHudSnapshot,
    ) {
        val cx = PerspectiveMapper.WORLD_W * 0.5f
        val cy = (PerspectiveMapper.WORLD_H - PerspectiveMapper.HUD_HEIGHT) * 0.5f
        modalCard.set(cx - 200f, cy - 148f, 400f, 296f)
        primaryBtn.set(cx - 164f, modalCard.y + 138f, 328f, 52f)
        secondaryBtn.set(cx - 164f, modalCard.y + 78f, 328f, 48f)
        tertiaryBtn.set(cx - 164f, modalCard.y + 18f, 328f, 48f)

        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, fullW, fullH, modalCard, GameUiPalette.ACCENT_PRIMARY)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, primaryBtn, GameUiPalette.ACCENT_PRIMARY, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, secondaryBtn, GameUiPalette.SURFACE_ELEVATED, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, tertiaryBtn, GameUiPalette.SURFACE_ELEVATED, 12f)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SHIFT PAUSED", cx, modalCard.y + 258f, 0.78f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SCORE ${snap.score}   |   STAGE ${snap.stageNumber}", cx, modalCard.y + 216f, 0.42f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESUME", cx, primaryBtn.y + 26f, 0.54f, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SETTINGS", cx, secondaryBtn.y + 24f, 0.46f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESTART", cx, tertiaryBtn.y + 24f, 0.46f, GameUiPalette.ACCENT_WARN)
        batch.end()
    }

    private fun renderStageClearBanner(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        snap: TapperHudSnapshot,
    ) {
        val cx = PerspectiveMapper.WORLD_W * 0.5f
        val cy = (PerspectiveMapper.WORLD_H - PerspectiveMapper.HUD_HEIGHT) * 0.5f
        modalCard.set(cx - 210f, cy - 82f, 420f, 164f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, fullW, fullH, modalCard, GameUiPalette.ACCENT_SUCCESS)

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "STAGE ${snap.stageNumber} CLEAR!", cx, modalCard.y + 114f, 0.80f, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SHIFT BONUS +${snap.lastStageBonus}", cx, modalCard.y + 56f, 0.54f, GameUiPalette.TEXT_PRIMARY)
        batch.end()
    }

    private fun renderGameOverModal(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        snap: TapperHudSnapshot,
    ) {
        val cx = PerspectiveMapper.WORLD_W * 0.5f
        val cy = (PerspectiveMapper.WORLD_H - PerspectiveMapper.HUD_HEIGHT) * 0.5f
        modalCard.set(cx - 210f, cy - 150f, 420f, 300f)
        primaryBtn.set(cx - 168f, modalCard.y + 80f, 336f, 52f)
        secondaryBtn.set(cx - 168f, modalCard.y + 20f, 336f, 48f)

        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, fullW, fullH, modalCard, GameUiPalette.ACCENT_DANGER)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, primaryBtn, GameUiPalette.ACCENT_WARN, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, secondaryBtn, GameUiPalette.SURFACE_ELEVATED, 12f)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CLOSING TIME!", cx, modalCard.y + 260f, 0.84f, GameUiPalette.ACCENT_DANGER)
        if (snap.isNewBest) {
            GameUiPrimitives.drawCenteredText(batch, font, layout, "NEW HIGH SCORE!", cx, modalCard.y + 220f, 0.48f, GameUiPalette.ACCENT_SUCCESS)
        } else {
            GameUiPrimitives.drawCenteredText(batch, font, layout, "REACHED STAGE ${snap.stageNumber} (${snap.venue.displayName})", cx, modalCard.y + 220f, 0.36f, GameUiPalette.TEXT_SECONDARY)
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, "FINAL SCORE: ${snap.score}", cx, modalCard.y + 180f, 0.54f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "BEST: ${snap.highScore}", cx, modalCard.y + 150f, 0.42f, GameUiPalette.TEXT_SECONDARY)

        GameUiPrimitives.drawCenteredText(batch, font, layout, "PLAY AGAIN", cx, primaryBtn.y + 26f, 0.54f, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "MAIN MENU", cx, secondaryBtn.y + 24f, 0.46f, GameUiPalette.TEXT_PRIMARY)
        batch.end()
    }

    private fun renderSettingsModal(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
    ) {
        val cx = PerspectiveMapper.WORLD_W * 0.5f
        val cy = (PerspectiveMapper.WORLD_H - PerspectiveMapper.HUD_HEIGHT) * 0.5f - 4f
        modalCard.set(cx - 260f, cy - 223f, 520f, 446f)

        val rowW = 472f
        val rowX = cx - rowW * 0.5f
        soundRowRect.set(rowX, modalCard.y + 346f, rowW, 42f)
        musicRowRect.set(rowX, modalCard.y + 298f, rowW, 42f)
        hapticsRowRect.set(rowX, modalCard.y + 250f, rowW, 42f)
        controlsRowRect.set(rowX, modalCard.y + 202f, rowW, 42f)
        reducedMotionRowRect.set(rowX, modalCard.y + 154f, rowW, 42f)
        resetBestRowRect.set(rowX, modalCard.y + 100f, 230f, 44f)
        aboutRowRect.set(rowX + 242f, modalCard.y + 100f, 230f, 44f)
        closeSheetBtnRect.set(cx - 120f, modalCard.y + 20f, 240f, 48f)

        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, fullW, fullH, modalCard, GameUiPalette.ACCENT_PRIMARY)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, soundRowRect, GameUiPalette.SURFACE_ELEVATED, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, musicRowRect, GameUiPalette.SURFACE_ELEVATED, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, hapticsRowRect, GameUiPalette.SURFACE_ELEVATED, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, controlsRowRect, GameUiPalette.SURFACE_ELEVATED, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, reducedMotionRowRect, GameUiPalette.SURFACE_ELEVATED, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, resetBestRowRect, GameUiPalette.SURFACE_ELEVATED, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, aboutRowRect, GameUiPalette.SURFACE_ELEVATED, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, closeSheetBtnRect, GameUiPalette.ACCENT_PRIMARY, 12f)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SETTINGS", cx, modalCard.y + 414f, 0.72f, GameUiPalette.TEXT_PRIMARY)

        drawToggleRowText(batch, font, layout, soundRowRect, "SOUND EFFECTS", if (settings.soundEnabled) "ON" else "OFF", settings.soundEnabled)
        drawToggleRowText(batch, font, layout, musicRowRect, "ARCADE MUSIC", if (settings.musicEnabled) "ON" else "OFF", settings.musicEnabled)
        drawToggleRowText(batch, font, layout, hapticsRowRect, "HAPTIC FEEDBACK", if (settings.hapticsEnabled) "ON" else "OFF", settings.hapticsEnabled)
        drawToggleRowText(batch, font, layout, controlsRowRect, "TOUCH CONTROLS", settings.controlMode.label, true)
        drawToggleRowText(batch, font, layout, reducedMotionRowRect, "REDUCED MOTION", if (settings.reducedMotion) "ON" else "OFF", settings.reducedMotion)

        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESET HIGH SCORE", resetBestRowRect.x + resetBestRowRect.w * 0.5f, resetBestRowRect.y + 22f, 0.38f, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "ABOUT GAME", aboutRowRect.x + aboutRowRect.w * 0.5f, aboutRowRect.y + 22f, 0.40f, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "DONE", cx, closeSheetBtnRect.y + 24f, 0.50f, GameUiPalette.BG_CANVAS)
        batch.end()
    }

    private fun drawToggleRowText(
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        rect: HitRect,
        label: String,
        value: String,
        active: Boolean,
    ) {
        val cy = rect.y + rect.h * 0.5f
        GameUiPrimitives.drawLeftText(batch, font, layout, label, rect.x + 16f, cy, 0.44f, GameUiPalette.TEXT_PRIMARY)
        val valColor = if (active) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY
        GameUiPrimitives.drawRightText(batch, font, layout, value, rect.x + rect.w - 16f, cy, 0.44f, valColor)
    }

    private fun renderAboutModal(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
    ) {
        val cx = PerspectiveMapper.WORLD_W * 0.5f
        val cy = (PerspectiveMapper.WORLD_H - PerspectiveMapper.HUD_HEIGHT) * 0.5f - 4f
        modalCard.set(cx - 240f, cy - 190f, 480f, 380f)
        privacyBtnRect.set(cx - 200f, modalCard.y + 84f, 192f, 48f)
        rateBtnRect.set(cx + 8f, modalCard.y + 84f, 192f, 48f)
        closeSheetBtnRect.set(cx - 120f, modalCard.y + 22f, 240f, 48f)

        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, fullW, fullH, modalCard, GameUiPalette.ACCENT_WARN)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 186f, modalCard.y + 172f, 372f, 28f, 14f, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, privacyBtnRect, GameUiPalette.SURFACE_ELEVATED, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, rateBtnRect, GameUiPalette.SURFACE_ELEVATED, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, closeSheetBtnRect, GameUiPalette.ACCENT_PRIMARY, 12f)
        shapes.end()

        batch.begin()
        if (logoTexture != null) {
            val logoH = 72f
            val logoW = logoH * (logoTexture.width.toFloat() / logoTexture.height.coerceAtLeast(1).toFloat())
            batch.draw(logoTexture, cx - logoW * 0.5f, modalCard.y + 286f, logoW, logoH)
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, "ROOT BEER RUSH", cx, modalCard.y + 260f, 0.68f, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(
            batch, font, layout,
            "v${buildInfo.versionName} (${buildInfo.versionCode})  -  HAPPY PUPPY APPS",
            cx, modalCard.y + 222f, 0.38f, GameUiPalette.TEXT_SECONDARY,
        )
        val trustText = "OFFLINE - AD-FREE - NO DATA COLLECTED"
        val baseTrustScale = 0.40f
        font.data.setScale(baseTrustScale)
        layout.setText(font, trustText)
        val trustScale = if (layout.width > 348f && layout.width > 0f) baseTrustScale * (348f / layout.width) else baseTrustScale
        GameUiPrimitives.drawCenteredText(batch, font, layout, trustText, cx, modalCard.y + 186f, trustScale, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RETRO 80S SODA COUNTER ARCADE ACTION", cx, modalCard.y + 154f, 0.36f, GameUiPalette.TEXT_PRIMARY)

        GameUiPrimitives.drawCenteredText(batch, font, layout, "PRIVACY POLICY", privacyBtnRect.x + 96f, privacyBtnRect.y + 24f, 0.38f, GameUiPalette.TEXT_PRIMARY)
        val rateLabel = if (buildInfo.storeLabel.equals("Google Play", ignoreCase = true)) {
            "RATE ON PLAY"
        } else {
            "RATE ON ${buildInfo.storeLabel.uppercase()}"
        }
        val baseScale = 0.38f
        font.data.setScale(baseScale)
        layout.setText(font, rateLabel)
        val maxRateW = rateBtnRect.w - 16f
        val rateScale = if (layout.width > maxRateW && layout.width > 0f) {
            baseScale * (maxRateW / layout.width)
        } else {
            baseScale
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, rateLabel, rateBtnRect.x + 96f, rateBtnRect.y + 24f, rateScale, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "BACK", cx, closeSheetBtnRect.y + 24f, 0.48f, GameUiPalette.BG_CANVAS)
        batch.end()
    }

    private fun renderConfirmResetModal(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
    ) {
        val cx = PerspectiveMapper.WORLD_W * 0.5f
        val cy = (PerspectiveMapper.WORLD_H - PerspectiveMapper.HUD_HEIGHT) * 0.5f
        modalCard.set(cx - 210f, cy - 110f, 420f, 220f)
        primaryBtn.set(cx - 172f, modalCard.y + 24f, 164f, 48f) // Safe default: CANCEL
        secondaryBtn.set(cx + 8f, modalCard.y + 24f, 164f, 48f) // Destructive: RESET

        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, fullW, fullH, modalCard, GameUiPalette.ACCENT_DANGER)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, primaryBtn, GameUiPalette.ACCENT_PRIMARY, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, secondaryBtn, GameUiPalette.ACCENT_DANGER, 10f)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESET HIGH SCORE?", cx, modalCard.y + 174f, 0.62f, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "THIS CLEARS YOUR SAVED BEST SCORE.", cx, modalCard.y + 124f, 0.38f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CANCEL", primaryBtn.x + 82f, primaryBtn.y + 24f, 0.44f, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESET", secondaryBtn.x + 82f, secondaryBtn.y + 24f, 0.44f, GameUiPalette.BG_CANVAS)
        batch.end()
    }

    fun renderStartupSplash(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        backdropAlpha: Float,
        contentAlpha: Float,
        contentScale: Float,
        progress: Float,
    ) {
        val bgAlpha = backdropAlpha.coerceIn(0f, 1f)
        val fgAlpha = contentAlpha.coerceIn(0f, 1f)
        if (bgAlpha <= 0.001f && fgAlpha <= 0.001f) return

        val cx = PerspectiveMapper.WORLD_W * 0.5f
        val scale = contentScale.coerceIn(0.85f, 1.05f)

        val mascotY = 398f
        val studioTitleY = 302f
        val presentsY = 272f
        val dividerY = 248f
        val gameTitleY = 206f
        val taglineY = 166f
        val barW = 240f
        val barH = 5f
        val barY = 104f
        val skipHintY = 68f

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        if (bgAlpha > 0.001f) {
            splashBgColor.set(GameUiPalette.BG_CANVAS).apply { a = bgAlpha }
            shapes.color = splashBgColor
            shapes.rect(leftX, bottomY, fullW, fullH)
        }

        if (fgAlpha > 0.001f) {
            // Warm amber ambient halos behind the Happy Puppy mascot
            splashAccentColor.set(GameUiPalette.ACCENT_WARN).apply { a = 0.07f * fgAlpha }
            shapes.color = splashAccentColor
            shapes.circle(cx, mascotY, 96f * scale, 36)
            splashAccentColor.a = 0.13f * fgAlpha
            shapes.color = splashAccentColor
            shapes.circle(cx, mascotY, 66f * scale, 32)

            // Warm amber divider pill between studio credit and game title
            splashAccentColor.set(GameUiPalette.ACCENT_WARN).apply { a = 0.78f * fgAlpha }
            GameUiPrimitives.drawRoundedRectFilled(
                shapes = shapes,
                x = cx - 32f,
                y = dividerY - 1.5f,
                w = 64f,
                h = 3f,
                radius = 1.5f,
                color = splashAccentColor,
            )

            // Bottom progress track + fill
            splashSurfaceColor.set(GameUiPalette.SURFACE_ELEVATED).apply { a = fgAlpha }
            GameUiPrimitives.drawRoundedRectFilled(
                shapes = shapes,
                x = cx - barW * 0.5f,
                y = barY,
                w = barW,
                h = barH,
                radius = barH * 0.5f,
                color = splashSurfaceColor,
            )
            val clampedProgress = progress.coerceIn(0f, 1f)
            val fillW = (barW * clampedProgress).coerceAtLeast(if (clampedProgress > 0f) barH else 0f)
            if (fillW > 0f) {
                splashAccentColor.set(GameUiPalette.ACCENT_WARN).apply { a = fgAlpha }
                GameUiPrimitives.drawRoundedRectFilled(
                    shapes = shapes,
                    x = cx - barW * 0.5f,
                    y = barY,
                    w = fillW,
                    h = barH,
                    radius = barH * 0.5f,
                    color = splashAccentColor,
                )
            }
        }
        shapes.end()

        if (fgAlpha <= 0.001f) return

        splashTextPrimary.set(GameUiPalette.TEXT_PRIMARY).apply { a = fgAlpha }
        splashTextSecondary.set(GameUiPalette.TEXT_SECONDARY).apply { a = fgAlpha }
        splashAccentColor.set(GameUiPalette.ACCENT_WARN).apply { a = fgAlpha }

        batch.begin()
        val tex = logoTexture
        if (tex != null) {
            val aspect = tex.width.toFloat() / tex.height.coerceAtLeast(1).toFloat()
            val drawW = 192f * scale
            val drawH = drawW / aspect
            batch.setColor(1f, 1f, 1f, fgAlpha)
            batch.draw(tex, cx - drawW * 0.5f, mascotY - drawH * 0.5f, drawW, drawH)
            batch.setColor(1f, 1f, 1f, 1f)
        }

        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "HAPPY PUPPY APPS", cx, studioTitleY, 0.56f, splashTextPrimary,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "PRESENTS", cx, presentsY, 0.36f, splashTextSecondary,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "ROOT BEER RUSH", cx, gameTitleY, 0.92f, splashAccentColor,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "POUR FAST. CATCH EMPTIES. WATCH THE SHOW.", cx, taglineY, 0.38f, splashTextSecondary,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "TAP TO SKIP", cx, skipHintY, 0.34f, splashTextSecondary,
        )
        batch.end()

        font.data.setScale(1f)
        font.color = Color.WHITE
    }

    fun dispose() {
        logoTexture?.dispose()
    }
}

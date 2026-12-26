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
    var systemReducedMotion: Boolean = buildInfo.systemReducedMotion

    private var cachedScore: Int = -1
    private var cachedScoreText: String = "SCORE 0"
    private var cachedBest: Int = -1
    private var cachedBestText: String = "BEST 0"
    private var cachedStage: Int = -1
    private var cachedStageText: String = "STAGE 1"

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

    // Dynamic safe-inset-dependent HUD pause button hit rectangle (>= 64x64u) and visual rect
    private val pauseBtnRect = HitRect()
    private val pauseBtnVisualRect = HitRect()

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
        val livesStartX = HudBarLayout.LIVES_START_X
        val lifeCenterY = hudY + 26f
        for (i in 0 until TapperSimulation.MAX_LIVES) {
            val mx = livesStartX + i * HudBarLayout.LIFE_STEP_X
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

        // Pause button (Tier 1 icon-only: >= 64x64u hit target, 64x48u visual pill centered in HUD)
        pauseBtnRect.set(
            safeRight - HudBarLayout.PAUSE_BTN_W,
            hudY + UiTypography.HUD_HEIGHT - HudBarLayout.PAUSE_BTN_H,
            HudBarLayout.PAUSE_BTN_W,
            HudBarLayout.PAUSE_BTN_H,
        )
        pauseBtnVisualRect.set(
            safeRight - HudBarLayout.PAUSE_BTN_W,
            hudY + (UiTypography.HUD_HEIGHT - HudBarLayout.PAUSE_VISUAL_H) * 0.5f,
            HudBarLayout.PAUSE_BTN_W,
            HudBarLayout.PAUSE_VISUAL_H,
        )
        if (snap.phase == GamePhase.PLAYING || snap.phase == GamePhase.BONUS_ROUND) {
            GameUiPrimitives.drawButtonFilled(shapes, pauseBtnVisualRect, GameUiPalette.SURFACE_ELEVATED, 10f)
            TapperUiIcons.drawPauseIcon(
                shapes,
                pauseBtnVisualRect.x + pauseBtnVisualRect.w * 0.5f,
                pauseBtnVisualRect.y + pauseBtnVisualRect.h * 0.5f,
                GameUiPalette.TEXT_PRIMARY,
                scale = 1.0f,
            )
        }
        shapes.end()

        if (snap.score != cachedScore) {
            cachedScore = snap.score
            cachedScoreText = "SCORE ${snap.score}"
        }
        if (snap.highScore != cachedBest) {
            cachedBest = snap.highScore
            cachedBestText = "BEST ${snap.highScore}"
        }
        if (snap.stageNumber != cachedStage) {
            cachedStage = snap.stageNumber
            cachedStageText = "STAGE ${snap.stageNumber}"
        }

        batch.begin()
        GameUiPrimitives.drawLeftText(
            batch, font, layout,
            cachedScoreText,
            safeLeft, hudY + 28f, UiTypography.HUD_SCORE, GameUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawLeftText(
            batch, font, layout,
            cachedBestText,
            safeLeft + HudBarLayout.BEST_OFFSET_X, hudY + 28f, UiTypography.HUD_META, GameUiPalette.TEXT_SECONDARY,
        )
        GameUiPrimitives.drawLeftText(
            batch, font, layout,
            cachedStageText,
            HudBarLayout.STAGE_X, hudY + 28f, UiTypography.HUD_META, GameUiPalette.ACCENT_PRIMARY,
        )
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
                val l = SettingsModalLayout
                when {
                    l.soundRow.contains(wx, wy) -> {
                        val next = settings.copy(soundEnabled = !settings.soundEnabled)
                        settings = next
                        onUpdateSettings(next)
                        onUiClick()
                    }
                    l.musicRow.contains(wx, wy) -> {
                        val next = settings.copy(musicEnabled = !settings.musicEnabled)
                        settings = next
                        onUpdateSettings(next)
                        onUiClick()
                    }
                    l.hapticsRow.contains(wx, wy) -> {
                        val next = settings.copy(hapticsEnabled = !settings.hapticsEnabled)
                        settings = next
                        onUpdateSettings(next)
                        onUiClick()
                    }
                    l.controlsRow.contains(wx, wy) -> {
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
                    l.reducedMotionRow.contains(wx, wy) -> {
                        if (ReducedMotionUiState.canToggle(systemReducedMotion)) {
                            val next = settings.copy(reducedMotion = !settings.reducedMotion)
                            settings = next
                            onUpdateSettings(next)
                            onUiClick()
                        }
                    }
                    l.resetBestBtn.contains(wx, wy) -> {
                        onUiClick()
                        activeSheet = ActiveSheet.CONFIRM_RESET_BEST
                    }
                    l.aboutBtn.contains(wx, wy) -> {
                        onUiClick()
                        activeSheet = ActiveSheet.ABOUT
                    }
                    l.doneBtn.contains(wx, wy) || l.closeBtn.contains(wx, wy) || !l.card.contains(wx, wy) -> {
                        onUiClick()
                        activeSheet = ActiveSheet.NONE
                    }
                }
                return true
            }
            ActiveSheet.ABOUT -> {
                val l = AboutModalLayout
                when {
                    l.privacyBtn.contains(wx, wy) -> {
                        onUiClick()
                        onOpenPrivacyPolicy()
                    }
                    l.rateBtn.contains(wx, wy) -> {
                        onUiClick()
                        onRateApp()
                    }
                    l.backBtn.contains(wx, wy) || l.closeBtn.contains(wx, wy) || !l.card.contains(wx, wy) -> {
                        onUiClick()
                        activeSheet = ActiveSheet.SETTINGS
                    }
                }
                return true
            }
            ActiveSheet.CONFIRM_RESET_BEST -> {
                val l = ConfirmResetModalLayout
                when {
                    l.resetBtn.contains(wx, wy) -> {
                        onUiClick()
                        onResetHighScore()
                        activeSheet = ActiveSheet.SETTINGS
                    }
                    l.cancelBtn.contains(wx, wy) || !l.card.contains(wx, wy) -> {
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
                val l = ReadyModalLayout
                when {
                    l.primaryBtn.contains(wx, wy) -> {
                        onUiClick()
                        onStartGame()
                    }
                    l.secondaryBtn.contains(wx, wy) -> {
                        onUiClick()
                        activeSheet = ActiveSheet.SETTINGS
                    }
                }
                return true
            }
            GamePhase.PAUSED -> {
                val l = PausedModalLayout
                when {
                    l.primaryBtn.contains(wx, wy) -> {
                        onUiClick()
                        onResumeGame()
                    }
                    l.secondaryBtn.contains(wx, wy) -> {
                        onUiClick()
                        activeSheet = ActiveSheet.SETTINGS
                    }
                    l.tertiaryBtn.contains(wx, wy) -> {
                        onUiClick()
                        onRestartGame()
                    }
                }
                return true
            }
            GamePhase.GAME_OVER -> {
                val l = GameOverModalLayout
                when {
                    l.primaryBtn.contains(wx, wy) -> {
                        onUiClick()
                        onStartGame()
                    }
                    l.secondaryBtn.contains(wx, wy) -> {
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

    private fun measureButtonWithIconStartX(
        rect: UiRect,
        font: BitmapFont,
        layout: GlyphLayout,
        label: String,
        scale: Float,
    ): Float {
        font.data.setScale(scale)
        layout.setText(font, label)
        val totalW = UiTypography.BUTTON_ICON_W + UiTypography.BUTTON_ICON_GAP + layout.width
        return rect.centerX - totalW * 0.5f
    }

    private fun renderReadyModal(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        snap: TapperHudSnapshot,
    ) {
        val l = ReadyModalLayout
        val cx = l.card.centerX
        val settingsLabel = "SETTINGS & ABOUT"
        val settingsStartX = measureButtonWithIconStartX(l.secondaryBtn, font, layout, settingsLabel, UiTypography.SECONDARY_CTA)

        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, fullW, fullH, l.card, GameUiPalette.ACCENT_WARN)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, l.primaryBtn, GameUiPalette.ACCENT_WARN, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, l.secondaryBtn, GameUiPalette.SURFACE_ELEVATED, 12f)
        TapperUiIcons.drawSettingsGearIcon(
            shapes,
            settingsStartX + UiTypography.BUTTON_ICON_W * 0.5f,
            l.secondaryBtn.centerY,
            GameUiPalette.TEXT_PRIMARY,
            GameUiPalette.SURFACE_ELEVATED,
            scale = 0.92f,
        )
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "ROOT BEER RUSH", cx, l.titleY, UiTypography.READY_TITLE, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "POUR FAST. CATCH EMPTIES. WATCH THE SHOW!", cx, l.taglineY, UiTypography.MODAL_TAGLINE, GameUiPalette.TEXT_SECONDARY)
        val hint = if (settings.controlMode == ControlMode.DIRECT_TOUCH) {
            "TAP RIGHT KEGS TO POUR  |  TAP LANES TO DASH"
        } else {
            "CLASSIC PAD: MOVE WITH D-PAD  |  HOLD POUR TO SLIDE"
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, hint, cx, l.hintY, UiTypography.READY_HINT, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "HIGH SCORE: ${snap.highScore}", cx, l.highScoreY, UiTypography.HIGH_SCORE_META, GameUiPalette.TEXT_PRIMARY)

        GameUiPrimitives.drawCenteredText(batch, font, layout, "START SHIFT", l.primaryBtn.centerX, l.primaryBtn.centerY, UiTypography.PRIMARY_CTA, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawLeftText(
            batch, font, layout, settingsLabel,
            settingsStartX + UiTypography.BUTTON_ICON_W + UiTypography.BUTTON_ICON_GAP,
            l.secondaryBtn.centerY, UiTypography.SECONDARY_CTA, GameUiPalette.TEXT_PRIMARY,
        )
        batch.end()
    }

    private fun renderPausedModal(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        snap: TapperHudSnapshot,
    ) {
        val l = PausedModalLayout
        val cx = l.card.centerX
        val settingsStartX = measureButtonWithIconStartX(l.secondaryBtn, font, layout, "SETTINGS", UiTypography.SECONDARY_CTA)
        val restartStartX = measureButtonWithIconStartX(l.tertiaryBtn, font, layout, "RESTART", UiTypography.SECONDARY_CTA)

        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, fullW, fullH, l.card, GameUiPalette.ACCENT_PRIMARY)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, l.primaryBtn, GameUiPalette.ACCENT_PRIMARY, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, l.secondaryBtn, GameUiPalette.SURFACE_ELEVATED, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, l.tertiaryBtn, GameUiPalette.SURFACE_ELEVATED, 12f)
        TapperUiIcons.drawSettingsGearIcon(
            shapes,
            settingsStartX + UiTypography.BUTTON_ICON_W * 0.5f,
            l.secondaryBtn.centerY,
            GameUiPalette.TEXT_PRIMARY,
            GameUiPalette.SURFACE_ELEVATED,
            scale = 0.92f,
        )
        TapperUiIcons.drawRestartIcon(
            shapes,
            restartStartX + UiTypography.BUTTON_ICON_W * 0.5f,
            l.tertiaryBtn.centerY,
            GameUiPalette.ACCENT_WARN,
            scale = 0.96f,
        )
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SHIFT PAUSED", cx, l.titleY, UiTypography.PAUSED_TITLE, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SCORE ${snap.score}   |   STAGE ${snap.stageNumber}", cx, l.subtitleY, UiTypography.MODAL_BODY, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESUME", l.primaryBtn.centerX, l.primaryBtn.centerY, UiTypography.PRIMARY_CTA, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawLeftText(
            batch, font, layout, "SETTINGS",
            settingsStartX + UiTypography.BUTTON_ICON_W + UiTypography.BUTTON_ICON_GAP,
            l.secondaryBtn.centerY, UiTypography.SECONDARY_CTA, GameUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawLeftText(
            batch, font, layout, "RESTART",
            restartStartX + UiTypography.BUTTON_ICON_W + UiTypography.BUTTON_ICON_GAP,
            l.tertiaryBtn.centerY, UiTypography.SECONDARY_CTA, GameUiPalette.ACCENT_WARN,
        )
        batch.end()
    }

    private fun renderStageClearBanner(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        snap: TapperHudSnapshot,
    ) {
        val l = StageClearLayout
        val cx = l.card.centerX
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, fullW, fullH, l.card, GameUiPalette.ACCENT_SUCCESS)

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "STAGE ${snap.stageNumber} CLEAR!", cx, l.titleY, UiTypography.STAGE_CLEAR_TITLE, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SHIFT BONUS +${snap.lastStageBonus}", cx, l.bonusY, UiTypography.SCORE_HIGHLIGHT, GameUiPalette.TEXT_PRIMARY)
        batch.end()
    }

    private fun renderGameOverModal(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        snap: TapperHudSnapshot,
    ) {
        val l = GameOverModalLayout
        val cx = l.card.centerX
        val menuStartX = measureButtonWithIconStartX(l.secondaryBtn, font, layout, "MAIN MENU", UiTypography.SECONDARY_CTA)

        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, fullW, fullH, l.card, GameUiPalette.ACCENT_DANGER)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, l.primaryBtn, GameUiPalette.ACCENT_WARN, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, l.secondaryBtn, GameUiPalette.SURFACE_ELEVATED, 12f)
        TapperUiIcons.drawHomeIcon(
            shapes,
            menuStartX + UiTypography.BUTTON_ICON_W * 0.5f,
            l.secondaryBtn.centerY,
            GameUiPalette.TEXT_PRIMARY,
            GameUiPalette.SURFACE_ELEVATED,
            scale = 0.92f,
        )
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CLOSING TIME!", cx, l.titleY, UiTypography.GAME_OVER_TITLE, GameUiPalette.ACCENT_DANGER)
        if (snap.isNewBest) {
            GameUiPrimitives.drawCenteredText(batch, font, layout, "NEW HIGH SCORE!", cx, l.statusY, UiTypography.NEW_BEST, GameUiPalette.ACCENT_SUCCESS)
        } else {
            GameUiPrimitives.drawCenteredText(batch, font, layout, "REACHED STAGE ${snap.stageNumber} (${snap.venue.displayName})", cx, l.statusY, UiTypography.GAME_OVER_REACHED, GameUiPalette.TEXT_SECONDARY)
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, "FINAL SCORE: ${snap.score}", cx, l.finalScoreY, UiTypography.SCORE_HIGHLIGHT, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "BEST: ${snap.highScore}", cx, l.bestScoreY, UiTypography.MODAL_BODY, GameUiPalette.TEXT_SECONDARY)

        GameUiPrimitives.drawCenteredText(batch, font, layout, "PLAY AGAIN", l.primaryBtn.centerX, l.primaryBtn.centerY, UiTypography.PRIMARY_CTA, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawLeftText(
            batch, font, layout, "MAIN MENU",
            menuStartX + UiTypography.BUTTON_ICON_W + UiTypography.BUTTON_ICON_GAP,
            l.secondaryBtn.centerY, UiTypography.SECONDARY_CTA, GameUiPalette.TEXT_PRIMARY,
        )
        batch.end()
    }

    private fun renderSettingsModal(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
    ) {
        val l = SettingsModalLayout
        val cx = l.card.centerX
        val aboutStartX = measureButtonWithIconStartX(l.aboutBtn, font, layout, "ABOUT GAME", UiTypography.SETTINGS_ACTION)

        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, fullW, fullH, l.card, GameUiPalette.ACCENT_PRIMARY)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, l.closeBtn, GameUiPalette.SURFACE_ELEVATED, 10f)
        TapperUiIcons.drawCloseIcon(shapes, l.closeBtn.centerX, l.closeBtn.centerY, GameUiPalette.TEXT_PRIMARY, scale = 1.0f)

        GameUiPrimitives.drawButtonFilled(shapes, l.soundRow, GameUiPalette.SURFACE_ELEVATED, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, l.musicRow, GameUiPalette.SURFACE_ELEVATED, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, l.hapticsRow, GameUiPalette.SURFACE_ELEVATED, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, l.controlsRow, GameUiPalette.SURFACE_ELEVATED, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, l.reducedMotionRow, GameUiPalette.SURFACE_ELEVATED, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, l.resetBestBtn, GameUiPalette.SURFACE_ELEVATED, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, l.aboutBtn, GameUiPalette.SURFACE_ELEVATED, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, l.doneBtn, GameUiPalette.ACCENT_PRIMARY, 12f)

        val effectiveReducedMotion = ReducedMotionUiState.isEffective(settings.reducedMotion, systemReducedMotion)
        val reducedMotionValue = ReducedMotionUiState.displayValue(settings.reducedMotion, systemReducedMotion)

        TapperUiIcons.drawSpeakerIcon(
            shapes, l.soundRow.x + SettingsModalLayout.ROW_ICON_OFFSET, l.soundRow.centerY,
            if (settings.soundEnabled) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY,
            muted = !settings.soundEnabled,
            scale = 1.05f,
        )
        TapperUiIcons.drawMusicNoteIcon(
            shapes, l.musicRow.x + SettingsModalLayout.ROW_ICON_OFFSET, l.musicRow.centerY,
            if (settings.musicEnabled) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY,
            muted = !settings.musicEnabled,
            scale = 1.05f,
        )
        TapperUiIcons.drawHapticsIcon(
            shapes, l.hapticsRow.x + SettingsModalLayout.ROW_ICON_OFFSET, l.hapticsRow.centerY,
            if (settings.hapticsEnabled) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY,
            GameUiPalette.SURFACE_ELEVATED,
            muted = !settings.hapticsEnabled,
            scale = 1.05f,
        )
        TapperUiIcons.drawGamepadIcon(
            shapes, l.controlsRow.x + SettingsModalLayout.ROW_ICON_OFFSET, l.controlsRow.centerY,
            GameUiPalette.ACCENT_PRIMARY,
            GameUiPalette.SURFACE_ELEVATED,
            scale = 1.05f,
        )
        TapperUiIcons.drawMotionIcon(
            shapes, l.reducedMotionRow.x + SettingsModalLayout.ROW_ICON_OFFSET, l.reducedMotionRow.centerY,
            if (effectiveReducedMotion) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY,
            reduced = effectiveReducedMotion,
            scale = 1.05f,
        )
        TapperUiIcons.drawInfoIcon(
            shapes,
            aboutStartX + UiTypography.BUTTON_ICON_W * 0.5f,
            l.aboutBtn.centerY,
            GameUiPalette.ACCENT_PRIMARY,
            GameUiPalette.SURFACE_ELEVATED,
            scale = 0.94f,
        )
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SETTINGS", cx, l.titleY, UiTypography.SETTINGS_TITLE, GameUiPalette.TEXT_PRIMARY)

        drawToggleRowText(batch, font, layout, l.soundRow, "SOUND EFFECTS", if (settings.soundEnabled) "ON" else "OFF", settings.soundEnabled)
        drawToggleRowText(batch, font, layout, l.musicRow, "ARCADE MUSIC", if (settings.musicEnabled) "ON" else "OFF", settings.musicEnabled)
        drawToggleRowText(batch, font, layout, l.hapticsRow, "HAPTIC FEEDBACK", if (settings.hapticsEnabled) "ON" else "OFF", settings.hapticsEnabled)
        drawToggleRowText(batch, font, layout, l.controlsRow, "TOUCH CONTROLS", settings.controlMode.label, true)
        drawToggleRowText(batch, font, layout, l.reducedMotionRow, "REDUCED MOTION", reducedMotionValue, effectiveReducedMotion)

        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESET HIGH SCORE", l.resetBestBtn.centerX, l.resetBestBtn.centerY, UiTypography.SETTINGS_ACTION, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawLeftText(
            batch, font, layout, "ABOUT GAME",
            aboutStartX + UiTypography.BUTTON_ICON_W + UiTypography.BUTTON_ICON_GAP,
            l.aboutBtn.centerY, UiTypography.SETTINGS_ACTION, GameUiPalette.ACCENT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(batch, font, layout, "DONE", l.doneBtn.centerX, l.doneBtn.centerY, UiTypography.PRIMARY_CTA, GameUiPalette.BG_CANVAS)
        batch.end()
    }

    private fun drawToggleRowText(
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        rect: UiRect,
        label: String,
        value: String,
        active: Boolean,
    ) {
        val cy = rect.centerY
        GameUiPrimitives.drawLeftText(batch, font, layout, label, rect.x + SettingsModalLayout.ROW_TEXT_INSET, cy, UiTypography.SETTINGS_ROW, GameUiPalette.TEXT_PRIMARY)
        val valColor = if (active) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY
        GameUiPrimitives.drawRightText(batch, font, layout, value, rect.right - SettingsModalLayout.ROW_VALUE_INSET, cy, UiTypography.SETTINGS_ROW, valColor)
    }

    private fun renderAboutModal(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
    ) {
        val l = AboutModalLayout
        val cx = l.card.centerX

        val rateLabel = if (buildInfo.storeLabel.equals("Google Play", ignoreCase = true)) {
            "RATE ON PLAY"
        } else {
            "RATE ON ${buildInfo.storeLabel.uppercase()}"
        }
        val baseRateScale = UiTypography.ABOUT_ACTION
        font.data.setScale(baseRateScale)
        layout.setText(font, rateLabel)
        val iconAndGap = UiTypography.BUTTON_ICON_W + UiTypography.BUTTON_ICON_GAP
        val maxRateTextW = l.rateBtn.w - AboutModalLayout.BUTTON_TEXT_INSET * 2f - iconAndGap
        val rateScale = if (layout.width > maxRateTextW && layout.width > 0f) {
            baseRateScale * (maxRateTextW / layout.width)
        } else {
            baseRateScale
        }
        val privacyStartX = measureButtonWithIconStartX(l.privacyBtn, font, layout, "PRIVACY POLICY", UiTypography.ABOUT_ACTION)
        val rateStartX = measureButtonWithIconStartX(l.rateBtn, font, layout, rateLabel, rateScale)
        val backStartX = measureButtonWithIconStartX(l.backBtn, font, layout, "BACK", UiTypography.PRIMARY_CTA)

        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, fullW, fullH, l.card, GameUiPalette.ACCENT_WARN)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, l.closeBtn, GameUiPalette.SURFACE_ELEVATED, 10f)
        TapperUiIcons.drawCloseIcon(shapes, l.closeBtn.centerX, l.closeBtn.centerY, GameUiPalette.TEXT_PRIMARY, scale = 1.0f)

        GameUiPrimitives.drawRoundedRectFilled(shapes, l.trustPill.x, l.trustPill.y, l.trustPill.w, l.trustPill.h, 17f, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, l.privacyBtn, GameUiPalette.SURFACE_ELEVATED, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, l.rateBtn, GameUiPalette.SURFACE_ELEVATED, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, l.backBtn, GameUiPalette.ACCENT_PRIMARY, 12f)

        TapperUiIcons.drawShieldIcon(
            shapes,
            privacyStartX + UiTypography.BUTTON_ICON_W * 0.5f,
            l.privacyBtn.centerY,
            GameUiPalette.TEXT_PRIMARY,
            GameUiPalette.SURFACE_ELEVATED,
            scale = 0.94f,
        )
        TapperUiIcons.drawStarIcon(
            shapes,
            rateStartX + UiTypography.BUTTON_ICON_W * 0.5f,
            l.rateBtn.centerY,
            GameUiPalette.ACCENT_WARN,
            scale = 0.94f,
        )
        TapperUiIcons.drawBackArrowIcon(
            shapes,
            backStartX + UiTypography.BUTTON_ICON_W * 0.5f,
            l.backBtn.centerY,
            GameUiPalette.BG_CANVAS,
            scale = 0.96f,
        )
        shapes.end()

        batch.begin()
        if (logoTexture != null) {
            val logoH = AboutModalLayout.LOGO_H
            val logoW = logoH * (logoTexture.width.toFloat() / logoTexture.height.coerceAtLeast(1).toFloat())
            batch.draw(logoTexture, cx - logoW * 0.5f, l.logoBottomY, logoW, logoH)
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, "ROOT BEER RUSH", cx, l.titleY, UiTypography.ABOUT_TITLE, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(
            batch, font, layout,
            "v${buildInfo.versionName} (${buildInfo.versionCode})  -  HAPPY PUPPY APPS",
            cx, l.versionY, UiTypography.ABOUT_VERSION, GameUiPalette.TEXT_SECONDARY,
        )
        val trustText = "OFFLINE - AD-FREE - NO DATA COLLECTED"
        val baseTrustScale = UiTypography.ABOUT_TRUST
        font.data.setScale(baseTrustScale)
        layout.setText(font, trustText)
        val maxTrustW = l.trustPill.w - AboutModalLayout.TRUST_TEXT_INSET * 2f
        val trustScale = if (layout.width > maxTrustW && layout.width > 0f) {
            baseTrustScale * (maxTrustW / layout.width)
        } else {
            baseTrustScale
        }
        GameUiPrimitives.drawCenteredText(batch, font, layout, trustText, l.trustPill.centerX, l.trustPill.centerY, trustScale, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RETRO 80S SODA COUNTER ARCADE ACTION", cx, l.footerY, UiTypography.ABOUT_FOOTER, GameUiPalette.TEXT_PRIMARY)

        GameUiPrimitives.drawLeftText(
            batch, font, layout, "PRIVACY POLICY",
            privacyStartX + iconAndGap,
            l.privacyBtn.centerY, UiTypography.ABOUT_ACTION, GameUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawLeftText(
            batch, font, layout, rateLabel,
            rateStartX + iconAndGap,
            l.rateBtn.centerY, rateScale, GameUiPalette.ACCENT_WARN,
        )
        GameUiPrimitives.drawLeftText(
            batch, font, layout, "BACK",
            backStartX + iconAndGap,
            l.backBtn.centerY, UiTypography.PRIMARY_CTA, GameUiPalette.BG_CANVAS,
        )
        batch.end()
    }

    private fun renderConfirmResetModal(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
    ) {
        val l = ConfirmResetModalLayout
        val cx = l.card.centerX

        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, fullW, fullH, l.card, GameUiPalette.ACCENT_DANGER)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, l.cancelBtn, GameUiPalette.ACCENT_PRIMARY, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, l.resetBtn, GameUiPalette.ACCENT_DANGER, 10f)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESET HIGH SCORE?", cx, l.titleY, UiTypography.CONFIRM_RESET_TITLE, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "THIS CLEARS YOUR SAVED BEST SCORE.", cx, l.bodyY, UiTypography.MODAL_BODY, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CANCEL", l.cancelBtn.centerX, l.cancelBtn.centerY, UiTypography.CONFIRM_ACTION, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESET", l.resetBtn.centerX, l.resetBtn.centerY, UiTypography.CONFIRM_ACTION, GameUiPalette.BG_CANVAS)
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
            shapes.circle(cx, SplashLayout.MASCOT_Y, 96f * scale, 36)
            splashAccentColor.a = 0.13f * fgAlpha
            shapes.color = splashAccentColor
            shapes.circle(cx, SplashLayout.MASCOT_Y, 66f * scale, 32)

            // Warm amber divider pill between studio credit and game title
            splashAccentColor.set(GameUiPalette.ACCENT_WARN).apply { a = 0.78f * fgAlpha }
            GameUiPrimitives.drawRoundedRectFilled(
                shapes = shapes,
                x = cx - 32f,
                y = SplashLayout.DIVIDER_Y - 1.5f,
                w = 64f,
                h = 3f,
                radius = 1.5f,
                color = splashAccentColor,
            )

            // Bottom progress track + fill
            splashSurfaceColor.set(GameUiPalette.SURFACE_ELEVATED).apply { a = fgAlpha }
            GameUiPrimitives.drawRoundedRectFilled(
                shapes = shapes,
                x = cx - SplashLayout.BAR_W * 0.5f,
                y = SplashLayout.BAR_Y,
                w = SplashLayout.BAR_W,
                h = SplashLayout.BAR_H,
                radius = SplashLayout.BAR_H * 0.5f,
                color = splashSurfaceColor,
            )
            val clampedProgress = progress.coerceIn(0f, 1f)
            val fillW = (SplashLayout.BAR_W * clampedProgress).coerceAtLeast(
                if (clampedProgress > 0f) SplashLayout.BAR_H else 0f,
            )
            if (fillW > 0f) {
                splashAccentColor.set(GameUiPalette.ACCENT_WARN).apply { a = fgAlpha }
                GameUiPrimitives.drawRoundedRectFilled(
                    shapes = shapes,
                    x = cx - SplashLayout.BAR_W * 0.5f,
                    y = SplashLayout.BAR_Y,
                    w = fillW,
                    h = SplashLayout.BAR_H,
                    radius = SplashLayout.BAR_H * 0.5f,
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
            val drawW = SplashLayout.MASCOT_W * scale
            val drawH = drawW / aspect
            batch.setColor(1f, 1f, 1f, fgAlpha)
            batch.draw(tex, cx - drawW * 0.5f, SplashLayout.MASCOT_Y - drawH * 0.5f, drawW, drawH)
            batch.setColor(1f, 1f, 1f, 1f)
        }

        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "HAPPY PUPPY APPS", cx, SplashLayout.STUDIO_TITLE_Y, UiTypography.SPLASH_STUDIO, splashTextPrimary,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "PRESENTS", cx, SplashLayout.PRESENTS_Y, UiTypography.SPLASH_PRESENTS, splashTextSecondary,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "ROOT BEER RUSH", cx, SplashLayout.GAME_TITLE_Y, UiTypography.SPLASH_TITLE, splashAccentColor,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "POUR FAST. CATCH EMPTIES. WATCH THE SHOW.", cx, SplashLayout.TAGLINE_Y, UiTypography.SPLASH_TAGLINE, splashTextSecondary,
        )
        GameUiPrimitives.drawCenteredText(
            batch, font, layout, "TAP TO SKIP", cx, SplashLayout.SKIP_HINT_Y, UiTypography.SPLASH_SKIP, splashTextSecondary,
        )
        batch.end()

        font.data.setScale(1f)
        font.color = Color.WHITE
    }

    fun dispose() {
        logoTexture?.dispose()
    }
}

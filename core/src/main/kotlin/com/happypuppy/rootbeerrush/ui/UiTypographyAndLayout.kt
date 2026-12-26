package com.happypuppy.rootbeerrush.ui

/**
 * Pure-Kotlin axis-aligned rectangle in Y-up landscape world coordinates (`960 x 540`).
 * Zero Android or libGDX imports so layout and typography invariants run deterministically on JVM.
 */
data class UiRect(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
) {
    val right: Float get() = x + w
    val top: Float get() = y + h
    val centerX: Float get() = x + w * 0.5f
    val centerY: Float get() = y + h * 0.5f

    fun contains(px: Float, py: Float): Boolean =
        px >= x && px <= right && py >= y && py <= top
}

/**
 * Pure-Kotlin typography tokens for `arcade_ui.fnt` (`size=36`, rendered at `1.0x` in `960x540`
 * landscape world where `eqSp = 27.43 * scale` on Pixel 10).
 * Every scale stays `<= 1.00f` so glyphs strictly downsample the 36px atlas.
 */
object UiTypography {
    const val WORLD_W: Float = 960f
    const val WORLD_H: Float = 540f
    const val HUD_HEIGHT: Float = 56f
    /** >= 64 world units = >= 48.7dp on Pixel 10 (411dp landscape height maps to 540u). */
    const val MIN_TOUCH_TARGET: Float = 64f

    /** Nominal font em-size (`size=36`) of `arcade_ui.fnt` in atlas pixels. */
    const val ARCADE_FONT_EM_SIZE: Float = 36f

    /** Capital-letter ink height (`BitmapFontData.capHeight`) after vertical crop in `arcade_ui.fnt`. */
    const val ARCADE_FONT_CAP_HEIGHT: Float = 27f

    /** Descender depth below cap baseline (`-BitmapFontData.descent`) in atlas pixels. */
    const val ARCADE_FONT_DESCENT: Float = 8f

    // Leading icon layout constants for Tier 2 (icon + label) buttons
    const val BUTTON_ICON_W: Float = 20f
    const val BUTTON_ICON_GAP: Float = 9f

    // Top HUD bar
    const val HUD_SCORE: Float = 0.52f
    const val HUD_META: Float = 0.48f
    const val HUD_PAUSE: Float = 0.46f

    // Modal titles
    const val READY_TITLE: Float = 0.90f
    const val GAME_OVER_TITLE: Float = 0.84f
    const val PAUSED_TITLE: Float = 0.80f
    const val STAGE_CLEAR_TITLE: Float = 0.80f
    const val SETTINGS_TITLE: Float = 0.74f
    const val ABOUT_TITLE: Float = 0.72f
    const val CONFIRM_RESET_TITLE: Float = 0.66f

    // Primary CTAs (0.56-0.60 -> 15.4-16.5 sp)
    const val PRIMARY_CTA: Float = 0.58f

    // Secondary buttons, Settings rows, Reset/About, Privacy/Rate, Confirm Reset actions (0.50-0.54 -> 13.7-14.8 sp)
    const val SETTINGS_ROW: Float = 0.52f
    const val SETTINGS_ACTION: Float = 0.52f
    const val ABOUT_ACTION: Float = 0.52f
    const val SECONDARY_CTA: Float = 0.52f
    const val CONFIRM_ACTION: Float = 0.52f

    // Highlights & metadata
    const val SCORE_HIGHLIGHT: Float = 0.56f
    const val NEW_BEST: Float = 0.52f
    const val HIGH_SCORE_META: Float = 0.48f

    // Subtitles, body, taglines, hints, footer, Splash credit/skip (0.42-0.46 -> 11.5-12.6 sp)
    const val MODAL_BODY: Float = 0.46f
    const val ABOUT_VERSION: Float = 0.46f
    const val MODAL_TAGLINE: Float = 0.44f
    const val ABOUT_TRUST: Float = 0.44f
    const val ABOUT_FOOTER: Float = 0.44f
    const val GAME_OVER_REACHED: Float = 0.44f
    const val READY_HINT: Float = 0.42f

    // Startup splash
    const val SPLASH_STUDIO: Float = 0.58f
    const val SPLASH_PRESENTS: Float = 0.44f
    const val SPLASH_TITLE: Float = 0.92f
    const val SPLASH_TAGLINE: Float = 0.44f
    const val SPLASH_SKIP: Float = 0.44f
}

object ReducedMotionUiState {
    fun isEffective(userPref: Boolean, systemEnabled: Boolean): Boolean =
        userPref || systemEnabled

    fun displayValue(userPref: Boolean, systemEnabled: Boolean): String =
        when {
            systemEnabled -> "ON (SYSTEM)"
            userPref -> "ON"
            else -> "OFF"
        }

    fun canToggle(systemEnabled: Boolean): Boolean = !systemEnabled
}

object HudBarLayout {
    const val PAUSE_BTN_W: Float = 64f
    const val PAUSE_BTN_H: Float = 64f
    const val PAUSE_VISUAL_H: Float = 48f
    const val BEST_OFFSET_X: Float = 188f
    const val STAGE_X: Float = 390f
    const val LIVES_START_X: Float = 520f
    const val LIFE_STEP_X: Float = 24f

    /** Full >= 64x64u hit target (extends 8u below HUD strip while top aligns with top of HUD). */
    fun pauseButton(safeRight: Float, hudY: Float): UiRect =
        UiRect(safeRight - PAUSE_BTN_W, hudY + UiTypography.HUD_HEIGHT - PAUSE_BTN_H, PAUSE_BTN_W, PAUSE_BTN_H)

    /** Visual pill centered cleanly inside the 56u HUD bar. */
    fun pauseButtonVisual(safeRight: Float, hudY: Float): UiRect =
        UiRect(safeRight - PAUSE_BTN_W, hudY + (UiTypography.HUD_HEIGHT - PAUSE_VISUAL_H) * 0.5f, PAUSE_BTN_W, PAUSE_VISUAL_H)
}

data class ClassicPadGeometry(
    val padUp: UiRect,
    val padDown: UiRect,
    val padLeft: UiRect,
    val padRight: UiRect,
    val pourCenterX: Float,
    val pourCenterY: Float,
    val pourRadius: Float,
    val pourHitRadius: Float,
) {
    val directionalRects: List<UiRect>
        get() = listOf(padUp, padDown, padLeft, padRight)

    val pourVisualBounds: UiRect
        get() = UiRect(
            pourCenterX - pourRadius,
            pourCenterY - pourRadius,
            pourRadius * 2f,
            pourRadius * 2f,
        )

    val pourHitBounds: UiRect
        get() = UiRect(
            pourCenterX - pourHitRadius,
            pourCenterY - pourHitRadius,
            pourHitRadius * 2f,
            pourHitRadius * 2f,
        )
}

object ClassicPadLayout {
    const val BTN_SIZE: Float = 64f
    const val BTN_GAP: Float = 8f
    const val POUR_RADIUS: Float = 46f
    const val POUR_HIT_RADIUS: Float = 56f

    fun compute(
        visibleLeftX: Float = 0f,
        visibleBottomY: Float = 0f,
        worldW: Float = UiTypography.WORLD_W,
        worldH: Float = UiTypography.WORLD_H,
        safeLeft: Float = 0f,
        safeRight: Float = 0f,
        safeBottom: Float = 0f,
    ): ClassicPadGeometry {
        val leftMargin = maxOf(20f, safeLeft.coerceAtLeast(0f) + 12f)
        val rightMargin = maxOf(20f, safeRight.coerceAtLeast(0f) + 12f)
        val bottomMargin = maxOf(20f, safeBottom.coerceAtLeast(0f) + 12f)

        val dpadOriginX = visibleLeftX + leftMargin
        val dpadOriginY = visibleBottomY + bottomMargin
        val step = BTN_SIZE + BTN_GAP

        val padDown = UiRect(dpadOriginX + step, dpadOriginY, BTN_SIZE, BTN_SIZE)
        val padLeft = UiRect(dpadOriginX, dpadOriginY + step, BTN_SIZE, BTN_SIZE)
        val padRight = UiRect(dpadOriginX + step * 2f, dpadOriginY + step, BTN_SIZE, BTN_SIZE)
        val padUp = UiRect(dpadOriginX + step, dpadOriginY + step * 2f, BTN_SIZE, BTN_SIZE)

        val safeRightEdge = visibleLeftX + worldW - rightMargin
        val pourCenterX = safeRightEdge - POUR_RADIUS
        val pourCenterY = visibleBottomY + bottomMargin + POUR_RADIUS + 24f

        return ClassicPadGeometry(
            padUp = padUp,
            padDown = padDown,
            padLeft = padLeft,
            padRight = padRight,
            pourCenterX = pourCenterX,
            pourCenterY = pourCenterY,
            pourRadius = POUR_RADIUS,
            pourHitRadius = POUR_HIT_RADIUS,
        )
    }

    val defaultGeometry: ClassicPadGeometry = compute()
    val padUp: UiRect = defaultGeometry.padUp
    val padDown: UiRect = defaultGeometry.padDown
    val padLeft: UiRect = defaultGeometry.padLeft
    val padRight: UiRect = defaultGeometry.padRight

    val directionalRects: List<UiRect> = defaultGeometry.directionalRects
}

object ReadyModalLayout {
    private const val CX: Float = UiTypography.WORLD_W * 0.5f
    private const val CY: Float = (UiTypography.WORLD_H - UiTypography.HUD_HEIGHT) * 0.5f + 8f

    val card: UiRect = UiRect(CX - 260f, CY - 187f, 520f, 374f)
    val primaryBtn: UiRect = UiRect(CX - 190f, card.y + 98f, 380f, 64f)
    val secondaryBtn: UiRect = UiRect(CX - 190f, card.y + 20f, 380f, 64f)

    val titleY: Float = card.y + 328f
    val taglineY: Float = card.y + 278f
    val hintY: Float = card.y + 236f
    val highScoreY: Float = card.y + 196f

    val interactiveRects: List<UiRect> = listOf(primaryBtn, secondaryBtn)
}

object PausedModalLayout {
    private const val CX: Float = UiTypography.WORLD_W * 0.5f
    private const val CY: Float = (UiTypography.WORLD_H - UiTypography.HUD_HEIGHT) * 0.5f

    val card: UiRect = UiRect(CX - 230f, CY - 186f, 460f, 372f)
    val primaryBtn: UiRect = UiRect(CX - 184f, card.y + 172f, 368f, 64f)
    val secondaryBtn: UiRect = UiRect(CX - 184f, card.y + 96f, 368f, 64f)
    val tertiaryBtn: UiRect = UiRect(CX - 184f, card.y + 20f, 368f, 64f)

    val titleY: Float = card.y + 326f
    val subtitleY: Float = card.y + 276f

    val interactiveRects: List<UiRect> = listOf(primaryBtn, secondaryBtn, tertiaryBtn)
}

object StageClearLayout {
    private const val CX: Float = UiTypography.WORLD_W * 0.5f
    private const val CY: Float = (UiTypography.WORLD_H - UiTypography.HUD_HEIGHT) * 0.5f

    val card: UiRect = UiRect(CX - 230f, CY - 86f, 460f, 172f)
    val titleY: Float = card.y + 118f
    val bonusY: Float = card.y + 58f
}

object GameOverModalLayout {
    private const val CX: Float = UiTypography.WORLD_W * 0.5f
    private const val CY: Float = (UiTypography.WORLD_H - UiTypography.HUD_HEIGHT) * 0.5f

    val card: UiRect = UiRect(CX - 240f, CY - 182f, 480f, 364f)
    val primaryBtn: UiRect = UiRect(CX - 190f, card.y + 96f, 380f, 64f)
    val secondaryBtn: UiRect = UiRect(CX - 190f, card.y + 20f, 380f, 64f)

    val titleY: Float = card.y + 320f
    val statusY: Float = card.y + 272f
    val finalScoreY: Float = card.y + 230f
    val bestScoreY: Float = card.y + 192f

    val interactiveRects: List<UiRect> = listOf(primaryBtn, secondaryBtn)
}

object SettingsModalLayout {
    const val ROW_ICON_OFFSET: Float = 28f
    const val ROW_TEXT_INSET: Float = 52f
    const val ROW_VALUE_INSET: Float = 18f
    private const val CX: Float = UiTypography.WORLD_W * 0.5f
    private const val CY: Float = UiTypography.WORLD_H * 0.5f
    private const val CARD_W: Float = 884f
    private const val CARD_H: Float = 492f
    private const val ROW_W: Float = 852f
    private const val ROW_H: Float = 64f
    private const val COL_GAP: Float = 16f
    private const val HALF_W: Float = (ROW_W - COL_GAP) * 0.5f // 418f

    val card: UiRect = UiRect(CX - CARD_W * 0.5f, CY - CARD_H * 0.5f, CARD_W, CARD_H)
    private val leftColX: Float = CX - ROW_W * 0.5f
    private val rightColX: Float = leftColX + HALF_W + COL_GAP

    val closeBtn: UiRect = UiRect(card.right - 80f, card.top - 78f, 64f, 64f)
    val titleY: Float = closeBtn.centerY
    val soundRow: UiRect = UiRect(leftColX, card.y + 338f, HALF_W, ROW_H)
    val musicRow: UiRect = UiRect(rightColX, card.y + 338f, HALF_W, ROW_H)
    val hapticsRow: UiRect = UiRect(leftColX, card.y + 262f, HALF_W, ROW_H)
    val reducedMotionRow: UiRect = UiRect(rightColX, card.y + 262f, HALF_W, ROW_H)
    val controlsRow: UiRect = UiRect(leftColX, card.y + 186f, ROW_W, ROW_H)
    val resetBestBtn: UiRect = UiRect(leftColX, card.y + 108f, HALF_W, ROW_H)
    val aboutBtn: UiRect = UiRect(rightColX, card.y + 108f, HALF_W, ROW_H)
    val doneBtn: UiRect = UiRect(CX - 140f, card.y + 24f, 280f, ROW_H)

    val interactiveRects: List<UiRect> = listOf(
        closeBtn,
        soundRow,
        musicRow,
        hapticsRow,
        reducedMotionRow,
        controlsRow,
        resetBestBtn,
        aboutBtn,
        doneBtn,
    )
}

object AboutModalLayout {
    const val LOGO_H: Float = 68f
    const val TRUST_TEXT_INSET: Float = 14f
    const val BUTTON_TEXT_INSET: Float = 12f
    private const val CX: Float = UiTypography.WORLD_W * 0.5f
    private const val CY: Float = UiTypography.WORLD_H * 0.5f
    private const val CARD_W: Float = 620f
    private const val CARD_H: Float = 468f
    private const val ACTION_W: Float = 264f
    private const val ACTION_H: Float = 64f
    private const val ACTION_GAP: Float = 16f

    val card: UiRect = UiRect(CX - CARD_W * 0.5f, CY - CARD_H * 0.5f, CARD_W, CARD_H)
    val closeBtn: UiRect = UiRect(card.right - 78f, card.top - 78f, 64f, 64f)
    val logoBottomY: Float = card.y + 382f
    val titleY: Float = card.y + 346f
    val versionY: Float = card.y + 306f
    val trustPill: UiRect = UiRect(CX - 220f, card.y + 246f, 440f, 34f)
    val footerY: Float = card.y + 216f
    val privacyBtn: UiRect = UiRect(CX - ACTION_W - ACTION_GAP * 0.5f, card.y + 108f, ACTION_W, ACTION_H)
    val rateBtn: UiRect = UiRect(CX + ACTION_GAP * 0.5f, card.y + 108f, ACTION_W, ACTION_H)
    val backBtn: UiRect = UiRect(CX - 130f, card.y + 24f, 260f, 64f)

    val interactiveRects: List<UiRect> = listOf(closeBtn, privacyBtn, rateBtn, backBtn)
}

object ConfirmResetModalLayout {
    private const val CX: Float = UiTypography.WORLD_W * 0.5f
    private const val CY: Float = (UiTypography.WORLD_H - UiTypography.HUD_HEIGHT) * 0.5f
    private const val CARD_W: Float = 460f
    private const val CARD_H: Float = 252f
    private const val BTN_W: Float = 186f
    private const val BTN_H: Float = 64f
    private const val BTN_GAP: Float = 16f

    val card: UiRect = UiRect(CX - CARD_W * 0.5f, CY - CARD_H * 0.5f, CARD_W, CARD_H)
    val cancelBtn: UiRect = UiRect(CX - BTN_W - BTN_GAP * 0.5f, card.y + 24f, BTN_W, BTN_H)
    val resetBtn: UiRect = UiRect(CX + BTN_GAP * 0.5f, card.y + 24f, BTN_W, BTN_H)

    val titleY: Float = card.y + 198f
    val bodyY: Float = card.y + 140f

    val interactiveRects: List<UiRect> = listOf(cancelBtn, resetBtn)
}

object SplashLayout {
    const val MASCOT_Y: Float = 398f
    const val MASCOT_W: Float = 192f
    const val STUDIO_TITLE_Y: Float = 302f
    const val PRESENTS_Y: Float = 270f
    const val DIVIDER_Y: Float = 246f
    const val GAME_TITLE_Y: Float = 204f
    const val TAGLINE_Y: Float = 160f
    const val BAR_W: Float = 240f
    const val BAR_H: Float = 5f
    const val BAR_Y: Float = 104f
    const val SKIP_HINT_Y: Float = 66f
}

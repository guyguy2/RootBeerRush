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
    const val MIN_TOUCH_TARGET: Float = 48f

    /** Nominal font em-size (`size=36`) of `arcade_ui.fnt` in atlas pixels. */
    const val ARCADE_FONT_EM_SIZE: Float = 36f

    /** Capital-letter ink height (`BitmapFontData.capHeight`) after vertical crop in `arcade_ui.fnt`. */
    const val ARCADE_FONT_CAP_HEIGHT: Float = 27f

    /** Descender depth below cap baseline (`-BitmapFontData.descent`) in atlas pixels. */
    const val ARCADE_FONT_DESCENT: Float = 8f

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

object HudBarLayout {
    const val PAUSE_BTN_W: Float = 96f
    const val PAUSE_BTN_H: Float = 48f
    const val BEST_OFFSET_X: Float = 188f
    const val STAGE_X: Float = 390f
    const val LIVES_START_X: Float = 520f
    const val LIFE_STEP_X: Float = 24f

    fun pauseButton(safeRight: Float, hudY: Float): UiRect =
        UiRect(safeRight - PAUSE_BTN_W, hudY + 4f, PAUSE_BTN_W, PAUSE_BTN_H)
}

object ReadyModalLayout {
    private const val CX: Float = UiTypography.WORLD_W * 0.5f
    private const val CY: Float = (UiTypography.WORLD_H - UiTypography.HUD_HEIGHT) * 0.5f + 8f

    val card: UiRect = UiRect(CX - 250f, CY - 167f, 500f, 334f)
    val primaryBtn: UiRect = UiRect(CX - 190f, card.y + 84f, 380f, 54f)
    val secondaryBtn: UiRect = UiRect(CX - 190f, card.y + 20f, 380f, 50f)

    val titleY: Float = card.y + 292f
    val taglineY: Float = card.y + 248f
    val hintY: Float = card.y + 210f
    val highScoreY: Float = card.y + 170f

    val interactiveRects: List<UiRect> = listOf(primaryBtn, secondaryBtn)
}

object PausedModalLayout {
    private const val CX: Float = UiTypography.WORLD_W * 0.5f
    private const val CY: Float = (UiTypography.WORLD_H - UiTypography.HUD_HEIGHT) * 0.5f

    val card: UiRect = UiRect(CX - 220f, CY - 160f, 440f, 320f)
    val primaryBtn: UiRect = UiRect(CX - 178f, card.y + 148f, 356f, 54f)
    val secondaryBtn: UiRect = UiRect(CX - 178f, card.y + 84f, 356f, 50f)
    val tertiaryBtn: UiRect = UiRect(CX - 178f, card.y + 20f, 356f, 50f)

    val titleY: Float = card.y + 278f
    val subtitleY: Float = card.y + 234f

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

    val card: UiRect = UiRect(CX - 230f, CY - 163f, 460f, 326f)
    val primaryBtn: UiRect = UiRect(CX - 184f, card.y + 84f, 368f, 54f)
    val secondaryBtn: UiRect = UiRect(CX - 184f, card.y + 20f, 368f, 50f)

    val titleY: Float = card.y + 286f
    val statusY: Float = card.y + 242f
    val finalScoreY: Float = card.y + 200f
    val bestScoreY: Float = card.y + 164f

    val interactiveRects: List<UiRect> = listOf(primaryBtn, secondaryBtn)
}

object SettingsModalLayout {
    const val ROW_TEXT_INSET: Float = 18f
    private const val CX: Float = UiTypography.WORLD_W * 0.5f
    private const val CY: Float = UiTypography.WORLD_H * 0.5f
    private const val CARD_W: Float = 600f
    private const val CARD_H: Float = 484f
    private const val ROW_W: Float = 552f
    private const val ROW_H: Float = 48f
    private const val ACTION_GAP: Float = 16f
    private const val ACTION_W: Float = (ROW_W - ACTION_GAP) * 0.5f // 268f

    val card: UiRect = UiRect(CX - CARD_W * 0.5f, CY - CARD_H * 0.5f, CARD_W, CARD_H)
    private val rowX: Float = CX - ROW_W * 0.5f

    val titleY: Float = card.y + 452f
    val soundRow: UiRect = UiRect(rowX, card.y + 382f, ROW_W, ROW_H)
    val musicRow: UiRect = UiRect(rowX, card.y + 326f, ROW_W, ROW_H)
    val hapticsRow: UiRect = UiRect(rowX, card.y + 270f, ROW_W, ROW_H)
    val controlsRow: UiRect = UiRect(rowX, card.y + 214f, ROW_W, ROW_H)
    val reducedMotionRow: UiRect = UiRect(rowX, card.y + 158f, ROW_W, ROW_H)
    val resetBestBtn: UiRect = UiRect(rowX, card.y + 98f, ACTION_W, ROW_H)
    val aboutBtn: UiRect = UiRect(rowX + ACTION_W + ACTION_GAP, card.y + 98f, ACTION_W, ROW_H)
    val doneBtn: UiRect = UiRect(CX - 130f, card.y + 24f, 260f, 52f)

    val interactiveRects: List<UiRect> = listOf(
        soundRow,
        musicRow,
        hapticsRow,
        controlsRow,
        reducedMotionRow,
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
    private const val CARD_W: Float = 560f
    private const val CARD_H: Float = 408f
    private const val ACTION_W: Float = 232f
    private const val ACTION_H: Float = 50f
    private const val ACTION_GAP: Float = 16f

    val card: UiRect = UiRect(CX - CARD_W * 0.5f, CY - CARD_H * 0.5f, CARD_W, CARD_H)
    val logoBottomY: Float = card.y + 320f
    val titleY: Float = card.y + 292f
    val versionY: Float = card.y + 256f
    val trustPill: UiRect = UiRect(CX - 220f, card.y + 200f, 440f, 34f)
    val footerY: Float = card.y + 174f
    val privacyBtn: UiRect = UiRect(CX - ACTION_W - ACTION_GAP * 0.5f, card.y + 96f, ACTION_W, ACTION_H)
    val rateBtn: UiRect = UiRect(CX + ACTION_GAP * 0.5f, card.y + 96f, ACTION_W, ACTION_H)
    val backBtn: UiRect = UiRect(CX - 130f, card.y + 24f, 260f, 52f)

    val interactiveRects: List<UiRect> = listOf(privacyBtn, rateBtn, backBtn)
}

object ConfirmResetModalLayout {
    private const val CX: Float = UiTypography.WORLD_W * 0.5f
    private const val CY: Float = (UiTypography.WORLD_H - UiTypography.HUD_HEIGHT) * 0.5f
    private const val CARD_W: Float = 460f
    private const val CARD_H: Float = 236f
    private const val BTN_W: Float = 186f
    private const val BTN_H: Float = 52f
    private const val BTN_GAP: Float = 16f

    val card: UiRect = UiRect(CX - CARD_W * 0.5f, CY - CARD_H * 0.5f, CARD_W, CARD_H)
    val cancelBtn: UiRect = UiRect(CX - BTN_W - BTN_GAP * 0.5f, card.y + 26f, BTN_W, BTN_H)
    val resetBtn: UiRect = UiRect(CX + BTN_GAP * 0.5f, card.y + 26f, BTN_W, BTN_H)

    val titleY: Float = card.y + 186f
    val bodyY: Float = card.y + 130f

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

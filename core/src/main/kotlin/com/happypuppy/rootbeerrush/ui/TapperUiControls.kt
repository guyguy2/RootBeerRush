package com.happypuppy.rootbeerrush.ui

/**
 * Pure-Kotlin registry of Root Beer Rush icon controls per common_ui/STANDARDS.md Section 2.4.
 * Zero android.* or com.badlogic.gdx.* imports so JVM tests verify touch targets, gaps,
 * non-overlap, and contentDescriptions deterministically.
 */
enum class TapperControlTier {
    ICON_ONLY,
    ICON_AND_LABEL,
}

enum class TapperControlScreen {
    HUD,
    CLASSIC_PAD,
    READY,
    PAUSED,
    GAME_OVER,
    SETTINGS,
    ABOUT,
}

data class TapperIconControlSpec(
    val id: String,
    val screen: TapperControlScreen,
    val contentDescription: String,
    val tier: TapperControlTier,
    val bounds: UiRect,
    val hasToggleVisualState: Boolean = false,
)

object TapperUiControls {
    const val MIN_TOUCH_TARGET: Float = UiTypography.MIN_TOUCH_TARGET
    const val MIN_GAP: Float = 8f

    fun controlsForDefaultWorld(
        safeRight: Float = UiTypography.WORLD_W - 24f,
        hudY: Float = UiTypography.WORLD_H - UiTypography.HUD_HEIGHT,
    ): List<TapperIconControlSpec> = listOf(
        // HUD (Tier 1 icon-only pause bars)
        TapperIconControlSpec(
            id = "hud_pause",
            screen = TapperControlScreen.HUD,
            contentDescription = "Pause shift",
            tier = TapperControlTier.ICON_ONLY,
            bounds = HudBarLayout.pauseButton(safeRight, hudY),
        ),

        // Classic Arcade Pad directional buttons (Tier 1 icon-only vector arrows)
        TapperIconControlSpec(
            id = "pad_up",
            screen = TapperControlScreen.CLASSIC_PAD,
            contentDescription = "Move up lane",
            tier = TapperControlTier.ICON_ONLY,
            bounds = ClassicPadLayout.padUp,
        ),
        TapperIconControlSpec(
            id = "pad_down",
            screen = TapperControlScreen.CLASSIC_PAD,
            contentDescription = "Move down lane",
            tier = TapperControlTier.ICON_ONLY,
            bounds = ClassicPadLayout.padDown,
        ),
        TapperIconControlSpec(
            id = "pad_left",
            screen = TapperControlScreen.CLASSIC_PAD,
            contentDescription = "Dash left along bar",
            tier = TapperControlTier.ICON_ONLY,
            bounds = ClassicPadLayout.padLeft,
        ),
        TapperIconControlSpec(
            id = "pad_right",
            screen = TapperControlScreen.CLASSIC_PAD,
            contentDescription = "Return right to keg",
            tier = TapperControlTier.ICON_ONLY,
            bounds = ClassicPadLayout.padRight,
        ),
        TapperIconControlSpec(
            id = "gameplay_pour",
            screen = TapperControlScreen.CLASSIC_PAD,
            contentDescription = "Pour and slide root beer mug",
            tier = TapperControlTier.ICON_ONLY,
            bounds = ClassicPadLayout.defaultGeometry.pourHitBounds,
        ),

        // Ready / Title modal
        TapperIconControlSpec(
            id = "ready_settings",
            screen = TapperControlScreen.READY,
            contentDescription = "Open settings and about",
            tier = TapperControlTier.ICON_AND_LABEL,
            bounds = ReadyModalLayout.secondaryBtn,
        ),

        // Paused modal
        TapperIconControlSpec(
            id = "paused_settings",
            screen = TapperControlScreen.PAUSED,
            contentDescription = "Open settings",
            tier = TapperControlTier.ICON_AND_LABEL,
            bounds = PausedModalLayout.secondaryBtn,
        ),
        TapperIconControlSpec(
            id = "paused_restart",
            screen = TapperControlScreen.PAUSED,
            contentDescription = "Restart shift",
            tier = TapperControlTier.ICON_AND_LABEL,
            bounds = PausedModalLayout.tertiaryBtn,
        ),

        // Game Over modal
        TapperIconControlSpec(
            id = "gameover_main_menu",
            screen = TapperControlScreen.GAME_OVER,
            contentDescription = "Return to main menu",
            tier = TapperControlTier.ICON_AND_LABEL,
            bounds = GameOverModalLayout.secondaryBtn,
        ),

        // Settings modal
        TapperIconControlSpec(
            id = "settings_close",
            screen = TapperControlScreen.SETTINGS,
            contentDescription = "Close settings",
            tier = TapperControlTier.ICON_ONLY,
            bounds = SettingsModalLayout.closeBtn,
        ),
        TapperIconControlSpec(
            id = "settings_sound",
            screen = TapperControlScreen.SETTINGS,
            contentDescription = "Toggle sound effects",
            tier = TapperControlTier.ICON_AND_LABEL,
            bounds = SettingsModalLayout.soundRow,
            hasToggleVisualState = true,
        ),
        TapperIconControlSpec(
            id = "settings_music",
            screen = TapperControlScreen.SETTINGS,
            contentDescription = "Toggle arcade music",
            tier = TapperControlTier.ICON_AND_LABEL,
            bounds = SettingsModalLayout.musicRow,
            hasToggleVisualState = true,
        ),
        TapperIconControlSpec(
            id = "settings_haptics",
            screen = TapperControlScreen.SETTINGS,
            contentDescription = "Toggle haptic feedback",
            tier = TapperControlTier.ICON_AND_LABEL,
            bounds = SettingsModalLayout.hapticsRow,
            hasToggleVisualState = true,
        ),
        TapperIconControlSpec(
            id = "settings_controls",
            screen = TapperControlScreen.SETTINGS,
            contentDescription = "Switch touch control mode",
            tier = TapperControlTier.ICON_AND_LABEL,
            bounds = SettingsModalLayout.controlsRow,
        ),
        TapperIconControlSpec(
            id = "settings_reduced_motion",
            screen = TapperControlScreen.SETTINGS,
            contentDescription = "Toggle reduced motion",
            tier = TapperControlTier.ICON_AND_LABEL,
            bounds = SettingsModalLayout.reducedMotionRow,
            hasToggleVisualState = true,
        ),
        TapperIconControlSpec(
            id = "settings_about",
            screen = TapperControlScreen.SETTINGS,
            contentDescription = "About Root Beer Rush",
            tier = TapperControlTier.ICON_AND_LABEL,
            bounds = SettingsModalLayout.aboutBtn,
        ),

        // About modal
        TapperIconControlSpec(
            id = "about_close",
            screen = TapperControlScreen.ABOUT,
            contentDescription = "Close about modal",
            tier = TapperControlTier.ICON_ONLY,
            bounds = AboutModalLayout.closeBtn,
        ),
        TapperIconControlSpec(
            id = "about_privacy",
            screen = TapperControlScreen.ABOUT,
            contentDescription = "Open privacy policy",
            tier = TapperControlTier.ICON_AND_LABEL,
            bounds = AboutModalLayout.privacyBtn,
        ),
        TapperIconControlSpec(
            id = "about_rate",
            screen = TapperControlScreen.ABOUT,
            contentDescription = "Rate Root Beer Rush",
            tier = TapperControlTier.ICON_AND_LABEL,
            bounds = AboutModalLayout.rateBtn,
        ),
        TapperIconControlSpec(
            id = "about_back",
            screen = TapperControlScreen.ABOUT,
            contentDescription = "Back to settings",
            tier = TapperControlTier.ICON_AND_LABEL,
            bounds = AboutModalLayout.backBtn,
        ),
    )
}

package com.happypuppy.rootbeerrush.data

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Preferences
import com.happypuppy.rootbeerrush.sim.ControlMode

data class GameSettings(
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val reducedMotion: Boolean = false,
    val controlMode: ControlMode = ControlMode.DIRECT_TOUCH,
)

/**
 * Corruption-safe persistence wrapper over libGDX Preferences.
 */
class GameRepository : HighScoreStore {
    private val prefs: Preferences by lazy {
        Gdx.app.getPreferences(PREFS_NAME)
    }

    override fun loadHighScore(): Int =
        try {
            prefs.getInteger(KEY_HIGH_SCORE, 0).coerceAtLeast(0)
        } catch (_: Exception) {
            0
        }

    override fun saveHighScore(score: Int) {
        try {
            prefs.putInteger(KEY_HIGH_SCORE, score.coerceAtLeast(0))
            prefs.flush()
        } catch (_: Exception) {
            // Ignore write errors gracefully
        }
    }

    fun loadSettings(): GameSettings =
        try {
            val modeName = prefs.getString(KEY_CONTROL_MODE, ControlMode.DIRECT_TOUCH.name)
            val mode = ControlMode.entries.firstOrNull { it.name == modeName }
                ?: ControlMode.DIRECT_TOUCH
            GameSettings(
                soundEnabled = prefs.getBoolean(KEY_SOUND, true),
                musicEnabled = prefs.getBoolean(KEY_MUSIC, true),
                hapticsEnabled = prefs.getBoolean(KEY_HAPTICS, true),
                reducedMotion = prefs.getBoolean(KEY_REDUCED_MOTION, false),
                controlMode = mode,
            )
        } catch (_: Exception) {
            GameSettings()
        }

    fun saveSettings(settings: GameSettings) {
        try {
            prefs.putBoolean(KEY_SOUND, settings.soundEnabled)
            prefs.putBoolean(KEY_MUSIC, settings.musicEnabled)
            prefs.putBoolean(KEY_HAPTICS, settings.hapticsEnabled)
            prefs.putBoolean(KEY_REDUCED_MOTION, settings.reducedMotion)
            prefs.putString(KEY_CONTROL_MODE, settings.controlMode.name)
            prefs.flush()
        } catch (_: Exception) {
            // Ignore write errors gracefully
        }
    }

    companion object {
        private const val PREFS_NAME = "root_beer_rush_prefs"
        private const val KEY_HIGH_SCORE = "high_score"
        private const val KEY_SOUND = "sound_enabled"
        private const val KEY_MUSIC = "music_enabled"
        private const val KEY_HAPTICS = "haptics_enabled"
        private const val KEY_REDUCED_MOTION = "reduced_motion"
        private const val KEY_CONTROL_MODE = "control_mode"
    }
}

package com.happypuppy.rootbeerrush.audio

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.audio.Music
import com.badlogic.gdx.audio.Sound
import com.badlogic.gdx.utils.TimeUtils
import com.happypuppy.rootbeerrush.sim.GamePhase
import com.happypuppy.rootbeerrush.sim.TapperEvent
import kotlin.random.Random

/**
 * Cooldown-throttled WAV SFX, looping ragtime chiptune BGM, haptics, and trauma screen shake.
 */
class TapperAudioController {
    private val sounds = HashMap<String, Sound>(16)
    private val lastPlayedMs = HashMap<String, Long>(16)
    private var bgm: Music? = null

    var soundEnabled: Boolean = true
    var musicEnabled: Boolean = true
        set(value) {
            field = value
            if (!value) {
                bgm?.pause()
            }
        }
    var hapticsEnabled: Boolean = true
    var reducedMotion: Boolean = false

    private var trauma = 0f
    private val shakeRng = Random(99)

    fun load() {
        val names = listOf(
            "pour",
            "slide",
            "catch_mug",
            "gulp",
            "door_exit",
            "shatter",
            "tip",
            "show_fanfare",
            "stage_clear",
            "life_lost",
            "bonus_swap",
            "ui_click",
        )
        for (name in names) {
            val file = Gdx.files.internal("sfx/$name.wav")
            if (file.exists()) {
                sounds[name] = Gdx.audio.newSound(file)
            }
        }
        val musicFile = Gdx.files.internal("music/arcade_theme.wav")
        if (musicFile.exists()) {
            bgm = Gdx.audio.newMusic(musicFile).apply {
                isLooping = true
                volume = 0.36f
            }
        }
    }

    fun updateMusicForPhase(phase: GamePhase, modalOpen: Boolean) {
        val music = bgm ?: return
        val shouldPlay = musicEnabled && !modalOpen &&
            (phase == GamePhase.PLAYING || phase == GamePhase.BONUS_ROUND)
        if (shouldPlay) {
            if (!music.isPlaying) {
                music.play()
            }
        } else {
            if (music.isPlaying) {
                music.pause()
            }
        }
    }

    fun handleEvents(events: List<TapperEvent>) {
        for (ev in events) {
            when (ev) {
                is TapperEvent.PourStart -> play("pour", 0.85f, 45L)
                is TapperEvent.MugServed -> {
                    play("slide", 0.92f, 45L)
                    vibrate(14)
                }
                is TapperEvent.PatronHit -> play("gulp", 0.88f, 55L)
                is TapperEvent.PatronExited -> play("door_exit", 0.90f, 60L)
                is TapperEvent.EmptyMugCaught -> {
                    play("catch_mug", 0.95f, 45L)
                    vibrate(18)
                }
                is TapperEvent.TipCollected -> {
                    play("tip", 0.95f, 60L)
                    vibrate(28)
                }
                is TapperEvent.ShowStarted -> play("show_fanfare", 0.92f, 120L)
                is TapperEvent.MugShattered -> {
                    play("shatter", 1.0f, 80L)
                    addTrauma(0.65f)
                    vibrate(55)
                }
                is TapperEvent.LifeLost -> {
                    play("life_lost", 0.96f, 120L)
                    addTrauma(0.75f)
                    vibrate(70)
                }
                is TapperEvent.ExtraLife, is TapperEvent.StageCleared -> {
                    play("stage_clear", 0.98f, 120L)
                    vibrate(35)
                }
                is TapperEvent.BonusSwapTick -> play("bonus_swap", 0.72f, 40L)
                is TapperEvent.BonusResult -> {
                    if (ev.won) {
                        play("stage_clear", 1.0f, 100L)
                        vibrate(40)
                    } else {
                        play("shatter", 0.90f, 100L)
                        addTrauma(0.45f)
                        vibrate(45)
                    }
                }
                is TapperEvent.GameOver -> bgm?.pause()
            }
        }
    }

    fun stopAll() {
        for (sound in sounds.values) {
            sound.stop()
        }
        bgm?.pause()
    }

    fun updateShake(dt: Float, outOffset: FloatArray) {
        if (reducedMotion || trauma <= 0.001f) {
            trauma = 0f
            outOffset[0] = 0f
            outOffset[1] = 0f
            return
        }
        val mag = trauma * trauma * 10f
        outOffset[0] = (shakeRng.nextFloat() * 2f - 1f) * mag
        outOffset[1] = (shakeRng.nextFloat() * 2f - 1f) * mag
        trauma = (trauma - dt * 2.4f).coerceAtLeast(0f)
    }

    fun playUiClick() {
        play("ui_click", 0.78f, 35L)
    }

    private fun play(name: String, volume: Float, cooldownMs: Long) {
        if (!soundEnabled) return
        val sound = sounds[name] ?: return
        val now = TimeUtils.millis()
        val prev = lastPlayedMs[name] ?: 0L
        if (now - prev < cooldownMs) return
        lastPlayedMs[name] = now
        sound.play(volume)
    }

    private fun addTrauma(amount: Float) {
        if (!reducedMotion) {
            trauma = (trauma + amount).coerceAtMost(1f)
        }
    }

    private fun vibrate(ms: Int) {
        if (hapticsEnabled) {
            try {
                Gdx.input.vibrate(ms)
            } catch (_: Exception) {
                // Emulator or device without vibrator
            }
        }
    }

    fun dispose() {
        for (sound in sounds.values) {
            sound.dispose()
        }
        sounds.clear()
        bgm?.dispose()
        bgm = null
    }
}

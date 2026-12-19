package com.happypuppy.rootbeerrush.audio

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.audio.Music
import com.badlogic.gdx.audio.Sound
import com.badlogic.gdx.utils.TimeUtils
import com.happypuppy.rootbeerrush.sim.GamePhase
import com.happypuppy.rootbeerrush.sim.LifeLossReason
import com.happypuppy.rootbeerrush.sim.TapperEvent
import kotlin.random.Random

/**
 * Backend abstraction so TapperAudioController logic (cue scheduling, variant rotation,
 * stereo panning, pitch jitter, cooldowns, and trauma shake) can be unit-tested on the JVM.
 */
interface AudioBackend {
    fun loadSound(path: String): Boolean
    fun playSound(name: String, volume: Float, pitch: Float, pan: Float)
    fun stopAllSounds()
    fun loadMusic(path: String, volume: Float)
    fun setMusicPlaying(playing: Boolean)
    fun vibrate(ms: Int)
    fun nowMs(): Long
    fun dispose()
}

private class GdxAudioBackend(
    private val onHapticTap: ((Int) -> Unit)? = null,
) : AudioBackend {
    private val sounds = HashMap<String, Sound>(20)
    private var bgm: Music? = null

    override fun loadSound(path: String): Boolean {
        val file = Gdx.files.internal(path)
        if (!file.exists()) return false
        val name = path.substringAfterLast('/').substringBeforeLast('.')
        sounds[name] = Gdx.audio.newSound(file)
        return true
    }

    override fun playSound(name: String, volume: Float, pitch: Float, pan: Float) {
        val sound = sounds[name] ?: return
        sound.play(volume, pitch.coerceIn(0.5f, 2.0f), pan.coerceIn(-1f, 1f))
    }

    override fun stopAllSounds() {
        for (sound in sounds.values) {
            sound.stop()
        }
    }

    override fun loadMusic(path: String, volume: Float) {
        val musicFile = Gdx.files.internal(path)
        if (musicFile.exists()) {
            bgm?.dispose()
            bgm = Gdx.audio.newMusic(musicFile).apply {
                isLooping = true
                this.volume = volume
            }
        }
    }

    override fun setMusicPlaying(playing: Boolean) {
        val music = bgm ?: return
        if (playing) {
            if (!music.isPlaying) {
                music.play()
            }
        } else {
            if (music.isPlaying) {
                music.pause()
            }
        }
    }

    override fun vibrate(ms: Int) {
        val custom = onHapticTap
        if (custom != null) {
            custom(ms)
            return
        }
        try {
            Gdx.input.vibrate(ms)
        } catch (_: Exception) {
            // Emulator or device without vibrator
        }
    }

    override fun nowMs(): Long = TimeUtils.millis()

    override fun dispose() {
        for (sound in sounds.values) {
            sound.dispose()
        }
        sounds.clear()
        bgm?.dispose()
        bgm = null
    }
}

/**
 * Cooldown-throttled 44.1 kHz WAV SFX with spatial pan, pitch variation, shatter variants,
 * collision-free cue timing, looping chiptune BGM, haptics, and trauma screen shake.
 */
class TapperAudioController(
    private val backend: AudioBackend,
    private val rng: Random = Random(99),
) {
    constructor(onHapticTap: ((Int) -> Unit)? = null) : this(GdxAudioBackend(onHapticTap), Random(99))

    private val loadedSounds = HashSet<String>(24)
    private val lastPlayedMs = HashMap<String, Long>(24)

    var soundEnabled: Boolean = true
    var musicEnabled: Boolean = true
        set(value) {
            field = value
            if (!value) {
                backend.setMusicPlaying(false)
            }
        }
    var hapticsEnabled: Boolean = true
    var reducedMotion: Boolean = false

    private var trauma = 0f
    private var pendingLifeLostTimer = -1f
    private var lastShatterVariantIndex = -1

    fun load() {
        loadedSounds.clear()
        for (name in REQUIRED_SFX_NAMES) {
            if (backend.loadSound("sfx/$name.wav")) {
                loadedSounds.add(name)
            }
        }
        backend.loadMusic("music/arcade_theme.wav", 0.36f)
    }

    fun updateMusicForPhase(phase: GamePhase, modalOpen: Boolean) {
        val shouldPlay = musicEnabled && !modalOpen &&
            (phase == GamePhase.PLAYING || phase == GamePhase.BONUS_ROUND)
        backend.setMusicPlaying(shouldPlay)
    }

    fun update(dt: Float) {
        if (pendingLifeLostTimer > 0f) {
            pendingLifeLostTimer -= dt.coerceAtLeast(0f)
            if (pendingLifeLostTimer <= 0f) {
                pendingLifeLostTimer = -1f
                play("life_lost", volume = 0.92f, cooldownMs = 80L, pitchJitter = 0.02f, pan = 0f)
            }
        }
    }

    fun handleEvents(events: List<TapperEvent>) {
        for (ev in events) {
            when (ev) {
                is TapperEvent.PourStart ->
                    play("pour", volume = 0.85f, cooldownMs = 45L, pitchJitter = 0.06f, pan = 0.40f)
                is TapperEvent.MugServed -> {
                    play("slide", volume = 0.90f, cooldownMs = 45L, pitchJitter = 0.06f, pan = laneXToPan(ev.x))
                    vibrate(14)
                }
                is TapperEvent.PatronHit ->
                    play("gulp", volume = 0.88f, cooldownMs = 55L, pitchJitter = 0.07f, pan = laneXToPan(ev.x))
                is TapperEvent.PatronExited ->
                    play("door_exit", volume = 0.90f, cooldownMs = 60L, pitchJitter = 0.05f, pan = -0.42f)
                is TapperEvent.EmptyMugCaught -> {
                    play("catch_mug", volume = 0.94f, cooldownMs = 45L, pitchJitter = 0.06f, pan = laneXToPan(ev.x))
                    vibrate(18)
                }
                is TapperEvent.TipCollected -> {
                    play("tip", volume = 0.95f, cooldownMs = 60L, pitchJitter = 0.04f, pan = laneXToPan(ev.x))
                    vibrate(28)
                }
                is TapperEvent.ShowStarted ->
                    play("show_fanfare", volume = 0.92f, cooldownMs = 120L, pitchJitter = 0f, pan = 0f)
                is TapperEvent.MugShattered -> {
                    play(
                        name = pickShatterVariant(),
                        volume = 1.0f,
                        cooldownMs = 80L,
                        pitchJitter = 0.06f,
                        pan = laneXToPan(ev.x),
                    )
                    addTrauma(0.65f)
                    vibrate(55)
                }
                is TapperEvent.LifeLost -> {
                    val causedByShatter = ev.reason == LifeLossReason.FULL_MUG_SHATTERED ||
                        ev.reason == LifeLossReason.EMPTY_MUG_DROPPED
                    if (causedByShatter) {
                        // Let the breaking glass lead cleanly before the descending brass life-lost cadence
                        pendingLifeLostTimer = SHATTER_TO_LIFE_LOST_DELAY_SEC
                    } else {
                        play(
                            name = "life_lost",
                            volume = 0.96f,
                            cooldownMs = 120L,
                            pitchJitter = 0.02f,
                            pan = laneXToPan(ev.x),
                        )
                    }
                    addTrauma(0.75f)
                    vibrate(70)
                }
                is TapperEvent.ExtraLife -> {
                    play("extra_life", volume = 0.98f, cooldownMs = 120L, pitchJitter = 0f, pan = 0f)
                    vibrate(35)
                }
                is TapperEvent.StageCleared -> {
                    play("stage_clear", volume = 0.98f, cooldownMs = 120L, pitchJitter = 0f, pan = 0f)
                    vibrate(35)
                }
                is TapperEvent.BonusSwapTick ->
                    play("bonus_swap", volume = 0.74f, cooldownMs = 40L, pitchJitter = 0.08f, pan = 0f)
                is TapperEvent.BonusResult -> {
                    if (ev.won) {
                        play("stage_clear", volume = 1.0f, cooldownMs = 100L, pitchJitter = 0f, pan = 0f)
                        vibrate(40)
                    } else {
                        play("soda_fizz", volume = 0.95f, cooldownMs = 100L, pitchJitter = 0.04f, pan = 0f)
                        addTrauma(0.45f)
                        vibrate(45)
                    }
                }
                is TapperEvent.GameOver -> {
                    pendingLifeLostTimer = -1f
                    backend.setMusicPlaying(false)
                    play("game_over", volume = 0.96f, cooldownMs = 120L, pitchJitter = 0f, pan = 0f)
                }
            }
        }
    }

    fun stopAll() {
        pendingLifeLostTimer = -1f
        backend.stopAllSounds()
        backend.setMusicPlaying(false)
    }

    fun updateShake(dt: Float, outOffset: FloatArray) {
        if (reducedMotion || trauma <= 0.001f) {
            trauma = 0f
            outOffset[0] = 0f
            outOffset[1] = 0f
            return
        }
        val mag = trauma * trauma * 10f
        outOffset[0] = (rng.nextFloat() * 2f - 1f) * mag
        outOffset[1] = (rng.nextFloat() * 2f - 1f) * mag
        trauma = (trauma - dt * 2.4f).coerceAtLeast(0f)
    }

    fun playUiClick() {
        play("ui_click", volume = 0.78f, cooldownMs = 35L, pitchJitter = 0.03f, pan = 0f)
    }

    private fun pickShatterVariant(): String {
        val count = SHATTER_VARIANTS.size
        val idx = if (lastShatterVariantIndex in 0 until count && count > 1) {
            val step = 1 + rng.nextInt(count - 1)
            (lastShatterVariantIndex + step) % count
        } else {
            rng.nextInt(count)
        }
        lastShatterVariantIndex = idx
        return SHATTER_VARIANTS[idx]
    }

    private fun play(
        name: String,
        volume: Float,
        cooldownMs: Long,
        pitchJitter: Float = 0f,
        pan: Float = 0f,
    ) {
        if (!soundEnabled) return
        if (name !in loadedSounds) return
        val now = backend.nowMs()
        val prev = lastPlayedMs[name]
        if (prev != null && now - prev < cooldownMs) return
        lastPlayedMs[name] = now
        val pitch = if (pitchJitter > 0f) {
            (1f + (rng.nextFloat() * 2f - 1f) * pitchJitter).coerceIn(0.5f, 2.0f)
        } else {
            1f
        }
        backend.playSound(name, volume, pitch, pan.coerceIn(-1f, 1f))
    }

    private fun addTrauma(amount: Float) {
        if (!reducedMotion) {
            trauma = (trauma + amount).coerceAtMost(1f)
        }
    }

    private fun vibrate(ms: Int) {
        if (hapticsEnabled) {
            backend.vibrate(ms)
        }
    }

    fun dispose() {
        pendingLifeLostTimer = -1f
        loadedSounds.clear()
        backend.dispose()
    }

    companion object {
        val REQUIRED_SFX_NAMES: List<String> = listOf(
            "pour",
            "slide",
            "catch_mug",
            "gulp",
            "door_exit",
            "shatter",
            "shatter_2",
            "shatter_3",
            "tip",
            "show_fanfare",
            "stage_clear",
            "extra_life",
            "life_lost",
            "game_over",
            "bonus_swap",
            "soda_fizz",
            "ui_click",
        )

        val SHATTER_VARIANTS: List<String> = listOf("shatter", "shatter_2", "shatter_3")

        const val SHATTER_TO_LIFE_LOST_DELAY_SEC: Float = 0.38f

        fun laneXToPan(x: Float): Float = (x.coerceIn(0f, 1f) * 2f - 1f) * 0.45f
    }
}

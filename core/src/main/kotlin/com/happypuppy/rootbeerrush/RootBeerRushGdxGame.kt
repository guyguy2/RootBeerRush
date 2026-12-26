package com.happypuppy.rootbeerrush

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.utils.viewport.ExtendViewport
import com.happypuppy.rootbeerrush.audio.TapperAudioController
import com.happypuppy.rootbeerrush.data.GameRepository
import com.happypuppy.rootbeerrush.data.GameSettings
import com.happypuppy.rootbeerrush.data.HighScorePersistenceTracker
import com.happypuppy.rootbeerrush.input.TapperInputController
import com.happypuppy.rootbeerrush.render.PerspectiveMapper
import com.happypuppy.rootbeerrush.render.TapperRenderer
import com.happypuppy.rootbeerrush.render.TapperSprites
import com.happypuppy.rootbeerrush.sim.GamePhase
import com.happypuppy.rootbeerrush.sim.TapperEngine
import com.happypuppy.rootbeerrush.sim.TapperEvent
import com.happypuppy.rootbeerrush.sim.TapperHudSnapshot
import com.happypuppy.rootbeerrush.sim.TapperSimulation
import com.happypuppy.rootbeerrush.ui.ActiveSheet
import com.happypuppy.rootbeerrush.ui.AppBuildInfo
import com.happypuppy.rootbeerrush.ui.GameUiPalette
import com.happypuppy.rootbeerrush.ui.SafeInsets
import com.happypuppy.rootbeerrush.ui.StartupSplashController
import com.happypuppy.rootbeerrush.ui.TapperHudAndModals

class RootBeerRushGdxGame(
    private val buildInfo: AppBuildInfo,
    private val onRateApp: () -> Unit = {},
    private val onOpenPrivacyPolicy: () -> Unit = {},
    private val onFirstFrameRendered: () -> Unit = {},
    private val safeInsetsPxProvider: ((SafeInsets) -> Unit)? = null,
    private val onHapticTap: ((Int) -> Unit)? = null,
) : ApplicationAdapter() {

    private lateinit var camera: OrthographicCamera
    private lateinit var viewport: ExtendViewport
    private lateinit var shapes: ShapeRenderer
    private lateinit var batch: SpriteBatch
    private lateinit var font: BitmapFont
    private lateinit var layout: GlyphLayout

    private lateinit var repository: GameRepository
    private lateinit var highScoreTracker: HighScorePersistenceTracker
    private lateinit var simulation: TapperSimulation
    private lateinit var engine: TapperEngine
    private lateinit var sprites: TapperSprites
    private lateinit var renderer: TapperRenderer
    private lateinit var audio: TapperAudioController
    private lateinit var hudAndModals: TapperHudAndModals
    private lateinit var inputController: TapperInputController

    private val startupSplash = StartupSplashController()
    private val frameEvents = ArrayList<TapperEvent>(16)
    private val shakeOffset = FloatArray(2)
    private val scratchInsets = SafeInsets()
    private val scratchHudSnapshot = TapperHudSnapshot()
    private var visibleLeftX = 0f
    private var visibleBottomY = 0f
    private var lastSafeLeftWorld = -1f
    private var lastSafeRightWorld = -1f
    private var lastSafeTopWorld = -1f
    private var lastSafeBottomWorld = -1f
    @Volatile
    private var safeInsetsDirty = true
    private var systemReducedMotion = buildInfo.systemReducedMotion
    private var firstFrameNotified = false

    fun invalidateSafeInsets() {
        safeInsetsDirty = true
    }

    override fun create() {
        camera = OrthographicCamera()
        viewport = ExtendViewport(PerspectiveMapper.WORLD_W, PerspectiveMapper.WORLD_H, camera)

        shapes = ShapeRenderer()
        batch = SpriteBatch()
        val fontFile = Gdx.files.internal("fonts/arcade_ui.fnt")
        font = if (fontFile.exists()) {
            BitmapFont(fontFile).apply {
                region.texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
                setUseIntegerPositions(false)
                setFixedWidthGlyphs("0123456789")
            }
        } else {
            BitmapFont().apply {
                region.texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
                setUseIntegerPositions(false)
                setFixedWidthGlyphs("0123456789")
            }
        }
        layout = GlyphLayout()

        repository = GameRepository()
        highScoreTracker = HighScorePersistenceTracker(repository)
        val savedSettings = repository.loadSettings()
        systemReducedMotion = buildInfo.systemReducedMotionProvider()

        simulation = TapperSimulation(initialHighScore = highScoreTracker.savedBestScore)
        engine = TapperEngine(simulation)
        sprites = TapperSprites()
        renderer = TapperRenderer(sprites)
        audio = TapperAudioController(onHapticTap = onHapticTap).apply {
            load()
            soundEnabled = savedSettings.soundEnabled
            musicEnabled = savedSettings.musicEnabled
            hapticsEnabled = savedSettings.hapticsEnabled
            reducedMotion = savedSettings.reducedMotion || systemReducedMotion
        }

        hudAndModals = TapperHudAndModals(
            buildInfo = buildInfo,
            onStartGame = {
                inputController.clearActivePointers()
                simulation.startNewGame()
            },
            onResumeGame = {
                inputController.clearActivePointers()
                simulation.resumeGame()
            },
            onPauseGame = {
                inputController.clearActivePointers()
                simulation.pauseGame()
                highScoreTracker.flushIfDirty()
                audio.stopAll()
            },
            onRestartGame = {
                inputController.clearActivePointers()
                highScoreTracker.flushIfDirty()
                simulation.startNewGame()
            },
            onReturnToTitle = {
                inputController.clearActivePointers()
                highScoreTracker.flushIfDirty()
                simulation.returnToTitle()
            },
            onUpdateSettings = { next -> applySettings(next) },
            onResetHighScore = {
                highScoreTracker.resetHighScore()
                simulation.resetHighScore()
            },
            onRateApp = onRateApp,
            onOpenPrivacyPolicy = onOpenPrivacyPolicy,
            onUiClick = { audio.playUiClick() },
        ).apply {
            settings = savedSettings
            systemReducedMotion = this@RootBeerRushGdxGame.systemReducedMotion
        }

        inputController = createInputController()
        applyEdgeToEdgeViewport(Gdx.graphics.width, Gdx.graphics.height)

        Gdx.input.setCatchKey(Input.Keys.BACK, true)
        Gdx.input.inputProcessor = inputController
    }

    private fun createInputController(): TapperInputController =
        TapperInputController(
            viewport = viewport,
            sim = simulation,
            ui = hudAndModals,
            startupSplash = startupSplash,
            onBackPressed = { handleBackNavigation() },
            onSplashSkipped = { audio.playUiClick() },
        ).apply {
            controlMode = hudAndModals.settings.controlMode
        }

    private fun applySettings(next: GameSettings) {
        repository.saveSettings(next)
        audio.soundEnabled = next.soundEnabled
        audio.musicEnabled = next.musicEnabled
        audio.hapticsEnabled = next.hapticsEnabled
        audio.reducedMotion = next.reducedMotion || systemReducedMotion
        inputController.controlMode = next.controlMode
    }

    private fun handleBackNavigation() {
        when (hudAndModals.activeSheet) {
            ActiveSheet.CONFIRM_RESET_BEST, ActiveSheet.ABOUT -> {
                hudAndModals.closeSheet()
                return
            }
            ActiveSheet.SETTINGS -> {
                hudAndModals.closeSheet()
                return
            }
            ActiveSheet.NONE -> Unit
        }
        when (simulation.phase) {
            GamePhase.PLAYING, GamePhase.BONUS_ROUND -> {
                inputController.clearActivePointers()
                simulation.pauseGame()
                highScoreTracker.flushIfDirty()
                audio.stopAll()
            }
            GamePhase.PAUSED -> {
                inputController.clearActivePointers()
                simulation.resumeGame()
            }
            else -> Unit
        }
    }

    private fun applyEdgeToEdgeViewport(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        if (!::viewport.isInitialized || !::camera.isInitialized || !::hudAndModals.isInitialized) return
        viewport.update(width, height, false)
        val extraW = (viewport.worldWidth - PerspectiveMapper.WORLD_W).coerceAtLeast(0f)
        val extraH = (viewport.worldHeight - PerspectiveMapper.WORLD_H).coerceAtLeast(0f)
        visibleLeftX = -extraW * 0.5f
        visibleBottomY = -extraH * 0.5f
        camera.position.set(
            PerspectiveMapper.WORLD_W * 0.5f,
            PerspectiveMapper.WORLD_H * 0.5f,
            0f,
        )
        camera.update()
        applySafeInsets()
    }

    private fun applySafeInsets() {
        if (!::viewport.isInitialized || !::hudAndModals.isInitialized) return
        val w = Gdx.graphics.width.coerceAtLeast(1).toFloat()
        val h = Gdx.graphics.height.coerceAtLeast(1).toFloat()
        val scaleX = viewport.worldWidth / w
        val scaleY = viewport.worldHeight / h
        scratchInsets.set(0f, 0f, 0f, 0f)
        val provider = safeInsetsPxProvider
        val safeLeftWorld: Float
        val safeRightWorld: Float
        val safeTopWorld: Float
        val safeBottomWorld: Float
        if (provider != null) {
            provider(scratchInsets)
            safeLeftWorld = scratchInsets.left * scaleX
            safeRightWorld = scratchInsets.right * scaleX
            safeTopWorld = scratchInsets.top * scaleY
            safeBottomWorld = scratchInsets.bottom * scaleY
        } else {
            safeLeftWorld = Gdx.graphics.safeInsetLeft.toFloat() * scaleX
            safeRightWorld = Gdx.graphics.safeInsetRight.toFloat() * scaleX
            safeTopWorld = Gdx.graphics.safeInsetTop.toFloat() * scaleY
            safeBottomWorld = Gdx.graphics.safeInsetBottom.toFloat() * scaleY
        }
        safeInsetsDirty = false
        if (safeLeftWorld == lastSafeLeftWorld &&
            safeRightWorld == lastSafeRightWorld &&
            safeTopWorld == lastSafeTopWorld &&
            safeBottomWorld == lastSafeBottomWorld
        ) {
            return
        }
        lastSafeLeftWorld = safeLeftWorld
        lastSafeRightWorld = safeRightWorld
        lastSafeTopWorld = safeTopWorld
        lastSafeBottomWorld = safeBottomWorld
        hudAndModals.updateViewportBounds(
            visibleLeftX = visibleLeftX,
            visibleBottomY = visibleBottomY,
            worldW = viewport.worldWidth,
            worldH = viewport.worldHeight,
            safeLeft = safeLeftWorld,
            safeRight = safeRightWorld,
            safeTop = safeTopWorld,
        )
        if (::inputController.isInitialized) {
            inputController.updateViewportBounds(
                visibleLeftX = visibleLeftX,
                visibleBottomY = visibleBottomY,
                worldW = viewport.worldWidth,
                worldH = viewport.worldHeight,
                safeLeft = safeLeftWorld,
                safeRight = safeRightWorld,
                safeBottom = safeBottomWorld,
            )
        }
    }

    override fun resize(width: Int, height: Int) {
        lastSafeLeftWorld = -1f
        safeInsetsDirty = true
        applyEdgeToEdgeViewport(width, height)
    }

    override fun render() {
        if (safeInsetsDirty) {
            applySafeInsets()
        }
        val rawDt = Gdx.graphics.deltaTime.coerceIn(0f, 0.05f)
        val effectiveReducedMotion = hudAndModals.settings.reducedMotion || systemReducedMotion

        if (startupSplash.isActive) {
            startupSplash.step(rawDt, effectiveReducedMotion)
            frameEvents.clear()
        } else {
            if (!hudAndModals.hasModalOpen) {
                engine.update(rawDt)
            }
            frameEvents.clear()
            simulation.drainEvents(frameEvents)
            if (frameEvents.isNotEmpty()) {
                audio.handleEvents(frameEvents)
                renderer.emitFromEvents(frameEvents, effectiveReducedMotion)
            }
        }
        audio.updateMusicForPhase(simulation.phase, hudAndModals.hasModalOpen || startupSplash.isActive)

        highScoreTracker.onFrame(simulation.highScore, simulation.phase)

        if (!startupSplash.isActive) {
            renderer.updateVfx(rawDt, effectiveReducedMotion)
            if (!hudAndModals.hasModalOpen) {
                audio.update(rawDt)
            }
            audio.updateShake(rawDt, shakeOffset)
        }

        camera.position.set(
            PerspectiveMapper.WORLD_W * 0.5f + shakeOffset[0],
            PerspectiveMapper.WORLD_H * 0.5f + shakeOffset[1],
            0f,
        )
        camera.update()

        Gdx.gl.glClearColor(
            GameUiPalette.BG_CANVAS.r,
            GameUiPalette.BG_CANVAS.g,
            GameUiPalette.BG_CANVAS.b,
            1f,
        )
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)

        shapes.projectionMatrix = camera.combined
        batch.projectionMatrix = camera.combined

        if (!startupSplash.isActive || startupSplash.isRevealingUnderlying) {
            renderer.render(
                shapes = shapes,
                batch = batch,
                font = font,
                layout = layout,
                sim = simulation,
                leftX = visibleLeftX,
                bottomY = visibleBottomY,
                worldW = viewport.worldWidth,
                worldH = viewport.worldHeight,
                reducedMotion = effectiveReducedMotion,
            )

            inputController.renderClassicPadOverlay(shapes, batch, font, layout)

            // Reset camera shake before HUD/modals so UI never wobbles
            camera.position.set(PerspectiveMapper.WORLD_W * 0.5f, PerspectiveMapper.WORLD_H * 0.5f, 0f)
            camera.update()
            shapes.projectionMatrix = camera.combined
            batch.projectionMatrix = camera.combined

            hudAndModals.render(shapes, batch, font, layout, simulation.fillHudSnapshot(scratchHudSnapshot))
        }

        if (startupSplash.isActive) {
            camera.position.set(PerspectiveMapper.WORLD_W * 0.5f, PerspectiveMapper.WORLD_H * 0.5f, 0f)
            camera.update()
            shapes.projectionMatrix = camera.combined
            batch.projectionMatrix = camera.combined

            hudAndModals.renderStartupSplash(
                shapes = shapes,
                batch = batch,
                font = font,
                layout = layout,
                backdropAlpha = startupSplash.backdropAlpha,
                contentAlpha = startupSplash.contentAlpha,
                contentScale = startupSplash.contentScale,
                progress = startupSplash.progress,
            )
        }

        if (!firstFrameNotified) {
            firstFrameNotified = true
            onFirstFrameRendered()
        }
    }

    override fun pause() {
        inputController.clearActivePointers()
        if (simulation.phase == GamePhase.PLAYING || simulation.phase == GamePhase.BONUS_ROUND) {
            simulation.pauseGame()
        }
        highScoreTracker.flushIfDirty()
        audio.stopAll()
    }

    override fun resume() {
        systemReducedMotion = buildInfo.systemReducedMotionProvider()
        hudAndModals.systemReducedMotion = systemReducedMotion
        audio.reducedMotion = hudAndModals.settings.reducedMotion || systemReducedMotion
        safeInsetsDirty = true
    }

    override fun dispose() {
        highScoreTracker.flushIfDirty()
        shapes.dispose()
        batch.dispose()
        font.dispose()
        sprites.dispose()
        audio.dispose()
        hudAndModals.dispose()
    }

    companion object {
        fun playStoreMarketUri(packageName: String): String =
            "market://details?id=$packageName"

        fun playStoreWebUrl(packageName: String): String =
            "https://play.google.com/store/apps/details?id=$packageName"

        const val PRIVACY_POLICY_URL: String =
            "https://guyguy2.github.io/RootBeerRush/privacy.html"
    }
}

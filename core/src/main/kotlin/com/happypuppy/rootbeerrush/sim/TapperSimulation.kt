package com.happypuppy.rootbeerrush.sim

import kotlin.math.abs
import kotlin.random.Random

/**
 * Pure-Kotlin Tapper simulation core.
 * Normalized per-bar X coordinate: 0.0f = left swinging door, 1.0f = right keg tap.
 */
class TapperSimulation(
    initialHighScore: Int = 0,
    private val random: Random = Random.Default,
) {
    companion object {
        const val BAR_COUNT = 4
        const val INITIAL_LIVES = 3
        const val MAX_LIVES = 5
        const val POUR_FILL_TIME = 0.14f
        const val QUICK_TAP_MIN_HOLD = 0.035f
        const val FULL_MUG_SPEED = -0.86f
        const val PUSHBACK_SLIDE_SPEED = 0.48f
        const val PATRON_SPAWN_X = 0.06f
        const val EXIT_FADE_DURATION = 0.24f
        const val EXIT_SLIDE_SPEED = 0.22f
        const val BARTENDER_RUN_SPEED = 0.98f
        const val CATCH_RADIUS = 0.095f
        const val PATRON_FAIL_X = 0.94f
        const val SHOW_DURATION_SEC = 4.2f
        const val LIFE_LOST_DELAY_SEC = 1.6f
        const val STAGE_CLEAR_DELAY_SEC = 1.8f
        const val STAGE_CLEAR_BONUS = 1_000
        const val EMPTY_MUG_POINTS = 100
        const val TIP_POINTS = 1_500
        const val BONUS_ROUND_POINTS = 3_000
        const val BONUS_CAN_COUNT = 6
        const val BONUS_SWAP_COUNT = 7
        const val BONUS_INTRO_SEC = 0.65f
        const val BONUS_SHAKE_SEC = 1.35f
        const val BONUS_SWAP_STEP_SEC = 0.34f
        const val BONUS_PICK_TIMEOUT_SEC = 8.5f
        const val BONUS_REVEAL_SEC = 1.85f
    }

    var phase: GamePhase = GamePhase.READY
        private set

    var score: Int = 0
        private set

    var highScore: Int = initialHighScore.coerceAtLeast(0)
        private set

    var isNewBest: Boolean = false
        private set

    var lives: Int = INITIAL_LIVES
        private set

    var stageNumber: Int = 1
        private set

    var stageConfig: StageConfig = VenueCatalog.forStage(1)
        private set

    val bartender: BartenderState = BartenderState()
    val patrons: MutableList<PatronEntity> = mutableListOf()
    val mugs: MutableList<MugEntity> = mutableListOf()
    val tips: MutableList<TipEntity> = mutableListOf()
    val bonusRound: BonusRoundState = BonusRoundState()

    var showTimer: Float = 0f
        private set

    var phaseTimer: Float = 0f
        private set

    var lifeLossReason: LifeLossReason = LifeLossReason.NONE
        private set

    var lifeLossBar: Int = 0
        private set

    var lifeLossX: Float = 0.5f
        private set

    var lastStageBonus: Int = 0
        private set

    private var nextEntityId = 1
    private var patronsSpawned = 0
    private var patronsExited = 0
    private var spawnTimer = 0f
    private var lastSpawnBar = -1
    private var nextExtraLifeScore = 20_000
    private var pourHeldTime = 0f
    private var queuedQuickPourRelease = false
    private var phaseBeforePause: GamePhase = GamePhase.PLAYING
    private val pendingEvents = ArrayList<TapperEvent>(16)

    val patronsRemaining: Int
        get() = (stageConfig.totalPatrons - patronsExited).coerceAtLeast(0)

    fun setHighScore(storedBest: Int) {
        if (storedBest > highScore) {
            highScore = storedBest
        }
    }

    fun resetHighScore() {
        highScore = 0
        isNewBest = false
    }

    fun drainEvents(out: MutableList<TapperEvent>) {
        if (pendingEvents.isEmpty()) return
        out.addAll(pendingEvents)
        pendingEvents.clear()
    }

    fun fillHudSnapshot(out: TapperHudSnapshot): TapperHudSnapshot {
        out.phase = phase
        out.score = score
        out.highScore = highScore
        out.lives = lives
        out.stageNumber = stageNumber
        out.venue = stageConfig.venue
        out.patronsRemaining = patronsRemaining
        out.showTimer = showTimer
        out.lifeLossReason = lifeLossReason
        out.lastStageBonus = lastStageBonus
        out.isNewBest = isNewBest
        return out
    }

    fun hudSnapshot(): TapperHudSnapshot = fillHudSnapshot(TapperHudSnapshot())

    fun startNewGame() {
        score = 0
        isNewBest = false
        lives = INITIAL_LIVES
        nextExtraLifeScore = 20_000
        phaseBeforePause = GamePhase.PLAYING
        loadStage(1, resetPatronsExited = true)
        phase = GamePhase.PLAYING
    }

    fun pauseGame() {
        if (phase == GamePhase.PLAYING || phase == GamePhase.BONUS_ROUND) {
            phaseBeforePause = phase
            bartender.isPouring = false
            bartender.pourProgress = 0f
            bartender.moveDirX = 0f
            bartender.targetLaneX = null
            phase = GamePhase.PAUSED
        }
    }

    fun resumeGame() {
        if (phase == GamePhase.PAUSED) {
            phase = phaseBeforePause
        }
    }

    fun returnToTitle() {
        phaseBeforePause = GamePhase.PLAYING
        loadStage(1, resetPatronsExited = true)
        phase = GamePhase.READY
    }

    fun moveBar(delta: Int) {
        if (phase != GamePhase.PLAYING) return
        val wrapped = ((bartender.barIndex + delta) % BAR_COUNT + BAR_COUNT) % BAR_COUNT
        bartender.barIndex = wrapped
        bartender.x = 1.0f
        bartender.isPouring = false
        bartender.pourProgress = 0f
        bartender.moveDirX = 0f
        bartender.targetLaneX = null
        queuedQuickPourRelease = false
        pourHeldTime = 0f
    }

    fun setRunDirection(dirX: Float) {
        if (phase != GamePhase.PLAYING) return
        val clamped = dirX.coerceIn(-1f, 1f)
        bartender.moveDirX = clamped
        if (abs(clamped) > 0.05f) {
            bartender.targetLaneX = null
            if (bartender.isPouring) {
                bartender.isPouring = false
                bartender.pourProgress = 0f
                queuedQuickPourRelease = false
            }
        }
    }

    fun runToLanePosition(barIndex: Int, targetX: Float) {
        if (phase != GamePhase.PLAYING) return
        val safeBar = barIndex.coerceIn(0, BAR_COUNT - 1)
        if (bartender.barIndex != safeBar) {
            bartender.barIndex = safeBar
            bartender.x = 1.0f
        }
        bartender.isPouring = false
        bartender.pourProgress = 0f
        bartender.moveDirX = 0f
        queuedQuickPourRelease = false
        bartender.targetLaneX = targetX.coerceIn(0.10f, 1.0f)
    }

    /**
     * Quick-Snap to Tap: pressing pour immediately snaps the bartender back to x = 1.0 on the
     * current bar and starts filling a frothy mug.
     */
    fun beginPour() {
        if (phase != GamePhase.PLAYING) return
        bartender.x = 1.0f
        bartender.moveDirX = 0f
        bartender.targetLaneX = null
        if (!bartender.isPouring) {
            bartender.isPouring = true
            bartender.pourProgress = 0f
            pourHeldTime = 0f
            queuedQuickPourRelease = false
            pendingEvents += TapperEvent.PourStart(bartender.barIndex)
        }
    }

    fun jumpToBarAndPour(barIndex: Int) {
        if (phase != GamePhase.PLAYING) return
        val safeBar = barIndex.coerceIn(0, BAR_COUNT - 1)
        bartender.barIndex = safeBar
        bartender.isPouring = false
        beginPour()
    }

    fun releasePour() {
        if (phase != GamePhase.PLAYING || !bartender.isPouring) return
        if (bartender.pourProgress >= 1f || pourHeldTime >= QUICK_TAP_MIN_HOLD) {
            launchFullMug()
        } else {
            // Very quick tap on mobile: finish the tiny fill window then launch automatically.
            queuedQuickPourRelease = true
        }
    }

    fun pickBonusCan(slotIndex: Int): Boolean {
        if (phase != GamePhase.BONUS_ROUND || bonusRound.phase != BonusPhase.PICKING) return false
        val chosen = bonusRound.cans.firstOrNull { it.slotIndex == slotIndex } ?: return false
        bonusRound.pickedSlot = slotIndex
        bonusRound.won = chosen.isUnshaken
        bonusRound.phase = BonusPhase.REVEAL
        bonusRound.phaseTimer = BONUS_REVEAL_SEC
        val pts = if (chosen.isUnshaken) BONUS_ROUND_POINTS else 0
        if (pts > 0) {
            addScore(pts)
        }
        pendingEvents += TapperEvent.BonusResult(chosen.isUnshaken, pts, slotIndex)
        return true
    }

    fun step(dt: Float) {
        if (dt <= 0f) return
        when (phase) {
            GamePhase.PLAYING -> stepPlaying(dt)
            GamePhase.LIFE_LOST -> stepLifeLost(dt)
            GamePhase.STAGE_CLEAR -> stepStageClear(dt)
            GamePhase.BONUS_ROUND -> stepBonusRound(dt)
            GamePhase.READY, GamePhase.PAUSED, GamePhase.GAME_OVER -> Unit
        }
    }

    // --- Test / Debug inspection helpers ---

    internal fun spawnPatronForTest(
        barIndex: Int,
        x: Float,
        state: PatronState = PatronState.ADVANCING,
        speed: Float = stageConfig.patronSpeed,
    ): PatronEntity {
        val patron = PatronEntity(
            id = nextEntityId++,
            barIndex = barIndex.coerceIn(0, BAR_COUNT - 1),
            x = x,
            state = state,
            speed = speed,
        )
        patrons += patron
        return patron
    }

    internal fun spawnTipForTest(barIndex: Int, x: Float): TipEntity {
        val tip = TipEntity(
            id = nextEntityId++,
            barIndex = barIndex.coerceIn(0, BAR_COUNT - 1),
            x = x,
            timeRemaining = 12f,
        )
        tips += tip
        return tip
    }

    internal fun spawnMugForTest(barIndex: Int, x: Float, type: MugType, speed: Float): MugEntity {
        val mug = MugEntity(
            id = nextEntityId++,
            barIndex = barIndex.coerceIn(0, BAR_COUNT - 1),
            x = x,
            type = type,
            speed = speed,
        )
        mugs += mug
        return mug
    }

    internal fun setPatronsExitedForTest(exited: Int, spawned: Int = exited) {
        patronsExited = exited
        patronsSpawned = spawned
    }

    private fun loadStage(stage: Int, resetPatronsExited: Boolean) {
        stageNumber = stage
        stageConfig = VenueCatalog.forStage(stage)
        patrons.clear()
        mugs.clear()
        tips.clear()
        showTimer = 0f
        lifeLossReason = LifeLossReason.NONE
        lastStageBonus = 0
        if (resetPatronsExited) {
            patronsExited = 0
        }
        patronsSpawned = patronsExited
        spawnTimer = 0.35f
        bartender.barIndex = 1
        bartender.x = 1.0f
        bartender.isPouring = false
        bartender.pourProgress = 0f
        bartender.moveDirX = 0f
        bartender.targetLaneX = null
        bartender.flashTimer = 0f
        queuedQuickPourRelease = false
        pourHeldTime = 0f
    }

    private fun stepPlaying(dt: Float) {
        bartender.animTime += dt
        if (bartender.flashTimer > 0f) {
            bartender.flashTimer = (bartender.flashTimer - dt).coerceAtLeast(0f)
        }

        // 1. Bartender pouring & movement
        if (bartender.isPouring) {
            pourHeldTime += dt
            bartender.pourProgress = (bartender.pourProgress + dt / POUR_FILL_TIME).coerceAtMost(1f)
            if (queuedQuickPourRelease && bartender.pourProgress >= 1f) {
                launchFullMug()
            }
        } else {
            val targetX = bartender.targetLaneX
            if (targetX != null) {
                val diff = targetX - bartender.x
                val stepDist = BARTENDER_RUN_SPEED * dt
                if (abs(diff) <= stepDist) {
                    bartender.x = targetX
                    bartender.targetLaneX = null
                } else {
                    bartender.x += if (diff > 0f) stepDist else -stepDist
                }
            } else if (abs(bartender.moveDirX) > 0.05f) {
                bartender.x = (bartender.x + bartender.moveDirX * BARTENDER_RUN_SPEED * dt)
                    .coerceIn(0.10f, 1.0f)
            }
        }

        // 2. Stage show countdown
        if (showTimer > 0f) {
            showTimer = (showTimer - dt).coerceAtLeast(0f)
            if (showTimer <= 0f) {
                for (patron in patrons) {
                    if (patron.state == PatronState.DISTRACTED) {
                        patron.state = PatronState.ADVANCING
                    }
                }
            }
        }

        // 3. Wave spawning
        if (patronsSpawned < stageConfig.totalPatrons) {
            spawnTimer -= dt
            val activeCount = patrons.count { it.state != PatronState.EXITED }
            if (spawnTimer <= 0f && activeCount < stageConfig.maxConcurrentPatrons) {
                spawnWavePatron()
                spawnTimer = stageConfig.spawnIntervalSec * (0.85f + random.nextFloat() * 0.30f)
            }
        }

        // 4. Update tips and collect if bartender reaches one
        val tipIter = tips.iterator()
        while (tipIter.hasNext()) {
            val tip = tipIter.next()
            tip.timeRemaining -= dt
            if (bartender.barIndex == tip.barIndex && abs(bartender.x - tip.x) <= CATCH_RADIUS) {
                tipIter.remove()
                collectTip(tip)
            } else if (tip.timeRemaining <= 0f) {
                tipIter.remove()
            }
        }

        // 5. Update patrons
        val patronIter = patrons.iterator()
        while (patronIter.hasNext()) {
            val p = patronIter.next()
            when (p.state) {
                PatronState.ADVANCING -> {
                    p.x += p.speed * dt
                    p.stridePhase += dt * 7.5f
                    if (p.x >= PATRON_FAIL_X) {
                        triggerLifeLoss(LifeLossReason.PATRON_REACHED_TAP, p.barIndex, p.x)
                        return
                    }
                }
                PatronState.PUSHED_BACK -> {
                    p.x -= PUSHBACK_SLIDE_SPEED * dt
                    if (p.x <= 0.0f) {
                        p.x = 0.0f
                        p.state = PatronState.EXITED
                        p.stateTimer = EXIT_FADE_DURATION
                        patronsExited++
                        val bonus = stageConfig.venue.servePoints
                        addScore(bonus)
                        pendingEvents += TapperEvent.PatronExited(p.barIndex, bonus)
                        maybeDropTip(p.barIndex)
                    } else if (p.x <= p.pushTargetX) {
                        p.x = p.pushTargetX
                        p.state = PatronState.DRINKING
                        p.stateTimer = stageConfig.drinkDurationSec
                    }
                }
                PatronState.DRINKING -> {
                    p.stateTimer -= dt
                    if (p.stateTimer <= 0f) {
                        mugs += MugEntity(
                            id = nextEntityId++,
                            barIndex = p.barIndex,
                            x = (p.x + 0.04f).coerceAtMost(0.92f),
                            type = MugType.EMPTY,
                            speed = stageConfig.emptyMugSpeed,
                        )
                        p.state = if (showTimer > 0f) PatronState.DISTRACTED else PatronState.ADVANCING
                    }
                }
                PatronState.DISTRACTED -> {
                    p.stridePhase += dt * 3.0f
                }
                PatronState.EXITED -> {
                    p.x -= EXIT_SLIDE_SPEED * dt
                    p.stateTimer -= dt
                    if (p.stateTimer <= 0f) {
                        patronIter.remove()
                    }
                }
            }
        }

        // 6. Update mugs and resolve collisions
        val mugIter = mugs.iterator()
        while (mugIter.hasNext()) {
            val mug = mugIter.next()
            mug.x += mug.speed * dt
            if (mug.type == MugType.FULL) {
                val hitTarget = findFrontEligiblePatron(mug.barIndex, mug.x)
                if (hitTarget != null) {
                    mugIter.remove()
                    hitTarget.state = PatronState.PUSHED_BACK
                    hitTarget.pushTargetX = (hitTarget.x - stageConfig.pushbackDist).coerceAtLeast(-0.08f)
                    hitTarget.drinksTaken++
                    val pts = stageConfig.venue.servePoints
                    addScore(pts)
                    pendingEvents += TapperEvent.PatronHit(mug.barIndex, hitTarget.x, pts)
                } else if (mug.x <= 0.0f) {
                    mugIter.remove()
                    pendingEvents += TapperEvent.MugShattered(mug.barIndex, 0.02f)
                    triggerLifeLoss(LifeLossReason.FULL_MUG_SHATTERED, mug.barIndex, 0.02f)
                    return
                }
            } else {
                // EMPTY mug returning right toward tap
                if (bartender.barIndex == mug.barIndex && abs(bartender.x - mug.x) <= CATCH_RADIUS) {
                    mugIter.remove()
                    bartender.flashTimer = 0.25f
                    addScore(EMPTY_MUG_POINTS)
                    pendingEvents += TapperEvent.EmptyMugCaught(mug.barIndex, mug.x, EMPTY_MUG_POINTS)
                } else if (mug.x > 1.02f) {
                    mugIter.remove()
                    pendingEvents += TapperEvent.MugShattered(mug.barIndex, 0.99f)
                    triggerLifeLoss(LifeLossReason.EMPTY_MUG_DROPPED, mug.barIndex, 0.99f)
                    return
                }
            }
        }

        // 7. Check stage completion (all patrons exited AND no empty mugs still sliding)
        val hasReturningEmpty = mugs.any { it.type == MugType.EMPTY }
        if (patronsExited >= stageConfig.totalPatrons && patrons.isEmpty() && !hasReturningEmpty) {
            mugs.clear()
            tips.clear()
            lastStageBonus = STAGE_CLEAR_BONUS + (stageNumber - 1) * 250
            addScore(lastStageBonus)
            phase = GamePhase.STAGE_CLEAR
            phaseTimer = STAGE_CLEAR_DELAY_SEC
            pendingEvents += TapperEvent.StageCleared(stageNumber, lastStageBonus)
        }
    }

    private fun findFrontEligiblePatron(barIndex: Int, mugX: Float): PatronEntity? {
        var best: PatronEntity? = null
        var bestX = Float.NEGATIVE_INFINITY
        for (p in patrons) {
            if (p.barIndex != barIndex) continue
            if (p.state != PatronState.ADVANCING) continue
            if (abs(p.x - mugX) <= 0.055f && p.x > bestX) {
                best = p
                bestX = p.x
            }
        }
        return best
    }

    private fun launchFullMug() {
        bartender.isPouring = false
        bartender.pourProgress = 0f
        queuedQuickPourRelease = false
        pourHeldTime = 0f
        mugs += MugEntity(
            id = nextEntityId++,
            barIndex = bartender.barIndex,
            x = 0.95f,
            type = MugType.FULL,
            speed = FULL_MUG_SPEED,
        )
        pendingEvents += TapperEvent.MugServed(bartender.barIndex, 0.95f)
    }

    private fun spawnWavePatron() {
        // Choose a bar that isn't immediately crowded right at the door
        val candidateBars = (0 until BAR_COUNT).filter { bar ->
            bar != lastSpawnBar && patrons.none { it.barIndex == bar && it.x < 0.16f }
        }.ifEmpty {
            (0 until BAR_COUNT).filter { bar ->
                patrons.none { it.barIndex == bar && it.x < 0.12f }
            }
        }.ifEmpty {
            listOf((lastSpawnBar + 1) % BAR_COUNT)
        }
        val chosenBar = candidateBars[random.nextInt(candidateBars.size)]
        lastSpawnBar = chosenBar
        val speedJitter = 0.92f + random.nextFloat() * 0.18f
        patrons += PatronEntity(
            id = nextEntityId++,
            barIndex = chosenBar,
            x = PATRON_SPAWN_X,
            state = PatronState.ADVANCING,
            speed = stageConfig.patronSpeed * speedJitter,
            stridePhase = random.nextFloat() * 6.28f,
        )
        patronsSpawned++
    }

    private fun maybeDropTip(barIndex: Int) {
        if (tips.any { it.barIndex == barIndex }) return
        if (random.nextFloat() <= stageConfig.tipChance) {
            tips += TipEntity(
                id = nextEntityId++,
                barIndex = barIndex,
                x = 0.34f + random.nextFloat() * 0.36f,
                timeRemaining = 11.0f,
            )
        }
    }

    private fun collectTip(tip: TipEntity) {
        bartender.flashTimer = 0.30f
        addScore(TIP_POINTS)
        pendingEvents += TapperEvent.TipCollected(tip.barIndex, tip.x, TIP_POINTS)
        showTimer = SHOW_DURATION_SEC
        // Distract advancing patrons (roughly half or front-most per lane) so the classic risk applies
        var distractedAny = false
        for (p in patrons) {
            if (p.state == PatronState.ADVANCING) {
                p.state = PatronState.DISTRACTED
                distractedAny = true
            }
        }
        if (distractedAny) {
            pendingEvents += TapperEvent.ShowStarted
        }
    }

    private fun triggerLifeLoss(reason: LifeLossReason, barIndex: Int, x: Float) {
        bartender.isPouring = false
        bartender.pourProgress = 0f
        bartender.moveDirX = 0f
        bartender.targetLaneX = null
        queuedQuickPourRelease = false
        lifeLossReason = reason
        lifeLossBar = barIndex
        lifeLossX = x
        phase = GamePhase.LIFE_LOST
        phaseTimer = LIFE_LOST_DELAY_SEC
        pendingEvents += TapperEvent.LifeLost(reason, barIndex, x)
    }

    private fun stepLifeLost(dt: Float) {
        phaseTimer -= dt
        if (phaseTimer > 0f) return
        lives--
        if (lives <= 0) {
            lives = 0
            phase = GamePhase.GAME_OVER
            pendingEvents += TapperEvent.GameOver
        } else {
            // Preserve cleared patron count; reset active in-flight entities on the lanes
            loadStage(stageNumber, resetPatronsExited = false)
            phase = GamePhase.PLAYING
        }
    }

    private fun stepStageClear(dt: Float) {
        phaseTimer -= dt
        if (phaseTimer > 0f) return
        if (stageConfig.triggersBonusAfter) {
            startBonusRound()
        } else {
            loadStage(stageNumber + 1, resetPatronsExited = true)
            phase = GamePhase.PLAYING
        }
    }

    private fun startBonusRound() {
        val unshakenIndex = random.nextInt(BONUS_CAN_COUNT)
        bonusRound.cans.clear()
        for (i in 0 until BONUS_CAN_COUNT) {
            bonusRound.cans += BonusCan(
                slotIndex = i,
                isUnshaken = (i == unshakenIndex),
                visualX = i.toFloat(),
                visualY = 0f,
                shakePhase = random.nextFloat() * 6.28f,
            )
        }
        bonusRound.swaps.clear()
        for (s in 0 until BONUS_SWAP_COUNT) {
            val a = random.nextInt(BONUS_CAN_COUNT)
            var b = random.nextInt(BONUS_CAN_COUNT - 1)
            if (b >= a) b++
            bonusRound.swaps += BonusSwap(a, b)
        }
        bonusRound.swapIndex = 0
        bonusRound.swapProgress = 0f
        bonusRound.pickedSlot = -1
        bonusRound.won = false
        bonusRound.phase = BonusPhase.INTRO
        bonusRound.phaseTimer = BONUS_INTRO_SEC
        phase = GamePhase.BONUS_ROUND
    }

    private fun stepBonusRound(dt: Float) {
        when (bonusRound.phase) {
            BonusPhase.INTRO -> {
                bonusRound.phaseTimer -= dt
                if (bonusRound.phaseTimer <= 0f) {
                    bonusRound.phase = BonusPhase.SHAKING
                    bonusRound.phaseTimer = BONUS_SHAKE_SEC
                }
            }
            BonusPhase.SHAKING -> {
                bonusRound.phaseTimer -= dt
                for (can in bonusRound.cans) {
                    if (!can.isUnshaken) {
                        can.shakePhase += dt * 36f
                    }
                }
                if (bonusRound.phaseTimer <= 0f) {
                    bonusRound.phase = BonusPhase.SHUFFLING
                    bonusRound.swapIndex = 0
                    bonusRound.swapProgress = 0f
                }
            }
            BonusPhase.SHUFFLING -> {
                val swap = bonusRound.swaps[bonusRound.swapIndex]
                bonusRound.swapProgress += dt / BONUS_SWAP_STEP_SEC
                if (bonusRound.swapProgress >= 1f) {
                    val canA = bonusRound.cans.first { it.slotIndex == swap.slotA }
                    val canB = bonusRound.cans.first { it.slotIndex == swap.slotB }
                    val tmpSlot = canA.slotIndex
                    // Replace with updated slotIndex while preserving can identity & isUnshaken
                    val idxA = bonusRound.cans.indexOf(canA)
                    val idxB = bonusRound.cans.indexOf(canB)
                    bonusRound.cans[idxA] = canA.copy(
                        slotIndex = canB.slotIndex,
                        visualX = canB.slotIndex.toFloat(),
                        visualY = 0f,
                    )
                    bonusRound.cans[idxB] = canB.copy(
                        slotIndex = tmpSlot,
                        visualX = tmpSlot.toFloat(),
                        visualY = 0f,
                    )
                    bonusRound.swapIndex++
                    bonusRound.swapProgress = 0f
                    pendingEvents += TapperEvent.BonusSwapTick
                    if (bonusRound.swapIndex >= bonusRound.swaps.size) {
                        bonusRound.phase = BonusPhase.PICKING
                        bonusRound.phaseTimer = BONUS_PICK_TIMEOUT_SEC
                    }
                } else {
                    val t = bonusRound.swapProgress
                    val arc = kotlin.math.sin(t * Math.PI).toFloat()
                    for (can in bonusRound.cans) {
                        when (can.slotIndex) {
                            swap.slotA -> {
                                can.visualX = lerp(swap.slotA.toFloat(), swap.slotB.toFloat(), t)
                                can.visualY = arc * 0.45f
                            }
                            swap.slotB -> {
                                can.visualX = lerp(swap.slotB.toFloat(), swap.slotA.toFloat(), t)
                                can.visualY = -arc * 0.35f
                            }
                            else -> {
                                can.visualX = can.slotIndex.toFloat()
                                can.visualY = 0f
                            }
                        }
                    }
                }
            }
            BonusPhase.PICKING -> {
                bonusRound.phaseTimer -= dt
                if (bonusRound.phaseTimer <= 0f) {
                    // Timeout counts as picking a shaken can (0 points, no life lost)
                    val fallback = bonusRound.cans.first { !it.isUnshaken }
                    pickBonusCan(fallback.slotIndex)
                }
            }
            BonusPhase.REVEAL -> {
                bonusRound.phaseTimer -= dt
                if (bonusRound.phaseTimer <= 0f) {
                    loadStage(stageNumber + 1, resetPatronsExited = true)
                    phase = GamePhase.PLAYING
                }
            }
        }
    }

    private fun addScore(points: Int) {
        if (points <= 0) return
        score += points
        if (score > highScore) {
            highScore = score
            isNewBest = true
        }
        if (score >= nextExtraLifeScore) {
            if (lives < MAX_LIVES) {
                lives++
                pendingEvents += TapperEvent.ExtraLife
            }
            nextExtraLifeScore = if (nextExtraLifeScore == 20_000) 50_000 else nextExtraLifeScore + 50_000
        }
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}

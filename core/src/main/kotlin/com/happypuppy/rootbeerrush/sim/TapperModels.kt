package com.happypuppy.rootbeerrush.sim

/**
 * Pure-Kotlin game models for Root Beer Rush.
 * Zero Android or libGDX imports so all rules run deterministically on the JVM.
 */
enum class GamePhase {
    READY,
    PLAYING,
    PAUSED,
    LIFE_LOST,
    STAGE_CLEAR,
    BONUS_ROUND,
    GAME_OVER,
}

enum class VenueTheme(
    val displayName: String,
    val servePoints: Int,
    val accentHex: String,
) {
    SALOON("ROOT BEER SALOON", 50, "F59E0B"),
    SPORTS_DINER("VARSITY SODA DINER", 75, "22D3EE"),
    PUNK_CLUB("NEON PUNK CLUB", 100, "EC4899"),
    SPACE_CANTINA("ASTRO CANTINA", 150, "34D399"),
}

enum class ControlMode(val label: String) {
    DIRECT_TOUCH("DIRECT-TOUCH"),
    CLASSIC_PAD("CLASSIC PAD"),
}

enum class LifeLossReason(val message: String) {
    NONE(""),
    PATRON_REACHED_TAP("A PATRON REACHED THE TAP!"),
    FULL_MUG_SHATTERED("MUG SHATTERED AT THE DOOR!"),
    EMPTY_MUG_DROPPED("MISSED A RETURNING MUG!"),
}

enum class PatronState {
    ADVANCING,
    PUSHED_BACK,
    DRINKING,
    DISTRACTED,
    EXITED,
}

enum class MugType {
    FULL,
    EMPTY,
}

enum class BonusPhase {
    INTRO,
    SHAKING,
    SHUFFLING,
    PICKING,
    REVEAL,
}

data class BartenderState(
    var barIndex: Int = 1,
    var x: Float = 1.0f,
    var pourProgress: Float = 0f,
    var isPouring: Boolean = false,
    var moveDirX: Float = 0f,
    var targetLaneX: Float? = null,
    var animTime: Float = 0f,
    var flashTimer: Float = 0f,
)

data class PatronEntity(
    val id: Int,
    val barIndex: Int,
    var x: Float,
    var state: PatronState,
    val speed: Float,
    var stateTimer: Float = 0f,
    var pushTargetX: Float = 0f,
    var drinksTaken: Int = 0,
    var stridePhase: Float = 0f,
)

data class MugEntity(
    val id: Int,
    val barIndex: Int,
    var x: Float,
    val type: MugType,
    val speed: Float,
)

data class TipEntity(
    val id: Int,
    val barIndex: Int,
    val x: Float,
    var timeRemaining: Float,
)

data class BonusCan(
    val slotIndex: Int,
    val isUnshaken: Boolean,
    var visualX: Float,
    var visualY: Float = 0f,
    var shakePhase: Float = 0f,
)

data class BonusSwap(
    val slotA: Int,
    val slotB: Int,
)

data class BonusRoundState(
    var phase: BonusPhase = BonusPhase.INTRO,
    val cans: MutableList<BonusCan> = mutableListOf(),
    val swaps: MutableList<BonusSwap> = mutableListOf(),
    var phaseTimer: Float = 0f,
    var swapIndex: Int = 0,
    var swapProgress: Float = 0f,
    var pickedSlot: Int = -1,
    var won: Boolean = false,
)

sealed interface TapperEvent {
    data class PourStart(val barIndex: Int) : TapperEvent
    data class MugServed(val barIndex: Int, val x: Float) : TapperEvent
    data class PatronHit(val barIndex: Int, val x: Float, val points: Int) : TapperEvent
    data class PatronExited(val barIndex: Int, val points: Int) : TapperEvent
    data class EmptyMugCaught(val barIndex: Int, val x: Float, val points: Int) : TapperEvent
    data class TipCollected(val barIndex: Int, val x: Float, val points: Int) : TapperEvent
    data object ShowStarted : TapperEvent
    data class MugShattered(val barIndex: Int, val x: Float) : TapperEvent
    data class LifeLost(val reason: LifeLossReason, val barIndex: Int, val x: Float) : TapperEvent
    data object ExtraLife : TapperEvent
    data class StageCleared(val stageNumber: Int, val bonusPoints: Int) : TapperEvent
    data object BonusSwapTick : TapperEvent
    data class BonusResult(val won: Boolean, val points: Int, val slotIndex: Int) : TapperEvent
    data object GameOver : TapperEvent
}

data class TapperHudSnapshot(
    var phase: GamePhase = GamePhase.READY,
    var score: Int = 0,
    var highScore: Int = 0,
    var lives: Int = TapperSimulation.INITIAL_LIVES,
    var stageNumber: Int = 1,
    var venue: VenueTheme = VenueTheme.SALOON,
    var patronsRemaining: Int = 0,
    var showTimer: Float = 0f,
    var lifeLossReason: LifeLossReason = LifeLossReason.NONE,
    var lastStageBonus: Int = 0,
    var isNewBest: Boolean = false,
)

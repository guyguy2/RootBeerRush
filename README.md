# Root Beer Rush (Android / libGDX 1.14.2)

A family-friendly 1980s retro-neon soda counter arcade game for Android built in Kotlin with **libGDX 1.14.2** (~4.6 MB R8-minified release APK, 60 FPS, 16 KB ELF page aligned, `targetSdk = 36`).

- **Google Play:** [Root Beer Rush on Google Play](https://play.google.com/store/apps/details?id=com.happypuppy.rootbeerrush)
- **Privacy Policy:** [Privacy Policy](https://guyguy2.github.io/RootBeerRush/privacy.html) (100% offline, zero ads, zero data collected)

## Screenshots

| Title | Gameplay | Paused | Settings | About |
|---|---|---|---|---|
| ![Title](screenshots/title.png) | ![Playing](screenshots/playing.png) | ![Paused](screenshots/paused.png) | ![Settings](screenshots/settings.png) | ![About](screenshots/about.png) |

## Features

- **Authentic 4-Bar Arcade Rules:**
  - **2.5D Trapezoid Perspective:** 4 stacked root beer counters with swinging entry doors on the left and keg taps on the right, plus vertical wrap-around between top and bottom bars.
  - **Pour, Slide & Quick-Snap:** Pull a tap to fill a frothy root beer mug and slide it down the bar; triggering pour from mid-bar snaps the bartender straight back to the tap.
  - **Pushback, Chug & Returning Empties:** Served patrons slide back (or exit out the door if pushed past it), pause to chug, then slide empty mugs back toward the tap for `+100` pts when caught.
  - **Tips & Stage Show Risk-Reward:** Cleared patrons occasionally leave `+1,500` pt tips mid-bar; grabbing a tip launches a background stage show that freezes advancing patrons in place - but distracted patrons will not catch mugs until the show ends.
  - **All Classic Life-Loss Conditions:** Lose a life if a patron reaches the tap end, a full mug shatters at an empty door (or passes distracted patrons), or a returning empty mug falls off uncaught.
- **4 Looping Venues & Bonus Round:**
  - Progress through **Root Beer Saloon** (50 pts), **Varsity Soda Diner** (75 pts), **Neon Punk Club** (100 pts), and **Astro Cantina** (150 pts), with escalating speed and spawn cadence across loops.
  - **Unshaken Can Bonus Round:** Between venue transitions, track the 1 unshaken soda can out of 6 across the trickster's shuffle for `+3,000` pts (zero life penalty on a miss).
- **Mobile-First Dual Controls:**
  - **Direct-Touch (Default):** Tap or hold any of the 4 right-side keg stations to jump and pour; tap or drag along any bar lane to dash out for tips or intercept empty mugs.
  - **Classic Arcade Pad:** Switch in Settings to a left-thumb 4-way D-pad + right-thumb `POUR` button (plus full hardware keyboard support with Arrows/`WASD` + `Space`).
- **Audio, Haptics & Accessibility:**
  - 12 normalized retro arcade `.wav` sound effects (`pour`, `slide`, `catch_mug`, `gulp`, `door_exit`, `shatter`, `tip`, `show_fanfare`, `stage_clear`, `life_lost`, `bonus_swap`, `ui_click`) with cooldown throttling, plus a seamless 135 BPM chiptune ragtime background music loop (`arcade_theme.wav`) with dedicated Sound & Music toggles.
  - Android haptic feedback and Reduced Motion compliance (honoring both system `ANIMATOR_DURATION_SCALE == 0` and the in-game toggle).
  - Auto-pause on background and Android Back key, tabular numerals in the Option A dark-first HUD, and corruption-safe local `Preferences`.

## Architecture

The simulation core is 100% pure Kotlin with zero `android.*` or `com.badlogic.gdx.*` imports, running on a deterministic fixed-timestep (`1/60s`, max 4 substeps) accumulator:

```text
app/src/main/
├── assets/
│   ├── fonts/          # 36px anti-aliased BMFont with fixed-width digits (arcade_ui.fnt + .png)
│   ├── images/         # Happy Puppy Apps brand badge
│   ├── music/          # Looping chiptune ragtime BGM (arcade_theme.wav)
│   ├── sfx/            # 12 normalized retro arcade WAV SFX
│   └── sprites/        # 16-bit venue backdrops, bartender/patron sprites, kegs, doors, mugs, tips, cans
├── res/                # Adaptive vector launcher icon, splash icon, #0B1020 zero-flash styles
└── java/com/happypuppy/rootbeerrush/
    ├── AndroidLauncher.kt            # Splash hold, edge-to-edge dark bars, reduced-motion reader
    ├── RootBeerRushGdxGame.kt        # ApplicationAdapter, ExtendViewport, lifecycle & audio wiring
    ├── sim/                          # Pure-Kotlin simulation (TapperModels, VenueCatalog, TapperSimulation, TapperEngine)
    ├── render/                       # TapperSprites, PerspectiveMapper, VenueArtRenderer, TapperRenderer (pooled VFX)
    ├── input/                        # TapperInputController (Direct-Touch, Classic Pad, Keyboard)
    ├── audio/                        # TapperAudioController (SFX pool, BGM loop, haptics, trauma shake)
    ├── ui/                           # GameUiPrimitives, TapperHudAndModals (HUD, Settings, About)
    └── data/                         # GameRepository (corruption-safe Preferences)
```

## Build & Verify

Requires JDK 17+ (e.g., Android Studio JBR) and Android SDK Platform 36.

```bash
# Run pure-Kotlin unit tests, Android lint, and R8-minified release APK build
JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
  ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
```

### Install & Run on Emulator (`emulator-5564`)

```bash
adb -s emulator-5564 install -r app/build/outputs/apk/release/app-release.apk
adb -s emulator-5564 shell am start -W -n com.happypuppy.rootbeerrush/.AndroidLauncher
```

## Tech Stack

- **Engine:** libGDX `1.14.2`
- **Language:** Kotlin (JVM 17)
- **Android SDK:** `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`
- **Build:** Android Gradle Plugin `9.5.2`, Gradle `9.9.2`, R8 minification + resource shrinking, 16 KB ELF aligned `arm64-v8a` & `x86_64`
- **Testing:** JUnit `4.13.2` (21 JVM simulation & bonus-round unit tests)

## Privacy

Root Beer Rush runs 100% offline, requests no `INTERNET` permission, and contains zero ads, zero accounts, and zero analytics. See the [Privacy Policy](https://guyguy2.github.io/RootBeerRush/privacy.html).

## License

[MIT](LICENSE) - HappyPuppyApps (offline-first, zero ads, zero tracking, zero data collected).

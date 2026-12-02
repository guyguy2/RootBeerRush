# Root Beer Rush - AGENTS.md

Repo-specific contracts for **Root Beer Rush** (`/Users/guy/dev/android/games/root-beer-rush/`). Workspace rules in [../AGENTS.md](../AGENTS.md) and [../../AGENTS.md](../../AGENTS.md) also apply.

## Identity & Toolchain
- **Package ID:** `com.happypuppy.rootbeerrush`
- **Engine:** libGDX `1.14.2` (Kotlin, JVM 17)
- **Android SDK:** `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`
- **Orientation:** `sensorLandscape` (`960 x 540` virtual world via `ExtendViewport`)
- **Emulator Port:** `emulator-5564` (`Pixel_10`, 16 KB ELF image). Never target physical devices or bare `adb`.

## Architecture
- `sim/` - 100% pure Kotlin simulation (`TapperModels.kt`, `VenueCatalog.kt`, `TapperSimulation.kt`, `TapperEngine.kt`). Zero `android.*` or `com.badlogic.gdx.*` imports.
- `render/` - 2.5D trapezoid projection (`PerspectiveMapper.kt`), themed venues (`VenueArtRenderer.kt`), and pooled VFX (`TapperRenderer.kt`).
- `input/` - Multi-touch isolated Direct-Touch & Classic Arcade Pad controls (`TapperInputController.kt`).
- `audio/` - Cooldown-throttled `.ogg` SFX, haptics, and reduced-motion trauma shake (`TapperAudioController.kt`).
- `ui/` & `data/` - HappyPuppyApps Option A dark-first HUD, modals, Settings, About (`GameUiPrimitives.kt`, `TapperHudAndModals.kt`), and corruption-safe `Preferences` (`GameRepository.kt`).

## Build & Verify
```bash
JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
  ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
```

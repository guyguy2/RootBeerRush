# Root Beer Rush - AGENTS.md

Repo-specific contract for **Root Beer Rush**. Workspace rules in [../AGENTS.md](../AGENTS.md) also apply.

## Identity
- **Package ID:** `com.happypuppy.rootbeerrush` (`cicd/apps.json` alias: `rootbeerrush`)
- **Stack:** libGDX (Kotlin, `:core`, `:app` JVM 17, `:ios` MobiVM); `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`; `sensorLandscape` (`ExtendViewport(960f, 540f)`); zero `INTERNET` permission

## Architecture & Invariants
- `sim/` (`TapperModels`, `VenueCatalog`, `TapperSimulation`, `TapperEngine`) MUST have zero `android.*` or `com.badlogic.gdx.*` imports so JVM tests run deterministically.
- `render/` (`PerspectiveMapper`, `VenueArtRenderer`, `TapperRenderer`), `input/` (`TapperInputController`), `audio/` (cooldown-throttled `.wav` SFX via `TapperAudioController`), `ui/` (`GameUiPrimitives`, `TapperHudAndModals`), and `data/` (`GameRepository`).

## Linked CI/CD & Repo
- **GitHub / Privacy / Play:** `https://github.com/guyguy2/RootBeerRush`, `https://guyguy2.github.io/RootBeerRush/privacy.html`, `com.happypuppy.rootbeerrush`.
- **Local CI / Release:** `bash /Users/guy/dev/android/cicd/scripts/local-ci.sh --app rootbeerrush` (see `/Users/guy/dev/android/cicd/AGENTS.md`).

## Build & Verify
See [README.md](README.md) (`emulator-5564` for `Pixel_10`).

## Agent Execution
Follow [../AGENTS.md](../AGENTS.md) (`games/AGENTS.md`) Section 6 for subagents, Rex panes, one-at-a-time prompting, and UI icon-over-text rules.

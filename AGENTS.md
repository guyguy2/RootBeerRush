# Root Beer Rush - AGENTS.md

Repo-specific contract for **Root Beer Rush**. Workspace rules in [../AGENTS.md](../AGENTS.md) also apply.

## Identity
- **Package ID:** `com.happypuppy.rootbeerrush` (`cicd/apps.json` alias: `rootbeerrush`)
- **Stack:** libGDX (Kotlin, JVM 17); `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`; `sensorLandscape` (`ExtendViewport(960f, 540f)`); zero `INTERNET` permission

## Architecture & Invariants
- `sim/` (`TapperModels`, `VenueCatalog`, `TapperSimulation`, `TapperEngine`) MUST have zero `android.*` or `com.badlogic.gdx.*` imports so JVM tests run deterministically.
- `render/` (`PerspectiveMapper`, `VenueArtRenderer`, `TapperRenderer`), `input/` (`TapperInputController`), `audio/` (cooldown-throttled `.wav` SFX via `TapperAudioController`), `ui/` (`GameUiPrimitives`, `TapperHudAndModals`), and `data/` (`GameRepository`).

## Linked CI/CD & Repo
- **GitHub / Privacy / Play:** `https://github.com/guyguy2/RootBeerRush`, `https://guyguy2.github.io/RootBeerRush/privacy.html`, `com.happypuppy.rootbeerrush`.
- **Local CI / Release:** `bash /Users/guy/dev/android/cicd/scripts/local-ci.sh --app rootbeerrush` (see `/Users/guy/dev/android/cicd/AGENTS.md`).

## Build & Verify
See [README.md](README.md) (`emulator-5564` for `Pixel_10`).

## Agent Execution

- Use subagents (`invoke_subagent`, `run_workflow`, `/swarm`) and/or Rex panes running separate `agy` instances (`rex split` / `rex window new ... -- agy -i "..."` or `agy -p "..."`) as needed when parallelism, context isolation, or a live monitorable session makes sense. Skip delegation for trivial edits; isolate concurrent writers via `workspace: "share"` or `git worktree add`, and follow `/Users/guy/dev/android/AGENTS.md` (Section 4) and `android-orchestration`.
- Prompt the user **one decision or action at a time** (multiple choice via `ask_question` when available, with `(Recommended)` first and a brief reason; see `/Users/guy/dev/android/AGENTS.md` Section 5).
- **UI Controls:** Prefer clear, recognizable icons over text labels in buttons, toolbars, and compact controls whenever the meaning is obvious (pair icon-only controls with localized `contentDescription`, tooltips where helpful, and `>= 48.dp` touch targets; keep concise text only when an icon alone would be ambiguous).

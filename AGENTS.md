# SonaScenes — Agent & Developer Guide

This file captures the core architecture constraints, product invariants, and hard-won design/audio decisions for **SonaScenes** so future changes stay faithful to the app's aesthetic and feel.

See [`ARCHITECTURE.md`](ARCHITECTURE.md) for the full technical walkthrough and [`PLAY_STORE_RELEASE.md`](PLAY_STORE_RELEASE.md) for release signing & Google Play steps.

---

## 1. Core Identity & Architecture Constraints

- **App Name, Application ID & Package:** User-facing app name is **SonaScenes** (launcher, media notification pill `"SonaScenes · <Scene>"`, docs). Play Store `applicationId` is `com.travisfinch.sonascenes` (permanent once published); internal Kotlin `namespace` remains `com.soundscapes.app`. Never revert user-facing strings to "Soundscapes" or "SoundScenes".
- **License & Distribution:** Free, ad-free, offline-only app under **Apache 2.0 + Commons Clause v1.0** ([`LICENSE`](LICENSE)). Never add analytics, ad SDKs, or `INTERNET` permission.
- **Target SDK:** Keep `compileSdk = 36` and `targetSdk = 36` (Android 16) for Google Play compliance, with R8 shrinking enabled on `release` builds.
- **100% Procedural (Zero Media Assets):** Do **not** add `.mp3`/`.wav` audio files or `.png`/`.jpg` scene artwork. Every sound is synthesized in real time at 44.1 kHz stereo PCM in `SoundscapeSynthesizer.kt`, and every visual (live canvas, gallery cards, and `256×256` notification artwork) is drawn procedurally.
- **Landscape-Only Visual Experience (`sensorLandscape`):** `MainActivity` locks to `sensorLandscape` in `AndroidManifest.xml` so phones and tablets always present the widescreen panoramic compositions (balanced 4×3 catalog grid, full-bleed `HorizontalPager` player, auto-hiding Liquid Glass HUD, and vertically scrollable dialogs for compact-height landscape phones).

---

## 2. Deliberate Design & Feature Exclusions (Do Not Re-Add)

These were explicitly tried and removed during iterative device testing:

- **No audio spectrum / liquid-wave visualizers:** Felt repetitive on ambient audio and clashed with the calm aesthetic. Keep subtle audio-reactive scene motion driven by `AudioDynamicsAnalyzer` instead.
- **No in-app volume slider or tone-balance control:** Device hardware/system media volume controls loudness. Keep internal engine reference gain locked at `1.0f` (only sleep-timer fade-out and Android audio-focus ducking scale gain).
- **No category/mood tags on catalog cards:** Gallery cards show only the scene artwork, title, active `Blended` badge (when blended), and playing indicator.
- **No preset chips on Sleep Timer:** Both **Sleep Timer** and **Auto-Switch Scene** must use the single shared `DurationIntervalSlider` (`5 min – 2 hr`, 5-minute steps, tick-free smooth track, `5m / 1h / 2h` scale labels, `formatDurationLabel`).
- **No duplicate bottom-left scene title in the player HUD:** The left-aligned top-bar activity pill displays the scene title and active countdowns; all 4 top-bar icon buttons (`GridView`, `TouchApp`, `Schedule`, `Tune`) are grouped on the right.

---

## 3. Per-Scene Visual, Audio & Living Touch Invariants

- **Catalog Grid Order (`Soundscape.all`):** Keep the 9 scenic environments (`Soundscape.scenic`) first and **Soft Noise**, **Dark Noise**, and **Resonance** as the last 3 cards.
- **Scene Uniqueness & Day/Night Balance:**
  - **Forest** & **Winter Wind** are bright **daytime** scenes so the catalog is not dominated by night scenes. Keep Forest trees visually distinct from **Night Train** silhouettes.
  - **`Soundscape.NIGHT`** (`id = "night"`) is titled **Aurora Lullaby**: two-layer shimmering Northern Lights over starry arctic hills with a warm F-major analog-synth lullaby + 6/8 celesta phrases + stereo tape echo (crickets and owl were intentionally removed).
  - **City Night:** Subtle rain-free Cyberpunk skyline (no visual or audio rain) with blinking crimson rooftop aviation beacons and sleek red neon accents alongside cyan/rose highlights, understated traffic whoosh, prominent A-minor 4-chord synth progression (`Am9 → Fmaj7/C → Dm9 → Em7`) + stereo-echo minor melody.
  - **Waterfall:** Sunlit mossy canyon with thick hanging rainforest vines, fern fronds, and glistening wet boulders (**no mist rainbow or flowers** — kept clean and serene). Touch spawns **gold dragonflies with twinkling glitter mist trails** + rising Minnaert water bubbles and crystalline chimes.
  - **Ocean:** Golden-hour sunset coast with gliding seabirds and turquoise swells. Sky touches (`normY < 0.45`) launch **gliding sunset seabirds** + soft distant seabird calls; sea touches (`normY >= 0.45`) paint **connected & curling turquoise-gold bioluminescent tide ribbons** + silky surf swells (**no dolphins** — removed to preserve the minimalist aesthetic).
  - **Thunderstorm:** Touch triggers **pure double-forked lightning bolts + sky flash** and rolling stereo thunder (**no ripple circles or fingertip ring**).
  - **Fireplace:** Taller 3-layer curling vertical flames; audio uses physically modeled **single-sample Dirac wood-fracture impulse clusters** + hollow resin pops + breathy lapping flames (do not replace crackles with filtered noise bursts).
  - **Night Train:** Continuous steel wheel-on-rail roll + heavy low-Q bogie rail joints (**no ~540 Hz horse-hoof clicking**), gain-matched to the other 11 scenes; rich silhouetted sleeper train artwork with subtle ruby-red tail marker lantern, passing trackside crimson railway signal, and occasional ruby signal streaks.
  - **Soft Noise / Dark Noise:** Distinct color palettes (warm champagne-peach vs. obsidian-plum eclipse — never both purple).

---

## 4. Behavioral, Readability & Kid-Safe Contracts

- **Auto-Switch vs. Blending:** Mutually exclusive. Enabling Auto-Switch clears any active secondary blend; selecting a secondary blend disables Auto-Switch.
- **Live Countdowns:** Sleep Timer and Auto-Switch countdowns stay consistent across the top-bar pill, bottom player bar, modal dialog (`Remaining` / `Next Scene In`), gallery top-bar pills, and floating Now Playing dock.
- **Kid-Safe Interactive Touch Mode (`touchPlayMode`):**
  - When **ON**: locks `HorizontalPager` (`userScrollEnabled = false`), locks system `BackHandler`, keeps the screen awake, pauses Auto-Switch, hides the normal HUD, and responds immediately (`0 ms` delay) to simultaneous multi-finger touches/drags.
  - Exiting requires holding the top-right `TouchModeExitPill` for ~1 second (`950 ms`).
  - When **OFF**: normal calm mode (quick tap toggles HUD, horizontal swipe switches scenes, no accidental touch effects).
- **Optional Android App Pinning (`pinScreenEnabled`, session-only, default OFF):** Controlled by the general **Pin Screen** toggle in Display Settings (`SoundControlDialog`), independent of Touch Mode. Toggling ON calls `MainActivity.startLockTask()` to block Home/Recents/app-switching gestures; toggling OFF calls `stopLockTask()`; `MainActivity.onWindowFocusChanged` syncs the switch with `ActivityManager.lockTaskModeState` if the user declines pinning or unpins via an OS gesture.
- **Readability:**
  - All modal sheets (`SleepTimerDialog`, `SoundBlendDialog`, `SoundControlDialog`) use dark smoked-glass `LiquidGlassModalSurface` (~91–94% opaque) for high contrast.
  - `AmbientClockOverlay` uses scene-adaptive dark ink + bright halo shadow on bright scenes (`FOREST`, `WINTER_WIND`, `SOFT_NOISE`, `WATERFALL`) and white ink + dark contrast shadow on darker scenes.
- **Background Playback & Recents:** Foreground `MediaSessionCompat` service renders dynamic `256×256` per-scene artwork (`SoundscapeMediaArtwork.kt`) for system media-pill tinting. Swiping the app away from Recents (`onTaskRemoved`) must cleanly stop playback and dismiss the service.
- **Zero-IPC Touch Bridge:** Living Touch audio impulses travel via lock-free volatile fields + `AtomicLong` in `SoundscapePlaybackBus` (polled every ~23 ms on the audio thread) — never send Android `Intent`s per touch/drag frame.
- **Continuous Canvas Clock:** Always drive `SoundscapeCanvas` from `withFrameNanos` (`elapsedSeconds` + `wrap01`) with `.clipToBounds()` on each pager page to prevent loop jumps and cross-page bleed.

---

## 5. Build, Verification & Known Gotchas

```bash
# Run pure-JVM unit tests and build the debug APK
./gradlew testDebugUnitTest assembleDebug --no-daemon --max-workers=4
```

- **Pure-JVM Tests:** Keep both `SoundscapeSynthesizerTest` (bounded non-clipping stereo audio + touch synthesis across all 12 scenes) and `SoundscapesViewModelTest` (playback, blending, sleep fade, auto-switch, countdowns, and touch lock) green on every change.
- **Kotlin Local Types:** Never declare a local `data class` or local `enum` inside a Kotlin function/composable (use top-level `private` types or a regular local `class`).
- **Coroutines in `runTest`:** `autoSwitchJob` runs an infinite timer loop on `viewModelScope`. Any ViewModel unit test that leaves Auto-Switch running must disable it (`vm.setAutoSwitchEnabled(false)`) or pause playback before exiting `runTest` so `StandardTestDispatcher` does not hang advancing virtual time forever.

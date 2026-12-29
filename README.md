# SonaScenes (Android Tablet)

**SonaScenes** (`com.travisfinch.sonascenes`) is a native Kotlin & Jetpack Compose ambient sound and generative visual experience built for Android tablets.

Every single sound and visual in the app is **100% procedurally generated in real time**—there are **zero bundled `.mp3`/`.wav` audio files** and **zero raster `.png`/`.jpg` artwork assets**. Audio is synthesized sample-by-sample at 44.1 kHz in pure Kotlin, analyzed live for low/high frequency dynamics, and coupled directly into 60 fps Jetpack Compose Canvas scenes.

- **New to Android, Jetpack Compose, or audio DSP?** Start with the **[Architecture & Code Walkthrough (`ARCHITECTURE.md`)](ARCHITECTURE.md)**.
- **Building a release for Google Play?** See **[`PLAY_STORE_RELEASE.md`](PLAY_STORE_RELEASE.md)** and **[`PRIVACY_POLICY.md`](PRIVACY_POLICY.md)**.

---

## Highlights

- **12 Distinct Procedural Environments** (balanced 4×3 tablet landscape grid):
  1. **Fireplace** — Curling 3-layer flames & glowing embers; physically modeled wood-fracture crackles, hollow resin pops, and breathy lapping flames.
  2. **Forest** — Sunlit daytime pine canopy & bounding morning songbirds; directional stereo gusts, fluttering leaves, papery leaf brushes, and warbler calls.
  3. **Aurora Lullaby** — Two-layer shimmering Northern Lights over arctic hills; warm F-major analog-synth lullaby with rocking 6/8 celesta phrases and stereo tape echo.
  4. **Ocean** — Golden-hour sunset coast with gliding seabirds and turquoise swells; dual overlapping randomized surf trains.
  5. **Thunderstorm** — Brooding storm clouds, forked lightning, rain, and wet reflections; calm rain with 3-band tablet-audible rolling thunder.
  6. **Waterfall** — Sunlit mossy rainforest gorge with hanging vines and wet boulders; cavernous plunge roar and rising Minnaert water bubbles.
  7. **Winter Wind** — Crisp daytime alpine peaks and drifting snow; sweeping wind gusts and aeolian whistles.
  8. **City Night** — Subtle rain-free Cyberpunk skyline; A-minor 4-chord analog synth progression (`Am9 → Fmaj7/C → Dm9 → Em7`) and stereo-echo minor melody.
  9. **Night Train** — Starlit countryside seen from a sleeper car; steel wheel-on-rail roll and heavy bogie rail joints.
  10. **Soft Noise** — Champagne silk-mesh veil & pearl orb; velvety warm pink-peach noise.
  11. **Dark Noise** — Obsidian-plum cosmic eclipse & nebula filaments; deep brownian stillness.
  12. **Resonance** — Breathing concentric harmonic rings; D-major-9th singing-bowl drone and struck chimes.
- **Two-Sound Blending** — Layer any second soundscape over your primary scene with a live mix slider and harmonized visual aura.
- **Kid-Safe Interactive Touch Mode** — One-tap top-bar toggle locks the scene (disabling swipe, Back gestures, and Auto-Switch), hides the HUD, and turns every tap or multi-finger drag into instant bespoke visual + stereo acoustic reactions (rising embers, double-forked lightning, gliding seabirds & bioluminescent tide ribbons, gold dragonflies with glitter mist trails, in-key celesta/synth notes, and more). Hold the top-right corner pill for ~1 second to unlock.
- **Auto-Switch Scene & Sleep Timer** — Unified smooth `5 min – 2 hr` sliders, `9 Scenic` vs `All 12` and `In Order` vs `Shuffle` modes, live countdown indicators across the player, gallery, and settings, and a gentle 15-second sleep fade-out.
- **Scene-Adaptive Ambient Clock, Nightstand Mode & Screen Pinning** — Automatically switches between dark and light ink with soft contrast shadows depending on scene brightness, plus optional display dimming, keep-awake, and an on-demand **Pin Screen** switch (Android App Pinning) in Display Settings to lock out Home and app-switching gestures.
- **Background Playback & Rich Media Pill** — Android foreground `MediaSessionCompat` service with dynamically rendered `256×256` per-scene artwork bitmaps, hardware media controls, audio-focus ducking, and clean shutdown when swiped away from Recents.

---

## Tech Stack

| Layer | Technology |
| --- | --- |
| Language | Kotlin (JVM 17) |
| UI Framework | Jetpack Compose + Material 3 + `material3-window-size-class` |
| Graphics | Compose `Canvas` (`DrawScope`, `withFrameNanos`) + Android `Canvas` for notification bitmaps |
| Audio Engine | `android.media.AudioTrack` (44.1 kHz, 16-bit stereo PCM) + pure-Kotlin procedural DSP |
| Background Media | Foreground `Service` + `MediaSessionCompat` + `NotificationCompat.MediaStyle` |
| State Management | `ViewModel` + `StateFlow` (Unidirectional Data Flow) + `SharedPreferences` |
| Testing | JUnit 4 + `kotlinx-coroutines-test` (pure JVM unit tests, no emulator required) |
| Android SDK | `minSdk 26` (Android 8.0), `compileSdk 36` / `targetSdk 36` (Android 16) |

---

## Project Structure

```text
app/src/
├── main/java/com/soundscapes/app/
│   ├── MainActivity.kt                      # Edge-to-edge Activity host, App Pinning & keep-screen-on window flag
│   ├── model/
│   │   └── Soundscape.kt                    # Canonical enum of all 12 scenes, palettes & metadata
│   ├── audio/
│   │   ├── SoundscapeSynthesizer.kt         # Pure-Kotlin real-time DSP engine (all 12 generators + touch audio)
│   │   ├── SoundscapeAudioEngine.kt         # AudioTrack streaming loop, audio focus & lock-free touch polling
│   │   ├── AudioDynamicsAnalyzer.kt         # Real-time low/high envelope extraction for audio-reactive visuals
│   │   ├── PlaybackController.kt            # Controller interface & process-scoped SoundscapePlaybackBus
│   │   ├── SoundscapePlaybackService.kt     # Foreground service, MediaSession, notification pill & Recents stop
│   │   └── SoundscapeMediaArtwork.kt        # Dynamic 256x256 per-scene Bitmap renderer for the system media pill
│   ├── viewmodel/
│   │   └── SoundscapesViewModel.kt          # Immutable UI state, blending, sleep timer, auto-switch & touch lock
│   └── ui/
│       ├── screens/
│       │   ├── SoundscapesApp.kt            # Top-level Crossfade navigation, BackHandler & modal orchestration
│       │   ├── BrowseGalleryScreen.kt       # Adaptive 4x3 tablet gallery & floating Now Playing dock
│       │   └── ImmersivePlayerScreen.kt     # Full-screen HorizontalPager, HUD, multi-touch & Hold-to-Exit pill
│       ├── visuals/
│       │   ├── SoundscapeCanvas.kt          # 60fps generative scene renderers & 12-scene Living Touch overlays
│       │   └── SoundscapeArtwork.kt         # Vector gallery card illustrations matching each live scene
│       ├── components/
│       │   ├── AmbientClockOverlay.kt       # Scene-adaptive ink/shadow clock & countdown formatter
│       │   ├── DurationIntervalSlider.kt    # Shared smooth 5m–2h slider for Sleep & Auto-Switch
│       │   ├── SleepTimerSheet.kt           # Liquid Glass Sleep Timer modal
│       │   ├── SoundBlendSheet.kt           # Liquid Glass Two-Sound Blending modal
│       │   └── SoundControlSheet.kt         # Display Settings & Auto-Switch modal
│       └── theme/
│           ├── GlassSurface.kt              # Liquid Glass cards, dark smoked-glass modals & icon buttons
│           └── Theme.kt                     # Material 3 dark color scheme & typography
└── test/java/com/soundscapes/app/
    ├── SoundscapeSynthesizerTest.kt         # Audio bounds, stereo separation, crossfade, blend & touch DSP tests
    └── SoundscapesViewModelTest.kt          # Playback, blending, sleep fade, auto-switch & touch lock tests
```

---

## Building & Running Locally

### Prerequisites
- **Android Studio** (Ladybug or newer) with **Android SDK 36** and **JDK 17**.

### Open in Android Studio
1. Clone the repository and open the root folder in Android Studio.
2. Let Gradle sync (Android Studio automatically writes `local.properties` with your local `sdk.dir`).
3. Run the `app` configuration on an Android tablet (or tablet emulator in landscape).

### Build & Test from the Command Line
```bash
# Run all pure-JVM unit tests (fast, no emulator needed)
./gradlew testDebugUnitTest

# Build the installable debug APK
./gradlew assembleDebug

# Build the R8-minified Play Store release App Bundle (.aab)
./gradlew bundleRelease
```

---

## License

Licensed under the **Apache License 2.0 with the Commons Clause v1.0** — see [`LICENSE`](LICENSE) for full terms. You are welcome to read, fork, and modify the code for personal or non-commercial use, but selling or monetizing the software (including paid clones or ad-supported redistributions) is prohibited.


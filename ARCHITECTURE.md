# SoundScenes — Architecture & Code Walkthrough

This guide walks through how **SoundScenes** works under the hood, written for software developers who may be new to Android, Jetpack Compose, or real-time audio DSP.

---

## 1. System Architecture at a Glance

SoundScenes uses a clean **Unidirectional Data Flow (UDF)** for UI state paired with a **real-time streaming audio pipeline** that runs in an Android foreground service so audio continues smoothly when the screen turns off or the app is minimized.

```mermaid
flowchart LR
    subgraph UI["Jetpack Compose UI (Main Thread, 60fps)"]
        App["SoundscapesApp"]
        Gallery["BrowseGalleryScreen"]
        Player["ImmersivePlayerScreen"]
        Canvas["SoundscapeCanvas"]
        App --> Gallery
        App --> Player
        Player --> Canvas
    end

    subgraph State["State Layer"]
        VM["SoundscapesViewModel\n(StateFlow<SoundscapesUiState>)"]
        Prefs["SharedPreferences"]
        VM <--> Prefs
    end

    subgraph Bridge["Process-Scoped Lock-Free Bus"]
        Bus["SoundscapePlaybackBus\n• StateFlow<PlaybackState>\n• StateFlow<AudioDynamics>\n• Volatile touch sequence"]
    end

    subgraph Service["Android Foreground Service"]
        Svc["SoundscapePlaybackService\n(MediaSessionCompat + Notification)"]
        Engine["SoundscapeAudioEngine\n(AudioTrack 44.1kHz Thread)"]
        Synth["SoundscapeSynthesizer\n(12 Procedural Generators)"]
        Analyzer["AudioDynamicsAnalyzer\n(Low/High Envelopes)"]
        Svc --> Engine
        Engine --> Synth
        Synth --> Analyzer
    end

    Player -- "user intents & touch (x, y, intensity)" --> VM
    VM -- "commands (Intents / direct bus)" --> Svc
    VM -- "touch impulse (zero-IPC)" --> Bus
    Bus -. "polled every ~23ms" .-> Engine
    Analyzer -- "AudioDynamics" --> Bus
    Svc -- "PlaybackState" --> Bus
    Bus -- "StateFlow" --> VM
    VM -- "uiState + audioDynamics" --> UI
```

### Why split the app into these four layers?
1. **Android Activity lifecycle vs. Audio lifecycle:** An Android `Activity` can be paused, rotated, or backgrounded at any time. Running audio inside a dedicated `Service` (`SoundscapePlaybackService`) keeps playback alive in the background and integrates cleanly with lock-screen media pills and Bluetooth controls.
2. **Testability without an emulator:** `SoundscapesViewModel` depends on the `PlaybackController` and `SoundscapesPreferences` interfaces—not directly on Android `Context` or `AudioTrack`. That lets all 13 unit tests run on a plain JVM in seconds.
3. **Real-time audio thread safety:** Audio hardware expects a fresh buffer every ~23 ms. Blocking the audio thread with locks, Android IPC (`Intent`s), or garbage collection causes audible clicks. `SoundscapePlaybackBus` solves this with lock-free `AtomicLong` + `@Volatile` fields for touch events and pre-allocated primitive arrays inside `SoundscapeSynthesizer`.

---

## 2. Pillar 1 — Zero-Asset Procedural Audio (`audio/`)

**Key files:**
- [`SoundscapeSynthesizer.kt`](app/src/main/java/com/soundscapes/app/audio/SoundscapeSynthesizer.kt)
- [`SoundscapeAudioEngine.kt`](app/src/main/java/com/soundscapes/app/audio/SoundscapeAudioEngine.kt)
- [`AudioDynamicsAnalyzer.kt`](app/src/main/java/com/soundscapes/app/audio/AudioDynamicsAnalyzer.kt)

### How sound gets to the tablet speakers
In `SoundscapeAudioEngine.kt`, a dedicated high-priority thread (`Process.THREAD_PRIORITY_AUDIO`) runs a tight loop:
1. Polls `SoundscapePlaybackBus.currentTouchSequence()` to pick up any new Living Touch events with zero allocation.
2. Calls `synthesizer.renderPcm16(pcmBuffer)` to fill a `ShortArray(2048)` (1,024 interleaved Left/Right stereo frames ≈ **23.2 ms** at 44,100 Hz).
3. Feeds the same buffer into `AudioDynamicsAnalyzer` to measure low-frequency surges and high-frequency transients for the visuals.
4. Writes the PCM buffer to Android's `AudioTrack` in blocking streaming mode (`MODE_STREAM`).

### Core DSP Building Blocks
Rather than looping `.mp3` recordings (which always feel repetitive and bloat APK size), `SoundscapeSynthesizer` builds every environment from mathematical primitives:

| Primitive | What it does | Where it's used |
| --- | --- | --- |
| `PinkNoise` (Paul Kellet filter) | Equal energy per octave (natural, warm rush) | Rain, Ocean foam, Forest breeze, Soft Noise |
| `BrownNoise` (leaky integrator) | Deep low-frequency rumble (`-6 dB/oct`) | Waterfall plunge, Thunder rumble, Dark Noise, Train roll |
| `StateVariableFilter` (Chamberlin SVF) | Real-time resonant Low-Pass / Band-Pass / High-Pass filter | Sweeping wind gusts, surf swells, singing-bowl resonance |
| `OnePoleLowPass` | Ultra-cheap smoothing filter | Taming harsh high frequencies on tablet speakers |
| `StereoTapeEcho` | Ping-pong delay line with warm low-pass feedback | Aurora Lullaby celesta & City Night synth melodies |
| `tanh` Soft Clipper | Smooth analog-style saturation | Guarantees mixed/blended audio never clips harshly past ±32,767 |

### Notable Scene Synthesis Techniques
- **Fireplace (`FireplaceGenerator`):** Real wood crackles aren't filtered noise—they're microscopic wood-fiber fractures lasting < 1 ms. Fireplace injects **single-sample Dirac impulses** through resonant woody filters in organic burst clusters, layered with hollow resin pops and slow breathy convection flames.
- **Ocean (`OceanGenerator`):** Runs two overlapping `WaveVoice` state machines, each with randomized swell duration, foam intensity, stereo pan sweep, and rest cooldown so waves never repeat mechanically.
- **Waterfall (`WaterfallGenerator`):** Models aerated plunge-pool bubbles using **Minnaert resonance**—an upward-chirping sine wave whose frequency rises as the bubble compresses and pops.
- **Aurora Lullaby (`NightGenerator`) & City Night (`CityNightGenerator`):** Full polyphonic soft-synth engines with voice stealing, chord progressions (`Fmaj7` lullaby vs. `Am9 → Fmaj7/C → Dm9 → Em7`), stereo ping-pong tape echo, and touch notes quantized directly to the active chord/scale so every tap sounds musical.
- **Seamless Blending & Crossfading:** `renderPcm16` maintains `activeGenerator`, `previousGenerator` (for ~1.8 s smooth equal-power crossfades when swiping), and `secondaryGenerator` (for continuous two-sound blending) plus a master `playEnvelope` so play/pause never clicks.

---

## 3. Pillar 2 — 60fps Generative Visuals & Audio Coupling (`ui/visuals/`)

**Key files:**
- [`SoundscapeCanvas.kt`](app/src/main/java/com/soundscapes/app/ui/visuals/SoundscapeCanvas.kt)
- [`SoundscapeArtwork.kt`](app/src/main/java/com/soundscapes/app/ui/visuals/SoundscapeArtwork.kt)
- [`SoundscapeMediaArtwork.kt`](app/src/main/java/com/soundscapes/app/audio/SoundscapeMediaArtwork.kt)

### Continuous Frame Clock (Why animations never jump or loop)
Early prototypes used finite Compose `InfiniteTransition` loops, which cause visible jumps when particles wrap around. Instead, `SoundscapeCanvas` drives an unbounded `elapsedSeconds: Double` inside `LaunchedEffect { while (true) { withFrameNanos { ... } } }`:
- When playing, time advances at `1.0x`; when paused, `speedFactor` smoothly eases down to `0.25x` so the scene settles into a gentle slow drift rather than freezing abruptly.
- Particles use a positive modulo helper `wrap01(value: Double)` and deterministic `ParticleSeed` lists so every scene evolves smoothly forever with zero allocations per frame.
- `.clipToBounds()` isolates each `HorizontalPager` page so tall trees, lightning, or clouds never bleed into neighboring scenes during a swipe.

### Audio-Reactive Visuals (Without noisy spectrum bars)
`AudioDynamicsAnalyzer` computes 4 normalized `[0..1]` envelopes from the live PCM stream and publishes them at ~25 Hz:
- `lowEnergy` & `lowSurge` — drives bass-coupled motion (ocean swells, flame height, aurora curtain shimmer, resonance ring expansion).
- `highTransient` — drives sharp moments (fireplace ember sparks, thunderstorm lightning glints, rain ripples).
- `overallBreath` — softly modulates blended secondary color auras.

### Living Touch Visual Layer (`drawSceneTouchOverlay`)
Every touch point dropped on the canvas is stored as an immutable `TouchTrailPoint(normX, normY, createdAtNanos, strength)` and expires smoothly over `2.35s`. A fast deterministic integer hash (`touchHash01(createdAtNanos, index)`) generates consistent per-particle trajectories across frames without storing mutable particle objects—powering rising Fireplace embers, tumbling Forest leaves, double-forked Thunderstorm lightning, Ocean gliding sunset seabirds + connected bioluminescent tide ribbons, and Waterfall darting gold dragonflies with twinkling glitter mist trails.

---

## 4. Pillar 3 — Foreground Media Service & Dynamic Artwork (`audio/`)

**Key files:**
- [`SoundscapePlaybackService.kt`](app/src/main/java/com/soundscapes/app/audio/SoundscapePlaybackService.kt)
- [`PlaybackController.kt`](app/src/main/java/com/soundscapes/app/audio/PlaybackController.kt)

```mermaid
sequenceDiagram
    participant UI as ImmersivePlayerScreen
    participant VM as SoundscapesViewModel
    participant Bus as SoundscapePlaybackBus
    participant Svc as SoundscapePlaybackService
    participant Eng as SoundscapeAudioEngine

    Note over UI,Eng: Standard control path (play / switch / blend)
    UI->>VM: openAndPlaySoundscape(OCEAN)
    VM->>Svc: ContextCompat.startForegroundService(ACTION_PLAY)
    Svc->>Eng: selectSoundscape(OCEAN) + setPlaying(true)
    Svc->>Bus: updateState(OCEAN, isPlaying=true)
    Svc->>Svc: updateNotification(256x256 artwork Bitmap)

    Note over UI,Eng: Low-latency Living Touch path (zero IPC)
    UI->>VM: onSceneTouch(x, y, intensity)
    VM->>Bus: emitTouch(x, y, intensity) [volatile + AtomicLong]
    Eng-->>Bus: polls sequence every ~23ms
    Eng->>Eng: synthesizer.triggerTouch(x, y, intensity)
```

Key Android platform details handled here:
- **Media Pill & Lock Screen:** `MediaSessionCompat` + `MediaStyle` notification registers Play/Pause, Previous, and Next callbacks so tablet lock-screen controls and Bluetooth headphones work out of the box.
- **Dynamic Notification Artwork:** `SoundscapeMediaArtwork.kt` draws a crisp `256×256` vector scene onto an Android `Bitmap` (cached per scene) and attaches it to `METADATA_KEY_ALBUM_ART`, which Android's SystemUI automatically uses to tint the expanded media pill!
- **Audio Focus:** Requests `AUDIOFOCUS_GAIN` with `USAGE_MEDIA`. If another app speaks a navigation prompt (`AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK`), the engine ducks smoothly to 28% volume; if a call or another media player takes over, playback pauses cleanly.
- **Swiped from Recents:** Overriding `onTaskRemoved()` pauses playback, stops the foreground notification, and calls `stopSelf()` so SoundScenes never lingers after the user dismisses it.

---

## 5. Pillar 4 — State, Adaptive UI & Kid-Safe Multi-Touch (`viewmodel/`, `ui/`)

**Key files:**
- [`SoundscapesViewModel.kt`](app/src/main/java/com/soundscapes/app/viewmodel/SoundscapesViewModel.kt)
- [`ImmersivePlayerScreen.kt`](app/src/main/java/com/soundscapes/app/ui/screens/ImmersivePlayerScreen.kt)
- [`BrowseGalleryScreen.kt`](app/src/main/java/com/soundscapes/app/ui/screens/BrowseGalleryScreen.kt)
- [`AmbientClockOverlay.kt`](app/src/main/java/com/soundscapes/app/ui/components/AmbientClockOverlay.kt)

### Immutable State & Timer Coordination
`SoundscapesViewModel` exposes a single `StateFlow<SoundscapesUiState>`. Two coordinated coroutine jobs live inside `viewModelScope`:
- **Sleep Timer (`sleepTimerJob`):** Counts down every second, linearly fades the audio multiplier over the final 15 seconds (`SLEEP_FADE_SECONDS`), then pauses playback and resets gain to `1.0f`.
- **Auto-Switch Scene (`autoSwitchJob`):** Counts down `autoSwitchRemainingSeconds`, automatically disables two-sound blending (and vice versa) so transitions stay clean, pauses while **Interactive Touch Mode** is locked or playback is paused, and cycles either `Soundscape.scenic` (first 9 scenes) or `Soundscape.all` (all 12) in order or shuffled.

### Kid-Safe Multi-Touch Mode (`ImmersivePlayerScreen.kt`)
When `uiState.touchPlayMode` is toggled **OFF** (default Calm Mode):
- `HorizontalPager` swiping works normally and quick taps toggle the auto-hiding Liquid Glass HUD.

When `uiState.touchPlayMode` is toggled **ON**:
- `HorizontalPager(userScrollEnabled = false)` locks the scene horizontally.
- `BackHandler` in `SoundscapesApp.kt` ignores accidental system Back swipes.
- Auto-Switch pauses in `SoundscapesViewModel`.
- A custom `awaitPointerEventScope` tracks every `PointerId` independently in `HashMap`s—so a small child resting one hand on the tablet bezel can freely tap and paint with multiple fingers on the other hand with **0 ms delay**.
- Exiting requires pressing and holding `TouchModeExitPill` in the top-right corner for `950 ms` while its circular progress arc fills.

### Scene-Adaptive Clock Ink (`AmbientClockOverlay.kt`)
Because scenes range from midnight (`Aurora Lullaby`, `City Night`, `Dark Noise`) to sunlit daytime (`Forest`, `Winter Wind`, `Waterfall`, `Soft Noise`), `clockPaletteFor(soundscape, dimmed)` maps each scene to either dark ink + bright halo shadow or white ink + deep contrast shadow, smoothly interpolating over `420 ms` with `animateColorAsState` as you swipe between scenes.

---

## 6. Suggested Reading Order

If you're exploring the codebase for the first time, this order builds up context naturally from simplest to deepest:

1. [`Soundscape.kt`](app/src/main/java/com/soundscapes/app/model/Soundscape.kt) *(~160 lines)* — The domain model defining all 12 scenes and their color palettes.
2. [`SoundscapesViewModel.kt`](app/src/main/java/com/soundscapes/app/viewmodel/SoundscapesViewModel.kt) *(~440 lines)* — All app state, blending, sleep timer, auto-switch, and touch lock logic.
3. [`SoundscapesApp.kt`](app/src/main/java/com/soundscapes/app/ui/screens/SoundscapesApp.kt) & [`ImmersivePlayerScreen.kt`](app/src/main/java/com/soundscapes/app/ui/screens/ImmersivePlayerScreen.kt) — Navigation, HUD, `HorizontalPager`, and multi-touch gesture handling.
4. [`SoundscapePlaybackService.kt`](app/src/main/java/com/soundscapes/app/audio/SoundscapePlaybackService.kt) & [`SoundscapeAudioEngine.kt`](app/src/main/java/com/soundscapes/app/audio/SoundscapeAudioEngine.kt) — Android foreground service, `MediaSession`, and the real-time `AudioTrack` loop.
5. [`SoundscapeSynthesizer.kt`](app/src/main/java/com/soundscapes/app/audio/SoundscapeSynthesizer.kt) — Dive into whichever scene's DSP generator interests you most (Fireplace, Ocean, Waterfall, and Aurora Lullaby are especially fun reads).
6. [`SoundscapeCanvas.kt`](app/src/main/java/com/soundscapes/app/ui/visuals/SoundscapeCanvas.kt) — The 60 fps generative scene drawers and `drawSceneTouchOverlay` at the bottom of the file.
7. [`SoundscapesViewModelTest.kt`](app/src/test/java/com/soundscapes/app/SoundscapesViewModelTest.kt) & [`SoundscapeSynthesizerTest.kt`](app/src/test/java/com/soundscapes/app/SoundscapeSynthesizerTest.kt) — See how both state and real-time audio synthesis are verified on pure JVM.

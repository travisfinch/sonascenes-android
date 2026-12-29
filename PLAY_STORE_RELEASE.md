# Google Play Store Release Guide — SonaScenes

This checklist walks through signing and publishing **SonaScenes** (`com.travisfinch.sonascenes`) to Google Play as a free, ad-free app.

---

## 1. Generate Your Release Upload Keystore (One-Time, Local Machine Only)

> **Never commit `.jks` files or `keystore.properties` to Git.** Both are already listed in `.gitignore`. Back up your keystore and passwords in a password manager.

Run on your computer:

```bash
keytool -genkeypair -v \
  -keystore sonascenes-upload.jks \
  -alias sonascenes \
  -keyalg RSA -keysize 2048 -validity 10000
```

Create a local `keystore.properties` file in the repository root:

```properties
storeFile=sonascenes-upload.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=sonascenes
keyPassword=YOUR_KEY_PASSWORD
```

*(Alternatively, export `RELEASE_STORE_FILE`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, and `RELEASE_KEY_PASSWORD` as environment variables.)*

---

## 2. Build the Signed Release App Bundle (`.aab`)

Google Play requires an **Android App Bundle (`.aab`)** with `targetSdk = 36` (already configured in `app/build.gradle.kts`, along with R8 code & resource shrinking):

```bash
./gradlew testDebugUnitTest bundleRelease
```

Upload the generated file at:
```text
app/build/outputs/bundle/release/app-release.aab
```

Enable **Play App Signing** in Google Play Console when prompted—Google manages the final distribution key while your local `.jks` acts as the upload key.

---

## 3. Google Play Console Declarations

### Privacy Policy URL
Once the repository is public on GitHub, you can link directly to your Privacy Policy via GitHub Pages or the public GitHub URL for `PRIVACY_POLICY.md`.

### Data Safety Form
- Does your app collect or share any of the required user data types? → **No**
- SonaScenes has no `INTERNET` permission, no ads, and no analytics SDKs.

### Foreground Service Permission Declaration
- **Selected Type:** `Media playback` (`FOREGROUND_SERVICE_MEDIA_PLAYBACK`)
- **Suggested description for reviewers:**
  > SonaScenes synthesizes continuous real-time ambient audio (fireplace, ocean, rain, forest, etc.) for relaxation and sleep. A foreground mediaPlayback service with MediaSession controls is required so audio continues playing seamlessly when the screen turns off or the user switches apps, with Play/Pause/Next/Previous controls in the system media notification.
- **Demo video:** Record a quick 15-second screen capture showing starting a scene, minimizing the app so the `SonaScenes · <Scene>` media pill appears, pausing/skipping from the pill, and swiping the app from Recents to show playback stops cleanly.

### Target Audience & Content Rating
- Complete the **IARC Content Rating** questionnaire (all "No" → Everyone / PEGI 3).
- Set **Target Audience** to general audience (e.g., **13+ / 18+**) unless you intentionally want to opt into Google Play's separate *Designed for Families* review program.

---

## 4. Suggested Store Listing Copy

- **App Name:** `SonaScenes` *(or `SonaScenes: Living Ambience`)*
- **Short Description (≤ 80 chars):**
  > Procedural ambient sounds & 60fps living visuals for Android tablets. Zero ads.
- **Key Highlights to Mention:**
  - 12 procedural audio & visual environments synthesized live on-device (no looping MP3s)
  - Two-sound blending with harmonized visual aura
  - Kid-safe Interactive Touch Mode with locked scene and multi-touch visual + sound reactions
  - Auto-Switch scene timer, gentle 15-second Sleep Timer fade-out, and scene-adaptive Ambient Clock
  - 100% offline, zero ads, zero subscriptions, zero data collection

### Required Graphics
- **App Icon:** `512 × 512` PNG (32-bit) — ready at `store-assets/icon-512x512.png`
- **Feature Graphic:** `1024 × 500` PNG (24-bit RGB) — ready at `store-assets/feature-graphic-1024x500.png`
- **Screenshots:** At least 2 phone screenshots + landscape 10-inch / 7-inch tablet screenshots (Showcase the 4×3 Gallery, Fireplace, Aurora Lullaby, Ocean bioluminescent touch, Waterfall gold dragonflies, and Ambient Clock)

---

## 5. Closed Testing Gate (Personal Play Console Accounts)

For personal Google Play Console accounts created after November 13, 2023:
1. Upload your signed `.aab` to the **Closed testing** track (not Internal testing).
2. Recruit **16–20 testers** (Google requires at least **12 testers opted in continuously for 14 days**, so extra testers protect against someone opting out mid-window).
3. Ask testers to install via the Play opt-in link, try several scenes, and share any feedback.
4. Once the 14-day tracker completes, submit the short **Apply for production** form in Play Console.

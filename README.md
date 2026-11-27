# Arrow Blast

**Arrow Blast** is an original, native Android Kotlin + Jetpack Compose puzzle game where players tap interlocking snake-like arrows in the right sequence so every arrow slides smoothly off the board.

- **Package / Application ID:** `com.yourname.arrowblast`
- **Developer:** Your Name (`you@example.com`)
- **Tech Stack:** Kotlin, Jetpack Compose, Material 3, Custom Canvas, MVVM + `StateFlow`, DataStore Preferences, Atomic JSON Save, Procedural PCM Audio (`AudioTrack`), Unity Ads SDK 4.x (Rewarded only)

## Architecture

- `game/` — `GameModels`, `ShapeLibrary` (69 ASCII templates + procedural mandalas, mirror/rotation symmetry, boss silhouettes), `GreedySolver` (solvability, smart longest-chain hints, DSATUR graph coloring), and deterministic reverse-construction `LevelGenerator` (`GENERATOR_VERSION = 1`).
- `render/` — `GameBoardCanvas` (pinch-to-zoom up to 5x, pan + velocity fling, double-tap reset, long-press guidance ray, 3D glossy tubes + parallax tilt + auto performance mode), `HitDetector`, `ParallaxSensor`, and `CelebrationOverlay` (3 non-repeating "Arrow Burst Finale" styles + boss confetti).
- `audio/` — 100% procedurally synthesized SFX (`SoundSynthesizer`) and 70 BPM calm ambient music pad (`AudioEngine`), zero bundled `.mp3`/`.wav` assets.
- `ads/` — Single-file Unity configuration in `AdConfig.kt`, `AdsManager` interface, and `UnityAdsManager` (debug 3-second test ad preview / release graceful skip when `UNITY_GAME_ID` is placeholder).
- `data/` — `SettingsRepository` (DataStore), `SaveRepository` (atomic JSON persistence), `AppTheme` (8 unlockable themes), `DailyRewardManager` & `DailyReminderScheduler` (optional 6:00 PM notification), and `RivalsManager` (offline simulated challengers).
- `ui/` — `SplashScreen`, `HomeScreen`, `LevelsScreen` (+ hidden 50-level Debug Gallery on long-press of level title), `GameScreen`, `DailyRewardDialog`, `ThemesDialog`, `LeaderboardScreen`, `SettingsScreen`.

## Configuring Unity Rewarded Ads

Open `app/src/main/java/com/yourname/arrowblast/ads/AdConfig.kt`:

1. Set `UNITY_GAME_ID` to your Android Game ID from the Unity Dashboard.
2. Confirm `UNITY_REWARDED_PLACEMENT` (default `"Rewarded_Android"`).
3. Set `UNITY_TEST_MODE = false` before publishing to Google Play.

## Building & Signing Release APK / AAB

> Keep your upload keystore safe and never lose it — Google Play requires the exact same upload key for all future app updates.

1. Generate an upload keystore (if you do not already have one):
   ```bash
   keytool -genkey -v -keystore my-upload-key.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload
   ```
2. Export environment variables for Gradle signing:
   ```bash
   export KEYSTORE_PATH=/path/to/my-upload-key.jks
   export STORE_PASSWORD="your-store-password"
   export KEY_PASSWORD="your-key-password"
   ```
3. Build release bundle & APK (with R8 shrinking enabled):
   ```bash
   gradle :app:bundleRelease :app:assembleRelease
   ```
   Or in Android Studio: **Build > Generate Signed Bundle / APK...** -> **Android App Bundle (.aab)** -> choose `my-upload-key.jks` -> **release**.

## Running Unit Tests

```bash
gradle :app:testDebugUnitTest
```

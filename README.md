# The Theft Crimes : Los City (Android)

Native Android (Kotlin + Jetpack Compose) wrapper and runtime host for **The Theft Crimes : Los City**, preserving the complete offline 3D open-world WebGL game engine, missions, vehicles, weapons, radar/map, radio, and touch controls.

## Architecture

- **Kotlin + Jetpack Compose UI Shell** (`MainActivity`, `LosCityScreens`, `GameViewModel`): Edge-to-edge sticky immersive landscape mode, display cutout support, custom cover-art loading transition, portrait landscape-guard overlay, offline status badge, and error retry state.
- **Offline 3D Engine Host** (`GameWebView`): Hardware-accelerated `WebView` powered by `WebViewAssetLoader` serving the bundled `app/src/main/assets/www/` Three.js game fully offline with zero external server dependency.
- **Native Android Bridge** (`LosCityNativeBridge`): Offline Android `TextToSpeech` fallback for character voice lines, haptic vibration support, `SharedPreferences` storage, and landscape fullscreen control.
- **Custom Branding**: Adaptive neon Vice City launcher icon (`mipmap-*`), bundled `Chakra Petch` and `Plus Jakarta Sans` fonts (`res/font/`), and cover artwork (`res/drawable/los_city_cover.jpg`).

## Build

- Open in Android Studio or run `./gradlew :app:assembleDebug` (JDK 21, Android SDK 36, AGP 9.1.1, Gradle 9.3.1).

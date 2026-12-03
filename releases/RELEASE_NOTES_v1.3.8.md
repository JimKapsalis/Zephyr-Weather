# 🌤️ Zephyr Weather `v1.3.8` (`Build 16`) — Official Release

[![Download APK](https://img.shields.io/badge/⬇_Download-ZephyrWeather.1.3.8.apk-10B981?style=for-the-badge&logo=android&logoColor=white)](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest/download/ZephyrWeather.1.3.8.apk)

**Build 16 (`v1.3.8`)** delivers a major graphics performance overhaul for silky-smooth **60/120fps scrolling**, **GPU-animated weather & navigation icons** across the entire app, an **ultra-transparent frosted-glass floating bottom dock**, and upgraded **Manrope + Inter** atmospheric glassmorphism.

---

## ✨ What's New in `v1.3.8 (Build 16)`

### ⚡ Silky-Smooth 60/120fps Scrolling Engine
- **Zero Per-Frame Skia Shader Allocations**: Rewrote `drawRealisticVolumetricCloud` and `WeatherParticleSystem` (`CLOUDS`, `FOG`, `SNOW`, `SNOW_STORM`) to eliminate per-frame `Brush` and `FloatArray` allocations during active sky animation.
- **Hardware Texture Caching (`CompositingStrategy.Offscreen`)**: Cached the static atmospheric sky gradient, celestial bodies, and 3-layer mountain silhouettes onto an offscreen GPU layer so scrolling `LazyColumn` cards never triggers full-screen sky re-rasterization.
- **Memoized Frosted-Glass Cards**: Cached `RoundedCornerShape`, `BorderStroke`, and gradient `Brush` instances inside `ZephyrGlassCard`, `ZephyrIconBadge`, and `ZephyrTelemetryBar` to eliminate recomposition churn while scrolling.

### 🎞️ Animated Icons Everywhere (Zero-Lag Shared GPU Clock)
- **Every Weather Icon Alive**: Enabled smooth, condition-specific micro-animations (spinning sun corona, falling raindrops, drifting clouds, snow flurries, flashing thunder, twinkling stars) on **every** 10-Day forecast row, 24-Hour hourly pill, Hero card, and Saved City card.
- **Animated Floating Bottom Navigation Bar Icons**: All 4 tabs (**Forecast**, **Radar**, **Cities**, **Settings**) feature bespoke draw-phase GPU motion, spring selection scale, and a soft pulsing halo driven from a single shared `LocalSharedWeatherIconPhase` ticker — **zero extra coroutines and zero recompositions**.

### 🧊 Ultra-Transparent Floating Bottom Navigation Bar & Glass UI
- **Crystal-Clear Translucent Floating Dock**: Lowered the bottom navigation capsule opacity to an ultra-clean translucent dark-glass tint with a delicate top specular sheen and luminous amber-cyan rim so scrolled cards and live sky particles glide visibly behind it.
- **Bundled Greek-Safe Typography & Bento Telemetry**: Paired local `Manrope` display typography with `Inter` body text, directional frosted-glass cards, and precision micro-gauge telemetry bars.

---

## 📦 APK Download & Verification

| File | Version | Build | Min / Target SDK |
| :--- | :---: | :---: | :---: |
| **`ZephyrWeather.1.3.8.apk`** | `v1.3.8` | `Build 16` (`versionCode 16`) | Android 7.0 – 16 (API 24–36) |

- **Direct APK Link**: [`ZephyrWeather.1.3.8.apk`](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest/download/ZephyrWeather.1.3.8.apk)
- **In-App Updater**: Open **Settings → GitHub Releases App Updater** to download and install directly via Android's native `DownloadManager`.

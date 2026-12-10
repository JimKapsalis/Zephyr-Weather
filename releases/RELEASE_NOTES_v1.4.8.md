# 🌤️ Zephyr Weather v1.4.8 (Build 23)

**Dedicated Package ID (`com.jimkapsalis.zephyrweather`) • Ultra-Slim R8 ARM-Only Release APK • Strict `vX.Y.Z` Release Tagging**

---

## 📲 Direct Download

- **[⬇ Download `ZephyrWeather.1.4.8.apk`](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest/download/ZephyrWeather.1.4.8.apk)**
- **Package ID**: `com.jimkapsalis.zephyrweather`
- **Version**: `v1.4.8` (`Build 23` / `versionCode 23`)
- **Architectures**: `arm64-v8a`, `armeabi-v7a` (x86/x86_64 stripped for real Android phones)
- **Android Support**: Android 7.0 – 18+ (API 24+, predictive back, edge-to-edge, 16 KB page-aligned ARM64, adaptive multi-window, no `maxSdkVersion` cap)

> **Upgrade Note**: Because this release migrates away from the template `com.example` ID to the permanent `com.jimkapsalis.zephyrweather` package ID, you can uninstall the older `com.example` preview build after installing `v1.4.8`.

---

## ✨ What's New in v1.4.8 (Build 23)

### 🪪 Permanent App Package ID
- **Migrated to `com.jimkapsalis.zephyrweather`**: Replaced the default template `com.example` application ID and background sync intent action so Zephyr Weather has its own clean, collision-free Android identity permanently.

### 🪶 Ultra-Slim R8 Minified ARM-Only APK
- **R8 Minification & Resource Shrinking**: Release APKs are now built with full R8 code optimization, resource shrinking, and stripped debug logs — cutting the APK from 16+ MB down to a fraction of its previous size.
- **Dropped Unused `x86` / `x86_64` Native Libraries**: Production release builds now ship exclusively for `arm64-v8a` and `armeabi-v7a` Android devices.
- **Compressed WebP Sky Backdrops**: All 7 atmospheric sky backdrops use compact `480×854` WebP (~150 KB total) decoded in `RGB_565` (50% less GPU texture RAM), with the old 1.4 MB fallback satellite photo completely removed.

### 🏷️ Clean, Strict `vX.Y.Z` Release Tagging
- **Automated Tag-to-Version Lock**: GitHub Actions reads `versionName` directly from `app/build.gradle.kts`, enforces strict `vX.Y.Z` semantic tags (`v1.4.8`), and publishes signed minified release APKs automatically so Orion, Obtainium, and GitHub Releases always show the exact matching version.
- **Hardened In-App Updater**: Prioritizes clean `vX.Y.Z` tags over legacy irregular release tags.

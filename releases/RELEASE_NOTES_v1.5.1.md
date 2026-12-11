# 🌤️ Zephyr Weather v1.5.1 (Build 26)

**Package ID**: `com.jimkapsalis.zephyrweather` • **Version**: `v1.5.1` (`versionCode = 26`)

## ✨ Highlights in `v1.5.1`

### 📷 Worldwide Live Cameras & Bulletproof GitHub Release Secret Injection
- **Reliable Live Cameras in GitHub Release APKs**: Hardened GitHub Actions secret injection (`WINDY_WEBCAMS_API_KEY` from Repository Secrets or Variables) before Gradle compilation with uncached `BuildConfig` generation and automatic sanitization of stray whitespace, quotes, or accidental key prefixes.
- **Automatic 1-Minute Live Refresh**: Cameras across Athens, Piraeus, Larissa, suburbs, and any town worldwide refresh silently every 60 seconds while viewing the **Cameras** tab.

### ✨ Silky-Smooth Scrolling, Continuous Weather Animations & Once-Per-Update Changelog
- **Zero-Jank Scrolling Across All 5 Tabs**: Eliminated full-screen Forecast recompositions during scroll transitions, reduced GPU overdraw, and debounced uncached camera card fetches during fast flings.
- **Continuous Weather Animations**: Fixed sky and card weather animations to run smoothly and continuously without freezing after 1–2 cycles.
- **Strict Once-Per-Update "What's New" Dialog**: Changelog popup now appears strictly once after each version upgrade rather than re-opening daily.

## 📦 Release Asset
- **APK**: `ZephyrWeather.1.5.1.apk` (R8-minified, ARM64 + ARMv7)

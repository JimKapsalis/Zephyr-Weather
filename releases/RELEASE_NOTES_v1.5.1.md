# 🌤️ Zephyr Weather v1.5.1 (Build 26)

**Package ID**: `com.jimkapsalis.zephyrweather` • **Version**: `v1.5.1` (`versionCode = 26`)

## ✨ Highlights in `v1.5.1`

### 📷 Worldwide Live Cameras & Bulletproof GitHub Release Secret Injection
- **Live Cameras Ready Out of the Box**: Hardened GitHub Actions secret injection (`WINDY_WEBCAMS_API_KEY` from Repository Secrets or Variables) before Gradle starts with uncached `BuildConfig` generation and automatic sanitization of stray whitespace, quotes, or prefixes.
- **Automatic 1-Minute Live Refresh**: Cameras across Athens, Piraeus, suburbs/communities, Larissa, and any city worldwide (`25 / 75 / 250 km`) refresh silently every 60 seconds while viewing the **Cameras** tab.

### ✨ Silky-Smooth Scrolling, Continuous Weather Animations & Fresh 2-Step Setup
- **Zero-Jank Scrolling Across All 5 Tabs**: Eliminated full-screen Forecast recompositions during scroll transitions, lowered sky GPU overdraw, and debounced uncached camera card fetches during fast flings.
- **Continuous Weather Animations**: Fixed sky and card weather animations to animate continuously and smoothly without freezing after 1–2 cycles.
- **Reworded 2-Step Welcome & Setup Screen**: Refreshed all English & Greek onboarding copy introducing Zephyr Weather, live cameras, radar, alerts, and creator Jim Kapsalis.
- **Strict Once-Per-Update "What's New" Dialog**: Changelog popup now appears strictly once after each version upgrade instead of re-opening daily.

## 📦 Download
- **Direct APK**: [`ZephyrWeather.1.5.1.apk`](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest/download/ZephyrWeather.1.5.1.apk) (R8-minified, ARM64 + ARMv7)

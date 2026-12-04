# 🌤️ Zephyr Weather v1.4.1 (Build 18) — Official Release

[![Download APK](https://img.shields.io/badge/⬇_Download-ZephyrWeather.1.4.1.apk-10B981?style=for-the-badge&logo=android&logoColor=white)](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest/download/ZephyrWeather.1.4.1.apk)

| Package | Version | Build | Android Support |
| :--- | :---: | :---: | :---: |
| **`ZephyrWeather.1.4.1.apk`** | `v1.4.1` | `Build 18` (`versionCode 18`) | Android 7.0 – 16 (API 24–36) |

---

## ✨ What's New in v1.4.1 (Build 18)

### 🌙 Sunset, Solar & Moon Horizon Card
- **Live Moon Arc & True-Phase Lunar Disc**: Tracks both the Sun and Moon along the horizon sky with a custom-rendered Moon Phase disc (New, Crescent, Quarter, Gibbous, Full), live illumination percentage, Full Moon countdown, and **Moonrise / Moonset** times in English & Greek.

### 📈 Live Trend Sparklines & Trend Pills on Cards
- **10-Hour Metric Trends**: Wind, Humidity, UV Index, and Pressure Bento cards now feature smooth 10-hour trend sparklines paired with color-coded **`↑ Rising` / `↓ Falling` / `→ Steady`** pills.
- **10-Day Temperature Trend**: Added a **`↑ Warming` / `↓ Cooling` / `→ Steady`** badge to the 10-Day Forecast header.

### ⚡ 60/120fps Smooth Scrolling & Static Navigation Bar
- **Zero-Lag Scrolling**: Unscaled cached sky textures, zero idle background redraw loops on Radar/Cities/Settings, static fast-path list icons, and no `IntrinsicSize.Max` double-measure passes.
- **Steady Navigation Bar**: Stopped continuous rotation/wobbling on the Settings icon and all bottom navigation bar items.

### 🐛 Bug Fixes
- Fixed Sunset, Solar & Moon Horizon day/night state to follow the live local clock even on cached forecasts.
- Fixed `RainExpectedCard` probability display and current-hour vs upcoming-hour timing labels.
- Improved Bento card trend pill alignment so Greek and compact-screen titles never clip.
- Hardened full-screen sky bitmap decoding (`ARGB_8888`, `inSampleSize = 2`) for fast, reliable startup across all Android devices and emulators.

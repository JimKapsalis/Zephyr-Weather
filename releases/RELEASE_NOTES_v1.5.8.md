# ✨ Zephyr Weather v1.5.8 (Build 30) — Draggable High-Visibility Dock, Solar Countdown & Bug Fixes

**Package ID**: `com.jimkapsalis.zephyrweather` • **Version**: `v1.5.8` (`versionCode = 30`)

## ✨ What's New in `v1.5.8`

- **High-Visibility Draggable Navigation Bar**: Upgraded the floating frosted Liquid Glass bottom dock with stronger sapphire-glass contrast, crisp shadowed labels (easy to read over sunny skies, clouds, radar maps, and cameras), and smooth **1:1 horizontal drag-to-scrub** between sections with haptic detents on every tab.
- **No Flipping or Warping**: Removed all icon rotations (spinning, tilting, and twisting) and pill squash/stretch warping—every icon stays rock-solid upright and crisp with subtle lift & glow feedback.
- **Live Sunshine & Sunrise Countdown**: The **Sunset, Solar & Moon Horizon** card now displays a live, timezone-aware countdown showing how much sunshine is left until sunset during the day or how long until sunrise at night (English & Greek).
- **Cleaner Hero Card**: Removed the weather-model badge from the main hero card so the forecast stays clean and uncluttered while keeping the rain outlook pill whenever rain is expected.
- **Fixed 12-Hour Radar Playback Loop**: Pressing Play on Clouds, Wind Flow, Thermal, or Forecast Rain now advances smoothly through all 12 hours instead of stalling between the first two frames.
- **Eliminated Duplicate Fullscreen Camera Refreshes**: CamerasTabScreen owns the single 60-second API refresh loop while fullscreen mode displays updated frames automatically.
- **Accurate GitHub Updater & Direct Feedback Email**: Removed the stale hardcoded download fallback in Settings, aligned update cadence copy to `6–12h`, resolved the compiler warning in `WeatherViewModel.kt`, and routed in-app feedback directly to email with automatic clipboard fallback.

## 📥 Downloads & Verification

- **Direct APK**: [`ZephyrWeather.1.5.8.apk`](https://github.com/JimKapsalis/Zephyr-Weather/releases/tag/v1.5.8) (R8-minified, ARM64 + ARMv7)
- **SHA-256 Checksum**: Verified automatically via [`ZephyrWeather.1.5.8.apk.sha256`](https://github.com/JimKapsalis/Zephyr-Weather/releases/tag/v1.5.8)

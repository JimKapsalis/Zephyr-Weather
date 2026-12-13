# 🛠️ Zephyr Weather v1.5.6 (Build 28) — Bug Fixes & Live Camera Reliability

**Package ID**: `com.jimkapsalis.zephyrweather` • **Version**: `v1.5.6` (`versionCode = 28`)

## 🐛 Bug Fixes in `v1.5.6`
- **Fixed 2-Hour Camera Time Offset (UTC → Local Time)**: Windy Webcams API v3 returns capture timestamps in raw UTC, which previously appeared 2 hours behind local Greek time. Cameras now convert timestamps to your device's exact local clock and show live relative freshness (e.g. `12:24 • 2m ago` / `12:24 • πριν 2 λ.`), plus the last sync time in the Cameras header.
- **Instant Stale Camera Sync on App Resume**: Returning to Zephyr Weather from the background now immediately refreshes stale camera lists and expired 10-minute Windy image tokens instead of waiting for the next 60-second timer or the 3-minute weather throttle.
- **True 1-Minute Auto-Refresh Across Cards & Fullscreen**: Added explicit `Cache-Control: no-cache` headers on Windy API and snapshot refresh requests, epoch-aware image cache validation, and automatic 60-second Windy token renewal while viewing a camera in fullscreen.
- **No-Flicker Manual & Silent Camera Refreshes**: Fixed a cache edge case where tapping Refresh could keep displaying an older cached frame if Windy returned the same URL; camera cards now cleanly swap to fresh frames without flashing blank placeholders.

## 📦 Download & Install
- **Direct APK**: [`ZephyrWeather.1.5.6.apk`](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest/download/ZephyrWeather.1.5.6.apk) (R8-minified, ARM64 + ARMv7).
- **SHA-256 Checksum**: Verified automatically via [`ZephyrWeather.1.5.6.apk.sha256`](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest/download/ZephyrWeather.1.5.6.apk.sha256).

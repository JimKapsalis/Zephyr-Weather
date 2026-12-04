# 🌤️ Zephyr Weather v1.4.0 (Build 17) — Official Release

[![Download APK](https://img.shields.io/badge/⬇_Download-ZephyrWeather.1.4.0.apk-10B981?style=for-the-badge&logo=android&logoColor=white)](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest/download/ZephyrWeather.1.4.0.apk)

| Package | Version | Build | Android Support |
| :--- | :---: | :---: | :---: |
| **`ZephyrWeather.1.4.0.apk`** | `v1.4.0` | `Build 17` (`versionCode 17`) | Android 7.0 – 16 (API 24–36) |

---

## ✨ What's New in v1.4.0 (Build 17)

### 🗺️ Completely Reworked Live Weather Radar System
- **Full-Width Interactive Radar Map**: Replaced the old circular sonar view with a full-width rounded live map supporting pinch-to-zoom (`1×–4.5×`), pan, double-tap zoom, and quick **Country / Region / City / Town** range presets.
- **Keyless ArcGIS Dark, Satellite & Streets Basemaps**: Switched Dark & Streets layers to crisp, zero-API-key **Esri ArcGIS Dark Gray Canvas + Reference**, **World Imagery Hybrid**, and **World Street Map** tiles — completely eliminating watermarked map tiles.
- **Live RainViewer Doppler Precipitation**: Streams real-time global Doppler precipitation frames capped cleanly at RainViewer's supported zoom level with accurate high-zoom sub-cropping, error-tile filtering, **Play / Pause** animated playback, auto-scrolled active timestamp chips, and animated wind streamlines.
- **Clean, Natural Wording Everywhere**: Reworded all radar controls, map layers (*Precipitation, Wind Flow, Cloud Cover, Temperature*), and forecast descriptions across **English & Greek (Ελληνικά)**.

### 🌧️ New "Rain Expected" Card (Below 24-Hour Forecast)
- **At-a-Glance Rain Timing**: Shows immediately if rain is falling now, the exact hour rain is next expected, or the next upcoming rainy day in the 10-day outlook.
- **6-Hour Rain Chance Strip & One-Tap Radar**: Displays compact hourly precipitation bars (`Now` through `+5h`) plus a direct **`Radar →`** button inside a clean frosted dark-glass card.

### 🌅 Photorealistic Live Sunrise, Sunset & Weather Skies + Moon Horizon
- **Minute-by-Minute Dawn & Dusk Progression**: Real 9:16 sky photography paired with smooth horizon glow transitions that track live sunrise and sunset times throughout the day.
- **Live Moon Phase & Lunar Arc**: Added real-time Moon trajectory on the Sunset & Solar Horizon canvas plus a live Moon Phase disc, illumination %, Full Moon countdown, and **Moonrise / Moonset** times.
- **Live Trend Sparklines & Badges**: Upgraded Wind, Humidity, UV, and Pressure Bento cards with smooth 10-hour trend sparkline curves and color-coded `Rising / Falling / Steady` trend pills, plus a multi-day warming/cooling trend pill on the 10-Day Forecast card.
- **Clean Frosted Dark-Glass Cards**: Distraction-free translucent cards with zero background clutter inside cards and bold, legible `Manrope` + `Inter` numbers.

### ⚡ 60/120fps Smooth Scrolling & Static Navigation Bar
- **Buttery-Smooth Scrolling**: Full-screen sky backdrops are decoded unscaled in cached `RGB_565` GPU memory with offscreen compositing, background particles run only during active rain/snow, scrolling list icons & chips use a zero-allocation static path, and idle 60fps loops on Radar/Cities/Settings are eliminated.
- **Steady Bottom Navigation Bar**: Stopped the Settings icon and all navigation bar icons from rotating or wobbling — icons stay completely still with a clean tap highlight.

### 🔋 Instant Zero-Lag Launch & Battery-Smart Background Sync
- **Frame-1 Live Launch**: Atomic local forecast snapshots display live weather immediately on app open without loading delays.
- **Doze-Friendly Background Updates**: `JobScheduler` flex intervals and Battery Saver cadence control keep forecasts, 5 home-screen widgets, and severe alerts fresh with minimal battery impact.

# 📋 Changelog — Zephyr Weather

All notable changes to **Zephyr Weather** are documented in this file.

---

## [v1.3.8] — Build 16 (Latest Official Release)

### 📦 Release Assets
- **GitHub Releases Asset**: [`ZephyrWeather.1.3.8.apk`](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest/download/ZephyrWeather.1.3.8.apk)
- **Public Assets Bundle**: [`public/assets/ZephyrWeather.1.3.8.apk`](./public/assets/ZephyrWeather.1.3.8.apk)
- **Bundled Release Folder**: [`releases/ZephyrWeather.1.3.8.apk`](./releases/ZephyrWeather.1.3.8.apk)
- **Root APK Bundle**: [`ZephyrWeather.1.3.8.apk`](./ZephyrWeather.1.3.8.apk)

### ⚡ 60/120fps Smooth Scrolling & Rendering Overhaul
- **Zero Per-Frame Skia Shader Allocations**: Replaced per-frame `Brush.radialGradient`, `Brush.verticalGradient`, `Brush.horizontalGradient`, and `floatArrayOf` allocations inside `drawRealisticVolumetricCloud`, `WeatherParticleSystem` (`CLOUDS`, `FOG`, `SNOW`, `SNOW_STORM`), and `AnimatedWeatherStatusIcon` with zero-allocation concentric layered primitives and pre-allocated constant arrays.
- **GPU Offscreen Sky Caching**: Cached static sky gradients, photographic sky layers, celestial bodies, and 3-layer alpine horizons inside `WeatherSkyBackdrop` using `CompositingStrategy.Offscreen` so scrolling `LazyColumn` cards never re-rasterizes the full-screen sky.
- **Memoized Glass Surfaces & Weather Specs**: Cached `RoundedCornerShape`, `BorderStroke`, and gradient `Brush` instances in `ZephyrGlassCard`, `ZephyrIconBadge`, and `ZephyrTelemetryBar`, plus memoized `WmoWeatherMapper.resolve(...)` inside hourly pills, 10-Day rows, and saved city cards.

### 🎞️ Animated Icons & Ultra-Transparent Navigation Bar
- **GPU-Animated Icons Everywhere**: Enabled smooth draw-phase animations with natural per-icon stagger across all 10-Day forecast rows, 24-Hour hourly pills, Hero badges, and Saved City cards driven from one shared `LocalSharedWeatherIconPhase` ticker (0 extra coroutines, 0 recompositions).
- **Animated Bottom Navigation Bar Icons**: Added bespoke GPU motion (floating sun-cloud, scanning radar pulse, drifting city skyline, rotating settings gear), spring selection bounce, and active glow halo for all 4 navigation tabs.
- **Ultra-Transparent Frosted-Glass Floating Dock**: Reduced `ZephyrBottomNavBar` container opacity (`0.28f`) with a delicate specular glass sheen and luminous amber-cyan rim so the live sky and scrolling cards glide clearly underneath.
- **Upgraded Glassmorphism & Local Typography**: Bundled Greek-safe `Manrope` and `Inter` fonts (`res/font/`), refined atmospheric color tokens, and precision Bento telemetry gauge bars.

---

## [v1.3.7] — Build 15

### 📦 Release Assets
- **GitHub Releases Asset**: [`ZephyrWeather.1.3.7.apk`](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest/download/ZephyrWeather.1.3.7.apk)
- **Bundled Release Folder**: [`releases/ZephyrWeather.1.3.7.apk`](./releases/ZephyrWeather.1.3.7.apk)
- **Public Assets Bundle**: [`public/assets/ZephyrWeather.1.3.7.apk`](./public/assets/ZephyrWeather.1.3.7.apk)
- **Root APK Bundle**: [`ZephyrWeather.1.3.7.apk`](./ZephyrWeather.1.3.7.apk)

### 🌦️ Weather Data Accuracy & Cache Integrity
- **Honest Hourly & Daily Precipitation Probabilities**:
  - Removed aggressive probability division (`prob / 5`) on partly cloudy/overcast hours so imminent rain chances remain accurate.
  - Raised precipitation-code promotion thresholds so dry `0.0 mm` cloudy days with modest rain probability are no longer misrepresented as active rain (`WMO 61`).
- **Mountain Elevation Lapse-Rate Parity on Daily Feels Like**:
  - Applied `lapseRateCorrectionC` to `apparentMaxC` and `apparentMinC` in the 10-Day forecast so Feels Like highs/lows match actual elevated-station highs/lows.
- **No Offline Fallback Cache Poisoning**:
  - `fetchWeatherForCity()` now only populates the 5-minute memory cache and updates Room DB when `bundle.isLiveNetwork == true`, allowing instant live retry after brief network drops.
- **Preserved Cached Rain & Day/Night States**:
  - Removed legacy startup & fallback code that overwrote cached rain weather codes (`51–67`, `80–82`) back to Partly Cloudy (`2`), and replaced hardcoded `2026-11-14` fallback timestamps with the live local timezone date.
- **More Reliable Cellular/4G Ensemble Fetching**:
  - Increased parallel Open-Meteo primary (`4.5s`), fallback (`3.0s`), ECMWF IFS secondary (`2.4s`), and Air Quality (`2.0s`) timeouts for higher live-data hit rates without slowing down fast connections.

### 🐛 Bug Fixes, Background Sync & Performance
- **Fixed Home Screen Widget `goAsync()` Race Condition**:
  - Added `syncAndPushWidgetStateSuspend()` with an `8.5s` timeout guard and awaited it inside `onUpdate()` across all 5 `AppWidgetProvider` implementations before calling `pendingResult.finish()`.
- **Reliable Background Weather Sync**:
  - Background `JobScheduler` / `AlarmManager` sync now runs unconditionally (even when severe notifications are off) with `forceRefresh = true` and a 10-minute minimum fetch gap so forecasts & widgets stay up to date.
- **Zero-Lag Startup & No Location Screen Flash**:
  - Prevented `LocationSetupSearchingScreen` from flashing on cold start while Room DB loads saved cities, and disabled continuous icon animation on small forecast list rows for smoother scrolling.
- **Hardened GitHub Releases Updater**:
  - Added `isRemoteSameOrNewer` version protection in `syncLiveGitHubReleaseStats()`, eliminated a stale `ZephyrWeather.1.3.5.apk` update-notification URL, and centralized version constants (`v1.3.7`, `Build 15`, `ZephyrWeather.1.3.7.apk`).
- **Preserved Build 14 Dark-Glass Visual Identity**:
  - Kept the exact top action pills (emerald GPS, cyan EN/ΕΛ, amber °C/°F), translucent dark-glass bottom navigation bar with gold-cyan accent, pure rain percentage badges, and streamlined Forecast tab ending cleanly at **Sunset & Solar Horizon**.

---

## [v1.3.6] — Build 14

### 🚀 Added & Upgraded
- **Native Android `DownloadManager` APK Downloader**:
  - Upgraded `openGitHubReleaseDownload()` to query the live GitHub Releases API, dynamically resolve the `.apk` asset's `browserDownloadUrl`, and enqueue a direct system download to `Downloads` with progress notifications and browser fallback.
- **Strict GPS & Notification Permission Verification (`ON_RESUME`)**:
  - Real-time lifecycle verification for `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, and `POST_NOTIFICATIONS` with live **Granted / Not Granted** indicators.
- **Clean Rain Probability Badges (`%`) & Streamlined Forecast Layout**:
  - Displays pure rain probability percentages next to weather icons and ends the Forecast tab cleanly at the **Sunset & Solar Horizon** card.

---

## [v1.3.5] — Build 13
- Added 5-model NWP forecast selector in Settings:
  - **Multi-Model + Live Radar (Best)** (`1–2 km` smart blend)
  - **ECMWF IFS (European Centre)** (`0.25°` global numerical model)
  - **DWD ICON (German Weather Service)** (`2–7 km` European & mountain microclimate model)
  - **Météo-France AROME / ARPEGE** (`1.3–10 km` Mediterranean convective storm model)
  - **NOAA GFS + HRRR** (`3–13 km` rapid hourly updates)
  - **UK Met Office (UKMO Seamless)** (`1.5–10 km` global & regional model)
- Added horizontal Saved Cities quick-switch pills at the top of the Forecast screen.

---

## [v1.3.1] — Build 12
- Added live Doppler precipitation radar map with satellite hybrid view, interactive zoom (`1×–5×`), and 12-hour timeline playback.
- Added Greek (`Ελληνικά`) and English (`English`) instant in-app localization toggle.
- Added Greek elevation microclimate lapse-rate corrections (`-6.5°C / 1000m`) for mountain villages and islands.

---

## [v1.2.0] — Build 8
- Added interactive 24-Hour Horizon temperature curve with smooth Bezier path rendering and touch scrubbing.
- Added 4-card Environmental Bento Grid (Wind & Gusts, Humidity & Dew Point, UV Radiation, Barometric Pressure & Visibility) and Sunset & Solar Horizon trajectory arc.
- Added 5 Android Home Screen Weather & Clock Widgets.

---

## [v1.0.0] — Build 1
- Initial release of **Zephyr Weather** with Room offline cache, multi-city bookmarking, and Material 3 dark atmospheric glass UI.

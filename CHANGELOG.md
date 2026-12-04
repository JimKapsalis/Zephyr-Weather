# 📋 Changelog — Zephyr Weather

All notable changes to **Zephyr Weather** are documented in this file.

---

## [v1.4.0] — Build 17 (Latest Official Release)

### 📦 Release Assets
- **GitHub Releases Asset**: [`ZephyrWeather.1.4.0.apk`](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest/download/ZephyrWeather.1.4.0.apk)
- **Public Assets Bundle**: [`public/assets/ZephyrWeather.1.4.0.apk`](./public/assets/ZephyrWeather.1.4.0.apk)
- **Bundled Release Folder**: [`releases/ZephyrWeather.1.4.0.apk`](./releases/ZephyrWeather.1.4.0.apk)
- **Root APK Bundle**: [`ZephyrWeather.1.4.0.apk`](./ZephyrWeather.1.4.0.apk)

### 🗺️ Completely Reworked Live Weather Radar System
- **Full-Width Interactive Weather Map**: Replaced the cramped circular sonar UI with a full-width rounded interactive radar map supporting pinch-to-zoom, pan, double-tap zoom, and **Country / Region / City / Town** range presets.
- **Keyless ArcGIS Basemaps (Dark / Satellite / Streets)**: Replaced CartoDB with zero-API-key **ArcGIS World Dark Gray Base + Reference**, **World Imagery Hybrid**, and **World Street Map** tiles for crisp, watermark-free global maps.
- **Live RainViewer Doppler & Animated Playback**: Streams real-time global RainViewer precipitation frames at RainViewer's supported zoom ceiling with accurate sub-cropping for City/Town zoom, error-tile filtering, **Play / Pause** radar animation, auto-scrolled live timestamp chips, and aerodynamic wind flow streamlines.
- **Clean Bilingual Wording**: Reworded all radar layers (*Precipitation / Βροχή*, *Wind Flow / Άνεμος*, *Cloud Cover / Νεφοκάλυψη*, *Temperature / Θερμοκρασία*), controls, and weather labels across English & Greek.

### 🌧️ New "Rain Expected" Card
- **Placed Directly Below the 24-Hour Hourly Forecast**: Highlights active rain, the exact upcoming hour rain is expected, or the next rainy day in the outlook alongside a 6-hour rain chance bar strip and one-tap **`Radar →`** button.

### 🌅 Photorealistic Live Sunrise, Sunset & Weather Skies
- **Real-Time Dawn & Dusk Horizon Glow**: Photorealistic 9:16 sky photography with minute-by-minute sunrise and sunset color progression paired with clean frosted dark-glass cards and zero background clutter inside cards.

---

## [v1.3.8] — Build 16

### 📦 Release Assets
- **GitHub Releases Asset**: [`ZephyrWeather.1.3.8.apk`](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest/download/ZephyrWeather.1.3.8.apk)
- **Public Assets Bundle**: [`public/assets/ZephyrWeather.1.3.8.apk`](./public/assets/ZephyrWeather.1.3.8.apk)
- **Bundled Release Folder**: [`releases/ZephyrWeather.1.3.8.apk`](./releases/ZephyrWeather.1.3.8.apk)
- **Root APK Bundle**: [`ZephyrWeather.1.3.8.apk`](./ZephyrWeather.1.3.8.apk)

### 🔋 Zero-Lag Instant Open & Ultra-Low-Power Background Sync
- **Persistent Full-Bundle Disk Cache (`WeatherBundleDiskCache`)**: Atomically persists full live `CityWeatherBundle` snapshots to app-private storage during both foreground and background syncs so opening Zephyr renders real up-to-date weather on frame 1 with zero startup loading lag or synthetic preview flashes.
- **Doze-Batched Flex `JobScheduler` Sync**: Upgraded background periodic sync to use API 24+ flex intervals (`setPeriodic(interval, flex)`), Battery Saver awareness (`30 min` cadence + battery-not-low constraint), lightweight 2-model background fetches, 30m/2h AQI caching, and tight HTTP/2 socket pooling (`ConnectionPool(4, 30s)`) to slash radio wake battery drain.
- **Zero Main-Thread Disk Stalls**: Converted all `WeatherPreferences` writes to non-blocking `apply()`, guarded legacy DB cleanup with a one-time flag, deferred cold-start network work past opening frames, and throttled GitHub release checks to once every 12 hours.

### 🎯 Precision 4-Model Ensemble & Meteorological Fixes
- **4-Model Parallel Consensus + 15-Minute Nowcast**: Fuses Open-Meteo Best-Match, **ECMWF IFS 0.25°**, **DWD ICON Seamless**, and **NOAA GFS Seamless** with 15-minute live precipitation nowcasting across current, hourly, and 10-day forecasts.
- **Meteorological Accuracy Upgrades**: Added circular wind-direction vector averaging, 3-hour barometric pressure tendency (`Rising ↑` / `Steady →` / `Falling ↓`), corrected wind unit conversions, nighttime `UV = 0` clamping, unbiased cloud-cover & gust consensus, and dew point comfort ratings.

### 💎 Bold Filled Typography, Balanced Hero & 60/120fps Motion
- **Bold, Filled Words & Numbers**: Fixed static font-weight synthesis for bundled `Manrope` and `Inter` fonts and boosted text contrast across Forecast, Bento telemetry cards, Radar, and Cities so every word and number reads solid and crisp.
- **Clean, Balanced Layout**: Refined hero temperature sizing and removed cluttered model tags from the hero card while keeping full multi-model accuracy active under the hood.
- **Zero Per-Frame Skia Shader Allocations & GPU Offscreen Sky Caching**: Locked 60/120fps scrolling with zero per-frame `Brush`/`FloatArray` allocations, `CompositingStrategy.Offscreen` sky caching, memoized glass surfaces, GPU-animated weather & navigation icons, and an ultra-transparent frosted-glass floating dock.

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

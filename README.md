<div align="center">

<img src="./public/assets/app_icon.png" width="128" height="128" alt="Zephyr Weather App Icon" />

# 🌤️ Zephyr Weather

### Live Weather Radar Map, Photorealistic Sky Backdrops & Fast Android Forecasts

[![Download APK](https://img.shields.io/badge/⬇_Download_APK-v1.4.1_(Build_18)-10B981?style=for-the-badge&logo=android&logoColor=white)](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest/download/ZephyrWeather.1.4.1.apk)
[![Total Downloads](https://img.shields.io/github/downloads/JimKapsalis/Zephyr-Weather/total?style=for-the-badge&logo=github&label=Downloads&color=0EA5E9)](https://github.com/JimKapsalis/Zephyr-Weather/releases)
[![Latest Release](https://img.shields.io/github/v/release/JimKapsalis/Zephyr-Weather?style=for-the-badge&logo=tag&label=Release&color=38BDF8)](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest)
[![Build APK](https://img.shields.io/github/actions/workflow/status/JimKapsalis/Zephyr-Weather/build-apk.yml?style=for-the-badge&logo=githubactions&logoColor=white&label=CI%20Build)](https://github.com/JimKapsalis/Zephyr-Weather/actions/workflows/build-apk.yml)

[![Android](https://img.shields.io/badge/Android-7.0%20–%2016%20(API%2024–36)-3DDC84?style=flat-square&logo=android&logoColor=white)](https://developer.android.com/)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.1-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack_Compose-Material_3-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Live Radar](https://img.shields.io/badge/Radar-Live_Doppler_%26_Satellite-0EA5E9?style=flat-square&logo=googleearth&logoColor=white)](#-whats-new-in-v141-build-18)
[![Zero Ads](https://img.shields.io/badge/Privacy-Zero_Ads_%26_No_Tracking-06B6D4?style=flat-square&logo=shield&logoColor=white)](#privacy--permissions)

<p align="center">
  <a href="#-download--install-v141--build-18">Download APK</a> •
  <a href="#-in-app-screenshots">Screenshots</a> •
  <a href="#-whats-new-in-v141-build-18">What's New</a> •
  <a href="#-multi-model-meteorological-engine">Forecast Models</a> •
  <a href="#-home-screen-widgets">Widgets</a> •
  <a href="#-architecture--tech-stack">Architecture</a> •
  <a href="#-build-from-source">Build</a>
</p>

<p align="center">
  <b>Zephyr Weather v1.4.1 (Build 18)</b> is a fast, zero-ad Android weather application crafted with <b>Kotlin</b> and <b>Jetpack Compose (Material 3)</b>.<br/>
  It combines high-accuracy numerical weather models with an interactive Live Weather Radar Map (keyless ArcGIS Satellite/Dark/Streets + RainViewer Doppler), a dedicated <b>Rain Expected</b> card, a <b>Sunset, Solar & Moon Horizon</b> card with live Moon Phase & Moonrise/Moonset, live 10-hour <b>Trend Sparklines</b> on weather cards, photorealistic sunrise/sunset skies, locked 60/120fps scrolling, bilingual <b>English & Greek (Ελληνικά)</b> support, 5 home-screen widgets, and an in-app <b>GitHub Releases APK Updater</b>.
</p>

</div>

---

## 📲 Download & Install (`v1.4.1 • Build 18`)

| Package | Version | Build | Android Support | Direct Download |
| :--- | :---: | :---: | :---: | :---: |
| **`ZephyrWeather.1.4.1.apk`** | `v1.4.1` | `Build 18` (`versionCode 18`) | Android 7.0 – 16 (API 24–36) | [**⬇ Download `ZephyrWeather.1.4.1.apk`**](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest/download/ZephyrWeather.1.4.1.apk) |

- **Official GitHub Releases**: [`https://github.com/JimKapsalis/Zephyr-Weather/releases/latest`](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest)
- **Bundled Repository APK Mirrors**:
  - [`./public/assets/ZephyrWeather.1.4.1.apk`](./public/assets/ZephyrWeather.1.4.1.apk)
  - [`./releases/ZephyrWeather.1.4.1.apk`](./releases/ZephyrWeather.1.4.1.apk)
  - [`./ZephyrWeather.1.4.1.apk`](./ZephyrWeather.1.4.1.apk)
- **In-App Updates**: Open **Settings → GitHub Releases App Updater** inside the app to check for releases and download APKs directly via Android's native `DownloadManager`.

---

## 📸 In-App Screenshots

> Authentic screenshots captured directly from **Zephyr Weather** on Android.

### 1. Live Forecast, 24-Hour Horizon Curve & Solar Horizon
| Live Forecast & 10-Day Outlook | 24-Hour Horizon Curve & Bento Grid | UV, Pressure & Sunset Solar Horizon |
| :---: | :---: | :---: |
| <img src="./public/assets/aistudio/Screenshot_2026-11-28-16-00-59-855_com.example_22412794.jpg" width="265" alt="Live Forecast & 10-Day Outlook" /> | <img src="./public/assets/aistudio/Screenshot_2026-11-28-16-01-04-901_com.example_d505c50a.jpg" width="265" alt="24-Hour Horizon Curve & Bento Cards" /> | <img src="./public/assets/aistudio/Screenshot_2026-11-28-12-49-00-231_com.example_ac65c7f1.jpg" width="265" alt="UV, Pressure & Sunset Solar Horizon" /> |
| *Hero weather card with pure rain probability (`83%`) & expandable 10-Day forecast* | *Interactive 24-Hour Horizon temperature curve, hourly rain % pills & Wind/Humidity cards* | *UV Radiation, Barometric Pressure, Visibility & Sunset Solar Horizon trajectory arc* |

### 2. Settings, Multi-Model NWP Selector & Native GitHub APK Updater
| Language (EN / ΕΛ), GPS & Units | Multi-Model NWP Engine Selector | In-App Feedback & GitHub APK Updater |
| :---: | :---: | :---: |
| <img src="./public/assets/aistudio/Screenshot_2026-11-28-16-01-10-843_com.example_6dc387cc.jpg" width="265" alt="Language, GPS & Units Settings" /> | <img src="./public/assets/aistudio/Screenshot_2026-11-28-16-01-15-161_com.example_0a93aafe.jpg" width="265" alt="Weather Forecast Models" /> | <img src="./public/assets/aistudio/Screenshot_2026-11-28-16-01-18-905_com.example_2b082131.jpg" width="265" alt="Feedback & GitHub Releases App Updater" /> |
| *One-tap English/Greek switch, live GPS station badge & persistent °C/°F units* | *Switch instantly across 6 meteorological model configurations* | *In-App Feedback & native Android `DownloadManager` GitHub Releases updater* |

---

## ✨ What's New in `v1.4.1 (Build 18)`

> Full release history: [`CHANGELOG.md`](./CHANGELOG.md) • [`releases/RELEASE_NOTES_v1.4.1.md`](./releases/RELEASE_NOTES_v1.4.1.md)

### 🗺️ Completely Reworked Live Weather Radar System
- **Keyless ArcGIS Satellite, Dark & Streets Basemaps**: Full-width interactive rounded radar map powered by zero-API-key **Esri ArcGIS World Imagery Hybrid**, **Dark Midnight Street**, and **World Street Map** tiles with pinch-to-zoom, pan, double-tap zoom, and **Country / Region / City / Town** range presets.
- **Live RainViewer Doppler & Animated Playback**: Streams real-time global RainViewer precipitation frames at RainViewer's supported zoom ceiling with accurate sub-cropping, error-tile filtering, **Play / Pause** radar loop, auto-scrolled timestamp chips, and aerodynamic wind flow streamlines.
- **Clean Natural Wording**: Reworded all radar layers (*Precipitation, Wind Flow, Cloud Cover, Temperature*) and forecast controls across English & Greek.

### 🌧️ New "Rain Expected" Card
- **Placed Directly Below the 24-Hour Hourly Forecast**: Highlights active rain, the exact hour rain is next expected, or the next rainy day alongside a 6-hour rain chance strip and one-tap **`Radar →`** button.

### 🌅 Photorealistic Live Sunrise, Sunset & Weather Skies + Moon Horizon
- **Real-Time Dawn & Dusk Progression**: Photorealistic 9:16 sky photography paired with minute-by-minute horizon glow transitions during sunrise and sunset.
- **Live Moon Phase & Lunar Arc**: The Sunset & Solar Horizon card now plots the Moon's live arc along the sky with an accurate Moon Phase disc, illumination %, Full Moon countdown, and **Moonrise / Moonset** times.
- **Live Trend Sparklines & Badges**: Wind, Humidity, UV, and Pressure cards include zero-lag 10-hour trend sparklines and `Rising / Falling / Steady` badges alongside a multi-day temperature trend badge on the 10-Day Forecast card.
- **Clean Frosted-Glass Cards**: Translucent dark-glass cards with zero background clutter inside cards and bold legible `Manrope` + `Inter` numbers.

### ⚡ 60/120fps Smooth Scrolling & Static Navigation Bar
- **Zero-Lag Scrolling**: Cached unscaled `RGB_565` sky textures with offscreen GPU compositing, static zero-allocation list icons and chips, no `IntrinsicSize.Max` double-measure stalls, and zero idle background redraws on Radar, Cities, and Settings.
- **Steady Navigation Bar**: Settings and bottom navigation icons remain completely still with a clean tap highlight.

### 🔋 Instant Zero-Lag Launch & Battery-Smart Background Sync
- **Frame-1 Live Opening**: Atomic on-device forecast snapshots display current conditions instantly on app launch with zero loading stall.
- **Doze-Batched Background Updates**: `JobScheduler` flex intervals, Battery Saver cadence control, and compact HTTP/2 networking keep forecasts, widgets, and alerts fresh with minimal battery drain.

---

## 🌐 Multi-Model Meteorological Engine

Zephyr Weather lets you switch forecast models on the fly and automatically calibrates mountain villages and elevated towns using atmospheric lapse-rate physics (`-6.5 °C / 1,000 m`):

| Forecast Engine | Resolution | Specialty |
| :--- | :---: | :--- |
| **Best Forecast (Auto)** | `1–2 km` smart blend | Combines Open-Meteo Best-Match, **ECMWF IFS 0.25°**, **DWD ICON**, **NOAA GFS**, and live precipitation radar |
| **ECMWF IFS (European Centre)** | `0.25°` global | Gold-standard medium-range European & global synoptic accuracy |
| **DWD ICON (German Weather Service)** | `2–7 km` | High-resolution European terrain & mountain microclimate detail |
| **Météo-France AROME / ARPEGE** | `1.3–10 km` | Mediterranean & Aegean convective storms, sea breezes, and local showers |
| **NOAA GFS + HRRR** | `3–13 km` | Rapid hourly global & North American updates |
| **UK Met Office (UKMO Seamless)** | `1.5–10 km` | High-precision frontal systems and coastal winds |

Additional live telemetry fused into every forecast:
- **Air Quality (US & EU AQI)**: Real-time `PM2.5`, `PM10`, `O₃`, `NO₂`, and `CO`.
- **Live Weather Radar Map**: Keyless Esri ArcGIS Satellite Hybrid, Dark, and Streets tiles paired with real-time RainViewer Doppler precipitation frames, Play/Pause animation, wind flow streamlines, and 12-hour forecast playback.
- **Greek Village & Elevation Registry**: Instant typo-tolerant Greek & Greeklish search (e.g., *Κάτω Παλαιοκαρυά*, *Άνω Παλαιοκαρυά*, *Μέση Παλαιοκαρυά*, islands, and worldwide cities) with accurate station elevation.

---

## 🧩 Home Screen Widgets

Zephyr Weather ships with **5 native Android Home Screen Widgets** backed by reliable `goAsync()` background sync:
1. **Master Clock, Hourly & Daily (`4×3`)** — Live timezone clock, hero temperature, 4-hour strip, and 4-day outlook.
2. **Clock & 5-Hour Forecast Strip (`4×2`)** — Live clock paired with next 5 hours of conditions and temperatures.
3. **5-Day Weather Outlook (`4×2`)** — Live clock, current summary, and 5-day high/low breakdown.
4. **Frosted Glass Time (`2×2`)** — Minimal translucent clock with day period (*Morning / Afternoon / Evening / Night*) and solar day progress bar.
5. **Frosted Glass Weather (`2×2`)** — Translucent temperature, high/low arrows, live US AQI, and cardinal wind pill.

---

## 🔒 Privacy & Permissions

- **Zero Ads & Zero Analytics**: No pop-up ads, no trackers, no third-party telemetry SDKs.
- **Strict Permission Transparency**: Real-time `ON_RESUME` verification for `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` and `POST_NOTIFICATIONS`. Declining or dismissing any system dialog is respected honestly with live **Granted / Not Granted** status indicators in Settings.
- **Local-First Storage**: Saved cities, preferences, and cached forecasts stay 100% on your device via Room & SharedPreferences.

---

## 🏗️ Architecture & Tech Stack

- **UI & Motion**: Jetpack Compose + Material Design 3 + Custom Zero-Allocation Canvas + Shared GPU Animation Clock (`LocalSharedWeatherIconPhase`) + Local `Manrope` / `Inter` Fonts.
- **Architecture**: MVVM with `StateFlow`, `ViewModel`, Repository pattern, and Kotlin Coroutines (`Dispatchers.IO` / `Dispatchers.Default`).
- **Networking**: Retrofit 2 + OkHttp 4 + Moshi KSP codegen (Open-Meteo Forecast, Air Quality, Geocoding, OpenStreetMap Nominatim, GitHub Releases API).
- **Persistence & Sync**: Room (`SavedCityEntity` / `CityDao`) + SharedPreferences (`WeatherPreferences`) + Doze-safe `JobScheduler` / `AlarmManager` background refresh.
- **Testing**: JUnit 4 + Robolectric + `kotlinx-coroutines-test` (`ExampleRobolectricTest`).

---

## 🛠️ Build from Source

```bash
# 1. Run all unit & Robolectric verification tests
gradle :app:testDebugUnitTest

# 2. Build the Debug APK (automatically exports ZephyrWeather.1.4.1.apk to /, /releases, and /public/assets)
gradle assembleDebug
```

---

<div align="center">
  <sub>Built with Kotlin & Jetpack Compose • Official Repository: <a href="https://github.com/JimKapsalis/Zephyr-Weather">JimKapsalis/Zephyr-Weather</a></sub>
</div>

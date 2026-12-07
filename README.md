<div align="center">

<img src="./public/assets/app_icon.png" width="128" height="128" alt="Zephyr Weather App Icon" />

# 🌤️ Zephyr Weather

### Live Weather Radar Map, Photorealistic Sky Backdrops & Fast Android Forecasts

[![Download APK](https://img.shields.io/badge/⬇_Download_APK-v1.4.7_(Build_21)-10B981?style=for-the-badge&logo=android&logoColor=white)](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest/download/ZephyrWeather.1.4.7.apk)
[![Total Downloads](https://img.shields.io/github/downloads/JimKapsalis/Zephyr-Weather/total?style=for-the-badge&logo=github&label=Downloads&color=0EA5E9)](https://github.com/JimKapsalis/Zephyr-Weather/releases)
[![Latest Release](https://img.shields.io/github/v/release/JimKapsalis/Zephyr-Weather?style=for-the-badge&logo=tag&label=Release&color=38BDF8)](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest)
[![Build APK](https://img.shields.io/github/actions/workflow/status/JimKapsalis/Zephyr-Weather/build-apk.yml?style=for-the-badge&logo=githubactions&logoColor=white&label=CI%20Build)](https://github.com/JimKapsalis/Zephyr-Weather/actions/workflows/build-apk.yml)

[![Android](https://img.shields.io/badge/Android-7.0%20–%2016%20(API%2024–36)-3DDC84?style=flat-square&logo=android&logoColor=white)](https://developer.android.com/)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.1-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack_Compose-Material_3-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Live Radar](https://img.shields.io/badge/Radar-Live_Doppler_%26_Satellite-0EA5E9?style=flat-square&logo=googleearth&logoColor=white)](#-whats-new-in-v147-build-21)
[![Zero Ads](https://img.shields.io/badge/Privacy-Zero_Ads_%26_No_Tracking-06B6D4?style=flat-square&logo=shield&logoColor=white)](#privacy--permissions)

<p align="center">
  <a href="#-download--install-v147--build-21">Download APK</a> •
  <a href="#-in-app-screenshots">Screenshots</a> •
  <a href="#-whats-new-in-v147-build-21">What's New</a> •
  <a href="#-multi-model-meteorological-engine">Forecast Models</a> •
  <a href="#-home-screen-widgets">Widgets</a> •
  <a href="#-architecture--tech-stack">Architecture</a> •
  <a href="#-build-from-source">Build</a>
</p>

<p align="center">
  <b>Zephyr Weather v1.4.7 (Build 21)</b> is a fast, zero-ad Android weather application crafted with <b>Kotlin</b> and <b>Jetpack Compose (Material 3)</b>.<br/>
  It combines high-accuracy numerical weather models with an instant-loading interactive Live Weather Radar Map (keyless ArcGIS Satellite/Dark/Streets + RainViewer Doppler), a dedicated <b>Rain Expected</b> card, a <b>Sunset, Solar & Moon Horizon</b> card with live Moon Phase & Moonrise/Moonset, live 10-hour <b>Trend Sparklines</b> on weather cards, photorealistic sunrise/sunset skies, a zero-lag 60/120fps scrolling engine, bilingual <b>English & Greek (Ελληνικά)</b> support, 4 weather-reactive Liquid Glass home-screen widgets, and an in-app <b>GitHub Releases APK Updater</b>.
</p>

</div>

---

## 📲 Download & Install (`v1.4.7 • Build 21`)

| Package | Version | Build | Android Support | Direct Download |
| :--- | :---: | :---: | :---: | :---: |
| **`ZephyrWeather.1.4.7.apk`** | `v1.4.7` | `Build 21` (`versionCode 21`) | Android 7.0 – 16 (API 24–36) | [**⬇ Download `ZephyrWeather.1.4.7.apk`**](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest/download/ZephyrWeather.1.4.7.apk) |

- **Official GitHub Releases**: [`https://github.com/JimKapsalis/Zephyr-Weather/releases/latest`](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest)
- **Bundled Repository APK Mirrors**:
  - [`./public/assets/ZephyrWeather.1.4.7.apk`](./public/assets/ZephyrWeather.1.4.7.apk)
  - [`./releases/ZephyrWeather.1.4.7.apk`](./releases/ZephyrWeather.1.4.7.apk)
  - [`./ZephyrWeather.1.4.7.apk`](./ZephyrWeather.1.4.7.apk)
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

## ✨ What's New in `v1.4.7 (Build 21)`

> Full release history: [`CHANGELOG.md`](./CHANGELOG.md) • [`releases/RELEASE_NOTES_v1.4.7.md`](./releases/RELEASE_NOTES_v1.4.7.md)

### ⚡ Zero-Lag 60/120fps Scrolling Engine Overhaul
- **Scroll-Aware Animation Pausing**: Automatically pauses background rain/snow particles and shared icon animation clocks while scrolling (`LocalWeatherAnimationsPaused`), eliminating frame drops across Forecast, Settings, Cities, and Radar.
- **True Lazy 10-Day Forecast**: Split the 10-Day Forecast into individual per-day `LazyColumn` glass slice items with `@Immutable` weather models, GPU-cached sky backdrop, and hoisted chart brushes.

### 🧩 4 Weather-Reactive Liquid Glass Widgets + Widget Studio
- **Built From Scratch**: **Zephyr Glance (`2×2`)**, **Zephyr Chrono (`4×2`)**, **Zephyr Horizon (`4×2`)**, and **Zephyr Command (`4×3`)** with 3-layer Liquid Glass drawables (`34dp` corners, caustic highlights, specular meniscus rims, and droplet capsules) that automatically adapt to Clear Day, Sunset Dusk, Rain Storm, and Starlit Midnight.
- **Visual Liquid Glass Widget Studio**: Preview all 4 widgets live in **Settings** with your city's current data and pin any widget to your Home Screen in one tap.

### 🗺️ Instant Real-Location Weather Radar & Hardened Updater
- **Zero USA / Placeholder Flash**: Removed the static fallback map image and added synchronous cache reads plus automatic background radar tile pre-warming for your exact city so the **Radar** tab opens straight to your real location.
- **Smart GitHub Releases APK Updater**: Evaluates all releases by semantic version, sanitizes APK filenames, and reliably downloads `ZephyrWeather.1.4.7.apk` via Android `DownloadManager` with automatic storage and browser fallback.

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

Zephyr Weather ships with **4 brand-new weather-reactive Liquid Glass Home Screen Widgets** (with visual live previews and one-tap pinning in **Settings → Liquid Glass Widget Studio**) backed by reliable `goAsync()` background sync:
1. **Zephyr Glance (`2×2`)** — Weather-reactive liquid glass tile with city, icon, hero temperature, condition, and a frosted bottom capsule with high/low and rain %.
2. **Zephyr Chrono (`4×2`)** — Live `TextClock` with date & day period paired with current weather and a **5-hour liquid glass strip** with active `Now` capsule.
3. **Zephyr Horizon (`4×2`)** — Live city header with sunrise/sunset window, specular **US AQI** badge, current temperature, and **5 vertical day capsules** with high/low and rain %.
4. **Zephyr Command (`4×3`)** — Flagship dashboard with live clock, hero weather, **3 telemetry capsules** (`Feels Like`, `Wind`, `Humidity · AQI`), a **4-hour strip**, and a **4-day compact outlook**.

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

# 2. Build the Debug APK (automatically exports ZephyrWeather.1.4.7.apk to /, /releases, and /public/assets)
gradle assembleDebug
```

---

<div align="center">
  <sub>Built with Kotlin & Jetpack Compose • Official Repository: <a href="https://github.com/JimKapsalis/Zephyr-Weather">JimKapsalis/Zephyr-Weather</a></sub>
</div>

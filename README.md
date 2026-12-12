<div align="center">

<img src="./public/assets/app_icon.png" width="128" height="128" alt="Zephyr Weather App Icon" />

# 🌤️ Zephyr Weather

### Live Town Cameras, Interactive Weather Radar, Photorealistic Skies & Fast Android Forecasts

[![Download APK](https://img.shields.io/badge/⬇_Download_APK-v1.5.5_(Build_27)-10B981?style=for-the-badge&logo=android&logoColor=white)](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest/download/ZephyrWeather.1.5.5.apk)
[![Total Downloads](https://img.shields.io/github/downloads/JimKapsalis/Zephyr-Weather/total?style=for-the-badge&logo=github&label=Downloads&color=0EA5E9)](https://github.com/JimKapsalis/Zephyr-Weather/releases)
[![Latest Release](https://img.shields.io/github/v/release/JimKapsalis/Zephyr-Weather?style=for-the-badge&logo=tag&label=Release&color=38BDF8)](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest)
[![Build APK](https://img.shields.io/github/actions/workflow/status/JimKapsalis/Zephyr-Weather/build-apk.yml?style=for-the-badge&logo=githubactions&logoColor=white&label=CI%20Build)](https://github.com/JimKapsalis/Zephyr-Weather/actions/workflows/build-apk.yml)

[![Android](https://img.shields.io/badge/Android-7.0%20–%2018%2B%20(API%2024%2B)-3DDC84?style=flat-square&logo=android&logoColor=white)](https://developer.android.com/)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.1-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack_Compose-Material_3-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Live Cameras](https://img.shields.io/badge/Cameras-Live_Worldwide_Webcams-A78BFA?style=flat-square&logo=googleearth&logoColor=white)](#-whats-new-in-v155-build-27)
[![Live Radar](https://img.shields.io/badge/Radar-Live_Doppler_%26_Satellite-0EA5E9?style=flat-square&logo=googleearth&logoColor=white)](#-multi-model-meteorological-engine)
[![Zero Ads](https://img.shields.io/badge/Privacy-Zero_Ads_%26_No_Tracking-06B6D4?style=flat-square&logo=shield&logoColor=white)](#privacy--permissions)
[![License: MIT](https://img.shields.io/badge/License-MIT-10B981?style=flat-square&logo=opensourceinitiative&logoColor=white)](./LICENSE)

<p align="center">
  <a href="#-download--install-v155--build-27">Download APK</a> •
  <a href="#-whats-new-in-v155-build-27">What's New</a> •
  <a href="#-in-app-screenshots">Screenshots</a> •
  <a href="#-multi-model-meteorological-engine">Forecast Models</a> •
  <a href="#-home-screen-widgets">Widgets</a> •
  <a href="#-architecture--tech-stack">Architecture</a> •
  <a href="#-build-from-source">Build</a>
</p>

<p align="center">
  <b>Zephyr Weather v1.5.5 (Build 27)</b> (<code>com.jimkapsalis.zephyrweather</code>) is a fast, ultra-slim, zero-ad Android weather application crafted with <b>Kotlin</b> and <b>Jetpack Compose (Material 3)</b>.<br/>
  Featuring a redesigned <b>5-Tab Liquid Glass Floating Navigation Dock</b>, a dedicated <b>Live Town Cameras</b> section (always-working interactive Windy Webcams Map + Windy API v3 HD snapshots), an interactive Live Weather Radar Map (ArcGIS Satellite/Dark/Streets + RainViewer Doppler), a <b>Doze-Friendly Background GitHub Releases Auto-Updater</b> with automatic post-update <b>What's New</b> changelogs, unified cross-device forecasts, photorealistic WebP skies, bilingual <b>English & Greek (Ελληνικά)</b> support, and 4 Liquid Glass home-screen widgets.
</p>

</div>

---

## 📲 Download & Install (`v1.5.5 • Build 27`)

| Package | App ID | Version | Build | Direct Download |
| :--- | :--- | :---: | :---: | :---: |
| **`ZephyrWeather.1.5.5.apk`** | `com.jimkapsalis.zephyrweather` | `v1.5.5` | `Build 27` (`versionCode 27`) | [**⬇ Download `ZephyrWeather.1.5.5.apk`**](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest/download/ZephyrWeather.1.5.5.apk) |

- **Official GitHub Releases**: [`https://github.com/JimKapsalis/Zephyr-Weather/releases/latest`](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest)
- **Release Notes & Changelog**: [`releases/RELEASE_NOTES_v1.5.5.md`](./releases/RELEASE_NOTES_v1.5.5.md) • [`CHANGELOG.md`](./CHANGELOG.md)
- **Background & In-App Updates**: Zephyr automatically checks GitHub Releases every 6 hours in the background (with reboot persistence & instant foreground sync) and alerts you when a new APK is live, or check manually anytime in **Settings → GitHub Releases App Updater**.

---

## ✨ What's New in `v1.5.5 (Build 27)`

> Full release notes: [`releases/RELEASE_NOTES_v1.5.5.md`](./releases/RELEASE_NOTES_v1.5.5.md) • Complete history: [`CHANGELOG.md`](./CHANGELOG.md)

### 📷 Dedicated Worldwide Live Cameras Tab (`Cameras` / `Κάμερες`)
- **All Available Cameras Worldwide (`25 / 75 / 250 km`)**: Powered by **Windy Webcams API v3** pagination (up to 250 cameras per query) with instant search for any town or city worldwide (Athens, Piraeus, suburbs/communities, Larissa, and everywhere globally), automatic community filter chips, Haversine distance badges, fullscreen HD & timelapse viewer, and **automatic 1-minute silent live refreshes** (*Webcams provided by Windy.com*).
- **Reliable GitHub Release Secret Injection**: CI injects `WINDY_WEBCAMS_API_KEY` from GitHub Actions Secrets before Gradle runs so every official GitHub Release APK ships with live cameras ready out of the box.

### ✨ Silky-Smooth Scrolling, Continuous Weather Animations & Fresh 2-Step Setup
- **Zero-Lag Scrolling & Continuous Animations**: Eliminated scroll frame drops across all 5 tabs and upgraded all sky & card weather animations to loop smoothly without freezing.
- **Redesigned 5-Tab Liquid Glass Floating Navigation Dock**: Elevated translucent capsule dock with chromatic active pills, spring-animated 3D vector icons, and a live emerald update dot on **Settings**.
- **Reworded 2-Step Welcome & Once-Per-Update Changelog**: Fresh English & Greek onboarding introducing Zephyr Weather & creator Jim Kapsalis before location setup, plus a strictly once-per-upgrade **What's New** dialog backed by the 6-hour Doze-friendly GitHub Releases background auto-updater.

| Tab | English / Greek | Core Experience |
| :---: | :--- | :--- |
| **1** | **Forecast / Καιρός** | Unified live weather, 24-hour curve, Rain Expected, 10-day outlook & Solar Horizon |
| **2** | **Radar / Ραντάρ** | Interactive Esri ArcGIS Satellite/Dark/Streets + RainViewer Doppler animation & wind streamlines |
| **3** | **Cameras / Κάμερες** | Worldwide live webcams gallery (`25/75/250 km`), community filters, 1-min auto-refresh & fullscreen HD |
| **4** | **Cities / Πόλεις** | Saved cities switcher, typo-tolerant Greek & global village search with elevation data |
| **5** | **Settings / Ρυθμίσεις** | Language (`EN`/`ΕΛ`), NWP model engine, Liquid Glass Widget Studio, Background Auto-Updater & Changelog |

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
./gradlew :app:testDebugUnitTest

# 2. Build the R8-minified ARM-only Release APK (exports ZephyrWeather.1.5.5.apk)
./gradlew :app:assembleRelease
```

---

## 📄 License

**Zephyr Weather** is open-source software licensed under the [MIT License](./LICENSE).

---

<div align="center">
  <sub>Built with Kotlin & Jetpack Compose • Licensed under MIT • Official Repository: <a href="https://github.com/JimKapsalis/Zephyr-Weather">JimKapsalis/Zephyr-Weather</a></sub>
</div>

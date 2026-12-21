<div align="center">

<img src="./public/assets/app_icon.png" width="136" height="136" alt="Zephyr Weather App Icon" />

# 🌤️ Zephyr Weather

### Crystal-Clear Liquid Glass • Multi-Model Forecast Precision • Live Worldwide Cameras & Doppler Radar

[![Download APK](https://img.shields.io/badge/⬇_Download_Latest_APK-v1.5.9_(Build_31)-10B981?style=for-the-badge&logo=android&logoColor=white)](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest)
[![Total Downloads](https://img.shields.io/github/downloads/JimKapsalis/Zephyr-Weather/total?style=for-the-badge&logo=github&label=Total%20APK%20Downloads&color=0EA5E9)](https://github.com/JimKapsalis/Zephyr-Weather/releases)
[![Latest Release](https://img.shields.io/github/v/release/JimKapsalis/Zephyr-Weather?style=for-the-badge&logo=tag&label=Release&color=38BDF8)](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest)
[![CI Build](https://img.shields.io/github/actions/workflow/status/JimKapsalis/Zephyr-Weather/build-apk.yml?style=for-the-badge&logo=githubactions&logoColor=white&label=CI%20Build)](https://github.com/JimKapsalis/Zephyr-Weather/actions/workflows/build-apk.yml)

[![GitHub Stars](https://img.shields.io/github/stars/JimKapsalis/Zephyr-Weather?style=flat-square&logo=github&color=FBBF24)](https://github.com/JimKapsalis/Zephyr-Weather/stargazers)
[![Android](https://img.shields.io/badge/Android-7.0%20–%2018%2B%20(API%2024%2B)-3DDC84?style=flat-square&logo=android&logoColor=white)](https://developer.android.com/)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.1-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack_Compose-Material_3-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Languages](https://img.shields.io/badge/Languages-English_%7C_Ελληνικά-38BDF8?style=flat-square&logo=googletranslate&logoColor=white)](#-highlights)
[![Zero Ads](https://img.shields.io/badge/Privacy-Zero_Ads_%26_No_Trackers-06B6D4?style=flat-square&logo=shield&logoColor=white)](#-privacy--permissions)
[![License: MIT](https://img.shields.io/badge/License-MIT-10B981?style=flat-square&logo=opensourceinitiative&logoColor=white)](./LICENSE)

<br/>

<p align="center">
  <a href="#-download--install"><strong>⬇ Download APK</strong></a> •
  <a href="#-highlights"><strong>✨ Highlights</strong></a> •
  <a href="#-screenshots"><strong>📸 Screenshots</strong></a> •
  <a href="#-multi-model-meteorological-engine"><strong>🌍 Forecast Models</strong></a> •
  <a href="#-architecture"><strong>🏗️ Architecture</strong></a> •
  <a href="#-build--verify"><strong>🛠️ Build</strong></a> •
  <a href="#-contributing"><strong>🤝 Contributing</strong></a>
</p>

<p align="center">
  <b>Zephyr Weather</b> (<code>com.jimkapsalis.zephyrweather</code>) is an ultra-fast, zero-ad, open-source Android weather app engineered with <b>Kotlin</b> and <b>Jetpack Compose (Material 3)</b>.<br/>
  Built around a <b>crystal-clear Transparent Liquid Glass UI</b> with a spring-animated floating dock, photorealistic WebP skies, sub-second parallel GPS location detection, a <b>4-Agency Super-Ensemble + Live METAR Ground-Station Calibration Engine</b>, <b>100% real Satellite IR / Wind / Thermal / Doppler Radar</b>, and live 1-minute worldwide town webcams — engineered for minimal RAM, battery, and storage inside an R8-minified ARM APK.
</p>

</div>

---

## 📲 Download & Install

> **Official Package**: Always download signed APKs directly from GitHub Releases.

| Asset | Package ID | Version | Build | Direct Link |
| :--- | :--- | :---: | :---: | :---: |
| **`ZephyrWeather.1.5.9.apk`** | `com.jimkapsalis.zephyrweather` | **`v1.5.9`** | `Build 31` (`versionCode 31`) | [**⬇ Latest Release**](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest) • [**Direct APK (`ZephyrWeather.apk`)**](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest/download/ZephyrWeather.apk) |

- **All Releases & History**: [`GitHub Releases`](https://github.com/JimKapsalis/Zephyr-Weather/releases) • [`v1.5.9 Release Notes`](./releases/RELEASE_NOTES_v1.5.9.md) • [`CHANGELOG.md`](./CHANGELOG.md) • [`CONTRIBUTING.md`](./CONTRIBUTING.md)
- **Built-In GitHub Auto-Updater**: Checks GitHub Releases via Doze-batched background sync, displays exact live GitHub APK download stats, and installs updates with one tap in **Settings → GitHub Releases App Updater**.

---

## ✨ Highlights

<table>
  <tr>
    <td width="50%" valign="top">
      <h3>🪟 Transparent Liquid Glass & Zero-Lag Motion</h3>
      <ul>
        <li><b>High-Visibility Draggable Dock</b> — Clear frosted Liquid Glass navigation bar with shadowed labels, rock-solid upright icons (no flipping/spinning), and smooth 1:1 drag-to-scrub between sections with haptic detents.</li>
        <li><b>Airy 10-Day Forecast & Animated Icons</b> — Pulsing live <i>Today</i> badge, GPU-accelerated thermal gradient bars, bouncy spring-expanded hourly windows, and shared-clock animated vector weather icons.</li>
        <li><b>Minimal RAM, Battery & Storage</b> — Instant background bitmap/socket eviction, Doze-coalesced battery-safe sync, GZIP-compressed disk cache (~85% smaller), and R8 full-mode shrinking.</li>
      </ul>
    </td>
    <td width="50%" valign="top">
      <h3>🎯 4-Agency + Live METAR Accuracy Engine</h3>
      <ul>
        <li><b>4-Agency Super-Ensemble</b> — Fuses <b>HR-LAM</b>, <b>ECMWF IFS 0.25°</b>, <b>DWD ICON</b>, and regional high-res models (<b>Météo-France AROME 1.3km</b>, <b>NOAA HRRR/GFS</b>, <b>JMA MSM</b>) with inverse-spread outlier dampening and exact ISO-hour alignment.</li>
        <li><b>Live Airport METAR Calibration</b> — Assimilates real-time <b>NOAA Aviation Weather Center</b> thermometers, barometers, anemometers, and rain observers using lapse-rate + Cressman distance/elevation weighting.</li>
        <li><b>Zero-Wait Parallel GPS</b> — Races cached fix, Fused GPS, LocationManager, and pre-warmed IP fallback simultaneously for sub-second city locks.</li>
      </ul>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>🛰️ 100% Real Live Weather Radar</h3>
      <ul>
        <li><b>Live EUMETSAT Satellite IR + Spatial Clouds</b> — Real-time Meteosat IR 10.8µm cloud imagery across Europe/Med/Africa seamlessly paired with 12-hour Open-Meteo spatial cloud grids worldwide.</li>
        <li><b>Curved Wind Vectors, Thermal Maps & Doppler</b> — RK2 curved streamlines from real regional <code>(u, v)</code> wind fields, live spatial thermal maps with probes, and RainViewer Doppler radar over Esri Satellite, Dark, or Street maps.</li>
      </ul>
    </td>
    <td width="50%" valign="top">
      <h3>📷 Live Worldwide Town Cameras (1-Min Refresh)</h3>
      <ul>
        <li><b>Guaranteed 60-Second Auto-Refresh</b> — Explicit 1-minute refresh tick, automatic Windy v3 token renewal, <code>FORCE_NETWORK</code> cache eviction, and local-timezone freshness badges (e.g. <code>12:24 • 2m ago</code>).</li>
        <li><b>Radius Explorer & Fullscreen HD</b> — Scan <code>25 / 75 / 250 km</code> around any city worldwide, filter by community chips, and inspect live HD fullscreen feeds.</li>
      </ul>
    </td>
  </tr>
</table>

### 5-Tab Transparent Liquid Glass Navigation

| Tab | English / Greek | Experience |
| :---: | :--- | :--- |
| **1** | **Forecast / Καιρός** | Animated Hero weather, Rain Expected 6-hour strip, transparent 10-Day outlook, 24-Hour curve, Bento telemetry & Solar/Moon Horizon |
| **2** | **Radar / Ραντάρ** | Interactive Satellite / Dark / Streets map + live RainViewer Doppler, EUMETSAT IR satellite clouds, curved wind streamlines & thermal probes |
| **3** | **Cameras / Κάμερες** | Worldwide live webcams gallery (`25 / 75 / 250 km`), local-time freshness badges, guaranteed 1-min auto-refresh & fullscreen HD viewer |
| **4** | **Cities / Πόλεις** | Saved cities swipe switcher, instant typo-tolerant Greek, Greeklish & global village search with elevation data |
| **5** | **Settings / Ρυθμίσεις** | Bilingual `EN` / `ΕΛ`, units (`°C/°F`, `km/h`, `mph`, `kn`, `hPa`), 6 NWP model engines, permissions & GitHub Releases Auto-Updater |

---

## 📸 Screenshots

> Captured directly from **Zephyr Weather** running on Android.

### Forecast, 10-Day Outlook, 24-Hour Curve & Solar Horizon
| Live Forecast & 10-Day Outlook | 24-Hour Curve & Telemetry Grid | UV, Pressure & Solar Horizon |
| :---: | :---: | :---: |
| <img src="./public/assets/screenshots/forecast_hero.jpg" width="265" alt="Live Forecast & 10-Day Outlook" /> | <img src="./public/assets/screenshots/hourly_bento.jpg" width="265" alt="24-Hour Horizon Curve & Bento Cards" /> | <img src="./public/assets/screenshots/solar_horizon.jpg" width="265" alt="UV, Pressure & Sunset Solar Horizon" /> |
| *Hero card with animated weather badge & expandable 10-Day forecast* | *Interactive 24-Hour Horizon curve, rain % pills & Wind/Humidity cards* | *UV Radiation, Sea-Level Pressure, Visibility & Solar/Moon Horizon arc* |

### Settings, Forecast Engines & Native GitHub Auto-Updater
| Language (`EN` / `ΕΛ`), GPS & Units | Multi-Model NWP Engine Selector | In-App Feedback & GitHub Updater |
| :---: | :---: | :---: |
| <img src="./public/assets/screenshots/settings_units.jpg" width="265" alt="Language, GPS & Units Settings" /> | <img src="./public/assets/screenshots/forecast_models.jpg" width="265" alt="Weather Forecast Models" /> | <img src="./public/assets/screenshots/settings_updater.jpg" width="265" alt="Feedback & GitHub Releases App Updater" /> |
| *Instant English/Greek toggle, live GPS station badge & unit preferences* | *Switch across 6 global & high-resolution regional weather models* | *Direct feedback form & native Android `DownloadManager` APK updater* |

---

## 🌍 Multi-Model Meteorological Engine

Switch forecast engines anytime without losing cached cities. Every model uses `cell_selection=land` so coastal and island towns never get pulled onto open-ocean grid cells, and **Best Forecast** fuses 4 live numerical agencies with nearby airport **METAR** ground stations:

| Forecast Engine | Grid Resolution | Best For |
| :--- | :---: | :--- |
| **Best Forecast (4-Agency + METAR)** | `1–2 km` smart fusion | Inverse-spread consensus of **HR-LAM**, **ECMWF IFS**, **DWD ICON**, and regional **AROME / HRRR / JMA** calibrated by live **NOAA METAR** ground stations |
| **ECMWF IFS** | `0.25°` global | Gold-standard European & global medium-range synoptic accuracy |
| **DWD ICON** | `2–7 km` | Sharp European topography, alpine valleys, and mountain microclimates |
| **Météo-France AROME / ARPEGE** | `1.3–10 km` | Mediterranean & Aegean convective storms, sea breezes, and local showers |
| **NOAA GFS + HRRR** | `3–13 km` | Rapid hourly global & North American updates |
| **UK Met Office (UKMO Seamless)** | `1.5–10 km` | High-precision frontal systems, coastal winds, and drizzle detection |

Additional fused meteorological telemetry:
- **Air Quality (US & EU AQI)**: Real-time `PM2.5`, `PM10`, `O₃`, `NO₂`, and `CO`.
- **Greek Village & Global Elevation Registry**: Typo-tolerant Greek, Greeklish, and global search with 90m Copernicus DEM elevation calibration.
- **4 Liquid Glass Home Screen Widgets**: `Zephyr Glance (2×2)`, `Zephyr Chrono (4×2)`, `Zephyr Horizon (4×2)`, and `Zephyr Command (4×3)` available directly from your Android home screen widget picker.

---

## 🏗️ Architecture

```mermaid
flowchart LR
    UI["Jetpack Compose UI\nTransparent Liquid Glass • Animated Dock\nShared GPU Animation Clock"]
    VM["WeatherViewModel\nStateFlow • Parallel GPS Race\nInstant Background RAM/Socket Eviction"]
    REPO["Weather & Webcam Repositories\n4-Agency Fusion • Live METAR Calibrator\n1-Min Live Cameras • Real Radar Grids"]
    NET["Retrofit 2 + OkHttp 4 + Moshi KSP\nOpen-Meteo • NOAA METAR • EUMETSAT IR\nRainViewer • ArcGIS • Windy v3 • GitHub"]
    STORE["Minimal Local Persistence\nRoom DB • GZIP Disk Cache (~85% Smaller)\nDoze Battery-Safe JobScheduler"]

    UI <--> VM
    VM <--> REPO
    REPO <--> NET
    REPO <--> STORE
    VM <--> STORE
```

### Tech Stack & Efficiency Benchmarks
- **Language & UI**: Kotlin 2.1, Jetpack Compose, Material Design 3, zero-allocation custom `Canvas`, frame-paced shared GPU animation clock, bundled `Manrope` & `Inter` fonts.
- **Networking & Serialization**: Retrofit 2, OkHttp 4 shared connection pool (evicted immediately on backgrounding), Moshi KSP codegen.
- **Ultra-Lean Storage & RAM**: Room (`SavedCityEntity` / `CityDao`), **GZIP-compressed** `WeatherBundleDiskCache` (max 6 cities, ~20 KB each), tight KB-bounded bitmap LRU caps, R8 full-mode shrinking, and ARM-only native packaging.
- **Quality & CI**: Automated GitHub Actions signed Release APK + SHA-256 publishing + JUnit 4 / Robolectric / Coroutines unit test suite (`ExampleRobolectricTest`).

---

## 🔒 Privacy & Permissions

| Guarantee | Details |
| :--- | :--- |
| **Zero Ads & Zero Trackers** | No ad SDKs, no analytics beacons, no hidden background telemetry. |
| **100% Local-First Data** | Saved cities, preferences, and GZIP-cached forecasts never leave your device. |
| **Honest Permission Controls** | Location (`ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION`) and notifications (`POST_NOTIFICATIONS`) are strictly optional and verified live on resume. |

---

## 🛠️ Build & Verify

### Prerequisites
- **JDK 21** & **Android SDK (API 36 / minSdk 24)**
- Optional: set `WINDY_WEBCAMS_API_KEY` in `.env` (see `.env.example`) for live Windy HD camera snapshots and daytime webcam sky verification.

### Commands
```bash
# 1. Clone the repository
git clone https://github.com/JimKapsalis/Zephyr-Weather.git
cd Zephyr-Weather

# 2. Run the full JUnit & Robolectric test suite
./gradlew :app:testDebugUnitTest

# 3. Build the R8-minified Release APK (outputs ZephyrWeather.1.5.9.apk)
./gradlew :app:assembleRelease
```

---

## 🤝 Contributing

Contributions, bug reports, Greek/English translation tweaks, and forecast accuracy suggestions are always welcome!

1. Fork the repository and create a feature branch (`git checkout -b feat/your-improvement`).
2. Keep changes clean, low-RAM, and verify with `./gradlew :app:testDebugUnitTest`.
3. Open a Pull Request or file an issue using our [Bug Report](https://github.com/JimKapsalis/Zephyr-Weather/issues/new?template=bug_report.md) or [Feature Request](https://github.com/JimKapsalis/Zephyr-Weather/issues/new?template=feature_request.md) templates.

---

## 📄 License

**Zephyr Weather** is free and open-source software licensed under the [MIT License](./LICENSE).

<div align="center">
  <br/>
  <sub>Crafted with ❤️ in Kotlin & Jetpack Compose • <a href="https://github.com/JimKapsalis/Zephyr-Weather/releases/latest">Download</a> • <a href="https://github.com/JimKapsalis/Zephyr-Weather/releases">All Releases</a> • <a href="https://github.com/JimKapsalis/Zephyr-Weather/issues">Issues</a> • <a href="./CHANGELOG.md">Changelog</a></sub>
</div>

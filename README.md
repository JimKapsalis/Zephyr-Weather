<div align="center">

<img src="./public/assets/app_icon.png" width="118" height="118" alt="Zephyr Weather Icon" />

# 🌤️ Zephyr Weather
### High-Precision Multi-Model Android Weather, Live Doppler Radar & Interactive Widgets

[![Download Latest APK](https://img.shields.io/badge/⬇_Download_APK-v1.3.6_(Build_14)-10B981?style=for-the-badge&logo=android&logoColor=white)](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest/download/ZephyrWeather.1.3.6.apk)
[![Total Downloads](https://img.shields.io/github/downloads/JimKapsalis/Zephyr-Weather/total?style=for-the-badge&logo=github&label=Total%20Downloads&color=0EA5E9)](https://github.com/JimKapsalis/Zephyr-Weather/releases)
[![Latest Release](https://img.shields.io/github/v/release/JimKapsalis/Zephyr-Weather?style=for-the-badge&logo=tag&label=Latest%20Release&color=38BDF8)](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.1-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack_Compose-Material_3-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)

<p align="center">
  <b>Zephyr Weather v1.3.6 (Build 14)</b> is a modern, privacy-first Android weather application built with <b>Kotlin</b> and <b>Jetpack Compose (Material 3)</b>.<br/>
  It fuses top global & European meteorological models (<b>ECMWF IFS 0.25°</b>, <b>DWD ICON</b>, <b>Météo-France AROME/ARPEGE</b>, <b>NOAA GFS + HRRR</b>, and <b>UK Met Office</b>) with live rain radar nowcasting, bilingual English & Greek (Ελληνικά) support, and a built-in <b>GitHub Releases APK Downloader</b>.
</p>

</div>

---

## 📲 Download & Install (`v1.3.6 • Build 14`)

| Package | Version | Build | Min Android | Direct Download |
| :--- | :---: | :---: | :---: | :---: |
| **`ZephyrWeather.1.3.6.apk`** | `v1.3.6` | `Build 14` (`versionCode 14`) | Android 7.0+ (API 24–36) | [**⬇ Download `ZephyrWeather.1.3.6.apk`**](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest/download/ZephyrWeather.1.3.6.apk) |

- **GitHub Releases Feed**: [`https://github.com/JimKapsalis/Zephyr-Weather/releases/latest`](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest)
- **Bundled Repository APK Paths**:
  - [`./releases/ZephyrWeather.1.3.6.apk`](./releases/ZephyrWeather.1.3.6.apk)
  - [`./ZephyrWeather.1.3.6.apk`](./ZephyrWeather.1.3.6.apk)
  - [`./public/assets/ZephyrWeather.1.3.6.apk`](./public/assets/ZephyrWeather.1.3.6.apk)

---

## 📸 Real In-App Screenshots

> Authentic screenshots captured directly from **Zephyr Weather** running on Android.

### 1. Live Forecast, 24-Hour Horizon Curve & Solar Horizon
| Live Forecast & 10-Day Forecast | 24-Hour Horizon Curve & Bento Grid | UV, Pressure & Sunset Solar Horizon |
| :---: | :---: | :---: |
| <img src="./public/assets/aistudio/Screenshot_2026-11-28-16-00-59-855_com.example_22412794.jpg" width="270" alt="Live Forecast & 10-Day Forecast" /> | <img src="./public/assets/aistudio/Screenshot_2026-11-28-16-01-04-901_com.example_d505c50a.jpg" width="270" alt="24-Hour Horizon Curve & Bento Cards" /> | <img src="./public/assets/aistudio/Screenshot_2026-11-28-12-49-00-231_com.example_ac65c7f1.jpg" width="270" alt="UV, Pressure & Sunset Solar Horizon" /> |
| *Hero card with clean rain probability badge (`💧 83%`) & 10-Day temperature range bars* | *Interactive 24-Hour Horizon Curve, hourly rain % pills & Wind/Humidity bento cards* | *UV Radiation, Pressure & Visibility, and Sunset & Solar Horizon trajectory arc* |

### 2. Settings, Multi-Model NWP Selector & GitHub Releases APK Downloader
| Language (EN / ΕΛ), GPS & Units | 5-Model NWP Forecast Engine Selector | In-App Feedback & GitHub APK Updater |
| :---: | :---: | :---: |
| <img src="./public/assets/aistudio/Screenshot_2026-11-28-16-01-10-843_com.example_6dc387cc.jpg" width="270" alt="Language, GPS & Units Settings" /> | <img src="./public/assets/aistudio/Screenshot_2026-11-28-16-01-15-161_com.example_0a93aafe.jpg" width="270" alt="Weather Forecast Models" /> | <img src="./public/assets/aistudio/Screenshot_2026-11-28-16-01-18-905_com.example_2b082131.jpg" width="270" alt="Feedback & GitHub Releases App Updater" /> |
| *Instant English/Greek toggle, live GPS weather station & persistent °C/°F units* | *Switch between Multi-Model + Live Radar, ECMWF IFS, DWD ICON, AROME, GFS & UKMO* | *In-App Feedback & native Android `DownloadManager` GitHub Releases APK Updater* |

---

## ✨ Key Features in `v1.3.6 (Build 14)`

- **📲 Working Native GitHub Releases APK Downloader**:
  - Automatically queries the GitHub Releases API to resolve the latest `.apk` asset URL and enqueues a direct system download to `Downloads/ZephyrWeather.1.3.6.apk` via Android's native `DownloadManager` (with notification progress and instant browser fallback).
- **🔒 Strict & Transparent Permission Management**:
  - Real-time `ON_RESUME` verification for `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, and `POST_NOTIFICATIONS`.
  - Exiting or declining a permission prompt never fakes GPS detection or enables notification switches without permission — live status badges clearly indicate **Granted** vs. **Not Granted**.
- **🌧️ Clean Rain Percentage Telemetry**:
  - Displays pure rain probability percentages (`83%`, `100%`, `17%`) next to multi-color weather icons across the Hero badge, 24-Hour pills, and 10-Day forecast rows.
- **🌅 Streamlined Forecast Layout & Refined Dark-Glass UI**:
  - Clean vertical flow from the Saved Cities quick-switch strip and Hero card through the 10-Day Forecast, 24-Hour Horizon Curve, 4-card Environmental Bento Grid (Wind & Gusts, Humidity & Dew, UV Radiation, Pressure & Visibility), ending cleanly at the **Sunset & Solar Horizon** card.
- **🌐 5 Global & European Meteorological Models**:
  - **Multi-Model + Live Radar (Best)** (`1–2 km` smart blend)
  - **ECMWF IFS (European Centre)** (`0.25°` global numerical model)
  - **DWD ICON (German Weather Service)** (`2–7 km` European & mountain microclimate model)
  - **Météo-France AROME / ARPEGE** (`1.3–10 km` Mediterranean convective storm model)
  - **NOAA GFS + HRRR** (`3–13 km` rapid hourly updates)
  - **UK Met Office (UKMO Seamless)** (`1.5–10 km` global & regional model)

---

## 📋 Full Changelog (`v1.3.6 • Build 14` & Release History)

> Full release notes: [`CHANGELOG.md`](./CHANGELOG.md) • [`releases/RELEASE_NOTES_v1.3.6.md`](./releases/RELEASE_NOTES_v1.3.6.md)

### `v1.3.6 (Build 14)` — Latest Official Release
- **APK Asset Published in `releases/` & `public/assets/`**: Bundled `ZephyrWeather.1.3.6.apk` (`versionCode = 14`, `versionName = "1.3.6"`) inside [`releases/ZephyrWeather.1.3.6.apk`](./releases/ZephyrWeather.1.3.6.apk), [`public/assets/ZephyrWeather.1.3.6.apk`](./public/assets/ZephyrWeather.1.3.6.apk), and [`ZephyrWeather.1.3.6.apk`](./ZephyrWeather.1.3.6.apk).
- **Working Native Android `DownloadManager` APK Downloader**: Tapping *Download Latest APK* or the *Release Changelog* card in Settings dynamically resolves the GitHub Releases `.apk` asset and downloads `ZephyrWeather.1.3.6.apk` directly into your device's `Downloads` folder with a system progress notification.
- **Strict GPS & Notification Permission Verification (`ON_RESUME`)**: Declining or exiting the system permission dialog no longer bypasses GPS permission via IP fallback or turns notification switches ON without permission; live **Granted / Not Granted** badges display real-time permission status.
- **Clean Rain Percentage Badges (`%`)**: Displays only the rain probability percentage (`83%`, `100%`, `17%`) next to weather icons across the Hero badge, 24-Hour Horizon pills, and 10-Day Forecast rows.
- **Streamlined Forecast Layout & Refined Dark-Glass UI**: Replaced multi-colored gradient card borders with crisp `1.dp` specular glass hairlines and removed all extra telemetry cards below the **Sunset & Solar Horizon** card.
- **Complete In-App & Repository Changelog + Real Screenshots**: Updated the in-app **Release Changelog (`v1.3.6`)** card in Settings and embedded authentic Android device screenshots from `./public/assets/aistudio/`.

### `v1.3.5 (Build 13)`
- Added 5-model NWP forecast engine selector (Multi-Model + Live Radar, ECMWF IFS 0.25°, DWD ICON, Météo-France AROME/ARPEGE, NOAA GFS + HRRR, and UK Met Office) and Saved Cities quick-switch pills.

### `v1.3.1 (Build 12)`
- Added live RainViewer + Open-Meteo Doppler precipitation radar with animated timeline playback (`-90m` to `+30m` nowcast), bilingual Greek/English toggle, and Greek elevation microclimate lapse-rate corrections.

### `v1.2.0 (Build 8)` & `v1.0.0 (Build 1)`
- Added interactive 24-Hour Horizon Bezier curve, 4-card Environmental Bento Grid, Sunset & Solar Horizon trajectory arc, Android Glance Home Screen Widgets, and Room offline cache.

---

## 🛠️ Build from Source

```bash
# Compile and verify debug build
gradle assembleDebug

# Run unit & Robolectric verification tests (also exports ZephyrWeather.1.3.6.apk to /, /releases, and /public/assets)
gradle :app:testDebugUnitTest
```

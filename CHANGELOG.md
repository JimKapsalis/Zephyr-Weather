# 📋 Changelog — Zephyr Weather

All notable changes to **Zephyr Weather** are documented in this file.

---

## [v1.3.6] — Build 14 (Latest Official Release)

### 📦 Release Assets
- **GitHub Releases Asset**: [`ZephyrWeather.1.3.6.apk`](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest/download/ZephyrWeather.1.3.6.apk)
- **Bundled Release Folder**: [`releases/ZephyrWeather.1.3.6.apk`](./releases/ZephyrWeather.1.3.6.apk)
- **Public Assets Bundle**: [`public/assets/ZephyrWeather.1.3.6.apk`](./public/assets/ZephyrWeather.1.3.6.apk)
- **Root APK Bundle**: [`ZephyrWeather.1.3.6.apk`](./ZephyrWeather.1.3.6.apk)

### 🚀 Added & Upgraded
- **Native Android `DownloadManager` APK Downloader**:
  - Upgraded `openGitHubReleaseDownload()` to query the live GitHub Releases API (`getAllGitHubReleases` / `getLatestGitHubRelease`), dynamically resolve the `.apk` asset's `browserDownloadUrl`, and enqueue a direct system download to `Downloads/ZephyrWeather.1.3.6.apk` with `VISIBILITY_VISIBLE_NOTIFY_COMPLETED` progress notifications and instant browser fallback.
- **Full In-App Release Changelog**:
  - Expanded the in-app **Release Changelog (`v1.3.6`)** box inside **Settings → GitHub Releases App Updater** with the complete bilingual (Greek / English) release notes.
- **Authentic Device Screenshots**:
  - Embedded real Android screenshots captured directly from the app (`./public/assets/aistudio/`) across the README, GitHub Releases notes, and release documentation.

### 🔒 Fixed (Permissions & Reliability)
- **Strict GPS & Notification Permission Verification (`ON_RESUME`)**:
  - Added real-time `Lifecycle.Event.ON_RESUME` verification for `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, and `POST_NOTIFICATIONS`.
  - Fixed permission exit behavior so dismissing or declining the GPS or Notification permission dialog immediately reports that permission was not granted instead of silently falling back to IP geolocation or turning notification switches ON without permission.
  - Added live **Granted / Not Granted** permission status indicators in Settings.

### 🎨 UI & Telemetry Refinements
- **Clean Rain Probability Badges (`%`)**:
  - Displays only the rain probability percentage (`83%`, `100%`, `17%`) next to weather icons across the Hero badge, 24-Hour Horizon pills, and 10-Day Forecast rows.
- **Streamlined Forecast Tab**:
  - Removed all extra telemetry cards below the **Sunset & Solar Horizon** card for a clean, focused vertical layout.
- **Refined Dark-Glass Styling**:
  - Replaced multi-color gradient borders on cards, action pills, and the bottom navigation bar with crisp `1.dp` specular frosted-glass hairlines.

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
- Added RainViewer + Open-Meteo live Doppler precipitation radar map with animated timeline playback (`-90m` to `+30m` nowcast).
- Added Greek (`Ελληνικά`) and English (`English`) instant in-app localization toggle.
- Added Greek elevation microclimate lapse-rate corrections (`-6.5°C / 1000m`) for mountain villages and islands.

---

## [v1.2.0] — Build 8
- Added interactive 24-Hour Horizon temperature curve with smooth Bezier path rendering and touch scrubbing.
- Added 4-card Environmental Bento Grid (Wind & Gusts, Humidity & Dew Point, UV Radiation, Barometric Pressure & Visibility) and Sunset & Solar Horizon trajectory arc.
- Added Android Glance Home Screen Weather Widgets (`4×2` Forecast Widget & `2×2` Clock + Weather Pill).

---

## [v1.0.0] — Build 1
- Initial release of **Zephyr Weather** with Room offline cache, multi-city bookmarking, and Material 3 dark atmospheric glass UI.

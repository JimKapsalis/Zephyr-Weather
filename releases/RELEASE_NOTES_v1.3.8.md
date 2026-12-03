# 🌤️ Zephyr Weather `v1.3.8` (`Build 16`) — Instant Launch, Ultra-Low Battery & Peak Accuracy

<div align="center">

[![Download APK](https://img.shields.io/badge/⬇_Download-ZephyrWeather.1.3.8.apk-10B981?style=for-the-badge&logo=android&logoColor=white)](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest/download/ZephyrWeather.1.3.8.apk)
[![Android](https://img.shields.io/badge/Android-7.0_%E2%80%93_16_(API_24%E2%80%9336)-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest)

</div>

**Zephyr Weather `v1.3.8 (Build 16)`** is our fastest, most accurate, and most battery-efficient release yet — engineered to open **instantly with real background-updated weather on frame 1**, sip minimal battery in Doze mode, and deliver hyper-accurate multi-model forecasts in a bold, crystal-clear glass interface.

---

## ✨ Highlights in `v1.3.8 (Build 16)`

### 🔋 Ultra-Low-Power Background Sync & Zero-Lag Launch
- **Instant Frame-1 Opening**: Full live weather snapshots (current telemetry, 24h hourly curve, 10-day forecast, AQI, rain outlook, and alerts) are saved atomically on-device by both foreground and background updates — opening the app shows real up-to-date weather immediately with **zero loading lag** and **zero synthetic preview flash**.
- **Doze-Batched Background Updates**: Background `JobScheduler` sync uses Android flex intervals (`setPeriodic(interval, flex)`) so the OS coalesces network wakes with other system jobs, cutting cellular/Wi-Fi radio wake drain dramatically while keeping your weather, severe alerts, and 5 home-screen widgets fresh.
- **Smart Battery Saver & Lightweight Sync**: Respects Battery Saver mode (`30 min` background cadence + battery-not-low constraint), halves background network payloads, caches hourly Air Quality updates, closes idle HTTP/2 sockets quickly, and throttles GitHub release checks to once every 12 hours.
- **Zero Main-Thread Disk Stalls**: Converted all preference writes to non-blocking `apply()` and deferred non-essential startup work past opening frames.

### 🎯 Precision Multi-Model Weather Accuracy
- **4-Model Parallel Consensus + 15-Minute Nowcast**: Quietly fuses Open-Meteo Best-Match, **ECMWF IFS 0.25°**, **DWD ICON Seamless**, and **NOAA GFS Seamless** with 15-minute live precipitation nowcasting across current, hourly, and 10-day forecasts.
- **Meteorological Physics & Telemetry Fixes**:
  - True **circular vector averaging** for wind direction (no North `355°/5°` wrap distortion) and corrected wind-speed unit conversions.
  - Real **3-hour barometric pressure tendency** (`Rising ↑` / `Steady →` / `Falling ↓` with `±hPa` delta), realistic gust capping, nighttime `UV = 0` clamping, and mountain elevation lapse-rate calibration (`-6.5 °C / 1,000 m`).
  - Honest cloud cover and precipitation consensus without dry-day rain inflation.

### 💎 Bold Filled Typography, Clean Hero & 60/120fps Motion
- **Crisp Filled Words & Numbers**: Fixed font-weight synthesis for bundled `Manrope` and `Inter` typography and boosted contrast so every temperature, label, and telemetry metric looks bold, solid, and effortless to read in bright sunlight or dark night skies.
- **Balanced, Uncluttered Layout**: Refined hero temperature proportions, removed extra clutter badges from the hero card, and balanced card spacing across Forecast, Radar, Cities, and Settings.
- **Silky 60/120fps Scrolling & Animated Glass UI**: Zero per-frame Skia shader allocations, GPU offscreen sky caching (`CompositingStrategy.Offscreen`), GPU-animated weather & bottom-bar icons driven by one shared clock, and an ultra-transparent frosted-glass floating dock.

---

## 📦 Download & Install

| Package | Version | Build | Supported Android | Direct Link |
| :--- | :---: | :---: | :---: | :---: |
| **`ZephyrWeather.1.3.8.apk`** | `v1.3.8` | `Build 16` (`versionCode 16`) | Android 7.0 – 16 (API 24–36) | [**⬇ Download APK**](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest/download/ZephyrWeather.1.3.8.apk) |

### 🔄 Updating from an Earlier Version
- **In-App Updater**: Open **Settings → GitHub Releases App Updater** inside Zephyr Weather to download directly via Android's native `DownloadManager`.
- **Direct Install**: Tap [`ZephyrWeather.1.3.8.apk`](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest/download/ZephyrWeather.1.3.8.apk) above to upgrade in place while preserving all saved cities and settings.

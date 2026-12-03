## 🌤️ Zephyr Weather v1.3.7 (Build 15) — Official Release

[![Download APK](https://img.shields.io/badge/⬇_Download_APK-v1.3.7_(Build_15)-10B981?style=for-the-badge&logo=android&logoColor=white)](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest/download/ZephyrWeather.1.3.7.apk)
[![Total Downloads](https://img.shields.io/github/downloads/JimKapsalis/Zephyr-Weather/total?style=for-the-badge&logo=github&label=Total%20Downloads&color=0EA5E9)](https://github.com/JimKapsalis/Zephyr-Weather/releases)
[![Latest Release](https://img.shields.io/github/v/release/JimKapsalis/Zephyr-Weather?style=for-the-badge&logo=tag&label=Release&color=38BDF8)](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest)

### 📲 Direct Android APK Download

| Package | Version | Build | Min Android | Direct Link |
| :--- | :---: | :---: | :---: | :---: |
| **`ZephyrWeather.1.3.7.apk`** | `v1.3.7` | `Build 15` (`versionCode = 15`) | Android 7.0+ (API 24–36) | [**⬇ Download `ZephyrWeather.1.3.7.apk`**](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest/download/ZephyrWeather.1.3.7.apk) |

---

### 📸 Real In-App Screenshots

| Live Forecast & 10-Day Outlook | 24-Hour Horizon Curve & Bento Grid | UV, Pressure & Sunset Solar Horizon |
| :---: | :---: | :---: |
| <img src="https://raw.githubusercontent.com/JimKapsalis/Zephyr-Weather/main/public/assets/aistudio/Screenshot_2026-11-28-16-00-59-855_com.example_22412794.jpg" width="240" alt="Live Forecast & 10-Day Outlook"/> | <img src="https://raw.githubusercontent.com/JimKapsalis/Zephyr-Weather/main/public/assets/aistudio/Screenshot_2026-11-28-16-01-04-901_com.example_d505c50a.jpg" width="240" alt="24-Hour Horizon Curve"/> | <img src="https://raw.githubusercontent.com/JimKapsalis/Zephyr-Weather/main/public/assets/aistudio/Screenshot_2026-11-28-12-49-00-231_com.example_ac65c7f1.jpg" width="240" alt="Sunset & Solar Horizon"/> |

| Language (EN / ΕΛ), GPS & Units | Multi-Model NWP Selector | In-App Feedback & GitHub Updater |
| :---: | :---: | :---: |
| <img src="https://raw.githubusercontent.com/JimKapsalis/Zephyr-Weather/main/public/assets/aistudio/Screenshot_2026-11-28-16-01-10-843_com.example_6dc387cc.jpg" width="240" alt="Language & GPS"/> | <img src="https://raw.githubusercontent.com/JimKapsalis/Zephyr-Weather/main/public/assets/aistudio/Screenshot_2026-11-28-16-01-15-161_com.example_0a93aafe.jpg" width="240" alt="Forecast Models"/> | <img src="https://raw.githubusercontent.com/JimKapsalis/Zephyr-Weather/main/public/assets/aistudio/Screenshot_2026-11-28-16-01-18-905_com.example_2b082131.jpg" width="240" alt="GitHub Releases Updater"/> |

---

### 🚀 What's New in `v1.3.7 (Build 15)`
- **Upgraded Weather Data Accuracy**: Honest hourly and daily precipitation probabilities (no artificial `/5` squashing or false rain icons on dry `0.0 mm` days), plus elevation lapse-rate parity on daily Feels Like highs/lows.
- **Cache Integrity & Startup State Preservation**: Offline fallback bundles no longer poison memory cache or Room DB, and cached rain and day/night conditions stay accurate on cold launch with live timezone dates.
- **Reliable Home Screen Widgets & Background Sync**: Fixed the `goAsync()` lifecycle race condition across all 5 home-screen widgets and improved Doze-safe background weather refreshing.
- **Zero-Lag Startup & Refined Build 14 Dark-Glass UI**: Eliminated the startup location-screen flash, reduced UI frame work on forecast rows, and kept the crisp Build 14 dark-glass aesthetic.
- **Hardened GitHub APK Updater**: Direct Android `DownloadManager` download of `ZephyrWeather.1.3.7.apk` with strict semantic version protection.

# 🌤️ Zephyr Weather `v1.4.6` (`Build 20`)

> **Official Release** — Brand-New Weather-Reactive Liquid Glass Home Screen Widgets, Liquid Glass Widget Studio & Instant Real-Location Weather Radar Fix

## 📦 Direct APK Download
- **Android APK (`API 24–36` / Android 7.0 – 16)**: [`ZephyrWeather.1.4.6.apk`](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest/download/ZephyrWeather.1.4.6.apk)
- **In-App Update**: Open **Settings → GitHub Releases App Updater** inside Zephyr Weather to download and install automatically.

---

## ✨ What's New in `v1.4.6 (Build 20)`

### 🧩 4 Brand-New Liquid Glass Home Screen Widgets (Built From Scratch)
All legacy home-screen widgets have been completely removed and replaced with **4 cleaner, sharper, weather-reactive Liquid Glass widgets**:
- **Dynamic Sky-Reactive Liquid Glass**: Automatically adapts its 3-layer translucent glass surface to **Clear Day Aqua**, **Sunset Dusk Amber**, **Rain Storm Slate**, and **Starlit Midnight Crystal**.
- **Zephyr Glance (`2×2`)** — Crisp hero temperature, condition, location header, and a frosted bottom capsule with High/Low and live rain %.
- **Zephyr Chrono (`4×2`)** — Live `TextClock` + date & day period paired with current weather and a **5-hour Liquid Glass strip** with a glowing active `Now` capsule.
- **Zephyr Horizon (`4×2`)** — City header with live sunrise/sunset window, specular **US AQI** chip, current temperature, and **5 vertical Liquid Glass day capsules** with high/low and rain %.
- **Zephyr Command (`4×3`)** — Flagship all-in-one dashboard with live clock, hero weather, **3 telemetry capsules** (`Feels Like`, `Wind`, `Humidity · AQI`), a **4-hour strip**, and a **4-day compact outlook**.
- **New Liquid Glass Widget Studio**: Open **Settings → Home Screen Widgets (4 New)** to see live visual previews of all 4 widgets for your active city and pin any of them to your Home Screen in one tap.

### 🗺️ Instant Real-Location Weather Radar (No USA / Wrong-Place Flash)
- **Removed Generic Placeholder Photo**: The Radar tab no longer flashes an unrelated static satellite image while tiles download; it shows a clean dark radar coordinate grid with your active city name until live tiles appear.
- **Instant First-Frame Map Loading**: Added synchronous LRU cache lookup and automatic background tile pre-warming for your real city so switching to the **Radar** tab shows your real location immediately.
- **Improved Mock US GPS Filtering**: Expanded emulator default coordinate filtering so the app never briefly opens in the USA before resolving your real location.

### 🚀 Reliable GitHub Releases App Updater & 60/120fps UI
- Keeps the crystal-clear frosted dark-glass Forecast UI, smooth draw-phase animated weather icons, Solar & Moon Horizon card, 10-hour Bento trend sparklines, static bottom nav bar, and hardened GitHub Releases APK updater.

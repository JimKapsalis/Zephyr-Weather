# 🌤️ Zephyr Weather v1.4.7 (Build 21)

**Zero-Lag 60/120fps Scrolling Engine • 4 Weather-Reactive Liquid Glass Widgets • Instant Real-Location Radar**

---

## 📲 Direct Download

- **[⬇ Download `ZephyrWeather.1.4.7.apk`](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest/download/ZephyrWeather.1.4.7.apk)**
- **Version**: `v1.4.7` (`Build 21` / `versionCode 21`)
- **Android Support**: Android 7.0 – 16 (API 24–36)

---

## ✨ What's New in v1.4.7 (Build 21)

### ⚡ Zero-Lag 60/120fps Scrolling Engine Overhaul
- **Scroll-Aware Animation Pausing**: Background sky particles and shared weather icon animation clocks automatically pause during active scrolling (`LocalWeatherAnimationsPaused`), eliminating frame drops across Forecast, Settings, Cities, and Radar.
- **True Lazy 10-Day Forecast**: Split the 10-Day Forecast into individual per-day `LazyColumn` glass slice items so Compose only composes and draws visible rows.
- **GPU RenderNode Backdrop & Immutable Models**: Annotated weather models with `@Immutable`, cached full-screen sky photography on a GPU `graphicsLayer()`, hoisted hourly chart brushes out of draw loops, and memoized sky gradients and hero styles for buttery-smooth scrolling.

### 👆 Full-Screen Swipe Between Saved Cities
- **Swipe Anywhere on Forecast**: Glide left or right anywhere on the Forecast screen to smoothly switch between your GPS location and saved cities without opening the Cities tab.

### 🪶 Smaller APK, Lower Storage & Low-RAM Engine
- **~5 MB Smaller APK**: Removed unused/duplicate imagery, optimized sky photography to crisp lightweight assets (~357 KB total), stripped 78+ unused library languages (`en`/`el` only), and enabled R8 + resource shrinking for release builds.
- **60+ MB Lower Peak RAM**: Bounded radar & basemap tile caches to ≤10 MB (`RGB_565` opaque basemaps + instant temporary bitmap recycling), capped sky backdrop cache to 2 entries, capped disk bundle cache to 12 files, shared one OkHttp connection pool, and added automatic background memory trimming (`ZephyrApplication.onTrimMemory`).

### 🧩 4 Weather-Reactive Liquid Glass Home Screen Widgets + Widget Studio
- **Zephyr Glance (`2×2`)** — City, weather icon, hero temperature, condition, and a Liquid Glass bottom capsule with High/Low and rain %.
- **Zephyr Chrono (`4×2`)** — Giant live `TextClock` with date & day period paired with live weather and a **5-hour Liquid Glass forecast strip** with glowing `Now` capsule.
- **Zephyr Horizon (`4×2`)** — City header with live sunrise/sunset window, specular **US AQI** badge, current temperature, and **5 vertical Liquid Glass day capsules**.
- **Zephyr Command (`4×3`)** — Flagship dashboard with live clock, hero weather, **3 telemetry capsules** (`Feels Like`, `Wind`, `Humidity · AQI`), a **4-hour strip**, and a **4-day compact outlook**.
- **Visual Liquid Glass Widget Studio**: Preview all 4 widgets live in **Settings** and pin any widget to your Home Screen in one tap.

### 🗺️ Instant Real-Location Weather Radar
- **Zero USA / Placeholder Flash**: Replaced the static fallback photo with a meteorological grid showing your real city while tiles load, added synchronous cache reads, and pre-warmed your real location's radar tiles in the background as soon as weather loads.

### 🚀 Hardened GitHub Releases APK Updater
- Automatically selects the highest semantic release version, sanitizes APK filenames, and downloads `ZephyrWeather.1.4.7.apk` via Android `DownloadManager` with automatic storage and browser fallback.

# 🎆 Zephyr Weather v1.60 (Build 40) — 2026 Grand Finale Release

> **From the owner of the app, we wish you a Happy New Year!** 🥂✨  
> Thank you to everyone who downloaded, tested, and used Zephyr Weather throughout 2026. Version **v1.60** is our biggest release of the year, bringing our brand-new **Precision Observatory**, a **5-Agency Lead-Time Super-Ensemble**, **Multi-Station METAR Ground Calibration**, **15-Minute Rain Nowcasting**, and a cleaner Settings experience.

---

## 📦 Release Assets

| Asset | Package ID | Version | Build |
| :--- | :--- | :---: | :---: |
| **`ZephyrWeather.1.60.apk`** | `com.jimkapsalis.zephyrweather` | **`v1.60`** | `Build 40` (`versionCode 40`) |
| **`ZephyrWeather.apk`** | `com.jimkapsalis.zephyrweather` | **`v1.60`** | `Build 40` (`versionCode 40`) |

---

## ✨ What's New in v1.60

### 🛰️ Pro 6-Layer Interactive Radar & Fullscreen Observatory
- **6 Real Meteorological Layers**: Switch between **Precipitation**, **Wind Flow**, **Cloud Cover**, **Temperature**, **Pressure Isobars (with live H/L centers)**, and **Relative Humidity** — rendered from live RainViewer Doppler frames and a real 25-point spatial Open-Meteo grid.
- **Tap-to-Probe Live Map Telemetry**: Tap anywhere on the radar map to place a live crosshair and read exact interpolated coordinates, temperature, rain rate & probability, wind speed & gusts, barometric pressure, and humidity.
- **Pro Overlay Controls & Fullscreen Modal**: Stack animated **+Wind** streamlines on top of any layer, toggle concentric **Doppler Range Rings** with a live scan sweep, view the **Storm Drift Vector** arrow, cycle **Layer Opacity (60% / 85% / 100%)** and **Playback Speed (0.5× / 1× / 2×)**, read a live **km/mi scale bar**, and open the edge-to-edge **Fullscreen Interactive Radar**.
- **Storm Cell & Regional Extremes Cards**: Track live dBZ intensity, nearest storm-cell bearing/distance, and 2-hour 15-minute rain bars alongside regional temperature, wind/gust, rain, and pressure-gradient extremes.

### 🎯 Biggest Forecast Accuracy Upgrade Ever
- **5-Agency Super-Ensemble (UK Met Office Added)**: Upgraded **Best Forecast** from 4 to **5 parallel weather agencies** (**HR-LAM**, **ECMWF IFS**, **DWD ICON**, **AROME / HRRR / JMA**, and **UK Met Office `ukmo_seamless`**), now including full 5-agency + lead-time-adaptive fusion and 3h Kalman station bias decay inside expandable **10-day hourly rows**.
- **Live METAR Weather Assimilation & Multi-Station Calibration**: Blends up to **3 nearby airport weather stations** (within 45 km & 350 m) with ICAO deduplication, median outlier rejection, circular wind blending, and live airport `wxString` present-weather assimilation (rain, snow, drizzle, thunderstorm, fog) so ground reality always wins.
- **Exact 15-Minute Rain Nowcast & Altitude Fix**: Fixed `minutely_15` precipitation rate conversion (`mm/15min` → `mm/h`), fixed double ISA elevation lapse-rate subtraction for mountain & hillside towns, and persisted all observatory metrics inside the GZIP disk cache.
- **Zephyr Precision Observatory (Bottom of Dashboard)**: Interactive 3-lens Liquid Glass hub (**Models**, **15-Min Rain**, **METAR Live**) positioned cleanly as the final card on the Forecast tab.

### ✨ Compact Live Alerts, Smooth Refresh & Happy New Year
- **Smaller, Sleeker Live Weather Alerts**: Compacted severe weather and rain alert banners by ~40% while maintaining full `48.dp` accessible touch targets.
- **Fixed Rain-to-Clouds Flash on Refresh/Reset**: Persisted the last live sky condition across restarts, kept active live weather on screen during refresh/GPS relocation, preserved Day-0 rain codes in fallback previews, and stopped webcam optical sky checks from overriding active rain.
- **Owner's New Year Message & Streamlined Settings**: Added a festive **Happy New Year** greeting card at the top of **Settings** + one-time launch popup, and removed Discord & Feedback sections.

---

## ✅ Verification
- Verified with full JUnit 4 & Robolectric test suite (`./gradlew :app:testDebugUnitTest`).
- Signed, R8-minified release APK verified (`ZephyrWeather.1.60.apk` + SHA-256 checksums).

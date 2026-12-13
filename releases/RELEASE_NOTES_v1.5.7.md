# 🚀 Zephyr Weather v1.5.7 (Build 29) — Real Satellite Radar, 4-Agency + METAR Precision, Transparent Animated Dock & Ultra-Low RAM/Battery/Storage

**Package ID**: `com.jimkapsalis.zephyrweather` • **Version**: `v1.5.7` (`versionCode = 29`)

## 🛰️ 100% Real Live Meteorological Radar Layers
- **Live Satellite Infrared Clouds**: Streams real-time **EUMETSAT Meteosat IR 10.8µm** satellite imagery across Europe, the Mediterranean, Africa & the Middle East, paired seamlessly with 12-hour **Open-Meteo spatial multi-altitude cloud grids**.
- **Real Curved Wind Vector Streamlines**: Replaces uniform straight lines with Runge-Kutta (RK2) curved streamlines computed from live 5×5 regional `(u, v)` wind fields and Beaufort speed tints.
- **Real Spatial Thermal Maps & Probes**: Bilinear regional temperature heatmaps with live NW/NE/SW/SE temperature probe chips aligned to the active map viewport.
- **Live RainViewer Doppler + 12h Grid Forecast**: Real-time precipitation radar frames with smooth forecast playback.

## 🎯 World-Class Forecast Accuracy (4-Agency Ensemble + Live METAR Calibration)
- **4-Agency Regional Super-Ensemble**: Fuses **Open-Meteo HR-LAM**, **ECMWF IFS 0.25°**, **DWD ICON**, and dynamically selected regional high-res super-models (**Météo-France AROME 1.3–2.5 km** in Europe/Med, **NOAA HRRR/GFS** in the Americas, **JMA MSM** in East Asia) with inverse-spread outlier dampening and exact ISO-timestamp alignment.
- **Live Ground-Truth Airport METAR Calibration**: Queries free real-time **NOAA Aviation Weather Center METAR** stations within 35 km and applies elevation lapse-rate adjustment + Cressman distance/altitude weighting for live temperature, dew point, humidity, wind, barometric pressure, visibility, and rain verification (automatically skipping lowland airports for high mountain villages).

## 🪟 Transparent Liquid Glass Dock & Zero-Lag Animations
- **Crystal-Clear Transparent Navigation Bar**: Completely removed the dark black backdrop scrim and opaque bar fill in favor of airy translucent Liquid Glass with a spring-gliding liquid pill, traveling top caustic light glint, haptic feedback, and unique per-tab micro-animations (sunbeam tilt, radar scan spin, shutter snap, map-pin hop, gear detent).
- **Locked 60/120fps Performance**: Frame-paced shared animated weather icons, cached GPU shimmer shaders (`drawWithCache`), scroll-aware animation pausing, and zero per-frame Canvas allocations.

## 🔋 Smallest Background RAM, Battery & Storage + 1-Minute Live Cameras
- **Instant Background Memory & Socket Eviction**: Moving Zephyr Weather to the background immediately cancels foreground coroutines, clears all radar/webcam/grid/sky bitmap caches, and closes idle OkHttp TLS sockets for minimal background RAM.
- **Ultra-Low Background Battery**: Battery-not-low Doze-coalesced `JobScheduler` flex windows (`10–15m` sync flex, `12h` update cadence) and post-job socket eviction.
- **~85% Smaller On-Device Storage**: Switched persistent forecast cache to GZIP-compressed `.json.gz` bundles (max 6 recent cities / 48h retention) alongside R8 full-mode shrinking and ARM-only packaging.
- **Guaranteed 60-Second Live Camera Updates**: Explicit 1-minute refresh tick paired with Windy v3 token renewal, `CacheControl.FORCE_NETWORK`, and instant cache eviction across cards and fullscreen HD viewer.

## 📦 Download & Install
- **Direct APK**: [`ZephyrWeather.1.5.7.apk`](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest/download/ZephyrWeather.1.5.7.apk) (R8-minified, ARM64 + ARMv7).
- **SHA-256 Checksum**: Verified automatically via [`ZephyrWeather.1.5.7.apk.sha256`](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest/download/ZephyrWeather.1.5.7.apk.sha256).

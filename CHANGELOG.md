# 📋 Changelog — Zephyr Weather

All notable changes to **Zephyr Weather** are documented in this file.

---

## [v1.60] — Build 40 (Latest Official Release — 2026 Grand Finale)

### 🥂 Happy New Year & Streamlined Settings
- **New Year Message from the Owner**: Added a festive **Happy New Year** greeting card at the top of **Settings** and a one-time launch popup (`"From the owner of the app, we wish you a Happy New Year!"` / `"Από τον δημιουργό της εφαρμογής, σας ευχόμαστε Καλή Χρονιά!"`).
- **Removed Discord & Feedback Sections**: Removed the Discord community invite card, in-app feedback form, and launch feedback dialog for a cleaner Settings experience.

### 🛰️ Pro 6-Layer Interactive Weather Radar & Fullscreen Mode
- **6 Live Meteorological Layers**: Added **Pressure Isobars (H/L badges)** and **Relative Humidity** alongside **Precipitation**, **Wind Flow**, **Cloud Cover**, and **Temperature** powered by a live 25-point spatial Open-Meteo grid.
- **Tap-to-Probe Live Telemetry HUD**: Tap anywhere on the radar map to drop an interactive crosshair and inspect exact bilinearly interpolated latitude/longitude, temperature, rain rate & chance, wind speed/gusts, pressure, and humidity.
- **Pro Overlay Toolbar & Fullscreen Radar**: Stack animated **+Wind** streamlines on any layer, toggle concentric **Doppler Range Rings** & live radar scan pulse, view the **Storm Drift Vector** arrow, adjust layer **Opacity (60% / 85% / 100%)** and **Playback Speed (0.5× / 1× / 2×)**, read a live **km/mi scale bar**, and expand into an edge-to-edge **Fullscreen Interactive Radar**.
- **Storm Cell & Regional Extremes Cards**: Added a **Storm Cell & 2-Hour 15-Min Nowcast Tracker** card and a **25-Point Regional Extremes & Barometric Gradient** card right under the radar.

### 🎯 5-Agency Super-Ensemble, METAR Live Weather & Precision Observatory
- **5th Meteorological Agency Added (Now Across All 10-Day Hourly Rows)**: Expanded **Best Forecast** auto-fusion to 5 parallel agencies by integrating **UK Met Office (`ukmo_seamless`)** alongside **HR-LAM**, **ECMWF IFS**, **DWD ICON**, and regional **AROME / HRRR / JMA** — with lead-time-adaptive skill weights and 3h Kalman station bias decay applied to expandable 10-day hourly rows as well.
- **Live METAR Present-Weather Assimilation & 15-Min Rate Accuracy**: Assimilates live airport METAR `wxString` observations (rain, drizzle, snow, thunderstorms, fog) within 35 km / 45 min, converts Open-Meteo `minutely_15` precipitation accurately to `mm/h` (`×4`), blends up to 3 nearby METAR stations via Cressman weighting with outlier rejection, and fixes double ISA lapse-rate subtraction.
- **Zephyr Precision Observatory (Bottom of Dashboard)**: Interactive 3-lens Liquid Glass card (**Models**, **15-Min Rain**, **METAR Live**) positioned cleanly at the bottom of the Forecast tab.

### ✨ Compact Live Weather Alerts & Zero-Flash Refresh
- **Sleeker, Compact Live Alerts**: Made live severe weather & rain alert banners ~40% more compact while preserving full `48.dp` accessible touch targets.
- **Fixed Rain-to-Clouds Flash on Refresh / Reset**: Persisted the last live sky condition across cold launches, kept the active live bundle visible during pull-to-refresh and GPS relocation, preserved Day-0 rain codes in fallback previews, and disabled webcam optical cloud override during active precipitation so rain never flashes clouds on reset.

---

## [v1.54] — Build 39

### 🌧️ Radar Enhancement
- **Next 12 Hours Chance of Rain**: Added an interactive 12-hour chance-of-rain bar breakdown and 12h peak/total summary row inside the Radar tab's Precipitation & Visibility card, synced directly with the radar timeline.

### 💬 Discord Community & Cleaner Forecast
- **Official Discord Server in Settings**: Added a prominent Discord community card at the top of **Settings** with a one-tap invite button (`https://discord.gg/KHAWxW5aq`) to chat, report bugs, and share feedback.
- **Cleaner Forecast Tab**: Removed the **Search city** input bar from the Forecast tab while preserving saved city quick-switch chips and full search in the **Cities** tab.

### 🐛 Comprehensive Bug & Crash Fixes
- **Fixed Non-Greece GPS Timezones (e.g., Florencia, Colombia → `America/Bogota`)**: Changed `SavedCityEntity` and GPS city creation from defaulting to `"Europe/Athens"` to `"auto"`, forced `timezone=auto` on all Open-Meteo forecast requests, added geographic self-healing for already-saved cities and caches, restricted **"Greece Time"** strictly to Greek locations, and fixed radar `"auto"` clock formatting.
- **Canvas & Telemetry Crash Fixes**: Fixed `coerceIn` bounds crashes in `TenDayRangeBar` and `ZephyrTelemetryBar`, normalized negative wind degrees in `CurrentWeatherTelemetry.windCardinal` and Sahara dust detection, and clamped Haversine math in `WebcamRepository` with bounded memory caching.
- **Satellite Memory & Live Grid Integrity**: Recycled invalid and intermediate RainViewer/satellite tile bitmaps in `finally` blocks and stopped `LiveWeatherGridLoader` from emitting fake all-zero grids when all grid points fail.
- **Cities, Cache & Concurrency**: Prevented non-Greek homonyms (e.g., Athens, GA) from colliding with Greek city IDs or deleting each other, synchronized `WeatherBundleDiskCache` writes with unique temp files, cleared disk cache on city removal, included city coordinates/timezone in UI diffing, and cancelled in-flight weather fetches when switching forecast models.
- **Clocks, Units, Widgets & Updater**: Fixed cached `sunProgressFraction` and widget wall-clock alignment, applied multi-model time offsets to 3h pressure delta, fixed ISO sunrise/sunset parsing in `LunarAstronomy`, switched `CircularObservatoryDashboardCard` to a live ticking clock, synced widgets on unit/language changes, applied 12h clock & `inHg`/inch units consistently across screens and alerts, localized Greek rain/weekend/alert strings, enforced 48dp touch targets, fixed GitHub updater APK selection, and cleared stale update banners after app upgrades.

---

## [v1.53] — Build 35

### 🕒 Timezone & 12-Hour Clock Fixes
- **Accurate Non-Athens Timezones**: Preserved explicit `"GMT"` / `"UTC"` timezone IDs and mapped `"auto"`, blank, or invalid IDs to the device timezone instead of hardcoded `"Europe/Athens"`.
- **Explicit Forecast Timezones**: Sent explicit city timezones (or `"auto"`) on all Open-Meteo forecast requests and fixed widget/lunar/UI timezone resolution.
- **Consistent 12h / 24h Formatting**: Switched widget `TextClock` `format12Hour` from `"HH:mm"` to `"h:mm a"` and applied 12h/24h formatting across hourly pills, rain outlook cards, dashboard strips, and solar/lunar times.

### 🧩 Widgets & Lifecycle
- **Dedicated Snow Widget Icon**: Added `ic_widget_snow` and mapped snow and freezing-precipitation WMO codes to it instead of rain icons.
- **Race-Safe Widget Refreshes**: Coalesced overlapping widget updates with a mutex, added single-finish `goAsync()` guards and receiver timeouts, enforced same-day rollover checks on cached widget bundles, and added Greek short day names in the Command widget.
- **GPS Location Cleanup**: Hardened `LocationManager` cancellation and empty-provider completion so timed-out or null fixes exit promptly without leaking callbacks.

### 🛡️ Stability & Sky Visuals
- **Honor 200 / Android 17 Region Selection Crash Fix**: Hardened setup/region selection startup with `CrashRecoveryStore` protection.
- **Sky & Icon Consistency**: Fixed clear-sky sun visuals conflicting with rainy daily/cloud-layer icons.
- **Dynamic Wind-Speed Cloud Drift**: Scaled background cloud animation drift speed directly from live wind speed.

### ⚡ Caching, Multi-Model Alignment & Localization
- **Unified Cache Keys & Rollover Alignment**: Aligned RAM and disk cache coordinate rounding (`%.3f_%.3f`) and refreshed cached bundles across hour/day rollovers.
- **Hourly Start Index & Model Time Offsets**: Added safe fallback ordering for hourly start index selection and applied missing secondary/tertiary/quaternary time offsets to UV, precip probability, freezing level, and daily hourly lookups.
- **Rain Localization & Update Parser**: Localized rain onset labels for Greek and 12h clocks, and hardened the GitHub version parser to ignore file-size units (`MB`/`KB`/`GB`) and support 4-part versions.

---

## [v1.52] — Build 34

### 🎯 Forecast Accuracy Upgrades
- **Time-Aligned 4-Model Hourly Fusion**: Fixed 33 hour-offset misalignments across ECMWF, ICON, and GFS for precipitation, probability, snow, wind speed/gusts/direction, clouds, freezing level, weather code, UV, and humidity.
- **Metric-Aware Outlier Dampening**: Tuned inverse-variance outlier thresholds per variable so single-model rain/snow/temperature spikes stop skewing the ensemble consensus.
- **METAR Elevation Lapse-Rate & 3h Bias Decay**: Re-enabled clamped ISA lapse-rate adjustment (`±2.0°C`) for nearby airport METAR stations and extended smooth live bias decay through `+3h` for both temperature and humidity.
- **Live Ensemble Spread Confidence**: Match % now reflects real inter-model temperature spread and active source count with a live `±spread • src` caption.

### ✨ New Features & Improvements
- **12-Hour / 24-Hour Clock Option**: Added clock format toggle (default 24h) synced across the hero badge, dials, and home screen widgets.
- **Redesigned Home Screen Widgets & Android 16–18 Live Updates**: Upgraded all 4 Liquid Glass widgets and added promoted ongoing severe alert notification readiness.
- **Reworked Radar & Camera Polish**: Upgraded the live radar viewport, smooth frame prefetching, smart scroll/pinch gestures, live telemetry dock, hardened Windy webcam loading, and removed the visible "Cam verified" badge while keeping background verification active.
- **Cloud-Only Icons & Dynamic Cloud Backgrounds**: Added dedicated `CloudyOvercast`, `PartlyCloudyNight`, and `OvercastNight` icons (plus matching widget icons), promoted 85%+ cloud cover to overcast, and added realistic overcast day & cloudy night sky backgrounds with live drifting clouds tied to your location's real cloud cover.

---

## [v1.5.10] — Build 32

- Bug fixes.

---

## [v1.5.9] — Build 31

### 📦 Release Assets
- **Package ID**: `com.jimkapsalis.zephyrweather`
- **GitHub Releases Asset**: [`ZephyrWeather.1.5.9.apk`](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest)

### 🔔 Reliable Android 13–16 Notifications
- **Upgraded v4 Notification Channels**: Migrated severe weather & test alerts to `IMPORTANCE_HIGH` with sound, vibration, and heads-up banners, upgraded rain alerts to `IMPORTANCE_DEFAULT`, and removed obsolete silent `v3` channels.
- **Crisp Monochrome Status-Bar Icons**: Added dedicated white vector icons (`ic_notification_weather`, `ic_notification_storm`, `ic_notification_rain`) so Android renders alerts sharply.
- **First-Launch Permission Prompt & Settings Controls**: Prompts `POST_NOTIFICATIONS` once on Android 13+ after setup completes, reflects real OS notification state on resume, adds a **Send Test Notification** button and **System Settings** shortcut in Settings, and registers notification channels immediately at app startup.

### 📷 Background Webcam Sky Verification & Windy Diagnostics
- **On-Device Daytime Sky Check (`WebcamWeatherVerifier`)**: Silently analyzes 1–3 closest active outdoor daytime webcams in tiny ~9 KB downsampled bitmaps (recycled immediately) to verify and refine ambiguous clear/partly cloudy/overcast/fog sky conditions without altering temperature, wind, humidity, pressure, or precipitation.
- **Windy Webcams Diagnostics & Live Map Fallback**: Hardened `WINDY_WEBCAMS_API_KEY` / `WINDY_API_KEY` parsing, upgraded GitHub Actions missing-secret checks to explicit error annotations + job summary notes, and added a one-tap **Open Windy Live Map** fallback button when a build lacks an API key.

---

## [v1.5.8] — Build 30

### 📦 Release Assets
- **Package ID**: `com.jimkapsalis.zephyrweather`
- **GitHub Releases Asset**: [`ZephyrWeather.1.5.8.apk`](https://github.com/JimKapsalis/Zephyr-Weather/releases/tag/v1.5.8)

### 🪟 High-Visibility Draggable Navigation Bar
- **Easy to See Over Any Backdrop**: Upgraded the floating frosted Liquid Glass dock with richer translucent sapphire contrast, bright caustic rim, vivid bottom indicator bar, larger crisp icons (`24.dp`), and shadowed labels (`11.sp`).
- **Rock-Solid Upright Icons (Zero Flipping)**: Removed all icon rotations (360° spin, ±15° rock, 90° twist) and pill squash/stretch warping so icons stay crisp and upright on every switch.
- **Smooth 1:1 Drag-to-Scrub**: Touch and drag horizontally across the dock to glide smoothly between Forecast, Radar, Cameras, Cities, and Settings with haptic detents on every section boundary.

### 🐛 Bug Fixes, Hero Card & Solar Countdown
- **Live Sunshine & Sunrise Countdown**: Added a live, timezone-aware countdown badge and banner inside the **Sunset, Solar & Moon Horizon** card showing remaining sunshine until sunset or time until sunrise (English & Greek).
- **Cleaner Hero Card**: Removed the weather-model badge from the first hero card while keeping the rain outlook pill when rain is expected.
- **Fixed 12-Hour Radar Playback Loop**: Captured the latest timeline index via `rememberUpdatedState` in `RadarTabScreen` so Play advances cleanly through all 12 hours instead of stalling between frames 0 and 1.
- **Eliminated Duplicate Fullscreen Camera Refreshes**: Prevented double 60-second Windy API requests when viewing a camera in fullscreen inside the Cameras tab.
- **Cleaner Updater & Feedback**: Removed the stale hardcoded `4991` APK download default in Settings, aligned update cadence text to `6–12h`, resolved the compiler warning in `WeatherViewModel.kt`, and verified direct email feedback routing.

---

## [v1.5.7] — Build 29

### 📦 Release Assets
- **Package ID**: `com.jimkapsalis.zephyrweather`
- **GitHub Releases Asset**: [`ZephyrWeather.1.5.7.apk`](https://github.com/JimKapsalis/Zephyr-Weather/releases/tag/v1.5.7)

### 🛰️ 100% Real Live Weather Radar Layers
- **Live EUMETSAT Satellite IR Clouds & 12h Cloud Grids**: Real-time Meteosat IR 10.8µm satellite cloud cover across Europe/Med/Africa plus bilinear 12-hour Open-Meteo spatial cloud grids worldwide.
- **Real Curved Wind Vector Streamlines & Spatial Thermal Maps**: Runge-Kutta (RK2) curved streamlines computed from real regional `(u, v)` wind fields and live spatial thermal heatmaps with NW/NE/SW/SE temperature probes alongside RainViewer live Doppler precipitation.

### 🎯 4-Agency Super-Ensemble + Live METAR Ground-Station Calibration
- **4-Agency NWP Fusion**: Activates regional high-resolution 4th super-models (**Météo-France AROME**, **NOAA HRRR/GFS**, **JMA MSM**) alongside **HR-LAM**, **ECMWF IFS 0.25°**, and **DWD ICON**, with exact ISO-timestamp alignment across all models.
- **Live Airport METAR Calibration**: Assimilates real-time NOAA Aviation Weather Center ground-station thermometers, hygrometers, barometers, anemometers, and rain observations with elevation lapse-rate adjustment and Cressman distance/elevation weighting.

### 🪟 Transparent Animated Navigation Bar & Zero-Lag UI
- **Crystal-Clear Transparent Liquid Glass Dock**: Removed the dark black bottom backdrop and opaque capsule fill; added a spring-gliding liquid glass indicator pill, traveling top caustic glint, haptic feedback, and distinct per-tab micro-animations.
- **Zero-Lag GPU Rendering**: Cached shimmer brushes (`drawWithCache`), frame-paced shared animated weather icons, GPU-only chart animations, and scroll-aware animation pausing.

### 🔋 Minimal Background RAM, Battery & Storage + 1-Minute Live Cameras
- **Aggressive Background Eviction**: Immediately releases all radar, webcam, grid, METAR, and sky bitmap caches plus idle OkHttp sockets when entering the background.
- **Ultra-Low Battery & GZIP Storage**: Battery-not-low Doze flex scheduling (`10–15m` sync flex, `12h` update checks), post-job socket eviction, and GZIP-compressed disk cache (`.json.gz`, ~85% smaller on-device storage).
- **Guaranteed 1-Minute Live Camera Refresh**: Explicit 60-second refresh tick + `CacheControl.FORCE_NETWORK` cache eviction keeps both gallery cards and fullscreen HD camera feeds fresh every minute.

---

## [v1.5.6] — Build 28

### 📦 Release Assets
- **Package ID**: `com.jimkapsalis.zephyrweather`
- **GitHub Releases Asset**: [`ZephyrWeather.1.5.6.apk`](https://github.com/JimKapsalis/Zephyr-Weather/releases/download/v1.5.6/ZephyrWeather.1.5.6.apk)

### 🐛 Bug Fixes & Live Camera Reliability
- **Fixed 2-Hour Camera Time Offset (UTC → Local Time)**: Properly parsed Windy API v3 ISO-8601 UTC capture timestamps into your local device timezone with bilingual relative freshness labels (e.g. `12:24 • 2m ago` / `12:24 • πριν 2 λ.`) and last sync time in the Cameras header.
- **Instant Resume Sync & Expired Token Renewal**: Returning from the background now immediately refreshes stale cameras (`>= 55s`) and expired 10-minute Windy image tokens without waiting for the 60-second timer or the 3-minute weather throttle.
- **True 1-Minute Auto-Refresh & No-Cache Fetching**: Added `Cache-Control: no-cache` headers to Windy API & snapshot refreshes, epoch-aware image cache validation, and 60-second Windy token renewal inside the fullscreen camera dialog.
- **Flicker-Free Manual & Silent Frame Swaps**: Cleared stale snapshot cache on explicit manual refresh and resolved fullscreen cameras by ID so live cards and dialogs seamlessly swap to fresh frames without blanking out.

---

## [v1.5.5] — Build 27

### 📦 Release Assets
- **Package ID**: `com.jimkapsalis.zephyrweather`
- **GitHub Releases Asset**: [`ZephyrWeather.1.5.5.apk`](https://github.com/JimKapsalis/Zephyr-Weather/releases/tag/v1.5.5)

### 📷 Worldwide Live Cameras Fix, Classic Animated Icons & Memory/APK Optimization
- **Fixed Windy Webcams API v3 Parsing & GitHub Release Builds**: Added resilient JSON parsing for nested Windy API v3 `player` payloads and upgraded GitHub Actions to JDK 21 + Gradle 9.3.1 so official `ZephyrWeather.1.5.5.apk` releases build and publish with live cameras ready out of the box.
- **Classic Animated Vector Icons & Photorealistic Skies**: Preserved the original crisp animated vector weather icons and photorealistic WebP sky backdrops with seamless loops and zero-allocation animation caching.
- **Lower RAM & Smaller Release APK**: Tightened webcam & radar tile memory caches (`RGB_565` decoding + KB-bounded LRU ceilings + background memory trims) and enabled stronger R8 DEX shrinking.

---

## [v1.5.1] — Build 26

### 📦 Release Assets
- **Package ID**: `com.jimkapsalis.zephyrweather`
- **GitHub Releases Asset**: [`ZephyrWeather.1.5.1.apk`](https://github.com/JimKapsalis/Zephyr-Weather/releases/tag/v1.5.1)

### 📷 Worldwide Live Cameras, 1-Minute Auto-Refresh & GitHub Secret Injection Fix
- **Bulletproof Windy Webcams Key Injection**: GitHub Actions now reads `WINDY_WEBCAMS_API_KEY` from Repository Secrets or Variables before Gradle starts, strips stray quotes/prefixes, and forces a fresh uncached `BuildConfig` for every release APK.
- **Automatic 1-Minute Camera Refresh**: Live cameras update silently every 60 seconds while viewing the **Cameras** tab.
- **Smooth Scrolling, Continuous Weather Animations & Fresh 2-Step Setup**: Eliminated scroll frame drops across all 5 tabs, fixed weather animations to loop continuously, reworded the bilingual onboarding setup screen, and ensured the What's New dialog opens strictly once per update.

---

## [v1.5.0] — Build 25

### 📦 Release Assets
- **Package ID**: `com.jimkapsalis.zephyrweather`
- **GitHub Releases Asset**: [`ZephyrWeather.1.5.0.apk`](https://github.com/JimKapsalis/Zephyr-Weather/releases/tag/v1.5.0)
- **Public Assets Bundle**: [`public/assets/ZephyrWeather.1.5.0.apk`](./public/assets/ZephyrWeather.1.5.0.apk)
- **Bundled Release Folder**: [`releases/ZephyrWeather.1.5.0.apk`](./releases/ZephyrWeather.1.5.0.apk)
- **Root APK Bundle**: [`ZephyrWeather.1.5.0.apk`](./ZephyrWeather.1.5.0.apk)

### 📷 New Dedicated Live Cameras Tab & Redesigned 5-Tab Liquid Glass Navigation Bar
- **Dedicated `Cameras` (`Κάμερες`) Tab**: Explore live interactive sky webcams around any town worldwide right inside Zephyr Weather with **Town (11×) / Region (9×) / Country (7×)** zoom presets, one-tap recenter, fullscreen live camera viewer, live sky telemetry (Temperature, Cloud Cover, Visibility), and native **Windy Webcams API v3** HD snapshots (*Webcams provided by Windy.com*).
- **Redesigned 5-Tab Liquid Glass Floating Dock**: Elevated translucent floating crystal-glass navigation bar with multi-color 3D Liquid Glass icons (**Forecast**, **Radar**, **Cameras**, **Cities**, **Settings**), caustic specular top-rim shine, per-tab chromatic active capsules, spring-animated icon lift, and a live emerald update indicator dot on **Settings**.

### 🔄 Background GitHub Auto-Updater & Automatic Post-Update "What's New" Changelog
- **Doze-Friendly Background Update Search (`AppUpdateBackgroundJobService`)**: Automatically checks GitHub Releases every 6 hours in the background (with a Settings toggle, last-checked clock timestamp, reboot persistence, and instant foreground hydration) and sends a deduplicated one-tap notification whenever a newer APK is published.
- **Automatic "What's New" Changelog Modal**: Existing users upgrading to a new release automatically see a curated, bilingual Liquid Glass **What's New** dialog once per build (and can reopen it anytime from **Settings**).

### ⚡ Unified Cross-Device Town Data, Guided 2-Step Setup & GPU Fade-In Choreography
- **Consistent Town Forecasts Across Devices**: Deterministic `0.02°` grid snapping, single canonical Open-Meteo model alignment, and server-timestamp indexing ensure everyone checking the same town sees matching live weather.
- **Guided 2-Step First Setup & Smooth Reveal**: Introduces Zephyr Weather & creator Jim Kapsalis before location setup, paired with silky GPU-accelerated fade-in choreography across all 5 tabs.

---

## [v1.4.8] — Build 23

### 📦 Release Assets
- **Package ID**: `com.jimkapsalis.zephyrweather`
- **GitHub Releases Asset**: [`ZephyrWeather.1.4.8.apk`](https://github.com/JimKapsalis/Zephyr-Weather/releases/tag/v1.4.8)
- **Public Assets Bundle**: [`public/assets/ZephyrWeather.1.4.8.apk`](./public/assets/ZephyrWeather.1.4.8.apk)
- **Bundled Release Folder**: [`releases/ZephyrWeather.1.4.8.apk`](./releases/ZephyrWeather.1.4.8.apk)
- **Root APK Bundle**: [`ZephyrWeather.1.4.8.apk`](./ZephyrWeather.1.4.8.apk)

### 🪪 Permanent Package ID, Ultra-Slim R8 ARM-Only APK & Clean Release Tags
- **Dedicated Application ID**: Migrated from template `com.example` to permanent `com.jimkapsalis.zephyrweather` (including background sync broadcast actions).
- **Minified ARM-Only Release Pipeline**: Switched release packaging & GitHub Actions CI to build R8-minified, resource-shrunk `app-release.apk` targeting `arm64-v8a` and `armeabi-v7a` only (dropping `x86`/`x86_64`), paired with compact WebP sky backdrops (~150 KB total) decoded in `RGB_565` and zero `material-icons-core` bloat.
- **Strict `vX.Y.Z` Release Tags**: CI now extracts `versionName` directly from `app/build.gradle.kts` and enforces exact `vX.Y.Z` GitHub release tags (`v1.4.8`), while the in-app updater prioritizes strict semantic tags over legacy irregular tags.

---

## [v1.4.7] — Build 22

### 📦 Release Assets
- **GitHub Releases Asset**: [`ZephyrWeather.1.4.7.apk`](https://github.com/JimKapsalis/Zephyr-Weather/releases/tag/v1.4.7)
- **Public Assets Bundle**: [`public/assets/ZephyrWeather.1.4.7.apk`](./public/assets/ZephyrWeather.1.4.7.apk)
- **Bundled Release Folder**: [`releases/ZephyrWeather.1.4.7.apk`](./releases/ZephyrWeather.1.4.7.apk)
- **Root APK Bundle**: [`ZephyrWeather.1.4.7.apk`](./ZephyrWeather.1.4.7.apk)

### ⚡ Zero-Lag 60/120fps Scrolling Engine Overhaul
- **Scroll-Aware Animation Pausing**: Automatically pauses background rain/snow particle canvas loops and shared icon animation clocks while flinging or scrolling through Forecast, Radar, Cities, and Settings (`LocalWeatherAnimationsPaused`), restoring silky-smooth 60/120fps scrolling with zero frame drops.
- **Lazy 10-Day Forecast Slices**: Replaced the single giant non-lazy 10-Day Forecast container with true per-day `LazyColumn` glass slice items so Compose only measures and draws rows actually on screen.
- **Immutable State & Zero-Allocation Scrolling**: Annotated core weather data models (`@Immutable`), memoized background sky brushes and hero text styles, cached the sky backdrop onto a GPU `RenderNode` layer, hoisted chart fill gradients out of draw loops, and streamlined hourly pills and Settings cards for ultra-lightweight scrolling.

### 🧩 4 Weather-Reactive Liquid Glass Home Screen Widgets + Widget Studio
- **Zephyr Glance (`2×2`)**, **Zephyr Chrono (`4×2`)**, **Zephyr Horizon (`4×2`)**, and **Zephyr Command (`4×3`)** — built from scratch with 3-layer translucent Liquid Glass drawables that dynamically shift tint for Clear Day, Sunset Dusk, Rain Storm, and Starlit Midnight.
- **Visual Liquid Glass Widget Studio**: Live interactive widget previews powered by your active city's real weather in **Settings** with one-tap **Add** pinning (`requestPinAppWidget`).

### 👆 Full-Screen Swipe Between Saved Cities
- **Swipe Anywhere on Forecast**: Wrapped the entire Forecast dashboard in a zero-overhead `HorizontalPager` (`beyondViewportPageCount = 0`) so you can swipe left/right anywhere on the screen to jump smoothly between your GPS location and saved cities with zero visual clutter.

### 🪶 Smaller APK, Lower Storage & Low-RAM Engine
- **~5 MB Smaller APK**: Removed the unused 1.35 MB fallback map photo and duplicate hero image, optimized all 7 sky backdrops from 3.24 MB down to ~357 KB, stripped 78+ unused library locale packs (`resourceConfigurations = ["en", "el"]`), excluded redundant metadata, and enabled R8 minification & resource shrinking for release builds.
- **Dramatically Lower RAM & Disk Usage**: Cut radar & map tile RAM cache ceilings from ~72 MB down to ≤10 MB using KB-bounded `LruCache`s and `RGB_565` opaque basemaps, recycled temporary tile canvases immediately, bounded sky backdrop RAM to 2 entries, capped disk weather cache to 12 recent files, shared a single `OkHttpClient` pool, and added `ZephyrApplication.onTrimMemory` to automatically release bitmap caches when backgrounded.

### 🗺️ Instant Real-Location Weather Radar & Hardened GitHub Updater
- **Zero USA / Placeholder Flash**: Eliminated the static fallback map image and added synchronous cache reads plus automatic background radar tile pre-warming so the **Radar** tab opens straight to your real location.
- **Reliable `v1.4.7` APK Export & Updater**: Cleanly exports `ZephyrWeather.1.4.7.apk` and automatically removes stale prior-version APKs across root, `releases/`, and `public/assets/`.

---

## [v1.4.6] — Build 20

### 📦 Release Assets
- **GitHub Releases Asset**: [`ZephyrWeather.1.4.6.apk`](https://github.com/JimKapsalis/Zephyr-Weather/releases/tag/v1.4.6)
- **Public Assets Bundle**: [`public/assets/ZephyrWeather.1.4.6.apk`](./public/assets/ZephyrWeather.1.4.6.apk)
- **Bundled Release Folder**: [`releases/ZephyrWeather.1.4.6.apk`](./releases/ZephyrWeather.1.4.6.apk)
- **Root APK Bundle**: [`ZephyrWeather.1.4.6.apk`](./ZephyrWeather.1.4.6.apk)

### 🧩 4 Brand-New Weather-Reactive Liquid Glass Home Screen Widgets (Built From Scratch)
- **Complete Widget Rebuild**: Removed all 5 legacy widgets, layouts, and drawables and engineered **4 brand-new Liquid Glass Home Screen Widgets** from the ground up with 3-layer translucent glass surfaces (`34dp` rounded corners, caustic diagonal highlight blooms, inner specular meniscus rims, and frosted droplet capsules).
- **Dynamic Weather-Reactive Glass Tints**: Every widget automatically shifts its Liquid Glass finish to match live local conditions — **Clear Day Sapphire-Aqua**, **Sunset Dusk Amber**, **Rain Storm Slate-Cyan**, and **Starlit Midnight Crystal**.
- **The 4 New Widgets**:
  1. **Zephyr Glance (`2×2`)** — City + weather icon, crisp hero temperature, condition label, and a bottom Liquid Glass capsule with High/Low and rain probability.
  2. **Zephyr Chrono (`4×2`)** — Giant live `TextClock` with date & day period paired with current weather and a **5-hour Liquid Glass forecast strip** featuring a glowing active `Now` capsule and rain %.
  3. **Zephyr Horizon (`4×2`)** — City header with live sunrise/sunset window, specular **US AQI** badge, current temperature, and **5 vertical Liquid Glass day capsules** with high/low and rain %.
  4. **Zephyr Command (`4×3`)** — Flagship all-in-one dashboard with live `TextClock`, current hero weather, **3 telemetry capsules** (`Feels Like`, `Wind`, `Humidity · AQI`), a **4-hour strip**, and a **4-day compact outlook**.
- **New Liquid Glass Widget Studio in Settings**: Replaced the text gallery with live visual mini Liquid Glass widget previews powered by your active city's live weather and one-tap **Add** pinning (`requestPinAppWidget`).

### 🗺️ Instant Real-Location Weather Radar Fix
- **Zero Wrong-Location / USA Flash**: Removed the generic static fallback map photo from `LiveWeatherRadarCanvas`, replacing it with a sleek dark meteorological coordinate grid displaying your real city name while tiles load.
- **Instant Cache Reads & Background Pre-Warming**: `SatelliteTileLoader` now reads cached map tiles synchronously on frame 1 and pre-warms your real location's radar mosaic in the background as soon as weather loads, so opening the **Radar** tab shows your real location immediately.
- **Tighter Emulator Mock GPS Filtering**: Broadened mock US centroid & emulator default coordinate filtering so the radar never briefly opens in the USA before switching to your real location.

---

## [v1.4.5] — Build 19

### 📦 Release Assets
- **GitHub Releases Asset**: [`ZephyrWeather.1.4.5.apk`](https://github.com/JimKapsalis/Zephyr-Weather/releases/tag/v1.4.5)
- **Public Assets Bundle**: [`public/assets/ZephyrWeather.1.4.5.apk`](./public/assets/ZephyrWeather.1.4.5.apk)
- **Bundled Release Folder**: [`releases/ZephyrWeather.1.4.5.apk`](./releases/ZephyrWeather.1.4.5.apk)
- **Root APK Bundle**: [`ZephyrWeather.1.4.5.apk`](./ZephyrWeather.1.4.5.apk)

### 🧩 Reworked 5 Liquid Glass Home Screen Widgets + In-App Widget Gallery
- **Liquid Glass Redesign**: Reworked all 5 native Android home-screen widgets with 3-layer translucent liquid glass drawables (`32dp` rounded corners, diagonal refraction sheen, and inner specular meniscus rims) plus luminous capsule pills.
- **Richer Live Widget Data**: Added a live **Feels Like / Humidity / Wind** telemetry bar on **Full Forecast & Clock (`4×3`)**, per-hour rain percentages on **Hourly Forecast & Clock (`4×2`)**, per-day rain percentages on **5-Day Forecast (`4×2`)**, live temperature on **Glass Clock (`2×2`)**, and refined AQI + wind readout on **Glass Weather (`2×2`)**.
- **Clean Wording & One-Tap Pinning**: Reworded all 5 widgets across English & Greek and added a dedicated **Home Screen Widgets (5)** Liquid Glass gallery card in **Settings** with live previews and one-tap **Add** pinning.

### ✨ Restored Smooth Animated Weather Icons
- **Zero-Recomposition Draw-Phase Animations**: Restored smooth continuous sun ray, cloud drift, raindrop, snow, and lightning weather icon animations using a shared draw-phase animation clock so Forecast cards stay animated while keeping 60/120fps scrolling completely lag-free.

### 🚀 Hardened GitHub Releases App Updater
- **Smart Semantic Version Resolution**: Scans all GitHub Releases and selects the highest semantic version automatically (`resolveBestGitHubRelease`), falling back cleanly to `releases/latest` if needed.
- **Reliable APK Downloads**: Sanitizes APK filenames, uses Android `DownloadManager` with automatic app-storage fallback, and falls back to launching the direct browser APK download intent if `DownloadManager` is unavailable.

### 🐛 Fixes & Polish
- **Clean Forecast Dashboard & Frosted Glass UI**: Preserved the crystal-clear frosted dark-glass Hero card, ultra-translucent floating bottom nav bar (with static non-rotating Settings icon), Solar & Moon Horizon observatory, and live 10-hour trend sparklines.
- **Clean APK Export Pipeline**: Automatically selects the newest compiled debug APK and removes stale prior-version APKs (`v1.4.1` and older) across root, `releases/`, and `public/assets/`.

---

## [v1.4.1] — Build 18

### 📦 Release Assets
- **GitHub Releases Asset**: [`ZephyrWeather.1.4.1.apk`](https://github.com/JimKapsalis/Zephyr-Weather/releases/tag/v1.4.1)
- **Public Assets Bundle**: [`public/assets/ZephyrWeather.1.4.1.apk`](./public/assets/ZephyrWeather.1.4.1.apk)
- **Bundled Release Folder**: [`releases/ZephyrWeather.1.4.1.apk`](./releases/ZephyrWeather.1.4.1.apk)
- **Root APK Bundle**: [`ZephyrWeather.1.4.1.apk`](./ZephyrWeather.1.4.1.apk)

### 🌙 Sunset, Solar & Moon Horizon Card
- **Live Moon Arc & True-Phase Lunar Disc**: Upgraded the Sunset & Solar Horizon card to display the Moon's live trajectory arc across the sky alongside a mathematically accurate Moon Phase disc (New Moon, Waxing/Waning Crescent, First/Last Quarter, Waxing/Waning Gibbous, Full Moon), illumination percentage, Full Moon countdown, and **Moonrise / Moonset** times in English & Greek.

### 📈 Live Trend Sparklines & Trend Pills on Weather Cards
- **10-Hour Trend Sparklines**: Added smooth, zero-allocation trend sparkline graphs and color-coded **`↑ Rising` / `↓ Falling` / `→ Steady`** pills (`↑ Άνοδος` / `↓ Πτώση` / `→ Σταθερό`) to the **Wind**, **Humidity**, **UV Index**, and **Pressure** Bento cards.
- **Multi-Day Forecast Trend**: Added a **`↑ Warming` / `↓ Cooling` / `→ Steady`** trend pill to the 10-Day Forecast card header.

### ⚡ 60/120fps Smooth Scrolling & Static Navigation Bar
- **Stopped Settings Icon Rotation**: Removed continuous spinning/wobbling animations from the Settings tab and all bottom navigation bar icons.
- **Zero-Lag Scrolling**: Decoded full-screen sky photos unscaled (`inScaled = false`, `inSampleSize = 2`), removed idle app-wide 60fps animation loops on Radar/Cities/Settings, gated sky particles to active rain/snow only, switched scrolling list icons & chips to a zero-allocation static path, and removed `IntrinsicSize.Max` double-measure stalls.

### 🐛 Bug Fixes
- **Live Day/Night Horizon Sync**: Fixed the Sunset, Solar & Moon Horizon card to use the city's live local clock (`resolveIsNightForClock`) so Sun/Moon mode flips accurately at exact sunrise and sunset even on cached data.
- **Accurate Rain Expected Timing & Probability**: Fixed `RainExpectedCard` so it no longer inflates low rain probability to `30%` and cleanly distinguishes *"Rain possible this hour"* from upcoming hourly rain times.
- **Compact & Greek Bento Card Layout**: Positioned trend badges neatly next to the primary metric value so Greek titles never clip or collide on compact phone widths.
- **Emulator Launch Reliability**: Removed full-screen offscreen layer compositing and switched cached sky textures to universal `ARGB_8888` for reliable instant startup across all Android devices and emulators.

---

## [v1.4.0] — Build 17

### 📦 Release Assets
- **GitHub Releases Asset**: [`ZephyrWeather.1.4.0.apk`](https://github.com/JimKapsalis/Zephyr-Weather/releases/download/v1.4.0/ZephyrWeather.1.4.0.apk)

### 🗺️ Completely Reworked Live Weather Radar System
- **Full-Width Interactive Weather Map**: Replaced the cramped circular sonar UI with a full-width rounded interactive radar map supporting pinch-to-zoom, pan, double-tap zoom, and **Country / Region / City / Town** range presets.
- **Keyless ArcGIS Basemaps (Dark / Satellite / Streets)**: Replaced CartoDB with zero-API-key **ArcGIS World Dark Gray Base + Reference**, **World Imagery Hybrid**, and **World Street Map** tiles for crisp, watermark-free global maps.
- **Live RainViewer Doppler & Animated Playback**: Streams real-time global RainViewer precipitation frames at RainViewer's supported zoom ceiling with accurate sub-cropping for City/Town zoom, error-tile filtering, **Play / Pause** radar animation, auto-scrolled live timestamp chips, and aerodynamic wind flow streamlines.
- **Clean Bilingual Wording**: Reworded all radar layers (*Precipitation / Βροχή*, *Wind Flow / Άνεμος*, *Cloud Cover / Νεφοκάλυψη*, *Temperature / Θερμοκρασία*), controls, and weather labels across English & Greek.

### 🌧️ New "Rain Expected" Card
- **Placed Directly Below the 24-Hour Hourly Forecast**: Highlights active rain, the exact upcoming hour rain is expected, or the next rainy day in the outlook alongside a 6-hour rain chance bar strip and one-tap **`Radar →`** button.

### 🌅 Photorealistic Live Sunrise, Sunset & Weather Skies + Moon Horizon
- **Real-Time Dawn & Dusk Horizon Glow**: Photorealistic 9:16 sky photography with minute-by-minute sunrise and sunset color progression paired with clean frosted dark-glass cards and zero background clutter inside cards.
- **Sunset, Solar & Moon Horizon Card**: Upgraded the Solar Horizon card with a live astronomical Moon trajectory arc, true-phase lunar disc renderer (New, Crescent, Quarter, Gibbous, Full), illumination percentage, Full Moon countdown, and **Moonrise / Moonset** times in English & Greek.
- **Live Trend Sparklines & Badges on Weather Cards**: Added real-time 10-hour sparkline trend graphs and rising/falling/steady trend pills to the Wind, Humidity, UV, and Pressure Bento cards plus a multi-day warming/cooling trend pill on the 10-Day Forecast card.

### ⚡ 60/120fps Smooth Scrolling & Static Navigation Bar
- **Zero-Lag Scrolling Across All Tabs**: Decodes full-screen sky photography unscaled in lightweight `RGB_565` cached GPU memory, caches the static sky layer offscreen, restricts background precipitation particles to active rain/snow only, switches scrolling list icons & hourly pills to a zero-allocation static path, removes `IntrinsicSize.Max` double-measure passes, and eliminates idle 60fps animation loops on Radar, Cities, and Settings.
- **Steady Bottom Navigation Icons**: Removed continuous icon rotation and wobble from the Settings tab and all bottom navigation items so navigation icons stay crisp and still.

---

## [v1.3.8] — Build 16

### 📦 Release Assets
- **GitHub Releases Asset**: [`ZephyrWeather.1.3.8.apk`](https://github.com/JimKapsalis/Zephyr-Weather/releases/tag/v1.3.8)
- **Public Assets Bundle**: [`public/assets/ZephyrWeather.1.3.8.apk`](./public/assets/ZephyrWeather.1.3.8.apk)
- **Bundled Release Folder**: [`releases/ZephyrWeather.1.3.8.apk`](./releases/ZephyrWeather.1.3.8.apk)
- **Root APK Bundle**: [`ZephyrWeather.1.3.8.apk`](./ZephyrWeather.1.3.8.apk)

### 🔋 Zero-Lag Instant Open & Ultra-Low-Power Background Sync
- **Persistent Full-Bundle Disk Cache (`WeatherBundleDiskCache`)**: Atomically persists full live `CityWeatherBundle` snapshots to app-private storage during both foreground and background syncs so opening Zephyr renders real up-to-date weather on frame 1 with zero startup loading lag or synthetic preview flashes.
- **Doze-Batched Flex `JobScheduler` Sync**: Upgraded background periodic sync to use API 24+ flex intervals (`setPeriodic(interval, flex)`), Battery Saver awareness (`30 min` cadence + battery-not-low constraint), lightweight 2-model background fetches, 30m/2h AQI caching, and tight HTTP/2 socket pooling (`ConnectionPool(4, 30s)`) to slash radio wake battery drain.
- **Zero Main-Thread Disk Stalls**: Converted all `WeatherPreferences` writes to non-blocking `apply()`, guarded legacy DB cleanup with a one-time flag, deferred cold-start network work past opening frames, and throttled GitHub release checks to once every 12 hours.

### 🎯 Precision 4-Model Ensemble & Meteorological Fixes
- **4-Model Parallel Consensus + 15-Minute Nowcast**: Fuses Open-Meteo Best-Match, **ECMWF IFS 0.25°**, **DWD ICON Seamless**, and **NOAA GFS Seamless** with 15-minute live precipitation nowcasting across current, hourly, and 10-day forecasts.
- **Meteorological Accuracy Upgrades**: Added circular wind-direction vector averaging, 3-hour barometric pressure tendency (`Rising ↑` / `Steady →` / `Falling ↓`), corrected wind unit conversions, nighttime `UV = 0` clamping, unbiased cloud-cover & gust consensus, and dew point comfort ratings.

### 💎 Bold Filled Typography, Balanced Hero & 60/120fps Motion
- **Bold, Filled Words & Numbers**: Fixed static font-weight synthesis for bundled `Manrope` and `Inter` fonts and boosted text contrast across Forecast, Bento telemetry cards, Radar, and Cities so every word and number reads solid and crisp.
- **Clean, Balanced Layout**: Refined hero temperature sizing and removed cluttered model tags from the hero card while keeping full multi-model accuracy active under the hood.
- **Zero Per-Frame Skia Shader Allocations & GPU Offscreen Sky Caching**: Locked 60/120fps scrolling with zero per-frame `Brush`/`FloatArray` allocations, `CompositingStrategy.Offscreen` sky caching, memoized glass surfaces, GPU-animated weather & navigation icons, and an ultra-transparent frosted-glass floating dock.

---

## [v1.3.7] — Build 15

### 📦 Release Assets
- **GitHub Releases Asset**: [`ZephyrWeather.1.3.7.apk`](https://github.com/JimKapsalis/Zephyr-Weather/releases/tag/v1.3.7)
- **Bundled Release Folder**: [`releases/ZephyrWeather.1.3.7.apk`](./releases/ZephyrWeather.1.3.7.apk)
- **Public Assets Bundle**: [`public/assets/ZephyrWeather.1.3.7.apk`](./public/assets/ZephyrWeather.1.3.7.apk)
- **Root APK Bundle**: [`ZephyrWeather.1.3.7.apk`](./ZephyrWeather.1.3.7.apk)

### 🌦️ Weather Data Accuracy & Cache Integrity
- **Honest Hourly & Daily Precipitation Probabilities**:
  - Removed aggressive probability division (`prob / 5`) on partly cloudy/overcast hours so imminent rain chances remain accurate.
  - Raised precipitation-code promotion thresholds so dry `0.0 mm` cloudy days with modest rain probability are no longer misrepresented as active rain (`WMO 61`).
- **Mountain Elevation Lapse-Rate Parity on Daily Feels Like**:
  - Applied `lapseRateCorrectionC` to `apparentMaxC` and `apparentMinC` in the 10-Day forecast so Feels Like highs/lows match actual elevated-station highs/lows.
- **No Offline Fallback Cache Poisoning**:
  - `fetchWeatherForCity()` now only populates the 5-minute memory cache and updates Room DB when `bundle.isLiveNetwork == true`, allowing instant live retry after brief network drops.
- **Preserved Cached Rain & Day/Night States**:
  - Removed legacy startup & fallback code that overwrote cached rain weather codes (`51–67`, `80–82`) back to Partly Cloudy (`2`), and replaced hardcoded `2026-11-14` fallback timestamps with the live local timezone date.
- **More Reliable Cellular/4G Ensemble Fetching**:
  - Increased parallel Open-Meteo primary (`4.5s`), fallback (`3.0s`), ECMWF IFS secondary (`2.4s`), and Air Quality (`2.0s`) timeouts for higher live-data hit rates without slowing down fast connections.

### 🐛 Bug Fixes, Background Sync & Performance
- **Fixed Home Screen Widget `goAsync()` Race Condition**:
  - Added `syncAndPushWidgetStateSuspend()` with an `8.5s` timeout guard and awaited it inside `onUpdate()` across all 5 `AppWidgetProvider` implementations before calling `pendingResult.finish()`.
- **Reliable Background Weather Sync**:
  - Background `JobScheduler` / `AlarmManager` sync now runs unconditionally (even when severe notifications are off) with `forceRefresh = true` and a 10-minute minimum fetch gap so forecasts & widgets stay up to date.
- **Zero-Lag Startup & No Location Screen Flash**:
  - Prevented `LocationSetupSearchingScreen` from flashing on cold start while Room DB loads saved cities, and disabled continuous icon animation on small forecast list rows for smoother scrolling.
- **Hardened GitHub Releases Updater**:
  - Added `isRemoteSameOrNewer` version protection in `syncLiveGitHubReleaseStats()`, eliminated a stale `ZephyrWeather.1.3.5.apk` update-notification URL, and centralized version constants (`v1.3.7`, `Build 15`, `ZephyrWeather.1.3.7.apk`).
- **Preserved Build 14 Dark-Glass Visual Identity**:
  - Kept the exact top action pills (emerald GPS, cyan EN/ΕΛ, amber °C/°F), translucent dark-glass bottom navigation bar with gold-cyan accent, pure rain percentage badges, and streamlined Forecast tab ending cleanly at **Sunset & Solar Horizon**.

---

## [v1.3.6] — Build 14

### 🚀 Added & Upgraded
- **Native Android `DownloadManager` APK Downloader**:
  - Upgraded `openGitHubReleaseDownload()` to query the live GitHub Releases API, dynamically resolve the `.apk` asset's `browserDownloadUrl`, and enqueue a direct system download to `Downloads` with progress notifications and browser fallback.
- **Strict GPS & Notification Permission Verification (`ON_RESUME`)**:
  - Real-time lifecycle verification for `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, and `POST_NOTIFICATIONS` with live **Granted / Not Granted** indicators.
- **Clean Rain Probability Badges (`%`) & Streamlined Forecast Layout**:
  - Displays pure rain probability percentages next to weather icons and ends the Forecast tab cleanly at the **Sunset & Solar Horizon** card.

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
- Added live Doppler precipitation radar map with satellite hybrid view, interactive zoom (`1×–5×`), and 12-hour timeline playback.
- Added Greek (`Ελληνικά`) and English (`English`) instant in-app localization toggle.
- Added Greek elevation microclimate lapse-rate corrections (`-6.5°C / 1000m`) for mountain villages and islands.

---

## [v1.2.0] — Build 8
- Added interactive 24-Hour Horizon temperature curve with smooth Bezier path rendering and touch scrubbing.
- Added 4-card Environmental Bento Grid (Wind & Gusts, Humidity & Dew Point, UV Radiation, Barometric Pressure & Visibility) and Sunset & Solar Horizon trajectory arc.
- Added 5 Android Home Screen Weather & Clock Widgets.

---

## [v1.0.0] — Build 1
- Initial release of **Zephyr Weather** with Room offline cache, multi-city bookmarking, and Material 3 dark atmospheric glass UI.

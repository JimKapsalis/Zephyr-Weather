## Zephyr Weather v1.5.11 (Build 33)

### 🎯 Forecast Accuracy Upgrades
- **Time-Aligned 4-Model Hourly Fusion**: Fixed 33 hour-offset misalignments across ECMWF, ICON, and GFS for precipitation, rain probability, snow, wind speed, gusts, direction, cloud cover, freezing level, weather code, UV index, and humidity.
- **Metric-Aware Outlier Filtering**: Tuned inverse-variance outlier dampening separately per variable (e.g., tighter thresholds for precipitation/snow spikes and temperature, realistic spread tolerances for wind, pressure, cloud cover, and humidity).
- **METAR Elevation Lapse-Rate Calibration**: Re-enabled clamped ISA environmental lapse-rate correction (`0.0065 °C/m`, capped at `±2.0°C`) when adjusting nearby airport METAR observations to elevated or coastal towns.
- **Smoother 3-Hour Live Station Bias Decay**: Extended Kalman-style live METAR bias decay cleanly across `+1h`, `+2h`, and `+3h` for both temperature and relative humidity.
- **Live Ensemble Spread Confidence**: The 4-Model Super-Ensemble card now computes Match % from real inter-model temperature spread and active source count, showing live `±spread • src` telemetry.

### ✨ New Features & Improvements
- **12-Hour / 24-Hour Clock Option**: Switch between 24h (default) and 12h clock formats in Settings, synced across the hero header, dials, and home screen widgets.
- **Redesigned Home Screen Widgets**: Upgraded all 4 Liquid Glass widgets with sharper daylight solar progress, dynamic AQI badges, rain chips, and 12h/24h `TextClock` support.
- **Android 16–18 Live Updates Readiness**: Added promoted ongoing severe alert notification support (`POST_PROMOTED_NOTIFICATIONS`) with safe compatibility fallbacks.
- **Reworked Radar & Live Telemetry Dock**: Upgraded the radar viewport, frame prefetching, smart scroll/pinch gestures, unit-aware telemetry readouts, and dynamic wind compass.
- **Cloud-Only Icons & Dynamic Cloud Backgrounds**: Added pure overcast day, partly cloudy night, and overcast night icons across the app and widgets, promoted 85%+ cloud cover to overcast, and added realistic overcast day and cloudy night sky backgrounds with live drifting clouds.
- **Silent Background Webcam Verification & Cleaner Hero UI**: Removed the visible "Cam verified" badge while keeping background sky verification and hardened Windy image loading.

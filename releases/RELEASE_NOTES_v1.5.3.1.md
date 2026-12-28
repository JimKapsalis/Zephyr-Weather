## Zephyr Weather v1.5.3.1 (Build 37)

### Radar Enhancement
- **Next 12 Hours Chance of Rain**: Added an interactive 12-hour chance-of-rain bar breakdown and a **Next 12h Rain Chance** peak/total summary directly inside the Radar tab's Precipitation & Visibility card. Tapping any hour jumps straight to that forecast hour on the radar map.

### Full Codebase Bug & Crash Fixes
- **UI & Canvas Crash Prevention**: Guarded narrow/zero-width bounds and edge ranges in `TenDayRangeBar` and `ZephyrTelemetryBar` so extreme temperature spans or layout transitions never throw `IllegalArgumentException`.
- **Wind Direction & Distance Safety**: Normalized negative wind degrees in `CurrentWeatherTelemetry.windCardinal` and Sahara dust calculations, and clamped Haversine math in `WebcamRepository` to prevent `NaN` on antipodal coordinates while bounding in-memory cache growth.
- **Satellite Memory & Grid Accuracy**: Recycled invalid and intermediate RainViewer/satellite tile bitmaps in `finally` blocks to eliminate bitmap memory leaks, and returned `null` instead of fake all-zero grids when multi-coordinate grid fetches fail.
- **Homonym Cities & Disk Cache Integrity**: Restricted Greek canonical city IDs strictly to Greek coordinates (so e.g. Athens, GA no longer collides with Athens, Greece), fixed homonym city deletion, synchronized `WeatherBundleDiskCache` writes with unique temp files, cleared disk cache on city deletion, and cancelled stale load jobs on model switches.
- **Timezones, Wall-Clock Alignment & Astronomy**: Fixed `sunProgressFraction` resetting to noon on cached bundles, aligned cached widget bundles to wall-clock time, fixed 3-hour pressure trend multi-model time offsets, hardened ISO sunrise/sunset parsing in `LunarAstronomy`, and switched the Solar/Lunar Observatory card to a live ticking clock.
- **12-Hour Clock, Units, Localization & Touch Targets**: Applied 12h/24h formatting to the top bar clock, camera sync timestamp, background updater check time, commute cards, and severe weather alert onset times; added `inHg` support to the analog barometer and pressure trend card; added inch precipitation formatting and Greek weekday labels to rain and weekend cards; synced widget updates when changing units or language; fixed GitHub updater APK asset selection on newer releases; and enforced 48dp minimum touch targets on secondary controls.

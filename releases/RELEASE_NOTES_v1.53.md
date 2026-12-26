## Zephyr Weather v1.53 (Build 35)

A focused bug-fix and reliability update covering timezone accuracy, 12-hour clock formatting, widget snow icons & concurrency, Android 17 startup stability, sky/forecast consistency, and caching.

### Timezone & 12-Hour Clock Fixes
- **Accurate Non-Athens Timezones**: Fixed `resolveEffectiveTimezoneId()` so `"GMT"` and `"UTC"` stay preserved instead of mapping to `"Europe/Athens"`, while `"auto"`, blank, or invalid IDs cleanly resolve to the device timezone.
- **Explicit Forecast Timezones**: Passed explicit valid city timezones (or `"auto"`) to all Open-Meteo forecast calls so hourly timestamps stay aligned for cities outside Greece.
- **Consistent 12-Hour / 24-Hour Clocks**: Fixed `TextClock` XML 12-hour formats (`"h:mm a"` instead of `"HH:mm"`), synced widget clock timezones, and applied the 12h/24h setting across hourly cards, rain outlook cards, dashboard strips, solar/lunar times, and rain onset labels.

### Home Screen Widgets & Lifecycle
- **Snow Widget Icon**: Added a dedicated vector snow icon (`ic_widget_snow`) and mapped snow and freezing-precipitation WMO codes to it instead of showing rain icons.
- **Safe Widget Refreshes**: Serialized overlapping widget refreshes with a mutex, added receiver timeout & single-finish `goAsync()` guards, validated same-day rollover before reusing cached widget data, and localized Greek short day names in the Command widget.
- **Cleaner GPS Location Cleanup**: Hardened `LocationManager` callback tracking and cancellation so timed-out or empty provider responses release resources and finish immediately.

### Stability, Sky Visuals & Dynamic Clouds
- **Honor 200 / Android 17 Crash Fix**: Hardened the region selection flow with startup crash recovery (`CrashRecoveryStore`) so devices on newer Android versions stay stable during setup.
- **Clear-Sky / Rain Icon Consistency**: Fixed the contradiction where clear-sky sun visuals could appear alongside rainy daily/cloud-layer graphics.
- **Wind-Speed Cloud Drift**: Linked background cloud drift speed dynamically to live wind speed.

### Caching, Multi-Model Alignment & Localization
- **Unified Disk & RAM Cache Keys**: Fixed a coordinate-rounding mismatch between startup disk loading and live fetches so cached bundles hit reliably and stay aligned across hour/day rollovers.
- **Hourly Indexing & Model Offsets**: Added a multi-step fallback for hourly start-index selection and applied missing secondary/tertiary/quaternary model time offsets across UV, precipitation probability, freezing level, and daily hourly lookups.
- **Greek Localization & Version Parser**: Localized rain onset labels for Greek and 12-hour clock users, and tightened the updater version parser so unit strings like `"2.4 MB"` are never misread as versions (while supporting 4-part version tokens).

### Verification & Checksum
- Unit & Robolectric suite passed (`44/44`).
- Signed ARM-only release APK (`ZephyrWeather.1.53.apk` / `ZephyrWeather.apk`) keeps the same signing key for seamless in-place updates over `v1.52`.

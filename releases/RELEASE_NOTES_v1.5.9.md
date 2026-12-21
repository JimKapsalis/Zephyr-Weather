## Zephyr Weather v1.5.9 (Build 31)

### 🔔 Reliable Notifications (Android 13–16)
- **Upgraded v4 Notification Channels**: Severe weather & test notifications now use `IMPORTANCE_HIGH` with sound, vibration, and heads-up banners; rain onset alerts use `IMPORTANCE_DEFAULT`; obsolete `v3` channels are cleaned up automatically.
- **Crisp Monochrome Status-Bar Icons**: Dedicated white vector icons (`ic_notification_weather`, `ic_notification_storm`, `ic_notification_rain`) render cleanly on every Android version.
- **One-Time Permission Prompt & In-Settings Test**: Prompts for `POST_NOTIFICATIONS` once after setup on Android 13+, tracks real OS notification status on resume, creates channels immediately at launch, and adds **Send Test Notification** + **System Settings** buttons right inside **Settings → EMY & Rain Alerts**.

### 📷 Background Webcam Sky Verification
- **Zero-API-Key On-Device Sky Check**: Silently inspects 1–3 closest active daytime outdoor webcam snapshots (tiny ~9 KB `64×36` bitmaps, recycled immediately) to verify clear sky, partly cloudy, overcast, heavy clouds, or fog/haze.
- **Strict Accuracy Guards**: Never modifies temperature, wind, humidity, pressure, precipitation mm, nighttime weather, or confirmed rain/thunderstorm radar codes; displays a subtle **Cam verified** badge on the hero card only when confirmed.

### 🌍 Windy Webcams Diagnostics & Fallback
- Hardened `WINDY_WEBCAMS_API_KEY` / `WINDY_API_KEY` sanitization (quotes, whitespace, placeholder variants).
- GitHub Actions release builds now emit an explicit error annotation + workflow summary if `WINDY_WEBCAMS_API_KEY` is missing in Repository Secrets.
- Added a one-tap **Open Windy Live Map** fallback button inside the Cameras tab when an API key isn't present in the build.

### ✨ Smooth Continuous Sky Effects & Polished Downloads
- **Live Sky Animations While Scrolling**: Background weather effects (rain, snow, drifting clouds, sun rays, stars, lightning, fog, sunrise/sunset glow, and animated icons) now keep running smoothly while scrolling instead of pausing.
- **Zero-404 Release Downloads**: GitHub Releases now publishes both `ZephyrWeather.1.5.9.apk` and a permanent `ZephyrWeather.apk` alias with SHA-256 checksums; the in-app updater and docs safely fall back to the latest release page whenever no direct APK URL is resolved.

### 📦 Release Assets
- **Download**: [**Latest Release Page**](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest)
- **APK**: `ZephyrWeather.1.5.9.apk` / `ZephyrWeather.apk` (`com.jimkapsalis.zephyrweather`, `versionCode 31`, R8-minified ARM APK)

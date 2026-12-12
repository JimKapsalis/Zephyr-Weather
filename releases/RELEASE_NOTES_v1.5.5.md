# 🌤️ Zephyr Weather v1.5.5 (Build 27)

**Package ID**: `com.jimkapsalis.zephyrweather` • **Version**: `v1.5.5` (`versionCode = 27`)

## ✨ Highlights in `v1.5.5`
- **Fixed Worldwide Live Cameras**: Hardened Windy Webcams API v3 JSON parsing and fixed GitHub Actions CI (JDK 21 + Gradle 9.3.1 + secret injection) so live cameras load reliably right out of the box with 1-minute auto-refresh.
- **Classic Animated Vector Icons & Photorealistic Skies**: Kept the original handcrafted animated weather icons and photorealistic WebP skies with seamless loops and zero-allocation animation caching.
- **Lower RAM & Smaller APK**: Added KB-bounded memory caps for webcam snapshots & radar tiles, `RGB_565` decoding, automatic background cache trims, and tighter R8 release shrinking.

## 📦 Download
- **Direct APK**: [`ZephyrWeather.1.5.5.apk`](https://github.com/JimKapsalis/Zephyr-Weather/releases/latest/download/ZephyrWeather.1.5.5.apk) (R8-minified, ARM64 + ARMv7).

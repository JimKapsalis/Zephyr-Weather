# Contributing to Zephyr Weather

Thanks for your interest in improving **Zephyr Weather**! Every bug report, translation improvement, and pull request is welcome.

## Development Setup

1. **Fork & clone** the repository:
   ```bash
   git clone https://github.com/<your-username>/Zephyr-Weather.git
   cd Zephyr-Weather
   ```
2. **Requirements**: JDK 21 and Android SDK (API 36, `minSdk 24`).
3. **Optional live webcams**: Copy `.env.example` to `.env` and add your `WINDY_WEBCAMS_API_KEY`. Never commit `.env` or any API keys.

## Workflow & Checks

- Keep code modular, Kotlin/Jetpack Compose idiomatic, and mindful of RAM, battery, and APK size.
- Add or update unit tests in `app/src/test/java/com/example/ExampleRobolectricTest.kt` for logic changes.
- Verify everything passes before opening a PR:
  ```bash
  ./gradlew :app:testDebugUnitTest
  ```

## Reporting Issues & Ideas

- Bugs: [Open a Bug Report](https://github.com/JimKapsalis/Zephyr-Weather/issues/new?template=bug_report.md)
- Ideas: [Open a Feature Request](https://github.com/JimKapsalis/Zephyr-Weather/issues/new?template=feature_request.md)

## Zephyr Weather v1.54 (Build 36)

### Discord Community & Feedback
- **Official Discord Server**: Join our Discord server directly from the top of **Settings** (`https://discord.gg/KHAWxW5aq`) to share feedback, report bugs, and suggest new features.
- **Streamlined Update Notice**: Replaced the stacked changelog popup with a single one-time invite to join the Discord server and send feedback.

### Bug Fixes & UI Cleanup
- **Fixed Non-Greece GPS Timezones (e.g. Colombia `America/Bogota`)**: Stopped new GPS cities from inheriting `"Europe/Athens"` as a default timezone, always send `timezone=auto` to Open-Meteo so each location's true local IANA timezone is resolved from coordinates, and added automatic self-healing for existing saved cities and caches that had a stale `"Europe/Athens"` timezone.
- **Accurate Time Label**: Restricted the **"Greece Time"** label strictly to Greek locations; all other cities now cleanly show **"Local Time"** in their actual local timezone.
- **Radar Auto-Timezone Formatting**: Fixed `RainViewerFrame.formatClockLabel()` so `"auto"` resolves to the effective timezone instead of falling back to GMT.
- **Cleaner Forecast Tab**: Removed the redundant **Search city** bar from the Forecast tab while keeping saved city quick-switch chips and full city search in the **Cities** tab.

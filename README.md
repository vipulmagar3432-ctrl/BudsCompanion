# Buds Companion (Kotlin + Jetpack Compose)

A modern Samsung One UI–inspired Android companion app for **generic / replica Galaxy Buds2 Pro** Bluetooth earbuds built strictly on standard Android APIs (Classic Bluetooth, BLE GATT, `AudioManager` / `AudioEffect`, `MediaSessionCompat`, and `LocationManager`).

## Features

1. **Device Connection & Auto Pop-up**
   - Scans both **Classic Bluetooth** (`BluetoothAdapter.startDiscovery`) and **BLE** (`BluetoothLeScanner`).
   - Pairs new devices (`createBond()`), lists bonded audio devices, and monitors A2DP/HFP connections.
   - Displays a Galaxy Wearable–style **Auto Pop-up Card** with vector Buds2 Pro artwork (Graphite, Bora Purple, White) and battery levels whenever the earbuds connect (and via high-priority notification when backgrounded).
2. **Battery Monitoring**
   - Multi-tier fallback chain tailored for generic earbuds:
     1. BLE GATT **Battery Service** (`0x180F` / `0x2A19`), supporting multiple instances for Left, Right, and Case.
     2. Android Bluetooth metadata (`METADATA_UNTETHERED_LEFT/RIGHT/CASE_BATTERY`) and `getBatteryLevel()`.
     3. System `BATTERY_LEVEL_CHANGED` broadcast.
   - Includes an optional **Sample Preview Mode** toggle inside the Connect sheet to test the UI before pairing.
3. **Equalizer & Sound Modes**
   - 5-band graphic equalizer powered by `android.media.audiofx.Equalizer` + `BassBoost`.
   - Presets: **Normal**, **Bass Boost**, **Soft**, **Dynamic**, **Clear**, **Treble Boost**, and **Custom**.
   - Persists all settings in Jetpack DataStore.
4. **Touch Control Mapper**
   - Foreground `TouchMapperService` holding an active `MediaSessionCompat` to intercept headset/AVRCP key events.
   - Maps **Single Press**, **Double Press**, **Triple Press**, and **Long Press** to Play/Pause, Next/Previous Track, Volume Up/Down, Voice Assistant, or Disabled.
   - Includes **in-app test buttons (▶)** and a **live gesture event log**.
5. **Noise Control UI**
   - Segmented One UI toggle for **ANC**, **Off**, and **Ambient Sound** (+ Ambient level slider).
   - Probes BLE GATT services and displays a graceful fallback notice if generic earbuds do not expose GATT commands for ANC.
   - Includes a **GATT Service Inspector** sheet to inspect every UUID exposed by your earbuds.
6. **Find My Earbuds**
   - Automatically captures your last known GPS location & street address via `LocationManager` + `Geocoder` on Bluetooth disconnect (no Maps API key required).
   - Opens coordinates in Google Maps / any installed maps app via `geo:` intent.
   - **Ring Earbuds** plays a loud high-frequency pulsed chirp (2.6–3.8 kHz) via `AudioTrack` routed to connected Bluetooth audio output, temporarily boosting volume and restoring it on stop.

## How to Open & Build

1. Open the `BudsCompanion` folder in **Android Studio** (Ladybug / Meerkat or newer with JDK 17).
2. Let Gradle sync (downloads AGP `8.7.3`, Kotlin `2.0.21`, Compose BOM `2024.12.01`).
   > Tip: Run `gradle wrapper` or allow Android Studio to generate `gradlew` / `gradle-wrapper.jar` automatically on first sync.
3. Connect a physical Android device (Android 8.0 / API 26+, Android 12+ recommended) — emulators don't support real Bluetooth audio earbuds.
4. Run the `app` configuration and grant **Nearby Devices**, **Location**, and **Notifications** permissions when prompted.

## Notes for Generic / Replica Earbuds

- **Single vs. L/R/Case battery**: Many replica chips (e.g., Jerry/JL, Bluetrum, Airoha clones) only report a single combined battery percentage over HFP/AVRCP rather than separate Left, Right, and Case GATT characteristics. The app automatically falls back to showing the combined level without fabricating numbers.
- **ANC commands**: Generic earbuds rarely expose open Bluetooth GATT commands for ANC. The **GATT Inspector** lets you confirm which services your earbuds advertise.
- **Touch mapping**: Some earbuds convert double/triple taps to `KEYCODE_MEDIA_NEXT`/`PREVIOUS` directly in firmware; `TouchMapperService` captures those as well as raw `KEYCODE_HEADSETHOOK` / `KEYCODE_MEDIA_PLAY_PAUSE` multi-taps.

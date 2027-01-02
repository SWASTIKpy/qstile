# Crossaint

*Formerly known as **QSTile**.*

An ultra-lightweight, no-nonsense Quick Settings utility built natively for **ColorOS / OxygenOS / Realme UI** (tested on OnePlus 13R running ColorOS 17). Free forever, zero paywalls, fully open source, and built without the hacks that break banking apps or drain your battery.

[![GitHub Update Check Only](https://img.shields.io/badge/network-GitHub%20updates%20only-1B77FF?style=flat-square)](#at-a-glance-guarantees)
[![No Root / No ADB](https://img.shields.io/badge/root%20%2F%20adb-not%20required-1B77FF?style=flat-square)](#at-a-glance-guarantees)
[![No Accessibility](https://img.shields.io/badge/accessibility%20API-not%20used-1B77FF?style=flat-square)](#at-a-glance-guarantees)
[![APK Size](https://img.shields.io/badge/APK%20size-~903%20KB-1C1C1E?style=flat-square)](#under-the-hood)

---

## Launch Video

[![Watch the Crossaint Launch Video](assets/launch-thumbnail.jpg)](https://drive.google.com/file/d/1CKKj41XKCo0MKG7-LBxtqEa8tzCSaB8U/view?usp=drivesdk)

> **[▶ Watch the launch video on Google Drive (23s · 1080p)](https://drive.google.com/file/d/1CKKj41XKCo0MKG7-LBxtqEa8tzCSaB8U/view?usp=drivesdk)** — Quick Settings tiles, productivity widgets, live resizing, and custom shapes.

---

## At-a-Glance Guarantees

- **No Root & No ADB:** Install the APK and toggle permissions directly inside the app UI.
- **No Accessibility Service (UPI Safe for now):** Never touches Accessibility APIs, so Indian UPI and banking apps (GPay, PhonePe, Paytm, BHIM, etc.) won't throw security warnings or block transactions.
- **Zero Data Mining & Minimal Network:** Requests `INTERNET` **exclusively** to check `https://github.com` (`api.github.com/repos/SWASTIKpy/qstile/releases/latest`) once every 7 days when you open the app UI (or anytime you tap **Check for updates**). Zero analytics, zero telemetry, zero ads, and zero background network activity.
- **Always Free & Open Source:** No paywalled tiles, no "Pro" upsells — the best utilities stay free forever.
- **Ultra-Lightweight Footprint:** ~0% idle battery drain (pure event-driven `TileService` architecture) and ~28–35 MB cached RAM footprint (~5 MB active physical RAM once Android compresses idle pages).

---

## ⚠️ Fix: "Blocked by Play Protect" Popup During Install

**Why this popup appears:** Google Play Protect's Enhanced Fraud Protection automatically blocks *any* APK sideloaded from a browser, WhatsApp, or Telegram in India that declares `BIND_NOTIFICATION_LISTENER_SERVICE`. This app uses it strictly as an empty, dormant privilege anchor so the Alert Slider tile can switch Ring / Vibrate / Silent in-place without collapsing the Quick Settings shade. The app is **source-available for full auditing**, uses **zero Accessibility Services** (100% safe with UPI and banking apps), and **never sends any personal data** over the network.

**How to install in 10 seconds:**

- **Method 1 — Install the Safe APK (Zero Play Protect Warnings, easiest):**
  - Download **`*-safe-no-play-protect-warning.apk`** from **[Releases](../../releases)** — it omits `BIND_NOTIFICATION_LISTENER_SERVICE` completely, so it installs in one tap straight from Chrome, WhatsApp, or Telegram with **zero Play Protect warnings** (the Ringer tile simply collapses the shade for ~65ms when switching modes).
  - *Want in-place ringer switching without collapsing the shade?* Use **`*-full-release.apk`** with Method 2 or Method 3 below — both APKs share the same `applicationId` and signing key, so switching keeps all your widgets, quotes, photos, and Away Time history.
- **Method 2 — Temporarily pause Play Protect (for `*-full-release.apk`):**
  1. Open **Google Play Store** → tap your **Profile Icon** (top-right) → **Play Protect** → **⚙️ Gear Icon** (top-right).
  2. Turn **off** *"Scan apps with Play Protect"* temporarily.
  3. Install the downloaded `*-full-release.apk` from your file manager or browser.
  4. Immediately turn **Play Protect back ON** — once installed, Play Protect will not block or remove it.
- **Method 3 — Install via Obtainium or ADB (for `*-full-release.apk`):**
  - Installing via **[Obtainium](https://obtainium.imranr.dev/)** (recommended for automatic GitHub updates) or via PC/Mac (`adb install app-full-release.apk`) bypasses browser-sideload fraud gates automatically.

---

## Included Quick Settings Tiles

| Tile | Tap Action | Long-Press Shortcut | Haptics (`USAGE_TOUCH`) |
| :--- | :--- | :--- | :--- |
| **Alert Slider** | Built specifically for OnePlus devices **with** a physical Alert Slider (where ColorOS omits the software Ringer tile). Cycles **Ring → Vibrate → Silent** in-place without collapsing the Quick Settings shade, synced with physical Alert Slider moves | Sound settings | Double-snap (Ring), heavy click (Vibrate), crisp tick (Silent) |
| **Sound EQ** | Opens ColorOS's native Sound Effects / Dolby Atmos / OReality panel directly via `oplus.permission.settings.LAUNCH_FOR_EXPORT` with clean permission-checked fallbacks (never touches broken `MusicFX`) | Sound settings | Crisp single click |
| **Caffeine** | Simple On/Off toggle to keep the screen awake cleanly; auto-resets when locked via the physical power button (`ACTION_SCREEN_OFF`) | Display settings | Double-pulse (On), crisp tick (Off) |
| **Extra Dim** | Opens ColorOS's hidden AOSP Extra Dim (`Reduce Bright Colors`) screen directly (fallback: Accessibility settings) | Display settings | Crisp single click |

*(Because all haptics use `VibrationAttributes.USAGE_TOUCH` on Android 13+, tactile feedback still fires cleanly even in Silent / DND mode.)*

The companion setup app uses a restrained **ColorOS 17 OLED Dark Settings UI** (`#000000` background, flat `#1C1C1E` `20.dp` grouped cards, `0.5.dp` inset dividers, and `#1B77FF` toggle switches) with light-mode support.

---

## Download & Setup Guide

Grab the latest pre-built APK from the **[Releases](../../releases)** tab — no local build required. Both editions share the same `applicationId` and signing key, so you can switch between them in-place anytime without losing your quotes, photos, or Away Time history.

| Edition | Best For | Ring Tile Behavior | Browser / Play Protect Install |
| :--- | :--- | :--- | :--- |
| **`*-full-release.apk`** *(Recommended)* | Full in-place Quick Settings feel | Switches **Ring → Vibrate → Silent** in-place without collapsing the shade | Requires pausing Play Protect for 10s, or installing via Obtainium / ADB |
| **`*-safe-no-play-protect-warning.apk`** *(One-Tap Browser Install)* | Frictionless Chrome / Telegram sideloading | Collapses the shade briefly (~65ms) while switching ringer mode | Installs directly with **zero Play Protect warnings** (no `BIND_NOTIFICATION_LISTENER_SERVICE`) |

1. **Install the APK** on your ColorOS / OxygenOS / Realme UI device (`minSdk 26`, Android 8.0+).
2. **Android 13–17 sideload note:** If **In-place shade sync** appears greyed out as a *"Restricted setting"*, open **App Info → `⋮` (top right) → Allow restricted settings** once, then come back and enable it.
3. **Enable the 3 permissions** directly inside the app:
   - **Do Not Disturb access** — required to switch into and out of Silent mode.
   - **In-place shade sync** — enables ColorOS to switch ringer modes inside Quick Settings without collapsing the shade.
   - **Background activity** — stops ColorOS from freezing active tiles / Caffeine.
4. **Lock in Recents *(recommended on ColorOS / OxygenOS / Realme UI)*:** Open **Recents**, tap **`⋮`** on the app card, and select **Lock** so ColorOS Athena doesn't force-stop tile bindings when you tap **Clear All**.
5. Tap **Add** next to each tile in the app to drop them straight into Quick Settings (via `StatusBarManager.requestAddTileService()` on Android 13+).

> **Versioning Note:** Public GitHub release numbers may occasionally skip a version (e.g., jumping from `v1.0.0` to `v1.0.3` or `v1.4.2` to `v1.4.4`). Intermediate builds (`v1.0.1`, `v1.0.2`, etc.) are local hardware test iterations used to catch and patch ColorOS-specific quirks before publishing a stable APK. The internal `versionCode` always increments monotonically, so every public release installs cleanly as an in-place update over previous versions.

---

## Under the Hood

- **Zero background schedulers:** No `WorkManager`, no `AlarmManager` wakeups, no polling loops, and no `CountDownTimer` timers.
- **Event-driven tiles:**
  - `AlertSliderTileService` registers `RINGER_MODE_CHANGED_ACTION` strictly between `onStartListening()` and `onStopListening()`.
  - Uses a deterministic 3-step `RingerStateManager` (`0 → 1 → 2 → 0`) plus a detached `65ms` `applicationContext` retry when exiting Silent into Ring so fast shade dismissals never get stuck.
- **Dormant Notification Listener:** `RingerPrivilegeListenerService` keeps `onNotificationPosted()` and `onNotificationRemoved()` completely empty — it exists solely for in-place ColorOS ringer control with effectively zero CPU/battery overhead.
- **On-demand Caffeine WakeLock:** `CaffeineWakeService` (`foregroundServiceType="specialUse"`, `START_NOT_STICKY`) only runs while Caffeine is On, holds a single non-reference-counted `SCREEN_BRIGHT_WAKE_LOCK | ON_AFTER_RELEASE`, auto-resets on `ACTION_SCREEN_OFF`, and always resets to **Off** after a reboot.
- **Tiny release binary:** Pure AndroidX + Kotlin Coroutines + Jetpack Compose (no Hilt, Retrofit, Room, Lottie, or `material-icons-extended`), compiled with R8 full mode, resource shrinking, `buildConfig = false`, and Compose source/trace stripping (**~903 KB** single `classes.dex`).
- **Safe ColorOS intent resolution:** `TileIntents` verifies both intent resolution **and** required target permissions before launching, cleanly skipping `com.android.musicfx` and signature-locked ColorOS activities.

---

## Roadmap

- [x] Make Ringer tile responsive and work seamlessly with the physical Alert Slider
- [x] Add Sound EQ mode tile (native ColorOS Sound Effects / Dolby panel)
- [x] Add Caffeine tile (rock-solid On/Off screen-awake toggle with haptics)
- [x] Add tile to open the hidden Extra Dim section
- [x] Fine tuned the haptics for devices which has o haptics
- [x] Make UI more like ColorOS 17
- [ ] **Upcoming:** Import Nothing OS-style widgets adapted into ColorOS's design philosophy *(intentionally skipping AI widget builders — no point reinventing tools that dedicated AI coding agents or future ColorOS updates will handle better)*
- [x] Add Nothing OS Away Time widget
- [ ] Add animations like ColorOS *(at last, if I'm bored)*

---

## Community & Feature Requests

Want a new tile, widget, or ColorOS tweak? Found an OEM quirk on a different device/version?

- Open a **GitHub Issue** in this repository.
- Or join the community chat: [Join the Telegram Group](https://t.me/+tav7516Xg09iZWI9)

---

## Building Locally (From Source)

### Requirements
- **JDK:** 17
- **Android SDK:** `compileSdk = 36` (`targetSdk = 36`, `minSdk = 26`)
- **Gradle / AGP / Kotlin:** Gradle `8.13` · AGP `8.11.0` · Kotlin `2.2.0` · Compose BOM `2025.06.01`

### Project Structure

```text
app/src/main/
├── AndroidManifest.xml
├── java/com/qstile/coloros/
│   ├── core/          # AlertSliderHaptics, TileHaptics, RingerController, RingerStateManager, TileIntents, PermissionsHelper
│   ├── tiles/         # AlertSliderTileService, ExtraDimTileService, CaffeineTileService, SoundEqTileService
│   ├── service/       # CaffeineWakeService, RingerPrivilegeListenerService
│   ├── router/        # TileLongPressActivity (QS_TILE_PREFERENCES zero-UI router)
│   └── ui/            # MainActivity, ColorOsSettingsTheme, SettingsComponents
└── res/
    ├── drawable/      # 24dp monochrome VectorDrawables + UI/launcher icons
    └── values/        # strings.xml, colors.xml, themes.xml (light & night)
```

### Build

Open the folder in **Android Studio** (Meerkat or newer with JDK 17 and Android SDK 36) to sync and generate the Gradle wrapper automatically, or build from the CLI:

```bash
./gradlew assembleRelease
# Install directly to a connected device:
adb install -r app/build/outputs/apk/release/app-release-unsigned.apk
```

*(Note: Release builds are unsigned by default in Gradle. Sign with `apksigner` or your own `signingConfigs` block before installing — or use `./gradlew installDebug` for quick local testing.)*

---

## Trademarks, Credits & Fair Use Disclaimer

### Non-Affiliation & OS Trademarks
- This project is an independent, community-built utility and is **not affiliated with, endorsed by, or sponsored by OPPO, OnePlus, Realme, or Nothing Technology Limited**.
- **ColorOS™** is a trademark of Guangdong OPPO Mobile Telecommunications Corp., Ltd.
- **OxygenOS™** and **OnePlus™** are trademarks of OnePlus Technology (Shenzhen) Co., Ltd.
- **Realme UI™** is a trademark of Realme Chongqing Mobile Telecommunications Corp., Ltd.
- **Nothing OS™** is a trademark of Nothing Technology Limited.
- All UI layouts, widgets, and graphics in this repository are **clean-room, built-from-scratch implementations** inspired by ColorOS and Nothing OS design philosophies — zero proprietary system APKs, assets, or closed-source OEM libraries are bundled or redistributed.

### Artwork & Cultural Homage (*Berserk*)
- The **Brand of Sacrifice** emblem (featured exclusively in the non-commercial `github` community build) is credited to **Kentaro Miura, Studio Gaga, and Hakusensha (*Berserk*)**.
- It is included purely as a **non-commercial fan homage** with zero monetization, ads, or paid tiers. The `playstore` build variant uses an original geometric compass emblem instead.

### Platform Trademark
*Android is a trademark of Google LLC.*

---

## License

This project is governed by **[SWASTIKPY LICENSE v1.0](LICENSE)** (`Copyright (c) 2026 SwastikPy. All Rights Reserved.`).

- **Permitted:** Viewing and auditing the source code for learning/security verification, and downloading official unmodified release APKs for personal, non-commercial use.
- **Not permitted without written permission:** Copying, modifying, recompiling, repackaging, re-signing, redistributing, uploading, or monetizing the source code or APKs (or using parts of the codebase in other projects).
- **Lazy-Fork Penalty Clause ("Uthak-Baithak" Provision):** Forking and redistributing without adding genuinely better features or meaningful improvements triggers the ear-holding sit-up apology requirement until the fork is deleted.

See the full text in [LICENSE](LICENSE).

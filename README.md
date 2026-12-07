# Habits — Android Screen Time Monitor & Focus Blocker

<p align="center">
  <strong>Apple Music &amp; iOS Liquid Glass inspired screen-time tracker, notification blocker, and app limiter for Android.</strong>
</p>

Habits (`com.habits.app`) is an on-device digital wellbeing and focus shield built with **Kotlin**, **Jetpack Compose**, **Room**, **Hilt**, **WorkManager**, and a **C++20 Android NDK native engine** (`libhabits_core.so`). It helps you monitor screen time accurately, pause notifications across your device during Deep Work, and lock distracting apps using customizable daily limits, breathing friction, schedules, or strict 24/7 blocking.

---

## Features

### 1. Usage Dashboard (`Usage` Tab)
- **Hero Screen Time Card**: Real-time daily screen time via `UsageStatsManager`, precision **Focus Budget Dial** (`%` of daily goal with calibration ticks), pickup counter, remaining/over daily allowance, and baseline delta compared against prior active days. Tapping opens `DailyGoalModal` (`30m–8h` stepper + quick presets).
- **Interactive Analytics (`Hourly` · `7 Days` · `Attempts`)**:
  - **Hourly**: Full 24-hour coverage in 8 three-hour buckets (`00h..21h`). Tap any bar to update the peak/slot readout, or **press and hold (`>= 450ms`)** for haptic feedback and a floating app-breakdown popup tooltip.
  - **7 Days**: Daily bar comparison against your daily goal with the same stationary hold-and-scrub app breakdown inspection.
  - **Attempts**: Smooth Bezier daily blocked-attempts trend curve backed by Room history and live prevention counts.
- **Tracked Apps**: Per-app usage progress bars, enforcement labels, saved attempts count, and quick drilldowns (`AppDetailModal`) showing real 7-day history and daily averages.

### 2. Limits & Deep Work Focus (`Limits` Tab)
- **Deep Work Shield**: Countdown focus timer with quick presets (`25m`, `45m`, `90m`). While active:
  - **Pauses all non-essential device notifications** via `HabitsNotificationListenerService` (automatically preserving ongoing media/foreground notifications, calls, and alarms).
  - Displays a mindful **warning overlay** before opening social or tracked apps instead of hard-locking you out (unless the app is set to **Block** 24/7 or has exceeded its daily limit).
- **All-Time App Rules** (`Select Device Apps` searchable picker):
  - **Limit**: Allows usage up to your daily budget (`5m–180m`), then locks the app when reached.
  - **Friction**: Prompts a 4-second breathing pause (`ShieldOverlayActivity`) on app open, and locks once the daily budget is exceeded.
  - **Schedule**: Defers enforcement and notification blocking to active scheduled time windows.
  - **Block**: Blocks the app 24/7 with high-contrast red contour highlighting; switching off `Block` requires **Biometric** or **password** verification (`HabitUnlockModal`).
- **Severity-Based Notification Blocker**: Each rule automatically configures notification blocking based on severity (`Block` / `Limit` block strictly; `Schedule` blocks inside active windows; `Friction` blocks after reaching daily budget), or can be tapped directly to cycle per-app overrides (`Auto`, `Block Always`, `When Locked`, `Allow Notifs`).
- **Scheduled Focus Windows**: Create, edit, rename, and delete custom recurring time windows (`M–S` weekday masks, 24h `TimePicker`, midnight-wrapping support) with add/remove device app pickers and per-app enforcement overrides, including customizable `Morning Focus` and `Night Focus` shifts.

### 3. Usage Calendar (`Calendar` Tab)
- **Monthly Intensity Heatmap**: Swipeable GitHub-style 7-column activity heatmap backed by Room `DailyUsageSnapshotEntity` (with 90-day retention via `SnapshotWorker`) and live today metrics.
- **Streak & Daily Average**: Consecutive day streak tracking within your daily target goal.
- **Selected Day Inspector & Annual Prediction**: Inspect per-day screen time, top app, focus score, prevented launches, and projected annual preventions/hours saved.

---

## Architecture

| Layer | Technologies & Components |
| --- | --- |
| **UI & Motion** | Jetpack Compose (BOM `2024.12.01`), Material 3, Apple Liquid Glass-inspired AGSL `RuntimeShader` & Canvas optical refraction (`LiquidGlass.kt`), `HorizontalPager` coupled navigation dock, `VelocityTracker` spring flick physics, API 34+ `HabitsHaptics`, rolling tabular numerals (`tnum`), and reduced-motion accessibility |
| **Native Core (C++20 JNI)** | `app/src/main/cpp/habits_core.cpp` compiled with CMake `3.31.6` & NDK `27.3.13750724` (`-O3 -fstack-protector-strong`) for zero-boxing usage-event folding (`nativeAggregateEvents`) and bitwise schedule evaluation (`nativeIsScheduleActive`), with JVM fallback for unit tests |
| **Background Enforcement** | `HabitsShieldService` (500ms `UsageStatsManager` foreground event monitor — no Accessibility Service needed so Paytm & UPI apps work undisturbed), `HabitsNotificationListenerService` (notification suppression & Focus pause), `ShieldOverlayActivity`, `BootCompletedReceiver` |
| **Updates & Persistence** | Room (`HabitsDatabase` v2 with `MIGRATION_1_2`), `HabitsPrefsStore`, Hilt (`2.53.1`), WorkManager (`SnapshotWorker`), `AppUpdateChecker` (GitHub Releases check + user-confirmed APK installer) |

### Project Structure

```text
app/src/main/
├── cpp/
│   ├── CMakeLists.txt
│   └── habits_core.cpp              # C++20 JNI event aggregator & schedule evaluator
├── java/com/habits/app/
│   ├── MainActivity.kt              # Single-activity host, top/bottom fade scrims & tab switcher
│   ├── HabitsApp.kt                 # Hilt & WorkManager initialization
│   ├── data/
│   │   ├── local/                   # Room entities, DAOs, HabitsDatabase (v2 + MIGRATION_1_2)
│   │   └── prefs/                   # On-device SharedPreferences wrapper
│   ├── di/                          # Hilt AppModule
│   ├── domain/
│   │   ├── limiter/                 # RuleEvaluator (launches & notification severity) & RulesRepository
│   │   ├── update/                  # AppUpdateChecker (GitHub Release check & in-app APK updater)
│   │   └── usage/                   # UsageSessionAggregator & UsageRepository
│   ├── nativecore/                  # NativeHabitsEngine JNI wrapper
│   ├── receiver/                    # BootCompletedReceiver
│   ├── service/                     # HabitsShieldService, HabitsNotificationListenerService
│   ├── ui/
│   │   ├── components/              # LiquidGlass floating controls/dialogs, HabitsDesignSystem, AppleInsetGroupedSection, HabitsSwitch, HabitsBottomDock
│   │   ├── overlay/                 # ShieldOverlayActivity (lock & breathing friction screen)
│   │   ├── screens/                 # UsageDashboardScreen, LimitsFocusScreen, UsageCalendarScreen
│   │   ├── theme/                   # Smoked Dark Slate Apple palette & HabitsSans tabular typography
│   │   └── viewmodel/               # HabitsViewModel state holder
│   ├── util/                        # PermissionHelper (3 required permissions verified on startup)
│   └── worker/                      # SnapshotWorker (periodic daily snapshots)
└── res/                             # Adaptive Liquid Glass Focus Ring icon (+ monochrome themed), habits_sans.ttf, themes
```

---

## Installation & Permissions

1. Download **`Habits-v1-release.apk`** from [GitHub Releases](../../releases) (or from [`releases/Habits-v1-release.apk`](releases/Habits-v1-release.apk)).
   - SHA-256: `a955eefc3efde20e3bec1719e67e04373735ec48f1eae83b9a1ce27eef177944`
2. Install the APK on **Android 8.0+ (API 26+)**.
3. On first launch, **Habits** automatically opens the setup dialog and verifies all **3 required** permissions before starting (no Accessibility Service or Battery exemption required, ensuring full compatibility with **Paytm**, PhonePe, Google Pay, and banking apps):
   - **Usage Access (Required)** — reads app foreground events & pickup counts (`PACKAGE_USAGE_STATS`)
   - **Display Over Other Apps (Required)** — presents focus warnings & block screens (`SYSTEM_ALERT_WINDOW`)
   - **Notification Access (Required)** — suppresses notifications during Deep Work Focus & Block rules (`BIND_NOTIFICATION_LISTENER_SERVICE`)

> **Android 13+ Sideload Note**: If **Notification Access** appears greyed out after installing the APK directly on Android 13+, tap the **Open App Info** shortcut in the setup dialog (or **Settings → Apps → Habits → ⋮ → Allow restricted settings**), then toggle it on.

---

## Building from Source

### Prerequisites
- **JDK 21**
- **Android SDK** (`compileSdk = 35`, `minSdk = 26`, `targetSdk = 35`)
- **Android NDK `27.3.13750724`** and **CMake `3.31.6`**

### Commands

```bash
# Run unit & Room Robolectric tests
./gradlew testDebugUnitTest

# Run Android Lint
./gradlew lintDebug

# Build debug & R8-optimized release APKs
./gradlew assembleDebug assembleRelease
```

---

## Privacy

All usage logs, rules, focus schedules, daily snapshots, salted `PBKDF2WithHmacSHA256` unlock PIN hashes (with exponential lockout), and biometric verification stay **100% on-device** with zero analytics, behavioral telemetry, or cloud/D2D extraction (`allowBackup="false"`, `dataExtractionRules`, `FLAG_SECURE` unlock dialogs, `HIDE_OVERLAY_WINDOWS`). Network access (`INTERNET`) is restricted to HTTPS (`usesCleartextTraffic="false"`) GitHub release checks (`Debajit345/Habits`), pinned release download hosts, 100 MB download cap, and full signing-certificate verification before launching the Android package installer.

---

## Author

Created by **Debajit Biswas**.

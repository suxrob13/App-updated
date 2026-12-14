# FocusLock 0.2.0 — redesigned starter

Native Android app (Kotlin, no third-party UI dependencies), Android 8.0+ / target SDK 35.

## What's included
- Dark dashboard UI with today’s usage summary and a progress indicator.
- Per-app daily limits and enable switches for Instagram, TikTok and YouTube.
- Optional additional package IDs (comma-separated).
- Usage Access and Accessibility settings shortcuts/status indicators.
- Accessibility foreground monitoring, local elapsed-time accounting, UsageStats fallback, once-per-day limit notification and HOME action on threshold/re-entry.
- GitHub Actions workflow for debug APK build.

## Build
Open `FocusLock-Android-Starter` in Android Studio and run **Build > Build APK(s)**, or use:

```bash
gradle :app:assembleDebug
```

Debug APK path: `app/build/outputs/apk/debug/app-debug.apk`.

## First setup
1. Install the debug APK.
2. In FocusLock, enable the apps you want and set each daily limit. Tap Save.
3. Open **Usage Access** and grant FocusLock access.
4. Open **Accessibility** and enable “FocusLock — контроль приложений”.
5. Return to the app; the permission status indicators should turn green.

## Important technical limitations
- Android's `UsageStatsManager` aggregates time asynchronously; the service also keeps a local elapsed-realtime counter while its accessibility service is running. The app combines the local tracked value and UsageStats using the greater value to reduce stale snapshots and double counting.
- Accessibility enforcement sends the user to Home and repeats enforcement when the watched app is reopened. This is **not a tamper-proof device lock**: the user can disable Accessibility, revoke Usage Access, force-stop/uninstall the app, and Android/OEM background restrictions can affect service behavior.
- Test the final APK on the target Android 16 phone. Static source review cannot substitute for device-level behavior checks.
- Notifications require notification permission on Android 13+; enforcement still attempts HOME if notification permission is denied.
- The included Telegram server from the starter is retained as a separate sample and is not wired into the Android UI or enabled by default.

## Privacy
Usage data and settings are stored locally in the app's SharedPreferences. No usage history is transmitted by the Android app in this version.

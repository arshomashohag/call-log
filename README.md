# Call log

An offline Android app that keeps its own permanent copy of your call history, behind a password.

- Copies calls from Android's call history: at first launch, soon after each call, and whenever you open the app.
- Shows from, to, contact name, date, time and duration, grouped by day, 20 calls at a time.
- Entries can't be edited or deleted. Database triggers enforce this.
- Locks every time you leave it. Only a salted hash of the password is stored, so a forgotten password can't be reset.
- Has no internet permission, and its data is left out of Android backups.

## Build

Needs JDK 17 or newer and the Android SDK (platform 36), or just Android Studio. Runs on Android 8.0 and newer.

```bash
./gradlew testDebugUnitTest assembleDebug
```

The app is written to `app/build/outputs/apk/debug/app-debug.apk`.

Android only installs an update signed with the same key. Uninstalling the app erases the log, so build every version you install on the same computer, or set up your own signing key.

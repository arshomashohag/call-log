# Call log

An offline Android app that keeps its own permanent copy of your call history, behind a password.

- Logs calls from the moment the app is installed, soon after each call and whenever you open the app. Calls from before install are not imported.
- Shows from, to, contact name, date, time and duration, grouped by day, 20 calls at a time.
- Entries can't be edited or deleted, and they stay even after you clear the phone's own call history. Database triggers enforce this.
- Exports the calls between two dates (today by default) to a CSV file, from Settings.
- Locks every time you leave it. Only a salted hash of the password is stored, so a forgotten password can't be reset.
- Has no internet permission, and its data is left out of Android backups.

## Build

Needs JDK 17 or newer and the Android SDK (platform 36), or just Android Studio. Runs on Android 8.0 and newer.

```bash
./gradlew testDebugUnitTest assembleDebug
```

The app is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Release

The Release workflow tests the app, builds a signed APK and app bundle, and attaches both to a new GitHub release. The APK installs directly on a phone. The app bundle (`.aab`) is only for uploading to Google Play.

### Set up signing once

1. Create a signing key on your computer. Use one password for everything it asks:

   ```bash
   keytool -genkeypair -v -storetype PKCS12 -keystore call-log.jks -alias call-log -keyalg RSA -keysize 4096 -validity 10000
   ```

2. Back up `call-log.jks` and its password somewhere safe, and never commit them. Android only installs an update signed with the same key. If you lose it, the only way to a newer version is to uninstall the app, which erases the log.
3. On GitHub, open Settings > Secrets and variables > Actions and add three repository secrets:
   - `KEYSTORE_BASE64`: the output of `base64 < call-log.jks`
   - `KEYSTORE_PASSWORD`: the password
   - `KEY_ALIAS`: `call-log`

### Publish a version

On GitHub, open Actions > Release > Run workflow and enter a version such as `1.0.1`. Each release needs a higher version than the last. Pushing a tag such as `v1.0.1` does the same.

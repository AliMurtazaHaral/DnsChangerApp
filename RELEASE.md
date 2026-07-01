# Release build (Protex.B – version 1)

## One-time setup

1. **Android SDK**  
   Install [Android Studio](https://developer.android.com/studio) (or the command-line tools).  
   Optional: set `ANDROID_HOME` to your SDK path (e.g. `C:\Users\YourName\AppData\Local\Android\Sdk`).

2. **Keystore and signing**  
   Already configured:
   - Keystore: `keystore/release.keystore` (created by `createKeystore` task)
   - Credentials: `keystore.properties` (store/key password: `protexbrelease`, alias: `protexb`)  
   Change these for production and keep `keystore.properties` and `keystore/` out of version control.

## Build the AAB

From the project root, run:

```powershell
.\build-release.ps1
```

The script will:

- Detect the Android SDK (`ANDROID_HOME` or default path)
- Write `local.properties` with `sdk.dir`
- Create the keystore if it doesn’t exist
- Run `bundleRelease` and produce the signed AAB

**Output AAB:** `app\build\outputs\bundle\release\app-release.aab` (version 1)

## Manual build

```powershell
# 1. Set SDK path (if needed): create or edit local.properties with:
#    sdk.dir=C\:\\Users\\YourName\\AppData\\Local\\Android\\Sdk

# 2. Create keystore (first time only)
.\gradlew createKeystore

# 3. Build AAB
.\gradlew bundleRelease
```

## Version

- **versionCode:** 1  
- **versionName:** 1.0  

Configured in `app/build.gradle.kts` under `defaultConfig`.

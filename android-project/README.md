# Bengali Live News Ticker — Android Studio Project (v1.1.0)

**Subtitle:** Your Bengali News Always On Screen  
**Package / Application ID:** `com.bengalilivenews.ticker`  
**Version:** `1.1.0` (`versionCode = 2`)  
**Min SDK:** 26 (Android 8.0) | **Target SDK:** 35 (Android 15)

## Building & Signing the Release APK

> **Security Note:** Never commit or distribute your `.jks` keystore or `keystore.properties` file. Keep the exact same keystore across all versions (`1.1.0 -> 1.2.0 -> 2.0.0`) so Android allows seamless in-place updates over previous installations without losing settings or cached headlines.

### 1. Generate a Private Release Keystore (First Time Only)
Run once on your local workstation (outside the project directory):
```bash
keytool -genkeypair -v \
  -keystore ../bengali-ticker-release.jks \
  -alias bengali_ticker_key \
  -keyalg RSA -keysize 2048 -validity 10000
```

### 2. Configure Release Signing (Choose One)
- **Option A — Local `keystore.properties` (gitignored):**
  Copy `keystore.properties.example` to `keystore.properties` and fill in your local path, alias, and passwords.
- **Option B — Environment Variables / CI Secrets:**
  Export `ANDROID_KEYSTORE_PATH`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, and `ANDROID_KEY_PASSWORD`.

### 3. Build the Signed Release APK
- **Android Studio:** Open `android-project` → **Build > Generate Signed App Bundle / APK... > APK** (or run Release build variant).
- **Command Line:**
  ```bash
  gradle assembleRelease
  ```
  Output: `app/build/outputs/apk/release/app-release.apk`.

### 4. Verify Signature & In-Place Installation
```bash
apksigner verify --verbose app/build/outputs/apk/release/app-release.apk
adb install -r app/build/outputs/apk/release/app-release.apk
```
Using `-r` verifies that an existing installation upgrades cleanly while preserving `DataStore` settings and cached news.

### 5. Enable Direct "Download APK" on the Web Dashboard
Once compiled, copy the verified signed APK to:
```bash
mkdir -p release
cp app/build/outputs/apk/release/app-release.apk release/BengaliLiveNewsTicker-v1.1.0-release.apk
```
Or set `RELEASE_APK_URL` in your server environment to point to your published release asset (for example, from the included `.github/workflows/build-release-apk.yml` workflow). The web dashboard automatically detects the verified release APK and serves its real version, file size, build date, and download link.

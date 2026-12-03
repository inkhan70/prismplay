# PrismPlay — Production Android Build Guide

Native Android app (Kotlin + Jetpack Compose + Media3/ExoPlayer). This guide takes the
project from the zip to a signed **release APK** and **release AAB** using your own free
Expo (EAS) account — no local Android SDK required.

---

## 1. What was changed to make it production-ready

| Area | Before | After |
|---|---|---|
| Package / applicationId | `com.aistudio.prismplay.xqkmtv` (namespace `com.example`) | **`com.prismplay.player`** (namespace + applicationId, all sources moved and imports fixed) |
| App name | `PrismPlay` | **`PrismPlay`** (kept, now the single source of truth in `strings.xml`) |
| Version code | `1` | **`1`** |
| Version name | `1.0` | **`1.0.0`** |
| Release signing | Hard-wired to AI Studio's `my-upload-key.jks` + `debugConfig` for debug | Reads `keystore.properties` **or** env vars (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`); builds unsigned instead of failing when no key is present |
| Minification | `isMinifyEnabled = false` | **R8 on** (`isMinifyEnabled`, `isShrinkResources`, `isCrunchPngs`) with a full `proguard-rules.pro` for Room, kotlinx.serialization, Media3, OkHttp |
| Java / Kotlin target | Java 11 | **Java 17** (`compileOptions` + `kotlin.compilerOptions.jvmTarget`) |
| Gradle wrapper | **Missing** (`gradlew`, `gradlew.bat`, `gradle-wrapper.jar` absent) | Added for Gradle **9.3.1** |
| App icon | Placeholder AI Studio icon | New **PrismPlay prism icon**: full mipmap set (mdpi→xxxhdpi), adaptive icon with `monochrome` layer, round icon, 512×512 Play Store icon in `store/` |
| Splash | None | Navy `launch_screen` drawable + `Theme.PrismPlay.Launch` on the launcher activity |
| Theme | `Theme.MyApplication` | `Theme.PrismPlay` / `Theme.PrismPlay.Launch` |
| Manifest | Debug leftovers, `exported` service, no back-gesture opt-in | Cleaned: `enableOnBackInvokedCallback`, `windowSoftInputMode`, `uiMode` in `configChanges`, `tools:targetApi`, optional touchscreen/leanback features |
| Build config | Secrets + google-services plugins (unused, no `google-services.json`) | Removed — they were a build hazard |
| Debug build | Same applicationId as release | `applicationIdSuffix = ".debug"` so debug and release can coexist |
| Repo hygiene | — | `.gitignore` covers keystores/`keystore.properties`; `keystore.properties.example` provided |

**Key values**

```
applicationId : com.prismplay.player
namespace     : com.prismplay.player
app name      : PrismPlay
versionCode   : 1
versionName   : 1.0.0
minSdk        : 24   (Android 7.0)
targetSdk     : 36
compileSdk    : 36
```

> **Honest note:** no APK or AAB was compiled while preparing this project — the build
> sandbox blocks Android SDK/toolchain downloads. Everything above was verified
> statically: XML is well-formed, every `R.string` / `R.drawable` / `R.font` / `@style`
> reference resolves, all Kotlin braces balance, and every internal `com.prismplay.player.*`
> import resolves to a real declaration. The first real compile happens in step 4 below.

---

## 2. Prerequisites

- A computer with **Node.js 18 or newer** — https://nodejs.org
- A **free Expo account** — https://expo.dev/signup
- The project zip (`prismplay-android-release-ready.zip`)

```bash
# 1. Install the EAS CLI
npm install -g eas-cli

# 2. Log in (opens a browser)
eas login

# 3. Confirm who you are
eas whoami
```

---

## 3. Unzip and link the project

```bash
unzip prismplay-android-release-ready.zip
cd prismplay-android
```

Link this folder to a project in your Expo account:

```bash
eas init
```

- If asked **"Would you like to create a project?"** → **Yes**.
- This writes `extra.eas.projectId` into the project config and creates the EAS project.
- If `eas init` complains that there is no `app.json`, run `eas build:configure` instead —
  it creates the EAS project link and keeps the existing `eas.json`.

`eas.json` is already included with four profiles:

| Profile | Output | Gradle task |
|---|---|---|
| `development` | debug APK with dev client | `:app:assembleDebug` |
| `preview` | release APK, internal distribution | `:app:assembleRelease` |
| `production-apk` | **release APK** | `:app:assembleRelease` |
| `production` | **release AAB** (Play Store) | `:app:bundleRelease` |

---

## 4. Build the release APK and AAB

### Release APK (install directly on a phone)

```bash
eas build -p android --profile production-apk
```

### Release AAB (upload to Google Play)

```bash
eas build -p android --profile production
```

Both commands upload the project, build it on Expo's servers, and print a link when done.
You can also watch progress at **expo.dev → your project → Builds**.

---

## 5. Signing / keystore

### Option A — let EAS generate and hold the keystore (recommended, simplest)

On the **first** build EAS asks:

> *"Generate a new Android Keystore?"*

Answer **Yes**. EAS creates a keystore, signs every build with it, and stores it for you.

**Back it up immediately — you cannot re-create it:**

```bash
eas credentials -p android
```

Choose the **production** build profile → **Keystore: Manage everything needed to build your project**
→ **Download existing keystore**. Store the `.jks` file and its passwords somewhere safe
(password manager + offline copy). If you lose it you can no longer publish updates to the
same Play Store listing without a key reset.

### Option B — use your own keystore

```bash
keytool -genkeypair -v \
  -storetype JKS \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000 \
  -keystore prismplay-release.jks \
  -alias prismplay
```

`keytool` ships with any JDK 17. Answer the prompts (name, organisation, country) and
remember the store password and key password.

Then tell EAS to use it — create `credentials.json` in the project root:

```json
{
  "android": {
    "keystore": {
      "keystorePath": "prismplay-release.jks",
      "keystorePassword": "YOUR_STORE_PASSWORD",
      "keyAlias": "prismplay",
      "keyPassword": "YOUR_KEY_PASSWORD"
    }
  }
}
```

Run the build with the credentials file:

```bash
eas build -p android --profile production --local-credentials-file credentials.json
```

> `credentials.json` and `*.jks` are already in `.gitignore`. Never commit them.

---

## 6. Download and install the APK

1. When the build finishes, open the link EAS prints (or expo.dev → Builds).
2. Click **Download** to get the `.apk`.
3. Install it on a phone:

```bash
# with the phone connected over USB and USB debugging enabled
adb install -r prismplay-1.0.0.apk
```

Or copy the APK to the phone and tap it (allow "Install unknown apps" for your file manager).

---

## 7. Publish the AAB to Google Play

1. Create the app in **Google Play Console** (one-time $25 developer account).
2. **Play App Signing** is mandatory for new apps — Google holds the *app signing key*,
   your keystore is the *upload key*. Accept the default when creating the app.
3. Go to **Release → Production → Create new release** and upload the `.aab` from the
   `production` build.
4. Fill in the store listing (screenshots, description, privacy policy), complete the
   Data safety and Content rating forms, then roll out.

> If you ever lose the upload key, you can request an **upload key reset** in Play Console
> without losing the listing — that is why Play App Signing matters.

---

## 8. Bumping the version for the next release

Edit `app/build.gradle.kts`:

```kotlin
versionCode = 2          // must increase by at least 1 for every Play upload
versionName = "1.0.1"    // what users see
```

`eas.json` uses `"appVersionSource": "local"`, so EAS reads these values from
`build.gradle.kts` — no other change needed.

---

## 9. Optional: build locally instead of EAS

Requires **JDK 17** and the **Android SDK** (Android Studio, or `sdkmanager` with
`platforms;android-36` and `build-tools;36.0.0`).

```bash
# 1. Point Gradle at your SDK
echo "sdk.dir=$HOME/Android/Sdk" > local.properties

# 2. Provide signing credentials
cp keystore.properties.example keystore.properties
#    then edit keystore.properties with your real storeFile / passwords / alias

# 3. Build both artifacts
./gradlew clean bundleRelease assembleRelease
```

Outputs:

```
app/build/outputs/apk/release/app-release.apk
app/build/outputs/bundle/release/app-release.aab
```

Without `keystore.properties` the release build still succeeds but produces an
**unsigned** APK/AAB — fine for checking that it compiles, not for distribution.

---

## 10. Troubleshooting

| Symptom | Fix |
|---|---|
| `eas init` says "not an Expo project" | Run `eas build:configure` — it links the project and keeps `eas.json`. |
| Build fails: `SDK location not found` | Only happens on local builds — create `local.properties` with `sdk.dir=...`. |
| Build fails: `Unsupported class file major version` | Use **JDK 17** (`java -version`). Java 21+ can break older Gradle plugins. |
| Build fails: `Keystore file not found` | `keystore.properties` points at a missing `.jks`, or `storeFile` is a relative path that must be relative to the project root. |
| R8 strips something at runtime (`ClassNotFoundException`, serialization crash) | Add a `-keep` rule to `app/proguard-rules.pro`, or temporarily set `isMinifyEnabled = false` to confirm R8 is the cause. |
| `versionCode 1 has already been used` | Increment `versionCode` in `app/build.gradle.kts`. |
| APK installs but shows a different app name | The launcher label comes from `app/src/main/res/values/strings.xml` → `app_name`. |
| Play Console rejects the AAB | Check `targetSdk` (36 is current), that the AAB is signed, and that `versionCode` is higher than the last upload. |

---

## 11. Project layout

```
prismplay-android/
├── app/
│   ├── build.gradle.kts          # appId, versions, signing, R8
│   ├── proguard-rules.pro        # R8 keep rules
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/prismplay/player/   # Kotlin sources
│       └── res/                          # icons, splash, themes, strings
├── gradle/
│   ├── libs.versions.toml        # dependency catalog
│   └── wrapper/                  # Gradle 9.3.1 wrapper
├── store/play-store-icon-512.png # Play Console listing icon
├── eas.json                      # EAS build profiles
├── keystore.properties.example   # copy → keystore.properties
├── gradlew / gradlew.bat
├── settings.gradle.kts
└── build.gradle.kts
```

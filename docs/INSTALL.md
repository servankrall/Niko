# Installation & Build Guide

This document covers building the APK from source and installing it on a device.

## Prerequisites

| Tool | Version used | Notes |
|------|--------------|-------|
| JDK | 17 | Required by AGP 8.7; `JAVA_HOME` must point at a JDK 17. |
| Android SDK | platform 35, build-tools 35.0.0, platform-tools | Set `sdk.dir` in `local.properties` (gitignored). |
| Gradle | 8.11.1 | Provided by the committed wrapper — use `./gradlew`. |
| Android Studio | Ladybug (2024.2) or newer | Optional; the command line is enough. |

> The project pins its toolchain through the Gradle wrapper and
> `gradle/libs.versions.toml`. You do **not** need to install Gradle globally.

### `local.properties`

Create `local.properties` in the project root (it is gitignored):

```properties
sdk.dir=/absolute/path/to/your/Android/sdk
```

## Build a debug APK

The debug build needs no signing setup:

```bash
./gradlew :app:assembleDebug
```

Output:

```
app/build/outputs/apk/debug/app-debug.apk
```

The debug package id is `com.niko.ai.debug` (so it can be installed alongside a
release build).

## Build a signed release APK

Release builds are signed **only if** you provide a keystore. R8/minification is
intentionally **disabled** for the first release so nothing is stripped by
mistake (see `app/build.gradle.kts`).

1. Create a keystore (once):

   ```bash
   keytool -genkeypair -v \
     -keystore app/niko-release.jks \
     -alias niko -keyalg RSA -keysize 2048 -validity 10000 \
     -storepass <your-store-password> -keypass <your-key-password> \
     -dname "CN=Niko AI, O=Niko, C=TR"
   ```

2. Create `app/key.properties` (gitignored — never commit it):

   ```properties
   storeFile=niko-release.jks
   storePassword=<your-store-password>
   keyAlias=niko
   keyPassword=<your-key-password>
   ```

3. Build:

   ```bash
   ./gradlew :app:assembleRelease
   ```

   Output:

   ```
   app/build/outputs/apk/release/app-release.apk
   ```

If `app/key.properties` is absent, the release task still produces an APK but it
is **unsigned** and cannot be installed directly — provide the keystore for a
distributable build.

> **Security:** `*.jks`, `*.keystore` and `key.properties` are all gitignored.
> Signing keys and passwords must never be committed.

## Install on a device

Enable **Developer options → USB debugging** on the phone, then:

```bash
adb install -r app/build/outputs/apk/release/app-release.apk
```

Or copy the APK to the phone and open it (allow "install from unknown sources"
for your file manager when prompted).

### First launch

1. Niko opens on the assistant screen with the purple orb (IDLE state).
2. Grant the **microphone** permission when you first tap the mic — voice input
   needs it. You can also type if you prefer or deny the mic.
3. On Android 13+ you will be asked for **notifications** permission; this is
   used for reminders. Denying it only disables reminder notifications.
4. To use online AI, open **Settings** and configure a provider — see
   [AI_PROVIDERS.md](AI_PROVIDERS.md). Offline commands work immediately without
   any configuration.

## Verifying a build

```bash
# Run the JVM unit tests (offline parser, calculator, text utils)
./gradlew :app:testDebugUnitTest

# Inspect the built APK
$ANDROID_SDK/build-tools/35.0.0/aapt dump badging app/build/outputs/apk/release/app-release.apk | head
```

See [TESTING.md](TESTING.md) for current results.

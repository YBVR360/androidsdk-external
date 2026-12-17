# Running the `ybvrxrdemoapp` Sample

Setup guide for the Android XR sample app that exercises the new `com.ybvr.sdk`.

## 1. Toolchain

| Tool | Version |
|------|---------|
| **Android Studio** | **Quail 2026.1.1** (Canary channel — XR tooling is preview-only) |
| **JDK** | Studio's bundled **JBR** (21 in Quail); 17 minimum |
| **Gradle** | **8.13** (via the wrapper) |
| **Android Gradle Plugin** | **8.13.1** |
| **Kotlin** | **2.2.0** |
| **compileSdk / minSdk / targetSdk** | **36 / 26 / 34** |

Gradle, AGP, and Kotlin are pinned in the build files and provisioned on sync — nothing to install manually. Point *Settings → Build → Gradle → Gradle JDK* at the embedded JBR (the module targets Java 11 bytecode, but AGP 8.x needs JDK 17+ to run).

## 2. Android SDK components (SDK Manager)

- **SDK Platform 36**
- **SDK Platform 30**, **NDK 27.0.12077973** and **CMake 3.22.1**, for the `exoplayer2` build (tick *Show Package Details* in *SDK Tools* to pick versions)
- **Android XR system image** (for the emulator)

## 3. Get the code

```bash
git clone --recurse-submodules git@github.com:YBVR360/androidsdk.git
```

Open the **`androidsdk/YBVRAndroidSDK`** folder (the Gradle root) and let the sync finish. The ExoPlayer decode engine is the `exoplayer2` submodule, which Gradle builds automatically as an included build, so there is nothing to publish first.

## 4. Run

Create an **Android XR emulator** (XR device profile + the XR system image), or connect a **physical XR headset** via `adb`. Then select the **`ybvrxrdemoapp`** run config and hit **Run ▶** — or from `YBVRAndroidSDK/`:

```bash
./gradlew :ybvrxrdemoapp:installDebug
```

The app opens to the video list; pick a clip to enter the immersive player. All stream types (flat / 180° / 360° / control-room) play on both the emulator and a headset; the sample streams from the YBVR CDN, so internet is required.

## Troubleshooting

- **"requires Java 17" / AGP won't start** → set *Gradle JDK* to the embedded JBR (step 1).
- **`compileSdk 36` unknown / no XR system image** → you're on a stable Studio; switch to the **Canary** channel and install SDK Platform 36.

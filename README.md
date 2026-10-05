# YBVR Android SDK

360° and multi-camera video playback for Android, distributed as a Maven
repository. Current version: **28.1.261000**.

## Adding the SDK to your app

This repository *is* the Maven repository — point Gradle at the `maven/`
directory and declare one dependency.

**settings.gradle.kts**

```kotlin
dependencyResolutionManagement {
    repositories {
        maven { url = uri("/path/to/androidsdk-external/maven") }
        google()
        mavenCentral()
    }
}
```

**app/build.gradle.kts**

```kotlin
dependencies {
    implementation("com.ybvr:sdk:28.1.261000")
}
```

That single coordinate is enough. The POM pulls in the YBVR-patched ExoPlayer
build (2.14.0) and its modules transitively — there are no AAR files for you
to copy into `libs/` and no versions for you to keep in sync by hand.

## Requirements

| | |
|---|---|
| Min SDK | 24 |
| Compile SDK | 36 |
| JDK | 17 |
| Kotlin | 2.x (Java interop supported) |

## What's here

| Path | |
|---|---|
| `maven/` | The Maven repository: AARs and POMs |
| `docs/` | API reference (open `docs/index.html`) |
| `examples/ybvrxrdemoapp/` | Runnable Android XR sample consuming `maven/` |
| `examples/ybvrmobiledemoapp/` | Runnable phone/tablet sample consuming `maven/` |
| `examples/ybvrquestdemoapp/` | Runnable Meta Quest sample (2D window + immersive) consuming `maven/` |
| `MANIFEST.txt` | Versions, build date, SHA-256 of every artifact |

## Running the examples

```bash
(cd examples/ybvrxrdemoapp && ./gradlew :app:assembleDebug)
(cd examples/ybvrmobiledemoapp && ./gradlew :app:assembleDebug)
(cd examples/ybvrquestdemoapp && ./gradlew :app:assembleDebug)
```

Each resolves the SDK from `maven/` by relative path, so they work straight from a
clone with no extra setup.

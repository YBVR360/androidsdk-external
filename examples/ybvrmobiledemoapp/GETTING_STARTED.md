# Running the `ybvrmobiledemoapp` Sample

Setup guide for the Android phone/tablet sample app that exercises the new `com.ybvr.sdk`.

For the Android XR equivalent see [`../ybvrxrdemoapp/GETTING_STARTED.md`](../ybvrxrdemoapp/GETTING_STARTED.md). The two samples share their structure, theme and content list; they differ in how pixels reach the screen — XR draws into a spatial surface, mobile reprojects through the SDK's `ImmersiveRenderer`.

For Meta Quest see [`../ybvrquestdemoapp/GETTING_STARTED.md`](../ybvrquestdemoapp/GETTING_STARTED.md): this sample in a Horizon OS window, plus an immersive Meta Spatial SDK presentation of the same player.

## 1. Toolchain

| Tool | Version |
|------|---------|
| **Android Studio** | Ladybug or newer |
| **JDK** | Studio's bundled **JBR** (21); 17 minimum |
| **Gradle** | **8.13** (via the wrapper) |
| **Android Gradle Plugin** | **8.13.1** |
| **Kotlin** | **2.2.0** |
| **compileSdk / minSdk / targetSdk** | **36 / 26 / 34** |

Gradle, AGP and Kotlin are pinned in the build files and provisioned on sync — nothing to install manually. Point *Settings → Build → Gradle → Gradle JDK* at the embedded JBR (the module targets Java 11 bytecode, but AGP 8.x needs JDK 17+ to run).

## 2. Android SDK components (SDK Manager)

- **SDK Platform 36**

## 3. Get the code

```bash
git clone --recurse-submodules git@github.com:YBVR360/androidsdk.git
```

Open the **`androidsdk/YBVRAndroidSDK`** folder (the Gradle root) and let the sync finish. The ExoPlayer decode engine ships as prebuilt AARs in `ybvrdemoapp/libs/`, so you don't build the submodule.

## 4. Run

Connect a phone or tablet over `adb`, or start any Android emulator with Play-store-free system image API 26+. Select the **`ybvrmobiledemoapp`** run configuration and hit **Run ▶** — or from `YBVRAndroidSDK/`:

```bash
./gradlew :ybvrmobiledemoapp:installDebug
```

The app opens to the video list; pick a clip to enter the player. The sample streams from the YBVR CDN, so internet is required.

> **Building from a terminal rather than Studio?** The Gradle wrapper uses whatever `java` is on your `PATH`, and will fail with *"Dependency requires at least JVM runtime version 11"* if that is a JRE 8. Studio reads `org.gradle.java.home` from `local.properties`, but the CLI does not. Either export `JAVA_HOME` for the shell:
> ```bash
> export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"
> ```
> or move that line into `gradle.properties`, which Gradle does read.

## 5. What the sample shows

**Content list** — a titled grid of cards, parsed from the bundled `res/raw/videos.json`, so it renders without a network round-trip or a working remote config. Replace that file with your own catalogue. One column on a phone, two on a tablet.

Each card shows the title, a **LIVE NOW** badge when `isLive` is set, and a tag describing how the content is presented. That tag comes from `contentType`, which the catalogue states because the real projection is not known until signaling resolves — by which point the viewer has already chosen:

| `contentType` | Tag |
|---|---|
| `"immersive"` | Immersive |
| `"single-view"` | Single-View |
| `"multiview"` | Multiview |

An absent or unrecognised value simply omits the tag.

**Player** — a full-screen `YbVideoView` with the playback controls overlaid. The player locks to landscape on phones.

| Gesture | Effect |
|---|---|
| Tap | Show / hide the controls |
| Drag | Pan an immersive view |
| Fling | Pan with inertia |
| Pinch | Zoom, 10°–120° field of view |
| **Recenter** | Return the view to centre (zoom is left as it is) |

**Multicamera** comes in two shapes, and the sample picks between them from the stream's geometry:

- **Camera Map** — a viewpoint map with a pin per Point-of-View, positioned from the stream's `MapPresentation`. Tap a pin to switch camera.
- **Control room** — a server-composited mosaic. The right-edge drawer hosts one live miniscreen per camera, each a separate crop of the single decoded frame. Tap one to promote it.

**Audio and subtitles** — the globe button lists audio languages, the CC button lists subtitle tracks (with an *Off* row). Each button is disabled when the stream offers nothing to choose.

The two track sources are never mixed. A stream with signaling uses only the tracks signaling declares — that is the content author's statement of what exists, so the manifest is not consulted as a fallback. A stream opened without signaling uses ExoPlayer's manifest detection, and needs more than one track before the button is worth offering.

**Live streams** — set `"isLive": true` on a catalogue entry and the bar adapts: the total-time
label becomes a LIVE indicator and the timeline turns red.

Whether a live stream can be seeked is content metadata, because the SDK reports no seekability:
add `"allowsTimeshift": true` to the entry to declare a DVR window.

| | `allowsTimeshift` absent or false | `"allowsTimeshift": true` |
|---|---|---|
| Skip and play/pause buttons | disabled | enabled |
| Scrubber | locked, shown full | draggable within the window |
| LIVE indicator | always red, inert | red at the edge, grey behind it — **tap to catch up** |

The elapsed label is separate from seekability. A live **event** has a start to count from, so it
shows the elapsed time whether or not it can be seeked. A channel that simply runs has no such
reference point — mark it `"isContinuousLive": true` and the label is omitted.

| | Elapsed label |
|---|---|
| Live event (default) | shown |
| `"isContinuousLive": true` | hidden |

## 6. Sample content

The bundled list covers the projections the SDK handles, so you can see each rendering path:

| Clip | Exercises |
|---|---|
| Laver Cup CR v1 | Control room v1 — drawer + crop slots |
| BMX dirt HighLights CROOM ONLY | Control room |
| NASCAR Xfinity Series Championship in 40 | Multicamera + camera map |
| NASCAR Cup Series Behind the Scenes | Equidome |
| UFC Flyweight Bout | Multicamera |
| Basketball CM32 | CubeMap32 — the projection `DirectRenderer` renders *wrong* rather than blank |
| BBB flat NS | Plain DASH, no signaling — the flat pass-through path |

All bundled clips are on-demand, so none of them exercise the live controls described below.

## 7. Where things live

| Path | What |
|---|---|
| `viewmodels/VideoContentViewModel.kt` | Builds the `PlaybackConfig`, including the renderer pipeline — **start here** |
| `screens/VideoPlayerScreen.kt` | Player lifecycle, state plumbing, and the overlay composition |
| `input/ImmersiveTouchController.kt` | Touch → `ImmersiveCamera`, and the viewport feed back to the SDK |
| `screens/playbackControls/` | The control bar, toggles, camera map and track menus |
| `screens/controlRoom/` | The multicamera drawer and its crop-slot surfaces |
| `tools/svg2vd.py` | Regenerates the `res/drawable` icons from their source SVGs |

### The one decision to copy carefully

`VideoContentViewModel.setVideoContent` orders the `RendererPipeline` by whether the stream publishes signaling. That ordering is load-bearing: `bestEntryFor` returns the **first** registered renderer when the geometry is not yet known, so a stream opened with `SignalingConfig.None` must meet the flat pass-through first — otherwise `ImmersiveRenderer` reprojects a flat 16:9 frame onto a sphere. See `DOCS/immersive-renderer-guide.md` §5.

## Troubleshooting

- **"requires Java 17" / AGP won't start** → set *Gradle JDK* to the embedded JBR (step 1), or export `JAVA_HOME` for terminal builds (step 4).
- **A 360° clip plays as a flat rectangle** → the pipeline fell through to `DirectRenderer`. Check that the stream's signaling resolved and that `ImmersiveRenderer` is registered ahead of it.
- **A cube-map clip looks scrambled** → check the `stamped` flag. The sample derives it from `signalingVersion == "v2"`; a wrong value produces a wrong image, not a blank one.
- **Rendering freezes after backgrounding** → the output surface was not parked. `VideoPlayerScreen` calls `setOutputSurfaceEnabled(false)` on `ON_PAUSE`; if you lift the player code, take that with it.
- **`NoClassDefFoundError` on opening any video** → a third-party dependency of the ExoPlayer AARs is missing. They are consumed as bare `files(...)` with no POM, so nothing declares them transitively and the failure appears only at runtime. `com.google.guava:guava` is the known case; compare `build.gradle.kts` against `ybvrkotlindemoapp`'s.
- **Slow cold start** → expected in a debug build: ~3.3s on a 2018-era phone, of which ~1.5s is class loading for a 25MB, 22-dex APK. SDK initialisation is only ~100ms of it. Build a release variant before treating this as a problem.
- **A camera switch reverts after ~10s** → `UpdateRotation` is not being fed. On OTT streams the switch only commits once the viewport reporter closes; `ImmersiveTouchController` drives that.

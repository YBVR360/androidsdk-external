# Running the `ybvrquestdemoapp` Sample

Setup guide for the Meta Quest sample app that exercises the new `com.ybvr.sdk`.

It is the phone/tablet sample — [`../ybvrmobiledemoapp/GETTING_STARTED.md`](../ybvrmobiledemoapp/GETTING_STARTED.md) — brought to Quest, feature for feature, in two presentations:

- **2D** — a resizable window in Horizon Home. The mobile player, as it is: the SDK's `ImmersiveRenderer` reprojects 180°/360° into a flat `YbVideoView`, and you look around by dragging.
- **Immersive** — a Meta Spatial SDK scene over passthrough. The video is a Meta compositor layer — a screen in your room, or a sphere around you — and you look around with your head.

The two share their catalogue, their controls and the player state behind them, and switch between each other mid-video without losing your place. The Android XR equivalent is [`../ybvrxrdemoapp/GETTING_STARTED.md`](../ybvrxrdemoapp/GETTING_STARTED.md).

## 1. Toolchain

| Tool | Version |
|------|---------|
| **Android Studio** | Ladybug or newer |
| **JDK** | Studio's bundled **JBR** (21); 17 minimum |
| **Gradle** | **8.13** (via the wrapper) |
| **Android Gradle Plugin** | **8.13.1** |
| **Kotlin** | **2.2.0** |
| **Meta Spatial SDK** | **0.13.2** (Gradle plugin and libraries, from Maven Central) — 0.13 is the first with `PanelSceneObject.setCrop` |
| **compileSdk / minSdk / targetSdk** | **36 / 34 / 34** — Horizon OS is Android 14 |

Gradle, AGP, Kotlin and the Spatial SDK are pinned in the build files and provisioned on sync — nothing to install manually. Point *Settings → Build → Gradle → Gradle JDK* at the embedded JBR (the module targets Java 17 bytecode, and AGP 8.x needs JDK 17+ to run).

## 2. Android SDK components (SDK Manager)

- **SDK Platform 36**

## 3. Get the code

```bash
git clone --recurse-submodules git@github.com:YBVR360/androidsdk.git
```

Open the **`androidsdk/YBVRAndroidSDK`** folder (the Gradle root) and let the sync finish. `:sdk` resolves the ExoPlayer engine from `build/maven-staging/`, which is not committed — on a fresh clone, publish it first as the repository README's *Step 2* describes. (The `exoplayer2` build pins a Java 17 toolchain; if Gradle cannot find one, pass `-Porg.gradle.java.installations.paths=/path/to/jdk-17`.)

## 4. Run

Connect a Quest 2, 3 or Pro (the devices the manifest declares) over `adb`, with developer mode enabled. Select the **`ybvrquestdemoapp`** run configuration and hit **Run ▶** — or from `YBVRAndroidSDK/`:

```bash
./gradlew :ybvrquestdemoapp:installDebug
```

The app opens as a 2D window on the video list. The sample streams from the YBVR CDN, so internet is required.

> **Building from a terminal rather than Studio?** The Gradle wrapper uses whatever `java` is on your `PATH`, and will fail with *"Dependency requires at least JVM runtime version 11"* if that is a JRE 8. Export `JAVA_HOME` for the shell:
> ```bash
> export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"
> ```

## 5. What the sample shows

**Content list** — the design's Video Library: a titled grid of cards parsed from the bundled `res/raw/videos.json`. Each card shows the title, a **LIVE NOW** badge when `isLive` is set, and a tag from `contentType` (`"immersive"` / `"single-view"` / `"multiview"`), exactly as in the mobile sample. The **Immersive** pill in the corner of the 2D list opens the immersive scene on its own list; the **2D** pill there comes back.

**Controls** — the same in both presentations: title and active camera, the timeline, back, volume, ±10s, play/pause, subtitles and audio language; above it a toggle row (Camera Map, Recenter, and the switch to the other presentation); below it, on demand, the camera map. They hide after 5s without use.

| | 2D window | Immersive scene |
|---|---|---|
| Show / hide the controls | Click the video | Trigger (away from the controls hides them), or **B** |
| Look around | Drag, with fling | Your head |
| Zoom | Thumbstick | — |
| Back to the list | Back in the panel | Back in the panel, or hold **B** |
| Recenter | The view to centre | The screen or sphere, and the panels, in front of you — also the system recenter |
| Subtitles | Drawn by `YbVideoView` | A caption panel over the video, fed by `YbVideo.addSubtitleListener` |

The volume button opens a slider rather than toggling mute, as the design pairs them; drag it to zero to mute.

**Staging (immersive)** — the video's layer is chosen from the *opening camera's* geometry once signaling has been parsed: a screen for flat content and control rooms, a hemisphere for 180° and equidome, a sphere for 360°. A screen can be grabbed and moved. Cube-map projections are not supported on the XR samples; a cube-map camera stages as a screen and cannot be switched to.

**Multicamera** — the **Camera Map** lays out every viewpoint on its real position, over the stream's `MapPresentation` poster. A control room is one **Multiview** pin in its own field, and its cameras are picked from its miniscreens: the right-edge drawer in 2D, two columns of live miniscreens flanking the main screen in immersive. In the immersive scene a switch to a camera with a different projection rebuilds the layer once the decoder confirms the switch, while playback continues.

**Audio, subtitles, live** — identical to the mobile sample, which describes them in full: the two track sources are never mixed, and `isLive` / `allowsTimeshift` / `isContinuousLive` in the catalogue drive the live timeline.

**Switching presentation** — the toggle row's **Immersive** / **2D** switch hands the video to the other presentation as it is: its position, its camera, whether it was paused, and its volume. A live stream without timeshift arrives at the live edge.

## 6. Sample content

The bundled list is the mobile sample's, so each rendering path can be compared across the three samples. See [the mobile guide](../ybvrmobiledemoapp/GETTING_STARTED.md#6-sample-content) for what each clip exercises.

## 7. Where things live

| Path | What |
|---|---|
| `MainActivity.kt` | The 2D entry point and launcher target (`com.oculus.intent.category.2D`) |
| `screens/VideoPlayerScreen.kt` | The 2D player: `YbVideoView`, touch, the control-room drawer |
| `screens/PlaybackState.kt` | Everything the controls show, derived from the player — **shared by both presentations** |
| `screens/playbackControls/` | The Quest-styled controls: panel, toggle row, menus, camera map, and the stack that composes them |
| `immersive/ImmersiveActivity.kt` | The immersive entry point: scene, panels, systems |
| `immersive/ImmersiveViewModel.kt` | The immersive player: staging, camera switching and layer rebuilds, placement — **start here for the immersive side** |
| `immersive/entities/VideoPanelEntity.kt` | One compositor staging: the main layer and control-room miniscreens, and their surface handoff to the SDK |
| `immersive/systems/` | Head-pose → `UpdateRotation`, controller input, the control-room layout |
| `immersive/panels/` | The library, controls and caption panels (in-process Compose) |
| `hybrid/HybridMode.kt` | The 2D ↔ immersive handoff |
| `viewmodels/VideoContentViewModel.kt` | The catalogue, and both renderer pipelines |
| `tools/` | `svg2vd.py`, and the Figma SVGs the Quest icons are generated from |

### The decisions to copy carefully

- **Two pipelines.** The 2D window renders through `ImmersiveRenderer → ControlRoomRenderer → DirectRenderer`, ordered as the mobile sample explains. The immersive scene has no `ImmersiveRenderer` at all — the compositor does the projecting — so it declares `DirectRenderer → ControlRoomRenderer`, and the layer it stages is what makes a frame a sphere or a screen. See `VideoContentViewModel.immersivePlaybackConfig`.
- **Rebuild on confirmation, not on request.** A layer's shape is fixed when it is registered, so a switch across projections replaces it — but only once `onCameraChangeConfirmed` fires. The confirmation is produced by a rendered frame, so surfaces must stay attached while the switch is pending, and the outgoing panel's surfaces must be detached *at* confirmation, before the rebuild. See `ImmersiveViewModel.cameraListener`.
- **Register all control-room surfaces together, and park the hidden ones.** Miniscreens take crop slots in registration order and are keyed by camera, not panel. A hidden miniscreen that is still enabled fills its buffer queue and freezes the whole control room. See `VideoPanelEntity`.
- **Crop the YBVR stamp wherever the frame is shown as it is.** A stamped stream carries a border of data pixels in every frame. `ImmersiveRenderer` samples inside it, but a compositor layer and the 2D flat pass-through show the whole frame, so both crop 1.5% off each edge (`data/Stamp.kt`): the immersive layer with `PanelSceneObject.setCrop`, the 2D flat view by laying the video view out that much larger than the window. (Scaling the `SurfaceView` instead, as the mobile sample does, has no effect in a Horizon OS window.)
- **Video layers go behind the UI.** Every video layer uses `zIndex = -1`; at 0 or above a compositor layer draws over the scene's panels, hiding the captions and controls.

## Troubleshooting

- **"requires Java 17" / AGP won't start** → set *Gradle JDK* to the embedded JBR (step 1), or export `JAVA_HOME` for terminal builds (step 4).
- **`Could not resolve com.ybvr.android.exoplayer:...`** → the ExoPlayer staging repo has not been published (step 3).
- **The app opens in VR instead of a window** → it was launched on `ImmersiveActivity`; the launcher target is `MainActivity`.
- **A camera switch reverts after ~10s** → the rotation feed is not reaching `YbVideo.UpdateRotation`: `HeadPoseSystem` in immersive, `ImmersiveTouchController` in 2D. A camera switch on an OTT stream only commits while reports keep arriving.
- **The screen or sphere goes black after a camera switch** → search logcat for `[SWITCH]` (tag `ImmersiveViewModel`); the log shows each stage of the switch and whether the layer was rebuilt or restaged.
- **A control room's miniscreens stay black** → look for `miniscreen … rejected` from `VideoPanelEntity`: secondary surfaces are refused while a single-surface renderer is active, and are re-pushed on the next restage.

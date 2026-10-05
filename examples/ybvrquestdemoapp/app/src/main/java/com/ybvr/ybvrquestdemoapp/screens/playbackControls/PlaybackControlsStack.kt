package com.ybvr.ybvrquestdemoapp.screens.playbackControls

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.ybvr.ybvrquestdemoapp.screens.PlaybackUi
import kotlin.math.roundToInt

/** Which of the mutually exclusive track menus is open beside the panel. */
private enum class PlayerMenu { None, Audio, Subtitles }

/**
 * The Meta Quest control stack: the [PlaybackToggleRow], the [PlaybackControlsPanel] and, on
 * demand, the [CameraMap] beneath it — with the audio / subtitle [LanguageMenu] hung beside the
 * panel. The 2D player draws it over the video; the immersive scene draws it on its controls
 * panel.
 *
 * Compose it only while the controls are showing. Everything it opens — a menu, the map — is
 * state local to it, so hiding the controls closes them too; otherwise they would linger as
 * invisible state, and the next press on their button would shut something the viewer cannot see.
 *
 * @param modifier the area the stack and its menus lay out in.
 * @param stackAlignment where in that area the stack sits.
 * @param onInteract refreshes the controls' idle timer; called on any pointer activity over them.
 * @param onStackPlaced the stack's bounds in the root, whenever they change — they grow as the
 *   camera map or the volume popover opens. The immersive scene keeps its captions clear of them.
 */
@Composable
fun PlaybackControlsStack(
    ui: PlaybackUi,
    cameraPins: List<CameraMapPin>,
    multiviewPin: CameraMapPin?,
    mapPosterUrl: String?,
    hasCameraMap: Boolean,
    showRecenter: Boolean,
    onRecenter: () -> Unit,
    modeSwitch: ModeSwitch,
    onSelectCamera: (Int) -> Unit,
    onInteract: () -> Unit,
    stackAlignment: Alignment,
    modifier: Modifier = Modifier,
    onStackPlaced: (Rect) -> Unit = {},
) {
    // Only one menu at a time — they occupy the same slot beside the panel.
    var openMenu by remember { mutableStateOf(PlayerMenu.None) }
    var cameraMapVisible by remember { mutableStateOf(false) }

    // Where the area and the control panel sit on screen, so a track menu can be hung beside the
    // panel. Null until each has been placed.
    var areaBounds by remember { mutableStateOf<Rect?>(null) }
    var panelBounds by remember { mutableStateOf<Rect?>(null) }

    Box(modifier = modifier.onGloballyPositioned { areaBounds = it.boundsInRoot() }) {
        Column(
            modifier = Modifier
                .align(stackAlignment)
                .onGloballyPositioned { onStackPlaced(it.boundsInRoot()) }
                .keepControlsAlive(onInteract),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(STACK_GAP),
        ) {
            // Recenter only means something when there is a view to recentre; the map button only
            // when there is more than one viewpoint to choose between. The mode switch is always
            // offered: every stream can be watched in either presentation.
            PlaybackToggleRow(
                showCameraMap = hasCameraMap,
                cameraMapSelected = cameraMapVisible,
                onCameraMap = {
                    onInteract()
                    cameraMapVisible = !cameraMapVisible
                },
                showRecenter = showRecenter,
                onRecenter = {
                    onInteract()
                    onRecenter()
                },
                modeSwitch = modeSwitch.copy(onClick = {
                    onInteract()
                    modeSwitch.onClick()
                }),
            )

            PlaybackControlsPanel(
                title = ui.title,
                cameraName = ui.cameraName,
                currentTime = ui.currentTime,
                duration = ui.duration,
                progress = ui.progress,
                durationMs = ui.durationMs,
                isPlaying = ui.isPlaying,
                isBuffering = ui.isBuffering,
                volume = ui.volume,
                onVolumeChange = ui.onVolumeChange,
                onBack = ui.onBack,
                onPlayPause = ui.onPlayPause,
                onRewind = ui.onRewind,
                onForward = ui.onForward,
                onSeek = ui.onSeek,
                captionsEnabled = ui.selectedSubtitle != null,
                captionsMenuOpen = openMenu == PlayerMenu.Subtitles,
                languageMenuOpen = openMenu == PlayerMenu.Audio,
                subtitlesAvailable = ui.subtitlesAvailable,
                audioAvailable = ui.audioAvailable,
                isLive = ui.isLive,
                timeshiftAllowed = ui.timeshiftAllowed,
                atLiveEdge = ui.atLiveEdge,
                isContinuousLive = ui.isContinuousLive,
                onGoLive = ui.onGoLive,
                onCaptions = {
                    onInteract()
                    // A single track needs no menu: the button is the on/off switch. The button is
                    // inert when nothing is available, so no empty-list case here.
                    if (ui.subtitleLanguages.size == 1) {
                        ui.onSelectSubtitle(
                            if (ui.selectedSubtitle != null) null else ui.subtitleLanguages.first()
                        )
                    } else {
                        openMenu =
                            if (openMenu == PlayerMenu.Subtitles) PlayerMenu.None
                            else PlayerMenu.Subtitles
                    }
                },
                onLanguage = {
                    onInteract()
                    openMenu = if (openMenu == PlayerMenu.Audio) PlayerMenu.None else PlayerMenu.Audio
                },
                modifier = Modifier.onGloballyPositioned { panelBounds = it.boundsInRoot() },
            )

            if (hasCameraMap && cameraMapVisible) {
                Spacer(Modifier.height(MAP_EXTRA_GAP))
                CameraMap(
                    pins = cameraPins,
                    multiviewPin = multiviewPin,
                    posterUrl = mapPosterUrl,
                    onSelect = { cameraId ->
                        onInteract()
                        onSelectCamera(cameraId)
                    },
                )
            }
        }

        // The track menus hang beside the control panel, top edge 56dp below the panel's, as the
        // design lays them out — placed from the panel's measured bounds rather than inside its
        // column, so opening one never shifts the panel sideways. In an area too narrow for that,
        // the menu slides left over the panel's end rather than out of the area.
        //
        // They must also be the LAST children of this Box. Compose hit-tests overlapping siblings
        // in reverse order and stops at the first one hit, and the control column carries a
        // pointer-input modifier spanning its whole bounds — so a menu declared ahead of it still
        // draws, but loses every tap landing inside it.
        val panel = panelBounds
        val area = areaBounds
        if (openMenu != PlayerMenu.None && panel != null && area != null) {
            val density = LocalDensity.current
            val (menuX, menuY, menuMaxHeight) = with(density) {
                val x = (panel.right - area.left + MENU_GAP.toPx())
                    .coerceAtMost(area.width - MENU_WIDTH.toPx())
                    .coerceAtLeast(0f)
                val y = panel.top - area.top + MENU_TOP_OFFSET.toPx()
                Triple(x, y, (area.height - y).coerceAtLeast(0f).toDp())
            }
            Box(
                modifier = Modifier
                    .offset { IntOffset(menuX.roundToInt(), menuY.roundToInt()) }
                    .heightIn(max = menuMaxHeight)
                    .keepControlsAlive(onInteract),
            ) {
                when (openMenu) {
                    PlayerMenu.Audio -> LanguageMenu(
                        languages = ui.audioLanguages,
                        selected = ui.selectedAudio,
                        onSelect = { tag ->
                            ui.onSelectAudio(tag)
                            openMenu = PlayerMenu.None
                        },
                        title = "Languages",
                    )

                    PlayerMenu.Subtitles -> LanguageMenu(
                        languages = ui.subtitleLanguages,
                        selected = ui.selectedSubtitle,
                        onSelect = { tag ->
                            ui.onSelectSubtitle(tag)
                            openMenu = PlayerMenu.None
                        },
                        title = "Subtitles",
                        offLabel = "Off",
                        onSelectOff = {
                            ui.onSelectSubtitle(null)
                            openMenu = PlayerMenu.None
                        },
                    )

                    PlayerMenu.None -> Unit
                }
            }
        }
    }
}

/**
 * Keeps the controls from auto-hiding while they are being used.
 *
 * Observes pointer events on the [PointerEventPass.Initial] pass without consuming them, so the
 * buttons and the timeline still receive the same gestures.
 */
fun Modifier.keepControlsAlive(onInteract: () -> Unit): Modifier =
    this.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                awaitPointerEvent(PointerEventPass.Initial)
                onInteract()
            }
        }
    }

// ── Layout constants ──────────────────────────────────────────────────────────

private val STACK_GAP = 8.dp

// A track menu hangs beside the control panel: this far to its right, its top this far below the
// panel's (Figma PlayBackControls with Menu, Meta Quest).
private val MENU_GAP = 8.dp
private val MENU_TOP_OFFSET = 56.dp

// The camera map sits a little further below the panel than the toggle row sits above it: 12dp
// in the design against the stack's 8dp.
private val MAP_EXTRA_GAP = 4.dp

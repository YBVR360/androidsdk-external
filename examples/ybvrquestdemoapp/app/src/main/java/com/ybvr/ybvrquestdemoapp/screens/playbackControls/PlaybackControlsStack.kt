package com.ybvr.ybvrquestdemoapp.screens.playbackControls

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.ybvr.ybvrquestdemoapp.screens.PlaybackUi
import kotlin.math.roundToInt

/**
 * Which of the mutually exclusive pop-ups is open: the volume popover, or a track menu. Held by
 * [com.ybvr.ybvrquestdemoapp.screens.ControlsVisibility], so that Back, the viewer leaving and
 * auto-hide can close or wait for it.
 */
enum class PlayerMenu { None, Volume, Audio, Subtitles }

/**
 * The Meta Quest control stack: the [PlaybackToggleRow], the [PlaybackControlsPanel] and, on
 * demand, the [CameraMap] beneath it — with the audio / subtitle [LanguageMenu] hung beside the
 * panel. The immersive scene draws it on its controls panel.
 *
 * Compose it only while the controls are showing. A track menu is state local to it, so hiding
 * the controls closes it; otherwise it would linger as invisible state, and the next press on its
 * button would shut something the viewer cannot see. The camera map is different: its open state
 * is the caller's ([cameraMapOpen]), so it hides with the controls and comes back with them, as on
 * mobile (APP-6, STREAM-13969). Its toggle is drawn selected whenever it is open.
 *
 * The stack watches for no interaction itself: apply [keepControlsAlive] to the host's root. On a
 * child here it would span that child's whole bounds and block whatever lies beneath it.
 *
 * @param modifier the area the stack and its menus lay out in.
 * @param stackAlignment where in that area the stack sits.
 * @param cameraMapOpen whether the camera map is open, kept by the caller across the controls
 *   hiding; see [com.ybvr.ybvrquestdemoapp.screens.ControlsVisibility.cameraMapOpen].
 * @param onInteract refreshes the controls' idle timer; called when one of its buttons is used.
 * @param onStackPlaced the stack's bounds in the root, whenever they change — they grow as the
 *   camera map or the volume popover opens. The immersive scene keeps its captions clear of them.
 * @param onMenuPlaced an open track menu's bounds in the root, or null once none is open. With
 *   [onStackPlaced], where the stack draws anything — the immersive scene treats a ray on the rest
 *   of its panel as off the controls.
 */
@Composable
fun PlaybackControlsStack(
    ui: PlaybackUi,
    cameraPins: List<CameraMapPin>,
    multiviewPin: CameraMapPin?,
    mapPosterUrl: String?,
    hasCameraMap: Boolean,
    cameraMapOpen: Boolean,
    onCameraMapOpenChange: (Boolean) -> Unit,
    onSelectCamera: (Int) -> Unit,
    onInteract: () -> Unit,
    stackAlignment: Alignment,
    modifier: Modifier = Modifier,
    onStackPlaced: (Rect) -> Unit = {},
    onMenuPlaced: (Rect?) -> Unit = {},
    /**
     * The open pop-up. A getter, read afresh each time: the press handler that closes the menu
     * must see it as it is at the release, after a tapped button has changed it.
     */
    menu: () -> PlayerMenu = { PlayerMenu.None },
    onMenuChange: (PlayerMenu) -> Unit = {},
) {
    // Only one pop-up at a time: the track menus share a slot beside the panel, and opening any
    // pop-up closes the one that was open.
    val openMenu = menu()
    val trackMenuOpen = openMenu == PlayerMenu.Audio || openMenu == PlayerMenu.Subtitles
    LaunchedEffect(trackMenuOpen) { if (!trackMenuOpen) onMenuPlaced(null) }
    val closeOnPress = Modifier.closeMenuOnPress(menu = menu, close = onMenuChange)

    // Where the area and the control panel sit on screen, so a track menu can be hung beside the
    // panel. Null until each has been placed.
    var areaBounds by remember { mutableStateOf<Rect?>(null) }
    var panelBounds by remember { mutableStateOf<Rect?>(null) }

    // The volume popover hangs below the panel without taking layout space, so the stack's own
    // bounds miss it; what is reported is the union of the two.
    var columnBounds by remember { mutableStateOf<Rect?>(null) }
    var popoverBounds by remember { mutableStateOf<Rect?>(null) }
    LaunchedEffect(columnBounds, popoverBounds) {
        val column = columnBounds ?: return@LaunchedEffect
        val popover = popoverBounds
        onStackPlaced(
            if (popover == null) column
            else Rect(
                left = minOf(column.left, popover.left),
                top = minOf(column.top, popover.top),
                right = maxOf(column.right, popover.right),
                bottom = maxOf(column.bottom, popover.bottom),
            )
        )
    }

    Box(modifier = modifier.onGloballyPositioned { areaBounds = it.boundsInRoot() }) {
        Column(
            modifier = Modifier
                .align(stackAlignment)
                .onGloballyPositioned { columnBounds = it.boundsInRoot() },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(STACK_GAP),
        ) {
            // The map button only when there is more than one viewpoint to choose between.
            PlaybackToggleRow(
                showCameraMap = hasCameraMap,
                cameraMapSelected = cameraMapOpen,
                onCameraMap = {
                    onInteract()
                    onCameraMapOpenChange(!cameraMapOpen)
                },
                modifier = closeOnPress,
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
                volumeOpen = openMenu == PlayerMenu.Volume,
                onVolume = {
                    onInteract()
                    onMenuChange(if (openMenu == PlayerMenu.Volume) PlayerMenu.None else PlayerMenu.Volume)
                },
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
                        onMenuChange(
                            if (openMenu == PlayerMenu.Subtitles) PlayerMenu.None
                            else PlayerMenu.Subtitles
                        )
                    }
                },
                onLanguage = {
                    onInteract()
                    onMenuChange(if (openMenu == PlayerMenu.Audio) PlayerMenu.None else PlayerMenu.Audio)
                },
                onVolumePopoverPlaced = { popoverBounds = it },
                // Above the camera map, which the volume popover hangs over.
                modifier = Modifier
                    .zIndex(1f)
                    .onGloballyPositioned { panelBounds = it.boundsInRoot() }
                    // The volume popover is the panel's child, so its presses reach the panel.
                    .closeMenuOnPress(
                        menu = menu,
                        close = onMenuChange,
                        isInMenu = { position ->
                            val origin = panelBounds?.topLeft
                            val popover = popoverBounds
                            origin != null && popover != null && popover.contains(position + origin)
                        },
                    ),
            )

            if (hasCameraMap && cameraMapOpen) {
                Spacer(Modifier.height(MAP_EXTRA_GAP))
                CameraMap(
                    pins = cameraPins,
                    multiviewPin = multiviewPin,
                    posterUrl = mapPosterUrl,
                    onSelect = { cameraId ->
                        onInteract()
                        onSelectCamera(cameraId)
                    },
                    modifier = closeOnPress,
                )
            }
        }

        // The track menus hang beside the control panel, top edge 56dp below the panel's, as the
        // design lays them out — placed from the panel's measured bounds rather than inside its
        // column, so opening one never shifts the panel sideways. In an area too narrow for that,
        // the menu slides left over the panel's end rather than out of the area.
        //
        // They stay the LAST children of this Box. Compose hit-tests overlapping siblings in reverse
        // order and stops at the first one hit, so a menu declared ahead of the column would lose
        // taps wherever the panel's buttons overlap it.
        val panel = panelBounds
        val area = areaBounds
        if (trackMenuOpen && panel != null && area != null) {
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
                    .onGloballyPositioned { onMenuPlaced(it.boundsInRoot()) },
            ) {
                // Selecting leaves the menu open, so several tracks can be tried in a row.
                when (openMenu) {
                    PlayerMenu.Audio -> LanguageMenu(
                        languages = ui.audioLanguages,
                        selected = ui.selectedAudio,
                        onSelect = { tag -> ui.onSelectAudio(tag) },
                        title = "Languages",
                    )

                    PlayerMenu.Subtitles -> LanguageMenu(
                        languages = ui.subtitleLanguages,
                        selected = ui.selectedSubtitle,
                        onSelect = { tag -> ui.onSelectSubtitle(tag) },
                        title = "Subtitles",
                        offLabel = "Off",
                        onSelectOff = { ui.onSelectSubtitle(null) },
                    )

                    PlayerMenu.Volume, PlayerMenu.None -> Unit
                }
            }
        }
    }
}

/**
 * Keeps the controls from auto-hiding while they are being used.
 *
 * Observes pointer events on the [PointerEventPass.Initial] pass without consuming them, so the
 * buttons, the timeline and the video still receive the same gestures. Apply it to the host's
 * root: Compose stops at the first sibling a touch hits, so on a child it would block hit-testing
 * of everything beneath that child's bounds (APP-7).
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

/**
 * Closes the open pop-up after a press on this element, unless the press landed in the pop-up
 * ([isInMenu], given the press position in this element's coordinates) or itself changed what is
 * open. A press on the button that opened the pop-up toggles it shut, and one on another pop-up's
 * button opens that one; both leave nothing for this to do.
 *
 * Observes on the [PointerEventPass.Initial] pass and acts on the release's
 * [PointerEventPass.Final] pass, after the element's buttons have handled it, without consuming
 * anything. Apply it to the solid parts of the stack only: on a parent spanning gaps, it would
 * make those gaps block what lies beneath (APP-7).
 */
private fun Modifier.closeMenuOnPress(
    menu: () -> PlayerMenu,
    close: (PlayerMenu) -> Unit,
    isInMenu: (Offset) -> Boolean = { false },
): Modifier =
    this.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val press = awaitPointerEvent(PointerEventPass.Initial)
                if (press.type != PointerEventType.Press) continue
                val openAtPress = menu()
                if (openAtPress == PlayerMenu.None) continue
                if (isInMenu(press.changes.first().position)) continue
                do {
                    val event = awaitPointerEvent(PointerEventPass.Final)
                } while (event.changes.any { it.pressed })
                if (menu() == openAtPress) close(PlayerMenu.None)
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

package com.ybvr.ybvrquestdemoapp.immersive.systems

import com.meta.spatial.core.Pose
import com.meta.spatial.core.SystemBase
import com.meta.spatial.core.Vector2
import com.meta.spatial.core.Vector3
import com.meta.spatial.toolkit.Transform
import com.ybvr.ybvrquestdemoapp.immersive.entities.VideoPanelEntity
import kotlin.math.ceil
import kotlin.math.min

/**
 * Lays out a control room's miniscreens — the immersive counterpart of the 2D player's
 * `ControlRoomDrawer`.
 *
 * The layout is the design's (Figma "Meta / Multiview", node 537:11248): the main screen in the
 * middle with the miniscreens in two columns flanking it, each column centred on the main screen's
 * height. Cameras alternate between the columns — even indices on the left, odd on the right —
 * as in the Android XR sample. Sizes are proportions of the main screen, taken from the design; a
 * column of more cameras than the design's two shrinks its tiles rather than growing past the
 * main screen's height.
 *
 * The tiles are compositor quads parented to the main screen, registered at their final size
 * ([tileSize]) so this system only has to place them in the main screen's local space, and they
 * follow it when it is grabbed. Picking a tile is not done here: each one takes its own clicks
 * through the Spatial SDK's panel input (see `VideoPanelEntity`).
 */
class ControlRoomLayoutSystem : SystemBase() {

    /** The control room currently on screen, or null when no control-room video is playing. */
    var room: VideoPanelEntity? = null

    override fun execute() {
        val room = room ?: return
        val tiles = room.tiles
        if (tiles.isEmpty() || !room.tilesVisible) return

        val size = room.tileSize
        val gapX = VideoPanelEntity.SCREEN_WIDTH_M * GAP_X_RATIO
        val gapY = room.heightM * GAP_Y_RATIO
        val columnX = VideoPanelEntity.SCREEN_WIDTH_M / 2f + gapX + size.x / 2f

        tiles.forEachIndexed { index, tile ->
            val left = index % 2 == 0
            val row = index / 2
            val inColumn = if (left) (tiles.size + 1) / 2 else tiles.size / 2
            val columnHeight = inColumn * size.y + (inColumn - 1) * gapY
            val y = columnHeight / 2f - size.y / 2f - row * (size.y + gapY)
            val x = if (left) -columnX else columnX
            tile.entity.setComponent(Transform(Pose(Vector3(x, y, 0f))))
            // Every tile is on screen in this layout. Unparking also happens here rather than at
            // registration: a tile only starts drawing once it has been laid out and shown.
            room.setMiniscreenVisible(tile, true)
        }
    }

    companion object {
        // Proportions of the design's 824×448 main screen: 194px tiles, 18px from the main screen,
        // 16px apart.
        private const val MINI_HEIGHT_RATIO = 194f / 448f
        private const val GAP_X_RATIO = 18f / 824f
        private const val GAP_Y_RATIO = 16f / 448f
        /** The renderer's crops are 16:9. */
        private const val MINI_ASPECT = 16f / 9f

        /**
         * Size of each of [count] tiles beside a main screen of [mainHeight] meters: the design's
         * proportion, shrunk when a column holds more tiles than fit the main screen's height.
         */
        fun tileSize(mainHeight: Float, count: Int): Vector2 {
            val rows = ceil(count / 2f).toInt().coerceAtLeast(1)
            val gapY = mainHeight * GAP_Y_RATIO
            val fitted = (mainHeight - (rows - 1) * gapY) / rows
            val height = min(mainHeight * MINI_HEIGHT_RATIO, fitted)
            return Vector2(height * MINI_ASPECT, height)
        }
    }
}

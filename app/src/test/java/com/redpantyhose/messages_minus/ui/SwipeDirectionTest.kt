package com.redpantyhose.messages_minus.ui

import org.junit.Assert.assertTrue
import androidx.compose.ui.unit.dp
import org.junit.Test

class SwipeDirectionTest {

    @Test
    fun previewRoundingReadsAsARectangleNotAPill() {
        val half = SettingsLayout.PREVIEW_HEIGHT / 2
        assertTrue(
            SettingsLayout.PREVIEW_RADIUS < half
        )
    }

    @Test
    fun iconFitsInsideThePreviewBlock() {
        // The block hugs the row edge, so the inset plus the icon on both sides
        // has to fit inside it or the glyph is clipped.
        val needed = SettingsLayout.SWIPE_ICON_INSET * 2 + SettingsLayout.SWIPE_ICON_SIZE
        assertTrue(
            "icon needs $needed but the block is only ${SettingsLayout.PREVIEW_BLOCK_WIDTH}",
            needed <= SettingsLayout.PREVIEW_BLOCK_WIDTH
        )
    }

    @Test
    fun previewLeavesRoomForTheMockRowOnANarrowScreen() {
        // Narrowest supported width is 360dp. The colour block, the avatar and
        // the insets must all fit, or the mock row collapses on small screens.
        val narrowest = 360.dp - SettingsLayout.SCREEN_PADDING * 2 - SettingsLayout.PREVIEW_INSET * 2
        val used = SettingsLayout.PREVIEW_BLOCK_WIDTH + SettingsLayout.PREVIEW_AVATAR +
            SettingsLayout.PREVIEW_GAP * 2
        assertTrue(
            "preview needs $used but only $narrowest is available",
            used < narrowest
        )
    }
}

package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MessagePreviewTest {
    @Test
    fun aLockedMessageGivesNothingAway() {
        assertEquals(MessagePreview.LOCKED, MessagePreview.of("secret", "text", locked = true))
        assertEquals(MessagePreview.LOCKED, MessagePreview.of("", "image", locked = true))
    }

    @Test
    fun anAttachmentWithoutTextIsNamed() {
        assertEquals("Video", MessagePreview.of("", "video", locked = false))
        assertEquals("Voice message", MessagePreview.of(" ", "audio", locked = false))
        assertEquals("look", MessagePreview.of("look", "image", locked = false))
    }

    @Test
    fun theDatabaseNamesEveryKindTheSameWay() {
        for (kind in listOf("image", "video", "audio", MmsSupport.KIND_CONTACT)) {
            assertTrue(MessagePreview.SQL.contains("WHEN media_type='$kind' THEN '${MessagePreview.of("", kind, false)}'"))
        }
        assertTrue(MessagePreview.SQL.startsWith("CASE WHEN locked=1 THEN '${MessagePreview.LOCKED}'"))
    }
}

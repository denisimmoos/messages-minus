package com.redpantyhose.messages_minus.ui

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ComposerAndBubbleRulesTest {

    private val chat by lazy {
        File("src/main/java/com/redpantyhose/messages_minus/ui/ChatScreen.kt").readText()
    }

    @Test
    fun aSecondTapIsIgnoredUntilTheFirstIsDone() {
        val send = SingleFlight()
        assertTrue(send.begin())
        assertFalse(send.begin())
        send.end()
        assertTrue(send.begin())
    }

    @Test
    fun sendingAttachmentsAndSchedulingAreGuarded() {
        val send = chat.substringAfter("fun sendPendingMedia()").substringBefore("fun toggleSelection(")
        assertTrue(send.indexOf("if (!mediaSend.begin()) return") in 0 until send.indexOf("vm.sendMediaAlbum("))
        assertTrue(send.contains("mediaSend.end()"))
        val schedule = chat.substringAfter("SchedulePicker(\n").substringBefore("onDismiss")
        assertTrue(
            schedule.indexOf("if (!scheduling.begin()) return") in 0 until schedule.indexOf("vm.scheduleMessage(")
        )
        assertTrue(schedule.contains("scheduling.end()"))
    }

    @Test
    fun anAttachmentTileMatchesItsKind() {
        assertEquals(AttachmentTile.AUDIO, AttachmentTile.of("audio/mpeg"))
        assertEquals(AttachmentTile.AUDIO, AttachmentTile.of("Audio/AMR; codecs=x"))
        assertEquals(AttachmentTile.VIDEO, AttachmentTile.of("video/mp4"))
        assertEquals(AttachmentTile.VIDEO, AttachmentTile.of("video/x-unknown"))
        assertEquals(AttachmentTile.PICTURE, AttachmentTile.of("image/png"))
        assertEquals(AttachmentTile.PICTURE, AttachmentTile.of(null))
    }

    @Test
    fun attachmentTextIsShownUnlessTheMessageIsLocked() {
        assertTrue(showsCaption("See you there", lockedAndHidden = false))
        assertFalse(showsCaption("See you there", lockedAndHidden = true))
        assertFalse(showsCaption(" ", lockedAndHidden = false))
    }

    @Test
    fun videoAudioAndContactBubblesCarryTheirText() {
        for (bubble in listOf("VideoBubble", "AudioBubble", "ContactBubble")) {
            assertTrue(bubble, Regex("captioned \\{\\s+$bubble\\(").containsMatchIn(chat))
        }
    }
}

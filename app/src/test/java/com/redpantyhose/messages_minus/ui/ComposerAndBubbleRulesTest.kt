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
        assertTrue(
            "a text counting down leaves as the caption, not twice",
            send.indexOf("DelayedSends.cancel(conversationId)") in 0 until send.indexOf("vm.sendMediaAlbum(")
        )
        val schedule = chat.substringAfter("SchedulePicker(\n").substringBefore("onDismiss")
        assertTrue(
            schedule.indexOf("if (!scheduling.begin()) return") in 0 until schedule.indexOf("vm.scheduleMessage(")
        )
        assertTrue(schedule.contains("scheduling.end()"))
    }

    @Test
    fun aSecondRetryAndABlockedNumberSendNothing() {
        val activity = File("src/main/java/com/redpantyhose/messages_minus/MainActivity.kt").readText()
        val retry = activity.substringAfter("fun retryMessage(").substringBefore("fun deliveryReportsEnabled")
        val handOff = retry.indexOf("MessageResend.handOff(")
        assertTrue(retry.indexOf("if (!retrying.begin()) return@launch") in 0 until handOff)
        assertTrue(retry.indexOf("it.status == \"failed\"") in 0 until handOff)
        val send = activity.substringAfter("fun send(").substringBefore("fun sendMediaMessage(")
        assertTrue(send.indexOf("isNumberBlocked(address)") in 0 until send.indexOf("ConversationSender.sendText("))
        val album = activity.substringAfter("fun sendMediaAlbum(").substringBefore("fun saveMessageImage(")
        assertTrue(
            "a full disk must not leave Send dead",
            album.contains("catch (e: android.database.SQLException)")
        )
        assertTrue(
            "a send that ends in any other way frees it too",
            album.contains(".invokeOnCompletion { ui.post { if (!answered) answer(0) } }")
        )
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

package com.redpantyhose.messages_minus.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PendingAttachmentsTest {

    private fun attachments() = PendingAttachments<String>({ it }, { it })

    @Test
    fun eachChatKeepsItsOwn() {
        val all = attachments()
        all.of(1).add("content://a")
        assertTrue(all.of(2).isEmpty())
        assertEquals(listOf("content://a"), all.of(1).toList())
    }

    @Test
    fun aKilledAppFindsThemAgain() {
        val before = attachments()
        before.of(1).addAll(listOf("content://a", "content://b c"))
        before.awaitCapture(7, "content://photo")
        val after = attachments().apply { restore(before.save()) }
        assertEquals(listOf("content://a", "content://b c"), after.of(1).toList())
        assertEquals("content://photo", after.takeCapture(7))
        assertNull("a photo is attached once", after.takeCapture(7))
    }

    /** Sent between the save and the rebuild: the old state must not bring it back. */
    @Test
    fun anOlderStateDoesNotReplaceWhatIsHeld() {
        val all = attachments()
        all.of(1).add("content://sent")
        val saved = all.save()
        all.of(1).clear()
        all.restore(saved)
        assertTrue(all.of(1).isEmpty())
    }

    /** After "Replace all" a chat's number can belong to someone else. */
    @Test
    fun clearingEmptiesTheListsAScreenHolds() {
        val all = attachments()
        val shown = all.of(1).apply { add("content://a") }
        all.awaitCapture(2, "content://photo")
        assertTrue(all.waitsIn(1))
        assertEquals(listOf("content://a", "content://photo"), all.clear())
        assertTrue(shown.isEmpty())
        assertFalse(all.waitsIn(1))
        assertNull(all.takeCapture(2))
    }

    @Test
    fun aReplacedHistoryAndAClosedAppAreHandled() {
        val activity = java.io.File("src/main/java/com/redpantyhose/messages_minus/MainActivity.kt").readText()
        val import = activity.substringAfter("fun importDatabase(").substringBefore("fun currentTotals(")
        assertTrue(import.contains("attachments.clear().forEach(::discardCopy)"))
        val model = activity.substringBefore("fun discardCopy(")
        assertTrue("held by the app, not the activity", model.contains("(app as MessagesApplication).attachments"))
        val created = activity.substringAfter("override fun onCreate(savedInstanceState")
        assertTrue(
            "an empty chat goes once its pictures are lost",
            created.indexOf("bootVm.trashChatsThatLostTheirPictures()") in 0 until created.indexOf("applyRoute(intent)")
        )
    }

    @Test
    fun unreadableStateIsIgnored() {
        val all = attachments().apply { restore(listOf("", "waiting x content://a", "waiting 1")) }
        assertTrue(all.save().isEmpty())
    }

    @Test
    fun aRebuiltScreenSharesTheGuardOfARunningSend() {
        val all = attachments()
        assertTrue(all.sendOf(1).begin())
        assertSame(all.sendOf(1), all.sendOf(1))
        assertFalse(all.sendOf(1).begin())
        assertTrue(all.sendOf(2).begin())
    }
}

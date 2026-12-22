package com.redpantyhose.messages_minus.sms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Every text goes out through one sender, so a scheduled or forwarded message
 * reaches the whole group and an edited one leaves with its new text.
 */
class ConversationSenderTest {

    private fun src(rel: String): String =
        generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app/src/main/java/com/redpantyhose/messages_minus/$rel") }
            .first { it.isFile }
            .readText()

    private val scheduled = src("sms/ScheduledMessageSender.kt")

    @Test
    fun everyPathSendsThroughTheSharedSender() {
        val activity = src("MainActivity.kt")
        assertEquals("composer and forward", 2, activity.split("ConversationSender.sendText(").size - 1)
        assertTrue("reply", src("sms/QuickReplyReceiver.kt").contains("ConversationSender.sendText("))
        assertTrue("schedule", scheduled.contains("ConversationSender.sendText("))
        for (rel in listOf("MainActivity.kt", "sms/QuickReplyReceiver.kt", "sms/ScheduledMessageSender.kt")) {
            assertFalse("$rel stores a text on its own", src(rel).contains("repo.sendText"))
        }
    }

    @Test
    fun aGroupIsReachedAsAWholeEvenWithoutGroupMms() {
        val sender = src("sms/ConversationSender.kt")
        assertTrue(sender.contains("recipients.size > 1 && SmsSender.groupMmsEnabled(context, subId)"))
        assertTrue(sender.contains("recipients.map { SmsSender.send("))
        assertFalse(
            "a forwarded picture must not go to the first member only",
            src("MainActivity.kt").contains("listOf(target.address)")
        )
    }

    @Test
    fun aScheduledGroupMessageIsSentToItsGroup() {
        assertTrue(scheduled.contains("row.conversationId.takeIf { repo.isGroup(it) }"))
    }

    /** getOrCreateConversation is private-only; the Blocking form may settle for a group. */
    @Test
    fun aPrivateTextNeverFallsBackToAGroup() {
        for (rel in listOf("MainActivity.kt", "sms/QuickReplyReceiver.kt", "sms/ScheduledMessageSender.kt")) {
            assertFalse(rel, src(rel).contains("getOrCreateConversationBlocking("))
        }
        val repo = src("data/Repository.kt")
        assertTrue(repo.contains("getOrCreateConversationBlocking(address, displayName, privateOnly = true)"))
        assertTrue(src("MainActivity.kt").contains("repo.conversationIdForAddress(addr).takeUnless { openPrivately }"))
    }

    /** Its members are deleted with it, so the text would go to the first one privately. */
    @Test
    fun deletingAGroupForGoodDropsItsSchedules() {
        val repo = src("data/Repository.kt")
        val userDeletes = Regex("""dropGroupSchedules\([^\n]*\)\n\s*db\.writableDatabase\.execSQL\(\s*"DELETE FROM conversations""")
        assertEquals("one chat, empty trash, trash and spam retention", 4, userDeletes.findAll(repo).count())
    }

    /** The alarm once carried its own copy of the text, which an edit did not change. */
    @Test
    fun theAlarmCarriesNoCopyOfTheMessage() {
        assertFalse(scheduled.contains("EXTRA_BODY"))
        assertTrue(scheduled.contains("val row = repo.scheduledMessageById(id)"))
    }

    /** One builder, so cancelling names the very alarm that scheduling set. */
    @Test
    fun scheduleAndCancelNameTheSameAlarm() {
        assertTrue(scheduled.contains("alarmManager.cancel(alarmIntent(context, id))"))
        assertTrue(scheduled.contains("val pendingIntent = alarmIntent(context, id)"))
    }

    /**
     * Android treats two tap targets as one when only their extras differ. A
     * chat and a scheduled message with the same number must not share one.
     */
    @Test
    fun tapTargetsOfDifferentNotificationsAreDistinct() {
        val helper = src("sms/SmsSupport.kt")
        for (id in listOf("message-", "failed-")) {
            assertTrue(id, helper.contains("tapIntent.identifier = \"$id"))
        }
        assertTrue(src("sms/ScheduledNotifications.kt").contains("identifier = \"scheduled-"))
        assertTrue(scheduled.contains("showIntent.identifier = \"scheduled-alarm-"))
        assertTrue(
            "a group's notification opens the group",
            helper.contains("tapIntent.putExtra(WidgetIntents.EXTRA_OPEN_CONVERSATION_ID, convoId)")
        )
        assertTrue(
            "a reply leaves on the line of the newest message",
            helper.contains("PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT")
        )
    }
}

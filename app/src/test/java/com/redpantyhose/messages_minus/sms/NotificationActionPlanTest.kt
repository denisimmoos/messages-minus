package com.redpantyhose.messages_minus.sms

import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import com.redpantyhose.messages_minus.sms.NotificationActionPlan.Action.COPY
import com.redpantyhose.messages_minus.sms.NotificationActionPlan.Action.COPY_CODE
import com.redpantyhose.messages_minus.sms.NotificationActionPlan.Action.MARK_READ
import com.redpantyhose.messages_minus.sms.NotificationActionPlan.Action.REPLY
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * #11: Android draws at most three notification buttons, so buttons past the
 * third never appeared. The order is fixed and always fits: OTP, Copy, Reply,
 * then Mark as read. #36: Reply and Mark read have no switch any more.
 */
class NotificationActionPlanTest {

    private fun plan(
        hasCode: Boolean = false,
        canCopy: Boolean = true,
        canReply: Boolean = true
    ) = NotificationActionPlan.actions(hasCode, canCopy, canReply)

    @Test
    fun aCodeTextShowsOtpCopyReply() {
        assertEquals(listOf(COPY_CODE, COPY, REPLY), plan(hasCode = true))
    }

    @Test
    fun aPlainTextShowsCopyReplyMarkRead() {
        assertEquals(listOf(COPY, REPLY, MARK_READ), plan())
    }

    @Test
    fun neverMoreThanAndroidDraws() {
        for (code in listOf(true, false)) for (copy in listOf(true, false))
            for (reply in listOf(true, false)) {
                val actions = plan(hasCode = code, canCopy = copy, canReply = reply)
                assertTrue(actions.size <= NotificationActionPlan.MAX_ACTIONS)
            }
    }

    @Test
    fun aChatThatCannotBeAnsweredFreesReplysPlace() {
        assertEquals(listOf(COPY_CODE, COPY, MARK_READ), plan(hasCode = true, canReply = false))
        assertEquals(listOf(COPY, MARK_READ), plan(canReply = false))
    }

    @Test
    fun markReadAlwaysShowsWhenThereIsRoom() {
        // #36: no switch can take Mark read away.
        assertEquals(listOf(MARK_READ), plan(canCopy = false, canReply = false))
    }

    @Test
    fun withoutCopyMarkReadStillFits() {
        // Privacy mode hides the message text, so there is nothing to copy.
        assertEquals(listOf(REPLY, MARK_READ), plan(canCopy = false))
    }

    @Test
    fun theDeleteButtonIsGone() {
        val main = File(LocaleCatalog.repoRoot(), "app/src/main")
        assertFalse(File(main, "java/com/redpantyhose/messages_minus/sms/DeleteMessageReceiver.kt").exists())
        assertFalse(File(main, "AndroidManifest.xml").readText().contains("DeleteMessageReceiver"))
        val sms = File(main, "java/com/redpantyhose/messages_minus/sms/SmsSupport.kt").readText()
        assertTrue("the poster must follow the plan", sms.contains("NotificationActionPlan.actions("))
        assertFalse(sms.contains("notifActionDelete"))
    }
}

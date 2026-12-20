package com.redpantyhose.messages_minus.sms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Issues #19 to #23 and #10: no received text is lost, unseen or misdated. */
class ReceiveReliabilityTest {

    private fun src(path: String) = File("src/main/java/com/redpantyhose/messages_minus/$path").readText()
    private val receiver get() = src("sms/SmsReceiver.kt")

    @Test
    fun failureStillNotifies_21() {
        val loop = receiver.substringAfter("for ((_, group) in msgs.groupBy").substringBefore("private fun deliverOne")
        assertTrue(loop.contains("deliverOne("))
        assertTrue(loop.contains("catch (t: Throwable)"))
        assertTrue(loop.contains("NotificationHelper.show(context, address, body, subId = subId)"))
    }

    @Test
    fun insertIsRetriedAndLogged_20() {
        var calls = 0
        assertEquals(42L, ProviderInsert.insertWithRetry { calls++; if (calls == 1) throw IllegalStateException("busy") else 42L })
        assertEquals(2, calls)
        calls = 0
        assertEquals(0L, ProviderInsert.insertWithRetry { calls++; null })
        assertEquals(ProviderInsert.ATTEMPTS, calls)
        assertTrue(!receiver.contains("catch (_: Exception) {\n                }"))
    }

    @Test
    fun spamIsStoredBeforeItIsFiled_19() {
        val deliver = receiver.substringAfter("private fun deliverOne")
        val drop = deliver.indexOf("SpamArrival.Route.DROP")
        val insert = deliver.indexOf("Telephony.Sms.Inbox.CONTENT_URI")
        val keep = deliver.indexOf("SpamArrival.Route.KEEP_BLOCKED")
        assertTrue(drop in 0 until insert)
        assertTrue(insert < keep)
        assertTrue(deliver.contains("repo.receiveSpamMessage(address, body, sysId = sysId, subId = subId)"))
    }

    @Test
    fun receiverUsesTheTimeFieldsHelper_22() {
        assertTrue(receiver.contains("ProviderInsert.inboxValues(address, body, sentAt, subId, seen = threadOpen)"))
        val values = src("sms/ProviderInsert.kt")
        assertTrue(values.contains("put(Telephony.Sms.DATE, receivedAt)"))
        assertTrue(values.contains("put(Telephony.Sms.DATE_SENT, sentAt)"))
        assertTrue(values.contains("put(Telephony.Sms.SEEN, if (seen) 1 else 0)"))
    }

    @Test
    fun wakeLockCoversSlowPhones_23() {
        assertEquals(30_000L, ReceiverWakeLock.TIMEOUT_MS)
    }

    @Test
    fun notificationsOffIsWarnedOnResume_10() {
        val main = src("MainActivity.kt")
        val resume = main.substringAfter("override fun onResume()").substringBefore("override fun ")
        assertTrue(resume.contains("areNotificationsEnabled()"))
        assertTrue(resume.contains("showNotificationsOffDialog = true"))
        assertTrue(main.contains("Settings.ACTION_APP_NOTIFICATION_SETTINGS"))
        assertTrue(main.contains("R.string.notifications_off_message"))
    }
}

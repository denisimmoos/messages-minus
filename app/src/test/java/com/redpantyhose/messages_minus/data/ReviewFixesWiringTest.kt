package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Fixes of the 2026-12-22 review that live in Android calls or SQL, pinned at their source. */
class ReviewFixesWiringTest {
    private val root = generateSequence(java.io.File("").absoluteFile) { it.parentFile }
        .first { java.io.File(it, "app/src/main").isDirectory }

    private fun main(path: String) =
        java.io.File(root, "app/src/main/java/com/redpantyhose/messages_minus/$path").readText()

    private fun body(source: String, head: String): String {
        assertTrue("$head not found", head in source)
        return source.substringAfter(head).substringBefore("\n    }\n")
    }

    private val repository = main("data/Repository.kt")

    @Test
    fun aStatusNeverCrossesFromMmsToSms() {
        assertTrue(body(repository, "fun markMessageStatusSuspend(").contains("(transport, sys_id)="))
        assertTrue(main("MainActivity.kt").contains("seen.add(msg.transport to msg.sysId)"))
    }

    @Test
    fun aSentCopyIsLinkedToTheMessageItBelongsTo() {
        val write = body(repository, "fun writeSentToSystem(")
        assertTrue(write.contains("WHERE id=? AND sys_id=0"))
        assertTrue(write.contains("message_provider_ids(message_id, transport, sys_id)"))
    }

    @Test
    fun anUnreadableProviderNeverCountsAsEmpty() {
        assertTrue(body(repository, "fun pruneMessagesMissingFromProvider(").contains("provider gave no cursor"))
    }

    @Test
    fun deletingAChatCancelsWhatIsScheduledInIt() {
        assertTrue(body(repository, "fun trashConversationSuspend(").contains("cancelSchedules("))
        assertTrue(body(repository, "fun deleteConversationSuspend(").contains("cancelSchedules("))
    }

    @Test
    fun aRemovedMemberIsNoLongerTheChatsAddress() {
        val remove = repository.substringAfter("suspend fun removeParticipant(").substringBefore("fun sendText(")
        assertTrue(remove.contains("UPDATE conversations SET address="))
        assertTrue(remove.contains("ensureGroupTitle(conversationId)"))
    }

    @Test
    fun aSilencedChannelIsNeverRecreated() {
        val channels = main("sms/SmsSupport.kt").substringAfter("fun ensureChannels(").substringBefore("fun ensureDownloadChannels")
        assertFalse(channels.contains("importance <"))
    }

    @Test
    fun aFailedSendOpensTheChatItBelongsTo() {
        assertTrue(
            main("sms/SmsSupport.kt").substringAfter("fun showSendFailed(")
                .contains("EXTRA_OPEN_CONVERSATION_ID, conversationId")
        )
    }

    @Test
    fun eachChatHasItsOwnComposer() {
        assertTrue(main("MainActivity.kt").contains("key(chatId)"))
    }
}

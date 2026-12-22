package com.redpantyhose.messages_minus.data

import com.redpantyhose.messages_minus.data.MmsBlockRouting.Decision
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the second review of the whole app found in the database code. */
class SpamGroupsAndSyncTest {

    private val repo: String = generateSequence(File("").absoluteFile) { it.parentFile }
        .map { File(it, "app/src/main/java/com/redpantyhose/messages_minus/data/Repository.kt") }
        .first { it.isFile }.readText()

    private fun body(start: String): String {
        assertTrue("$start not found", repo.contains(start))
        return repo.substringAfter(start).substringBefore("\n    }\n")
    }

    @Test
    fun aSpammersMessageInAGroupIsDeliveredToTheGroup() {
        assertEquals(Decision.DELIVER, MmsBlockRouting.decide(isMe = false, addressBlocked = true, group = true))
        assertEquals(Decision.BLOCKED_NUMBER, MmsBlockRouting.decide(isMe = false, addressBlocked = true, group = false))
        assertTrue(repo.contains("group = recipientCountBlocking(cid) > 1"))
    }

    @Test
    fun aSpammersOwnMessageGoesToTheirOwnChat() {
        val lookup = body("fun getOrCreateConversationBlocking(")
        assertTrue(lookup.contains("val privateChat = privateOnly || kind == InboundKind.BLOCKED_NUMBER"))
        assertTrue(body("fun conversationForProviderThreadBlocking(").contains("if (kind == InboundKind.BLOCKED_NUMBER)"))
    }

    @Test
    fun emptyingSpamLeavesGroupsAlone() {
        assertTrue(body("fun emptySpamSuspend(").contains("WHERE blocked=1 AND \$PRIVATE_CHAT"))
        assertTrue(body("fun syncFromSystem(").contains("releaseGroupsFromSpam()"))
    }

    @Test
    fun onlyAGroupsOwnTextsJoinAnEqualOneNearby() {
        assertTrue(
            Regex("""if \(isMe && recipientCountBlocking\(cid\) > 1\) \{\s*storedTextNear\([^\n]*< 120000"\)""")
                .containsMatchIn(repo)
        )
        assertEquals(1, Regex("< 120000").findAll(repo).count())
    }

    @Test
    fun otherMembersMeanAnotherAndroidThread() {
        assertTrue(body("suspend fun addParticipants(").contains("forgetProviderThread(conversationId)"))
        assertTrue(body("suspend fun removeParticipant(").contains("forgetProviderThread(conversationId)"))
    }

    @Test
    fun aTextThatArrivesDuringTheSyncIsNotTakenForADeletedOne() {
        val stored = listOf(1L to 10L, 2L to 11L, 3L to -10L)
        assertEquals(listOf(2L, 3L), ProviderPresence.missing(stored, live = setOf(10L, 12L)))
        val prune = body("fun pruneMessagesMissingFromProvider(")
        assertTrue(prune.indexOf("FROM messages WHERE sys_id>0") in 0 until prune.indexOf("resolver.query("))
        assertTrue("a row that got another id meanwhile stays", prune.contains("AND sys_id=${'$'}{abs(key)}"))
        assertTrue("no copy, no prune", prune.contains("if (!backUpBeforePrune(doomed.size)) return false"))
    }

    @Test
    fun aChatWithADraftOrAScheduledMessageIsNotEmpty() {
        val sweep = body("private fun removeEmptiedConversations(")
        assertTrue(sweep.contains("TRIM(COALESCE(draft,''))=''"))
        assertTrue(sweep.contains("(SELECT conversation_id FROM scheduled_messages)"))
    }

    @Test
    fun aGroupsTextIsMirroredUnderWhoeverWroteIt() {
        assertTrue(
            body("fun pushLocalMessagesToProvider(")
                .contains("CASE WHEN m.address<>'' THEN m.address ELSE c.address END")
        )
    }

    @Test
    fun aRepostedNotificationKnowsItsSim() {
        assertTrue(body("fun unreadForRepostBlocking(").contains("SELECT m.sub_id FROM messages m"))
    }
}

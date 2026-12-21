package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * A chat emptied by its cleanup rule (or by deleting its last message) must
 * keep the rule for the sender's next message: it is hidden, not trashed, and
 * a new chat with a sender whose old chat is in Trash inherits the rule.
 */
class SenderCleanupKeepsRuleTest {

    private val repo: String by lazy {
        generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app/src/main/java/com/redpantyhose/messages_minus/data/Repository.kt") }
            .first { it.exists() }.readText()
    }

    @Test
    fun theHiddenRuleIsPrecise() {
        val sql = SenderCleanupPolicy.HIDDEN_WHILE_EMPTY_SQL
        assertTrue(sql.contains("c.timestamp=0"))
        assertTrue("a draft keeps the chat visible", sql.contains("COALESCE(c.draft,'')=''"))
        assertTrue(sql.contains("c.id IN (SELECT conversation_id FROM sender_cleanup)"))
        assertTrue(
            "a chat whose every message was archived or deleted one by one is no empty Inbox row",
            sql.contains("OR c.id IN (SELECT conversation_id FROM messages WHERE deleted_at>0)")
        )
        assertTrue("a queued message keeps it visible", sql.contains("NOT IN (SELECT conversation_id FROM scheduled_messages)"))
    }

    @Test
    fun theListHidesAnEmptiedRuleChat() {
        assertTrue(repo.contains("WHERE c.deleted_at=0 AND NOT \${SenderCleanupPolicy.HIDDEN_WHILE_EMPTY_SQL}"))
    }

    @Test
    fun anEmptiedRuleChatIsNeitherTrashedNorDeleted() {
        val trash = repo.substringAfter("private fun trashIfEmptyBlocking(").substringBefore("fun restoreFromTrashSuspend")
        assertTrue(trash.contains("if (hasSenderCleanupRuleBlocking(conversationId)) return"))
        val purge = repo.substringAfter("private fun removeEmptiedConversations()").substringBefore("\n    }")
        assertTrue(purge.contains("(SELECT conversation_id FROM sender_cleanup)"))
    }

    @Test
    fun aNewChatInheritsTheRuleOfTheSendersTrashedChat() {
        val create = repo.substringAfter("fun getOrCreateConversationBlocking(").substringBefore("fun createGroup(")
        assertTrue(create.contains("inheritSenderCleanupRule(convoId, target)"))
        assertTrue(repo.contains("INSERT OR IGNORE INTO sender_cleanup(conversation_id,mode,minutes,keep_count,destination)\n               SELECT ?,s.mode"))
    }
}

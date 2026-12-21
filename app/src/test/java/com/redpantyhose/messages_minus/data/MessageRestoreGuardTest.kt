package com.redpantyhose.messages_minus.data

import com.redpantyhose.messages_minus.data.MessageRestoreGuard.Block
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** #25: a single message only goes back into a chat that is in the Inbox. */
class MessageRestoreGuardTest {

    private fun msg(id: Long, archived: Boolean = false, trashed: Boolean = false) = TrashedMessage(
        id = id, conversationId = id, address = "+1555000$id", name = "", body = "b",
        timestamp = id, deletedAt = 1L, chatArchived = archived, chatTrashed = trashed
    )

    private val repository: String by lazy {
        generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app/src/main/java/com/redpantyhose/messages_minus/data/Repository.kt") }
            .first { it.isFile }
            .readText()
    }

    private fun body(signature: String): String =
        Regex("""fun $signature[\s\S]*?\n    \}""").find(repository)?.value
            ?: error("$signature not found")

    @Test
    fun anActiveChatTakesItsMessageBack() {
        assertEquals(Block.NONE, MessageRestoreGuard.blockFor(msg(1)))
    }

    @Test
    fun anArchivedChatBlocksTheRestore() {
        assertEquals(Block.CHAT_ARCHIVED, MessageRestoreGuard.blockFor(msg(1, archived = true)))
    }

    @Test
    fun aChatInTrashBlocksTheRestoreEvenWhenAlsoArchived() {
        assertEquals(Block.CHAT_IN_TRASH, MessageRestoreGuard.blockFor(msg(1, archived = true, trashed = true)))
    }

    @Test
    fun aBulkRestoreIsBlockedByAnyInactiveChatAndTrashWins() {
        assertEquals(Block.NONE, MessageRestoreGuard.blockForAll(listOf(msg(1), msg(2))))
        assertEquals(Block.CHAT_ARCHIVED, MessageRestoreGuard.blockForAll(listOf(msg(1), msg(2, archived = true))))
        assertEquals(
            Block.CHAT_IN_TRASH,
            MessageRestoreGuard.blockForAll(listOf(msg(1, archived = true), msg(2, trashed = true)))
        )
        assertEquals(Block.NONE, MessageRestoreGuard.blockForAll(emptyList()))
    }

    @Test
    fun folderRowsCarryTheChatState() {
        val m = FolderRows.trashedMessage(
            id = 1, conversationId = 2, address = "+1", name = "", body = "b",
            timestamp = 3, deletedAt = 4, chatArchived = true, chatDeletedAt = 5
        )
        assertTrue(m.chatArchived)
        assertTrue(m.chatTrashed)
        assertFalse(FolderRows.trashedMessage(1, 2, "+1", "", "b", 3, 4).chatTrashed)
    }

    @Test
    fun theRepositoryRestoresOnlyIntoAnActiveChat() {
        val restore = body("setMessageDeleted")
        assertTrue(
            "restoring must be guarded in SQL as well, or a message drops into an archived chat",
            restore.contains("MessageRestoreGuard.CHAT_ACTIVE_SQL")
        )
        assertEquals(
            "conversation_id IN (SELECT id FROM conversations WHERE deleted_at=0 AND archived=0)",
            MessageRestoreGuard.CHAT_ACTIVE_SQL
        )
    }

    @Test
    fun restoringOrUnarchivingAChatLeavesItsHiddenMessagesAlone() {
        listOf("restoreFromTrashSuspend", "setArchivedSuspend").forEach { name ->
            assertFalse(
                "$name must not touch messages: singly archived or deleted ones stay put",
                body(name).contains("UPDATE messages")
            )
        }
    }

    @Test
    fun deletingAChatForGoodTakesEveryOneOfItsMessages() {
        val delete = body("deleteConversationSuspend")
        assertTrue(delete.contains("\"DELETE FROM messages WHERE conversation_id=?\""))
        val empty = body("emptyTrashSuspend")
        assertTrue(empty.contains("DELETE FROM messages WHERE conversation_id IN (SELECT id FROM conversations WHERE deleted_at>0)"))
        val purge = body("purgeRetainedSuspend")
        assertTrue(
            "the Trash timer must delete the whole chat's messages, archived ones too",
            purge.contains("\"DELETE FROM messages WHERE conversation_id IN \" +")
        )
    }

    @Test
    fun aSingleMessagesTimerOnlyTakesTrashedSingleMessages() {
        assertTrue(RetentionPolicy.TRASHED_MESSAGE_SQL.contains("cleanup_archived=0"))
        assertFalse(RetentionPolicy.TRASHED_MESSAGE_SQL.contains("conversation_id"))
    }

    @Test
    fun archivedMessagesKeepTheirChatOutOfTrash() {
        assertTrue(body("trashIfEmptyBlocking").contains("(deleted_at=0 OR cleanup_archived=1)"))
    }

    @Test
    fun foldersSortByWhenTheMessageWasSentNotWhenItWasMoved() {
        assertTrue(FolderRows.TRASHED_SELECT.endsWith("ORDER BY m.timestamp DESC"))
        assertTrue(FolderRows.ARCHIVED_SELECT.endsWith("ORDER BY m.timestamp DESC"))
    }

    @Test
    fun archivingMessagesUsesTheArchiveFlag() {
        assertTrue(body("archiveMessagesSuspend").contains("archived = true"))
    }
}

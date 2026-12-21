package com.redpantyhose.messages_minus.ui

import com.redpantyhose.messages_minus.data.Conversation
import com.redpantyhose.messages_minus.data.Message
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** #7, #9, #14: Trash, Archive and Spam are built from the same pieces. */
class FolderViewsTest {

    private fun source(name: String): String =
        generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app/src/main/java/com/redpantyhose/messages_minus/ui/$name.kt") }
            .first { it.isFile }
            .readText()

    @Test
    fun aWholeChatIsShownOldestFirstUnderItsOwnSender() {
        val convo = Conversation(id = 7, address = "+41790000000", name = "Anna", snippet = "", timestamp = 0, unreadCount = 0, isMe = false)
        fun m(id: Long, ts: Long, me: Boolean = false) =
            Message(id = id, conversationId = 7, body = "b$id", timestamp = ts, isMe = me, status = "")
        val rows = folderMessages(convo, listOf(m(2, 200, me = true), m(1, 100), m(3, 100)))
        assertEquals(listOf(1L, 3L, 2L), rows.map { it.id })
        assertTrue(rows.all { it.conversationId == 7L && it.name == "Anna" && it.address == "+41790000000" })
        assertTrue(rows.last().isMe)
    }

    @Test
    fun trashAndSpamUseTheSharedFolderPieces() {
        listOf("TrashScreen", "SpamBlockedScreen").forEach { screen ->
            val src = source(screen)
            assertTrue("$screen lists chats as inbox rows", src.contains("FolderChatList("))
            assertTrue("$screen opens a chat read-only", src.contains("FolderThreadView("))
            assertTrue("$screen selects with long-press", src.contains("FolderSelectionBar("))
        }
        val trash = source("TrashScreen")
        assertTrue(trash.contains("FolderTabs("))
        assertTrue(trash.contains("CleanedUpMessagesList("))
        assertFalse("rows carry no buttons any more", trash.contains("fun TrashRow("))
        assertFalse(trash.contains("fun TrashMessageRow("))
    }

    @Test
    fun spamOpensTheReadOnlyViewNotTheRealChat() {
        assertFalse(source("SpamBlockedScreen").contains("onOpenConversation"))
    }

    @Test
    fun deletingATrashedChatForGoodNamesWhatGoesWithIt() {
        val trash = source("TrashScreen")
        assertTrue(trash.contains("vm.hiddenMessageCounts("))
        assertTrue(trash.contains("cascadeDeleteText(deleteCounts)"))
    }

    @Test
    fun restoringASingleMessageChecksItsChatFirst() {
        val folder = source("ArchivedMessages")
        assertTrue(folder.contains("MessageRestoreGuard.blockForAll("))
        assertTrue(folder.contains("RestoreBlockedDialog("))
    }

    @Test
    fun theChatSelectionBarCanArchive() {
        val chat = source("ChatScreen")
        assertTrue(chat.contains("onArchive = { archiveSelection() }"))
        assertTrue(chat.contains("vm.archiveMessages(ids)"))
    }
}

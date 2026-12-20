package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Archive → Cleaned shows one thread per sender instead of a flat list. */
class CleanedThreadsTest {

    private fun msg(id: Long, convo: Long, ts: Long, body: String = "m$id", isMe: Boolean = false) =
        TrashedMessage(
            id = id, conversationId = convo, address = "+4179000000$convo", name = "S$convo",
            body = body, timestamp = ts, deletedAt = 1L, isMe = isMe
        )

    @Test
    fun groupsOneRowPerSenderNewestFirst() {
        val all = listOf(msg(1, 10, 100), msg(2, 20, 300), msg(3, 10, 200), msg(4, 10, 50))
        val threads = CleanedThreads.group(all)
        assertEquals(listOf(20L, 10L), threads.map { it.conversationId })
        val ten = threads[1]
        assertEquals(3, ten.count)
        assertEquals(3L, ten.latest.id)
        assertEquals("+417900000010", ten.address)
        assertEquals("S10", ten.name)
    }

    @Test
    fun groupOfNothingIsEmpty() {
        assertTrue(CleanedThreads.group(emptyList()).isEmpty())
    }

    @Test
    fun messagesOfASenderAreOldestFirstAndOnlyTheirs() {
        val all = listOf(msg(1, 10, 300), msg(2, 20, 100), msg(3, 10, 100), msg(4, 10, 100))
        assertEquals(listOf(3L, 4L, 1L), CleanedThreads.messagesOf(all, 10).map { it.id })
        assertTrue(CleanedThreads.messagesOf(all, 99).isEmpty())
    }

    @Test
    fun folderSelectCarriesWhoSentIt() {
        val cols = FolderRows.ARCHIVED_SELECT.substringBefore(" FROM ").removePrefix("SELECT").split(",").map { it.trim() }
        assertEquals("m.is_me", cols[FolderRows.COL_IS_ME])
        val mine = FolderRows.trashedMessage(
            id = 1, conversationId = 2, address = "+1", name = "", body = "b",
            timestamp = 1L, deletedAt = 2L, isMe = true
        )
        assertTrue(mine.isMe)
    }

    private fun src(path: String) = File("src/main/java/com/redpantyhose/messages_minus/$path").readText()

    @Test
    fun cleanedListOpensASenderThreadWithRestoreAndDeleteAll() {
        val ui = src("ui/ArchivedMessages.kt")
        assertTrue(ui.contains("CleanedThreads.group(messages)"))
        assertTrue(ui.contains("CleanedThreads.messagesOf(messages, open)"))
        assertTrue(ui.contains("R.string.archive_restore_all"))
        assertTrue(ui.contains("R.string.archive_delete_all_confirm"))
        assertTrue(ui.contains("BackHandler"))
        assertFalse(ui.contains("TrashMessageRow("))
    }

    @Test
    fun repositoryReadsIsMeForFolderRows() {
        assertTrue(src("data/Repository.kt").contains("c.getInt(FolderRows.COL_IS_ME) == 1"))
    }
}

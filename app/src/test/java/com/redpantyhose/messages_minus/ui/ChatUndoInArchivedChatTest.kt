package com.redpantyhose.messages_minus.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Undo after Delete or Archive in a chat used the Trash restore, which only
 * puts a message back into a chat that is in the Inbox. In an archived chat
 * the Undo did nothing; it now skips that guard and runs as one write.
 */
class ChatUndoInArchivedChatTest {

    private val main: File by lazy {
        generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app/src/main/java/com/redpantyhose/messages_minus") }
            .first { it.isDirectory }
    }

    @Test
    fun bothChatUndosUseTheUnguardedUndo() {
        val chat = File(main, "ui/ChatScreen.kt").readText()
        assertEquals(2, Regex(Regex.escape("vm.undoHideMessages(ids)")).findAll(chat).count())
        assertFalse(chat.contains("ids.forEach { vm.restoreMessage(it) }"))
    }

    @Test
    fun theUndoSkipsTheRestoreGuardAndNotifiesOnce() {
        val repo = File(main, "data/Repository.kt").readText()
        val undo = repo.substringAfter("fun undoHideMessagesSuspend(").substringBefore("\n    }\n")
        assertTrue(undo.contains("UPDATE messages SET deleted_at=0,cleanup_archived=0 WHERE id IN (\${placeholders(chunk.size)})"))
        assertFalse(undo.contains("CHAT_ACTIVE_SQL"))
        assertTrue(undo.contains("beginTransaction()"))
        assertEquals(1, Regex("notifyChanged\\(\\)").findAll(undo).count())
        assertTrue(undo.contains("refreshConversationSnippetFor(it)"))
    }
}

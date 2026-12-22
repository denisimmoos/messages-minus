package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Every query that builds a [Conversation] reads its mute (#5): the chat
 * header is drawn from the cached row that conversationByIdSuspend stores,
 * and without the column a muted chat showed as not muted there. Muting
 * writes on the database thread, not on the caller's.
 */
class ChatMuteReadWriteTest {

    private val repo: String by lazy {
        generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app/src/main/java/com/redpantyhose/messages_minus/data/Repository.kt") }
            .first { it.isFile }.readText()
    }

    private fun body(signature: String) = repo.substringAfter(signature).substringBefore("\n    }\n")

    @Test
    fun theSingleChatAndTrashQueriesReadTheMute() {
        assertTrue(repo.contains("fun conversationByIdSuspend(id: Long): Conversation? = runOnIoAsync { liveConversation(id) }"))
        for (signature in listOf("private fun liveConversation(", "fun trashedConversations()")) {
            assertTrue(signature, body(signature).contains("readConversations("))
        }
        val query = body("private fun readConversations(")
        assertTrue(query.contains("c.muted_until"))
        assertTrue(query.contains("mutedUntil = c.getLong("))
        assertEquals("one place builds a Conversation", 1, Regex("""[^\w]Conversation\(\n""").findAll(repo).count())
    }

    @Test
    fun mutingWritesOnTheDatabaseThread() {
        assertTrue(repo.contains("fun setMutedUntilSuspend(ids: Collection<Long>, mutedUntil: Long) = runOnIo {"))
    }
}

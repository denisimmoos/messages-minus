package com.redpantyhose.messages_minus.ui

import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Sharing a whole chat (#33) can mean thousands of messages, contact lookups
 * and a file write: none of that may run on the main thread.
 */
class TranscriptShareThreadTest {

    private val ui = File(LocaleCatalog.repoRoot(), "app/src/main/java/com/redpantyhose/messages_minus/ui")
    private val share = File(ui, "TranscriptShare.kt").readText()

    @Test
    fun theTextAndFileAreBuiltOnTheIoThread() {
        assertTrue(share.contains("suspend fun share(context: Context, chatName: String, build: () -> String)"))
        assertTrue(share.contains("withContext(Dispatchers.IO) { intentFor(context, chatName, build()) }"))
        val chat = File(ui, "ChatScreen.kt").readText()
        assertFalse("ChatScreen builds the transcript on the main thread",
            Regex("""val (transcript|text) = TranscriptShare\.text\(""").containsMatchIn(chat))
        val inbox = File(ui, "ConversationsScreen.kt").readText()
        assertTrue(inbox.contains("TranscriptShare.share(context, convo.groupTitle.ifBlank { convo.name }) {"))
    }

    @Test
    fun timesFollowThePhones12Or24HourSetting() {
        assertTrue(share.contains("timeOnlyFormatter(is24HourFormat(context))"))
        assertFalse(share.contains("getDateTimeInstance"))
    }

    @Test
    fun theInboxDoubleTapHandlerIsRemembered() {
        val inbox = File(ui, "ConversationsScreen.kt").readText()
        assertTrue(inbox.contains("val shareOnDoubleTap: (Conversation) -> Unit = remember(vm, context, scope)"))
        assertTrue(inbox.contains("LocalConversationDoubleTap provides shareOnDoubleTap"))
    }
}

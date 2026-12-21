package com.redpantyhose.messages_minus.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * `vm.scheduledMessages().collectAsStateWithLifecycle(…)` makes a new flow on
 * every recomposition, and each new flow runs its query again and registers
 * one more database listener: in the chat that was every keystroke. Flows
 * made by a call are remembered. Trash and Spam keep an open chat until
 * their list has loaded, instead of closing it on the first empty frame.
 */
class FlowCollectionTest {

    private val ui: File by lazy {
        generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app/src/main/java/com/redpantyhose/messages_minus/ui") }
            .first { it.isDirectory }
    }

    @Test
    fun noFlowIsMadeAnewOnEachRecomposition() {
        val unremembered = Regex("""by vm\.\w+\([^)]*\)\.collectAsState""")
        val hits = ui.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .flatMap { f -> f.readLines().filter { unremembered.containsMatchIn(it) }.map { "${f.name}: ${it.trim()}" } }
            .toList()
        assertEquals(emptyList<String>(), hits)
    }

    @Test
    fun anOpenChatWaitsForTheListToLoad() {
        for (name in listOf("TrashScreen.kt", "SpamBlockedScreen.kt")) {
            val src = File(ui, name).readText()
            assertTrue(name, src.contains("collectAsStateWithLifecycle(null as List<Conversation>?)"))
            assertTrue(name, src.contains("if (openChat == null && loadedConversations != null) openChatId = null"))
        }
    }
}

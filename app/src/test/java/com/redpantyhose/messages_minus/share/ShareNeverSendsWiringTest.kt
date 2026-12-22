package com.redpantyhose.messages_minus.share

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Neither the activity nor the chat can be built on the JVM, so the points
 *  where a share enters them are checked on the source. */
class ShareNeverSendsWiringTest {

    private fun src(rel: String) =
        File("src/main/java/com/redpantyhose/messages_minus/$rel").readText()

    private val activity by lazy { src("MainActivity.kt") }
    private val chat by lazy { src("ui/ChatScreen.kt") }

    @Test
    fun sharedMediaWaitsInTheComposer() {
        val effect = chat.substringAfter("LaunchedEffect(conversationId, initialDraft, initialMedia) {")
            .substringBefore("LaunchedEffect(")
        assertFalse(effect.contains("vm.send"))
        assertTrue(effect.contains("pendingMedia.addAll(initialMedia"))
        assertEquals("only the send button sends an album", 1, Regex("vm\\.sendMediaAlbum\\(").findAll(chat).count())
    }

    @Test
    fun aRebuiltActivityDoesNotReadItsIntentAgain() {
        assertTrue(
            activity.contains("if (savedInstanceState == null) applyRoute(intent) else restoreRoute(savedInstanceState)")
        )
    }

    @Test
    fun anIntentReplacesWhatAnEarlierOneLeft() {
        val route = activity.substringAfter("private fun applyRoute(").substringBefore("override fun ")
        assertTrue(route.contains("pendingShareBody = body"))
        assertTrue(route.contains("pendingShareMedia = media"))
        assertTrue(route.contains("pendingOpenAddress = address"))
    }

    @Test
    fun theChatOnlySeesAShareThatReachedIt() {
        assertTrue(activity.contains("initialDraft = if (takesShare) pendingShareBody else \"\""))
        assertTrue(activity.contains("initialMedia = if (takesShare) pendingShareMedia else emptyList()"))
    }
}

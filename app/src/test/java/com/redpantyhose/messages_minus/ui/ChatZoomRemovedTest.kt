package com.redpantyhose.messages_minus.ui

import com.redpantyhose.messages_minus.data.SettingsStore
import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * #34: chats no longer zoom by pinch or by a double-tap between bubbles.
 * Only the full-screen picture viewer zooms.
 */
class ChatZoomRemovedTest {

    private val main = File(LocaleCatalog.repoRoot(), "app/src/main")

    @Test
    fun upgradedInstallsDropTheZoomPreferences() {
        val stored = setOf("pinch_zoom_enabled", "chat_zoom_12", "chat_zoom_7", "theme_mode")
        assertEquals(
            setOf("pinch_zoom_enabled", "chat_zoom_12", "chat_zoom_7"),
            SettingsStore.staleKeys(stored).toSet()
        )
    }

    @Test
    fun noChatZoomIsLeftInTheApp() {
        assertFalse(File(main, "java/com/redpantyhose/messages_minus/ui/ChatZoom.kt").exists())
        val forbidden = Regex("""ChatZoom|pinchZoom|chat_zoom|pinch_zoom|access_zoom_reset|zoomedDensity|debugChatZoom""")
        val hits = main.walkTopDown().filter { it.isFile && it.extension in setOf("kt", "xml") }
            .flatMap { f ->
                f.readLines().filter { forbidden.containsMatchIn(it) }
                    .filterNot { f.name == "SettingsStore.kt" && (it.contains("\"pinch_zoom_enabled\"") || it.contains("\"chat_zoom_\"")) }
                    .map { "${f.name}: ${it.trim()}" }
            }.toList()
        assertTrue("left over: $hits", hits.isEmpty())
    }

    @Test
    fun thePictureViewerStillZoomsAndBubblesStillDoubleTap() {
        val chat = File(main, "java/com/redpantyhose/messages_minus/ui/ChatScreen.kt").readText()
        assertTrue(chat.contains("ViewerZoom.doubleTapTarget"))
        assertTrue(chat.contains("onDoubleTap = if (messageDoubleTap == MessageGestureAction.OFF"))
    }
}

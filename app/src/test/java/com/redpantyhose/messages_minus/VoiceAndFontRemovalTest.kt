package com.redpantyhose.messages_minus

import com.redpantyhose.messages_minus.data.SettingsStore
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The app records no voice messages and bundles no fonts: it asks for no
 * microphone, keeps no recorder code, and draws everything in the system font.
 * A received audio attachment still plays, through the media player.
 */
class VoiceAndFontRemovalTest {

    private val app: File by lazy {
        generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app") }
            .firstOrNull { File(it, "src").isDirectory }
            ?: error("app/src not found")
    }

    private val main get() = File(app, "src/main")
    private val code get() = File(main, "java/com/redpantyhose/messages_minus")
    private fun read(rel: String) = File(code, rel).readText()

    @Test
    fun theManifestAsksForNoMicrophone() {
        val manifest = File(main, "AndroidManifest.xml").readText()
        assertFalse(manifest.contains("RECORD_AUDIO"))
        assertFalse(manifest.contains("android.hardware.microphone"))
    }

    @Test
    fun noRecorderCodeOrBundledFontIsLeft() {
        assertFalse(File(code, "voice").exists())
        assertFalse(File(code, "ui/ComposerVoice.kt").exists())
        assertFalse(File(code, "ui/VoiceBubble.kt").exists())
        assertFalse(File(main, "res/font").exists())
        val sources = code.walkTopDown().filter { it.extension == "kt" }.map { it.readText() }
        assertTrue(sources.none { it.contains("MediaRecorder") })
        assertTrue(sources.none { it.contains("Font(R.font.") })
    }

    @Test
    fun theTypographyIsTheSystemFontOnly() {
        val theme = read("ui/theme/Theme.kt")
        assertTrue(theme.contains("messagesTypography(bold = a11y.boldEnabled)"))
        assertFalse(read("data/SettingsStore.kt").contains("KEY_FONT_FAMILY"))
    }

    @Test
    fun aStoredFontChoiceIsClearedOnUpdate() {
        assertTrue("font_family" in SettingsStore.RETIRED_KEYS)
    }

    @Test
    fun theSendCircleHasNoRecordMode() {
        val chat = read("ui/ChatScreen.kt")
        assertFalse(chat.contains("ComposerCircle"))
        assertFalse(chat.contains("onVoiceStart"))
        assertTrue(chat.contains("Icons.AutoMirrored.Rounded.Send"))
    }

    @Test
    fun aReceivedAudioAttachmentOpensThePlayer() {
        val chat = read("ui/ChatScreen.kt")
        assertTrue(Regex("""AudioBubble\([\s\S]{0,300}?onClick = \{ onVideoTap\(msg\) \}""").containsMatchIn(chat))
        assertTrue(chat.contains("isAudio"))
    }
}

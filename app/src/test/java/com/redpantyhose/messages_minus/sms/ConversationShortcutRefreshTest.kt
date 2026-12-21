package com.redpantyhose.messages_minus.sms

import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * #441: a conversation kept the contact photo it was first published with. Three
 * caches held the picture: [ConversationAvatar]'s ten-minute icon cache, the
 * icon stored on the published shortcut, and the large icon already sitting in
 * the posted notification. Only the first was ever cleared, and only on a
 * cache miss, so a photo edit never reached the notification.
 *
 * The fix fingerprints what the shortcut draws, keeps that fingerprint on the
 * shortcut itself, and republishes whenever it differs. These tests pin the
 * fingerprint and each of the three refresh steps against their source.
 */
class ConversationShortcutRefreshTest {

    private val app: File by lazy { File(LocaleCatalog.repoRoot(), "app/src/main") }

    private fun src(relative: String): String =
        File(app, "java/com/redpantyhose/messages_minus/$relative").readText()

    @Test
    fun theSignatureFingerprintsTheContactWithoutNamingThem() {
        val signature = ConversationShortcut.shortcutSignature("Ada", "PHOTO", 1234)
        assertEquals(
            "the same picture must fingerprint the same way, or every post republishes",
            signature,
            ConversationShortcut.shortcutSignature("Ada", "PHOTO", 1234)
        )
        assertNotEquals(
            "a photo replacing a monogram must not look unchanged",
            signature,
            ConversationShortcut.shortcutSignature("Ada", "AVATAR", 1234)
        )
        assertNotEquals(
            "two different photos of the same contact must not collide",
            signature,
            ConversationShortcut.shortcutSignature("Ada", "PHOTO", 1235)
        )
        assertNotEquals(
            "a renamed contact must refresh its label too",
            signature,
            ConversationShortcut.shortcutSignature("Grace", "PHOTO", 1234)
        )
        assertFalse(
            "the name is the sender's number when the contact has none, and Diagnostics " +
                "prints this value into an issue anyone can read",
            signature.contains("Ada")
        )
        val anonymous = ConversationShortcut.shortcutSignature("+94723889854", "AVATAR", 4711)
        assertFalse(
            "a chat named by its number must not leak that number through the fingerprint",
            anonymous.contains("94") || anonymous.contains("94723889854")
        )
        assertTrue(
            "the picture stays readable, so a report still says which icon a shortcut drew",
            anonymous.startsWith("AVATAR:")
        )
        assertTrue(
            "the name is a digest, not the parts joined together",
            anonymous.matches(Regex("(AVATAR|PHOTO):[0-9a-f]{16}"))
        )
    }

    @Test
    fun diagnosticsPrintAFingerprintRatherThanWhatItWasBuiltFrom() {
        val line = ConversationShortcut.shortcutLine("conversation_117", "+94723889854|AVATAR|471ef3e7")
        assertTrue("the id is what identifies the row", line.startsWith("conversation_117 "))
        assertFalse(
            "the stored signature of an upgraded install still holds the number in the clear",
            line.contains("94723889854")
        )
        assertEquals(
            "the same stored value must read the same in two reports",
            line,
            ConversationShortcut.shortcutLine("conversation_117", "+94723889854|AVATAR|471ef3e7")
        )
        assertNotEquals(
            "a changed picture or name must still be visible as a change",
            line,
            ConversationShortcut.shortcutLine("conversation_117", "+94723889854|PHOTO|471ef3e7")
        )
        assertEquals(
            "a shortcut published after the fix already holds nothing personal, and its " +
                "marker is what makes the line worth reading",
            "conversation_117 PHOTO:0123456789abcdef",
            ConversationShortcut.shortcutLine("conversation_117", "PHOTO:0123456789abcdef")
        )
        assertEquals(
            "a shortcut that carries nothing still says so",
            "conversation_117 unpublished",
            ConversationShortcut.shortcutLine("conversation_117", null)
        )
    }

    @Test
    fun thePublishedShortcutCarriesItsSignature() {
        val shortcut = src("sms/ConversationShortcut.kt")
        assertTrue(
            "the shortcut stores nothing about what it draws, so a contact edit is invisible",
            shortcut.contains("putString(EXTRA_SIGNATURE, signature)")
        )
        assertTrue(
            "an unchanged picture still republishes, which the platform rate-limits",
            shortcut.contains("published?.extras?.getString(EXTRA_SIGNATURE) == signature")
        )
        assertTrue(
            "the fingerprint does not include the pixels, so a replaced photo is indistinguishable",
            shortcut.contains("shortcutSignature(name, icon.source.name, icon.pixels)")
        )
        assertTrue(
            "Diagnostics cannot name the picture a shortcut shows",
            shortcut.contains("internal fun publishedShortcutIcons(")
        )
    }

    @Test
    fun aContactEditReachesEveryCache() {
        val support = src("sms/SmsSupport.kt")
        assertTrue(
            "the avatar cache is never cleared, so the old picture survives the TTL",
            support.contains("fun refreshContactAvatars(context: Context)") &&
                support.contains("ConversationAvatar.invalidate()")
        )
        assertTrue(
            "the notification is not reposted, so its large icon keeps the old photo",
            support.contains("repostChangedContacts(context)")
        )
        assertTrue(
            "no shortcut is republished, so the notification keeps the old icon",
            support.contains("ConversationShortcut.ensureShortcut(context, id, address, name)")
        )

        val repository = src("data/Repository.kt")
        assertTrue(
            "the contacts observer does not ask for the published pictures to be rebuilt",
            repository.contains("NotificationHelper.refreshContactAvatars(context)")
        )
    }

    @Test
    fun diagnosticsNameThePictureEachShortcutShows() {
        val report = src("diagnostics/DiagnosticsReport.kt")
        assertTrue(report.contains("val conversationShortcutIcons: List<String>"))
        assertTrue(report.contains("\"Conversation shortcut icons: "))
        assertTrue(
            "the report re-derives the icon instead of asking the system what it holds",
            report.contains("ConversationShortcut.publishedShortcutIcons(context)")
        )
    }
}

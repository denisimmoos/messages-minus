package com.redpantyhose.messages_minus.sms

import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * #354 follow-up: every conversation's notification showed the app's launcher
 * icon, because the shortcut object drew `R.mipmap.ic_launcher` once and reused
 * it, and the poster built every `Person` on `R.drawable.ic_stat_message`.
 *
 * The picture now comes from one place — [ConversationAvatar] — so the
 * shortcut, the panel avatar and the in-app list cannot drift apart.
 */
class ConversationAvatarWiringTest {

    private val app: File by lazy {
        File(LocaleCatalog.repoRoot(), "app/src/main")
    }

    private fun src(relative: String): String = File(app, "java/com/redpantyhose/messages_minus/$relative").readText()

    @Test
    fun theShortcutUsesTheChatsOwnPicture() {
        val shortcut = src("sms/ConversationShortcut.kt")
        assertFalse(
            "the shortcut still paints the launcher icon for every conversation",
            shortcut.contains("ic_launcher")
        )
        assertTrue(
            "the shortcut icon is not the conversation's own picture",
            shortcut.contains("ConversationAvatar.forAddress(context, address)") &&
                shortcut.contains(".setIcon(icon.icon)")
        )
        assertFalse(
            "a process-wide icon cache is back, so every chat shares one picture",
            shortcut.contains("cachedIcon")
        )
    }

    @Test
    fun theNotificationCarriesThePictureToo() {
        val poster = src("sms/SmsSupport.kt")
        assertTrue(
            "the notification has no large icon, which is the empty avatar the reporter saw",
            poster.contains("setLargeIcon(")
        )
        assertTrue(
            "the MessagingStyle sender is built without a picture",
            poster.contains("senderIcon = avatar?.icon")
        )
        assertTrue(
            "the added Person carries no icon",
            poster.contains("Person.Builder().setName(senderName).setKey(from).setImportant(true)")
        )
        assertTrue(
            "privacy mode would leak the contact through the avatar",
            poster.contains("val avatar = if (privacyMode) null else ConversationAvatar.forAddress")
        )
    }

    @Test
    fun theAvatarIsOnePaletteAndAnAdaptiveIcon() {
        val avatar = src("sms/ConversationAvatar.kt")
        assertTrue(
            "the notification avatar invents its own colour instead of the app's palette",
            avatar.contains("import com.redpantyhose.messages_minus.ui.avatarColor")
        )
        assertTrue(
            "the icon is a plain bitmap, so the platform cannot apply its own shape",
            avatar.contains("createWithAdaptiveBitmap")
        )
        assertTrue(
            "the fallback no longer matches the in-app silhouette",
            avatar.contains("ic_person_placeholder")
        )
        assertTrue(
            "a contact photo is never invalidated, so one added later never shows",
            avatar.contains("TTL_MS")
        )
    }
}

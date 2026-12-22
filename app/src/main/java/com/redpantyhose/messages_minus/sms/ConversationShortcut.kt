package com.redpantyhose.messages_minus.sms

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.Person
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import com.redpantyhose.messages_minus.widget.WidgetIntents

/**
 * The long-lived shortcut a conversation's notification references. Android
 * files a notification under Conversations, with the chat's picture, only when
 * it names a published shortcut. Publishing is rate limited by the platform
 * (10 per interval on the AOSP build), so a shortcut is only pushed when it is
 * missing or the picture it shows has changed; a shortcut that cannot be
 * published must still produce a working notification.
 */
object ConversationShortcut {

    /** Label the published shortcuts carry, so Diagnostics can tell them from other app shortcuts. */
    internal const val CATEGORY = "com.redpantyhose.messages_minus.category.CONVERSATION"

    /** What a published shortcut currently shows, kept on the shortcut itself. */
    private const val EXTRA_SIGNATURE = "conversation_icon"

    /** A shortcut needs a conversation id to key on, and a replyable sender. */
    internal fun shouldAttach(conversationId: Long?, replyable: Boolean): Boolean =
        conversationId != null && replyable

    internal fun shortcutId(conversationId: Long): String = "conversation_$conversationId"

    /**
     * What the shortcut for this chat should look like. Storing it on the
     * shortcut is what lets a post tell an edited contact (new picture or
     * name) from the one the platform already holds (#441); the signature is
     * the drawn picture's fingerprint, so two different photos never collide.
     *
     * The picture marker stays readable (a report should still say whether a
     * shortcut drew a photo or a monogram); the name becomes a digest, because a
     * chat with no saved contact is named by the sender's number and that name
     * used to appear in the Diagnostics report users paste into public issues.
     */
    internal fun shortcutSignature(name: String, source: String, pixels: Int): String =
        "$source:${fingerprint("$name|$pixels")}"

    private fun fingerprint(value: String): String =
        java.security.MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .take(8)
            .joinToString("") { "%02x".format(it) }

    private fun publishedShortcuts(context: Context): List<ShortcutInfoCompat> =
        ShortcutManagerCompat.getShortcuts(
            context,
            ShortcutManagerCompat.FLAG_MATCH_DYNAMIC or ShortcutManagerCompat.FLAG_MATCH_CACHED
        ).filter { it.categories?.contains(CATEGORY) == true }

    /** Every conversation shortcut the platform currently holds, for Diagnostics. */
    internal fun publishedShortcutIds(context: Context): List<String> =
        publishedShortcuts(context).map { it.id }.sorted()

    /** Takes every chat's name and picture out of the launcher and Android's Conversations. */
    internal fun removeAll(context: Context) {
        try {
            val ids = publishedShortcutIds(context)
            if (ids.isNotEmpty()) ShortcutManagerCompat.removeLongLivedShortcuts(context, ids)
        } catch (e: Exception) {
            android.util.Log.w("ConversationShortcut", "remove shortcuts: $e")
        }
    }

    /**
     * The picture each published shortcut shows, for Diagnostics: a contact
     * photo edit is otherwise only visible in a masked pixel, which no
     * regression script can read.
     */
    internal fun publishedShortcutIcons(context: Context): List<String> =
        publishedShortcuts(context)
            .sortedBy { it.id }
            .map { shortcutLine(it.id, it.extras?.getString(EXTRA_SIGNATURE)) }

    /**
     * One Diagnostics line for a published shortcut: its id and a fingerprint of
     * the signature it carries.
     *
     * The fingerprint is taken here, not just when the shortcut is published,
     * because an install upgraded from a build that stored the name in the clear
     * still holds that old value until the chat is next posted — and that value
     * is what a report would print while the user is still on the broken build's
     * shortcuts. Never print the stored text itself.
     */
    internal fun shortcutLine(id: String, storedSignature: String?): String {
        val stored = storedSignature?.takeIf { it.isNotBlank() } ?: return "$id unpublished"
        return "$id ${if (SAFE_SIGNATURE.matches(stored)) stored else fingerprint(stored)}"
    }

    /** What a signature looks like once it holds no name: the picture, then a digest. */
    private val SAFE_SIGNATURE = Regex("(AVATAR|PHOTO):[0-9a-f]{16}")

    /**
     * Publishes or refreshes the conversation's shortcut. Returns whether the
     * shortcut exists afterwards, which is what decides if the notification
     * may reference it.
     */
    internal fun ensureShortcut(
        context: Context,
        conversationId: Long,
        address: String,
        name: String
    ): Boolean {
        val id = shortcutId(conversationId)
        return try {
            val icon = ConversationAvatar.forAddress(context, address)
            val signature = shortcutSignature(name, icon.source.name, icon.pixels)
            val published = publishedShortcuts(context).firstOrNull { it.id == id }
            if (published?.extras?.getString(EXTRA_SIGNATURE) == signature) {
                true
            } else if (ShortcutManagerCompat.isRateLimitingActive(context)) {
                // The old shortcut still works; the picture catches up on the
                // next post that the platform allows.
                published != null
            } else {
                val shortcut = ShortcutInfoCompat.Builder(context, id)
                    .setShortLabel(name)
                    // The chat's own picture, not the app's: one launcher icon
                    // for every conversation is what the reporter saw (#354
                    // follow-up).
                    .setIcon(icon.icon)
                    .setPerson(
                        Person.Builder().setName(name).setKey(address).setImportant(true).build()
                    )
                    .setLongLived(true)
                    .setCategories(setOf(CATEGORY))
                    .setExtras(
                        android.os.PersistableBundle().apply {
                            putString(EXTRA_SIGNATURE, signature)
                        }
                    )
                    .setIntent(launchIntent(context, address, conversationId))
                    .build()
                ShortcutManagerCompat.pushDynamicShortcut(context, shortcut)
                android.util.Log.d("ConversationShortcut", "shortcut $id icon=$signature")
                true
            }
        } catch (e: Exception) {
            // Losing the message notification over a shortcut is not
            // acceptable, so every failure degrades to an ordinary
            // notification.
            android.util.Log.w("ConversationShortcut", "conversation $conversationId: $e")
            publishedShortcutIds(context).contains(id)
        }
    }

    /** Opens the conversation in the app, like a tap on its notification. */
    private fun launchIntent(context: Context, address: String, conversationId: Long): Intent =
        Intent(context, com.redpantyhose.messages_minus.MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse("messages://conversation/$conversationId")
            setPackage(context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra("open_conversation_address", address)
            // A group's address is only one member's, which opens their private chat.
            val app = context.applicationContext as com.redpantyhose.messages_minus.MessagesApplication
            if (NotificationHelper.isGroup(app, conversationId)) {
                putExtra(WidgetIntents.EXTRA_OPEN_CONVERSATION_ID, conversationId)
            }
        }
}

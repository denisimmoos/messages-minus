package com.redpantyhose.messages_minus.sms

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.graphics.drawable.IconCompat
import com.redpantyhose.messages_minus.data.PhoneNumberUtils
import com.redpantyhose.messages_minus.MainActivity
import com.redpantyhose.messages_minus.R
import com.redpantyhose.messages_minus.data.ConversationChannelTarget
import com.redpantyhose.messages_minus.widget.WidgetIntents
import com.redpantyhose.messages_minus.data.AddressIdentity
import com.redpantyhose.messages_minus.data.ContactLookup
import com.redpantyhose.messages_minus.data.CopyableDetector
import com.redpantyhose.messages_minus.data.MmsSupport
import com.redpantyhose.messages_minus.data.Repository
import com.redpantyhose.messages_minus.data.SensitiveClipboard
import com.redpantyhose.messages_minus.ui.BidiText
import com.redpantyhose.messages_minus.ui.ContactDetails
import kotlinx.coroutines.launch

object NotificationHelper {
    /**
     * The channel a message posts to: a conversation's own channel whenever it
     * has one, otherwise its category's. Single source of truth for the poster
     * and Diagnostics, so they cannot disagree.
     */
    internal fun channelIdFor(
        category: NotificationCategory,
        conversationId: Long?,
        customChannelOn: Boolean
    ): String =
        NotificationChannels.forMessage(category, conversationId, customChannelOn)

    /** Whether this chat has opted-in channel of its own. */
    fun conversationChannelExists(context: Context, conversationId: Long): Boolean =
        context.getSystemService(NotificationManager::class.java)
            ?.getNotificationChannel(NotificationChannels.forConversation(conversationId)) != null

    /**
     * The channel a message from [from] posts to: the conversation's own channel
     * once the user has enabled one, otherwise its category's. One place for the
     * decision, because "turn the chat's channel off in Android" is how a chat
     * is muted, and anything that needs to know whether a chat is muted has to
     * ask the same question the poster asked.
     */
    internal fun messageChannelFor(
        app: com.redpantyhose.messages_minus.MessagesApplication,
        context: Context,
        convoId: Long?,
        from: String
    ): String {
        val target = convoId?.let { app.repository.conversationChannelTargetBlocking(it) }
        val category = target?.let { categoryFor(it) }
            ?: NotificationCategory.resolve(
                isGroup = false,
                knownContact = app.repository.contactNameFor(from) != null,
                replyable = AddressIdentity.isReplyable(from)
            )
        return channelIdFor(
            category,
            convoId,
            convoId != null && conversationChannelExists(context, convoId)
        )
    }

    private fun defaultSoundUri(context: Context): Uri? =
        android.media.RingtoneManager
            .getActualDefaultRingtoneUri(context, android.media.RingtoneManager.TYPE_NOTIFICATION)
            ?: resourceUri(context, R.raw.notification_sound)

    /**
     * The tone a channel is seeded with: the phone's notification sound. Which
     * tone plays afterwards, or none, is the user's choice in Android's
     * notification settings (#36) — the app seeds it once and never edits the
     * channel again.
     *
     * The seed must be the actual sound URI. getDefaultUri() returns a symbolic
     * content://settings/system/... pointer shared by every channel seeded with
     * it; on HyperOS changing one conversation then rewrites the global SMS tone
     * for all of them (#535).
     */
    private fun channelSoundUri(context: Context): Uri? = defaultSoundUri(context)

    private fun resourceUri(context: Context, resId: Int): Uri =
        Uri.parse("android.resource://${context.packageName}/$resId")

    /**
     * (Re)creates the notification channel using the system default notification
     * sound unless the user picked a bundled tone. Muting it is done in
     * Android's notification settings (#36).
     * createNotificationChannel() upserts in place, so this is safe to call on
     * every post and reflects live setting changes (the sound must be set
     * EXPLICITLY, or an update leaves a legacy custom tone in place).
     */
    /** Grouped per conversation, so expanding shows the recent messages from
     *  this sender rather than one long body. notify() replaces the record, so
     *  the history is re-read every time rather than appended to. */
    private fun groupedStyle(
        context: Context,
        app: com.redpantyhose.messages_minus.MessagesApplication,
        convoId: Long?,
        from: String,
        senderName: String,
        groupName: String?,
        incoming: NotificationLine,
        privacyMode: Boolean = false,
        senderIcon: IconCompat? = null
    ): NotificationCompat.Style {
        // Privacy/app-lock: the expanded shade must not re-show history bodies
        // or the real sender name under a generic collapsed title.
        val effectiveName = if (privacyMode) context.getString(R.string.notif_title_private) else senderName
        val person = Person.Builder().setName(effectiveName)
            .setIcon(senderIcon ?: IconCompat.createWithResource(context, R.drawable.ic_stat_message))
            .build()
        val me = Person.Builder().setName(context.getString(R.string.notif_you))
            .setIcon(IconCompat.createWithResource(context, R.drawable.ic_stat_message))
            .build()
        val style = NotificationCompat.MessagingStyle(me)
            .setConversationTitle(if (privacyMode) effectiveName else groupName ?: effectiveName)
        val group = !privacyMode && groupName != null
        if (group) style.setGroupConversation(true)
        val people = hashMapOf<String?, Person>(from to person)
        fun personFor(address: String?): Person = people.getOrPut(address) {
            val icon = address?.let { ConversationAvatar.forAddress(context, it).icon }
            Person.Builder()
                .setName(address?.let { app.repository.contactNameFor(it) ?: it } ?: groupName)
                .setKey(address)
                .setIcon(icon ?: IconCompat.createWithResource(context, R.drawable.ic_stat_message))
                .build()
        }

        val history = if (privacyMode) emptyList() else convoId
            ?.let { app.repository.notificationHistory(it, NotificationHistory.MAX_LINES) }
            .orEmpty()
        val lines = NotificationHistory.window(history.ifEmpty { listOf(incoming) })
        // Only the newest picture is prepared: copying every one would be work
        // on a receiver thread for lines that sit below the visible one.
        val newestImage = lines.lastOrNull { it.isImage }
        lines.forEach {
            // A picture-only MMS has a blank body: it gets a label instead of an
            // empty row, and the picture itself rides along as message data.
            val text = it.text.ifBlank { it.mediaLabel?.let { label -> context.getString(label) }.orEmpty() }
            val sender = if (it.fromMe) me else personFor(NotificationHistory.senderOf(it, from, group))
            val message = NotificationCompat.MessagingStyle.Message(text, it.timestamp, sender)
            if (!privacyMode && it === newestImage && it.imageUri != null) {
                NotificationImage.prepare(context, it.imageUri)?.let { uri ->
                    message.setData(NotificationImage.MIME, uri)
                }
            }
            style.addMessage(message)
        }
        return style
    }

    /**
     * (Re)creates the per-category channels. Distinct channels are what put
     * sound/vibration/importance knobs in system settings per category; the app
     * can only set their defaults, and the user owns them afterwards.
     *
     * Safe to call on every post and reflects live setting changes (the sound
     * must be set EXPLICITLY, or an update leaves a legacy custom tone in
     * place). The single pre-category channels are deleted so the list does not
     * double up.
     */
    fun ensureChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        // One read of the existing ids: deleting ids that are long gone cost
        // a call into the system per id, on every notification posted.
        val existing = nm.notificationChannels.mapTo(HashSet()) { it.id }
        NotificationCategory.entries.forEach { category ->
            val id = NotificationChannels.forCategory(category)
            // A channel the user silenced stays silent: only Android's settings change it.
            // A channel seeded with the shared system-sound alias (#535) is
            // left as it is: deleting and recreating a channel un-deletes it
            // with the same settings, sound included, so the migration never
            // changed anything — it only cancelled every live notification
            // on the channel, on every post and every start (#604). New
            // channels are seeded with the concrete sound at creation.
            nm.createNotificationChannel(
                NotificationChannel(
                    id,
                    context.getString(NotificationChannels.titleRes(category)),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.notification_channel_desc)
                    setSound(
                        channelSoundUri(context),
                        android.app.Notification.AUDIO_ATTRIBUTES_DEFAULT
                    )
                }
            )
            // The per-tone ids the old picker minted are deleted here. The id no
            // longer moves with a tone, so nothing else ever deletes a channel.
            NotificationChannels.categoryVariants(category)
                .filter { it != id && it in existing }
                .forEach { nm.deleteNotificationChannel(it) }
        }
        NotificationChannels.LEGACY_VARIANTS.filter { it in existing }.forEach { nm.deleteNotificationChannel(it) }
        ensureDownloadChannels(context)
    }

    /**
     * Creates the two download channels (#613) with the message categories, so
     * Android's notification settings offers the switch before the first notice
     * is ever posted — a download that has not happened yet is exactly when the
     * user cannot silence it.
     *
     * They stay separate channels because silencing "still fetching" is not the
     * same request as silencing "this one failed": the spinner is what #613
     * reported, while the failure notice is the part they asked for.
     */
    internal fun ensureDownloadChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        listOf(
            NotificationChannels.MMS_DOWNLOAD to NotificationManager.IMPORTANCE_LOW,
            NotificationChannels.MMS_DOWNLOAD_FAILED to NotificationManager.IMPORTANCE_DEFAULT,
        ).forEach { (id, importance) ->
            val failed = id == NotificationChannels.MMS_DOWNLOAD_FAILED
            nm.createNotificationChannel(
                NotificationChannel(
                    id,
                    context.getString(NotificationChannels.downloadTitleRes(failed)),
                    importance
                ).apply {
                    description = context.getString(NotificationChannels.downloadDescRes(failed))
                    setShowBadge(false)
                }
            )
        }
    }

    /**
     * Creates or refreshes a conversation's channel (#339) and returns its id.
     * Every conversation can own one, titled after the chat, because a per-chat
     * row in system settings is the only way Android offers per-chat sound,
     * vibration and importance.
     *
     * Created only when the user opts in for that chat; the id is stable, and an
     * existing channel is never re-created with a new tone — the system owns the
     * sound from the moment it exists, and moving to a fresh id would discard
     * everything the user has tuned on the old one.
     */
    internal fun ensureConversationChannel(
        context: Context,
        target: ConversationChannelTarget
    ): String {
        val id = NotificationChannels.forConversation(target.conversationId)
        val nm = context.getSystemService(NotificationManager::class.java) ?: return id
        val label = channelLabel(target)
        val description = context.getString(R.string.notification_channel_convo_desc)
        val existing = nm.getNotificationChannel(id)
        // Already right: one binder read, no write, so the rename refresh stays
        // cheap however many chats have a channel.
        if (existing != null && existing.name == label && existing.description == description) return id
        if (existing == null) {
            // The per-tone ids this chat may still carry are the scheme that let
            // the app and Android disagree; they are never reused.
            NotificationChannels.legacyConversationVariants(target.conversationId)
                .forEach { nm.deleteNotificationChannel(it) }
        }
        nm.createNotificationChannel(
            NotificationChannel(id, label, NotificationManager.IMPORTANCE_HIGH).apply {
                this.description = description
                // Seeded once. It is the user's afterwards, and the upsert must
                // not overwrite it.
                if (existing == null) {
                    setSound(
                        channelSoundUri(context),
                        android.app.Notification.AUDIO_ATTRIBUTES_DEFAULT
                    )
                }
            }
        )
        return id
    }

    /** The row Android shows in system settings for a conversation. */
    internal fun channelLabel(target: ConversationChannelTarget): String =
        ContactDetails.listLabel(
            target.groupTitle, target.name, target.address, target.display
        )

    /**
     * The category a conversation belongs to. One decision shared by the poster
     * and both channel syncs, so a chat cannot inherit two different tones.
     */
    internal fun categoryFor(target: ConversationChannelTarget): NotificationCategory =
        NotificationCategory.resolve(
            isGroup = target.recipients > 1,
            knownContact = ContactDetails.isKnown(
                target.name, target.address
            ),
            replyable = AddressIdentity.isReplyable(target.address)
        )

    /** Deletes a conversation's channel, current and legacy ids alike. */
    fun deleteConversationChannels(context: Context, conversationId: Long) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        NotificationChannels.conversationVariants(conversationId)
            .forEach { nm.deleteNotificationChannel(it) }
    }

    /** Drops the channels of conversations that no longer exist. */
    fun pruneConversationChannels(context: Context) {
        val app = context.applicationContext as com.redpantyhose.messages_minus.MessagesApplication
        val live = app.repository.liveConversationIdsBlocking()
        context.getSystemService(NotificationManager::class.java)
            ?.notificationChannels
            ?.mapNotNull { NotificationChannels.conversationIdOf(it.id) }
            ?.distinct()
            ?.filter { it !in live }
            ?.forEach { deleteConversationChannels(context, it) }
    }

    /**
     * Refreshes the chats that already own a channel and drops the channels of
     * conversations that are gone. No channel is created here: a chat gets one
     * only when the user asks for it, so a long history cannot dump hundreds of
     * rows into system settings (#339 follow-up).
     *
     * The ids the previous scheme minted per tone are deleted outright. They
     * were never opt-in — that build created one for every recent chat — and
     * their tone lived in the id, so there is nothing worth carrying over.
     */
    fun syncNotificationChannels(context: Context) {
        val app = context.applicationContext as com.redpantyhose.messages_minus.MessagesApplication
        val repo = app.repository
        context.getSystemService(NotificationManager::class.java)
            ?.notificationChannels
            ?.map { it.id }
            ?.filter { NotificationChannels.conversationIdOf(it) != null }
            ?.forEach { channelId ->
                val conversationId = NotificationChannels.conversationIdOf(channelId)!!
                if (NotificationChannels.isLegacyConversationChannel(channelId)) {
                    deleteConversationChannels(context, conversationId)
                    return@forEach
                }
                val target = repo.conversationChannelTargetBlocking(conversationId)
                if (target == null) deleteConversationChannels(context, conversationId)
                // The channel exists, so the tone is already the user's; only a
                // rename is repaired here.
                else ensureConversationChannel(context, target)
            }
    }

    /** Runs [syncNotificationChannels] off the main thread, after the first import. */
    fun reconcileAsync(context: Context) {
        val app = context.applicationContext
        kotlinx.coroutines.CoroutineScope(
            kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO
        ).launch { syncNotificationChannels(app) }
    }

    /** Live importance of a specific channel, or IMPORTANCE_NONE when absent. */
    internal fun channelImportanceFor(context: Context, channelId: String): Int =
        context.getSystemService(NotificationManager::class.java)
            ?.getNotificationChannel(channelId)
            ?.importance
            ?: NotificationManager.IMPORTANCE_NONE

    /** The direct channel's importance, the representative for wake eligibility. */
    internal fun channelImportance(context: Context): Int {
        val id = NotificationChannels.forCategory(NotificationCategory.DIRECT)
        return channelImportanceFor(context, id)
    }

    /** Every channel this app has created, id to importance, for Diagnostics. */
    internal fun createdChannels(context: Context): List<Pair<String, Int>> =
        context.getSystemService(NotificationManager::class.java)
            ?.notificationChannels
            ?.map { it.id to it.importance }
            ?.sortedBy { it.first }
            .orEmpty()

    /**
     * Copy automatically (#29): a new text's code, IBAN, tracking, flight or
     * phone number goes straight to the clipboard, marked sensitive. Never in
     * privacy mode or with the app lock on.
     */
    private fun autoCopyNewText(context: Context, from: String, body: String, silentRepost: Boolean) {
        val app = context.applicationContext as com.redpantyhose.messages_minus.MessagesApplication
        val settings = app.repository.settings
        val privacyMode = settings.hidesNotificationText
        val copyConfig = app.repository.copyConfig()
        if (!CopyableDetector.autoCopies(copyConfig.autoCopy, privacyMode, silentRepost)) return
        val value = CopyableDetector
            .autoCopyValue(body, PhoneNumberUtils.region(), copyConfig) ?: return
        val label = app.repository.contactNameFor(from) ?: from
        SensitiveClipboard.copySensitive(context, label, value)
    }

    internal fun isGroup(app: com.redpantyhose.messages_minus.MessagesApplication, conversationId: Long): Boolean =
        app.repository.conversationChannelTargetBlocking(conversationId)?.let { it.recipients > 1 } == true

    /** The name a group's notification and shortcut carry, or null for a 1:1. */
    private fun groupNameFor(app: com.redpantyhose.messages_minus.MessagesApplication, conversationId: Long): String? =
        app.repository.conversationChannelTargetBlocking(conversationId)
            ?.takeIf { it.recipients > 1 }?.groupTitle?.ifBlank { null }?.let(BidiText::groupTitle)

    internal fun canPost(context: Context): Boolean =
        android.os.Build.VERSION.SDK_INT < 33 ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    fun show(
        context: Context,
        from: String,
        body: String,
        imageUri: String? = null,
        silentRepost: Boolean = false,
        audio: Boolean = false,
        contact: Boolean = false,
        video: Boolean = false,
        /**
         * The chat the import filed this message under (#448). A group has no
         * single address, so looking it up by [from] would post the group on the
         * sender's private channel and title it with the sender's name.
         */
        conversationId: Long = 0,
        /** The line this message arrived on; notification reply actions send
         *  back on it instead of the currently-selected SIM. -1 = unknown. */
        subId: Int = -1,
        /** Leave a card that is already up alone, also one posted meanwhile. */
        onlyIfMissing: Boolean = false
    ) {
        // Before any early return: Copy automatically also works while the chat
        // is open or notifications are off.
        autoCopyNewText(context, from, body, silentRepost)

        val app = context.applicationContext as com.redpantyhose.messages_minus.MessagesApplication
        val convoId = conversationId.takeIf { it > 0 }
            ?: app.repository.conversationIdForAddress(from)

        // Skip notification if user is already reading this conversation
        if (NotificationPolicy.skipForOpenThread(
                ForegroundTracker.isAppInForeground,
                ForegroundTracker.isConversationOpen(convoId)
            )
        ) return

        // create the channels before any early-return: notify() with an unknown
        // channel id is a silent no-op, so the first-ever post must have it ready
        ensureChannels(context)
        if (!canPost(context)) return

        val replyable = AddressIdentity.isReplyable(from)
        val contactName = app.repository.contactNameFor(from)
        val settings = app.repository.settings
        val channelId = messageChannelFor(app, context, convoId, from)
        // Turning a chat's channel off in Android is that chat's mute. The
        // platform drops the post itself, but the wake is ours to decide, so a
        // muted chat must not light the screen up either.
        val channelMuted =
            channelImportanceFor(context, channelId) == NotificationManager.IMPORTANCE_NONE
        // The app's own mute (#5) still posts, but silently and without a wake.
        val chatMuted = convoId?.let { app.repository.isConversationMutedBlocking(it) } == true

        // stable per-conversation id: hashCode collisions between different
        // senders would otherwise overwrite each other's PendingIntents and
        // dismiss the wrong notification on quick-reply
        val notifId = (convoId ?: from.hashCode().toLong()).toInt()
        val reqCode = notifId and 0x7FFFFFFF

        // App lock redacts too: the shade is exactly where a borrowed,
        // unlocked phone shows this content (widgets already treat it so).
        val privacyMode = app.repository.settings.hidesNotificationText

        val tapIntent = Intent(context, MainActivity::class.java)
        tapIntent.putExtra("open_conversation_address", from)
        // A group's address is only one member's, which opens their private chat.
        if (convoId != null && isGroup(app, convoId)) {
            tapIntent.putExtra(WidgetIntents.EXTRA_OPEN_CONVERSATION_ID, convoId)
        }
        tapIntent.identifier = "message-$notifId"
        tapIntent.setPackage(context.packageName)
        tapIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val tap = PendingIntent.getActivity(
            context, reqCode,
            tapIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        // The reply action must be backed by a MUTABLE PendingIntent (RemoteInput
        // is silently dropped otherwise on Android 15+), so the wrapped Intent
        // carries an explicit component + package. It is built with plain
        // statements in this method (no helper, no apply-block) and the notify()
        // sink is inlined below, so CodeQL's intra-procedural explicit-intent
        // sanitizer can see the whole flow.
        val replyData = Intent(context, QuickReplyReceiver::class.java)
        replyData.action = QuickReplyReceiver.ACTION_REPLY
        replyData.setPackage(context.packageName)
        replyData.putExtra(QuickReplyReceiver.EXTRA_ADDRESS, from)
        replyData.putExtra(QuickReplyReceiver.EXTRA_FROM, from)
        replyData.putExtra(QuickReplyReceiver.EXTRA_NOTIF_ID, notifId)
        convoId?.let { replyData.putExtra(QuickReplyReceiver.EXTRA_CONVERSATION_ID, it) }
        if (subId >= 0) replyData.putExtra(QuickReplyReceiver.EXTRA_SUBSCRIPTION_ID, subId)
        val replyIntent = PendingIntent.getBroadcast(
            context, reqCode,
            replyData,
            // The reply leaves on the line the newest message arrived on.
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        // The action labels are resolved from the app's own resources so they
        // follow the language picked in the app, not the system one (#452).
        val replyLabel = context.getString(R.string.notif_action_reply)
        val remoteInput = RemoteInput.Builder("quick_reply")
            .setLabel(replyLabel)
            .build()

        // Alphanumeric sender IDs cannot receive replies, so no reply action.
        val replyAction = if (replyable) {
            NotificationCompat.Action.Builder(
                R.drawable.ic_reply, replyLabel, replyIntent
            ).setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY)
                .addRemoteInput(remoteInput).build()
        } else {
            null
        }

        val markReadData = Intent(context, MarkReadReceiver::class.java)
        markReadData.action = MarkReadReceiver.ACTION_MARK_READ
        markReadData.setPackage(context.packageName)
        markReadData.putExtra(MarkReadReceiver.EXTRA_ADDRESS, from)
        markReadData.putExtra(MarkReadReceiver.EXTRA_NOTIF_ID, notifId)
        convoId?.let { markReadData.putExtra(MarkReadReceiver.EXTRA_CONVERSATION_ID, it) }
        val markReadIntent = PendingIntent.getBroadcast(
            context, reqCode + 1000,
            markReadData,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val markReadAction = NotificationCompat.Action.Builder(
            0, context.getString(R.string.notif_action_mark_read), markReadIntent
        ).build()

        val senderName = app.repository.contactNameFor(from) ?: from
        val groupName = convoId?.let { groupNameFor(app, it) }
        // The person's own picture in the panel and in the shortcut (#354
        // follow-up); privacy mode keeps the identity out of the shade's
        // large-icon slot as well.
        val avatar = if (privacyMode) null else ConversationAvatar.forAddress(context, from)
        val title = if (privacyMode) context.getString(R.string.notif_title_private) else groupName ?: senderName
        val incoming = NotificationLine(
            body, System.currentTimeMillis(), fromMe = false,
            isImage = imageUri != null, imageUri = imageUri, isAudio = audio,
            isContact = contact, isVideo = video, address = from
        )
        // An attachment on its own has no text; an empty text is what made the
        // whole notification blank.
        val text = if (privacyMode) context.getString(R.string.notif_body_private)
            else body.ifBlank { incoming.mediaLabel?.let { context.getString(it) } ?: body }

        // A conversation notification needs a published long-lived shortcut;
        // when one cannot be published (shortcut updates are rate limited) the
        // same notification still posts, just as an ordinary one.
        val shortcutConversationId = convoId?.takeIf {
            ConversationShortcut.shouldAttach(it, replyable)
        }
        val shortcutReady = !privacyMode && shortcutConversationId != null &&
            ConversationShortcut.ensureShortcut(
                context, shortcutConversationId,
                // One picture for the group, whoever wrote last.
                if (groupName == null) from
                else app.repository.addressForConversationBlocking(shortcutConversationId) ?: from,
                groupName ?: senderName
            )

        // The channel carries the selected tone; the platform plays the channel
        // sound. The per-notification sound is kept in sync so status dumps and
        // any channel-less fallback agree. Note: never setSilent(true) here —
        // it groups the notification under "silent", which suppresses the
        // heads-up popup; the receive-sound-off case is handled by the channel
        // playing the bundled silent clip instead. The boot re-post is the one
        // exception: hours can have passed since the message arrived, so it
        // must re-appear without alerting (the badge still reads the number).
        // A chat muted in the app (#5) is the other: silent is exactly its point.
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_message)
            .setContentTitle(title)
            .setContentText(text)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setSilent(silentRepost || chatMuted)
            // Launchers that render a count read this field, and aggregate it
            // across the app's live notifications.
            .setNumber(BadgePolicy.badgeCount(app.repository.unreadCountFor(convoId)))
            .setContentIntent(tap)
            .setStyle(
                groupedStyle(
                    context, app, convoId, from, senderName, groupName, incoming.copy(text = text),
                    privacyMode, senderIcon = avatar?.icon
                )
            )
        avatar?.let { builder.setLargeIcon(it.bitmap) }
        if (shortcutConversationId != null && shortcutReady) {
            try {
                builder.setShortcutId(ConversationShortcut.shortcutId(shortcutConversationId))
                builder.addPerson(
                    Person.Builder().setName(senderName).setKey(from).setImportant(true)
                        .setIcon(avatar?.icon)
                        .build()
                )
            } catch (e: Exception) {
                android.util.Log.w("ConversationShortcut", "attach conversation $shortcutConversationId: $e")
            }
        }
        if (convoId != null) {
            // Swiping the notification away is the user saying they are done
            // with it; the boot/update re-post must not bring it back.
            val dismiss = Intent(context, NotificationDismissReceiver::class.java)
                .setPackage(context.packageName)
                .putExtra(NotificationDismissReceiver.EXTRA_CONVERSATION_ID, convoId)
            builder.setDeleteIntent(
                PendingIntent.getBroadcast(
                    context,
                    reqCode + 3000,
                    dismiss,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
            )
        }

        // A heads-up popup is a peek: on a locked screen the panel stays asleep.
        // Only a full-screen intent is treated as a user-initiated wake, so this
        // is what turns the screen on. Privacy mode suppresses it because the
        // trampoline would otherwise surface content over the keyguard. A boot
        // re-post wakes nobody — the message is old news by then.
        if (!silentRepost && !channelMuted && !chatMuted && shouldWake(keyguardLocked(context))) {
            builder.setFullScreenIntent(fullScreenIntent(context, reqCode), true)
        }

        // OTP and Copy under the message (issues #1, #2): the code, or the
        // whole text, copied without opening the app. Both need the phone
        // unlocked, like the code on the lock screen.
        fun copyAction(value: String, whole: Boolean, label: String, offset: Int): NotificationCompat.Action {
            val copyData = Intent(context, CopyCodeReceiver::class.java)
            copyData.action = CopyCodeReceiver.ACTION_COPY_CODE
            copyData.setPackage(context.packageName)
            copyData.identifier = "$notifId-$offset"
            copyData.putExtra(CopyCodeReceiver.EXTRA_CODE, value)
            copyData.putExtra(CopyCodeReceiver.EXTRA_WHOLE_MESSAGE, whole)
            copyData.putExtra(CopyCodeReceiver.EXTRA_ADDRESS, from)
            copyData.putExtra(CopyCodeReceiver.EXTRA_NOTIF_ID, notifId)
            convoId?.let { copyData.putExtra(CopyCodeReceiver.EXTRA_CONVERSATION_ID, it) }
            val copyIntent = PendingIntent.getBroadcast(
                context, reqCode + offset,
                copyData,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            return NotificationCompat.Action.Builder(0, label, copyIntent)
                .setAuthenticationRequired(true).build()
        }
        val copyCodeAction = if (privacyMode) null else OtpNotificationPolicy.codeOf(text, PhoneNumberUtils.region(), app.repository.copyConfig())?.let { code ->
            copyAction(code, whole = false, label = context.getString(R.string.notif_action_copy_code, code), offset = 3000)
        }
        val copyMessageAction = if (privacyMode || body.isBlank()) null else
            copyAction(body, whole = true, label = context.getString(R.string.notif_action_copy), offset = 4000)

        NotificationActionPlan.actions(
            hasCode = copyCodeAction != null,
            canCopy = copyMessageAction != null,
            canReply = replyAction != null
        ).forEach { action ->
            when (action) {
                NotificationActionPlan.Action.COPY_CODE -> copyCodeAction?.let(builder::addAction)
                NotificationActionPlan.Action.COPY -> copyMessageAction?.let(builder::addAction)
                NotificationActionPlan.Action.REPLY -> replyAction?.let(builder::addAction)
                NotificationActionPlan.Action.MARK_READ -> builder.addAction(markReadAction)
            }
        }
        try {
            synchronized(postLock) {
                val nm = NotificationManagerCompat.from(context)
                if (onlyIfMissing && notifId in liveCards(context)) return
                nm.notify(notifId, builder.build())
            }
            postedIdentity[notifId] = contactIdentity(context, from)
        } catch (_: SecurityException) {
        }
    }

    /** A silent re-post must not replace the card of a message arriving at the same time. */
    private val postLock = Any()

    /** Ids of the message cards in the shade; scheduled and failed cards carry a tag. */
    private fun liveCards(context: Context): Set<Int> =
        NotificationManagerCompat.from(context).activeNotifications
            .filter { it.tag == null }.mapTo(HashSet()) { it.id }

    /** Puts an unread conversation's card back without alerting. */
    private fun repost(context: Context, row: Repository.UnreadForRepost, onlyIfMissing: Boolean = false) {
        show(
            context, row.address, row.snippet, silentRepost = true,
            conversationId = row.conversationId, subId = row.subId, onlyIfMissing = onlyIfMissing
        )
    }

    /**
     * Turning privacy mode or app lock on or off has to reach what the app
     * already posted: the live cards are drawn again under the new rule, and
     * the shortcuts, which carry names and pictures, go while text is hidden.
     */
    fun refreshForPrivacy(context: Context) {
        val app = context.applicationContext as com.redpantyhose.messages_minus.MessagesApplication
        if (canPost(context)) {
            val live = liveCards(context)
            app.repository.unreadForRepostBlocking()
                .filter { it.conversationId.toInt() in live }
                .forEach { repost(context, it) }
        }
        if (app.repository.settings.hidesNotificationText) {
            hideFailedNames(context)
            ConversationShortcut.removeAll(context)
        }
        ScheduledNotifications.sync(context)
    }

    /** Takes the recipient out of the "not delivered" cards already in the shade. */
    private fun hideFailedNames(context: Context) {
        if (!canPost(context)) return
        val manager = NotificationManagerCompat.from(context)
        manager.activeNotifications.filter { it.tag == "failed" }.forEach { card ->
            val hidden = NotificationCompat.Builder(context, card.notification)
                .setContentText(context.getString(R.string.notif_send_fail_private))
                .setSilent(true)
                .build()
            try {
                manager.notify(card.tag, card.id, hidden)
            } catch (_: SecurityException) {
            }
        }
    }

    /** The contact name and picture each live card was posted with, by notification id. */
    private val postedIdentity = java.util.concurrent.ConcurrentHashMap<Int, String>()

    /** Name and picture of [address]'s contact, as one comparable string. */
    private fun contactIdentity(context: Context, address: String): String {
        val app = context.applicationContext as com.redpantyhose.messages_minus.MessagesApplication
        val photo = runCatching {
            ContactLookup.photoFor(context, address)
        }.getOrNull()
        return listOf(app.repository.contactNameFor(address).orEmpty(), photo?.first.orEmpty(), photo?.second?.toString().orEmpty())
            .joinToString("|")
    }

    /** Re-posts, silently, the live cards whose contact name or picture changed. */
    private fun repostChangedContacts(context: Context) {
        val app = context.applicationContext as com.redpantyhose.messages_minus.MessagesApplication
        if (!canPost(context)) return
        val live = liveCards(context)
        for (row in app.repository.unreadForRepostBlocking()) {
            val id = row.conversationId.toInt()
            if (!BadgePolicy.shouldRepostForContact(id in live, postedIdentity[id], contactIdentity(context, row.address))) continue
            repost(context, row)
        }
    }

    /** Re-materialise the notifications unread conversations should have.
     *
     *  The launcher badge is the sum of the numbers on the app's live
     *  notifications, so a conversation with unread messages and no card does
     *  not count: a boot or an update wipes the shade (#345), and a restore
     *  brings back threads that never had a card here at all. [onlyMissing] is
     *  the app-start pass, which posts only what the shade lost. [show]'s own
     *  guards still decide: blocked senders and POST_NOTIFICATIONS opt out, and
     *  a chat whose channel the user turned off in Android is dropped by the
     *  platform at notify(). */
    fun repostUnread(context: Context, onlyMissing: Boolean = false) {
        val app = context.applicationContext as com.redpantyhose.messages_minus.MessagesApplication
        val settings = app.repository.settings
        if (!canPost(context)) return
        // Cards that are already live need no repost on the app-start pass; the
        // boot/update call has none, so it posts every one of them.
        val live = liveCards(context)
        for (row in app.repository.unreadForRepostBlocking()) {
            if (!BadgePolicy.shouldRepost(
                    unread = row.unread,
                    liveNotification = row.conversationId.toInt() in live,
                    clearedUpTo = settings.notifClearedUpTo(row.conversationId),
                    newest = row.newest,
                    onlyMissing = onlyMissing
                )
            ) continue
            repost(context, row, onlyIfMissing = onlyMissing)
        }
    }

    /**
     * A contact edit — a new picture or a new name — has to reach the things
     * the app already drew: the avatar cache holds a built icon for ten
     * minutes, a published conversation shortcut keeps the icon it was first
     * published with, and the shade's notification keeps the large icon it was
     * posted with. Redrawing all three is what makes the notification follow
     * the contact instead of showing the previous image (#441).
     */
    fun refreshContactAvatars(context: Context) {
        ConversationAvatar.invalidate()
        val app = context.applicationContext as com.redpantyhose.messages_minus.MessagesApplication
        val ids = ConversationShortcut.publishedShortcutIds(context)
            .mapNotNull { it.removePrefix("conversation_").toLongOrNull() }
        Thread({
            for (id in ids) {
                val address = app.repository.addressForConversationBlocking(id) ?: continue
                val name = groupNameFor(app, id) ?: app.repository.contactNameFor(address) ?: address
                ConversationShortcut.ensureShortcut(context, id, address, name)
            }
            // Silent: the pictures change, the messages they announce do not.
            // Only cards whose contact actually changed are posted again.
            repostChangedContacts(context)
        }, "contact-avatar-refresh").start()
    }

    /**
     * Whether an incoming message should carry a full-screen intent and wake
     * the device. Pure so it can be unit-tested without a device.
     */
    internal fun shouldWake(keyguardLocked: Boolean): Boolean = keyguardLocked

    private fun keyguardLocked(context: Context): Boolean =
        context.getSystemService(android.app.KeyguardManager::class.java)
            ?.isKeyguardLocked == true

    /**
     * Target for the full-screen intent. A dedicated trampoline rather than
     * MainActivity: the platform FSI policy requires the activity not be the
     * app's primary launch target, and a real lock screen takeover is not the
     * same as cold-launching the app.
     */
    private fun fullScreenIntent(context: Context, reqCode: Int): PendingIntent {
        val data = Intent(context, FullScreenSmsActivity::class.java)
        data.action = FullScreenSmsActivity.ACTION_SHOW
        data.setPackage(context.packageName)
        return PendingIntent.getActivity(context, reqCode + 3000, data, PendingIntent.FLAG_IMMUTABLE)
    }

    /** Posted when an outgoing SMS/MMS fails to hand off to the radio. */
    fun showSendFailed(context: Context, to: String, conversationId: Long) {
        ensureChannels(context)
        if (!canPost(context)) return

        val app = context.applicationContext as com.redpantyhose.messages_minus.MessagesApplication
        // A failure follows the same rule as the chat's messages: its own
        // channel when the user enabled one, else the category channel.
        val target = app.repository.conversationChannelTargetBlocking(conversationId)
        val category = target?.let { categoryFor(it) }
            ?: NotificationCategory.resolve(
                isGroup = false,
                knownContact = app.repository.contactNameFor(to) != null,
                replyable = AddressIdentity.isReplyable(to)
            )
        val channelId = channelIdFor(
            category,
            conversationId,
            conversationChannelExists(context, conversationId)
        )
        val failId = conversationId.toInt()

        // "failed" tag decouples failure notifications from incoming-message ids
        val tapIntent = Intent(context, MainActivity::class.java)
        tapIntent.putExtra("open_conversation_address", to)
        tapIntent.putExtra(WidgetIntents.EXTRA_OPEN_CONVERSATION_ID, conversationId)
        tapIntent.identifier = "failed-$failId"
        tapIntent.setPackage(context.packageName)
        tapIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        tapIntent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val tap = PendingIntent.getActivity(
            context, failId and 0x7FFFFFFF,
            tapIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val privacyMode = app.repository.settings.hidesNotificationText
        val failText = if (privacyMode) context.getString(R.string.notif_send_fail_private)
            else context.getString(
                R.string.notif_send_fail,
                target?.takeIf { it.recipients > 1 }?.groupTitle?.ifBlank { null } ?: to
            )

        val notif = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_message)
            .setContentTitle(context.getString(R.string.notif_not_delivered))
            .setContentText(failText)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setContentIntent(tap)
            .build()

        try {
            NotificationManagerCompat.from(context).notify("failed", failId, notif)
        } catch (_: SecurityException) {
        }
    }

    /**
     * Drops every notification the app is showing. "Mark all as read" needs
     * this: the messages it just read still had live notifications, so the
     * shade kept claiming unread messages that no longer existed.
     */
    fun cancelAll(context: Context) {
        NotificationManagerCompat.from(context).cancelAll()
    }

    fun clearConversationNotification(
        context: Context,
        conversationId: Long?,
        address: String? = null
    ) {
        val ids = BadgePolicy.idsToDismiss(conversationId, address?.hashCode()) ?: return
        val nm = NotificationManagerCompat.from(context)
        nm.cancel(ids.first)
        nm.cancel("failed", ids.second)
    }

    /** A sender moving to Blocked must drop out of the launcher badge:
     *  the badge sums the numbers of the app's live notifications, and this
     *  sender's notification keeps its unread number until it is cancelled —
     *  the messages it covered stay unread in the blocked folder, and the
     *  ones that follow a block are never posted to replace it (#345). */
    fun clearBlockedConversationNotifications(
        context: Context,
        conversationIds: List<Long>,
        address: String
    ) {
        val nm = NotificationManagerCompat.from(context)
        for (id in BadgePolicy.idsToDismissOnBlock(conversationIds, address)) {
            nm.cancel(id)
            nm.cancel("failed", id)
        }
    }

    fun playSentSound(context: Context, source: String = "sms") = playSound(context, source)

    private fun playSound(context: Context, source: String) {
        Log.i("SentSound", "played source=$source")
        try {
            val uri = Uri.parse("android.resource://${context.packageName}/${R.raw.notification_sound}")
            val mp = android.media.MediaPlayer()
            mp.setDataSource(context, uri)
            mp.setAudioAttributes(
                android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            mp.setOnCompletionListener { it.release() }
            mp.prepareAsync()
            mp.setOnPreparedListener { it.start() }
        } catch (_: Exception) {
        }
    }
}

/**
 * Pure per-part outcome accounting for one multipart SMS.
 *
 * `sendMultipartTextMessage` takes one sent PendingIntent per part and fires
 * each as that part's handoff settles, so the first callback says nothing
 * about the rest: settling the row on part 1 marked a 3-part text "sent"
 * (and wrote the system Sent box) while part 3 was still failing. The masks
 * here record each part once — a duplicate callback for a part already
 * reported cannot double-count — and an outcome is terminal only when every
 * expected part has reported.
 */
internal object MultipartAggregation {

    enum class Event {
        SENT_OK, SENT_TRANSIENT, SENT_PERMANENT,
        DELIVERED_OK, DELIVERED_TRANSIENT, DELIVERED_PERMANENT
    }

    enum class Outcome { PENDING, ALL_OK, PERMANENT_FAILURE, TRANSIENT_FAILURE, MIXED_FAILURE }

    data class State(
        val expectedParts: Int = 1,
        val expectDelivered: Boolean = false,
        val sentOkMask: Long = 0L,
        val sentTransientMask: Long = 0L,
        val sentPermanentMask: Long = 0L,
        val deliveredOkMask: Long = 0L,
        val deliveredTransientMask: Long = 0L,
        val deliveredPermanentMask: Long = 0L
    ) {
        val sentOk: Int get() = sentOkMask.countOneBits()
        val sentTransient: Int get() = sentTransientMask.countOneBits()
        val sentPermanent: Int get() = sentPermanentMask.countOneBits()
        val deliveredOk: Int get() = deliveredOkMask.countOneBits()
        val deliveredTransient: Int get() = deliveredTransientMask.countOneBits()
        val deliveredPermanent: Int get() = deliveredPermanentMask.countOneBits()
        val sentReported: Int get() = sentOk + sentTransient + sentPermanent
        val deliveredReported: Int get() = deliveredOk + deliveredTransient + deliveredPermanent
    }

    fun record(state: State, event: Event, partIndex: Int): State {
        if (partIndex !in 0 until state.expectedParts || partIndex >= 63) return state
        val bit = 1L shl partIndex
        return when (event) {
            Event.SENT_OK ->
                if (state.sentReportedMask() and bit != 0L) state
                else state.copy(sentOkMask = state.sentOkMask or bit)
            Event.SENT_TRANSIENT ->
                if (state.sentReportedMask() and bit != 0L) state
                else state.copy(sentTransientMask = state.sentTransientMask or bit)
            Event.SENT_PERMANENT ->
                if (state.sentReportedMask() and bit != 0L) state
                else state.copy(sentPermanentMask = state.sentPermanentMask or bit)
            Event.DELIVERED_OK ->
                if (state.deliveredReportedMask() and bit != 0L) state
                else state.copy(deliveredOkMask = state.deliveredOkMask or bit)
            Event.DELIVERED_TRANSIENT ->
                if (state.deliveredReportedMask() and bit != 0L) state
                else state.copy(deliveredTransientMask = state.deliveredTransientMask or bit)
            Event.DELIVERED_PERMANENT ->
                if (state.deliveredReportedMask() and bit != 0L) state
                else state.copy(deliveredPermanentMask = state.deliveredPermanentMask or bit)
        }
    }

    fun sentOutcome(state: State): Outcome = outcome(
        state.sentReported, state.expectedParts,
        state.sentOk, state.sentTransient, state.sentPermanent
    )

    fun deliveredOutcome(state: State): Outcome = outcome(
        state.deliveredReported, state.expectedParts,
        state.deliveredOk, state.deliveredTransient, state.deliveredPermanent
    )

    private fun outcome(reported: Int, expected: Int, ok: Int, transient: Int, permanent: Int): Outcome =
        when {
            reported < expected -> Outcome.PENDING
            permanent > 0 -> Outcome.PERMANENT_FAILURE
            transient == 0 -> Outcome.ALL_OK
            ok == 0 -> Outcome.TRANSIENT_FAILURE
            else -> Outcome.MIXED_FAILURE
        }

    private fun State.sentReportedMask(): Long =
        sentOkMask or sentTransientMask or sentPermanentMask

    private fun State.deliveredReportedMask(): Long =
        deliveredOkMask or deliveredTransientMask or deliveredPermanentMask

    fun requestCode(messageId: Long, partIndex: Int, delivered: Boolean): Int {
        val bucket = (messageId % 10_000_000L).toInt().coerceAtLeast(0)
        return bucket * 64 + partIndex.coerceIn(0, 31) * 2 + if (delivered) 1 else 0
    }

    /** PendingIntent equality ignores extras, so the uri has to name the part and
     *  the recipient: without the recipient, the members of a group shared one intent. */
    fun partDataUri(messageId: Long, destination: String, partIndex: Int, delivered: Boolean): String =
        "messages-sms-part://$messageId/$partIndex/${if (delivered) "delivered" else "sent"}/" +
            java.net.URLEncoder.encode(destination, "UTF-8")
}

/**
 * What one stored message sent to several people amounts to. It is settled once
 * everyone's hand-off has reported, so the first answer cannot decide for the rest.
 */
internal object SendSettlement {
    /** The recipients whose every part went out and was not reported lost. */
    fun reached(states: Map<String, MultipartAggregation.State>): Set<String> = states.filterValues {
        MultipartAggregation.sentOutcome(it) == MultipartAggregation.Outcome.ALL_OK && it.deliveredPermanent == 0
    }.keys

    /** Whom a new attempt goes to: only those missing it, or everyone when that is nobody. */
    fun toSend(everyone: List<String>, reached: Set<String>): List<String> =
        everyone.filterNot { it in reached }.ifEmpty { everyone }

    fun sent(states: Collection<MultipartAggregation.State>): MultipartAggregation.Outcome {
        val outcomes = states.map(MultipartAggregation::sentOutcome)
        return when {
            MultipartAggregation.Outcome.PENDING in outcomes -> MultipartAggregation.Outcome.PENDING
            else -> outcomes.distinct().singleOrNull() ?: MultipartAggregation.Outcome.MIXED_FAILURE
        }
    }

    fun delivered(states: Collection<MultipartAggregation.State>): MultipartAggregation.Outcome {
        val outcomes = states.map(MultipartAggregation::deliveredOutcome)
        return when {
            MultipartAggregation.Outcome.PERMANENT_FAILURE in outcomes -> MultipartAggregation.Outcome.PERMANENT_FAILURE
            MultipartAggregation.Outcome.PENDING in outcomes -> MultipartAggregation.Outcome.PENDING
            else -> outcomes.distinct().singleOrNull() ?: MultipartAggregation.Outcome.MIXED_FAILURE
        }
    }
}

/**
 * Persists [MultipartAggregation.State] per (message, destination), on disk
 * before the hand-off and committed on every part report — the radio answers
 * after this process may be gone, the same reason `MmsPendingSends` commits.
 * The destination is part of the key because a group text is one stored row
 * handed off once per recipient under the same message id; keying on the id
 * alone let the second recipient's `remember` wipe the first's counts and
 * its callbacks settle the second's send.
 */
internal object SmsPendingSends {
    private const val PREFS = "sms_pending_sends"

    /** A delivery report can stay out for good; its entry must not. */
    private val KEEP_MS = java.util.concurrent.TimeUnit.DAYS.toMillis(7)

    /** [all] holds every recipient of the message; [changed] is false for a repeated report. */
    data class Recorded(
        val state: MultipartAggregation.State,
        val all: List<MultipartAggregation.State>,
        val changed: Boolean
    )

    fun keyFor(messageId: Long, address: String): String = "m$messageId:$address"

    /** The entries to drop before [messageId] is sent: its own from an earlier attempt, and expired ones. */
    fun staleKeys(
        started: Map<String, Long>, messageId: Long, now: Long, keep: Collection<String> = emptyList()
    ): Set<String> {
        val kept = keep.map { keyFor(messageId, it) }
        return started.filter { (key, at) ->
            key !in kept && (key.startsWith("m$messageId:") || now - at > KEEP_MS)
        }.keys
    }

    /** Who got [messageId] in the attempt that is still on record. */
    @Synchronized
    fun reached(context: Context, messageId: Long): Set<String> {
        val prefix = keyFor(messageId, "")
        return SendSettlement.reached(
            prefs(context).all.keys.filter { it.startsWith(prefix) && it.endsWith(".expected") }
                .map { it.removeSuffix(".expected") }
                .mapNotNull { key -> load(context, key)?.let { key.removePrefix(prefix) to it } }
                .toMap()
        )
    }

    /** Registers every recipient before the first hand-off, so an early report cannot settle the message alone. */
    @Synchronized
    fun begin(
        context: Context, messageId: Long, partsByDestination: Map<String, Int>, expectDelivered: Boolean,
        keep: Collection<String> = emptyList()
    ) {
        val prefs = prefs(context)
        val now = System.currentTimeMillis()
        val started = prefs.all.keys.filter { it.endsWith(".expected") }.map { it.removeSuffix(".expected") }
            .associateWith { prefs.getLong("$it.at", 0L) }
        staleKeys(started, messageId, now, keep).forEach { remove(context, it) }
        partsByDestination.forEach { (destination, parts) ->
            val key = keyFor(messageId, destination)
            save(context, key, MultipartAggregation.State(parts.coerceAtLeast(1), expectDelivered))
            prefs.edit().putLong("$key.at", now).commit()
        }
    }

    private fun load(context: Context, key: String): MultipartAggregation.State? {
        val p = prefs(context)
        if (!p.contains("$key.expected")) return null
        return MultipartAggregation.State(
            expectedParts = p.getInt("$key.expected", 1).coerceAtLeast(1),
            expectDelivered = p.getBoolean("$key.expect_delivered", false),
            sentOkMask = p.getLong("$key.s_ok", 0L),
            sentTransientMask = p.getLong("$key.s_tr", 0L),
            sentPermanentMask = p.getLong("$key.s_pe", 0L),
            deliveredOkMask = p.getLong("$key.d_ok", 0L),
            deliveredTransientMask = p.getLong("$key.d_tr", 0L),
            deliveredPermanentMask = p.getLong("$key.d_pe", 0L)
        )
    }

    /** Records one part report, synthesizing the state from the intent's
     *  extras when the persisted entry is gone (a cleared store midway). */
    @Synchronized
    fun record(
        context: Context,
        messageId: Long,
        destination: String,
        event: MultipartAggregation.Event,
        partIndex: Int,
        expectedPartsFallback: Int = 1,
        expectDeliveredFallback: Boolean = false
    ): Recorded {
        val key = keyFor(messageId, destination)
        val stored = load(context, key)
        val current = stored ?: MultipartAggregation.State(
            expectedParts = expectedPartsFallback.coerceAtLeast(1),
            expectDelivered = expectDeliveredFallback
        )
        val next = MultipartAggregation.record(current, event, partIndex)
        if (stored == null) {
            prefs(context).edit().putLong("$key.at", System.currentTimeMillis()).commit()
        }
        save(context, key, next)
        val all = prefs(context).all.keys
            .filter { it.startsWith("m$messageId:") && it.endsWith(".expected") }
            .mapNotNull { load(context, it.removeSuffix(".expected")) }
        return Recorded(next, all, changed = next != current)
    }

    /** Drops one recipient, or the whole message when [destination] is null. */
    @Synchronized
    fun clear(context: Context, messageId: Long, destination: String? = null) {
        if (destination != null) return remove(context, keyFor(messageId, destination))
        prefs(context).all.keys
            .filter { it.startsWith("m$messageId:") && it.endsWith(".expected") }
            .forEach { remove(context, it.removeSuffix(".expected")) }
    }

    private fun remove(context: Context, key: String) {
        val editor = prefs(context).edit()
        FIELDS.forEach { editor.remove("$key.$it") }
        editor.commit()
    }

    private fun save(context: Context, key: String, state: MultipartAggregation.State) {
        prefs(context).edit()
            .putInt("$key.expected", state.expectedParts)
            .putBoolean("$key.expect_delivered", state.expectDelivered)
            .putLong("$key.s_ok", state.sentOkMask)
            .putLong("$key.s_tr", state.sentTransientMask)
            .putLong("$key.s_pe", state.sentPermanentMask)
            .putLong("$key.d_ok", state.deliveredOkMask)
            .putLong("$key.d_tr", state.deliveredTransientMask)
            .putLong("$key.d_pe", state.deliveredPermanentMask)
            .commit()
    }

    private val FIELDS = listOf(
        "expected", "expect_delivered", "at", "s_ok", "s_tr", "s_pe", "d_ok", "d_tr", "d_pe"
    )

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

object SmsSender {

    /** Any non-positive id (the -1 default sentinel, a legacy 0) means the
     *  system-default SIM; subscription ids themselves are positive. */
    internal fun normalizeSubscriptionId(subscriptionId: Int): Int =
        if (subscriptionId > 0) subscriptionId else -1

    internal fun manager(context: Context, subscriptionId: Int): android.telephony.SmsManager {
        val sm = context.getSystemService(android.telephony.SmsManager::class.java)
        val normalized = normalizeSubscriptionId(subscriptionId)
        if (normalized == -1) return sm
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            sm.createForSubscriptionId(normalized)
        } else {
            legacyManagerForSubscription(normalized)
        }
    }

    // getSmsManagerForSubscriptionId is the only per-SIM API on 29-30 and is
    // deprecated on S+; reflect to avoid compiling against the deprecated call.
    private fun legacyManagerForSubscription(subscriptionId: Int): android.telephony.SmsManager =
        android.telephony.SmsManager::class.java
            .getMethod("getSmsManagerForSubscriptionId", Int::class.javaPrimitiveType)
            .invoke(null, subscriptionId) as android.telephony.SmsManager

    /**
     * Sends one stored text to each of [addresses]. True when at least one
     * hand-off was accepted; SmsStatusReceiver settles the row from there.
     *
     * A multipart body gets one PendingIntent per part and recipient, and the
     * expected counts are persisted ([SmsPendingSends]) before the first
     * hand-off, so the row settles only when every one has reported.
     *
     * With [onlyUnreached], as on Retry, whoever got the earlier attempt is left out.
     */
    fun sendToEach(
        context: Context,
        messageId: Long,
        addresses: List<String>,
        body: String,
        subscriptionId: Int = -1,
        wantDeliveryReport: Boolean = false,
        onlyUnreached: Boolean = false
    ): Boolean {
        val everyone = addresses.map(::normalizeAddress).distinct()
        val reached = if (onlyUnreached) SmsPendingSends.reached(context, messageId) else emptySet()
        val destinations = SendSettlement.toSend(everyone, reached)
        val sm: android.telephony.SmsManager
        val parts: List<String>
        try {
            sm = manager(context, subscriptionId)
            parts = sm.divideMessage(body).ifEmpty { listOf(body) }
        } catch (e: Exception) {
            Log.w("SmsSend", "hand-off refused for message $messageId", e)
            return false
        }
        SmsPendingSends.begin(
            context, messageId, destinations.associateWith { parts.size }, wantDeliveryReport,
            keep = everyone - destinations.toSet()
        )
        return destinations.map { send(context, sm, messageId, it, parts, wantDeliveryReport) }.any { it }
    }

    private fun send(
        context: Context,
        sm: android.telephony.SmsManager,
        messageId: Long,
        dest: String,
        parts: List<String>,
        wantDeliveryReport: Boolean
    ): Boolean = try {
        fun partIntent(delivered: Boolean, partIndex: Int): PendingIntent {
            val action = if (delivered) {
                SmsStatusReceiver.ACTION_SMS_DELIVERED
            } else {
                SmsStatusReceiver.ACTION_SMS_SENT
            }
            val intent = Intent(action)
            intent.setPackage(context.packageName)
            intent.setComponent(
                android.content.ComponentName(context, SmsStatusReceiver::class.java)
            )
            intent.data = Uri.parse(
                MultipartAggregation.partDataUri(messageId, dest, partIndex, delivered)
            )
            intent.putExtra(SmsStatusReceiver.EXTRA_MESSAGE_ID, messageId)
            intent.putExtra(SmsStatusReceiver.EXTRA_DEST_ADDRESS, dest)
            intent.putExtra(SmsStatusReceiver.EXTRA_EXPECTED_PARTS, parts.size)
            intent.putExtra(SmsStatusReceiver.EXTRA_PART_INDEX, partIndex)
            return PendingIntent.getBroadcast(
                context,
                MultipartAggregation.requestCode(messageId, partIndex, delivered),
                intent,
                // Android adds the delivery report itself as extras, which an
                // immutable intent drops: every report then read as delivered.
                if (delivered) PendingIntent.FLAG_MUTABLE else PendingIntent.FLAG_IMMUTABLE
            )
        }

        if (parts.size <= 1) {
            sm.sendTextMessage(
                dest, null, parts.first(),
                partIntent(delivered = false, partIndex = 0),
                if (wantDeliveryReport) partIntent(delivered = true, partIndex = 0) else null
            )
        } else {
            val sentIntents = ArrayList<PendingIntent>(parts.size)
            val deliveredIntents = if (wantDeliveryReport) {
                ArrayList<PendingIntent>(parts.size)
            } else {
                null
            }
            parts.indices.forEach { index ->
                sentIntents.add(partIntent(delivered = false, partIndex = index))
                deliveredIntents?.add(partIntent(delivered = true, partIndex = index))
            }
            sm.sendMultipartTextMessage(dest, null, ArrayList(parts), sentIntents, deliveredIntents)
        }
        true
    } catch (e: Exception) {
        SmsPendingSends.clear(context, messageId, dest)
        Log.w("SmsSend", "hand-off refused for message $messageId", e)
        false
    }

    /**
     * A one-off SMS with no stored row and no status callback, for the reaction
     * fallback (issue #188): the recipient should see a plain text, but the
     * sending side must not show it as a message in its own chat.
     */
    fun sendRaw(
        context: Context,
        address: String,
        body: String,
        subscriptionId: Int = -1
    ): Boolean = try {
        val sm = manager(context, subscriptionId)
        val dest = normalizeAddress(address)
        val parts = sm.divideMessage(body)
        if (parts.size <= 1) {
            sm.sendTextMessage(dest, null, body, null, null)
        } else {
            sm.sendMultipartTextMessage(dest, null, parts, null, null)
        }
        true
    } catch (e: Exception) {
        Log.w("SmsSend", "raw hand-off refused", e)
        false
    }

    /** Strips formatting from a stored phone address; keeps digits and a
     *  leading '+'. Non-numeric (alphanumeric sender ID) addresses are returned
     *  trimmed rather than reduced to their digits (issue #207). */
    private fun normalizeAddress(address: String): String {
        val digits = address.filter { it.isDigit() }
        if (digits.isEmpty() || address.any { it.isLetter() }) return address.trim()
        return if (address.trimStart().startsWith("+")) "+$digits" else digits
    }

    /** Whether a text to [recipients] people leaves as one group MMS ([GroupTextRoute]). */
    fun sendsAsGroupMms(context: Context, recipients: Int, subscriptionId: Int): Boolean = runCatching {
        GroupTextRoute.asMms(
            recipients,
            MmsFacade.profiles(context).of(normalizeSubscriptionId(subscriptionId)).groupMmsEnabled(),
            SimMmsProbe.canSendMms(context, subscriptionId)
        )
    }.getOrDefault(false)

    /**
     * Sends attachments as one MMS through the `:mms` stack (see [MmsSender]).
     *
     * The stack fits every attachment to the carrier, builds one PDU, writes the
     * outbox row and hands it over; SmsStatusReceiver settles the app rows when
     * the platform reports the result. [messageIds] and [media] are in the same
     * order — the ith row is the ith attachment.
     */
    fun sendMms(
        context: Context,
        messageIds: List<Long>,
        addresses: List<String>,
        media: List<Uri>,
        subscriptionId: Int = -1,
        caption: String = "",
        mimeTypes: List<String?> = emptyList()
    ): Boolean {
        val mimes = media.mapIndexed { index, uri ->
            MmsSupport.canonicalMime(
                mimeTypes.getOrNull(index)
                    ?: MmsSupport.defaultAttachmentMime(
                        context.contentResolver.getType(uri), uri.toString()
                    )
            )
        }
        return MmsSender.send(
            context, messageIds, addresses, media, mimes, caption,
            normalizeSubscriptionId(subscriptionId)
        )
    }

}

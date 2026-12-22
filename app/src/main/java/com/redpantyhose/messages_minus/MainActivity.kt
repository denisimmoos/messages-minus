package com.redpantyhose.messages_minus

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.setValue
import android.app.Application
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.app.role.RoleManager
import kotlinx.coroutines.withContext
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricPrompt
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.redpantyhose.messages_minus.data.AddressIdentity
import com.redpantyhose.messages_minus.data.Conversation
import com.redpantyhose.messages_minus.data.SimSelection
import com.redpantyhose.messages_minus.sms.SimMmsProbe
import com.redpantyhose.messages_minus.ui.DevTools
import com.redpantyhose.messages_minus.ui.theme.Motion
import com.redpantyhose.messages_minus.R
import androidx.compose.ui.res.stringResource
import com.redpantyhose.messages_minus.data.DownloadsStore
import com.redpantyhose.messages_minus.data.MmsSupport
import com.redpantyhose.messages_minus.data.TrashedMessage
import com.redpantyhose.messages_minus.data.HiddenMessageCounts
import com.redpantyhose.messages_minus.data.Message
import com.redpantyhose.messages_minus.data.Repository
import com.redpantyhose.messages_minus.sms.ConversationSender
import com.redpantyhose.messages_minus.sms.NotificationHelper
import com.redpantyhose.messages_minus.data.ForwardPlan
import com.redpantyhose.messages_minus.sms.MessageResend
import com.redpantyhose.messages_minus.sms.SmsSender
import com.redpantyhose.messages_minus.share.ShareRoute
import com.redpantyhose.messages_minus.share.ShareText
import com.redpantyhose.messages_minus.ui.ChatScreen
import com.redpantyhose.messages_minus.ui.ConversationsScreen
import com.redpantyhose.messages_minus.ui.AddPeopleScreen
import com.redpantyhose.messages_minus.ui.ContactDetailsScreen
import com.redpantyhose.messages_minus.ui.NotificationSettingsScreen
import com.redpantyhose.messages_minus.ui.AutoDeleteSettingsScreen
import com.redpantyhose.messages_minus.ui.InboxSettingsScreen
import com.redpantyhose.messages_minus.ui.ScheduledMessagesScreen
import com.redpantyhose.messages_minus.ui.NewChatScreen
import com.redpantyhose.messages_minus.ui.GroupNameScreen
import com.redpantyhose.messages_minus.ui.NewGroupScreen
import com.redpantyhose.messages_minus.ui.AboutScreen
import com.redpantyhose.messages_minus.ui.SettingsScreen
import com.redpantyhose.messages_minus.ui.AdvancedSettingsScreen
import com.redpantyhose.messages_minus.ui.MmsSupportScreen
import com.redpantyhose.messages_minus.ui.SpamBlockedScreen
import com.redpantyhose.messages_minus.ui.TrashScreen
import com.redpantyhose.messages_minus.ui.TransferLogScreen
import com.redpantyhose.messages_minus.ui.isPhoneNumber
import com.redpantyhose.messages_minus.ui.theme.MessagesTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineExceptionHandler
import com.redpantyhose.messages_minus.crash.CrashReportFormatter
import com.redpantyhose.messages_minus.crash.CrashReporter
import com.redpantyhose.messages_minus.crash.CrashReportStore
import com.redpantyhose.messages_minus.crash.CrashReportDialog
import com.redpantyhose.messages_minus.data.AppLockGate
import com.redpantyhose.messages_minus.data.BackupFormat
import com.redpantyhose.messages_minus.data.BlockedNumber
import com.redpantyhose.messages_minus.data.CopySettings
import com.redpantyhose.messages_minus.data.CopyType
import com.redpantyhose.messages_minus.data.DatabaseCompatibility
import com.redpantyhose.messages_minus.data.EnterpriseContacts
import com.redpantyhose.messages_minus.data.GroupAvatarStore
import com.redpantyhose.messages_minus.data.ImportMode
import com.redpantyhose.messages_minus.data.LaunchPermissions
import com.redpantyhose.messages_minus.data.LockSession
import com.redpantyhose.messages_minus.data.MmsConfig
import com.redpantyhose.messages_minus.data.MmsProviderReader
import com.redpantyhose.messages_minus.data.OtpRule
import com.redpantyhose.messages_minus.data.PermissionStatus
import com.redpantyhose.messages_minus.data.ScheduledMessage
import com.redpantyhose.messages_minus.data.SenderCleanupRule
import com.redpantyhose.messages_minus.data.SensitiveClipboard
import com.redpantyhose.messages_minus.data.SimCards
import com.redpantyhose.messages_minus.data.SpamMode
import com.redpantyhose.messages_minus.data.TransferEntry
import com.redpantyhose.messages_minus.data.TransferLogStore
import com.redpantyhose.messages_minus.data.TransferRetry
import com.redpantyhose.messages_minus.diagnostics.DiagnosticsReport
import com.redpantyhose.messages_minus.diagnostics.DisplayModeInfo
import com.redpantyhose.messages_minus.diagnostics.DisplayModeSelector
import com.redpantyhose.messages_minus.diagnostics.MmsDetails
import com.redpantyhose.messages_minus.sms.DefaultSmsCheck
import com.redpantyhose.messages_minus.sms.DeferredMms
import com.redpantyhose.messages_minus.sms.DelayedSends
import com.redpantyhose.messages_minus.sms.ForegroundTracker
import com.redpantyhose.messages_minus.sms.MmsDownloadProbe
import com.redpantyhose.messages_minus.sms.MmsDownloader
import com.redpantyhose.messages_minus.sms.MmsFacade
import com.redpantyhose.messages_minus.sms.ScheduledMessageSender
import com.redpantyhose.messages_minus.sms.ScheduledNotifications
import com.redpantyhose.messages_minus.ui.AppLockVerdict
import com.redpantyhose.messages_minus.ui.ArchiveInboundChoiceDialog
import com.redpantyhose.messages_minus.ui.Contact
import com.redpantyhose.messages_minus.ui.ContactRoster
import com.redpantyhose.messages_minus.ui.ContactRow
import com.redpantyhose.messages_minus.ui.ContainerTransform
import com.redpantyhose.messages_minus.ui.DialogText
import com.redpantyhose.messages_minus.ui.ImeGuard
import com.redpantyhose.messages_minus.ui.ListRowSpread
import com.redpantyhose.messages_minus.ui.LocalContainerProgress
import com.redpantyhose.messages_minus.ui.LocalListRowSpread
import com.redpantyhose.messages_minus.ui.NewerDataDialog
import com.redpantyhose.messages_minus.ui.PendingAttachments
import com.redpantyhose.messages_minus.ui.PermissionSetupRoute
import com.redpantyhose.messages_minus.ui.PermissionsSettingsScreen
import com.redpantyhose.messages_minus.ui.ScrollReset
import com.redpantyhose.messages_minus.ui.SingleFlight
import com.redpantyhose.messages_minus.ui.directionalStyle
import com.redpantyhose.messages_minus.ui.theme.LocalReduceMotion
import com.redpantyhose.messages_minus.ui.verifyForAppUnlock
import com.redpantyhose.messages_minus.widget.WidgetIntents
import com.redpantyhose.messages_minus.widget.WidgetProbe
import com.redpantyhose.messages_minus.widget.WidgetRoute
import kotlinx.coroutines.cancel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import androidx.lifecycle.lifecycleScope

/** How long a Contacts change waits before the picker's list is re-read. */
private const val CONTACT_RELOAD_DEBOUNCE_MS = 500L

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val repo: Repository = (app as MessagesApplication).repository
    val settings = repo.settings

    /** What waits in the composers; see [PendingAttachments]. */
    internal val attachments: PendingAttachments<Uri> = (app as MessagesApplication).attachments

    /** Chats left with nothing but waiting pictures, which end with the process. */
    private val pictureOnlyChats =
        app.getSharedPreferences(PREFS_PICTURE_ONLY_CHATS, android.content.Context.MODE_PRIVATE)

    /** Deletes this app's own copy of a photo or shared file that will not be sent. */
    fun discardCopy(uri: Uri) {
        val app = getApplication<Application>()
        if (uri.authority != "${app.packageName}.fileprovider") return
        if (uri.pathSegments.firstOrNull() !in setOf("camera", "shared")) return
        val _ = runCatching { app.contentResolver.delete(uri, null, null) }
    }

    // A throw escaping a fire-and-forget launch on a bare SupervisorJob reaches
    // the default uncaught handler and kills the process. Record it as a crash
    // report instead, so a failed background write never closes the app. (#281)
    private val scope = CoroutineScope(
        SupervisorJob() +
            CoroutineExceptionHandler { _, throwable ->
                val _ = runCatching {
                    CrashReportStore.save(
                        getApplication(),
                        CrashReportFormatter.format(
                            throwable,
                            CrashReporter.deviceInfo(),
                            CrashReporter.appInfo(getApplication()),
                            System.currentTimeMillis()
                        ),
                        System.currentTimeMillis()
                    )
                }
            } +
            Dispatchers.Main
    )

    override fun onCleared() {
        ui.removeCallbacks(contactsReload)
        contactsObserver?.let {
            val _ = runCatching { getApplication<Application>().contentResolver.unregisterContentObserver(it) }
        }
        contactsObserver = null
        super.onCleared()
        scope.cancel()
    }

    val contacts = kotlinx.coroutines.flow.MutableStateFlow<List<Contact>>(emptyList())

    val pendingCrashReports =
        androidx.compose.runtime.mutableStateOf<List<java.io.File>>(emptyList())

    val showArchiveInboundChoice = androidx.compose.runtime.mutableStateOf(false)

    private val ui = android.os.Handler(android.os.Looper.getMainLooper())
    private var contactsObserver: android.database.ContentObserver? = null
    private val contactsReload = Runnable { loadContacts() }

    init {
        loadContacts()
        observeContacts()
        scope.launch(kotlinx.coroutines.Dispatchers.IO) {
            pendingCrashReports.value =
                CrashReporter.pending(app.applicationContext)
        }
    }

    /**
     * Re-reads Contacts when the provider says it changed.
     *
     * The list is otherwise the snapshot taken at launch, and this ViewModel
     * outlives every screen because the chat is a route inside this activity.
     * A contact deleted during the session therefore stayed in New chat and in
     * the Forward picker — reported as "cannot be deleted" — until the process
     * died, while an added one never appeared at all. (#405)
     */
    private fun observeContacts() {
        val resolver = getApplication<Application>().contentResolver
        val observer = object : android.database.ContentObserver(null) {
            override fun onChange(selfChange: Boolean) {
                // One edit reaches this as several changes (the raw contact, then
                // each data row), and each read is a full provider query.
                ui.removeCallbacks(contactsReload)
                ui.postDelayed(contactsReload, CONTACT_RELOAD_DEBOUNCE_MS)
            }
        }
        runCatching {
            resolver.registerContentObserver(
                android.provider.ContactsContract.Contacts.CONTENT_URI, true, observer
            )
            resolver.registerContentObserver(
                android.provider.ContactsContract.Data.CONTENT_URI, true, observer
            )
        }.onFailure {
            return
        }
        contactsObserver = observer
    }

    /** Reads Contacts again after the permission dialog answers. */
    fun reloadContacts() = loadContacts()

    private fun loadContacts() {
        val ctx = getApplication<Application>()
        scope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val roster = readContacts(ctx)
            // Every screen collecting this flow recomposes on a new instance, so
            // an unchanged roster is not re-published.
            if (roster != contacts.value) contacts.value = roster
        }
    }

    private fun readContacts(ctx: android.content.Context): List<Contact> {
        val rows = mutableListOf<ContactRow>()
        val enterpriseBase = android.provider.ContactsContract.Directory.ENTERPRISE_DEFAULT

        fun load(uri: android.net.Uri, withContactId: Boolean) {
            val projection = if (withContactId) arrayOf(
                android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER,
                "contact_id"
            ) else arrayOf(
                android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            ctx.contentResolver.query(
                uri,
                projection,
                null, null,
                android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
            )?.use { c ->
                while (c.moveToNext()) {
                    val work = withContactId && c.getLong(2) >= enterpriseBase
                    rows += ContactRow(c.getString(0), c.getString(1), work)
                }
            }
        }

        try {
            load(android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI, false)
        } catch (_: Throwable) {
        }

        try {
            // The enterprise URI returns only work-profile contacts, so it is
            // loaded *in addition to* the personal profile. Loading it alone
            // — as this did — dropped every personal contact on API 34+,
            // leaving the picker showing work contacts, or nothing at all.
            // Referencing it below API 34 throws NoSuchFieldError (an Error,
            // not an Exception), hence the SDK guard. (#209)
            if (EnterpriseContacts.isSupported(Build.VERSION.SDK_INT)) {
                load(EnterpriseContacts.phoneUri(), true)
            }
        } catch (_: Throwable) {
        }
        return ContactRoster.merge(rows)
    }

    val conversations: Flow<List<Conversation>> = repo.conversations()

    /** Emits true after the first system-SMS import of this process completes. */
    val initialSyncDone = repo.initialSyncDone

    /** Null = idle; 0..1 = fraction of pending system SMS imported. */
    val initialSyncProgress = repo.initialSyncProgress

    /** True once this process fully showed the list; suppresses skeleton flash on back-nav. */
    var hasLoadedOnce: Boolean = false

    // Observable theme state; SettingsScreen updates it via setTheme()
    var themeMode: String
        get() = _themeState.value
        set(value) { settings.themeMode = value; _themeState.value = value }

    fun setTheme(mode: String) { themeMode = mode }

    private val _themeState = androidx.compose.runtime.mutableStateOf(settings.themeMode)

    fun messages(conversationId: Long, limit: Int = Int.MAX_VALUE, offset: Int = 0): Flow<List<Message>> =
        repo.messages(conversationId, limit, offset)

    fun messageCount(conversationId: Long): Int = repo.messageCount(conversationId)

    /** Rows a search-result jump must load to bring [messageId] into the window. */
    suspend fun messageCountNewerThan(conversationId: Long, messageId: Long): Int =
        repo.messageCountNewerThan(conversationId, messageId)

    fun messageCountFlow(conversationId: Long): Flow<Int> = repo.messageCountFlow(conversationId)

    /** Conversations with a hit anywhere in their history, for the home search. */
    fun conversationIdsMatchingMessage(query: String): Flow<Set<Long>> =
        repo.conversationIdsMatchingMessage(query)

    /** Ids of this conversation's messages a chat search can reach, oldest first. */
    fun messageIdsMatching(conversationId: Long, query: String): Flow<List<Long>> =
        repo.messageIdsMatching(conversationId, query)

    fun syncFromSystem() = repo.syncFromSystem()

    fun requeryFromSystem() = repo.requeryFromSystem()

    fun conversationById(id: Long): Flow<Conversation?> =
        repo.conversationByIdFlow(id)

    /** The already-read copy of a conversation, for a header's first frame. */
    fun cachedConversation(id: Long): Conversation? = repo.cachedConversation(id)

    fun markRead(id: Long) = scope.launch(Dispatchers.IO) { repo.markReadSuspend(id) }

    fun setViewedConversation(id: Long) { repo.viewedConversationId = id }

    fun markUnread(id: Long) = scope.launch(Dispatchers.IO) { repo.setReadSuspend(id, read = false) }

    /** Restores a read state exactly, which is what an undo needs. */
    fun setRead(id: Long, read: Boolean) = scope.launch(Dispatchers.IO) { repo.setReadSuspend(id, read) }

    fun deleteConversation(id: Long) = scope.launch(Dispatchers.IO) {
        NotificationHelper.clearConversationNotification(getApplication(), id)
        if (settings.permanentDeleteEnabled) {
            repo.deleteConversationSuspend(id)
            NotificationHelper.deleteConversationChannels(
                getApplication(), id
            )
        } else {
            repo.trashConversationSuspend(id)
        }
    }

    /** [archived] true puts it back in the Archive, for the undo of a delete made there. */
    fun restoreFromTrash(id: Long, archived: Boolean = false) =
        scope.launch(Dispatchers.IO) { repo.restoreFromTrashSuspend(id, archived) }

    fun deleteForever(id: Long) = scope.launch(Dispatchers.IO) {
        repo.deleteConversationSuspend(id)
        NotificationHelper.deleteConversationChannels(getApplication(), id)
    }

    fun emptyTrash() = scope.launch(Dispatchers.IO) {
        repo.emptyTrashSuspend()
        NotificationHelper.pruneConversationChannels(getApplication())
    }

    fun trashedConversations(): Flow<List<Conversation>> = repo.trashedConversations()

    fun trashedMessages(): Flow<List<TrashedMessage>> = repo.trashedMessages()

    fun archivedMessages(): Flow<List<TrashedMessage>> = repo.archivedMessages()

    fun deleteMessageForever(messageId: Long) =
        scope.launch(Dispatchers.IO) { repo.deleteMessageForeverSuspend(messageId) }

    fun emptyMessageTrash() = scope.launch(Dispatchers.IO) { repo.emptyMessageTrashSuspend() }

    fun deleteSpamConversation(conversationId: Long) = scope.launch(Dispatchers.IO) {
        repo.deleteSpamConversationSuspend(conversationId)
        NotificationHelper.deleteConversationChannels(getApplication(), conversationId)
    }

    fun emptySpam() = scope.launch(Dispatchers.IO) {
        repo.emptySpamSuspend()
        NotificationHelper.pruneConversationChannels(getApplication())
    }

    fun setLocked(messageId: Long, locked: Boolean) =
        scope.launch(Dispatchers.IO) { repo.setLockedSuspend(messageId, locked) }

    fun deleteMessage(messageId: Long) =
        scope.launch(Dispatchers.IO) { repo.deleteMessageSuspend(messageId) }

    fun restoreMessage(messageId: Long) =
        scope.launch(Dispatchers.IO) { repo.restoreMessageSuspend(messageId) }

    fun undoHideMessages(messageIds: Collection<Long>) =
        scope.launch(Dispatchers.IO) { repo.undoHideMessagesSuspend(messageIds) }

    fun archiveMessages(messageIds: Collection<Long>) =
        scope.launch(Dispatchers.IO) { repo.archiveMessagesSuspend(messageIds) }

    suspend fun hiddenMessageCounts(conversationId: Long): HiddenMessageCounts =
        repo.hiddenMessageCounts(conversationId)

    /** Marks the chats read and takes their notifications out of the shade,
     *  which otherwise stayed up for messages already read (#345 follow-up). */
    fun markReadMany(ids: Collection<Long>) {
        val ctx = getApplication<android.app.Application>()
        scope.launch(Dispatchers.IO) {
            ids.forEach { id ->
                repo.markReadSuspend(id)
                NotificationHelper.clearConversationNotification(ctx, id)
            }
        }
    }

    fun setReactions(messageId: Long, reactions: Map<String, Int>) =
        scope.launch(Dispatchers.IO) { repo.setReactionsSuspend(messageId, reactions) }

    /**
     * The SMS fallback for a local reaction (issue #188). SMS has no reaction
     * field, so the other side only ever sees readable text; it is sent with no
     * stored row so it never shows up as a bubble in this chat.
     */
    fun sendReactionFallback(conversationId: Long, body: String) {
        scope.launch {
            val convo = repo.conversationByIdSuspend(conversationId) ?: return@launch
            if (!isPhoneNumber(convo.address)) return@launch
            // The fallback is a real SMS: never send it to a blocked number or
            // an address that cannot receive replies.
            val recipients = repo.conversationRecipients(conversationId)
                .filter { isPhoneNumber(it) && !isNumberBlocked(it) }
                .ifEmpty {
                    convo.address.takeIf { isPhoneNumber(it) && !isNumberBlocked(it) }
                        ?.let { listOf(it) }
                        ?: emptyList()
                }
            if (recipients.isEmpty()) return@launch
            val subId = sendingSim()
            // Attempt every recipient: `any` short-circuits on the first
            // success, so in a group only one person ever got the tapback SMS.
            val results = withContext(Dispatchers.IO) {
                recipients.map { address ->
                    runCatching { SmsSender.sendRaw(getApplication(), address, body, subId) }
                        .getOrElse { false }
                }
            }
            val sent = results.any { it }
            if (!sent) {
                Toast.makeText(
                    getApplication(),
                    getApplication<Application>().getString(R.string.chat_reaction_fallback_failed),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    /** Everyone a conversation goes to, primary recipient first. */
    suspend fun conversationRecipients(conversationId: Long): List<String> =
        repo.conversationRecipients(conversationId)

    suspend fun isGroup(conversationId: Long): Boolean = repo.isGroup(conversationId)

    /**
     * Bumped whenever a conversation's membership changes, so screens showing
     * the participant list reload instead of keeping a stale count.
     */
    val membershipRevision = kotlinx.coroutines.flow.MutableStateFlow(0)

    /**
     * Adds people to a conversation, turning it into a group. [onDone] runs once
     * the write has landed, so the caller can navigate to the new group.
     */
    fun addParticipants(
        conversationId: Long,
        addresses: List<String>,
        onDone: () -> Unit = {}
    ) = scope.launch {
        repo.addParticipants(conversationId, addresses)
        membershipRevision.value++
        onDone()
    }

    /** Removes one person. The last remaining recipient cannot be removed. */
    fun removeParticipant(conversationId: Long, address: String) =
        scope.launch {
            repo.removeParticipant(conversationId, address)
            membershipRevision.value++
        }

    /** Contacts name for an address, or null when it is not in Contacts. */
    fun contactNameFor(address: String): String? = repo.contactNameFor(address)

    /** Fills the avatar cache for the list in one Contacts pass. */
    fun refreshContactPhotos(addresses: List<String>) = repo.refreshContactPhotos(addresses)

    /** A group's own name, or blank for a 1:1 conversation. */
    fun conversationGroupTitle(conversationId: Long): String =
        repo.groupTitleBlocking(conversationId)

    /** The picture this group chose, or blank for the generated avatar. */
    fun conversationGroupAvatar(conversationId: Long): String =
        repo.groupAvatarBlocking(conversationId)

    /**
     * Sets (or replaces) a group's picture. The picked URI is copied into the
     * app's files first: a picker grant does not outlive the process, so a URI
     * stored as-is would render once and then go blank.
     */
    fun setGroupAvatar(conversationId: Long, source: android.net.Uri) = scope.launch {
        val previous = repo.groupAvatarBlocking(conversationId)
        val saved = GroupAvatarStore.save(
            getApplication(), conversationId, source
        ) ?: return@launch
        repo.setGroupAvatar(conversationId, saved)
        if (previous.isNotBlank() && previous != saved) {
            GroupAvatarStore.delete(previous)
        }
        membershipRevision.value++
    }

    /** Renames a group. Blank restores the default name. */
    fun setGroupTitle(conversationId: Long, title: String) =
        scope.launch {
            repo.setGroupTitle(conversationId, title)
            membershipRevision.value++
        }

    fun sendDelayed(conversationId: Long, body: String, subId: Int) {
        saveDraft(conversationId, body)
        DelayedSends.start(
            getApplication(), conversationId, body, subId, settings.delaySeconds
        )
    }

    /** The SIM chosen in Settings, or the default one when that SIM is no longer in the phone. */
    private fun sendingSim(): Int = SimSelection.effectiveForContext(settings.simSubscriptionId, getApplication())

    fun send(conversationId: Long, body: String, subId: Int = sendingSim()) {
        scope.launch {
            // A location and a contact sent as text come here straight from their dialogs.
            val address = repo.conversationByIdSuspend(conversationId)?.address ?: return@launch
            if (isNumberBlocked(address)) {
                Toast.makeText(
                    getApplication(), R.string.chat_blocked_send, Toast.LENGTH_SHORT
                ).show()
                return@launch
            }
            ConversationSender.sendText(getApplication(), conversationId, body, subId) {
                NotificationHelper.playSentSound(getApplication())
            }
        }
    }

    /**
     * Sends one attachment as an MMS. [mediaType] names the kind when the caller
     * already knows it (a recording is audio whatever the resolver says about
     * the cache file); a blank value asks the resolver.
     */
    fun sendMediaMessage(
        conversationId: Long,
        uri: Uri,
        caption: String = "",
        mediaType: String = "",
        onStored: (Boolean) -> Unit = {}
    ) {
        sendMediaAlbum(conversationId, listOf(uri), caption, listOf(mediaType)) { stored ->
            onStored(stored > 0)
        }
    }

    /**
     * Sends several attachments as one MMS.
     *
     * They leave in one PDU and one SMIL slideshow, so a three-picture message
     * arrives as one message rather than three (#364). [onStored] receives how
     * many app rows were written; zero means nothing was stored and the caller
     * should keep whatever it was holding.
     */
    fun sendMediaAlbum(
        conversationId: Long,
        uris: List<Uri>,
        caption: String = "",
        mediaTypes: List<String> = emptyList(),
        onStored: (Int) -> Unit = {}
    ) {
        if (uris.isEmpty()) {
            onStored(0)
            return
        }
        // The send guard waits for this answer, so it comes whatever goes wrong.
        var answered = false
        fun answer(count: Int) {
            answered = true
            onStored(count)
        }
        scope.launch {
            val convo = repo.conversationByIdSuspend(conversationId)
                ?: return@launch
            if (!isPhoneNumber(convo.address)) return@launch
            // The composer asks before it sends a picture, but a contact card
            // reaches this function directly. A block has to stop every
            // attachment, not only the ones picked in the tray.
            if (isNumberBlocked(convo.address)) {
                Toast.makeText(
                    getApplication(), R.string.chat_blocked_send, Toast.LENGTH_SHORT
                ).show()
                return@launch
            }
            val kinds = uris.mapIndexed { index, uri ->
                mediaTypes.getOrNull(index)?.takeIf { it.isNotBlank() } ?: MmsSupport.mediaKind(
                    runCatching {
                        getApplication<Application>().contentResolver.getType(uri)
                    }.getOrNull().orEmpty()
                )
            }
            val subId = sendingSim()
            val stored = try {
                repo.sendMediaAlbum(conversationId, kinds, uris.map { it.toString() }, caption, subId)
            } catch (e: android.database.SQLException) {
                android.util.Log.w("MmsSend", "album not stored", e)
                Toast.makeText(
                    getApplication(), R.string.message_status_failed, Toast.LENGTH_SHORT
                ).show()
                emptyList()
            }
            if (stored.isEmpty()) return@launch
            // The rows exist now, so the composer may stop holding the pictures
            // and their caption; the hand-off below only decides the status.
            answer(stored.size)
            NotificationHelper.playSentSound(getApplication(), "mms")
            // A group MMS addresses every member in one PDU, unlike SMS which
            // is sent once per person.
            val recipients = repo.conversationRecipients(conversationId)
                .filter { isPhoneNumber(it) }
                .ifEmpty { listOf(convo.address) }
            // Reading and shrinking pictures takes seconds; the screen must not wait for it.
            val handedOff = withContext(Dispatchers.IO) {
                SmsSender.sendMms(
                    getApplication(), stored.map { it.id }, recipients, uris,
                    subId, stored.first().body,
                    kinds.map { MmsSupport.outgoingMime(it) }
                )
            }
            if (!handedOff) {
                stored.forEach { repo.markMessageStatusSuspend(it.id, "failed") }
                NotificationHelper.showSendFailed(getApplication(), convo.address, conversationId)
            }
        }.invokeOnCompletion { ui.post { if (!answered) answer(0) } }
    }

    /** Saves a message attachment (an MMS picture, clip or voice note) to the
     *  gallery, Movies or Music (#235, #364, #461). */
    fun saveMessageImage(messageId: Long) = saveMessageImages(listOf(messageId))

    /**
     * Saves every attachment of the selection: pictures to the gallery, clips to
     * Movies and voice notes to Music (#235, #364, #461). A multi-picture MMS is
     * one bubble backed by a row per picture, so saving only the first row
     * stored one picture and still reported success.
     */
    fun saveMessageImages(messageIds: List<Long>) {
        scope.launch(Dispatchers.IO) {
            val app = getApplication<Application>()
            val resolver = app.contentResolver
            val messages = messageIds.mapNotNull { repo.messageByIdSuspend(it) }
                .filter { it.mediaUri.isNotBlank() }
            if (messages.isEmpty()) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(app, R.string.chat_image_save_failed, Toast.LENGTH_SHORT).show()
                }
                return@launch
            }
            var saved = 0
            var allAudio = true
            var allVideo = true
            var allContact = true
            for (msg in messages) {
                val target = MmsSupport.saveTargetFor(msg.mediaType)
                if (target != MmsSupport.SaveTarget.AUDIO) allAudio = false
                if (target != MmsSupport.SaveTarget.VIDEO) allVideo = false
                if (target != MmsSupport.SaveTarget.FILE) allContact = false
                val uri = Uri.parse(msg.mediaUri)
                val bytes = runCatching {
                    resolver.openInputStream(uri)?.use { it.readBytes() }
                }.getOrNull()
                // A clip's part reports no MIME and has no extension to fall
                // back on, so the target names its type (#461).
                val mime = MmsSupport.mimeForSavedAttachment(
                    msg.mediaUri, runCatching { resolver.getType(uri) }.getOrNull(), target
                )
                val convo = repo.conversationByIdSuspend(msg.conversationId)
                val name = MmsSupport.savedAttachmentName(
                    convo?.name ?: convo?.address ?: "message", msg.timestamp, mime, target
                )
                val ok = bytes != null && bytes.isNotEmpty() &&
                    DownloadsStore.writeMedia(app, name, mime, bytes, target)
                if (ok) saved++
                // The toast is the only evidence a user gets, so the same outcome
                // names itself for the regression script.
                android.util.Log.d(
                    "AttachmentSave",
                    "target=$target mime=$mime name=$name ok=$ok"
                )
            }
            // How many of the selection were written: the toast is chosen from
            // this, and the regression script reads it back instead of a toast
            // it cannot see.
            android.util.Log.d("AttachmentSave", "saved=$saved/${messages.size} contact=$allContact")
            withContext(Dispatchers.Main) {
                val savedAll = saved == messages.size
                val message = when {
                    allContact && savedAll -> R.string.chat_contact_saved
                    allContact -> R.string.chat_contact_save_failed
                    allAudio && savedAll -> R.string.chat_voice_saved
                    allAudio -> R.string.chat_voice_save_failed
                    allVideo && savedAll -> R.string.chat_video_saved
                    allVideo -> R.string.chat_video_save_failed
                    savedAll -> R.string.chat_image_saved
                    else -> R.string.chat_image_save_failed
                }
                Toast.makeText(app, message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val retrying = SingleFlight()

    fun retryMessage(messageId: Long) {
        scope.launch {
            // The label stays for a moment after the first tap; a second one must not send again.
            if (!retrying.begin()) return@launch
            val msg = try {
                val failed = repo.messageByIdSuspend(messageId)?.takeIf { it.status == "failed" }
                    ?: return@launch
                val convo = repo.conversationByIdSuspend(failed.conversationId) ?: return@launch
                if (!isPhoneNumber(convo.address)) return@launch
                repo.markMessageStatusSuspend(messageId, "sending")
                failed
            } finally {
                retrying.end()
            }
            val handedOff = MessageResend.handOff(getApplication(), msg, sendingSim())
            if (!handedOff) repo.markMessageStatusSuspend(messageId, "failed")
        }
    }

    fun deliveryReportsEnabled() = settings.deliveryReportsEnabled

    /** The raw carrier cap for the selected line, for pre-flight probes. */
    fun carrierMaxMessageSize(): Long = runCatching {
        MmsFacade.profiles(getApplication())
            .of(settings.simSubscriptionId).maxMessageSize()
    }.getOrDefault(MmsConfig.DEFAULT_MAX_MESSAGE_SIZE).toLong()

    fun openOrCreate(address: String, name: String?, onReady: (Long) -> Unit) {
        scope.launch {
            onReady(repo.getOrCreateConversation(address, name))
        }
    }

    /** New group: create the thread from the picked people and open it. */
    fun createGroup(addresses: List<String>, onReady: (Long) -> Unit) {
        scope.launch(Dispatchers.IO) {
            val id = repo.createGroup(addresses)
            withContext(Dispatchers.Main) { if (id > 0) onReady(id) }
        }
    }

    /**
     * Adds [addresses] to a conversation from the Add-people picker. People
     * added to a group join that group; people added to a 1:1 start a new group
     * thread, so the private history between the two stays put. [onReady]
     * receives the group's conversation id.
     */
    fun finishAddPeople(conversationId: Long, addresses: List<String>, onReady: (Long) -> Unit) {
        scope.launch(Dispatchers.IO) {
            val id = if (repo.isGroup(conversationId)) {
                repo.addParticipants(conversationId, addresses)
                membershipRevision.value++
                conversationId
            } else {
                repo.createGroupFrom(conversationId, addresses)
            }
            withContext(Dispatchers.Main) { onReady(id) }
        }
    }

    fun backupDatabase(pin: String, onResult: (Repository.ExportResult) -> Unit) {
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                repo.backupDatabase(getApplication(), pin)
            }
            refreshTransferLog()
            onResult(result)
        }
    }


    private val _transferLog = androidx.compose.runtime.mutableStateOf(
        emptyList<TransferEntry>()
    )

    /** Newest last. Reloaded from disk on demand so it survives a restart. */
    val transferLog: androidx.compose.runtime.MutableState<List<TransferEntry>>
        get() = _transferLog

    fun refreshTransferLog() {
        scope.launch {
            val entries = withContext(Dispatchers.IO) {
                TransferLogStore.read(getApplication())
            }
            _transferLog.value = entries
        }
    }

    /** Same read path as [refreshTransferLog], surfaced to logcat for scripts. */
    fun dumpTransferLog(onReady: (List<TransferEntry>) -> Unit) {
        scope.launch {
            val entries = withContext(Dispatchers.IO) {
                TransferLogStore.read(getApplication())
            }
            _transferLog.value = entries
            onReady(entries)
        }
    }

    fun clearTransferLog() {
        scope.launch {
            withContext(Dispatchers.IO) {
                TransferLogStore.clear(getApplication())
            }
            _transferLog.value = emptyList()
        }
    }

    /**
     * Mirrors the log to logcat under one tag per line.
     *
     * The log screen proves the UI renders it; this proves the *same* runs
     * reached storage, without a screenshot. Reads what the screen reads.
     */
    fun logTransferEntries(entries: List<TransferEntry>) {
        if (entries.isEmpty()) {
            android.util.Log.i(TRANSFER_LOG_TAG, "entries=0")
            return
        }
        entries.forEach { entry ->
            android.util.Log.i(
                TRANSFER_LOG_TAG,
                "entry op=${entry.operation} format=${entry.format} mode=${entry.mode} " +
                    "ok=${entry.succeeded} added=${entry.added} seen=${entry.seen} " +
                    "skipped=${entry.skipped} detail=\"${entry.detail}\" " +
                    "conflicts=${entry.conflicts.entries.joinToString(";") { "${it.key}=${it.value}" }}"
            )
        }
        android.util.Log.i(TRANSFER_LOG_TAG, "entries=${entries.size}")
    }

    /** Non-null while an import is running; value = messages processed/target.
     *  MERGE reports rows written so far, REPLACE reports the backup's total
     *  message count before the atomic file swap. */
    val importLoading = androidx.compose.runtime.mutableStateOf<Int?>(null)

    /** A restore or an sms-ie import can add or wipe hundreds of chats at once.
     *  Chats no longer own a channel merely by existing (#339 follow-up), so this
     *  only re-titles the channels that do and drops those of deleted chats. */
    private fun syncChannelsAfterBulkImport() {
        scope.launch(Dispatchers.IO) {
            NotificationHelper.syncNotificationChannels(getApplication())
        }
    }

    /** A restore can bring back hundreds of unread threads that never had a
     *  card here, and the replace modes swap the whole database, so the shade
     *  still holds ids from the old one. Rebuild the badge from the database:
     *  cancel the stale cards, then post one per unread conversation. */
    private fun syncBadgeAfterImport(replaced: Boolean) {
        scope.launch(Dispatchers.IO) {
            val app = getApplication<android.app.Application>()
            if (replaced) NotificationHelper.cancelAll(app)
            NotificationHelper.repostUnread(app, onlyMissing = true)
        }
    }

    fun importDatabase(
        uri: Uri,
        pin: String?,
        mode: ImportMode,
        onResult: (Repository.ImportResult) -> Unit
    ) {
        importLoading.value = 0
        val replaces = mode == ImportMode.REPLACE
        val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
        scope.launch {
            val result = try {
                withContext(Dispatchers.IO) {
                    // The restored rows reuse the ids of today's, so an old
                    // alarm would send a restored message at the wrong time.
                    if (replaces) repo.scheduledMessagesBlocking().forEach {
                        ScheduledMessageSender.cancel(getApplication(), it.id)
                    }
                    try {
                        repo.importDatabase(getApplication(), uri, pin, mode) { n ->
                            mainHandler.post { importLoading.value = n }
                        }
                    } finally {
                        if (replaces) {
                            ScheduledNotifications.cancelAll(getApplication())
                            ScheduledMessageSender.rescheduleAll(getApplication())
                            ScheduledNotifications.sync(getApplication())
                        }
                    }
                }
            } catch (e: Exception) {
                Repository.ImportResult.Error("Import error: ${e.message}")
            }
            if (result is Repository.ImportResult.Success) {
                // The same number can be another person's chat now.
                if (replaces) {
                    pictureOnlyChats.edit().clear().apply()
                    attachments.clear().forEach(::discardCopy)
                }
                syncChannelsAfterBulkImport()
                syncBadgeAfterImport(replaces)
            }
            importLoading.value = null
            refreshTransferLog()
            onResult(result)
        }
    }

    fun currentTotals(onResult: (chats: Int, messages: Int) -> Unit) {
        scope.launch {
            val (chats, messages) = withContext(Dispatchers.IO) {
                repo.totalConversationCount() to repo.totalMessageCount()
            }
            onResult(chats, messages)
        }
    }

    fun peekBackupFormat(uri: Uri, onResult: (BackupFormat) -> Unit) {        scope.launch {
            val format = withContext(Dispatchers.IO) {
                repo.peekBackupFormat(getApplication(), uri)
            }
            onResult(format)
        }
    }

    fun togglePin(id: Long) = scope.launch(Dispatchers.IO) {
        val convo = repo.conversationByIdSuspend(id) ?: return@launch
        repo.setPinnedSuspend(id, !convo.pinned)
    }

    fun unpinAll() = scope.launch(Dispatchers.IO) { repo.unpinAll() }

    fun unpin(id: Long) = scope.launch(Dispatchers.IO) { repo.setPinnedSuspend(id, false) }

    fun setPinned(id: Long, pinned: Boolean) = scope.launch(Dispatchers.IO) { repo.setPinnedSuspend(id, pinned) }
    fun setMutedUntil(ids: Collection<Long>, mutedUntil: Long) = scope.launch(Dispatchers.IO) { repo.setMutedUntilSuspend(ids, mutedUntil) }

    fun archiveConversation(id: Long) = scope.launch(Dispatchers.IO) {
        repo.setArchivedSuspend(id, true)
        if (!settings.archiveInboundChoiceAsked) {
            showArchiveInboundChoice.value = true
        }
    }

    fun saveArchiveInboundChoice(keepArchived: Boolean) {
        settings.saveArchiveInboundChoice(keepArchived)
        showArchiveInboundChoice.value = false
    }

    fun unarchiveConversation(id: Long) = scope.launch(Dispatchers.IO) { repo.setArchivedSuspend(id, false) }

    fun saveDraft(conversationId: Long, draft: String) {
        repo.rememberDraft(conversationId, draft)
        scope.launch(Dispatchers.IO) { repo.saveDraft(conversationId, draft) }
    }

    /** Leaving a chat: persist the draft first, then trash the conversation if it
     *  ended up with nothing to show. Sequential so the emptiness check sees the
     *  draft we just wrote (and keeps a chat that still has one). */
    fun saveDraftAndMaybeTrash(conversationId: Long, draft: String) {
        if (attachments.waitsIn(conversationId)) {
            pictureOnlyChats.edit().putBoolean(conversationId.toString(), true).apply()
            saveDraft(conversationId, draft)
            return
        }
        repo.rememberDraft(conversationId, draft)
        scope.launch(Dispatchers.IO) {
            repo.saveDraft(conversationId, draft)
            repo.trashConversationIfEmptySuspend(conversationId)
        }
    }

    /** Pictures kept an empty chat in the list; when they are gone, so is its reason to stay. */
    fun trashChatsThatLostTheirPictures() {
        val lost = pictureOnlyChats.all.keys.mapNotNull { it.toLongOrNull() }
            .filterNot(attachments::waitsIn)
        if (lost.isEmpty()) return
        val forget = pictureOnlyChats.edit()
        lost.forEach { forget.remove(it.toString()) }
        forget.apply()
        scope.launch(Dispatchers.IO) { lost.forEach(repo::trashConversationIfEmptySuspend) }
    }

    /** Mark as spam from the long-press sheet; see [SpamMode]. */
    fun markAsSpam(number: String, mode: SpamMode, trashChat: Boolean) {
        scope.launch(Dispatchers.IO) { repo.markAsSpam(number, mode, trashChat) }
    }

    /** Undo for an unblock in Settings › Spammers: puts the entry back as it was. */
    fun restoreSpamMarker(entry: BlockedNumber) {
        scope.launch(Dispatchers.IO) { repo.restoreSpamMarker(entry) }
    }

    suspend fun senderCleanupRule(conversationId: Long): SenderCleanupRule =
        kotlinx.coroutines.withContext(Dispatchers.IO) { repo.senderCleanupRule(conversationId) }

    fun setSenderCleanupRule(conversationId: Long, rule: SenderCleanupRule) {
        scope.launch(Dispatchers.IO) { repo.setSenderCleanupRule(conversationId, rule) }
    }

    fun unblockNumber(number: String) {
        scope.launch(Dispatchers.IO) { repo.unblockNumber(number) }
    }

    // ── Tap to copy (#3) ──
    val copyConfig get() = CopySettings.state

    fun loadCopySettings() {
        scope.launch(Dispatchers.IO) { repo.refreshCopySettings() }
    }

    fun setOtpRuleEnabled(rule: OtpRule, enabled: Boolean) {
        scope.launch(Dispatchers.IO) { repo.setOtpRuleEnabled(rule, enabled) }
    }

    fun saveCopyPattern(id: Long?, name: String, regex: String, link: String?) {
        scope.launch(Dispatchers.IO) {
            if (id == null) repo.addCopyPattern(name, regex, link) else repo.updateCopyPattern(id, name, regex, link)
        }
    }

    fun setCopyTypeEnabled(type: CopyType, enabled: Boolean) {
        scope.launch(Dispatchers.IO) { repo.setCopyTypeEnabled(type, enabled) }
    }

    fun setCopyAuto(enabled: Boolean) {
        scope.launch(Dispatchers.IO) { repo.setCopyAuto(enabled) }
    }

    fun setCopyPatternEnabled(id: Long, enabled: Boolean) {
        scope.launch(Dispatchers.IO) { repo.setCopyPatternEnabled(id, enabled) }
    }

    fun deleteCopyPattern(id: Long) {
        scope.launch(Dispatchers.IO) { repo.deleteCopyPattern(id) }
    }

    fun isNumberBlocked(number: String): Boolean = repo.isNumberBlocked(number)

    fun blockedNumbers() = repo.blockedNumbers()

    /** Whether this chat has overcome its category channel with one of its own. */
    fun conversationCustomChannel(conversationId: Long): Boolean =
        NotificationHelper
            .conversationChannelExists(getApplication(), conversationId)

    /**
     * Turns this chat's own notification channel on or off. On creates it with
     * the system default tone; off deletes it, so the chat falls back to its
     * category channel instead of going quiet.
     */
    fun setConversationCustomChannel(conversationId: Long, enabled: Boolean) {
        scope.launch(Dispatchers.IO) {
            val helper = NotificationHelper
            if (!enabled) {
                helper.deleteConversationChannels(getApplication(), conversationId)
                return@launch
            }
            val target = repo.conversationChannelTargetBlocking(conversationId) ?: return@launch
            helper.ensureConversationChannel(
                getApplication(),
                target
            )
        }
    }

    /** Opens Android's page for this chat's channel, creating it if needed. */
    fun openConversationChannelSettings(conversationId: Long) {
        scope.launch(Dispatchers.IO) {
            val helper = NotificationHelper
            val target = repo.conversationChannelTargetBlocking(conversationId) ?: return@launch
            val id = helper.ensureConversationChannel(
                getApplication(),
                target
            )
            withContext(Dispatchers.Main) {
                val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                val app = getApplication<Application>()
                intent.putExtra(Settings.EXTRA_APP_PACKAGE, app.packageName)
                intent.putExtra(Settings.EXTRA_CHANNEL_ID, id)
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val _ = runCatching { app.startActivity(intent) }
            }
        }
    }

    fun conversationIdForAddress(address: String): Long? = repo.conversationIdForAddress(address)

    /**
     * Forwards every selected row, one message each.
     *
     * The rows of one provider MMS are forwarded together, as one multi-picture
     * message, even though the selection names each row separately (#364).
     */
    fun forwardMessages(messageIds: List<Long>, targetConversationId: Long) {
        scope.launch {
            val msgs = messageIds.distinct().mapNotNull { repo.messageByIdSuspend(it) }
            if (msgs.isEmpty()) return@launch
            val target = repo.conversationByIdSuspend(targetConversationId) ?: return@launch
            if (!isPhoneNumber(target.address)) return@launch
            // A forward is still a send: a blocked number must not receive the
            // message by picking it from the forward sheet instead of the chat.
            if (isNumberBlocked(target.address)) {
                Toast.makeText(
                    getApplication(), R.string.chat_blocked_send, Toast.LENGTH_SHORT
                ).show()
                return@launch
            }
            val subId = sendingSim()
            val seen = mutableSetOf<Pair<String, Long>>()
            for (msg in msgs) {
                if (msg.sysId > 0 && !seen.add(msg.transport to msg.sysId)) continue
                forwardOne(msg, target, targetConversationId, subId)
            }
        }
    }

    private suspend fun forwardOne(
        msg: Message,
        target: Conversation,
        targetConversationId: Long,
        subId: Int
    ) {
        when (val plan = ForwardPlan.of(msg, msg.body)) {
            is ForwardPlan.Sms -> {
                // An attachment with no caption has no text to forward, but
                // it now travels as MMS below. Anything else blank would put
                // an empty SMS on the wire, so drop it.
                if (plan.body.isBlank()) return
                ConversationSender.sendText(getApplication(), targetConversationId, plan.body, subId)
            }
            is ForwardPlan.Mms -> {
                if (!SimMmsProbe.canSendMms(getApplication(), subId)) {
                    Toast.makeText(
                        getApplication(), R.string.chat_mms_unavailable_title, Toast.LENGTH_LONG
                    ).show()
                    return
                }
                // The other rows of an album travel with this one; forwarding
                // one of them alone would deliver a single picture of three.
                val album = repo.messagesOfSameMms(msg)
                val rows = album.filter { ForwardPlan.of(it, it.body) is ForwardPlan.Mms }
                    .ifEmpty { listOf(msg) }
                val types = rows.map { it.mediaType }
                val uris = rows.map { it.mediaUri }
                val caption = rows.firstOrNull { it.body.isNotBlank() }?.body ?: plan.caption
                val stored = repo.sendMediaAlbum(targetConversationId, types, uris, caption, subId)
                if (stored.isEmpty()) return
                val recipients = ConversationSender.recipients(getApplication(), target)
                handOff(stored.map { it.id }, target) {
                    SmsSender.sendMms(
                        getApplication(), stored.map { it.id }, recipients,
                        uris.map { Uri.parse(it) }, subId, caption,
                        types.map { MmsSupport.outgoingMime(it) }
                    )
                }
            }
        }
    }

    /** Marks the rows failed and notifies when the framework declines the
     *  handoff; on success SmsStatusReceiver confirms sent/failed. Every row of
     *  an album is marked because a refusal happens before any row is linked to
     *  the provider, so the sys_id cascade has nothing to follow. */
    private suspend fun handOff(rowIds: List<Long>, target: Conversation, send: () -> Boolean) {
        if (withContext(Dispatchers.IO) { send() }) return
        rowIds.forEach { repo.markMessageStatusSuspend(it, "failed") }
        NotificationHelper.showSendFailed(getApplication(), target.address, target.id)
    }

    fun scheduledMessages() = repo.scheduledMessages()

    fun scheduleMessage(
        address: String,
        body: String,
        timestamp: Long,
        conversationId: Long,
        onResult: (Boolean) -> Unit = {}
    ) {
        scope.launch(Dispatchers.IO) {
            // The repository rejects a blank body or a non-future time by throwing;
            // an uncaught throw here would take the process down, so the caller is
            // told instead. (#281)
            val ok = runCatching {
                val subId = sendingSim()
                val id = repo.addScheduledMessage(address, body, timestamp, conversationId, subId)
                ScheduledMessageSender.schedule(getApplication(), id, timestamp)
                ScheduledNotifications.post(
                    getApplication(),
                    ScheduledMessage(
                        id = id,
                        address = address,
                        body = body,
                        timestamp = timestamp,
                        conversationId = conversationId,
                        subId = subId
                    )
                )
            }.isSuccess
            withContext(Dispatchers.Main) { onResult(ok) }
        }
    }

    fun cancelScheduledMessage(id: Long) {
        scope.launch(Dispatchers.IO) {
            ScheduledMessageSender.cancel(getApplication(), id)
            ScheduledNotifications.cancel(getApplication(), id)
            repo.deleteScheduledMessage(id)
        }
    }

    /** Body-only edit: keep the time, re-arm the alarm with the new text and
     *  refresh the countdown card (the alarm caches address/body per id). */
    fun editScheduledMessageBody(id: Long, body: String) {
        scope.launch(Dispatchers.IO) {
            val _ = runCatching {
                val row = repo.scheduledMessageById(id) ?: error("no scheduled message $id")
                repo.updateScheduledMessage(id, row.timestamp, body)
                ScheduledMessageSender.cancel(getApplication(), id)
                ScheduledMessageSender.schedule(getApplication(), id, row.timestamp)
                ScheduledNotifications.post(
                    getApplication(), row.copy(body = body)
                )
            }
        }
    }

    fun rescheduleMessage(id: Long, timestamp: Long, onResult: (Boolean) -> Unit = {}) {
        scope.launch(Dispatchers.IO) {
            val ok = runCatching {
                val row = repo.scheduledMessageById(id) ?: error("no scheduled message $id")
                repo.updateScheduledMessage(id, timestamp)
                // the old alarm is keyed by id, so re-arming replaces it
                ScheduledMessageSender.cancel(getApplication(), id)
                ScheduledMessageSender.schedule(getApplication(), id, timestamp)
                ScheduledNotifications.post(
                    getApplication(), row.copy(timestamp = timestamp)
                )
            }.isSuccess
            withContext(Dispatchers.Main) { onResult(ok) }
        }
    }

    fun exportCrashReports(onReady: (Boolean) -> Unit) {
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                CrashReporter.exportZipToDownloads(getApplication())
            }
            onReady(ok)
        }
    }

    fun copyCrashReports() {
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                CrashReporter.reportText(getApplication())
            }
            SensitiveClipboard.copySensitive(
                getApplication<Application>(),
                getApplication<Application>().getString(R.string.crash_report_clip_label),
                text
            )
        }
    }

    fun clearCrashReports() {
        CrashReporter.clear(getApplication())
        pendingCrashReports.value = emptyList()
    }

    fun diagnosticsReport(onReady: (String) -> Unit) {
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                DiagnosticsReport.collect(
                    getApplication(),
                    settings.simSubscriptionId,
                    settings,
                    repo.totalConversationCount(),
                    repo.totalMessageCount(),
                    mmsDiagnostics()
                )
            }
            onReady(text)
        }
    }

    /**
     * The MMS shape for Diagnostics (#398): what the store holds per provider
     * message, and what the newest multi-part provider MMS actually contains.
     * Both halves are read from their owners — the database and the provider —
     * never re-derived from what a bubble drew.
     */
    private suspend fun mmsDiagnostics(): MmsDetails {
        val app = getApplication<Application>()
        val (rows, multi, max) = repo.mmsPartStats()
        val probe = runCatching {
            MmsProviderReader(app.contentResolver).newestMultiPart()
        }.getOrNull()
        val groups = repo.groupFacts()
        return MmsDetails(
            rows = rows,
            multiPart = multi,
            maxParts = max,
            providerId = probe?.id ?: 0L,
            scanned = probe?.scanned ?: 20,
            parts = probe?.parts.orEmpty().map { "seq=${it.seq} ${it.mime}" },
            downloads = runCatching {
                MmsDownloader.describePending(app)
            }.getOrElse {
                listOf("The pending downloads could not be read: ${it.message}")
            },
            groups = if (groups.chats == 0) "0 group chat(s)" else
                "${groups.chats} group chat(s), newest thread #${groups.thread} " +
                "with ${groups.members} member(s)" +
                (if (groups.avatar) ", picture set" else "")
        )
    }
}

/** logcat tag the transfer-log dump is written under; see applyTransferLogProbe. */
private const val TRANSFER_LOG_TAG = "TransferLog"

private const val STATE_CHAT = "chat"
private const val STATE_ADDRESS = "open_address"
private const val STATE_PRIVATELY = "open_privately"
private const val STATE_SHARE_BODY = "share_body"
private const val STATE_SHARE_MEDIA = "share_media"
private const val STATE_ATTACHMENTS = "attachments"
private const val PREFS_PICTURE_ONLY_CHATS = "picture_only_chats"

/** App lock hides the messages from everyone but the owner, so the recents
 *  thumbnail and screenshots are covered by it as well as by privacy mode. */
internal fun hidesWindowContent(privacyModeEnabled: Boolean, appLockEnabled: Boolean): Boolean =
    privacyModeEnabled || appLockEnabled

class MainActivity : FragmentActivity() {

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
            if (grants[Manifest.permission.READ_SMS] == true) {
                val repo = (application as MessagesApplication).repository
                if (repo.needsInitialImport) repo.requeryFromSystem()
            }
            // The contacts role is asked for on the screen that needs it, after
            // the ViewModel's first read; without this the new-chat pickers stay
            // empty until a contacts change or a restart (#405 follow-up).
            if (grants[Manifest.permission.READ_CONTACTS] == true) {
                // The list resolves avatars before this screen asks for the
                // address book; a lookup that failed without the permission is
                // not cached any more, but the successful reads before the
                // grant still stored "no photo" for every row. Drop them so the
                // grant is visible without a restart.
                // The first import stored numbers as names, because it ran
                // before the address book was readable: rewrite them now, or
                // the list shows numbers until the next resume five minutes on.
                (application as com.redpantyhose.messages_minus.MessagesApplication)
                    .repository.apply {
                        invalidateContactNames()
                        refreshContactNames()
                        observeContactChanges()
                    }
                androidx.lifecycle.ViewModelProvider(this)[AppViewModel::class.java].reloadContacts()
            }
            if (Build.VERSION.SDK_INT >= 33 &&
                grants[Manifest.permission.POST_NOTIFICATIONS] == false
            ) {
                android.widget.Toast.makeText(
                    this,
                    getString(R.string.notifications_disabled),
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
        }

    private val defaultSmsLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            // The role dialog has just resolved, either way: whatever it did
            // not hand over silently is asked for now, and only that.
            requestMissingSmsPermissions()
        }

    private var navRoute by androidx.compose.runtime.mutableStateOf("list")
    // A group created from the New group picker waits on the naming screen
    // before the chat opens.
    /** The people picked in the group picker, carried into the naming step. */
    private var namingAddresses by androidx.compose.runtime.mutableStateOf(listOf<String>())
    private var pendingOpenAddress by androidx.compose.runtime.mutableStateOf<String?>(null)
    /** Another app asked to text this one person, so a group they are in won't do. */
    private var openPrivately = false
    private var pendingOpenConversationId by androidx.compose.runtime.mutableStateOf<Long?>(null)
    private var pendingShareBody by androidx.compose.runtime.mutableStateOf("")
    private var pendingShareMedia by androidx.compose.runtime.mutableStateOf<List<Uri>>(emptyList())
    private var stagedMediaProbe by androidx.compose.runtime.mutableStateOf<List<Uri>>(emptyList())

    /**
     * The conversation this window is showing. Held on the activity, not in the
     * composition: the App lock gate stops composing the content when it re-arms
     * on resume, and a remembered id went with it — the chat then came back as a
     * blank conversation with no name (#354).
     */
    private var chatId by androidx.compose.runtime.mutableStateOf(-1L)

    /**
     * Whether this window is behind App lock, held in Compose state rather than
     * in a local: the gate turns the setting off when the device has no
     * credential, and the probe that enables it on an emulator lands on the
     * running instance through `onNewIntent`. A value captured once would leave
     * the gate deciding on a setting that no longer exists.
     */
    private var appLockEnabled by androidx.compose.runtime.mutableStateOf(false)

    private var lastResumeTime = 0L
    /** The ask to become the default SMS app, raised from [onResume]. */
    private var showDefaultSmsDialog by androidx.compose.runtime.mutableStateOf(false)
    /** The warning that notifications are off, raised from [onResume]. */
    private var showNotificationsOffDialog by androidx.compose.runtime.mutableStateOf(false)

    @androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyFakeDualSim(intent)
        applyBackupProbe(intent)
        applyBackupExportProbe(intent)
        applyMmsRecheckProbe(intent)
        applyMmsDownloadProbe(intent)
        applyTransferLogProbe(intent)
        applyImeProbe(intent)
        enableEdgeToEdge()
        // The role is asked for first; it hands over the whole SMS set on its
        // own, so anything still missing is only asked for once it has had
        // its say. An install that already holds the role has no dialog
        // coming, so its one-time ask (notifications) happens here.
        if (smsRoleHeld()) requestMissingSmsPermissions()

        // The application parks a database written by a newer build (see
        // DatabaseCompatibility.setAside) and starts this one on a fresh file;
        // the notice about what happened is shown over the first screen.
        val newerData = DatabaseCompatibility.pendingNotice(this)

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            val display = window.context.display
            val current = display.mode.let {
                DisplayModeInfo(
                    it.modeId, it.physicalWidth, it.physicalHeight, it.refreshRate
                )
            }
            val modes = display.supportedModes.map {
                DisplayModeInfo(
                    it.modeId, it.physicalWidth, it.physicalHeight, it.refreshRate
                )
            }
            DisplayModeSelector
                .bestModeId(current, modes)
                ?.let { window.attributes.preferredDisplayModeId = it }
        }

        val bootVm = androidx.lifecycle.ViewModelProvider(this)[AppViewModel::class.java]
        applyAppLockProbe(intent, bootVm)
        followWindowProtection(bootVm.settings)

        // Script hooks: --es set_theme dark|light|system, --ez open_settings true, --ez privacy_mode true|false
        applyThemeProbe(intent, bootVm)
        applyPrivacyModeProbe(intent, bootVm)
        applyLockSessionProbe(intent)
        applyWidgetProbe(intent, bootVm)
        // A rebuilt activity still holds the intent it was started with. Reading
        // it again would share the same content a second time.
        if (savedInstanceState == null) {
            bootVm.trashChatsThatLostTheirPictures()
            applyRoute(intent)
        } else {
            restoreRoute(savedInstanceState)
        }

        setContent {
            val vm: AppViewModel = viewModel()
            var newerDataNotice by remember { mutableStateOf(newerData) }
            newerDataNotice?.let { notice ->
                NewerDataDialog(
                    notice = notice,
                    onDismiss = {
                        DatabaseCompatibility.clearNotice(this@MainActivity)
                        newerDataNotice = null
                    }
                )
            }
            // One prompt per unlocked session, not one per activity (#354
            // follow-up): sharing a text or rotating the screen used to ask
            // for a fingerprint again.
            var appUnlocked by remember {
                mutableStateOf(
                    AppLockGate.allowsContent(
                        appLockEnabled,
                        LockSession.isUnlocked()
                    )
                )
            }
            var lockNotAvailable by remember { mutableStateOf(false) }

            // The session can end while this window is open: the screen going off
            // does exactly that, and an activity that is already built is never
            // rebuilt by it. Re-reading the session on resume re-arms the gate.
            // Resume, not the screen-off broadcast itself: flipping this while the
            // window is stopped would put a BiometricPrompt on a paused activity,
            // whose error path finishes the activity.
            val lockLifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current
            DisposableEffect(lockLifecycle) {
                val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                    if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME &&
                        !AppLockGate.allowsContent(
                            appLockEnabled,
                            LockSession.isUnlocked()
                        )
                    ) {
                        android.util.Log.d("LockSession", "regate=true")
                        appUnlocked = false
                    }
                }
                lockLifecycle.lifecycle.addObserver(observer)
                onDispose {
                    lockLifecycle.lifecycle.removeObserver(observer)
                }
            }

            if (appLockEnabled && !appUnlocked) {
                LaunchedEffect(Unit) {
                    if (LockSession.isUnlocked()) {
                        android.util.Log.d("LockSession", "prompt=skipped")
                        appUnlocked = true
                        return@LaunchedEffect
                    }
                    android.util.Log.d("LockSession", "prompt=shown")
                    // CryptoObject-proven unlock (shared with the Settings
                    // toggle): a bare success callback can be flipped by
                    // UI-hooking, so the session is granted only after the
                    // returned cipher completes a real crypto operation.
                    verifyForAppUnlock(this@MainActivity) { verdict ->
                        when (verdict) {
                            AppLockVerdict.Verified -> {
                                LockSession.grant()
                                android.util.Log.d("LockSession", "unlocked=true")
                                appUnlocked = true
                            }
                            AppLockVerdict.Rejected -> finish()
                            AppLockVerdict.NoScreenLock -> {
                                // No credential to verify against (no fingerprint/PIN,
                                // or no auth hardware): the lock could not actually
                                // protect anything, so let this session through
                                // instead of stranding the user behind an inert lock.
                                // Deliberately NOT persisted: a temporary
                                // HW_UNAVAILABLE must not permanently disable App
                                // lock — only the verified Settings toggle may do
                                // that. The gate re-arms next cold start.
                                appLockEnabled = false
                                lockNotAvailable = true
                            }
                        }
                    }
                }
            }

            if (!appUnlocked) {
                if (lockNotAvailable) {
                    MessagesTheme(
            mode = vm.themeMode,
        ) {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = MaterialTheme.colorScheme.background
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(56.dp)
                                )
                                Spacer(Modifier.height(24.dp))
                                Text(
                                    stringResource(R.string.lock_off),
                                    style = MaterialTheme.typography.headlineSmall,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    stringResource(R.string.lock_error_no_screen_lock),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(32.dp))
                                Button(onClick = {
                                    val lockIntent = Intent(Settings.ACTION_BIOMETRIC_ENROLL)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    try {
                                        startActivity(lockIntent)
                                    } catch (_: android.content.ActivityNotFoundException) {
                                        startActivity(
                                            Intent(Settings.ACTION_SECURITY_SETTINGS)
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                }) { Text(stringResource(R.string.lock_turn_on)) }
                                Spacer(Modifier.height(8.dp))
                                TextButton(onClick = { appUnlocked = true }) { Text(stringResource(R.string.lock_got_it)) }
                            }
                        }
                    }
                }
                return@setContent
            }

            MessagesTheme(
            mode = vm.themeMode,
        ) {
                // The home-list query that opened the chat, so the chat can
                // highlight and scroll to the matching message. Null for every
                // other way into a chat (new, scheduled, spam, intent).
                var chatSearchQuery by remember { mutableStateOf<String?>(null) }
                var detailsId by remember { mutableStateOf(-1L) }
                // Where the add-people picker returns to. Opened from a chat it
                // goes back to the chat; from contact details, to the details.
                var addPeopleReturn by remember { mutableStateOf("details") }
                // Hoisted above the AnimatedContent so every settings screen keeps
                // its scroll position when navigating into a nested screen and
                // back; inline remember* state would be rebuilt at 0 on re-entry.
                val settingsScroll = rememberScrollState()
                val advancedScroll = rememberScrollState()
                val aboutScroll = rememberScrollState()
                val contactDetailsScroll = rememberScrollState()
                val inboxScroll = rememberScrollState()
                val trashConversationList = rememberLazyListState()
                val trashMessageList = rememberLazyListState()
                val spamConversationList = rememberLazyListState()

                // Entering Settings from the list starts at the top; returning from
                // a sub-screen keeps the position, so #265 stays fixed.
                var lastRoute by androidx.compose.runtime.remember {
                    androidx.compose.runtime.mutableStateOf("list")
                }
                androidx.compose.runtime.LaunchedEffect(navRoute) {
                    if (ScrollReset.shouldResetToTop(lastRoute, navRoute)) {
                        settingsScroll.scrollTo(0)
                    }
                    lastRoute = navRoute
                }

                androidx.compose.runtime.LaunchedEffect(navRoute) {
                    if (!ShareRoute.keepsShare(navRoute)) dropShare(vm)
                }

                // Contacts are asked for at the first screen that needs them,
                // not at launch: a new chat, a contact's details, or adding
                // people to a group. The list renders raw numbers until then,
                // so nothing else has to wait on the answer.
                androidx.compose.runtime.LaunchedEffect(navRoute) {
                    if (navRoute in CONTACTS_ROUTES &&
                        checkSelfPermission(Manifest.permission.READ_CONTACTS) !=
                        PackageManager.PERMISSION_GRANTED
                    ) {
                        permissionLauncher.launch(arrayOf(Manifest.permission.READ_CONTACTS))
                    }
                }


                androidx.compose.runtime.LaunchedEffect(pendingOpenAddress) {
                    val addr = pendingOpenAddress ?: return@LaunchedEffect
                    val repo = (application as com.redpantyhose.messages_minus.MessagesApplication).repository
                    val id = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        repo.conversationIdForAddress(addr).takeUnless { openPrivately }
                            ?: repo.getOrCreateConversation(addr)
                    }
                    chatId = id
                    chatSearchQuery = null
                    navRoute = if (id > 0) "chat" else "list"
                    pendingOpenAddress = null
                    openPrivately = false
                }

                androidx.compose.runtime.LaunchedEffect(pendingOpenConversationId) {
                    val id = pendingOpenConversationId ?: return@LaunchedEffect
                    chatId = id
                    chatSearchQuery = null
                    navRoute = if (id > 0) "chat" else "list"
                    pendingOpenConversationId = null
                }

                if (showNotificationsOffDialog) {
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = { showNotificationsOffDialog = false },
                        title = { DialogText(stringResource(R.string.notifications_off_title)) },
                        text = { DialogText(stringResource(R.string.notifications_off_message)) },
                        confirmButton = {
                            androidx.compose.material3.TextButton(onClick = {
                                showNotificationsOffDialog = false
                                startActivity(
                                    android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                        .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, packageName)
                                )
                            }) { androidx.compose.material3.Text(stringResource(R.string.notifications_off_open)) }
                        },
                        dismissButton = {
                            androidx.compose.material3.TextButton(onClick = { showNotificationsOffDialog = false }) {
                                androidx.compose.material3.Text(stringResource(R.string.lock_not_now))
                            }
                        }
                    )
                }

                if (showDefaultSmsDialog) {
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = { showDefaultSmsDialog = false },
                        title = {
                            val title = stringResource(R.string.default_sms_title)
                            androidx.compose.material3.Text(
                                title,
                                style = directionalStyle(
                                    androidx.compose.material3.LocalTextStyle.current, title
                                )
                            )
                        },
                        text = {
                            val message = stringResource(R.string.default_sms_message)
                            androidx.compose.material3.Text(
                                message,
                                style = directionalStyle(
                                    androidx.compose.material3.LocalTextStyle.current, message
                                )
                            )
                        },
                        confirmButton = {
                            androidx.compose.material3.TextButton(onClick = {
                                showDefaultSmsDialog = false
                                val roleManager = getSystemService(RoleManager::class.java)
                                if (roleManager.isRoleAvailable(RoleManager.ROLE_SMS)) {
                                    defaultSmsLauncher.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_SMS))
                                } else {
                                    // Roles are absent on some OEM builds. The legacy
                                    // picker still works there; without this the
                                    // button did nothing at all.
                                    defaultSmsLauncher.launch(
                                        android.content.Intent(
                                            android.provider.Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT
                                        ).putExtra(
                                            android.provider.Telephony.Sms.Intents.EXTRA_PACKAGE_NAME,
                                            packageName
                                        )
                                    )
                                }
                            }) { androidx.compose.material3.Text(stringResource(R.string.default_sms_set)) }
                        },
                        dismissButton = {
                            androidx.compose.material3.TextButton(onClick = {
                                showDefaultSmsDialog = false
                                // Declining the role leaves the SMS set
                                // ungranted, so it is asked for now rather
                                // than the app staying unusable in silence.
                                requestMissingSmsPermissions()
                            }) {
                                androidx.compose.material3.Text(stringResource(R.string.lock_not_now))
                            }
                        }
                    )
                }

                if (vm.pendingCrashReports.value.isNotEmpty()) {
                    CrashReportDialog(
                        reportCount = vm.pendingCrashReports.value.size,
                        onExportZip = {
                            vm.exportCrashReports { ok ->
                                if (ok) android.widget.Toast.makeText(
                                    this@MainActivity,
                                    getString(R.string.crash_report_saved),
                                    android.widget.Toast.LENGTH_LONG
                                ).show()
                            }
                        },
                        onCopy = { vm.copyCrashReports() },
                        onDelete = { vm.clearCrashReports() }
                    )
                }

                if (vm.showArchiveInboundChoice.value) {
                    ArchiveInboundChoiceDialog(
                        onBringToInbox = { vm.saveArchiveInboundChoice(false) },
                        onKeepArchived = { vm.saveArchiveInboundChoice(true) }
                    )
                }

                // Single back dispatcher for all routes; child screen BackHandlers win.
                androidx.activity.compose.BackHandler(enabled = navRoute != "list") {
                    when (navRoute) {
                        "list" -> navRoute = "chat"
                        "opening" -> navRoute = "list"
                        "details" -> navRoute = "chat"
                        "add-people" -> navRoute = "details"
                        "transfer-log" -> navRoute = "advanced"
                        "trash" -> navRoute = "settings"
                        "inbox" -> navRoute = "settings"
                        "new-group" -> navRoute = "new"
                        "group-name" -> navRoute = "new-group"
                        "notif-settings" -> navRoute = "settings"
                        "permissions" -> navRoute = "settings"
                        "auto-delete" -> navRoute = "advanced"
                        "advanced" -> navRoute = "settings"
                        "about" -> navRoute = "settings"
                        "spam" -> navRoute = "settings"
                        else -> navRoute = "list"
                    }
                }

                val routeDepth = mapOf("list" to 0, "opening" to 0, "chat" to 1, "details" to 2, "new" to 1, "settings" to 1, "trash" to 2, "spam" to 2, "inbox" to 2,
                        "advanced" to 2, "about" to 2,
                        "new-group" to 2,
                        "group-name" to 2,
                        "notif-settings" to 2, "permissions" to 2, "setup" to 0, "auto-delete" to 3,
                        "transfer-log" to 3,
                        "add-people" to 3, "mms-check" to 3, "scheduled" to 2)
                val reduceMotion = LocalReduceMotion.current

                // #478: a phone keeps the list behind and the route stack over
                // it, the way it always has. At an expanded width the two become
                // peers: the list keeps its own column and the route stack gets
                // the rest, so opening a chat no longer throws the list away.
                val windowSizeClass = calculateWindowSizeClass(this@MainActivity)
                val twoPaneLayout =
                    windowSizeClass.widthSizeClass == WindowWidthSizeClass.Expanded
                val listWeight = 0.4f

                val conversationList: @Composable () -> Unit = {
                    ConversationsScreen(
                        vm = vm,
                        onOpenConversation = { id, query ->
                            NotificationHelper
                                .clearConversationNotification(this@MainActivity, id)
                            chatId = id
                            chatSearchQuery = handoffSearchQuery(query)
                            navRoute = "chat"
                        },
                        onNewChat = { navRoute = "new" },
                        onOpenSettings = { navRoute = "settings" },
                        inFront = navRoute == "list",
                    )
                }

                val routePane: @Composable (Modifier) -> Unit = { paneModifier ->
                    val takesShare = ShareRoute.reachesChat(
                        navRoute,
                        lookupPending = pendingOpenAddress != null || pendingOpenConversationId != null
                    )
                    AnimatedContent(
                        targetState = navRoute,
                        transitionSpec = {
                            // Permanent marker: the chat-close regression script reads
                            // this and the teardown line to prove the exit window is
                            // not skipped.
                            android.util.Log.d("NavTransition", "$initialState to $targetState")
                            val from = routeDepth[initialState] ?: 0
                            val to = routeDepth[targetState] ?: 0
                            // A conversation opens as a container: the sheet
                            // inside ChatScreen unrolls and its rows rise while
                            // the screen itself fades in place. Contact details
                            // does the same from the chat bar it belongs to.
                            // Every other route is a page push, played short on
                            // both edges so the pages read as a stack rather
                            // than a carousel.
                            val containerOut =
                                initialState == "chat" || initialState == "details" ||
                                    (initialState == "list" && targetState == "chat")
                            val containerIn =
                                targetState == "chat" || targetState == "details" ||
                                    (targetState == "list" && initialState == "chat")
                            ContainerTransform.run {
                                routeTransition(
                                    reduceMotion = reduceMotion,
                                    containerIn = containerIn,
                                    containerOut = containerOut,
                                    forward = to > from,
                                )
                            }
                        },
                        modifier = paneModifier,
                        label = stringResource(R.string.access_nav)
                    ) { target ->
                        if (target == "list") {
                            // A phone draws the list underneath this stack, so
                            // this pane must stay transparent there: an opaque
                            // surface here covered the whole inbox and left the
                            // screen black while the list was still composed
                            // underneath it. Only a split window owns this pane,
                            // and only it gets the empty-state card.
                            if (twoPaneLayout) {
                                androidx.compose.foundation.layout.Box(
                                    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface),
                                    contentAlignment = Alignment.Center
                                ) {
                                    androidx.compose.material3.Text(
                                        text = stringResource(R.string.two_pane_empty),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 24.dp)
                                    )
                                }
                            } else {
                                androidx.compose.foundation.layout.Box(Modifier.fillMaxSize())
                            }
                        } else {
                            androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
                                when (target) {
                                    "opening" -> androidx.compose.foundation.layout.Box(Modifier.fillMaxSize())
                                    "new" -> NewChatScreen(
                                        vm = vm,
                                        onBack = {
                                            dropShare(vm)
                                            navRoute = "list"
                                        },
                                        onPick = { address, name ->
                                            vm.openOrCreate(address, name) { id ->
                                                chatId = id
                                                chatSearchQuery = null
                                                navRoute = "chat"
                                            }
                                        },
                                        onNewGroup = { navRoute = "new-group" }
                                    )
                                    "new-group" -> NewGroupScreen(
                                        vm = vm,
                                        initialChosen = namingAddresses,
                                        onBack = {
                                            namingAddresses = emptyList()
                                            navRoute = "new"
                                        },
                                        onCreate = { addresses ->
                                            // Next only remembers the people: the
                                            // thread is created when the name step
                                            // is finished, so Back can return to
                                            // the picker with the chips still set.
                                            namingAddresses = addresses
                                            navRoute = "group-name"
                                        }
                                    )
                                    "group-name" -> GroupNameScreen(
                                        addresses = namingAddresses,
                                        onDone = { name ->
                                            vm.createGroup(namingAddresses) { id ->
                                                if (name.isNotBlank()) vm.setGroupTitle(id, name)
                                                namingAddresses = emptyList()
                                                chatId = id
                                                chatSearchQuery = null
                                                navRoute = "chat"
                                            }
                                        },
                                        onBack = { navRoute = "new-group" }
                                    )
                                    "settings" -> SettingsScreen(
                                        vm = vm,
                                        onBack = { navRoute = "list" },
                                        onOpenTrash = { navRoute = "trash" },
                                        onOpenAdvanced = { navRoute = "advanced" },
                                        onOpenSpamBlocked = { navRoute = "spam" },
                                        onOpenInbox = { navRoute = "inbox" },
                                        onOpenScheduled = { navRoute = "scheduled" },
                                        onOpenAbout = { navRoute = "about" },
                                        onOpenNotifications = { navRoute = "notif-settings" },
                                        onOpenPermissions = { navRoute = "permissions" },
                                        scrollState = settingsScroll
                                    )
                                    "inbox" -> InboxSettingsScreen(
                                        vm = vm,
                                        onBack = { navRoute = "settings" },
                                        scrollState = inboxScroll
                                    )
                                    "advanced" -> AdvancedSettingsScreen(
                                        vm = vm,
                                        onBack = { navRoute = "settings" },
                                        onOpenAutoDelete = { navRoute = "auto-delete" },
                                        onOpenMmsCheck = { navRoute = "mms-check" },
                                        onOpenTransferLog = { navRoute = "transfer-log" },
                                        scrollState = advancedScroll
                                    )
                                    "transfer-log" -> TransferLogScreen(
                                        entries = vm.transferLog.value,
                                        onBack = { navRoute = "advanced" },
                                        onClear = { vm.clearTransferLog() }
                                    )
                                    "about" -> AboutScreen(
                                        requestDiagnostics = { onReady -> vm.diagnosticsReport(onReady) },
                                        onBack = { navRoute = "settings" },
                                        scrollState = aboutScroll
                                    )
                                    "scheduled" -> ScheduledMessagesScreen(
                                        vm = vm,
                                        onEditScheduledBody = { id, body -> vm.editScheduledMessageBody(id, body) },
                                        onBack = { navRoute = "settings" },
                                        onOpenChat = { id ->
                                            chatId = id
                                            chatSearchQuery = null
                                            navRoute = "chat"
                                        }
                                    )
                                    "mms-check" -> MmsSupportScreen(
                                        onBack = { navRoute = "advanced" }
                                    )
                                    "permissions" -> PermissionsSettingsScreen(
                                        vm = vm,
                                        onBack = { navRoute = "settings" }
                                    )
                                    "setup" -> PermissionSetupRoute(
                                        vm = vm,
                                        onDone = { navRoute = "list" }
                                    )
                                    "notif-settings" -> NotificationSettingsScreen(
                                        vm = vm,
                                        onBack = { navRoute = "settings" }
                                    )
                                    "auto-delete" -> AutoDeleteSettingsScreen(
                                        vm = vm,
                                        onBack = { navRoute = "advanced" }
                                    )
                                    "trash" -> TrashScreen(
                                        vm = vm,
                                        onBack = { navRoute = "settings" },
                                        conversationListState = trashConversationList,
                                        messageListState = trashMessageList
                                    )
                                    "spam" -> SpamBlockedScreen(
                                        vm = vm,
                                        onBack = { navRoute = "settings" },
                                        conversationListState = spamConversationList
                                    )
                                    "details" -> ContactDetailsScreen(
                                        vm = vm,
                                        conversationId = detailsId,
                                        onBack = { navRoute = "chat" },
                                        onAddPeople = { addPeopleReturn = "details"; navRoute = "add-people" },
                                        scrollState = contactDetailsScroll
                                    )
                                    "add-people" -> AddPeopleScreen(
                                        vm = vm,
                                        conversationId = detailsId,
                                        onBack = { navRoute = addPeopleReturn },
                                        onDone = { picked ->
                                            // People added to a group join it;
                                            // people added to a 1:1 start a new
                                            // group thread. Either way, land in
                                            // that group's chat — back from there
                                            // goes to the list, never the old 1:1.
                                            vm.finishAddPeople(detailsId, picked) { id ->
                                                if (id > 0) {
                                                    chatId = id
                                                    navRoute = "chat"
                                                }
                                            }
                                        }
                                    )
                                    // One chat, one screen state: without the key, a chat
                                    // opened over another took over its typed text,
                                    // picked pictures and selection.
                                    else -> key(chatId) { ChatScreen(
                                        vm = vm,
                                        conversationId = chatId,
                                        searchQuery = chatSearchQuery,
                                        initialDraft = if (takesShare) pendingShareBody else "",
                                        initialMedia = if (takesShare) pendingShareMedia else emptyList(),
                                        initialStagedMedia = stagedMediaProbe,
                                        onBack = {
                                            dropShare(vm)
                                            stagedMediaProbe = emptyList()
                                            navRoute = "list"
                                        },
                                        // Leaving for contact details consumes the
                                        // search handoff. ChatScreen lives inside
                                        // AnimatedContent and is disposed on the
                                        // route change, so coming back built a fresh
                                        // one that re-read this same query and replayed
                                        // the highlight on the message. Every other
                                        // route out of a chat already clears it.
                                        onOpenDetails = {
                                            detailsId = chatId
                                            chatSearchQuery = null
                                            navRoute = "details"
                                        },
                                        onAddPeople = {
                                            detailsId = chatId
                                            addPeopleReturn = "chat"
                                            navRoute = "add-people"
                                        },
                                        onInitialDraftConsumed = { pendingShareBody = "" },
                                        onInitialMediaConsumed = { pendingShareMedia = emptyList() },
                                        onInitialStagedMediaConsumed = { stagedMediaProbe = emptyList() }
                                    ) }
                                }
                            }
                        }
                    }
                }

                // One place in the composition for both layouts. Turning a large
                // phone switches between them, and what a screen saved, a picker
                // still open included, is only found again under the same place.
                val latestPane by rememberUpdatedState(routePane)
                val steadyPane = remember { movableContentOf<Modifier> { latestPane(it) } }

                if (twoPaneLayout) {
                    androidx.compose.foundation.layout.Row(Modifier.fillMaxSize()) {
                        androidx.compose.foundation.layout.Box(
                            Modifier.weight(listWeight).fillMaxSize()
                        ) { conversationList() }
                        androidx.compose.material3.VerticalDivider()
                        androidx.compose.foundation.layout.Box(
                            Modifier.weight(1f - listWeight).fillMaxSize()
                        ) { steadyPane(Modifier.fillMaxSize()) }
                    }
                } else {
                    val listProgress = remember { androidx.compose.animation.core.Animatable(1f) }
                    val containerOpening = navRoute == "chat" || navRoute == "details"
                    val rowsReduceMotion = reduceMotion
                    LaunchedEffect(containerOpening) {
                        if (rowsReduceMotion) listProgress.snapTo(if (containerOpening) 0f else 1f)
                        else if (containerOpening) listProgress.snapTo(0f)
                        else listProgress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(
                                durationMillis = ContainerTransform.durationMs(false),
                                easing = Motion.emphasizedDecelerate(false)
                            )
                        )
                    }
                    val openedRow by vm.conversations.collectAsState(
                        initial = emptyList<Conversation>()
                    )
                    val openedFrom = remember(navRoute, openedRow) {
                        if (containerOpening) openedRow.indexOfFirst { it.id == chatId } else -1
                    }
                    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
                        androidx.compose.runtime.CompositionLocalProvider(
                            LocalContainerProgress provides listProgress.value,
                            LocalListRowSpread provides
                                ListRowSpread(openedFrom, rowsReduceMotion)
                        ) {
                            conversationList()
                        }
                        steadyPane(Modifier.fillMaxSize())
                    }
                }
            }
        }
    }

    /** The query to carry from the conversation list into the chat. A number
     *  query identifies the conversation but has no message hit to scroll to or
     *  highlight, so the chat opens on its newest message instead (issue #284). */
    private fun handoffSearchQuery(query: String): String? {
        val q = query.trim()
        return q.takeUnless { it.isBlank() || AddressIdentity.isNumberQuery(it) }
    }

    private fun smsRoleHeld(): Boolean = DefaultSmsCheck.isDefault(this)

    /** Routes that cannot do their job without the address book. */
    private val CONTACTS_ROUTES = setOf("new", "details", "add-people")

    /** Asks for what the default-SMS role did not already hand over: the SMS
     *  set only when the role was declined, notifications where the OS makes
     *  them runtime, and never contacts — those wait for the first screen
     *  that actually needs them. */
    private fun requestMissingSmsPermissions() {
        val needed = LaunchPermissions.stillNeeded(
            smsRoleHeld(), Build.VERSION.SDK_INT
        ) { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
        if (needed.isNotEmpty()) permissionLauncher.launch(needed.toTypedArray())
    }

    override fun onResume() {
        super.onResume()
        ForegroundTracker.setAppForeground(true)
        val repo = (application as MessagesApplication).repository
        // import right away once SMS access appears (default-app role, dialog)
        if (checkSelfPermission(Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED &&
            repo.needsInitialImport
        ) {
            repo.requeryFromSystem()
            // A fresh install imports the whole history right here — SMS access
            // only exists from this point on — so the channels that already
            // exist for those chats have to be matched up after the import, not
            // at Application.onCreate where the database was still empty (#339).
            NotificationHelper.reconcileAsync(this)
        }
        val now = System.currentTimeMillis()
        // The first start walks through every permission once (#28); the
        // single asks below wait until that page is done.
        val setupPending = PermissionStatus
            .showSetup(repo.settings.permissionsSetupSeen)
        if (setupPending && navRoute == "list") navRoute = "setup"
        // Checked on every return to the app: once another app holds the SMS
        // role, incoming messages stop arriving here while sending still works.
        if (setupPending) {
            showDefaultSmsDialog = false
            showNotificationsOffDialog = false
        } else if (DefaultSmsCheck.shouldAsk(smsRoleHeld(), defaultSmsAskedAt, now)) {
            defaultSmsAskedAt = now
            showDefaultSmsDialog = true
        } else if (smsRoleHeld()) {
            showDefaultSmsDialog = false
            // With notifications off every text arrives silently (#10). Asked
            // only once the role is held, so the two asks never stack.
            val notificationsOn = androidx.core.app.NotificationManagerCompat.from(this).areNotificationsEnabled()
            // Not in the minute after the default-SMS ask: the permission
            // request that follows the role grant gets to run first.
            val afterRoleAsk = defaultSmsAskedAt != 0L && now - defaultSmsAskedAt < 60_000L
            if (!afterRoleAsk &&
                DefaultSmsCheck.shouldAsk(notificationsOn, notificationsAskedAt, now)
            ) {
                notificationsAskedAt = now
                showNotificationsOffDialog = true
            } else if (notificationsOn) {
                showNotificationsOffDialog = false
            }
        }
        if (now - lastResumeTime > 5 * 60_000L) {
            repo.syncFromSystem()
            repo.refreshContactNames()
            // Started here too, because on a fresh install the observer is
            // registered in Application.onCreate only if SMS access was already
            // granted; this covers access granted from the permission dialog.
            repo.observeProviderChanges()
            lastResumeTime = now
        }
        // Registered outside the 5-minute gate: a contact edited while the app is
        // in front must reach the list without a resume, which is what #317 is
        // about.
        repo.observeContactChanges()
        // A SIM swap or carrier change alters the MMS size and image limits, so the
        // cached carrier config is dropped rather than pinned to the old SIM.
        MmsFacade.profiles(this).invalidate()
        // Catch MMS whose WAP push was missed (e.g. the app was not the default
        // handler at the time); they stay announced in the provider until fetched.
        // Off the main thread: it reads the provider and prunes staging files.
        val app = applicationContext
        lifecycleScope.launch(Dispatchers.IO) {
            val _ = runCatching { MmsDownloader.requestPending(app) }
            val _ = runCatching { DeferredMms.resendWaiting(app) }
        }
    }

    override fun onPause() {
        ForegroundTracker.setAppForeground(false)
        super.onPause()
    }

    /** The probes below are for debug builds only: this activity is exported, so
     *  without the gate any installed app could drive them. */
    private val isDebugBuild: Boolean get() = DevTools.shown(this)

    private fun applyThemeProbe(intent: Intent, vm: AppViewModel) {
        if (!isDebugBuild) return
        val theme = intent.getStringExtra("set_theme") ?: return
        if (theme in setOf("dark", "light", "system")) vm.themeMode = theme
    }

    /** Debug builds only: `--ez fake_dual_sim true` makes the app see two fake
     *  SIMs so the dual-SIM UI can be tested on the single-SIM emulator. */
    private fun applyFakeDualSim(intent: Intent) {
        SimCards.setDebugOverride(
            intent.getBooleanExtra("fake_dual_sim", false),
            isDebugBuild
        )
    }

    /** Debug builds only: `--esa mms_stage <uri>,<uri>... --es mms_probe_to
     *  <number>` opens the chat with the media already staged, so the composer's
     *  send and retry path can be asserted on an emulator without a system
     *  photo picker (the comparison AVDs have none). `--esa` is the spelling
     *  that carries several URIs; a single `--es` is accepted as well. */
    private fun applyMmsStageProbe(intent: Intent) {
        if (!isDebugBuild) return
        val media: List<String> = intent.getStringArrayExtra("mms_stage")?.toList()
            ?: intent.getStringExtra("mms_stage")?.split(',')
            ?: return
        val to = intent.getStringExtra("mms_probe_to") ?: return
        stagedMediaProbe = media
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { android.net.Uri.parse(it) }
        android.util.Log.d("MmsStageProbe", "staged=${stagedMediaProbe.size}")
        pendingOpenAddress = to
    }

    /** Debug builds only: `--es mms_probe <media uri> --es mms_probe_to <number>`
     *  sends a single MMS so the PDU/outbox hand-off can be asserted on an
     *  emulator, which has no MMSC to actually deliver to. */
    private fun applyMmsProbe(intent: Intent) {
        if (!isDebugBuild) return
        val media = intent.getStringExtra("mms_probe") ?: return
        val to = intent.getStringExtra("mms_probe_to") ?: return
        val vm = androidx.lifecycle.ViewModelProvider(this)[AppViewModel::class.java]
        vm.openOrCreate(to, null) { id -> vm.sendMediaMessage(id, android.net.Uri.parse(media)) }
    }

    /** Debug builds only: `--ei mms_recheck_probe <resultCode>` hands the MMS
     *  downloader a synthetic completion result, so the no-data classification
     *  and the deferred re-check can be asserted on an emulator, which has no
     *  MMSC to produce a real one. `[--ei mms_recheck_probe_row <pdu id>]` aims it
     *  at a real row, for a late completion after the row was given up on (#613). */
    private fun applyMmsRecheckProbe(intent: Intent) {
        if (!isDebugBuild) return
        val code = intent.getIntExtra("mms_recheck_probe", 0)
        if (code == 0) return
        val row = intent.getIntExtra("mms_recheck_probe_row", 0).toLong()
            .takeIf { it > 0 } ?: MMS_RECHECK_PROBE_ROW
        MmsDownloader.onComplete(
            this, "content://mms/$row", code, 0, -1
        )
    }

    private companion object {
        /** A row id no real message uses, so the probe never touches one. */
        const val MMS_RECHECK_PROBE_ROW = 2_147_483_000L
        /** When the default-SMS ask last appeared; per process, so turning
         *  the phone does not ask again. */
        var defaultSmsAskedAt = 0L
        /** When the notifications-off warning last appeared; per process. */
        var notificationsAskedAt = 0L
    }

    /** Debug builds only: `--ez mms_download_probe true --ei mms_download_probe_row <pdu id>
     *  --ei mms_download_fail_next <n> [--ei mms_download_result <code>]
     *  [--ei mms_download_http <status>] [--ei mms_download_retry_ms <ms>]
     *  [--ei mms_download_notice_ms <ms>]` makes the
     *  next n downloads of that row report a failure instead of reaching the
     *  platform, shortens the retry so the give-up path — three attempts, then
     *  a report instead of a fourth request — fits in one script, and expires the
     *  download notice early so #641's unanswered transfer can be observed. An
     *  emulator has no MMSC and no line, so nothing else can produce a 504. */
    private fun applyMmsDownloadProbe(intent: Intent) {
        if (!isDebugBuild) return
        if (!intent.getBooleanExtra("mms_download_probe", false)) return
        val rowId = intent.getIntExtra("mms_download_probe_row", 0).toLong()
        val failures = intent.getIntExtra("mms_download_fail_next", 0)
        val retryMs = intent.getIntExtra("mms_download_retry_ms", -1).toLong()
        val noticeMs = intent.getIntExtra("mms_download_notice_ms", -1).toLong()
        if (rowId <= 0 || (failures <= 0 && retryMs < 0 && noticeMs < 0)) return
        MmsDownloadProbe.arm(
            failures = failures,
            rowId = rowId,
            resultCode = intent.getIntExtra("mms_download_result", 4),
            httpStatus = intent.getIntExtra("mms_download_http", 504),
            retryDelayMs = retryMs,
            noticeTimeoutMs = noticeMs,
        )
    }

    /** Debug builds only: `--es backup_probe <uri> [--es backup_probe_pin <pin>]`
     *  runs the backup restore so the end-to-end path can be asserted on an
     *  emulator, where the SAF picker is not scriptable. */
    private fun applyBackupProbe(intent: Intent) {
        if (!isDebugBuild) return
        val uri = intent.getStringExtra("backup_probe") ?: return
        val pin = intent.getStringExtra("backup_probe_pin")
        val mode = if (intent.getStringExtra("backup_probe_mode") == "merge") {
            ImportMode.MERGE
        } else {
            ImportMode.REPLACE
        }
        val vm = androidx.lifecycle.ViewModelProvider(this)[AppViewModel::class]
        vm.importDatabase(Uri.parse(uri), pin, mode) { result ->
            when (result) {
                is Repository.ImportResult.Success ->
                    android.util.Log.i("BackupProbe", "restore ok merged=${result.merged}")
                is Repository.ImportResult.Error ->
                    android.util.Log.e("BackupProbe", "restore failed: ${result.message}")
            }
        }
    }

    /** Debug builds only: `--ez backup_export_probe true [--ei backup_fail_first N]`
     *  runs a PIN backup (PIN 135790) so a regression script can observe the retry and
     *  backoff path; N forces the first N destination writes to fail. */
    private fun applyBackupExportProbe(intent: Intent) {
        if (!isDebugBuild) return
        if (!intent.getBooleanExtra("backup_export_probe", false)) return
        val failFirst = intent.getIntExtra("backup_fail_first", 0)
        if (failFirst > 0) TransferRetry.injectFailures(failFirst)
        val vm = androidx.lifecycle.ViewModelProvider(this)[AppViewModel::class]
        vm.backupDatabase("135790") { result ->
            val ok = result is Repository.ExportResult.Success
            val attempts = when (result) {
                is Repository.ExportResult.Success -> result.attempts
                is Repository.ExportResult.Error -> result.attempts
            }
            android.util.Log.i("BackupProbe", "export ok=$ok attempts=$attempts")
        }
    }

    /** Debug builds only: `--ei ime_probe_reported_bottom <px>` makes the
     *  composer's inset guard read that number as the platform's reported
     *  IME inset, the way some OEM builds report one far larger than the real
     *  keyboard — the standing way to reproduce that on an emulator whose own
     *  report is honest. */
    private fun applyImeProbe(intent: Intent) {
        if (!isDebugBuild) return
        intent.getIntExtra("ime_probe_reported_bottom", 0).takeIf { it > 0 }?.let {
            ImeGuard.debugReportedBottomPx = it
        }
    }

    /** Debug builds only: `--es transfer_log_probe` logs the stored runs, so a
     *  regression script can assert on a transfer that the UI drove itself. */
    private fun applyTransferLogProbe(intent: Intent) {
        if (!isDebugBuild) return
        if (!intent.getBooleanExtra("transfer_log_probe", false)) return
        val vm = androidx.lifecycle.ViewModelProvider(this)[AppViewModel::class]
        vm.dumpTransferLog { entries -> vm.logTransferEntries(entries) }
    }

    /**
     * Debug builds only: `--es lock_session_probe unlock|lock|query` drives the
     * app-lock session, so a script can assert its lifetime without a real
     * biometric prompt (an emulator has no enrolled fingerprint).
     */
    private fun applyLockSessionProbe(intent: Intent) {
        if (!isDebugBuild) return
        when (intent.getStringExtra("lock_session_probe")) {
            "unlock" -> {
                LockSession.grant()
                android.util.Log.d("LockSessionProbe", "unlocked=true")
            }
            "lock" -> {
                LockSession.clear()
                android.util.Log.d("LockSessionProbe", "unlocked=false")
            }
            "query" -> android.util.Log.d(
                "LockSessionProbe",
                "unlocked=${com.redpantyhose.messages_minus.data.LockSession.isUnlocked()}"
            )
        }
    }

    private fun applyPrivacyModeProbe(intent: Intent, vm: AppViewModel) {
        // Debug builds only: this probe persistently writes a privacy setting
        // from an exported activity, so any installed app could otherwise
        // switch Privacy mode off without the user opening Settings.
        if (!isDebugBuild) return
        if (intent.hasExtra("privacy_mode")) {
            (application as com.redpantyhose.messages_minus.MessagesApplication).repository.settings.privacyModeEnabled =
                intent.getBooleanExtra("privacy_mode", false)
        }
    }

    /** Debug builds only: `--ez widget_probe true` logs what the widgets would show. */
    private fun applyWidgetProbe(intent: Intent, vm: AppViewModel) {
        if (!isDebugBuild) return
        if (!intent.getBooleanExtra("widget_probe", false)) return
        val repository = (application as MessagesApplication).repository
        val appLock = vm.settings.appLockEnabled
        val privacy = vm.settings.privacyModeEnabled
        // The snapshot query is a blocking DB read, so keep it off the main thread.
        Thread {
            val conversations = kotlinx.coroutines.runBlocking {
                repository.conversations().first()
            }
            android.util.Log.d(
                "WidgetProbe",
                WidgetProbe.line(
                    conversations, appLock, privacy
                )
            )
        }.start()
    }

    /**
     * Debug builds only: `--es app_lock_probe enable|disable` sets App lock
     * without the credential check the settings toggle goes through, so a script
     * can drive the gate on an emulator that has no fingerprint or PIN enrolled.
     * It writes the real setting, exactly as the toggle does — nothing here
     * pretends an authentication happened.
     */
    private fun applyAppLockProbe(intent: Intent, vm: AppViewModel) {
        if (!isDebugBuild) return
        val probe = intent.getStringExtra("app_lock_probe") ?: return
        if (probe != "enable" && probe != "disable") return
        val enabled = probe == "enable"
        vm.settings.appLockEnabled = enabled
        appLockEnabled = enabled
        android.util.Log.d("AppLockProbe", "appLockEnabled=$enabled")
    }

    /**
     * Follows the two settings that protect the window for as long as it lives,
     * so a change in Settings needs no restart. Only a change is taken over: the
     * gate may have set [appLockEnabled] aside for this session.
     */
    private fun followWindowProtection(settings: com.redpantyhose.messages_minus.data.SettingsStore) {
        lifecycleScope.launch {
            settings.revision.map { settings.appLockEnabled }
                .distinctUntilChanged()
                .collect { appLockEnabled = it }
        }
        lifecycleScope.launch {
            settings.revision
                .map { hidesWindowContent(settings.privacyModeEnabled, settings.appLockEnabled) }
                .distinctUntilChanged()
                .collect { hidden ->
                    if (hidden) {
                        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                    } else {
                        window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                    }
                }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyFakeDualSim(intent)
        applyMmsProbe(intent)
        applyMmsStageProbe(intent)
        applyBackupProbe(intent)
        applyBackupExportProbe(intent)
        applyMmsRecheckProbe(intent)
        applyMmsDownloadProbe(intent)
        applyTransferLogProbe(intent)
        val vm = androidx.lifecycle.ViewModelProvider(this)[AppViewModel::class.java]
        applyThemeProbe(intent, vm)
        applyPrivacyModeProbe(intent, vm)
        applyAppLockProbe(intent, vm)
        applyLockSessionProbe(intent)
        applyWidgetProbe(intent, vm)
        applyRoute(intent)
    }

    /**
     * Goes to the screen, chat or share the intent asks for.
     *
     * A widget row names its conversation by id, because a group created from a
     * 1:1 keeps that contact's address, and the address route resolves back to
     * the 1:1 thread. A named recipient (`SENDTO`, a notification) opens straight
     * into that chat, while shared content with no recipient opens the picker.
     * An intent that goes somewhere replaces whatever an earlier one left
     * waiting, so old content never travels to the new destination.
     */
    private fun applyRoute(intent: Intent) {
        val screen = WidgetRoute.forExtras(
            intent.getBooleanExtra(WidgetIntents.EXTRA_OPEN_INBOX, false),
            intent.getBooleanExtra(WidgetIntents.EXTRA_OPEN_NEW_MESSAGE, false)
        ) ?: "settings".takeIf { intent.getBooleanExtra("open_settings", false) }
        val conversationId = intent.getLongExtra(WidgetIntents.EXTRA_OPEN_CONVERSATION_ID, 0L)
            .takeIf { it > 0L }
        val recipient = recipientFromIntent(intent)
        val notified = intent.getStringExtra("open_conversation_address")
        val address = (recipient ?: notified).takeIf { conversationId == null }
        // Recents starts a finished share again; its content went out the first time.
        val replayed = (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0
        val body = if (replayed) "" else shareBodyFromIntent(intent).orEmpty()
        val media = if (replayed) emptyList() else sharedMediaFromIntent(intent).orEmpty()
        val hasContent = body.isNotBlank() || media.isNotEmpty()
        if (screen == null && conversationId == null && address == null && !hasContent) return

        dropShare(androidx.lifecycle.ViewModelProvider(this)[AppViewModel::class.java])
        pendingShareBody = body
        pendingShareMedia = media
        pendingOpenConversationId = conversationId
        pendingOpenAddress = address
        openPrivately = recipient != null
        if (address != null && recipient == null) {
            NotificationHelper.clearConversationNotification(this@MainActivity, null, address)
        }
        navRoute = ShareRoute.routeFor(screen ?: navRoute, address != null, hasContent)
    }

    /** Forgets a share that no chat took over, and the copies made for it. */
    private fun dropShare(vm: AppViewModel) {
        pendingShareMedia.forEach(vm::discardCopy)
        pendingShareBody = ""
        pendingShareMedia = emptyList()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putStringArrayList(
            STATE_ATTACHMENTS,
            androidx.lifecycle.ViewModelProvider(this)[AppViewModel::class.java].attachments.save()
        )
        outState.putLong(
            STATE_CHAT, pendingOpenConversationId ?: chatId.takeIf { navRoute == "chat" } ?: 0L
        )
        outState.putString(STATE_ADDRESS, pendingOpenAddress)
        outState.putBoolean(STATE_PRIVATELY, openPrivately)
        outState.putString(STATE_SHARE_BODY, pendingShareBody)
        outState.putStringArrayList(
            STATE_SHARE_MEDIA, ArrayList(pendingShareMedia.map { it.toString() })
        )
    }

    /** The chat that was open, and a share that had not reached a chat yet. */
    private fun restoreRoute(state: Bundle) {
        androidx.lifecycle.ViewModelProvider(this)[AppViewModel::class.java]
            .attachments.restore(state.getStringArrayList(STATE_ATTACHMENTS).orEmpty())
        pendingShareBody = state.getString(STATE_SHARE_BODY).orEmpty()
        pendingShareMedia = state.getStringArrayList(STATE_SHARE_MEDIA).orEmpty().map(Uri::parse)
        pendingOpenAddress = state.getString(STATE_ADDRESS)
        openPrivately = state.getBoolean(STATE_PRIVATELY)
        chatId = state.getLong(STATE_CHAT).takeIf { it > 0L } ?: -1L
        navRoute = ShareRoute.routeFor(
            if (chatId > 0L) "chat" else "list",
            pendingOpenAddress != null,
            pendingShareBody.isNotBlank() || pendingShareMedia.isNotEmpty()
        )
    }

    /** Recipient of an external `sms:`/`smsto:`/`mms:`/`mmsto:` launch (the
     *  Contacts "Text" button), or null when the intent carries no address.
     *  Strips the `?body=` query and takes the first of any `;`/`,`-separated
     *  recipients, so the chat opens on the dialed number instead of the list. */
    private fun recipientFromIntent(intent: Intent): String? {
        val data = intent.data ?: return null
        val scheme = data.scheme?.lowercase(java.util.Locale.ROOT) ?: return null
        if (scheme !in setOf("sms", "smsto", "mms", "mmsto")) return null
        val raw = data.schemeSpecificPart?.trimStart('/') ?: return null
        val first = raw.substringBefore('?').split(';', ',').firstOrNull()?.trim().orEmpty()
        val decoded = Uri.decode(first)
        return decoded.ifBlank { null }
    }

    /**
     * Body text supplied by an external share intent.
     *
     * `sms_body` is checked first because that is what every other SMS app
     * reads and the order has to match theirs: an app that fills both it and
     * the `?body=` query means the extra, and we would otherwise take the
     * query's copy. `EXTRA_TEXT` is read on every action, not just
     * `ACTION_SEND` — a bank app firing `SENDTO` puts the receipt there.
     *
     * The result is passed through [ShareText.repairMojibake] because a sender
     * that built its URI from UTF-8 bytes read as Latin-1 hands over a body
     * that is unreadable in any script, and it is sent exactly as received.
     */
    private fun shareBodyFromIntent(intent: Intent): String? {
        val query = intent.data?.encodedQuery
        val text = intent.getStringExtra("sms_body")
            ?: ShareText.bodyFromQuery(query)
            ?: intent.getStringExtra(Intent.EXTRA_TEXT)
        return text?.let(ShareText::repairMojibake)?.trim()?.takeIf { it.isNotBlank() }
    }

    /**
     * Image URIs from a share intent, normalised to something this process can
     * still read later.
     *
     * The grant a share intent carries is tied to *this* task, so it dies with
     * the activity and the copy would be unreadable by the time the user picks
     * a recipient. Every incoming URI is therefore copied into the app's cache
     * immediately and the cache copy is what travels on. `EXTRA_STREAM` is a
     * single Uri under `ACTION_SEND` and a list under `ACTION_SEND_MULTIPLE`;
     * both are accepted, and the clip is honoured when there is no stream extra.
     * What another app may not point at is up to [ShareRoute.accepts].
     */
    private fun sharedMediaFromIntent(intent: Intent): List<Uri>? {
        val shared = when (intent.action) {
            // IntentCompat is the version-safe read: the plain getters are
            // deprecated from API 33 and the replacement only exists there.
            Intent.ACTION_SEND ->
                androidx.core.content.IntentCompat
                    .getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                    ?.let(::listOf)
                    ?: intent.clipDataUris()
            Intent.ACTION_SEND_MULTIPLE ->
                androidx.core.content.IntentCompat
                    .getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                    ?: intent.clipDataUris()
            else -> null
        }?.filter { ShareRoute.accepts(it.scheme, it.authority, "$packageName.fileprovider") }
        if (shared.isNullOrEmpty()) return null
        return shared.mapNotNull(::copyIntoCache).distinct()
    }

    @Suppress("DEPRECATION")
    private fun Intent.clipDataUris(): List<Uri> {
        val clip = clipData ?: return emptyList()
        return (0 until clip.itemCount).mapNotNull { clip.getItemAt(it)?.uri }
    }

    /**
     * Copies a shared URI into the cache, returning null if it cannot be read.
     *
     * The copy keeps the image's extension. That is load-bearing, not tidiness:
     * the stored URI is handed to Coil, which asks the resolver for a MIME type,
     * and `FileProvider` derives that type *from the file name*. An extensionless
     * copy reports no type, no decoder is chosen, and the bubble renders empty
     * even though the bytes are a perfectly good image — which is exactly what a
     * shared photo did before this was fixed.
     */
    private fun copyIntoCache(uri: Uri): Uri? {
        val dir = java.io.File(cacheDir, "shared").apply { mkdirs() }
        val file = java.io.File(dir, "share-${System.currentTimeMillis()}-${(0..9999).random()}${sharedExtension(uri)}")
        val copied = runCatching {
            contentResolver.openInputStream(uri)?.use { input ->
                file.outputStream().use { input.copyTo(it) }
                true
            } ?: false
        }.getOrDefault(false)
        if (!copied) {
            file.delete()
            return null
        }
        return androidx.core.content.FileProvider.getUriForFile(
            this, "$packageName.fileprovider", file
        )
    }

    /**
     * Extension for the cache copy, taken from the source URI's own extension
     * and otherwise from the resolved MIME type. Falls back to `.jpg`, matching
     * how the app already names an untyped attachment.
     */
    private fun sharedExtension(uri: Uri): String {
        // A segment with no dot must not become its own "extension"
        // (substringAfterLast returns the whole segment then).
        val segment = uri.lastPathSegment?.substringBefore('?')?.substringBefore('#')
        val fromPath = segment?.takeIf { it.contains('.') }
            ?.substringAfterLast('.', "")?.lowercase()
            ?.takeIf { it.isNotBlank() && it.length <= 5 && it.all(Char::isLetterOrDigit) }
        if (fromPath != null) return ".$fromPath"
        val resolved = runCatching { contentResolver.getType(uri) }.getOrNull()
        return when (MmsSupport.mime(resolved ?: "")) {
            "image/png" -> ".png"
            "image/webp" -> ".webp"
            "image/heic", "image/heif" -> ".heic"
            "image/gif" -> ".gif"
            "image/bmp" -> ".bmp"
            "video/mp4" -> ".mp4"
            "audio/mpeg" -> ".mp3"
            else -> ".jpg"
        }
    }
}

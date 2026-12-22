package com.redpantyhose.messages_minus

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.content.Intent
import android.net.Uri
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import com.redpantyhose.messages_minus.data.BackupHealth
import com.redpantyhose.messages_minus.data.LockSession
import com.redpantyhose.messages_minus.data.PhoneNumberUtils
import com.redpantyhose.messages_minus.data.PeriodicBackupScheduler
import com.redpantyhose.messages_minus.data.Repository
import com.redpantyhose.messages_minus.data.RetentionPolicy
import com.redpantyhose.messages_minus.crash.CrashReporter
import com.redpantyhose.messages_minus.data.DB_VERSION
import com.redpantyhose.messages_minus.data.DatabaseCompatibility
import com.redpantyhose.messages_minus.data.MessageImageFetcher
import com.redpantyhose.messages_minus.sms.ConversationShortcut
import com.redpantyhose.messages_minus.sms.NotificationHelper
import com.redpantyhose.messages_minus.sms.ScheduledMessageSender
import com.redpantyhose.messages_minus.sms.ScheduledNotifications
import com.redpantyhose.messages_minus.ui.PendingAttachments
import com.redpantyhose.messages_minus.widget.WidgetRefresh
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import okio.Path.Companion.toOkioPath

class MessagesApplication : Application(), SingletonImageLoader.Factory {
    lateinit var repository: Repository
        private set

    /** What waits in the composers. */
    internal val attachments = PendingAttachments<Uri>(Uri::toString, Uri::parse)

    /**
     * One image loader for the whole app, with a disk cache and the
     * provider-backed fetchers in [MessageImageFetcher].
     * Coil's default loader caches only network responses on disk, so contact
     * photos and `content://mms/part/<id>` were re-read from their providers on
     * every cold start and every memory-cache eviction.
     */
    override fun newImageLoader(context: android.content.Context): ImageLoader =
        ImageLoader.Builder(context)
            .components { add(MessageImageFetcher) }
            .memoryCache {
                MemoryCache.Builder().maxSizePercent(context, 0.25).build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(java.io.File(context.cacheDir, "image_cache").toOkioPath())
                    .maxSizePercent(0.02)
                    .build()
            }
            .build()

    /** Whether this build can open the database on the phone. */
    var database: DatabaseCompatibility.State =
        DatabaseCompatibility.State(0, 0)
        private set

    override fun onCreate() {
        super.onCreate()
        CrashReporter.install(this)
        PhoneNumberUtils.init(this)
        // Nothing may touch the database before this: a database written by a
        // newer build throws "Can't downgrade" from this very worker, which took
        // the whole process down before any screen could explain it. The
        // activity shows the explanation instead (IncompatibleDatabaseScreen).
        database = DatabaseCompatibility.check(this)
        if (database.tooNew) {
            // A database written by a newer build cannot be downgraded: opening
            // it throws and takes the process down before any screen exists.
            // Park it beside the live file and start this build on a fresh one,
            // so the app opens and can say what happened.
            DatabaseCompatibility.setAside(this, database)
            database = DatabaseCompatibility.State(
                0,
                DB_VERSION
            )
        }
        repository = Repository(this)
        // Widgets render outside the app, so nothing there subscribes to the
        // repository's flows: a change has to be pushed at them.
        repository.onChanged = { WidgetRefresh.request(this) }
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            // drop(1): the current value is not a change. Collecting it woke the
            // widgets on every process start (each SMS, alarm or broadcast).
            repository.settings.revision.drop(1).collect {
                WidgetRefresh.request(this@MessagesApplication)
            }
        }
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            repository.settings.revision
                .map { repository.settings.hidesNotificationText }
                .distinctUntilChanged()
                .drop(1)
                .collect { NotificationHelper.refreshForPrivacy(this@MessagesApplication) }
        }
        // An unlocked app-lock session ends with the screen (#354 follow-up):
        // the phone is out of the owner's hands again, which is the same moment
        // the device lock re-arms.
        registerReceiver(
            object : android.content.BroadcastReceiver() {
                override fun onReceive(context: android.content.Context?, intent: android.content.Intent?) {
                    if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                        LockSession.clear()
                        android.util.Log.d("LockSession", "unlocked=false reason=screen_off")
                    }
                }
            },
            android.content.IntentFilter(Intent.ACTION_SCREEN_OFF)
        )
        // Repair a restore that died mid-swap before anything opens the database.
        // Synchronous and before the first Activity, so the recovery cannot race
        // a reader that is about to open (and recreate) the live file.
        repository.recoverInterruptedImport()
        val startupSettings = repository.settings
        PeriodicBackupScheduler.apply(
            this,
            startupSettings.periodicBackupEnabled,
            startupSettings.periodicBackupInterval
        )
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            repository.copyConfig()
            repository.migrateParticipants()
            val s = repository.settings
            if (BackupHealth.isRetryDue(s.periodicBackupEnabled, s.lastBackupAt, s.lastBackupOk)) {
                PeriodicBackupScheduler.enqueueRetry(this@MessagesApplication)
            }
            repository.purgeRetainedSuspend(
                buckets = RetentionPolicy.activeBuckets(
                    enabled = s.retentionEnabled,
                    trash = s.retentionTrash,
                    blockedSenders = s.retentionBlockedSenders
                ),
                trashDays = s.retentionTrashDays,
                spamDays = s.retentionSpamDays
            )
            // Catches up on time rules that came due while the app was not
            // running, and arms the alarm for the next one.
            repository.applySenderCleanup()
            // skip until SMS access is granted; MainActivity re-imports then
            val syncing =
                checkSelfPermission(Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
            if (syncing) {
                repository.syncFromSystem()
                // Watch for changes made by other apps -- a wipe in SMS Import /
                // Export has to be noticed without waiting for a restart.
                repository.observeProviderChanges()
                // Contacts too, or a rename made in the phone book keeps the old
                // name until a resume clears the refresh gate (#317).
                repository.observeContactChanges()
            }
            // The three category channels exist from the first launch, so the
            // app's notification settings are never empty on a fresh install.
            // No per-chat channel is created here — those are opt-in.
            NotificationHelper
                .ensureChannels(this@MessagesApplication)
            // Chats no longer get a channel just for existing (#339 follow-up).
            // This only re-titles the ones that have one — after a restore or an
            // import the names may have changed — and drops those of chats that
            // are gone.
            // Both passes run before the repost below: migrating a channel
            // deletes and recreates it, and the platform cancels every live
            // notification on a deleted channel, so a card posted first would
            // be wiped by its own channel's migration (#604).
            NotificationHelper.syncNotificationChannels(this@MessagesApplication)
            // The badge is the sum of the app's live notifications, so unread
            // threads with no card (a restore, or a shade the OS emptied) count
            // for nothing. Post the missing ones on every cold start — a card
            // the user dismissed stays gone (BadgePolicy.shouldRepost).
            if (syncing && !repository.initialSyncDone.value) {
                // A first run's provider import is asynchronous and finishes in
                // its own finally, so wait for the threads it just found.
                repository.initialSyncDone.first { it }
            }
            // Shortcuts published before the text was hidden still carry names.
            if (repository.settings.hidesNotificationText) ConversationShortcut.removeAll(this@MessagesApplication)
            NotificationHelper
                .repostUnread(this@MessagesApplication, onlyMissing = true)
            // Reply nudges were removed. An install that had them keeps the
            // queued work, its card and its channel otherwise, and the worker
            // class no longer exists to run it. Once per install is enough:
            // starting WorkManager on every launch only for this was waste.
            if (!repository.settings.nudgeCleanupDone) {
                androidx.work.WorkManager.getInstance(this@MessagesApplication).apply {
                    cancelUniqueWork("messages-reply-nudge")
                    cancelUniqueWork("messages-reply-nudge-check")
                }
                getSystemService(android.app.NotificationManager::class.java)?.let { nm ->
                    nm.activeNotifications.filter { it.tag == "nudge" }
                        .forEach { nm.cancel(it.tag, it.id) }
                    nm.deleteNotificationChannel("messages_nudge")
                }
                repository.settings.nudgeCleanupDone = true
            }
            // Safety net, not the primary path: BootReceiver re-arms after a
            // reboot, but a missed/late boot broadcast or a re-granted
            // exact-alarm permission would otherwise leave queued rows with
            // no alarm until the next reboot. Re-arming on every start is
            // idempotent (same PendingIntent per id replaces the old alarm),
            // and past-due rows dispatch now, as at boot.
            ScheduledMessageSender.rescheduleAll(this@MessagesApplication)
            // A queued message's countdown card outlives neither a restart of
            // the app nor a killed shade entry, so the pending rows are
            // reconciled on every start (#475).
            ScheduledNotifications.sync(this@MessagesApplication)
        }
    }
}

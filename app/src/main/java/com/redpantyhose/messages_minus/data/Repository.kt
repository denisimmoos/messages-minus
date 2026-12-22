package com.redpantyhose.messages_minus.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.Environment
import android.os.Handler
import android.os.HandlerThread
import android.provider.MediaStore
import android.util.Log
import com.redpantyhose.messages_minus.sms.MmsTrace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.RandomAccessFile
import com.redpantyhose.messages_minus.sms.DelayedSends
import com.redpantyhose.messages_minus.sms.NotificationHelper
import com.redpantyhose.messages_minus.sms.ScheduledMessageSender
import com.redpantyhose.messages_minus.sms.ScheduledNotifications
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

internal const val DB_NAME = "messages.db"
private const val PRE_IMPORT_BACKUP_NAME = "pre_import_backup.db"
private const val IMPORT_TEMP_NAME = "import_temp.db"

/** How long a backup snapshot may sit in the cache before it is swept. */
private const val SNAPSHOT_TTL_MS = 60L * 60L * 1000L

/** Format label for an export, which always writes the PIN container. */
private const val PIN_FORMAT = "PIN"
private const val EXPORT_MODE = "none"

/**
 * How a backup file is encoded.
 *
 * [PIN] is the container every export writes, [RAW] a plain SQLite database.
 * Anything else is [UNKNOWN] and is refused before the live database is
 * touched.
 */
enum class BackupFormat { PIN, RAW, UNKNOWN }
enum class ImportMode { REPLACE, MERGE }

/** Log tag for backup imports. */
private const val TAG_IMPORT = "BackupImport"

/** Tag for the MMS provider-import trace; see com.redpantyhose.messages_minus.sms.MmsTrace. */
private const val TRACE = "MmsImport"

internal const val DB_VERSION = 43

class Repository(private val context: Context) {

    private var db = Db(context)
    val settings = SettingsStore(context)
    private val dbExecutor = java.util.concurrent.Executors.newSingleThreadExecutor()
    private val ioDispatcher = kotlinx.coroutines.Dispatchers.IO

    /** Runs the block on a single dedicated IO thread; the result is returned
     *  synchronously to the caller. Used by receiver/UI paths that need DB
     *  access but cannot suspend. The shared executor serializes writes so we
     *  never collide with concurrent [notifyChanged] listeners. */
    private val inRunOnIo = ThreadLocal<Boolean>()

    private fun <T> runOnIo(block: () -> T): T {
        // Already on the db thread (a nested call from inside a runOnIo task,
        // e.g. the MMS import's blocked-sender check): queueing behind
        // ourselves on a single-thread executor deadlocks, so run inline.
        if (inRunOnIo.get() == true) return block()
        val future = java.util.concurrent.CompletableFuture<T>()
        dbExecutor.execute {
            inRunOnIo.set(true)
            try { future.complete(block()) } catch (t: Throwable) { future.completeExceptionally(t) }
            finally { inRunOnIo.remove() }
        }
        return future.get()
    }

    @Volatile var viewedConversationId: Long = 0L

    /** Same as [runOnIo] but coroutine-friendly: suspends on the same single
     *  executor. Preferred over [runOnIo] from `viewModelScope`/composables. */
    private suspend inline fun <T> runOnIoAsync(crossinline block: () -> T): T =
        kotlinx.coroutines.withContext(ioDispatcher) {
            kotlinx.coroutines.suspendCancellableCoroutine<T> { cont ->
                dbExecutor.execute {
                    if (cont.isActive) {
                        inRunOnIo.set(true)
                        try { cont.resumeWith(kotlin.runCatching { block() }) }
                        catch (t: Throwable) { cont.resumeWith(kotlin.Result.failure(t)) }
                        finally { inRunOnIo.remove() }
                    }
                }
            }
        }

    private val listeners = java.util.concurrent.CopyOnWriteArrayList<() -> Unit>()

    private val _initialSyncDone = MutableStateFlow(settings.firstImportDone)

    /** True when the UI may skip the loading state. */
    val initialSyncDone: StateFlow<Boolean> = _initialSyncDone.asStateFlow()

    private val _initialSyncProgress = MutableStateFlow<Float?>(null)

    /** Null = idle; 0..1 = fraction imported this pass. */
    val initialSyncProgress: StateFlow<Float?> = _initialSyncProgress.asStateFlow()

    // One IO thread — overlapping onResume calls can't double-import
    private val syncExecutor = java.util.concurrent.Executors.newSingleThreadExecutor()

    private val notifyThread = HandlerThread("repo-notify").apply { start() }
    private val notifyHandler = Handler(notifyThread.looper)
    private val notifyRunnable = Runnable {
        listeners.forEach { it() }
        onChanged?.invoke()
        // A new message, sent or received, may push a sender past its rule.
        // A pass that changes nothing does not notify, so this cannot loop.
        if (hasSenderCleanupRules != false) {
            dbExecutor.execute {
                runCatching { applySenderCleanupBlocking() }
                    .onFailure { android.util.Log.w("SenderCleanup", "pass failed", it) }
            }
        }
    }

    // ── Tap to copy: own patterns and switched-off OTP rules (#3) ──

    @Volatile
    private var copyConfigLoaded = false

    /**
     * The current [CopyConfig]; loads it on first use and after a restore, so
     * a text that wakes the app is checked with the user's patterns.
     */
    fun copyConfig(): CopyConfig {
        if (!copyConfigLoaded) refreshCopySettings()
        return CopySettings.current
    }

    /**
     * Reads the own patterns and the OTP rule switches and publishes them to
     * the chat and the notifications. Read and publish both run on the one db
     * thread, so two quick switch taps can't publish out of order and leave
     * the older state in place.
     */
    fun refreshCopySettings() = runOnIo { publishCopySettings(readCopyPatterns()) }

    /** Guards the read-change-write of the copy switch sets in [settings]. */
    private val copySwitchLock = Any()

    /**
     * Publishes [own] with the switches. A restore calls this with the
     * patterns read on its own thread: open chats and the next notification
     * use the restored patterns at once, not only after the next app start.
     */
    private fun publishCopySettings(own: List<OwnPattern>) {
        val off = settings.otpRulesOff.mapNotNull { OtpRule.fromKey(it) }.toSet()
        val typesOff = settings.copyTypesOff
        val types = CopyType.entries.filter { it.key !in typesOff }.toSet()
        CopySettings.publish(CopyConfig(otpOff = off, own = own, types = types, autoCopy = settings.copyAuto))
        copyConfigLoaded = true
    }

    fun setOtpRuleEnabled(rule: OtpRule, enabled: Boolean) {
        synchronized(copySwitchLock) {
            val off = settings.otpRulesOff.toMutableSet()
            if (enabled) off -= rule.key else off += rule.key
            settings.otpRulesOff = off
        }
        refreshCopySettings()
    }

    fun setCopyTypeEnabled(type: CopyType, enabled: Boolean) {
        synchronized(copySwitchLock) {
            val off = settings.copyTypesOff.toMutableSet()
            if (enabled) off -= type.key else off += type.key
            settings.copyTypesOff = off
        }
        refreshCopySettings()
    }

    fun setCopyAuto(enabled: Boolean) {
        settings.copyAuto = enabled
        refreshCopySettings()
    }

    private fun readCopyPatterns(): List<OwnPattern> {
        val out = mutableListOf<OwnPattern>()
        db.readableDatabase.rawQuery(
            "SELECT id,name,regex,enabled,link FROM copy_patterns ORDER BY position,id", null
        ).use { c ->
            while (c.moveToNext()) {
                out += OwnPattern(c.getLong(0), c.getString(1), c.getString(2), c.getInt(3) != 0, c.getString(4))
            }
        }
        return out
    }

    /** Adds an own pattern; false when the limit is reached or the regex or link is not usable. */
    fun addCopyPattern(name: String, typed: String, link: String? = null): Boolean {
        val regex = CopyPatterns.clean(typed)
        val url = OwnLinks.normalize(link)
        val added = runOnIo {
            val count = readCopyPatterns().size
            if (!CopyPatterns.canAdd(count) || !usablePattern(regex, url)) return@runOnIo false
            db.writableDatabase.execSQL(
                "INSERT INTO copy_patterns(name,regex,enabled,position,link) VALUES(?,?,1,?,?)",
                arrayOf<Any?>(name.trim(), regex, count, url)
            )
            true
        }
        if (added) refreshCopySettings()
        return added
    }

    private fun usablePattern(regex: String, link: String?): Boolean =
        CopyPatterns.problemOf(regex) == null && (link == null || OwnLinks.problemOf(link, regex) == null)

    fun updateCopyPattern(id: Long, name: String, typed: String, link: String? = null): Boolean {
        val regex = CopyPatterns.clean(typed)
        val url = OwnLinks.normalize(link)
        if (!usablePattern(regex, url)) return false
        runOnIo {
            db.writableDatabase.execSQL(
                "UPDATE copy_patterns SET name=?, regex=?, link=? WHERE id=?", arrayOf<Any?>(name.trim(), regex, url, id)
            )
        }
        refreshCopySettings()
        return true
    }

    fun setCopyPatternEnabled(id: Long, enabled: Boolean) {
        runOnIo {
            db.writableDatabase.execSQL(
                "UPDATE copy_patterns SET enabled=? WHERE id=?", arrayOf<Any?>(if (enabled) 1 else 0, id)
            )
        }
        refreshCopySettings()
    }

    fun deleteCopyPattern(id: Long) {
        runOnIo { db.writableDatabase.execSQL("DELETE FROM copy_patterns WHERE id=?", arrayOf<Any?>(id)) }
        refreshCopySettings()
    }

    /**
     * Runs after the listeners whenever the data changed. The app sets this to
     * refresh the home-screen widgets, which cannot hold a flow of their own.
     */
    @Volatile
    var onChanged: (() -> Unit)? = null

    fun notifyChanged() {
        notifyHandler.removeCallbacks(notifyRunnable)
        notifyHandler.postDelayed(notifyRunnable, 100)
    }

    private fun <T> observe(block: () -> T): Flow<T> = callbackFlow {
        val update: () -> Unit = { trySend(block()) }
        listeners += update
        trySend(block())
        awaitClose { listeners.remove(update) }
    }.flowOn(Dispatchers.IO).distinctUntilChanged()

    /**
     * A group's recipients in insertion order — the order `ensureGroupTitle`
     * joined them into the generated name — so the composite avatar pairs each
     * picture with the right initial. The unit separator cannot occur in an
     * address.
     */
    private val MEMBERS_SQL =
        "COALESCE((SELECT group_concat(address, char(31)) FROM " +
            "(SELECT address FROM conversation_recipients r WHERE r.conversation_id=c.id " +
            "ORDER BY rowid)), '')"

    private fun memberList(value: String?): List<String> =
        value.orEmpty().split('\u001F').filter { it.isNotBlank() }

    /**
     * The conversations the list has already read. A screen opened from it can
     * then paint its header on the first frame: the by-id flow answers on the
     * IO dispatcher, and until it did, the chat bar showed a placeholder
     * silhouette and an empty title before swapping to the real conversation.
     */
    private val knownConversations = java.util.concurrent.ConcurrentHashMap<Long, Conversation>()

    fun cachedConversation(id: Long): Conversation? = knownConversations[id]

    private fun rememberConversations(rows: List<Conversation>) {
        rows.forEach { knownConversations[it.id] = it }
    }

    fun conversations(): Flow<List<Conversation>> = observe {
        val out = mutableListOf<Conversation>()
        db.readableDatabase.rawQuery(
            """SELECT c.id,c.address,c.name,c.snippet,c.timestamp,c.unread_count,c.last_is_me,
               c.archived,c.blocked,c.pinned,c.draft,c.draft_date,c.deleted_at,
               COALESCE(p.display_destination, c.address), c.group_title, c.group_avatar,
               $MEMBERS_SQL, c.muted_until
               FROM conversations c
               LEFT JOIN participants p ON p.normalized_destination = c.address
               WHERE c.deleted_at=0 AND NOT ${SenderCleanupPolicy.HIDDEN_WHILE_EMPTY_SQL}
               ORDER BY c.pinned DESC, c.timestamp DESC""",
            null
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    Conversation(
                        id = c.getLong(0),
                        address = c.getString(1),
                        name = c.getString(2),
                        snippet = c.getString(3),
                        timestamp = c.getLong(4),
                        unreadCount = c.getInt(5),
                        isMe = c.getInt(6) == 1,
                        archived = c.getInt(7) == 1,
                        blocked = c.getInt(8) == 1,
                        pinned = c.getInt(9) == 1,
                        draft = c.getString(10),
                        draftDate = c.getLong(11),
                        deletedAt = c.getLong(12),
                        display = c.getString(13),
                        groupTitle = c.getString(14).orEmpty(),
                        groupAvatar = c.getString(15).orEmpty(),
                        members = memberList(c.getString(16)),
                        mutedUntil = c.getLong(17)
                    )
                )
            }
        }
        rememberConversations(out)
        out
    }

    fun conversationByIdFlow(id: Long): Flow<Conversation?> = observe {
        var out: Conversation? = null
        db.readableDatabase.rawQuery(
            """SELECT c.id,c.address,c.name,c.snippet,c.timestamp,c.unread_count,c.last_is_me,
               c.archived,c.pinned,c.draft,c.draft_date,c.deleted_at,
               COALESCE(p.display_destination, c.address), c.group_title, c.group_avatar,
               $MEMBERS_SQL, c.muted_until
               FROM conversations c
               LEFT JOIN participants p ON p.normalized_destination = c.address
               WHERE c.id=? AND c.deleted_at=0""",
            arrayOf(id.toString())
        ).use { c ->
            if (c.moveToFirst()) {
                out = Conversation(
                    id = c.getLong(0),
                    address = c.getString(1),
                    name = c.getString(2),
                    snippet = c.getString(3),
                    timestamp = c.getLong(4),
                    unreadCount = c.getInt(5),
                    isMe = c.getInt(6) == 1,
                    archived = c.getInt(7) == 1,
                    pinned = c.getInt(8) == 1,
                    draft = c.getString(9),
                    draftDate = c.getLong(10),
                    deletedAt = c.getLong(11),
                    display = c.getString(12),
                    groupTitle = c.getString(13).orEmpty(),
                    groupAvatar = c.getString(14).orEmpty(),
                    members = memberList(c.getString(15)),
                    mutedUntil = c.getLong(16)
                )
            }
        }
        out?.let { rememberConversations(listOf(it)) }
        out
    }

    fun trashedConversations(): Flow<List<Conversation>> = observe {
        val out = mutableListOf<Conversation>()
        db.readableDatabase.rawQuery(
            """SELECT c.id,c.address,c.name,c.snippet,c.timestamp,c.unread_count,c.last_is_me,
               c.archived,c.pinned,c.draft,c.draft_date,c.deleted_at,
               COALESCE(p.display_destination, c.address),c.deleted_reason,c.muted_until
               FROM conversations c
               LEFT JOIN participants p ON p.normalized_destination = c.address
               WHERE c.deleted_at>0 ORDER BY c.deleted_at DESC""",
            null
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    Conversation(
                        id = c.getLong(0),
                        address = c.getString(1),
                        name = c.getString(2),
                        snippet = c.getString(3),
                        timestamp = c.getLong(4),
                        unreadCount = c.getInt(5),
                        isMe = c.getInt(6) == 1,
                        archived = c.getInt(7) == 1,
                        pinned = c.getInt(8) == 1,
                        draft = c.getString(9),
                        draftDate = c.getLong(10),
                        deletedAt = c.getLong(11),
                        display = c.getString(12),
                        deletedReason = c.getString(13) ?: TrashReason.MANUAL,
                        mutedUntil = c.getLong(14)
                    )
                )
            }
        }
        out
    }

    fun messages(conversationId: Long, limit: Int = Int.MAX_VALUE, offset: Int = 0): Flow<List<Message>> = observe {
        val t0 = android.os.SystemClock.uptimeMillis()
        val out = mutableListOf<Message>()
        db.readableDatabase.rawQuery(
            """SELECT id,body,timestamp,is_me,status,media_type,media_uri,reactions,locked,sub_id,
               transport,delivered_at,address,sys_id FROM messages
               WHERE conversation_id=? AND deleted_at=0 ORDER BY timestamp DESC, id DESC LIMIT ? OFFSET ?""",
            arrayOf(conversationId.toString(), limit.toString(), offset.toString())
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    Message(
                        id = c.getLong(0),
                        conversationId = conversationId,
                        body = c.getString(1),
                        timestamp = c.getLong(2),
                        isMe = c.getInt(3) == 1,
                        status = c.getString(4),
                        mediaType = c.getString(5),
                        mediaUri = c.getString(6),
                        reactions = parseReactions(c.getString(7)),
                        locked = c.getInt(8) == 1,
                        subId = c.getInt(9),
                        transport = c.getString(10),
                        deliveredAt = c.getLong(11),
                        address = c.getString(12).orEmpty(),
                        sysId = c.getLong(13)
                    )
                )
            }
        }
        android.util.Log.d(
            "ChatLoad",
            "query conv=$conversationId limit=$limit rows=${out.size} took=${android.os.SystemClock.uptimeMillis() - t0}ms"
        )
        out.reversed()
    }

    /**
     * Conversations with at least one non-deleted message whose body contains
     * [query], case-insensitively — the home list's global message search, so a
     * word buried in an old message still surfaces its thread. Returns an empty
     * set for a blank query.
     */
    fun conversationIdsMatchingMessage(query: String): Flow<Set<Long>> = observe {
        val out = mutableSetOf<Long>()
        if (query.isNotBlank()) {
            // The LIKE is only a cheap prefilter: the visibility rule (a locked
            // body never surfaces) lives in MessageSearch, so SQL cannot quietly disagree with it.
            val like = "%" + query.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"
            db.readableDatabase.rawQuery(
                "SELECT DISTINCT conversation_id, body, locked FROM messages " +
                    "WHERE deleted_at=0 AND body LIKE ? ESCAPE '\\'",
                arrayOf(like)
            ).use { c ->
                while (c.moveToNext()) {
                    if (MessageSearch.matchesVisible(
                            c.getString(1).orEmpty(), query, c.getInt(2) == 1
                        )
                    ) out += c.getLong(0)
                }
            }
        }
        out
    }

    /** Ids of [conversationId]'s messages whose *visible* body matches, oldest
     *  first. An in-chat search has to reach a hit older than the loaded
     *  window — the home list surfaces the thread, so the chat must be able to
     *  reach the message. Blank query matches nothing. */
    fun messageIdsMatching(conversationId: Long, query: String): Flow<List<Long>> = observe {
        val out = mutableListOf<Long>()
        if (query.isNotBlank()) {
            val like = "%" + query.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"
            db.readableDatabase.rawQuery(
                "SELECT id, body, locked FROM messages WHERE conversation_id=? AND deleted_at=0 " +
                    "AND body LIKE ? ESCAPE '\\' ORDER BY id ASC",
                arrayOf(conversationId.toString(), like)
            ).use { c ->
                while (c.moveToNext()) {
                    if (MessageSearch.matchesVisible(
                            c.getString(1).orEmpty(), query, c.getInt(2) == 1
                        )
                    ) out += c.getLong(0)
                }
            }
        }
        out
    }

    /**
     * How many messages sort after (are newer than) [messageId] within its
     * thread — the number of rows a pager must load to reach it. Uses the same
     * ordering as [messages] (timestamp, then id), so it matches the window the
     * chat builds.
     */
    suspend fun messageCountNewerThan(conversationId: Long, messageId: Long): Int =
        runOnIoAsync {
            var count = 0
            db.readableDatabase.rawQuery(
                """SELECT COUNT(*) FROM messages m
                   WHERE m.conversation_id=? AND m.deleted_at=0
                     AND (m.timestamp > (SELECT timestamp FROM messages WHERE id=?)
                          OR (m.timestamp = (SELECT timestamp FROM messages WHERE id=?)
                              AND m.id > ?))""",
                arrayOf(
                    conversationId.toString(),
                    messageId.toString(),
                    messageId.toString(),
                    messageId.toString()
                )
            ).use { if (it.moveToFirst()) count = it.getInt(0) }
            count
        }

    fun messageCount(conversationId: Long): Int = runOnIo {        var count = 0
        db.readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM messages WHERE conversation_id=? AND deleted_at=0",
            arrayOf(conversationId.toString())
        ).use { if (it.moveToFirst()) count = it.getInt(0) }
        count
    }

    fun totalConversationCount(): Int = runOnIo {
        var count = 0
        db.readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM conversations WHERE deleted_at=0", null
        ).use { if (it.moveToFirst()) count = it.getInt(0) }
        count
    }

    fun totalMessageCount(): Int = runOnIo {
        var count = 0
        db.readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM messages WHERE deleted_at=0", null
        ).use { if (it.moveToFirst()) count = it.getInt(0) }
        count
    }

    fun messageCountFlow(conversationId: Long): Flow<Int> = observe {
        var count = 0
        db.readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM messages WHERE conversation_id=? AND deleted_at=0",
            arrayOf(conversationId.toString())
        ).use { if (it.moveToFirst()) count = it.getInt(0) }
        count
    }

    /** True when two stored addresses identify the same person despite formatting
     *  differences (e.g. "+15551234567" vs "15551234567", the issue #183 case).
     *  Delegates to [AddressIdentity.samePerson]: digit-run comparison for
     *  numbers, exact (case-insensitive) match for alphanumeric sender IDs. */
    private fun samePerson(a: String, b: String): Boolean = AddressIdentity.samePerson(a, b)

    private fun matchConversationId(database: SQLiteDatabase, address: String, activeOnly: Boolean = false): Long? {
        if (address.isBlank()) return null
        val where = if (activeOnly) "WHERE deleted_at=0" else ""
        database.rawQuery("SELECT id, address FROM conversations $where", null).use { c ->
            while (c.moveToNext()) {
                if (samePerson(c.getString(1), address)) return c.getLong(0)
            }
        }
        return null
    }

    private fun findConversationForAddress(address: String, activeOnly: Boolean = false): Long? =
        matchConversationId(db.readableDatabase, address, activeOnly = activeOnly)

    /** Canonical identity for same-person checks: E.164 when the address is a
     *  valid phone number, else the address unchanged (alphanumeric sender IDs
     *  such as "A1 SRB" must never be reduced to their digits — issue #207). */
    private fun canonical(address: String): String =
        AddressIdentity.canonical(address, PhoneNumberUtils.region())

    /** Inserts/refreshes the participant row (display form) for a canonical
     *  address. No-op for non-phone addresses (alphanumeric senders). */
    private fun upsertParticipant(database: SQLiteDatabase, address: String) {
        if (!PhoneNumberUtils.isLikelyPhoneNumber(address)) return
        val region = PhoneNumberUtils.region()
        val e164 = PhoneNumberUtils.toE164(address, region) ?: return
        val display = PhoneNumberUtils.displayFor(e164, region)
        // UPDATE, then INSERT when nothing matched — not `INSERT … ON CONFLICT
        // DO UPDATE`. Upsert needs SQLite 3.24 and Android 10 ships 3.22, where
        // that statement is a syntax error: the migration runs on a background
        // thread at startup, so the mistake took the whole process down on the
        // first launch of any installation that had message history.
        val refreshed = ContentValues().apply {
            put("display_destination", display)
        }
        if (database.update("participants", refreshed, "normalized_destination=?", arrayOf(e164)) > 0) {
            return
        }
        val inserted = ContentValues().apply {
            put("normalized_destination", e164)
            put("display_destination", display)
        }
        try {
            database.insertOrThrow("participants", null, inserted)
        } catch (_: android.database.sqlite.SQLiteConstraintException) {
            // Another writer inserted the row between the two statements; the
            // row that exists now is the one to refresh.
            database.update("participants", refreshed, "normalized_destination=?", arrayOf(e164))
        }
    }

    /**
     * The conversation for [address], creating a private one if there is none.
     *
     * Used by the new-chat picker: picking a person means messaging *them*, so
     * a group that happens to carry their address is never the answer.
     */
    fun getOrCreateConversation(address: String, displayName: String? = null): Long =
        getOrCreateConversationBlocking(address, displayName, privateOnly = true)

    fun getOrCreateConversationBlocking(
        address: String,
        displayName: String? = null,
        subId: Int = -1,
        kind: InboundKind = InboundKind.NORMAL,
        privateOnly: Boolean = false
    ): Long = runOnIo {
        // Store one canonical spelling per person: every incoming spelling
        // (E.164, national, formatted) maps to the same conversation row.
        val target = canonical(address).ifEmpty { address }
        var convoId = -1L
        // A 1:1 wins outright: a group started from this chat carries the same
        // address, and the private thread is the older, intended destination.
        //
        // `privateOnly` additionally forbids settling for a group. It is what
        // the new-chat picker needs: someone who only appears inside "Roadtrip"
        // has no private thread to find, and without this the query below still
        // returned that group -- ORDER BY puts groups last, but LIMIT 1 takes
        // one when there is nothing better. Inbound keeps the looser rule,
        // where a text from a group member with no 1:1 of their own belongs in
        // the group.
        val singleRecipient =
            "(SELECT count(*) FROM conversation_recipients r WHERE r.conversation_id=c.id)=1"
        db.writableDatabase.rawQuery(
            """SELECT c.id FROM conversations c
               WHERE c.address=? AND c.deleted_at=0
                 ${if (privateOnly) "AND $singleRecipient " else ""}
               ORDER BY $singleRecipient DESC, c.id ASC
               LIMIT 1""",
            arrayOf(target)
        ).use { c -> if (c.moveToFirst()) convoId = c.getLong(0) }
        if (convoId == -1L) {
            // A person whose thread is in Trash must start a fresh chat on their
            // next message. Only blocked traffic may land in the trashed row.
            val mayReuseTrashed =
                !privateOnly && InboundIngest.mayReuseTrashedConversation(kind)
            val alt = findConversationForAddress(target, activeOnly = !mayReuseTrashed)
            if (alt != null && (!privateOnly || recipientCountBlocking(alt) <= 1)) convoId = alt
        }

        if (convoId == -1L) {
            val cv = ContentValues().apply {
                put("address", target)
                put("name", displayName ?: contactNameFor(target) ?: target)
            }
            convoId = db.writableDatabase.insert("conversations", null, cv)
            upsertParticipant(db.writableDatabase, target)
            if (convoId > 0) inheritSenderCleanupRule(convoId, target)
            // Every conversation needs its own address as a recipient, or adding
            // a second person would build a group that drops the original.
            if (convoId > 0) {
                db.writableDatabase.execSQL(
                    "INSERT OR IGNORE INTO conversation_recipients(conversation_id, address) VALUES(?,?)",
                    arrayOf<Any>(convoId, target)
                )
            }
            notifyChanged()
        }
        convoId
    }

    /**
     * Starts a **new** group thread with [addresses], rather than turning the
     * conversation they were added from into one.
     *
     * Adding people used to mutate the conversation in place, which silently
     * moved the whole private history with Sarah into the group — so a group
     * created from a 1:1 began as that conversation, history and all. A group
     * is a new thread that starts empty; the 1:1 stays exactly as it was.
     *
     * Both rows carry the same `conversations.address`, which is safe because
     * inbound attribution already resolves a 1:1 with the sender ahead of any
     * group (see [conversationForInbound]).
     *
     * Returns the new conversation id, or -1 if it could not be created.
     */
    /**
     * Creates a group from the New group picker: no 1:1 conversation exists
     * yet, so the first address becomes the thread's primary and everyone else
     * a recipient. A 1:1 with the first person is left untouched.
     */
    fun createGroup(addresses: List<String>): Long = runOnIo {
        val wanted = addresses.map { canonical(it).ifEmpty { it.trim() } }
            .filter { it.isNotEmpty() }
            .distinct()
        if (wanted.size < 2) return@runOnIo -1L
        val primary = wanted.first()
        val cv = ContentValues().apply {
            put("address", primary)
            put("name", "")
            put("snippet", "")
            put("timestamp", System.currentTimeMillis())
            put("last_is_me", 0)
        }
        val newId = db.writableDatabase.insert("conversations", null, cv)
        if (newId <= 0) return@runOnIo -1L
        for (a in wanted) {
            upsertParticipant(db.writableDatabase, a)
            db.writableDatabase.execSQL(
                "INSERT OR IGNORE INTO conversation_recipients(conversation_id, address) VALUES(?,?)",
                arrayOf<Any>(newId, a)
            )
        }
        ensureGroupTitle(newId)
        notifyChanged()
        newId
    }

    fun createGroupFrom(conversationId: Long, addresses: List<String>): Long = runOnIo {
        val primaryRow = db.readableDatabase.rawQuery(
            "SELECT address, name FROM conversations WHERE id=?", arrayOf(conversationId.toString())
        ).use { c ->
            if (c.moveToFirst()) (c.getString(0) ?: "") to (c.getString(1) ?: "") else null
        } ?: return@runOnIo -1L
        val primary = primaryRow.first
        val target = canonical(primary).ifEmpty { primary }
        val wanted = addresses.map(::canonical)
            .filter { it.isNotEmpty() && it != target }
            .distinct()
        if (wanted.isEmpty()) return@runOnIo -1L

        val cv = ContentValues().apply {
            put("address", target)
            put("name", primaryRow.second)
            put("snippet", "")
            put("timestamp", System.currentTimeMillis())
            put("last_is_me", 0)
        }
        val newId = db.writableDatabase.insert("conversations", null, cv)
        if (newId <= 0) return@runOnIo -1L
        upsertParticipant(db.writableDatabase, target)
        db.writableDatabase.execSQL(
            "INSERT OR IGNORE INTO conversation_recipients(conversation_id, address) VALUES(?,?)",
            arrayOf<Any>(newId, target)
        )
        for (t in wanted) {
            upsertParticipant(db.writableDatabase, t)
            db.writableDatabase.execSQL(
                "INSERT OR IGNORE INTO conversation_recipients(conversation_id, address) VALUES(?,?)",
                arrayOf<Any>(newId, t)
            )
        }
        ensureGroupTitle(newId)
        notifyChanged()
        newId
    }

    suspend fun conversationByIdSuspend(id: Long): Conversation? = runOnIoAsync {
        var found: Conversation? = null
        db.readableDatabase.rawQuery(
            """SELECT c.id,c.address,c.name,c.snippet,c.timestamp,c.unread_count,c.last_is_me,
               c.archived,c.pinned,c.draft,c.draft_date,
               COALESCE(p.display_destination, c.address), c.group_title, c.group_avatar,
               $MEMBERS_SQL, c.muted_until
               FROM conversations c
               LEFT JOIN participants p ON p.normalized_destination = c.address
               WHERE c.id=? AND c.deleted_at=0""",
            arrayOf(id.toString())
        ).use { c ->
            if (c.moveToFirst()) found = Conversation(
                id = c.getLong(0),
                address = c.getString(1),
                name = c.getString(2),
                snippet = c.getString(3),
                timestamp = c.getLong(4),
                unreadCount = c.getInt(5),
                isMe = c.getInt(6) == 1,
                archived = c.getInt(7) == 1,
                pinned = c.getInt(8) == 1,
                draft = c.getString(9),
                draftDate = c.getLong(10),
                display = c.getString(11),
                groupTitle = c.getString(12).orEmpty(),
                groupAvatar = c.getString(13).orEmpty(),
                members = memberList(c.getString(14)),
                mutedUntil = c.getLong(15)
            )
        }
        found?.let { rememberConversations(listOf(it)) }
        found
    }

    /**
     * Who a conversation goes to, primary recipient first. Falls back to the
     * conversation's own `address` so a conversation with no rows here (a
     * brand-new one, or one predating the migration) still sends somewhere.
     */
    suspend fun conversationRecipients(conversationId: Long): List<String> =
        runOnIoAsync { recipientsBlocking(conversationId) }

    /** True once a conversation has more than one recipient. */
    suspend fun isGroup(conversationId: Long): Boolean =
        runOnIoAsync { recipientsBlocking(conversationId).size > 1 }

    private fun recipientsBlocking(conversationId: Long): List<String> {
        val out = mutableListOf<String>()
        db.readableDatabase.rawQuery(
            "SELECT address FROM conversation_recipients WHERE conversation_id=? ORDER BY rowid",
            arrayOf(conversationId.toString())
        ).use { c ->
            while (c.moveToNext()) out += c.getString(0)
        }
        if (out.isEmpty()) {
            db.readableDatabase.rawQuery(
                "SELECT address FROM conversations WHERE id=?", arrayOf(conversationId.toString())
            ).use { c -> if (c.moveToFirst()) out += c.getString(0) }
        }
        return out.filter { it.isNotBlank() }.distinct()
    }

    /**
     * Adds [addresses] to the conversation, keeping its primary recipient.
     * Returns the addresses that were not already on the conversation.
     */
    suspend fun addParticipants(conversationId: Long, addresses: List<String>): List<String> =
        runOnIoAsync {
            val existing = recipientsBlocking(conversationId).toMutableSet()
            val known = existing.mapTo(HashSet(), ::canonical)
            val added = mutableListOf<String>()
            for (raw in addresses) {
                val address = canonical(raw)
                if (address.isEmpty() || !known.add(address)) continue
                upsertParticipant(db.writableDatabase, address)
                added += address
                db.writableDatabase.execSQL(
                    "INSERT OR IGNORE INTO conversation_recipients(conversation_id, address) VALUES(?,?)",
                    arrayOf<Any>(conversationId, address)
                )
            }
            // A conversation that somehow lost its own recipient row would
            // otherwise become a group that no longer sends to its original
            // address, so put it back before anything else.
            val primary = db.readableDatabase.rawQuery(
                "SELECT address FROM conversations WHERE id=?", arrayOf(conversationId.toString())
            ).use { c -> if (c.moveToFirst()) c.getString(0) else null }
            if (primary != null && primary !in existing && added.isNotEmpty()) {
                db.writableDatabase.execSQL(
                    "INSERT OR IGNORE INTO conversation_recipients(conversation_id, address) VALUES(?,?)",
                    arrayOf<Any>(conversationId, primary)
                )
            }
            if (added.isNotEmpty()) {
                ensureGroupTitle(conversationId)
                notifyChanged()
            }
            added
        }

    /**
     * Gives a group its default name from its members. A name the user typed is
     * left alone; an automatic one is recomputed so it grows when someone is
     * added. A 1:1 conversation keeps its contact name.
     */
    private fun ensureGroupTitle(conversationId: Long): Boolean {
        val (current, custom) = db.readableDatabase.rawQuery(
            "SELECT COALESCE(group_title,''), group_title_custom FROM conversations WHERE id=?",
            arrayOf(conversationId.toString())
        ).use { c -> if (c.moveToFirst()) c.getString(0) to (c.getInt(1) == 1) else return false }
        val members = recipientsBlocking(conversationId)
        val title = GroupTitle.of(current, custom, members) { contactNameFor(it) ?: it }
        if (title == current) return false
        db.writableDatabase.update(
            "conversations",
            ContentValues().apply {
                put("group_title", title)
                if (title.isEmpty()) put("group_title_custom", 0)
            },
            "id=?", arrayOf(conversationId.toString())
        )
        return true
    }

    /**
     * Where an inbound SMS from [address] belongs, or null when the caller
     * should create a 1:1 thread.
     *
     * A 1:1 with this sender always wins: if the user has a private thread with
     * them, a text from them almost certainly means that thread, not a group.
     * Failing that, the message goes to their group, but only when exactly one
     * group is possible -- an SMS names a sender, never a conversation, so this
     * refuses to guess between two.
     */
    suspend fun conversationForInbound(address: String): Long? =
        runOnIoAsync { conversationForInboundBlocking(address) }

    fun conversationForInboundBlocking(address: String): Long? =
        conversationIdForAddressBlocking(address) ?: soleGroupBlocking(address)

    /**
     * The conversation a provider MMS thread belongs to, creating it when the
     * thread is new (#448).
     *
     * A group MMS is not addressed to one person, so routing it by its sender —
     * which is all an SMS can offer — filed it in that sender's private chat and
     * fused every group they were in. The provider already carries the answer:
     * `TelephonyMmsStore` groups a send and a receive alike on the participant
     * set, so the thread is the conversation. Same rule as QKSMS, Fossify and
     * AOSP; see [ThreadRouting].
     *
     * [participants] and [sender] are the provider's own spellings; both are
     * canonicalised here so a formatting difference cannot create a second
     * group. Returns the live conversation, never -1.
     */
    fun conversationForProviderThreadBlocking(
        threadId: Long,
        participants: List<String>,
        sender: String,
        subId: Int = -1
    ): Long {
        val members = participants.map { canonical(it).ifEmpty { it.trim() } }
            .filter { it.isNotBlank() }
            // A thread another app created may list this device among its
            // members; sending to ourselves would be a message to ourselves.
            .filterNot { member -> ownNumbersBlocking().any { AddressIdentity.samePerson(it, member) } }
            .distinct()
        val primary = canonical(sender).ifEmpty { sender.trim() }
        // One member is a private MMS; it keeps the existing rules, including
        // the 1:1-wins tie-break and the trash restore.
        if (members.size <= 1) {
            return conversationForInboundBlocking(primary)
                ?: createConversationBlocking(primary, subId, listOf(primary), 0)
        }
        if (threadId > 0) {
            conversationIdForProviderThreadBlocking(threadId)?.let { existing ->
                // A new message from a thread the user deleted brings it back,
                // exactly as an inbound SMS does (InboundIngest).
                restoreConversationBlocking(existing)
                adoptThreadBlocking(existing, threadId, missingMembers(members, existing))
                return existing
            }
        }
        val candidates = threadCandidatesBlocking()
        return when (val route = ThreadRouting.route(threadId, members, candidates)) {
            is ThreadRouting.Route.Adopt -> {
                adoptThreadBlocking(route.conversationId, threadId, route.missing)
                route.conversationId
            }
            is ThreadRouting.Route.Create ->
                createConversationBlocking(primary, subId, members, threadId)
        }
    }

    /** This device's own numbers, so a provider thread that lists us is read as
     *  the people in it rather than as a group that includes ourselves. */
    private fun ownNumbersBlocking(): List<String> = runCatching {
        SimCards.load(context).mapNotNull { it.number?.takeIf(String::isNotBlank) }
    }.getOrDefault(emptyList())

    /** Every live conversation as something [ThreadRouting] can match against. */
    private fun threadCandidatesBlocking(): List<ThreadRouting.Candidate> {
        val recipients = mutableMapOf<Long, MutableList<String>>()
        db.readableDatabase.rawQuery(
            "SELECT conversation_id, address FROM conversation_recipients", null
        ).use { c ->
            val idIdx = c.getColumnIndex("conversation_id")
            val addrIdx = c.getColumnIndex("address")
            while (c.moveToNext()) {
                recipients.getOrPut(c.getLong(idIdx)) { mutableListOf() } += c.getString(addrIdx)
            }
        }
        val out = mutableListOf<ThreadRouting.Candidate>()
        db.readableDatabase.rawQuery(
            "SELECT id, provider_thread_id FROM conversations WHERE deleted_at=0", null
        ).use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                out += ThreadRouting.Candidate(
                    conversationId = id,
                    providerThreadId = c.getLong(1),
                    recipients = recipients[id].orEmpty()
                )
            }
        }
        return out
    }

    /** The conversation stamped with [threadId], deleted ones included: a trashed
     *  thread is restored rather than duplicated, and the unique index would not
     *  let a second row hold the id anyway. */
    private fun conversationIdForProviderThreadBlocking(threadId: Long): Long? {
        if (threadId <= 0) return null
        var found: Long? = null
        db.readableDatabase.rawQuery(
            "SELECT id FROM conversations WHERE provider_thread_id=? LIMIT 1",
            arrayOf(threadId.toString())
        ).use { c -> if (c.moveToFirst()) found = c.getLong(0) }
        return found
    }

    private fun restoreConversationBlocking(conversationId: Long) {
        val restored = db.writableDatabase.update(
            "conversations",
            ContentValues().apply {
                put("deleted_at", 0)
                put("archived", 0)
            },
            "id=? AND deleted_at>0",
            arrayOf(conversationId.toString())
        )
        if (restored > 0) notifyChanged()
    }

    /** Stamps [threadId] on a conversation that earned it, and adds members the
     *  thread has and the conversation does not. */
    private fun adoptThreadBlocking(conversationId: Long, threadId: Long, missing: List<String>) {
        if (threadId > 0) {
            db.writableDatabase.execSQL(
                "UPDATE conversations SET provider_thread_id=? WHERE id=? AND provider_thread_id=0",
                arrayOf(threadId, conversationId)
            )
        }
        if (missing.isEmpty()) return
        val added = mutableListOf<String>()
        for (address in missing) {
            val clean = address.trim()
            if (clean.isEmpty()) continue
            upsertParticipant(db.writableDatabase, clean)
            db.writableDatabase.execSQL(
                "INSERT OR IGNORE INTO conversation_recipients(conversation_id, address) VALUES(?,?)",
                arrayOf<Any>(conversationId, clean)
            )
            added += clean
        }
        if (added.isNotEmpty()) {
            ensureGroupTitle(conversationId)
            notifyChanged()
        }
    }

    private fun missingMembers(members: List<String>, conversationId: Long): List<String> {
        val held = recipientsBlocking(conversationId).map { canonical(it).ifEmpty { it } }.toSet()
        return members.filter { it !in held }
    }

    /**
     * A conversation for a provider thread that has none yet. [members] includes
     * the primary address, and the primary is written first so the chat's own
     * address still names the thread it was found by.
     */
    private fun createConversationBlocking(
        primary: String,
        subId: Int,
        members: List<String>,
        threadId: Long
    ): Long {
        val cv = ContentValues().apply {
            put("address", primary)
            put("name", contactNameFor(primary) ?: primary)
            if (threadId > 0) put("provider_thread_id", threadId)
        }
        val id = db.writableDatabase.insertOrThrow("conversations", null, cv)
        upsertParticipant(db.writableDatabase, primary)
        val ordered = listOf(primary) + members.filter { it != primary }
        for (address in ordered.distinct()) {
            upsertParticipant(db.writableDatabase, address)
            db.writableDatabase.execSQL(
                "INSERT OR IGNORE INTO conversation_recipients(conversation_id, address) VALUES(?,?)",
                arrayOf<Any>(id, address)
            )
        }
        ensureGroupTitle(id)
        notifyChanged()
        return id
    }

    /** How many groups exist, and the newest one's thread — for Diagnostics. */
    suspend fun groupFacts(): GroupFacts = runOnIoAsync { groupFactsBlocking() }

    /** [avatar] is true when the newest group has a picture of its own. */
    data class GroupFacts(val chats: Int, val thread: Long, val members: Int, val avatar: Boolean)

    fun groupFactsBlocking(): GroupFacts {
        var total = 0
        var thread = 0L
        var members = 0
        var avatar = false
        db.readableDatabase.rawQuery(
            """SELECT c.id, c.provider_thread_id,
                      (SELECT COUNT(*) FROM conversation_recipients r WHERE r.conversation_id=c.id),
                      c.group_avatar
               FROM conversations c
               WHERE c.deleted_at=0
                 AND (SELECT COUNT(*) FROM conversation_recipients r WHERE r.conversation_id=c.id)>1
               ORDER BY c.timestamp DESC LIMIT 1""",
            null
        ).use { c ->
            if (c.moveToFirst()) {
                thread = c.getLong(1)
                members = c.getInt(2)
                avatar = c.getString(3).orEmpty().isNotBlank()
            }
        }
        db.readableDatabase.rawQuery(
            """SELECT COUNT(*) FROM conversations c WHERE c.deleted_at=0
               AND (SELECT COUNT(*) FROM conversation_recipients r WHERE r.conversation_id=c.id)>1""",
            null
        ).use { c -> if (c.moveToFirst()) total = c.getInt(0) }
        return GroupFacts(total, thread, members, avatar)
    }

    /**
     * The address a conversation row is keyed on. A published bubble shortcut
     * is identified only by its conversation id, so this is how a contact edit
     * finds the picture it has to redraw (#441).
     */
    fun addressForConversationBlocking(conversationId: Long): String? {
        var address: String? = null
        db.readableDatabase.rawQuery(
            "SELECT address FROM conversations WHERE id=?", arrayOf(conversationId.toString())
        ).use { c -> if (c.moveToFirst()) address = c.getString(0) }
        return address
    }

    /**
     * The conversation [address] names, or null when there is none.
     *
     * A group started from a 1:1 shares its primary contact's address, so this
     * may match more than one row. The single-recipient thread wins: it is the
     * private chat that predates the group, and a bare SMS from that person
     * means it rather than the group.
     */
    private fun conversationIdForAddressBlocking(address: String): Long? {
        var id: Long? = null
        db.readableDatabase.rawQuery(
            """SELECT c.id FROM conversations c
               WHERE c.address=? AND c.deleted_at=0
               ORDER BY (SELECT count(*) FROM conversation_recipients r
                          WHERE r.conversation_id=c.id)=1 DESC, c.id ASC
               LIMIT 1""",
            arrayOf(address)
        ).use { c -> if (c.moveToFirst()) id = c.getLong(0) }
        return id ?: matchConversationId(db.readableDatabase, address, activeOnly = true)
    }

    /**
     * The one group conversation [address] belongs to, or null if ambiguous.
     *
     * Compared by canonical identity rather than by string: the network can
     * deliver an address with or without a leading '+', and an exact match would
     * silently fail to attribute those messages.
     */
    fun soleGroupBlocking(address: String): Long? {
        val groups = mutableMapOf<Long, MutableList<String>>()
        db.readableDatabase.rawQuery(
            """SELECT r.conversation_id, r.address FROM conversation_recipients r
               JOIN conversations c ON c.id = r.conversation_id
               WHERE c.deleted_at = 0""",
            null
        ).use { c ->
            val idIdx = c.getColumnIndex("conversation_id")
            val addrIdx = c.getColumnIndex("address")
            while (c.moveToNext()) {
                groups.getOrPut(c.getLong(idIdx)) { mutableListOf() } += c.getString(addrIdx)
            }
        }
        return groups
            .filter { (_, members) -> members.size > 1 }
            .filter { (_, members) -> members.any { samePerson(it, address) } }
            .keys
            .singleOrNull()
    }

    /** How many people are in [conversationId]; 1 means it is a private chat. */
    fun recipientCountBlocking(conversationId: Long): Int =
        db.readableDatabase.rawQuery(
            "SELECT count(*) FROM conversation_recipients WHERE conversation_id=?",
            arrayOf(conversationId.toString())
        ).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }

    /** A group's own name, or blank when the conversation is 1:1. */
    fun groupTitleBlocking(conversationId: Long): String =
        db.readableDatabase.rawQuery(
            "SELECT group_title FROM conversations WHERE id=?", arrayOf(conversationId.toString())
        ).use { c -> if (c.moveToFirst()) c.getString(0).orEmpty() else "" }

    /** The picture a group chose, as a path in this app's files dir, or blank. */
    fun groupAvatarBlocking(conversationId: Long): String =
        db.readableDatabase.rawQuery(
            "SELECT group_avatar FROM conversations WHERE id=?",
            arrayOf(conversationId.toString())
        ).use { c -> if (c.moveToFirst()) c.getString(0).orEmpty() else "" }

    /** Stores or clears the group's picture. */
    suspend fun setGroupAvatar(conversationId: Long, path: String) = runOnIoAsync {
        db.writableDatabase.update(
            "conversations",
            ContentValues().apply { put("group_avatar", path) },
            "id=?", arrayOf(conversationId.toString())
        )
        notifyChanged()
    }

    /** Renames a group. Blank input clears it, restoring the default. */
    suspend fun setGroupTitle(conversationId: Long, title: String) = runOnIoAsync {
        val clean = title.trim()
        db.writableDatabase.update(
            "conversations",
            ContentValues().apply {
                put("group_title", clean)
                // A typed name must survive a later add; a blank one hands the
                // name back to the members.
                put("group_title_custom", if (clean.isEmpty()) 0 else 1)
            },
            "id=?", arrayOf(conversationId.toString())
        )
        if (clean.isEmpty()) ensureGroupTitle(conversationId)
        notifyChanged()
    }

    /**
     * Drops [address] from the conversation. The last remaining recipient
     * cannot be removed, so a conversation always has somewhere to send.
     * Returns true when a row was actually deleted.
     */
    suspend fun removeParticipant(conversationId: Long, address: String): Boolean =
        runOnIoAsync {
            if (recipientsBlocking(conversationId).size <= 1) return@runOnIoAsync false
            val removed = db.writableDatabase.delete(
                "conversation_recipients", "conversation_id=? AND address=?",
                arrayOf(conversationId.toString(), address)
            )
            if (removed > 0) {
                // The chat's own address is one of its members; left on someone
                // removed, it would name the chat after them and add them back.
                db.writableDatabase.execSQL(
                    """UPDATE conversations SET address=(SELECT address FROM conversation_recipients
                           WHERE conversation_id=? ORDER BY rowid LIMIT 1)
                       WHERE id=? AND address=?""",
                    arrayOf<Any?>(conversationId, conversationId, address)
                )
                ensureGroupTitle(conversationId)
                notifyChanged()
            }
            removed > 0
        }

    /** Stores a text message as 'sending'; SmsStatusReceiver confirms the final state. */
    fun sendText(conversationId: Long, body: String, subId: Int = -1): Message? {
        val now = System.currentTimeMillis()
        val clean = MessageBody.normalize(body)
        val cv = ContentValues().apply {
            put("conversation_id", conversationId)
            put("body", clean)
            put("timestamp", now)
            put("is_me", 1)
            put("status", "sending")
            put("media_type", "text")
            put("transport", MmsSupport.TRANSPORT_SMS)
            put("sub_id", subId)
        }
        val id = db.writableDatabase.insertOrThrow("messages", null, cv)
        touchConversation(conversationId, clean, now, isMe = true)
        return Message(id, conversationId, clean, now, true, "sending", subId = subId)
    }

    /**
     * Stores a text message that will leave as an MMS.
     *
     * A group text has to be one message to the whole group, or the recipients
     * never see a group and their replies come back private (#448). The row is
     * stored as MMS up front so [linkMmsRow], the status receiver and the
     * provider import all treat it as the one message it will be; [sendText]
     * stays the SMS path.
     */
    fun sendTextAsMms(conversationId: Long, body: String, subId: Int = -1): Message? {
        val now = System.currentTimeMillis()
        val clean = MessageBody.normalize(body)
        val cv = ContentValues().apply {
            put("conversation_id", conversationId)
            put("body", clean)
            put("timestamp", now)
            put("is_me", 1)
            put("status", "sending")
            put("media_type", "text")
            put("media_uri", "")
            put("transport", MmsSupport.TRANSPORT_MMS)
            put("sub_id", subId)
        }
        val id = db.writableDatabase.insertOrThrow("messages", null, cv)
        touchConversation(conversationId, clean, now, isMe = true)
        return Message(id, conversationId, clean, now, true, "sending", subId = subId)
    }

    fun sendMedia(conversationId: Long, mediaType: String, uri: String, caption: String = ""): Message? =
        sendMediaAlbum(conversationId, listOf(mediaType), listOf(uri), caption).firstOrNull()

    /**
     * Stores one message per attachment under a single conversation entry.
     *
     * They are one message to the user: the send path links every row to the
     * same provider MMS, and [com.redpantyhose.messages_minus.ui.ChatRow.foldAlbums] draws
     * them as one bubble (#364). Only the first row carries the caption, which
     * is where the album reads it from.
     */
    fun sendMediaAlbum(
        conversationId: Long,
        mediaTypes: List<String>,
        uris: List<String>,
        caption: String = ""
    ): List<Message> {
        if (uris.isEmpty()) return emptyList()
        val now = System.currentTimeMillis()
        val clean = MessageBody.normalize(caption)
        val out = ArrayList<Message>(uris.size)
        val database = db.writableDatabase
        database.beginTransaction()
        try {
            uris.forEachIndexed { index, uri ->
                val kind = mediaTypes.getOrNull(index) ?: "image"
                val body = if (index == 0) clean else ""
                val cv = ContentValues().apply {
                    put("conversation_id", conversationId)
                    put("body", body)
                    put("timestamp", now)
                    put("is_me", 1)
                    put("status", "sending")
                    put("media_type", kind)
                    put("media_uri", uri)
                    put("transport", MmsSupport.TRANSPORT_SMS)
                }
                val id = database.insertOrThrow("messages", null, cv)
                out.add(Message(id, conversationId, body, now, true, "sending", kind, uri))
            }
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }
        val firstKind = mediaTypes.firstOrNull() ?: "image"
        touchConversation(conversationId, MmsSupport.previewFor(firstKind), now, isMe = true)
        return out
    }

    /**
     * Points a sent attachment at the copy the provider holds for it.
     *
     * [sendMedia] stores the URI the picker (or the recorder) returned. That
     * grant lasts only as long as the app's process — a camera/voice file in
     * `cacheDir` is not even readable through the picker URI after a restart —
     * so after the app is closed and reopened the bubble has nothing to read and
     * shows an empty box. The provider's own copy of the attachment (the part of
     * the outbox row) is readable by the default SMS app for as long as the
     * message exists, and it is the same place a received or imported MMS
     * picture is read from.
     */
    /**
     * Points every row of an outgoing album — pictures or a voice note — at its
     * own part of the outbox row.
     *
     * Order, not media type, is what matches a row to a part: every picture of a
     * three-picture MMS has `ct=image/...`, so picking the first image for each
     * row left all three bubbles showing the same picture (#364). The builder
     * writes the parts in the order the rows were staged, and the provider
     * returns them in `seq` order.
     */
    fun adoptProviderMediaRows(outboxRowId: Long, messageIds: List<Long>) {
        if (outboxRowId <= 0 || messageIds.isEmpty()) return
        val partIds = runCatching {
            context.contentResolver.query(
                android.net.Uri.parse("content://mms/$outboxRowId/part"),
                arrayOf("_id", "ct"), null, null, "seq ASC, _id ASC"
            )?.use { c ->
                val ids = mutableListOf<Long>()
                while (c.moveToNext()) {
                    val mime = c.getString(1).orEmpty()
                    if (MmsSupport.isMediaPart(mime)) { // image/video/audio/vCard all adopt; a filtered list misaligns mixed albums by index
                        ids.add(c.getLong(0))
                    }
                }
                ids
            }
        }.getOrNull().orEmpty()
        if (partIds.isEmpty()) return
        val database = db.writableDatabase
        database.beginTransaction()
        try {
            messageIds.forEachIndexed { index, messageId ->
                val partId = partIds.getOrNull(index) ?: return@forEachIndexed
                database.execSQL(
                    "UPDATE messages SET media_uri=? WHERE id=?",
                    arrayOf<Any?>(MmsSupport.partUri(partId), messageId)
                )
            }
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }
    }

    /**
     * Links an app message to the provider row it is being sent as.
     *
     * [sendMedia] stores the message with no `sys_id`, and a sent MMS reaches
     * the provider's sent box, where [importProviderMms] would import it as a
     * second message (the same picture twice in the chat). Recording the
     * provider row here makes the next sync recognise it as already present.
     *
     * The mapping table is written too, not just the column: this app reads it
     * for chat deletion and for import dedupe, so a link that only filled the
     * column would fix the duplicate on screen and then leak the provider row
     * back as a fresh 1:1 after the chat was deleted.
     */
    fun linkMmsRow(messageId: Long, sysId: Long) {
        if (messageId <= 0 || sysId <= 0) return
        db.writableDatabase.execSQL(
            "UPDATE messages SET sys_id=?, transport=? WHERE id=?",
            arrayOf<Any?>(sysId, MmsSupport.TRANSPORT_MMS, messageId)
        )
        runCatching {
            db.writableDatabase.execSQL(
                """INSERT OR IGNORE INTO message_provider_ids(message_id, transport, sys_id)
                   VALUES(?,?,?)""",
                arrayOf<Any?>(messageId, MmsSupport.TRANSPORT_MMS, sysId)
            )
        }.onFailure {
            MmsTrace.w(TRACE, "could not record provider row $sysId for message $messageId", it)
        }
        notifyChanged()
    }

    /**
     * Undoes [linkMmsRow] when the platform refused the hand-off.
     *
     * The stack deletes the outbox row after a refusal, so leaving the app
     * message pointing at it would make Retry read a dead part URI and could
     * hide a later provider row that reused the id (#364).
     */
    fun unlinkMmsRow(messageId: Long, sysId: Long) {
        if (messageId <= 0 || sysId <= 0) return
        db.writableDatabase.execSQL(
            "UPDATE messages SET sys_id=0 WHERE id=? AND sys_id=?",
            arrayOf<Any?>(messageId, sysId)
        )
        runCatching {
            db.writableDatabase.execSQL(
                "DELETE FROM message_provider_ids WHERE message_id=? AND transport=? AND sys_id=?",
                arrayOf<Any?>(messageId, MmsSupport.TRANSPORT_MMS, sysId)
            )
        }.onFailure {
            MmsTrace.w(TRACE, "could not drop provider row $sysId for message $messageId", it)
        }
        notifyChanged()
    }

    private fun touchConversation(conversationId: Long, snippet: String, ts: Long, isMe: Boolean) {
        db.writableDatabase.execSQL(
            "UPDATE conversations SET snippet=?,timestamp=?,unread_count=0,last_is_me=?,deleted_at=0 WHERE id=?",
            arrayOf<Any?>(snippet, ts, if (isMe) 1 else 0, conversationId)
        )
        notifyChanged()
    }

    /** Store an incoming SMS. Returns conversation id. [sysId] links the row to
     *  its system-provider copy so the next sync skips it instead of duplicating.
     *  [subId] is the SIM subscription id for dual-SIM display. */
    fun receiveMessage(
        address: String,
        body: String,
        sysId: Long = 0L,
        subId: Int = -1,
        markUnread: Boolean = true
    ): Long {
        val now = System.currentTimeMillis()
        val clean = MessageBody.inbound(body)
        val convoId = conversationForInboundBlocking(address)
            ?: getOrCreateConversationBlocking(address, null, subId)

        db.writableDatabase.execSQL(
            """INSERT INTO messages(conversation_id,body,timestamp,is_me,status,sys_id,transport,sub_id,address)
               VALUES(?,?,?,?,?,?,?,?,?)""",
            arrayOf<Any?>(
                convoId, clean, now, 0, "received", sysId, MmsSupport.TRANSPORT_SMS,
                subId, address
            )
        )
        linkProviderRow(MmsSupport.TRANSPORT_SMS, sysId)
        unarchiveForInbound(convoId)
        db.writableDatabase.execSQL(
            """UPDATE conversations SET snippet=?,timestamp=?,last_is_me=0,
               unread_count=unread_count+? WHERE id=?""",
            arrayOf<Any?>(clean, now, if (markUnread && convoId != viewedConversationId) 1 else 0, convoId)
        )
        notifyChanged()
        return convoId
    }

    /**
     * A new message brings an archived conversation back to the inbox (#468).
     *
     * Archiving is a filing decision, and Google Messages — which this app
     * follows elsewhere — undoes it as soon as the chat speaks again. Blocked and
     * spam threads never reach this: a sender the user filtered must not be able
     * to pull a conversation out of the archive.
     */
    private fun unarchiveForInbound(conversationId: Long) {
        if (settings.keepArchivedOnInbound) return
        db.writableDatabase.execSQL(
            "UPDATE conversations SET archived=0 WHERE id=? AND archived=1",
            arrayOf(conversationId.toString())
        )
    }

    /** Take a conversation out of the Blocked folder and drop the block, so
     *  later mail from that sender is no longer diverted. */
    /**
     * Spam → Delete: the chat and its messages go for good, the same as when
     * Auto-delete empties Spam. The number stays marked as spam (Settings ›
     * Chats › Spammers), so its next text lands in Spam again.
     */
    fun deleteSpamConversationSuspend(conversationId: Long) = deleteConversationSuspend(conversationId)

    /** Spam → Empty: every spam chat goes for good; the spam list stays. */
    fun emptySpamSuspend() {
        val ids = mutableListOf<Long>()
        db.readableDatabase.rawQuery("SELECT id FROM conversations WHERE blocked=1", null)
            .use { c -> while (c.moveToNext()) ids += c.getLong(0) }
        ids.forEach { deleteConversationSuspend(it) }
    }

    /** Manually deleted messages kept in Trash → Messages. */
    fun trashedMessages(): Flow<List<TrashedMessage>> = observe { folderMessages(FolderRows.TRASHED_SELECT) }

    /** Single messages in Archive → Messages, archived by Auto-cleanup or by hand. */
    fun archivedMessages(): Flow<List<TrashedMessage>> = observe { folderMessages(FolderRows.ARCHIVED_SELECT) }

    private fun folderMessages(sql: String): List<TrashedMessage> {
        val out = mutableListOf<TrashedMessage>()
        db.readableDatabase.rawQuery(sql, null).use { c ->
            while (c.moveToNext()) {
                out.add(
                    FolderRows.trashedMessage(
                        id = c.getLong(FolderRows.COL_ID),
                        conversationId = c.getLong(FolderRows.COL_CONVERSATION_ID),
                        address = c.getString(FolderRows.COL_ADDRESS),
                        name = c.getString(FolderRows.COL_NAME),
                        body = MessagePreview.of(
                            c.getString(FolderRows.COL_BODY),
                            c.getString(FolderRows.COL_MEDIA_TYPE),
                            c.getInt(FolderRows.COL_LOCKED) == 1
                        ),
                        timestamp = c.getLong(FolderRows.COL_TIMESTAMP),
                        deletedAt = c.getLong(FolderRows.COL_DELETED_AT),
                        isMe = c.getInt(FolderRows.COL_IS_ME) == 1,
                        chatArchived = c.getInt(FolderRows.COL_CHAT_ARCHIVED) == 1,
                        chatDeletedAt = c.getLong(FolderRows.COL_CHAT_DELETED_AT)
                    )
                )
            }
        }
        return out
    }

    /** Permanently removes a trashed message. */
    fun deleteMessageForeverSuspend(messageId: Long) = runOnIo {
        deleteMessagesForeverBlocking(listOf(messageId))
        notifyChanged()
    }

    /** Permanently removes every message-level trash entry. */
    fun emptyMessageTrashSuspend() = runOnIo {
        val ids = mutableListOf<Long>()
        db.readableDatabase.rawQuery("SELECT id FROM messages WHERE ${FolderRows.TRASHED_WHERE}", null)
            .use { c -> while (c.moveToNext()) ids += c.getLong(0) }
        deleteMessagesForeverBlocking(ids)
        notifyChanged()
    }

    /** Stores an SMS from a blocked number in the Blocked folder:
     *  the conversation is flagged blocked, unread stays 0 and no notification
     *  is posted. Unblocking returns the conversation to the inbox. A trashed
     *  conversation stays trashed. */
    fun receiveSpamMessage(address: String, body: String, sysId: Long = 0L, subId: Int = -1): Long {
        val now = System.currentTimeMillis()
        val clean = MessageBody.inbound(body)
        val convoId = getOrCreateConversationBlocking(address, null, subId, InboundKind.BLOCKED_NUMBER)
        countSpamArrival(address)
        db.writableDatabase.execSQL(
            """INSERT INTO messages(conversation_id,body,timestamp,is_me,status,sys_id,transport,sub_id)
               VALUES(?,?,?,?,?,?,?,?)""",
            arrayOf<Any?>(convoId, clean, now, 0, "received", sysId, MmsSupport.TRANSPORT_SMS, subId)
        )
        linkProviderRow(MmsSupport.TRANSPORT_SMS, sysId)
        db.writableDatabase.execSQL(
            """UPDATE conversations SET snippet=?,timestamp=?,last_is_me=0,
               unread_count=0,blocked=1,
               blocked_at=CASE WHEN blocked_at>0 THEN blocked_at ELSE ? END WHERE id=?""",
            arrayOf<Any?>(clean, now, now, convoId)
        )
        notifyChanged()
        return convoId
    }

    fun markReadSuspend(conversationId: Long) {
        setReadSuspend(conversationId, read = true)
    }

    /** [read] false restores the unread badge, which a swipe undo needs. */
    // Count remembered at mark-read time so an undo of mark-read restores
    // the original badge instead of collapsing it to 1. In-memory only: a
    // process death falls back to 1, as before.
    private val unreadBeforeRead = java.util.concurrent.ConcurrentHashMap<Long, Int>()

    fun setReadSuspend(conversationId: Long, read: Boolean) {
        val dbw = db.writableDatabase
        if (read) {
            dbw.rawQuery(
                "SELECT unread_count FROM conversations WHERE id=?",
                arrayOf(conversationId.toString())
            ).use { c -> if (c.moveToFirst() && c.getInt(0) > 0) unreadBeforeRead[conversationId] = c.getInt(0) }
            dbw.execSQL("UPDATE conversations SET unread_count=0 WHERE id=?", arrayOf(conversationId))
        } else {
            val restored = UnreadCountRestore.restoredCount(unreadBeforeRead.remove(conversationId) ?: 0)
            dbw.execSQL("UPDATE conversations SET unread_count=? WHERE id=?", arrayOf<Any>(restored, conversationId))
        }
        notifyChanged()
    }

    fun setLockedSuspend(messageId: Long, locked: Boolean) {
        db.writableDatabase.execSQL(
            "UPDATE messages SET locked=? WHERE id=?",
            arrayOf(if (locked) 1 else 0, messageId)
        )
        refreshSnippetForLockToggle(messageId)
        notifyChanged()
    }

    /** Recomputes a conversation's snippet/timestamp/last_is_me from its newest
     *  non-deleted message, honouring the "@Lock" masking for a locked latest
     *  message. Falls back to an empty snippet when nothing is left. */
    private fun refreshConversationSnippetFor(conversationId: Long) {
        var body = ""
        var mediaType = "text"
        var locked = false
        var isMe = false
        var ts = 0L
        var found = false
        db.readableDatabase.rawQuery(
            """SELECT body,media_type,locked,is_me,timestamp FROM messages
               WHERE conversation_id=? AND deleted_at=0
               ORDER BY timestamp DESC, id DESC LIMIT 1""",
            arrayOf(conversationId.toString())
        ).use { c ->
            if (c.moveToFirst()) {
                body = c.getString(0)
                mediaType = c.getString(1)
                locked = c.getInt(2) == 1
                isMe = c.getInt(3) == 1
                ts = c.getLong(4)
                found = true
            }
        }
        val snippet = when {
            !found -> ""
            else -> MessagePreview.of(body, mediaType, locked)
        }
        db.writableDatabase.execSQL(
            "UPDATE conversations SET snippet=?, timestamp=?, last_is_me=? WHERE id=?",
            arrayOf<Any?>(snippet, if (found) ts else 0L, if (isMe) 1 else 0, conversationId.toString())
        )
    }

    /** Hides ([deleted]=true) or restores a single message. Soft delete keeps the
     *  row so the home-list preview can be recomputed and so a later system sync
     *  does not re-import it (sync dedupes on sys_id, which stays present). */
    private fun setMessageDeleted(messageId: Long, deleted: Boolean) {
        var convoId = -1L
        db.readableDatabase.rawQuery(
            "SELECT conversation_id FROM messages WHERE id=?",
            arrayOf(messageId.toString())
        ).use { c -> if (c.moveToFirst()) convoId = c.getLong(0) }
        if (convoId == -1L) return
        if (deleted) {
            db.writableDatabase.execSQL(
                "UPDATE messages SET deleted_at=?,cleanup_archived=0 WHERE id=?",
                arrayOf(System.currentTimeMillis(), messageId)
            )
        } else {
            // A message only goes back into a chat that is itself in the Inbox (#25).
            db.writableDatabase.execSQL(
                "UPDATE messages SET deleted_at=0,cleanup_archived=0 WHERE id=? AND " +
                    MessageRestoreGuard.CHAT_ACTIVE_SQL,
                arrayOf(messageId)
            )
        }
        refreshConversationSnippetFor(convoId)
        notifyChanged()
    }

    fun deleteMessageSuspend(messageId: Long) = runOnIo { setMessageDeleted(messageId, true) }

    fun restoreMessageSuspend(messageId: Long) = runOnIo { setMessageDeleted(messageId, false) }

    /**
     * Undo of a Delete or Archive just done in an open chat. Unlike a restore
     * from Trash or Archive it skips [MessageRestoreGuard]: the messages go
     * back where they were a moment ago, also in a chat that is archived.
     */
    fun undoHideMessagesSuspend(messageIds: Collection<Long>) = runOnIo {
        if (messageIds.isEmpty()) return@runOnIo
        val conversations = mutableSetOf<Long>()
        val database = db.writableDatabase
        database.beginTransaction()
        try {
            messageIds.chunked(500).forEach { chunk ->
                val ph = chunk.joinToString(",") { "?" }
                val args = chunk.map { it.toString() }.toTypedArray()
                database.rawQuery("SELECT DISTINCT conversation_id FROM messages WHERE id IN ($ph)", args)
                    .use { c -> while (c.moveToNext()) conversations += c.getLong(0) }
                database.execSQL("UPDATE messages SET deleted_at=0,cleanup_archived=0 WHERE id IN ($ph)", args)
            }
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }
        conversations.forEach { refreshConversationSnippetFor(it) }
        notifyChanged()
    }

    /** Moves single messages out of their chat into Archive → Messages (#25). */
    fun archiveMessagesSuspend(messageIds: Collection<Long>) = runOnIo {
        if (messageIds.isEmpty()) return@runOnIo
        val conversations = mutableSetOf<Long>()
        messageIds.chunked(500).forEach { chunk ->
            val ph = chunk.joinToString(",") { "?" }
            db.readableDatabase.rawQuery(
                "SELECT DISTINCT conversation_id FROM messages WHERE id IN ($ph)",
                chunk.map { it.toString() }.toTypedArray()
            ).use { c -> while (c.moveToNext()) conversations += c.getLong(0) }
        }
        trashMessagesBlocking(messageIds.toList(), System.currentTimeMillis(), archived = true)
        conversations.forEach { refreshConversationSnippetFor(it) }
        notifyChanged()
    }

    /** How many of a chat's messages sit in Archive and in Trash on their own:
     *  deleting the chat for good takes them too, and the dialog says so. */
    suspend fun hiddenMessageCounts(conversationId: Long): HiddenMessageCounts = runOnIoAsync {
        db.readableDatabase.rawQuery(
            "SELECT " +
                "COALESCE(SUM(cleanup_archived=1),0)," +
                "COALESCE(SUM(cleanup_archived=0 AND blocked_reason=''),0) " +
                "FROM messages WHERE conversation_id=? AND deleted_at>0",
            arrayOf(conversationId.toString())
        ).use { c ->
            if (c.moveToFirst()) HiddenMessageCounts(c.getInt(0), c.getInt(1))
            else HiddenMessageCounts(0, 0)
        }
    }

    /** If [messageId] is the newest message in its conversation, rewrite that
     *  row's snippet so a locked latest message doesn't leak on the home list
     *  (lock → "@Lock", unlock → the message content). */
    private fun refreshSnippetForLockToggle(messageId: Long) {
        var convoId = -1L
        db.readableDatabase.rawQuery(
            "SELECT conversation_id FROM messages WHERE id=?",
            arrayOf(messageId.toString())
        ).use { c -> if (c.moveToFirst()) convoId = c.getLong(0) }
        if (convoId == -1L) return
        val newestId = db.readableDatabase.rawQuery(
            """SELECT id FROM messages WHERE conversation_id=? AND deleted_at=0
               ORDER BY timestamp DESC, id DESC LIMIT 1""",
            arrayOf(convoId.toString())
        ).use { c -> if (c.moveToFirst()) c.getLong(0) else -1L }
        if (newestId != messageId) return
        refreshConversationSnippetFor(convoId)
    }

    fun setArchivedSuspend(conversationId: Long, archived: Boolean) {
        db.writableDatabase.execSQL(
            "UPDATE conversations SET archived=? WHERE id=?",
            arrayOf(if (archived) 1 else 0, conversationId)
        )
        notifyChanged()
    }

    /** Moves a conversation to trash (soft delete); messages are kept for restore. */
    fun trashConversationSuspend(conversationId: Long) {
        DelayedSends.cancel(conversationId)
        cancelSchedules("id=?", arrayOf(conversationId.toString()))
        db.writableDatabase.execSQL(
            "UPDATE conversations SET deleted_at=?,deleted_reason=? WHERE id=?",
            arrayOf(System.currentTimeMillis().toString(), TrashReason.MANUAL, conversationId.toString())
        )
        notifyChanged()
    }

    /** Moves a conversation to trash once it has nothing left to show: no
     *  non-deleted messages and no draft worth keeping. Otherwise a no-op, so it
     *  is safe to call on every exit from a chat. A group is never trash this
     *  way — it is a thread the user built deliberately. */
    fun trashConversationIfEmptySuspend(conversationId: Long) {
        trashIfEmptyBlocking(conversationId)
    }

    /**
     * The blocking form, for callers already on the sync executor — the group
     * thread repair empties the chats it moves messages out of and must not
     * leave them behind as nameless rows (#448).
     */
    private fun trashIfEmptyBlocking(conversationId: Long) {
        // Return the values from the query lambda instead of capturing mutable
        // locals: the capture hides the assignment from static analysis (CodeQL
        // saw `remaining` as always 0 -> java/constant-comparison).
        data class Liveness(
            val remaining: Int,
            val pending: Int,
            val draft: String,
            val recipients: Int
        )
        val liveness = db.readableDatabase.rawQuery(
            """SELECT (SELECT COUNT(*) FROM messages WHERE conversation_id=?
                         AND (deleted_at=0 OR cleanup_archived=1)),
                      (SELECT COUNT(*) FROM scheduled_messages WHERE conversation_id=?),
                      draft,
                      (SELECT COUNT(*) FROM conversation_recipients WHERE conversation_id=?)
               FROM conversations WHERE id=? AND deleted_at=0""",
            arrayOf(
                conversationId.toString(), conversationId.toString(),
                conversationId.toString(), conversationId.toString()
            )
        ).use { c ->
            if (!c.moveToFirst()) return
            Liveness(c.getInt(0), c.getInt(1), c.getString(2) ?: "", c.getInt(3))
        }
        // Archived messages count as content: trashing their chat would take
        // them out of Archive and, 30 days on, delete them with it (#25).
        // A draft only keeps the chat around while drafts are actually surfaced;
        // a leftover column value from when the feature was on must not.
        // A queued message is content the user is waiting on. It lives in its own
        // table, so without counting it the chat looks empty the moment the draft
        // is cleared on scheduling and the conversation vanishes from the list.
        // A group with members stays too: it was created on purpose and has not
        // been written to yet, so an empty group must not vanish on the way out.
        if (ConversationLiveness.keepAlive(
                liveness.remaining, liveness.pending, liveness.draft, liveness.recipients
            )
        ) return
        // A chat with a cleanup rule is hidden while empty, not trashed:
        // trashing it would start a fresh chat, without the rule, on the
        // sender's next message.
        if (hasSenderCleanupRuleBlocking(conversationId)) return
        db.writableDatabase.execSQL(
            "UPDATE conversations SET deleted_at=?,deleted_reason=? WHERE id=?",
            arrayOf(System.currentTimeMillis().toString(), TrashReason.MANUAL, conversationId.toString())
        )
        notifyChanged()
    }

    fun restoreFromTrashSuspend(conversationId: Long) {
        // Restoring must also leave the Archive: a chat that was archived and
        // then trashed would otherwise come back to Archived, where the Inbox
        // (and its search) never shows it — #405.
        db.writableDatabase.execSQL(
            "UPDATE conversations SET deleted_at=0,archived=0 WHERE id=?",
            arrayOf(conversationId.toString())
        )
        notifyChanged()
    }

    fun emptyTrashSuspend() {
        val trashed = mutableListOf<Long>()
        db.readableDatabase.rawQuery("SELECT id FROM conversations WHERE deleted_at>0", null)
            .use { c -> while (c.moveToNext()) trashed.add(c.getLong(0)) }
        purgeProviderMessages(trashed)
        db.writableDatabase.execSQL(
            "DELETE FROM message_provider_ids WHERE message_id IN " +
                "(SELECT id FROM messages WHERE conversation_id IN " +
                "(SELECT id FROM conversations WHERE deleted_at>0))"
        )
        db.writableDatabase.execSQL(
            "DELETE FROM messages WHERE conversation_id IN (SELECT id FROM conversations WHERE deleted_at>0)"
        )
        cancelSchedules("deleted_at>0")
        db.writableDatabase.execSQL("DELETE FROM conversations WHERE deleted_at>0")
        notifyChanged()
    }

    /** Best-effort removal of permanently-deleted messages from the system
     *  SMS/MMS provider, so the periodic [syncFromSystem] doesn't resurrect them.
     *  Needs default-SMS-app (or WRITE_SMS); skipped silently otherwise. */
    private fun purgeProviderMessages(conversationIds: List<Long>) {
        try {
            if (conversationIds.isEmpty()) return
            val ph = conversationIds.joinToString(",") { "?" }
            data class Purge(val transport: String, val sysId: Long)
            val ids = mutableSetOf<Purge>()
            // Every provider row the conversation owns, not just the one in
            // messages.sys_id: a group message writes one per recipient, and
            // deleting the chat must not leave the rest in the Sent box to be
            // re-imported as a new 1:1.
            db.readableDatabase.rawQuery(
                """SELECT p.transport, p.sys_id FROM message_provider_ids p
                   JOIN messages m ON m.id = p.message_id
                   WHERE m.conversation_id IN ($ph)""",
                conversationIds.map { it.toString() }.toTypedArray()
            ).use { c -> while (c.moveToNext()) ids.add(Purge(c.getString(0), c.getLong(1))) }
            // Plus the primary row recorded on the message itself: a row this
            // build stored before the linkage table knew about it would
            // otherwise survive the purge and be re-imported on the next sync.
            db.readableDatabase.rawQuery(
                """SELECT transport, sys_id FROM messages
                   WHERE conversation_id IN ($ph) AND sys_id>0""",
                conversationIds.map { it.toString() }.toTypedArray()
            ).use { c -> while (c.moveToNext()) ids.add(Purge(c.getString(0), c.getLong(1))) }
            ids.groupBy { it.transport }.forEach { (transport, messages) ->
                val uri = MmsSupport.providerUri(transport)?.let(android.net.Uri::parse) ?: return@forEach
                messages.map { it.sysId }.chunked(200).forEach { chunk ->
                    val placeholders = chunk.joinToString(",") { "?" }
                    context.contentResolver.delete(
                        uri,
                        "_id IN ($placeholders)",
                        chunk.map { it.toString() }.toTypedArray()
                    )
                }
            }
        } catch (e: Exception) {
            android.util.Log.w("RepoSync", "Provider purge skipped: ${e.message}")
        }
    }
    /** Null until the first cleanup pass has looked; false skips the pass
     *  that follows every change, so users with no rules pay nothing. */
    @Volatile private var hasSenderCleanupRules: Boolean? = null

    fun senderCleanupRule(conversationId: Long): SenderCleanupRule = runOnIo {
        senderCleanupRuleBlocking(conversationId)
    }

    private fun senderCleanupRuleBlocking(conversationId: Long): SenderCleanupRule =
        db.readableDatabase.rawQuery(
            "SELECT mode,minutes,keep_count,destination FROM sender_cleanup WHERE conversation_id=?",
            arrayOf(conversationId.toString())
        ).use { c ->
            if (!c.moveToFirst()) SenderCleanupRule()
            else SenderCleanupRule(
                mode = SenderCleanupMode.fromKey(c.getString(0)),
                minutes = c.getInt(1),
                keepCount = c.getInt(2),
                destination = CleanupDestination.fromKey(c.getString(3))
            )
        }

    /** Off removes the row. Saving runs a pass at once, so messages that are
     *  already past the new rule are cleaned straight away. */
    fun setSenderCleanupRule(conversationId: Long, rule: SenderCleanupRule) = runOnIo {
        val r = SenderCleanupPolicy.normalized(rule)
        if (r.active) {
            db.writableDatabase.execSQL(
                """INSERT OR REPLACE INTO sender_cleanup(conversation_id,mode,minutes,keep_count,destination)
                   VALUES(?,?,?,?,?)""",
                arrayOf<Any?>(conversationId, r.mode.key, r.minutes, r.keepCount, r.destination.key)
            )
        } else {
            db.writableDatabase.execSQL(
                "DELETE FROM sender_cleanup WHERE conversation_id=?", arrayOf(conversationId)
            )
        }
        hasSenderCleanupRules = null
        notifyChanged()
        applySenderCleanupBlocking()
    }

    private fun hasSenderCleanupRuleBlocking(conversationId: Long): Boolean =
        db.readableDatabase.rawQuery(
            "SELECT 1 FROM sender_cleanup WHERE conversation_id=?", arrayOf(conversationId.toString())
        ).use { it.moveToFirst() }

    /**
     * A new chat with a sender whose old chat sits in Trash takes over that
     * chat's cleanup rule, so the rule outlives a chat that was trashed
     * (before rule chats were hidden instead, or by hand).
     */
    private fun inheritSenderCleanupRule(conversationId: Long, address: String) {
        db.writableDatabase.execSQL(
            """INSERT OR IGNORE INTO sender_cleanup(conversation_id,mode,minutes,keep_count,destination)
               SELECT ?,s.mode,s.minutes,s.keep_count,s.destination
               FROM sender_cleanup s JOIN conversations c ON c.id=s.conversation_id
               WHERE c.address=? AND c.id<>?
               ORDER BY c.deleted_at ASC, c.id DESC LIMIT 1""",
            arrayOf<Any?>(conversationId, address, conversationId)
        )
        hasSenderCleanupRules = null
    }

    fun applySenderCleanup(now: Long = System.currentTimeMillis()) = runOnIo {
        applySenderCleanupBlocking(now)
    }

    /**
     * One pass over every rule. Trashed and group conversations are skipped:
     * the rule is for a 1:1 sender, and a thread in Trash is already on its
     * way out. Re-arms the timer for the next time rule that comes due.
     */
    private fun applySenderCleanupBlocking(now: Long = System.currentTimeMillis()) {
        data class Row(val conversationId: Long, val rule: SenderCleanupRule)
        val rows = mutableListOf<Row>()
        db.readableDatabase.rawQuery(
            """SELECT s.conversation_id,s.mode,s.minutes,s.keep_count,s.destination
               FROM sender_cleanup s JOIN conversations c ON c.id=s.conversation_id
               WHERE c.deleted_at=0
                 AND (SELECT COUNT(*) FROM conversation_recipients r
                      WHERE r.conversation_id=s.conversation_id AND TRIM(r.address)<>'')<=1""",
            null
        ).use { c ->
            while (c.moveToNext()) {
                rows += Row(
                    c.getLong(0),
                    SenderCleanupRule(
                        SenderCleanupMode.fromKey(c.getString(1)), c.getInt(2), c.getInt(3),
                        CleanupDestination.fromKey(c.getString(4))
                    )
                )
            }
        }
        hasSenderCleanupRules = rows.isNotEmpty()
        var nextDue: Long? = null
        var changed = false
        for (row in rows) {
            val live = mutableListOf<CleanupCandidate>()
            db.readableDatabase.rawQuery(
                "SELECT id,timestamp FROM messages WHERE conversation_id=? AND deleted_at=0",
                arrayOf(row.conversationId.toString())
            ).use { c -> while (c.moveToNext()) live += CleanupCandidate(c.getLong(0), c.getLong(1)) }
            val doomed = SenderCleanupPolicy.toClean(row.rule, live, now)
            if (doomed.isNotEmpty()) {
                when (row.rule.destination) {
                    CleanupDestination.ARCHIVE -> trashMessagesBlocking(doomed, now, archived = true)
                    CleanupDestination.TRASH -> trashMessagesBlocking(doomed, now, archived = false)
                    CleanupDestination.DELETE -> deleteMessagesForeverBlocking(doomed)
                }
                refreshConversationSnippetFor(row.conversationId)
                changed = true
            }
            val doomedSet = doomed.toHashSet()
            SenderCleanupPolicy.nextDueAt(row.rule, live.filter { it.id !in doomedSet })?.let { due ->
                nextDue = nextDue?.let { minOf(it, due) } ?: due
            }
        }
        // The pass runs after every change; the alarm is set again only when
        // its time moved, or once that time has come (the alarm fired).
        if (nextDue != armedCleanupAt || nextDue?.let { it <= now } == true) {
            com.redpantyhose.messages_minus.sms.SenderCleanupAlarm.arm(context, nextDue)
            armedCleanupAt = nextDue
        }
        if (changed) notifyChanged()
    }

    /** When the cleanup alarm was last set for; a fresh process sets it once. */
    @Volatile
    private var armedCleanupAt: Long? = Long.MIN_VALUE

    private fun trashMessagesBlocking(ids: List<Long>, now: Long, archived: Boolean) {
        ids.chunked(500).forEach { chunk ->
            val ph = chunk.joinToString(",") { "?" }
            db.writableDatabase.execSQL(
                "UPDATE messages SET deleted_at=?,cleanup_archived=? WHERE id IN ($ph)",
                (listOf<Any?>(now, if (archived) 1 else 0) + chunk).toTypedArray()
            )
        }
    }

    /** Removes messages for good, the system provider's copies first: purging
     *  afterwards finds no rows to join and the next sync re-imports them. */
    private fun deleteMessagesForeverBlocking(ids: List<Long>) {
        purgeProviderRowsForMessages(ids)
        ids.chunked(500).forEach { chunk ->
            val ph = chunk.joinToString(",") { "?" }
            db.writableDatabase.execSQL(
                "DELETE FROM messages WHERE id IN ($ph)", arrayOf<Any?>(*chunk.toTypedArray())
            )
        }
    }

    private fun purgeProviderRowsForMessages(messageIds: List<Long>) {
        if (messageIds.isEmpty()) return
        try {
            val ids = mutableSetOf<Pair<String, Long>>()
            messageIds.chunked(500).forEach { chunk ->
                val ph = chunk.joinToString(",") { "?" }
                val args = chunk.map { it.toString() }.toTypedArray()
                db.readableDatabase.rawQuery(
                    "SELECT transport, sys_id FROM message_provider_ids WHERE message_id IN ($ph)", args
                ).use { c -> while (c.moveToNext()) ids += c.getString(0) to c.getLong(1) }
                db.readableDatabase.rawQuery(
                    "SELECT transport, sys_id FROM messages WHERE id IN ($ph) AND sys_id>0", args
                ).use { c -> while (c.moveToNext()) ids += c.getString(0) to c.getLong(1) }
            }
            ids.groupBy { it.first }.forEach { (transport, pairs) ->
                val uri = MmsSupport.providerUri(transport)?.let(android.net.Uri::parse) ?: return@forEach
                pairs.map { it.second }.chunked(200).forEach { chunk ->
                    context.contentResolver.delete(
                        uri,
                        "_id IN (${chunk.joinToString(",") { "?" }})",
                        chunk.map { it.toString() }.toTypedArray()
                    )
                }
            }
        } catch (e: Exception) {
            android.util.Log.w("SenderCleanup", "Provider purge skipped: ${e.message}")
        }
    }

    /** Hard-deletes the selected [buckets] once they are older than their own
     *  window. Both buckets remove whole conversation rows. */
    fun purgeRetainedSuspend(
        buckets: Set<RetentionBucket>,
        trashDays: Int,
        spamDays: Int
    ) = runOnIo {
        // On the database thread like every other write, and the lists are told
        // when something went: an open Trash kept showing purged chats.
        if (buckets.isEmpty()) return@runOnIo
        val now = System.currentTimeMillis()
        val stale = mutableListOf<Long>()
        var purged = false

        // Collect every stale id first, and purge the provider rows BEFORE
        // deleting the local ones: purgeProviderMessages joins messages /
        // message_provider_ids, so purging after the DELETEs found nothing
        // and the provider rows re-imported as new messages.
        fun collectStale(bucket: RetentionBucket) {
            val arg = argFor(bucket, now, trashDays, spamDays)
            val sql = RetentionPolicy.sql(bucket)
            db.readableDatabase.rawQuery(
                "SELECT id FROM conversations WHERE $sql", arg
            ).use { c -> while (c.moveToNext()) stale.add(c.getLong(0)) }
        }
        if (RetentionBucket.TRASH in buckets) collectStale(RetentionBucket.TRASH)
        if (RetentionBucket.BLOCKED_SENDERS in buckets) collectStale(RetentionBucket.BLOCKED_SENDERS)

        purgeProviderMessages(stale)
        if (RetentionBucket.TRASH in buckets) {
            val arg = argFor(RetentionBucket.TRASH, now, trashDays, spamDays)
            val sql = RetentionPolicy.sql(RetentionBucket.TRASH)
            // Single messages in Trash age on the same clock as whole chats.
            val trashedMessages = mutableListOf<Long>()
            db.readableDatabase.rawQuery(
                "SELECT id FROM messages WHERE ${RetentionPolicy.TRASHED_MESSAGE_SQL}", arg
            ).use { c -> while (c.moveToNext()) trashedMessages += c.getLong(0) }
            purged = trashedMessages.isNotEmpty()
            deleteMessagesForeverBlocking(trashedMessages)
            db.writableDatabase.execSQL(
                "DELETE FROM messages WHERE conversation_id IN " +
                    "(SELECT id FROM conversations WHERE $sql)",
                arg
            )
            cancelSchedules(sql, arg)
            db.writableDatabase.execSQL("DELETE FROM conversations WHERE $sql", arg)
        }
        if (RetentionBucket.BLOCKED_SENDERS in buckets) {
            val arg = argFor(RetentionBucket.BLOCKED_SENDERS, now, trashDays, spamDays)
            val sql = RetentionPolicy.sql(RetentionBucket.BLOCKED_SENDERS)
            db.writableDatabase.execSQL(
                "DELETE FROM messages WHERE conversation_id IN " +
                    "(SELECT id FROM conversations WHERE $sql)",
                arg
            )
            cancelSchedules(sql, arg)
            db.writableDatabase.execSQL("DELETE FROM conversations WHERE $sql", arg)
        }
        if (purged || stale.isNotEmpty()) notifyChanged()
    }

    /** The lines a grouped notification should carry: only what the other person
     *  has sent and only what is still unread. A plain blocking read, because the
     *  notification is built on a receiver thread, not from a Flow. */
    fun notificationHistory(
        conversationId: Long,
        maxLines: Int
    ): List<com.redpantyhose.messages_minus.sms.NotificationLine> = runOnIo {
        var unread = 0
        db.readableDatabase.rawQuery(
            "SELECT unread_count FROM conversations WHERE id=?",
            arrayOf(conversationId.toString())
        ).use { c -> if (c.moveToFirst()) unread = c.getInt(0) }
        val out = mutableListOf<com.redpantyhose.messages_minus.sms.NotificationLine>()
        db.readableDatabase.rawQuery(
            "SELECT body,timestamp,media_type,media_uri FROM messages WHERE conversation_id=? AND deleted_at=0" +
                " AND is_me=0 AND locked=0 ORDER BY timestamp DESC, id DESC LIMIT ?",
            arrayOf(
                conversationId.toString(),
                com.redpantyhose.messages_minus.sms.NotificationHistory
                    .takeCount(unread, maxLines).toString()
            )
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    com.redpantyhose.messages_minus.sms.NotificationLine(
                        text = c.getString(0) ?: "",
                        timestamp = c.getLong(1),
                        fromMe = false,
                        isImage = c.getString(2) == "image",
                        imageUri = c.getString(3)?.takeIf { it.isNotEmpty() },
                        isAudio = c.getString(2) == "audio"
                    )
                )
            }
        }
        out.reversed()
    }

    private fun argFor(
        bucket: RetentionBucket,
        now: Long,
        trashDays: Int,
        spamDays: Int
    ): Array<String> =
        arrayOf(RetentionPolicy.cutoffFor(bucket, now, trashDays, spamDays).toString())

    /** Permanently deletes a conversation and its messages. */
    fun deleteConversationSuspend(conversationId: Long) {
        DelayedSends.cancel(conversationId)
        purgeProviderMessages(listOf(conversationId))
        db.writableDatabase.execSQL(
            "DELETE FROM message_provider_ids WHERE message_id IN " +
                "(SELECT id FROM messages WHERE conversation_id=?)",
            arrayOf(conversationId)
        )
        db.writableDatabase.execSQL(
            "DELETE FROM messages WHERE conversation_id=?", arrayOf(conversationId)
        )
        cancelSchedules("id=?", arrayOf(conversationId.toString()))
        db.writableDatabase.execSQL(
            "DELETE FROM conversations WHERE id=?", arrayOf(conversationId)
        )
        notifyChanged()
    }

    /**
     * Cancels what is still scheduled in chats the user deletes: nobody expects
     * a deleted chat to send something later, and a group's row would then go
     * to its first member alone. A private chat's row is also found by its
     * number, since an emptied chat may have been created anew.
     */
    private fun cancelSchedules(conversationsWhere: String, args: Array<String> = emptyArray()) {
        val ids = mutableListOf<Long>()
        db.readableDatabase.rawQuery(
            """SELECT id FROM scheduled_messages WHERE conversation_id IN
                 (SELECT id FROM conversations WHERE $conversationsWhere)
               OR (conversation_id NOT IN (SELECT id FROM conversations) AND address IN
                 (SELECT address FROM conversations WHERE ($conversationsWhere) AND $PRIVATE_CHAT))""",
            args + args
        ).use { c -> while (c.moveToNext()) ids += c.getLong(0) }
        for (id in ids) {
            db.writableDatabase.execSQL("DELETE FROM scheduled_messages WHERE id=?", arrayOf<Any>(id))
            ScheduledMessageSender.cancel(context, id)
            ScheduledNotifications.cancel(context, id)
        }
    }

    fun setReactionsSuspend(messageId: Long, reactions: Map<String, Int>) {
        db.writableDatabase.execSQL(
            "UPDATE messages SET reactions=? WHERE id=?",
            arrayOf<Any?>(serializeReactions(reactions), messageId)
        )
        notifyChanged()
    }

    /**
     * Applies a reaction that arrived as text from another of our devices
     * (#188). Finds the newest message in the conversation whose body matches
     * the quoted snippet and toggles the emoji on it. Returns false when nothing
     * matches, so the caller stores the text as an ordinary message instead.
     */
    suspend fun applyIncomingReaction(
        address: String,
        emoji: String,
        snippet: String,
        added: Boolean
    ): Boolean = runOnIoAsync {
        val convoId = conversationIdForAddressBlocking(address) ?: return@runOnIoAsync false
        // Normalised snippet + pure matcher: a curly-quoted iOS tapback must
        // match the body it quotes, newest first.
        val wanted = ReactionFallback.normalizedSnippet(snippet)
        val like = MessageSearch.likeEscape(wanted) + "%"
        var targetId = -1L
        var current = ""
        db.readableDatabase.rawQuery(
            "SELECT id,body,reactions FROM messages WHERE conversation_id=? AND deleted_at=0 " +
                "AND body LIKE ? ESCAPE '\\' ORDER BY timestamp DESC, id DESC",
            arrayOf(convoId.toString(), like)
        ).use { c ->
            while (c.moveToNext()) {
                if (targetId < 0 && ReactionFallback.matchesBody(c.getString(1).orEmpty(), wanted)) {
                    targetId = c.getLong(0)
                    current = c.getString(2)
                    break
                }
            }
        }
        if (targetId < 0) return@runOnIoAsync false
        val map = parseReactions(current).toMutableMap()
        if (added) map[emoji] = (map[emoji] ?: 0) + 1 else map.remove(emoji)
        db.writableDatabase.execSQL(
            "UPDATE messages SET reactions=? WHERE id=?",
            arrayOf<Any?>(serializeReactions(map), targetId)
        )
        notifyChanged()
        true
    }

    fun markMessageStatusSuspend(messageId: Long, status: String) {
        // An album is several rows behind one provider MMS, and the status
        // broadcast names the one row that was remembered. Updating every row
        // that shares its sys_id keeps the bubble's status line truthful.
        // SMS and MMS number their rows separately, so the transport counts too.
        val idsClause = "id=? OR (sys_id>0 AND (transport, sys_id)=(SELECT transport, sys_id FROM messages WHERE id=?))"
        if (status == "delivered") {
            db.writableDatabase.execSQL(
                "UPDATE messages SET status=?, delivered_at=? WHERE $idsClause",
                arrayOf<Any?>(status, System.currentTimeMillis(), messageId, messageId)
            )
        } else {
            db.writableDatabase.execSQL(
                "UPDATE messages SET status=? WHERE $idsClause",
                arrayOf<Any?>(status, messageId, messageId)
            )
        }
        notifyChanged()
    }

    fun setPinnedSuspend(id: Long, pinned: Boolean) {
        db.writableDatabase.execSQL(
            "UPDATE conversations SET pinned=? WHERE id=?",
            arrayOf(if (pinned) 1 else 0, id)
        )
        notifyChanged()
    }

    fun setMutedUntilSuspend(ids: Collection<Long>, mutedUntil: Long) = runOnIo {
        if (ids.isEmpty()) return@runOnIo
        db.writableDatabase.execSQL(
            "UPDATE conversations SET muted_until=? WHERE id IN (${ids.joinToString(",")})",
            arrayOf(mutedUntil)
        )
        notifyChanged()
    }

    /** Whether a new message in this chat posts silently (#5). */
    fun isConversationMutedBlocking(conversationId: Long, now: Long = System.currentTimeMillis()): Boolean =
        db.readableDatabase.rawQuery(
            "SELECT muted_until FROM conversations WHERE id=?",
            arrayOf(conversationId.toString())
        ).use { c -> c.moveToFirst() && ChatMute.isMuted(c.getLong(0), now) }

    fun unpinAll() {
        db.writableDatabase.execSQL("UPDATE conversations SET pinned=0 WHERE pinned=1")
        notifyChanged()
    }

    fun saveDraft(conversationId: Long, draft: String) {
        val now = System.currentTimeMillis()
        db.writableDatabase.execSQL(
            "UPDATE conversations SET draft=?,draft_date=? WHERE id=?",
            arrayOf<Any?>(draft, now, conversationId)
        )
        notifyChanged()
    }

    /** Clears the draft that was just sent, keeping what was typed after it. */
    fun dropSentDraft(conversationId: Long, sent: String) = runOnIo {
        val draft = db.readableDatabase.rawQuery(
            "SELECT draft FROM conversations WHERE id=?", arrayOf(conversationId.toString())
        ).use { c -> if (c.moveToFirst()) c.getString(0).orEmpty() else return@runOnIo }
        val left = DelayedSends.remainingDraft(draft, sent)
        if (left != draft) saveDraft(conversationId, left)
    }

    /** number -> stored mode key, or "" for a number that is not marked. */
    private val blockedCache = java.util.concurrent.ConcurrentHashMap<String, String>()

    /** The spam mode stored for exactly [number], or null when it is not marked. */
    private fun spamModeForNumber(number: String): SpamMode? {
        val key = blockedCache[number] ?: runOnIo {
            db.readableDatabase.rawQuery(
                "SELECT mode FROM blocked_numbers WHERE number=?",
                arrayOf(number)
            ).use { c -> if (c.moveToFirst()) c.getString(0).orEmpty().ifEmpty { SpamMode.KEEP.key } else "" }
        }.also { blockedCache[number] = it }
        return if (key.isEmpty()) null else SpamMode.fromKey(key)
    }

    fun isNumberBlocked(number: String): Boolean = spamModeForNumber(number) != null

    /** Invalidates the in-process block cache; call after [blockNumber]/[unblockNumber]. */
    private fun invalidateBlockCache(number: String) {
        blockedCache.remove(number)
        blockedCache.remove(canonical(number).ifEmpty { number })
    }

    /** What happens to a message from [address], matching canonical spellings;
     *  null when the sender is not marked as spam. */
    fun spamModeFor(address: String): SpamMode? {
        spamModeForNumber(address)?.let { return it }
        val canon = canonical(address).ifEmpty { address }
        return if (canon != address) spamModeForNumber(canon) else null
    }

    /** True when [address] is on the blocklist, matching canonical spellings. */
    fun isAddressBlocked(address: String): Boolean = spamModeFor(address) != null

    /** Counts one message from a marked sender, for the Spammers list. */
    fun countSpamArrival(address: String) {
        val canon = canonical(address).ifEmpty { address }
        runOnIo {
            db.writableDatabase.execSQL(
                "UPDATE blocked_numbers SET arrivals=arrivals+1 WHERE number IN (?,?)",
                arrayOf(address, canon)
            )
        }
    }

    /** Drops an SMS from a sender marked "delete on arrival": nothing is
     *  stored, the provider copy (if the system wrote one) is removed, and the
     *  Spammers list counts it. */
    fun dropSpamArrival(address: String, sysId: Long = 0L) {
        countSpamArrival(address)
        if (sysId > 0) deleteProviderRows(MmsSupport.TRANSPORT_SMS, listOf(sysId))
        notifyChanged()
    }

    /** Removes rows from the system provider; failures are left for later. */
    private fun deleteProviderRows(transport: String, ids: List<Long>) {
        val _ = runCatching {
            val uri = MmsSupport.providerUri(transport)?.let(android.net.Uri::parse) ?: return
            ids.chunked(200).forEach { chunk ->
                context.contentResolver.delete(
                    uri, "_id IN (${chunk.joinToString(",") { "?" }})",
                    chunk.map { it.toString() }.toTypedArray()
                )
            }
        }
    }

    /**
     * The conversation [address] means, for the notification and every other
     * caller that only has a number to go on.
     *
     * It delegates instead of running its own query: a chat can share its
     * address with a group started from it, and this used to take whichever
     * row came first, so a private text posted the group's notification
     * (#524). [conversationIdForAddressBlocking] already settles that tie in
     * favour of the private chat, and one rule means the notification and the
     * message it announces can never disagree.
     */
    fun conversationIdForAddress(address: String): Long? = runOnIo {
        conversationIdForAddressBlocking(address)
    }

    /** Unread messages in one conversation, read synchronously for the
     *  notification badge. Zero when the row is gone. */
    fun unreadCountFor(conversationId: Long?): Int {
        if (conversationId == null) return 0
        var count = 0
        db.readableDatabase.rawQuery(
            "SELECT unread_count FROM conversations WHERE id=?",
            arrayOf(conversationId.toString())
        ).use { c -> if (c.moveToFirst()) count = c.getInt(0) }
        return count
    }

    /** Address and preview body of every conversation the shade should be
     *  showing after a boot or an app update wiped it (#345). Same rows the
     *  live receive path posts for — not blocked, not deleted, still unread —
     *  with the snippet the list itself shows, so a locked thread previews
     *  '@Lock' and a picture 'Photo' exactly as everywhere else. */
    fun unreadForRepostBlocking(): List<UnreadForRepost> = runOnIo {
        val out = mutableListOf<UnreadForRepost>()
        db.readableDatabase.rawQuery(
            """SELECT address, snippet, id, timestamp, unread_count FROM conversations
               WHERE deleted_at=0 AND blocked=0 AND unread_count>0 AND snippet!=''
               ORDER BY timestamp DESC""",
            null
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    UnreadForRepost(
                        address = c.getString(0),
                        snippet = c.getString(1) ?: "",
                        conversationId = c.getLong(2),
                        newest = c.getLong(3),
                        unread = c.getInt(4)
                    )
                )
            }
        }
        out
    }

    /** One conversation worth re-posting after a boot, an update or a restore. */
    data class UnreadForRepost(
        val address: String,
        val snippet: String,
        val conversationId: Long,
        val newest: Long,
        val unread: Int
    )

    // A chat's notifications live in one place: whether it owns a channel of its
    // own (chat details → Notifications) and that channel's settings in Android
    // (off / silent / sound). The app keeps no mute of its own — a second switch
    // could only ever disagree with the channel (#339).

    /**
     * One conversation's notification-channel inputs, or null when the row is
     * gone or trashed.
     */
    fun conversationChannelTargetBlocking(conversationId: Long): ConversationChannelTarget? {
        var out: ConversationChannelTarget? = null
        db.readableDatabase.rawQuery(
            "$CHANNEL_TARGET_SELECT WHERE c.deleted_at=0 AND c.id=?",
            arrayOf(conversationId.toString())
        ).use { c -> if (c.moveToFirst()) out = readChannelTarget(c) }
        return out
    }

    /** Conversations that still exist, so channels of deleted ones can be pruned. */
    fun liveConversationIdsBlocking(): Set<Long> {
        val out = mutableSetOf<Long>()
        db.readableDatabase.rawQuery(
            "SELECT id FROM conversations WHERE deleted_at=0", null
        ).use { c -> while (c.moveToNext()) out.add(c.getLong(0)) }
        return out
    }

    private fun readChannelTarget(c: android.database.Cursor): ConversationChannelTarget =
        ConversationChannelTarget(
            conversationId = c.getLong(0),
            address = c.getString(1),
            name = c.getString(2),
            display = c.getString(3),
            groupTitle = c.getString(4).orEmpty(),
            recipients = c.getInt(5)
        )

    fun blockedNumbers(): Flow<List<BlockedNumber>> = observe {
        val out = mutableListOf<BlockedNumber>()
        db.readableDatabase.rawQuery(
            "SELECT id,number,timestamp,mode,arrivals FROM blocked_numbers ORDER BY timestamp DESC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    BlockedNumber(
                        id = c.getLong(0),
                        number = c.getString(1),
                        timestamp = c.getLong(2),
                        mode = SpamMode.fromKey(c.getString(3)),
                        arrivals = c.getInt(4)
                    )
                )
            }
        }
        out
    }

    /**
     * Marks [number] as spam. [mode] decides what happens to its next
     * messages; [trashChat] also moves its existing conversations to Trash.
     * Marking an already marked number again only changes its mode.
     */
    fun markAsSpam(number: String, mode: SpamMode, trashChat: Boolean = false) {
        restoreSpamMarker(BlockedNumber(number = number, mode = mode))
        if (trashChat) {
            for (id in blockedConversationIds(number)) {
                cancelSchedules("id=?", arrayOf(id.toString()))
                db.writableDatabase.execSQL(
                    "UPDATE conversations SET deleted_at=?,deleted_reason=? WHERE id=? AND deleted_at=0",
                    arrayOf<Any?>(System.currentTimeMillis(), TrashReason.MANUAL, id)
                )
            }
            notifyChanged()
        }
    }

    /** Writes [entry] back as it was, for Undo after an unblock: same date,
     *  same mode, same count. */
    fun restoreSpamMarker(entry: BlockedNumber) {
        val number = entry.number
        val cv = ContentValues().apply {
            put("number", number)
            put("timestamp", entry.timestamp)
            put("mode", entry.mode.key)
            put("arrivals", entry.arrivals)
        }
        val inserted = db.writableDatabase.insertWithOnConflict(
            "blocked_numbers", null, cv, SQLiteDatabase.CONFLICT_IGNORE
        )
        if (inserted == -1L) {
            db.writableDatabase.execSQL(
                "UPDATE blocked_numbers SET mode=? WHERE number=?", arrayOf(entry.mode.key, number)
            )
        }
        invalidateBlockCache(number)
        setConversationBlockedForAddress(number, blocked = true)
        notifyChanged()
        // The launcher badge sums the numbers of the app's live notifications,
        // and a thread that moves to Blocked keeps its unread number
        // forever otherwise: the messages it counted stay unread there, and
        // the ones that follow are never posted. Cancelling at block time is
        // the only place the count can drop (#345).
        NotificationHelper.clearBlockedConversationNotifications(
            context, blockedConversationIds(number), number
        )
    }

    fun unblockNumber(number: String) {
        db.writableDatabase.execSQL("DELETE FROM blocked_numbers WHERE number=?", arrayOf(number))
        invalidateBlockCache(number)
        setConversationBlockedForAddress(number, blocked = false)
        notifyChanged()
    }

    private fun setConversationBlockedForAddress(number: String, blocked: Boolean) {
        val flag = if (blocked) 1 else 0
        // Ageing a blocked sender from when it was blocked, not from its last
        // message, is what lets auto-delete ever reach a sender that keeps texting.
        val blockedAt = if (blocked) System.currentTimeMillis() else 0
        // A group carries its first member's number but is not that person's
        // chat. Unblocking still reaches groups an older version hid.
        val scope = if (blocked) "AND $PRIVATE_CHAT" else ""
        db.writableDatabase.execSQL(
            "UPDATE conversations SET blocked=?,blocked_at=? WHERE address=? $scope",
            arrayOf<Any?>(flag, blockedAt, canonical(number).ifEmpty { number })
        )
        db.writableDatabase.execSQL(
            "UPDATE conversations SET blocked=?,blocked_at=? WHERE address=? $scope",
            arrayOf<Any?>(flag, blockedAt, number)
        )
    }

    /** Conversation ids matching [number] in either spelling — the same two the
     *  block flag above covers, so notification and flag never disagree. */
    private fun blockedConversationIds(number: String): List<Long> {
        val out = mutableListOf<Long>()
        for (address in LinkedHashSet(listOf(canonical(number).ifEmpty { number }, number))) {
            db.readableDatabase.rawQuery("SELECT id FROM conversations WHERE address=? AND $PRIVATE_CHAT", arrayOf(address)).use { c ->
                while (c.moveToNext()) out.add(c.getLong(0))
            }
        }
        return out.distinct()
    }

    fun scheduledMessages(): Flow<List<ScheduledMessage>> = observe { readScheduledMessages() }

    /** The same rows outside a flow: the shade reconciles at boot and at app
     *  start, where nothing is collecting. */
    fun scheduledMessagesBlocking(): List<ScheduledMessage> = readScheduledMessages()

    private fun readScheduledMessages(): List<ScheduledMessage> =
        db.readableDatabase.rawQuery(
            "SELECT $SCHEDULED_COLUMNS FROM scheduled_messages ORDER BY timestamp ASC", null
        ).use { c -> buildList { while (c.moveToNext()) add(scheduledFrom(c)) } }

    private fun scheduledFrom(c: android.database.Cursor) = ScheduledMessage(
        id = c.getLong(0),
        address = c.getString(1),
        body = c.getString(2),
        timestamp = c.getLong(3),
        conversationId = c.getLong(4),
        subId = c.getInt(5),
        groupTitle = c.getString(6)
    )

    fun addScheduledMessage(address: String, body: String, timestamp: Long, conversationId: Long, subId: Int): Long {
        require(address.isNotBlank()) { "Address must not be blank" }
        require(body.isNotBlank()) { "Message body must not be blank" }
        require(body.length <= 1600) { "Message body exceeds 1600 characters" }
        require(timestamp > System.currentTimeMillis()) { "Scheduled time must be in the future" }
        val cv = ContentValues().apply {
            put("address", address)
            put("body", body)
            put("timestamp", timestamp)
            put("conversation_id", conversationId)
            put("sub_id", subId)
        }
        val id = db.writableDatabase.insertOrThrow("scheduled_messages", null, cv)
        notifyChanged()
        return id
    }

    fun deleteScheduledMessage(id: Long) {
        db.writableDatabase.execSQL("DELETE FROM scheduled_messages WHERE id=?", arrayOf(id))
        notifyChanged()
    }

    /**
     * Takes a due row off the queue before it is sent; true for exactly one
     * caller. A boot starts the app and the boot receiver, and both re-sent a
     * row that came due while the phone was off; the alarm could add a third.
     */
    fun claimScheduledMessage(id: Long): Boolean {
        val taken = db.writableDatabase.delete("scheduled_messages", "id=?", arrayOf(id.toString())) > 0
        if (taken) notifyChanged()
        return taken
    }

    suspend fun scheduledMessageById(id: Long): ScheduledMessage? = runOnIoAsync {
        db.readableDatabase.rawQuery(
            "SELECT $SCHEDULED_COLUMNS FROM scheduled_messages WHERE id=?",
            arrayOf(id.toString())
        ).use { c ->
            if (c.moveToFirst()) scheduledFrom(c) else null
        }
    }

    fun updateScheduledMessage(id: Long, timestamp: Long, body: String? = null) {
        require(timestamp > System.currentTimeMillis()) { "Scheduled time must be in the future" }
        require(body == null || body.isNotBlank()) { "Message body must not be blank" }
        require(body == null || body.length <= 1600) { "Message body exceeds 1600 characters" }
        val updated = db.writableDatabase.update(
            "scheduled_messages",
            ContentValues().apply {
                put("timestamp", timestamp)
                if (body != null) put("body", body)
            },
            "id=?",
            arrayOf(id.toString())
        )
        require(updated > 0) { "No scheduled message with id $id" }
        notifyChanged()
    }

    fun peekBackupFormat(context: Context, sourceUri: android.net.Uri): BackupFormat {
        return try {
            context.contentResolver.openInputStream(sourceUri)?.use { inp ->
                val magic = ByteArray(16)
                val read = inp.read(magic)
                when {
                    read >= 4 && BackupCrypto.isPinMagic(magic.copyOf(4)) -> BackupFormat.PIN
                    // A SQLite database names itself in its first 16 bytes, so an
                    // unencrypted backup is recognisable without trying to
                    // decrypt it.
                    read == 16 && String(magic).startsWith("SQLite format 3") ->
                        BackupFormat.RAW
                    else -> BackupFormat.UNKNOWN
                }
            } ?: BackupFormat.UNKNOWN
        } catch (_: Exception) {
            BackupFormat.UNKNOWN
        }
    }

    /**
     * Writes an encrypted copy of the database to the configured location.
     *
     * Every `return false` used to be the same `false`, so a revoked SD-card
     * permission and a rejected PIN both reached the user as one generic
     * failure. Each early exit now carries the reason it took.
     */
    sealed interface ExportResult {
        data class Success(
            val fileName: String,
            val bytes: Long,
            /** Attempts made; >1 means a retry produced this file. */
            val attempts: Int = 1
        ) : ExportResult

        data class Error(
            val message: String,
            val attempts: Int = 1,
            /** Whether another attempt could plausibly have helped. */
            val transient: Boolean = false
        ) : ExportResult
    }

    fun backupDatabase(context: Context, pin: String): ExportResult {
        if (!BackupPolicy.isBackupAllowed(settings.privacyModeEnabled)) {
            return exportFailed("Backups are turned off while privacy mode is on", PIN_FORMAT)
        }
        if (!BackupCrypto.isValidPin(pin)) return exportFailed("PIN must be at least 6 digits", PIN_FORMAT)
        return writeBackup(context, PIN_FORMAT, ".enc") { snapshot, out ->
            snapshot.inputStream().use { inp -> BackupCrypto.encryptWithPin(inp, out, pin) }
        }
    }

    /**
     * The automatic backup (#17): an ordinary PIN backup, named
     * `messages_auto_<time>.enc` so rotation keeps only the newest
     * [PeriodicBackupRotation.KEEP] of them and never touches manual backups.
     */
    fun backupDatabaseAutomatic(context: Context, pin: String): ExportResult {
        if (!BackupPolicy.isBackupAllowed(settings.privacyModeEnabled)) {
            return exportFailed("Backups are turned off while privacy mode is on", PIN_FORMAT)
        }
        if (!BackupCrypto.isValidPin(pin)) return exportFailed("PIN must be at least 6 digits", PIN_FORMAT)
        val result = writeBackup(context, PIN_FORMAT, ".enc", PeriodicBackupRotation.PREFIX) { snapshot, out ->
            snapshot.inputStream().use { inp -> BackupCrypto.encryptWithPin(inp, out, pin) }
        }
        if (result is ExportResult.Success) prunePeriodicBackups(context)
        return result
    }

    /**
     * Best-effort rotation of automatic backups (newest
     * [PeriodicBackupRotation.KEEP] kept). Manual exports are the user's
     * archive and are never pruned. Failure to list the
     * destination only means the next run tries again.
     */
    private fun prunePeriodicBackups(context: Context) {
        val _ = runCatching {
            val resolver = context.contentResolver
            val custom = settings.backupTreeUri.takeIf { it.isNotEmpty() }
            if (custom != null) {
                val treeUri = android.net.Uri.parse(custom)
                val children = android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(
                    treeUri, android.provider.DocumentsContract.getTreeDocumentId(treeUri)
                )
                val byName = mutableMapOf<String, android.net.Uri>()
                resolver.query(children, arrayOf(
                    android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME
                ), null, null, null)?.use { c ->
                    while (c.moveToNext()) {
                        val docId = c.getString(0) ?: continue
                        val name = c.getString(1) ?: continue
                        byName[name] = android.provider.DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    }
                }
                PeriodicBackupRotation.filesToPrune(byName.keys).forEach { name ->
                    byName[name]?.let { val _ = runCatching { android.provider.DocumentsContract.deleteDocument(resolver, it) } }
                }
            } else {
                val byName = mutableMapOf<String, android.net.Uri>()
                resolver.query(
                    MediaStore.Files.getContentUri("external"),
                    arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME),
                    "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?",
                    arrayOf(Environment.DIRECTORY_DOCUMENTS + "/Messages%"),
                    null
                )?.use { c ->
                    while (c.moveToNext()) {
                        val id = c.getLong(0); val name = c.getString(1) ?: continue
                        byName[name] = android.content.ContentUris.withAppendedId(
                            MediaStore.Files.getContentUri("external"), id
                        )
                    }
                }
                PeriodicBackupRotation.filesToPrune(byName.keys).forEach { name ->
                    byName[name]?.let { val _ = runCatching { resolver.delete(it, null, null) } }
                }
            }
        }
    }

    /**
     * Writes a verified snapshot to the configured location, retrying the
     * destination write with backoff.
     *
     * The live database is snapshotted once and the retries re-stream that
     * stable file, so a transient failure re-reads neither the moving database
     * nor (for an encrypted export) the cipher. Only a complete, non-empty write
     * is recorded as success; a partial destination file is deleted.
     */
    private fun writeBackup(
        context: Context,
        format: String,
        extension: String,
        namePrefix: String = "messages_backup_",
        writeBody: (java.io.File, java.io.OutputStream) -> Long
    ): ExportResult {
        val dbFile = context.getDatabasePath(DB_NAME)
        if (!dbFile.exists()) return exportFailed("No message database to back up yet", format)
        val snapshot = createSnapshot(dbFile)
            ?: return exportFailed("Could not snapshot the message database", format)
        try {
            if (!isValidSqliteFile(snapshot)) {
                return exportFailed("Backup snapshot is not a valid database", format)
            }
            val name = "$namePrefix${System.currentTimeMillis()}$extension"
            val target = createBackupTarget(context, name) ?: return exportFailed(
                if (settings.backupTreeUri.isNotEmpty()) "Cannot write to the chosen backup folder"
                else "Cannot write to Documents/Messages",
                format
            )
            val outcome = TransferRetry.run {
                // Debug-only: the regression script forces the first N attempts
                // to fail so the backoff path can be observed on a device.
                if (TransferRetry.consumeInjectedFailure()) {
                    throw IOException("injected backup failure on attempt $it")
                }
                context.contentResolver.openOutputStream(target)?.use { out ->
                    writeBody(snapshot, out)
                } ?: throw IOException("cannot open the backup file for writing")
            }
            return when (outcome) {
                is TransferRetry.Result.Success -> {
                    val written = outcome.value
                    if (written <= 0L) {
                        context.contentResolver.delete(target, null, null)
                        exportFailed("Backup file was written empty", format, outcome.attempts)
                    } else {
                        recordTransfer(
                            TransferOperation.EXPORT, format, EXPORT_MODE, true,
                            "Saved $name", attempts = outcome.attempts
                        )
                        ExportResult.Success(name, written, outcome.attempts)
                    }
                }
                is TransferRetry.Result.Failure -> {
                    // A half-written file must not masquerade as a backup.
                    context.contentResolver.delete(target, null, null)
                    exportFailed(
                        outcome.error.message ?: outcome.error.javaClass.simpleName,
                        format, outcome.attempts, outcome.transient
                    )
                }
            }
        } finally {
            snapshot.delete()
        }
    }

    /**
     * A stable copy of the live database to stream from, or null if it cannot be
     * made. Folds the journal into the main file first, matching the pre-prune
     * snapshot, so the copy is one coherent database rather than a file caught
     * mid-write.
     */
    private fun createSnapshot(dbFile: File): File? {
        val dir = File(context.cacheDir, "backup-snapshots")
        return try {
            dir.mkdirs()
            // Unique per run: a manual backup can overlap the periodic worker,
            // and two runs must never delete or stream each other's snapshot.
            val target = File.createTempFile("snapshot-", ".db", dir)
            // Sweep only snapshots old enough to be a previous crash's leftovers.
            val staleBefore = System.currentTimeMillis() - SNAPSHOT_TTL_MS
            dir.listFiles()?.forEach { if (it != target && it.lastModified() < staleBefore) it.delete() }
            val _ = runCatching { db.writableDatabase.rawQuery("PRAGMA wal_checkpoint(FULL)", null).close() }
            dbFile.copyTo(target, overwrite = true)
            target
        } catch (_: Exception) {
            null
        }
    }

    /** Opens the destination document in the configured location. */
    private fun createBackupTarget(context: Context, name: String): android.net.Uri? {
        val resolver = context.contentResolver
        val custom = settings.backupTreeUri.takeIf { it.isNotEmpty() }
        // A user-chosen location must never silently fall back to internal
        // storage: fail instead, so they know the backup did not go where
        // they asked (e.g. revoked SD-card access).
        return if (custom != null) {
            val treeUri = android.net.Uri.parse(custom)
            android.provider.DocumentsContract.createDocument(
                resolver,
                android.provider.DocumentsContract.buildDocumentUriUsingTree(
                    treeUri, android.provider.DocumentsContract.getTreeDocumentId(treeUri)
                ),
                "application/octet-stream",
                name
            )
        } else {
            resolver.insert(
                MediaStore.Files.getContentUri("external"),
                ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOCUMENTS + "/Messages")
                }
            )
        }
    }

    private fun exportFailed(
        reason: String,
        format: String = PIN_FORMAT,
        attempts: Int = 1,
        transient: Boolean = false
    ): ExportResult.Error {
        recordTransfer(
            TransferOperation.EXPORT, format, EXPORT_MODE, false, reason, attempts = attempts
        )
        return ExportResult.Error(reason, attempts, transient)
    }


    sealed interface ImportResult {
        /** [merged] is the number of messages added, non-null only for a merge import. */
        data class Success(
            val merged: Int? = null,
            val attempts: Int = 1
        ) : ImportResult

        data class Error(
            val message: String,
            val attempts: Int = 1,
            /** Whether another attempt could plausibly have helped. */
            val transient: Boolean = false
        ) : ImportResult
    }

    /**
     * Why a message in an incoming backup was not written.
     *
     * The counts are the only record that a merge left rows behind. Without
     * them "merged 4,000" reads as a clean run when 600 were already there.
     */
    object Conflict {
        const val ALREADY_PRESENT = "already present"
        const val PROVIDER_ID_TAKEN = "provider id already used"
        const val PROVIDER_ID_DROPPED = "provider id from another device"
        const val CONVERSATION_MERGED = "conversation matched an existing one"
        const val CONVERSATION_UNRESOLVED = "conversation could not be matched"
        const val RECORD_UNREADABLE = "record could not be read"
    }

    /** Bumps [reason] in a running tally, so each site reports its own loss. */
    private fun MutableMap<String, Int>.count(reason: String, by: Int = 1) {
        if (by <= 0) return
        this[reason] = (this[reason] ?: 0) + by
    }

    /**
     * Writes one run to the transfer log.
     *
     * Recorded here rather than in the ViewModel so every path that reaches the
     * database is logged, including the debug probes the regression scripts
     * drive — a script asserting on a conflict count depends on the same call
     * the UI makes.
     */
    private fun recordTransfer(
        operation: TransferOperation,
        format: String,
        mode: String,
        succeeded: Boolean,
        detail: String,
        added: Int = 0,
        seen: Int = 0,
        skipped: Int = 0,
        attempts: Int = 1,
        recovered: Boolean = false,
        conflicts: Map<String, Int> = emptyMap()
    ) {
        TransferLogStore.append(
            context,
            TransferEntry(
                timestamp = System.currentTimeMillis(),
                operation = operation,
                format = format,
                mode = mode,
                succeeded = succeeded,
                detail = if (attempts > 1) "$detail (after $attempts attempts)" else detail,
                added = added,
                seen = seen,
                skipped = skipped,
                attempts = attempts,
                recovered = recovered,
                conflicts = conflicts.filterValues { it > 0 }
            )
        )
    }

    fun importDatabase(
        context: Context,
        sourceUri: android.net.Uri,
        pin: String?,
        mode: ImportMode = ImportMode.REPLACE,
        onProgress: (Int) -> Unit = {}
    ): ImportResult {
        val dbFile = context.getDatabasePath(DB_NAME)
        val backupFile = File(dbFile.parent, PRE_IMPORT_BACKUP_NAME)
        val tempFile = File(dbFile.parent, IMPORT_TEMP_NAME)
        try {
            val isPin = peekBackupFormat(context, sourceUri) == BackupFormat.PIN
            if (isPin && pin == null) {
                return ImportResult.Error("Backup is PIN-protected. Enter the PIN to import.")
            }
            // Stage the file first, and never touch the live DB until it is
            // verified. A plain SQLite backup is copied as-is: attempting to
            // decrypt it and then re-opening the source to recover was how a
            // perfectly good backup came back as "corrupted", because the second
            // read produced nothing and the check then saw an empty file.
            val format = peekBackupFormat(context, sourceUri)
            if (format == BackupFormat.PIN && pin == null) {
                return ImportResult.Error("Backup is PIN-protected. Enter the PIN to import.")
            }

            // A transient read failure is retried with backoff; a rejected PIN
            // is not, because no number of retries can change it.
            val staging = stageBackup(context, sourceUri, format, pin, tempFile)
            val staged: Boolean
            val attempts: Int
            when (staging) {
                is TransferRetry.Result.Success -> {
                    staged = staging.value
                    attempts = staging.attempts
                }
                is TransferRetry.Result.Failure -> {
                    tempFile.delete()
                    val reason = "Cannot open backup file"
                    recordTransfer(
                        TransferOperation.IMPORT, format.name, mode.name, false, reason,
                        attempts = staging.attempts
                    )
                    return ImportResult.Error(reason, staging.attempts, staging.transient)
                }
            }

            if (!staged) {
                tempFile.delete()
                val reason =
                    if (format == BackupFormat.PIN) "Wrong PIN or corrupted file"
                    else "This file is not a backup"
                recordTransfer(
                    TransferOperation.IMPORT, format.name, mode.name, false, reason,
                    attempts = attempts
                )
                return ImportResult.Error(reason, attempts)
            }
            Log.i(
                TAG_IMPORT,
                "staged ${tempFile.length()} bytes from ${sourceUri.lastPathSegment} ($format)"
            )

            // Validate the temp file is a real SQLite database
            if (!isValidSqliteFile(tempFile)) {
                Log.e(
                    TAG_IMPORT,
                    "temp file is not a SQLite database: ${tempFile.length()} bytes " +
                        "header=${runCatching {
                            RandomAccessFile(tempFile, "r").use { raf ->
                                ByteArray(16).also { raf.readFully(it) }
                            }.joinToString("") { b -> "%02x".format(b) }
                        }.getOrNull()}"
                )
                tempFile.delete()
                recordTransfer(
                    TransferOperation.IMPORT, format.name, mode.name, false,
                    "Invalid or corrupted backup file", attempts = attempts
                )
                return ImportResult.Error("Invalid or corrupted backup file", attempts)
            }

            // A backup can be older (SQLite upgrades it), the same, or newer.
            // A newer file must never be swapped in: SQLiteOpenHelper refuses to
            // open it and the live database is left unopenable. The row-wise
            // merge reads only the columns this build knows, so the messages
            // still come back; "Restore (replace all)" empties the history first.
            val backupVersion = BackupSchema.read(tempFile)
            val relation = BackupSchema.relation(backupVersion, DB_VERSION)
            Log.i(
                TAG_IMPORT,
                "backup schema v${backupVersion ?: "unknown"} app v$DB_VERSION ($relation)"
            )

            if (mode == ImportMode.MERGE || !BackupSchema.importsDirectly(relation)) {
                val clearFirst = mode == ImportMode.REPLACE
                when (val merge = TransferRetry.run {
                    mergeDatabase(tempFile, onProgress, clearFirst)
                }) {
                    is TransferRetry.Result.Failure -> {
                        tempFile.delete()
                        val reason =
                            "Merge failed: ${merge.error.message ?: merge.error.javaClass.simpleName}"
                        recordTransfer(
                            TransferOperation.IMPORT, format.name, mode.name, false, reason,
                            attempts = merge.attempts
                        )
                        return ImportResult.Error(reason, merge.attempts, merge.transient)
                    }
                    is TransferRetry.Result.Success -> {
                        val merged = merge.value
                        tempFile.delete()
                        pushLocalMessagesToProvider()
                        reMigrateParticipants()
                        notifyChanged()
                        val note = if (relation == BackupSchema.Relation.NEWER) {
                            "Restored ${merged.added} message(s) from a newer backup " +
                                "(v$backupVersion); fields this build does not know were skipped"
                        } else {
                            "Merged ${merged.added} message(s)"
                        }
                        recordTransfer(
                            TransferOperation.IMPORT, format.name, mode.name, true,
                            note, added = merged.added,
                            attempts = attempts, conflicts = merged.conflicts
                        )
                        return ImportResult.Success(merged.added, attempts)
                    }
                }
            }

            // Backup current DB in case swap fails
            onProgress(countMessages(tempFile))
            dbFile.copyTo(backupFile, overwrite = true)

            // Close the shared DB, swap files, and reopen
            db.close()
            try {
                tempFile.renameTo(dbFile)
                if (!dbFile.exists()) {
                    // Restore from backup
                    backupFile.renameTo(dbFile)
                    db = Db(context)
                    recordTransfer(
                        TransferOperation.IMPORT, format.name, mode.name, false,
                        "Failed to replace database file", attempts = attempts
                    )
                    return ImportResult.Error("Failed to replace database file", attempts)
                }
                db = Db(context)
                // The swapped file carries its own blocklist, copy patterns
                // and provider links.
                blockedCache.clear()
                storedProviderIdsLinked = false
                publishCopySettings(readCopyPatterns())
                // A restored backup should be fully visible: lift any
                // conversations that were in the trash when the backup was made,
                // and keep them out of the Archive for the same reason (#405).
                db.writableDatabase.execSQL(
                    "UPDATE conversations SET deleted_at=0,archived=0 WHERE deleted_at>0"
                )
                db.writableDatabase.execSQL("UPDATE messages SET deleted_at=0,cleanup_archived=0")
                // What was due while the backup lay around is not sent now.
                db.writableDatabase.execSQL(
                    "DELETE FROM scheduled_messages WHERE timestamp<=?", arrayOf<Any>(System.currentTimeMillis())
                )
                adoptRestoredHistory()
                // Mirror the restored history into the system SMS store.
                pushLocalMessagesToProvider()
                reMigrateParticipants()
                // Clean up
                tempFile.delete()
                backupFile.delete()
                recordTransfer(
                    TransferOperation.IMPORT, format.name, mode.name, true,
                    "Restored backup", attempts = attempts
                )
                return ImportResult.Success(null, attempts)
            } catch (e: Exception) {
                // Restore backup on failure
                if (!dbFile.exists()) backupFile.renameTo(dbFile)
                db = Db(context)
                tempFile.delete()
                val reason = "Database swap failed: ${e.message ?: e.javaClass.simpleName}"
                recordTransfer(
                    TransferOperation.IMPORT, format.name, mode.name, false, reason,
                    attempts = attempts
                )
                return ImportResult.Error(reason, attempts, TransferRetry.isTransient(e))
            }
        } catch (e: Exception) {
            tempFile.delete()
            val reason = "Import failed: ${e.message ?: e.javaClass.simpleName}"
            recordTransfer(TransferOperation.IMPORT, BackupFormat.RAW.name, mode.name, false, reason)
            return ImportResult.Error(reason, transient = TransferRetry.isTransient(e))
        }
    }

    /**
     * Reads the source into [tempFile], retrying a transient read failure.
     *
     * Returns false rather than throwing when the stream opened but the
     * container did not decode — a wrong PIN or a corrupt file — because that is
     * permanent and a retry would only re-reject it.
     */
    private fun stageBackup(
        context: Context,
        sourceUri: android.net.Uri,
        format: BackupFormat,
        pin: String?,
        tempFile: File
    ): TransferRetry.Result<Boolean> = TransferRetry.run {
        var decrypted = false
        val opened = context.contentResolver.openInputStream(sourceUri)?.use { inp ->
            FileOutputStream(tempFile).use { out ->
                when (format) {
                    BackupFormat.PIN -> decrypted = BackupCrypto.decryptWithPin(inp, out, pin!!)
                    BackupFormat.RAW -> {
                        inp.copyTo(out)
                        decrypted = true
                    }
                    // Not a backup: refused, the live database stays untouched.
                    BackupFormat.UNKNOWN -> decrypted = false
                }
            }
            true
        }
        if (opened == null) throw IOException("cannot open backup file")
        decrypted
    }

    /**
     * Repairs the database if a REPLACE import died mid-swap.
     *
     * Called once at startup before anything opens the database. The importer
     * keeps the pre-import copy and the verified temp file beside the live
     * database until the swap is complete; if the live file is gone, one of
     * those is the whole history and is promoted back. If the live file is
     * healthy, the leftovers are just scratch and are removed.
     */
    fun recoverInterruptedImport() {
        val dbFile = context.getDatabasePath(DB_NAME)
        val preImport = File(dbFile.parent, PRE_IMPORT_BACKUP_NAME)
        val temp = File(dbFile.parent, IMPORT_TEMP_NAME)
        val liveExists = dbFile.isFile && dbFile.length() > 0L
        val action = ImportRecovery.decide(
            liveDatabaseExists = liveExists,
            preImportExists = preImport.isFile,
            tempIsValid = temp.isFile && isValidSqliteFile(temp)
        )
        when (action) {
            ImportRecovery.Action.RESTORE_PRE_IMPORT -> {
                val restored = runCatching { preImport.copyTo(dbFile, overwrite = true) }.isSuccess &&
                    dbFile.isFile && dbFile.length() > 0L
                if (restored) {
                    Log.w(TAG_IMPORT, "recovered an interrupted restore from $PRE_IMPORT_BACKUP_NAME")
                    recordTransfer(
                        TransferOperation.IMPORT, BackupFormat.RAW.name, "replace", true,
                        "Recovered an interrupted restore", recovered = true
                    )
                }
            }
            ImportRecovery.Action.PROMOTE_TEMP -> {
                val promoted = runCatching { temp.copyTo(dbFile, overwrite = true) }.isSuccess &&
                    dbFile.isFile && dbFile.length() > 0L
                if (promoted) {
                    Log.w(TAG_IMPORT, "completed an interrupted restore from $IMPORT_TEMP_NAME")
                    recordTransfer(
                        TransferOperation.IMPORT, BackupFormat.RAW.name, "replace", true,
                        "Completed an interrupted restore", recovered = true
                    )
                }
            }
            ImportRecovery.Action.NONE -> Unit
        }
        // Keep the pre-import copy if the live database is still broken, so the
        // next launch can try again rather than deleting the only history.
        val healthy = dbFile.isFile && dbFile.length() > 0L
        if (healthy) {
            temp.delete()
            preImport.delete()
        } else if (temp.isFile && !isValidSqliteFile(temp)) {
            temp.delete()
        }
    }


    /** Total message rows in a decrypted backup—shown as the target count for a replace import. */
    private fun countMessages(file: File): Int = try {
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            db.rawQuery("SELECT COUNT(*) FROM messages", null).use { c ->
                if (c.moveToFirst()) c.getInt(0) else 0
            }
        }
    } catch (_: Exception) {
        0
    }

    /** Merges the backup DB's conversations and messages into the live DB, keeping
     *  existing rows and adding only backup rows not already present. Returns the
     *  number of messages written. */
    private fun mergeDatabase(
        backupFile: File,
        onProgress: (Int) -> Unit,
        clearFirst: Boolean = false
    ): MergeReport {
        val target = db.writableDatabase
        var added = 0
        val conflicts = LinkedHashMap<String, Int>()
        SQLiteDatabase.openDatabase(backupFile.path, null, SQLiteDatabase.OPEN_READONLY).use { backup ->
            val messageColumns = tableColumns(backup, "messages")
            val messageQuery = LegacyBackupSchema.messagesQuery(messageColumns)
            // Ids the backup carries mean nothing on another phone, and an
            // unreadable provider vouches for none of them.
            val provider = readProviderRows() ?: ProviderAdoption(emptyList(), emptyMap())
            val carried = backup.rawQuery(
                "$messageQuery LIMIT ${ProviderAdoption.ORIGIN_SAMPLE}", null
            ).use { m ->
                buildList {
                    while (m.moveToNext()) {
                        if (m.getString(LegacyBackupSchema.TRANSPORT_INDEX) == MmsSupport.TRANSPORT_SMS) {
                            add(ProviderAdoption.Row(
                                0L, m.getLong(8), m.getLong(2), m.getInt(3) == 1,
                                ProviderAdoption.bodyKey(m.getString(1))
                            ))
                        }
                    }
                }
            }
            val sameStore = provider.sameStore(carried)

            val convoMap = HashMap<Long, Long>()
            // Newest message per live conversation, refreshed only when merged rows are newer
            val newest = HashMap<Long, Triple<Long, String, Int>>()
            // Merging rows into a conversation already on this device must not
            // make the whole thread unread again (#604); RestoreUnread decides
            // how much of the backup's unread count is still genuinely new.
            val restoredUnread = HashMap<Long, Int>()
            val createdConversations = HashSet<Long>()
            val inboundAdded = HashMap<Long, Int>()
            // Blocked conversations restored before the blocklist table existed
            // still have to show up on the Blocklist screen.
            val restoredBlocks = ArrayList<Pair<String, Long>>()
            target.beginTransaction()
            try {
                if (clearFirst) {
                    // "Restore (replace all)" from a file this build cannot open
                    // in place. Inside the merge's own transaction: a failed
                    // import rolls back to the untouched history instead of
                    // leaving nothing behind.
                    target.execSQL("DELETE FROM messages")
                    target.execSQL("DELETE FROM conversations")
                    target.execSQL("DELETE FROM participants")
                    // Replace also owns the blocklist: the backup's rows are
                    // what the restored database should have, exactly as the
                    // file-swap path leaves them.
                    target.execSQL("DELETE FROM blocked_numbers")
                    // Their chats are gone; the backup brings its own.
                    target.execSQL("DELETE FROM scheduled_messages")
                }
                val live = liveThreads(target)
                val backupRecipients = HashMap<Long, MutableList<String>>()
                if (backupHasTable(backup, "conversation_recipients")) {
                    backup.rawQuery(
                        "SELECT conversation_id, address FROM conversation_recipients ORDER BY rowid", null
                    ).use { c ->
                        while (c.moveToNext()) {
                            backupRecipients.getOrPut(c.getLong(0)) { mutableListOf() }.add(c.getString(1))
                        }
                    }
                }
                val conversationQuery =
                    LegacyBackupSchema.conversationsQuery(tableColumns(backup, "conversations"))
                backup.rawQuery(conversationQuery, null).use { c ->
                    while (c.moveToNext()) {
                        val address = c.getString(1)
                        val members = backupRecipients[c.getLong(0)].orEmpty().ifEmpty { listOf(address) }
                        val isGroup = members.size > 1
                        // Spam marks a person; older versions hid their groups too.
                        val blocked = !isGroup && c.getInt(LegacyBackupSchema.BLOCKED_INDEX) == 1
                        val blockedAt = c.getLong(LegacyBackupSchema.BLOCKED_AT_INDEX)
                            .takeIf { it > 0 } ?: c.getLong(4)
                        var isNew = false
                        val tId: Long =
                            RestoreThreads.match(live, address, members, ::canonical, ::samePerson)
                                ?.id?.also { conflicts.count(Conflict.CONVERSATION_MERGED) }
                                ?: run {
                                    val inserted = target.insert(
                                        "conversations", null,
                                        ContentValues().apply {
                                            put("address", address)
                                            put("name", c.getString(2))
                                            put("snippet", c.getString(3))
                                            put("timestamp", c.getLong(4))
                                            put("unread_count", c.getInt(5))
                                            put("last_is_me", c.getInt(6))
                                            put("archived", c.getInt(7))
                                            put("pinned", c.getInt(8))
                                            put("draft", c.getString(9))
                                            put("draft_date", c.getLong(10))
                                            // 0: lift conversations trashed in the backup
                                            put("deleted_at", 0)
                                            // Same: a restored blocked sender belongs
                                            // under Blocked, not in the inbox.
                                            put("blocked", if (blocked) 1 else 0)
                                            put("blocked_at", if (blocked) blockedAt else 0L)
                                            put("muted_until", c.getLong(LegacyBackupSchema.MUTED_UNTIL_INDEX))
                                            put("group_title", c.getString(LegacyBackupSchema.GROUP_TITLE_INDEX))
                                            put("group_title_custom", c.getInt(LegacyBackupSchema.GROUP_TITLE_CUSTOM_INDEX))
                                            // A file of this app: only there on the same phone.
                                            put("group_avatar", c.getString(LegacyBackupSchema.GROUP_AVATAR_INDEX)
                                                .takeIf { it.isNotBlank() && File(it).isFile }.orEmpty())
                                        }
                                    )
                                    if (inserted > 0) {
                                        isNew = true
                                        for (member in members) target.execSQL(
                                            "INSERT OR IGNORE INTO conversation_recipients(conversation_id, address) VALUES(?,?)",
                                            arrayOf<Any>(inserted, member)
                                        )
                                        live += RestoreThreads.Thread(inserted, address, members)
                                    }
                                    inserted
                                }
                        if (tId == -1L) continue
                        convoMap[c.getLong(0)] = tId
                        restoredUnread[tId] = c.getInt(5)
                        if (isNew) {
                            createdConversations.add(tId)
                            if (blocked) restoredBlocks.add(address to blockedAt)
                        }
                    }
                }

                backup.rawQuery(messageQuery, null).use { m ->
                    while (m.moveToNext()) {
                        val tId = convoMap[m.getLong(0)] ?: run {
                            conflicts.count(Conflict.CONVERSATION_UNRESOLVED)
                            continue
                        }
                        val body = m.getString(1)
                        val ts = m.getLong(2)
                        val isMe = m.getInt(3)
                        val transport = m.getString(LegacyBackupSchema.TRANSPORT_INDEX)
                        // Kept only when this phone's provider has the same
                        // message; otherwise the next reconcile would delete the
                        // import as though the messages had been removed.
                        val carriedId = m.getLong(8)
                        val sysId = if (transport == MmsSupport.TRANSPORT_SMS) provider.sms(
                            ProviderAdoption.Row(0L, carriedId, ts, isMe == 1, ProviderAdoption.bodyKey(body))
                        ) else provider.mms(carriedId, ts, sameStore)
                        if (carriedId > 0 && sysId == 0L) conflicts.count(Conflict.PROVIDER_ID_DROPPED)
                        val mediaUri = ProviderAdoption.mediaUri(m.getString(6), sysId)
                        val dup = target.rawQuery(
                            """SELECT 1 FROM messages WHERE conversation_id=? AND timestamp=?
                               AND is_me=? AND body=? AND transport=? AND media_type=? AND media_uri=?
                               AND (?='sms' OR sys_id=?) LIMIT 1""",
                            arrayOf(tId.toString(), ts.toString(), isMe.toString(), body, transport,
                                m.getString(5), mediaUri, transport, sysId.toString())
                        ).use { q -> q.moveToFirst() }
                        if (dup) {
                            conflicts.count(Conflict.ALREADY_PRESENT)
                            continue
                        }
                        if (sysId > 0) {
                            val dupSys = target.rawQuery(
                                "SELECT 1 FROM messages WHERE transport=? AND sys_id=? AND media_uri=?",
                                arrayOf(transport, sysId.toString(), mediaUri)
                            ).use { q -> q.moveToFirst() }
                            if (dupSys) {
                                conflicts.count(Conflict.PROVIDER_ID_TAKEN)
                                continue
                            }
                        }
                        val insertId = target.insert(
                            "messages", null,
                            ContentValues().apply {
                                put("conversation_id", tId)
                                put("body", body)
                                put("timestamp", ts)
                                put("is_me", isMe)
                                put("status", m.getString(4))
                                put("media_type", m.getString(5))
                                put("media_uri", mediaUri)
                                put("reactions", m.getString(7))
                                put("sys_id", sysId)
                                put("transport", transport)
                                put("locked", m.getInt(LegacyBackupSchema.LOCKED_INDEX))
                                put("sub_id", m.getInt(LegacyBackupSchema.SUB_ID_INDEX))
                                put("address", m.getString(LegacyBackupSchema.SENDER_INDEX))
                                put("delivered_at", m.getLong(LegacyBackupSchema.DELIVERED_AT_INDEX))
                            }
                        )
                        // A refused insert (constraint, disk) is a lost message
                        // and used to look exactly like a successful merge.
                        if (insertId <= 0) {
                            conflicts.count(Conflict.RECORD_UNREADABLE)
                            continue
                        }
                        added++
                        onProgress(added)
                        if (isMe == 0) {
                            inboundAdded[tId] = (inboundAdded[tId] ?: 0) + 1
                        }
                        val snippet = when (m.getString(5)) {
                            "text" -> body
                            "image" -> "Photo"
                            "video" -> "Video"
                            "audio" -> "Voice message"
                            else -> "Attachment"
                        }
                        val cur = newest[tId]
                        if (cur == null || ts > cur.first) newest[tId] = Triple(ts, snippet, isMe)
                    }
                }

                for ((tId, n) in newest) {
                    target.execSQL(
                        "UPDATE conversations SET snippet=?,timestamp=?,last_is_me=? WHERE id=? AND timestamp<?",
                        arrayOf<Any?>(n.second, n.first, n.third, tId, n.first)
                    )
                }

                for ((tId, incoming) in inboundAdded) {
                    val extra = RestoreUnread.toAdd(
                        conversationCreated = tId in createdConversations,
                        backupUnread = restoredUnread[tId] ?: 0,
                        incomingAdded = incoming
                    )
                    if (extra <= 0) continue
                    target.execSQL(
                        "UPDATE conversations SET unread_count=unread_count+? WHERE id=?",
                        arrayOf<Any?>(extra, tId)
                    )
                }

                if (backupHasTable(backup, "blocked_numbers")) {
                    // A backup from before Mark as spam has no mode: those
                    // were plain blocks, which kept their messages.
                    val modeCol = if (backupHasColumn(backup, "blocked_numbers", "mode")) "mode" else "'keep'"
                    backup.rawQuery("SELECT number,timestamp,$modeCol FROM blocked_numbers", null).use { c ->
                        while (c.moveToNext()) {
                            target.execSQL(
                                "INSERT OR IGNORE INTO blocked_numbers(number,timestamp,mode) VALUES(?,?,?)",
                                arrayOf<Any>(c.getString(0), c.getLong(1), SpamMode.fromKey(c.getString(2)).key)
                            )
                        }
                    }
                }
                for ((address, at) in restoredBlocks) {
                    target.execSQL(
                        "INSERT OR IGNORE INTO blocked_numbers(number,timestamp) VALUES(?,?)",
                        arrayOf<Any>(address, at)
                    )
                }

                // Only a full restore owns the schedule. Added to a live
                // history it could send again what already went out, or what
                // another phone is still going to send.
                if (clearFirst && backupHasTable(backup, "scheduled_messages")) {
                    backup.rawQuery(
                        "SELECT address,body,timestamp,conversation_id,sub_id FROM scheduled_messages WHERE timestamp>?",
                        arrayOf(System.currentTimeMillis().toString())
                    ).use { c ->
                        while (c.moveToNext()) {
                            val tId = convoMap[c.getLong(3)] ?: continue
                            target.execSQL(
                                "INSERT INTO scheduled_messages(address,body,timestamp,conversation_id,sub_id) VALUES(?,?,?,?,?)",
                                arrayOf<Any>(c.getString(0), c.getString(1), c.getLong(2), tId, c.getInt(4))
                            )
                        }
                    }
                }

                // Cleanup rules (v36); before v38 a rule had Skip Trash
                // instead of a destination, read the way v38 converted it.
                if (backupHasTable(backup, "sender_cleanup")) {
                    val destination = if (backupHasColumn(backup, "sender_cleanup", "destination")) "destination"
                    else "CASE skip_trash WHEN 1 THEN 'delete' ELSE 'trash' END"
                    backup.rawQuery(
                        "SELECT conversation_id,mode,minutes,keep_count,$destination FROM sender_cleanup", null
                    ).use { c ->
                        while (c.moveToNext()) {
                            val tId = convoMap[c.getLong(0)] ?: continue
                            target.execSQL(
                                "INSERT OR IGNORE INTO sender_cleanup(conversation_id,mode,minutes,keep_count,destination) VALUES(?,?,?,?,?)",
                                arrayOf<Any?>(tId, c.getString(1), c.getInt(2), c.getInt(3), c.getString(4))
                            )
                        }
                    }
                    hasSenderCleanupRules = null
                }

                // Own copy patterns arrived with v40; an older backup has none.
                if (backupHasTable(backup, "copy_patterns")) {
                    val known = mutableSetOf<String>()
                    target.rawQuery("SELECT regex FROM copy_patterns", null).use { c ->
                        while (c.moveToNext()) known += c.getString(0)
                    }
                    // The link arrived with v43 (#32).
                    val linkColumn = if (backupHasColumn(backup, "copy_patterns", "link")) "link" else "NULL"
                    backup.rawQuery("SELECT name,regex,enabled,$linkColumn FROM copy_patterns ORDER BY position,id", null).use { c ->
                        while (c.moveToNext() && known.size < CopyPatterns.MAX_OWN) {
                            val regex = c.getString(1)
                            // A backup is a file anyone can hand over: check it like typed input.
                            if (CopyPatterns.problemOf(regex) != null || !known.add(regex)) continue
                            val link = OwnLinks.normalize(c.getString(3))?.takeIf { OwnLinks.problemOf(it, regex) == null }
                            target.execSQL(
                                "INSERT INTO copy_patterns(name,regex,enabled,position,link) VALUES(?,?,?,?,?)",
                                arrayOf<Any?>(c.getString(0), regex, c.getInt(2), known.size, link)
                            )
                        }
                    }
                }

                target.setTransactionSuccessful()
            } finally {
                target.endTransaction()
            }
        }
        // Blocked numbers can arrive from the backup; a cached "not blocked"
        // would let the next message from one of them through.
        blockedCache.clear()
        storedProviderIdsLinked = false
        publishCopySettings(readCopyPatterns())
        return MergeReport(added, conflicts)
    }

    private fun tableColumns(database: SQLiteDatabase, table: String): Set<String> = buildSet {
        database.rawQuery("PRAGMA table_info($table)", null).use { c ->
            while (c.moveToNext()) add(c.getString(1))
        }
    }

    /** Every chat outside Trash with its people, for matching a backup's. */
    private fun liveThreads(database: SQLiteDatabase): MutableList<RestoreThreads.Thread> {
        val members = HashMap<Long, MutableList<String>>()
        database.rawQuery("SELECT conversation_id, address FROM conversation_recipients ORDER BY rowid", null)
            .use { c -> while (c.moveToNext()) members.getOrPut(c.getLong(0)) { mutableListOf() }.add(c.getString(1)) }
        val out = mutableListOf<RestoreThreads.Thread>()
        database.rawQuery("SELECT id, address FROM conversations WHERE deleted_at=0 ORDER BY id", null).use { c ->
            while (c.moveToNext()) {
                val address = c.getString(1)
                out += RestoreThreads.Thread(c.getLong(0), address, members[c.getLong(0)] ?: listOf(address))
            }
        }
        return out
    }

    /** This phone's own SMS and MMS rows, or null when they can't be read. */
    private fun readProviderRows(): ProviderAdoption? = runCatching {
        val sms = ArrayList<ProviderAdoption.Sms>()
        context.contentResolver.query(
            android.provider.Telephony.Sms.CONTENT_URI,
            arrayOf(
                android.provider.Telephony.Sms._ID, android.provider.Telephony.Sms.DATE,
                android.provider.Telephony.Sms.TYPE, android.provider.Telephony.Sms.BODY
            ), null, null, null
        )?.use { c ->
            while (c.moveToNext()) sms += ProviderAdoption.Sms(
                c.getLong(0), c.getLong(1),
                c.getInt(2) != android.provider.Telephony.Sms.MESSAGE_TYPE_INBOX,
                ProviderAdoption.bodyKey(c.getString(3).orEmpty())
            )
        } ?: return null
        val mms = HashMap<Long, Long>()
        context.contentResolver.query(
            android.provider.Telephony.Mms.CONTENT_URI,
            arrayOf(android.provider.Telephony.Mms._ID, android.provider.Telephony.Mms.DATE), null, null, null
        )?.use { c -> while (c.moveToNext()) mms[c.getLong(0)] = c.getLong(1) * 1000 } ?: return null
        ProviderAdoption(sms, mms)
    }.getOrNull()

    /**
     * Ties a history swapped in from a backup to this phone's provider rows.
     * On another phone its ids name other messages: kept, the next sync would
     * prune the pictures and hang texts on a stranger's row.
     */
    private fun adoptRestoredHistory() {
        val provider = readProviderRows() ?: return
        val database = db.writableDatabase
        val sms = ArrayList<ProviderAdoption.Row>()
        database.rawQuery(
            "SELECT id, sys_id, timestamp, is_me, body FROM messages WHERE transport='sms'", null
        ).use { c ->
            while (c.moveToNext()) sms += ProviderAdoption.Row(
                c.getLong(0), c.getLong(1), c.getLong(2), c.getInt(3) == 1,
                ProviderAdoption.bodyKey(c.getString(4))
            )
        }
        val sameStore = provider.sameStore(sms)
        val adopted = provider.allSms(sms)
        // First every wrong id goes, then the right ones land: the ids are
        // unique, and one row's new id can be another's old one.
        val changed = HashMap<Long, Long>()
        for (row in sms) {
            val id = adopted[row.key] ?: 0L
            if (id != row.sysId) changed[row.key] = id
        }
        val orphanMms = ArrayList<Long>()
        database.rawQuery(
            "SELECT id, sys_id, timestamp FROM messages WHERE transport='mms' AND sys_id>0", null
        ).use { c ->
            while (c.moveToNext()) {
                if (provider.mms(c.getLong(1), c.getLong(2), sameStore) == 0L) orphanMms += c.getLong(0)
            }
        }
        database.beginTransaction()
        try {
            for (id in changed.keys + orphanMms) {
                database.execSQL("UPDATE messages SET sys_id=0 WHERE id=?", arrayOf<Any>(id))
                database.execSQL("DELETE FROM message_provider_ids WHERE message_id=?", arrayOf<Any>(id))
            }
            for (id in orphanMms) database.execSQL(
                "UPDATE messages SET media_uri='' WHERE id=? AND media_uri LIKE 'content://mms%'", arrayOf<Any>(id)
            )
            if (!sameStore) {
                database.execSQL("DELETE FROM message_provider_ids")
                database.execSQL("UPDATE conversations SET provider_thread_id=0")
            }
            for ((id, sysId) in changed) {
                if (sysId > 0) database.execSQL("UPDATE messages SET sys_id=? WHERE id=?", arrayOf<Any>(sysId, id))
            }
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }
        storedProviderIdsLinked = false
        linkStoredProviderIds()
        Log.i(TAG_IMPORT, "restored history: sameStore=$sameStore, ${changed.size} SMS and ${orphanMms.size} MMS ids changed")
    }

    /** What a merge wrote and what it had to leave alone. */
    data class MergeReport(val added: Int, val conflicts: Map<String, Int> = emptyMap())

    /** True when the incoming backup has the named table; older ones do not. */
    private fun backupHasTable(backup: SQLiteDatabase, name: String): Boolean =
        runCatching {
            backup.rawQuery(
                "SELECT 1 FROM sqlite_master WHERE type='table' AND name=?",
                arrayOf(name)
            ).use { it.moveToFirst() }
        }.getOrDefault(false)

    /** True when the incoming backup's table has the named column. */
    private fun backupHasColumn(backup: SQLiteDatabase, table: String, column: String): Boolean =
        runCatching {
            backup.rawQuery("PRAGMA table_info($table)", null).use { c ->
                while (c.moveToNext()) {
                    if (c.getString(1) == column) return@runCatching true
                }
                false
            }
        }.getOrDefault(false)

    private fun isValidSqliteFile(file: File): Boolean {
        return try {
            RandomAccessFile(file, "r").use { raf ->
                val header = ByteArray(16)
                raf.readFully(header)
                String(header).startsWith("SQLite format 3")
            }
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Imported MMS rows: how many there are, how many provider messages they
     * came from with two or more rows, and the largest number of rows one
     * provider message produced.
     *
     * A multi-picture MMS is one provider row and several message rows, so
     * "one picture showed" can be read straight off these three numbers (#398).
     */
    suspend fun mmsPartStats(): Triple<Int, Int, Int> = runOnIoAsync {
        val database = db.readableDatabase
        fun one(sql: String): Int = database.rawQuery(sql, null).use {
            if (it.moveToFirst()) it.getInt(0) else 0
        }
        val rows = one("SELECT COUNT(*) FROM messages WHERE transport='mms' AND deleted_at=0")
        val multi = one(
            "SELECT COUNT(*) FROM (SELECT sys_id FROM messages WHERE transport='mms'" +
                " AND deleted_at=0 GROUP BY sys_id HAVING COUNT(*)>1)"
        )
        val max = one(
            "SELECT COALESCE(MAX(c),0) FROM (SELECT COUNT(*) c FROM messages" +
                " WHERE transport='mms' AND deleted_at=0 GROUP BY sys_id)"
        )
        Triple(rows, multi, max)
    }

    suspend fun messageByIdSuspend(messageId: Long): Message? = runOnIoAsync {
        readMessages("id=?", messageId.toString()).firstOrNull()
    }

    /**
     * The rows that make up [message]'s provider MMS, in the order they were
     * stored; just [message] when it is not a stored MMS.
     *
     * A multi-picture message is several rows sharing a `sys_id`; forwarding or
     * retrying it means acting on all of them, not on whichever one was tapped
     * (#364). An SMS can carry the same `sys_id`, so the transport counts too.
     */
    suspend fun messagesOfSameMms(message: Message): List<Message> = runOnIoAsync {
        if (message.sysId <= 0 || message.transport != MmsSupport.TRANSPORT_MMS) return@runOnIoAsync listOf(message)
        readMessages("sys_id=? AND transport=?", message.sysId.toString(), message.transport)
    }

    private fun readMessages(where: String, vararg args: String): List<Message> =
        db.readableDatabase.rawQuery(
            """SELECT id,conversation_id,body,timestamp,is_me,status,media_type,media_uri,reactions,sys_id,
                      locked,sub_id,transport,delivered_at,address
               FROM messages WHERE $where ORDER BY id ASC""",
            args
        ).use { c ->
            buildList {
                while (c.moveToNext()) add(
                    Message(
                        id = c.getLong(0),
                        conversationId = c.getLong(1),
                        body = c.getString(2),
                        timestamp = c.getLong(3),
                        isMe = c.getInt(4) == 1,
                        status = c.getString(5),
                        mediaType = c.getString(6),
                        mediaUri = c.getString(7),
                        reactions = parseReactions(c.getString(8)),
                        sysId = c.getLong(9),
                        locked = c.getInt(10) == 1,
                        subId = c.getInt(11),
                        transport = c.getString(12),
                        deliveredAt = c.getLong(13),
                        address = c.getString(14).orEmpty()
                    )
                )
            }
        }

    private val contactCache = ContactNameCache()

    private val contactRefreshRunning = java.util.concurrent.atomic.AtomicBoolean(false)
    private val contactRefreshPending = java.util.concurrent.atomic.AtomicBoolean(false)

    @Volatile private var enterpriseDirectoryIds: List<Long>? = null

    fun contactNameFor(address: String): String? =
        contactCache.getOrResolve(address) { lookupContactName(it) }

    /** Drops every cached contact name, so the next read re-queries Contacts. */
    fun invalidateContactNames() {
        contactCache.invalidate()
        ContactLookup.invalidateIndex()
        ContactPhotoStore.invalidate(context)
    }

    private fun lookupContactName(address: String): String? {
        if (address.isBlank()) return null
        queryPhoneLookup(android.provider.ContactsContract.PhoneLookup.CONTENT_FILTER_URI, address, null)
            ?.let { return it }
        // Region-agnostic fallback (#444): a contact stored as "+46701234567"
        // must be found for a conversation addressed as "0701234567" even when
        // the platform's phone_lookup cannot resolve the country code.
        ContactLookup.scanNameFor(context, address)?.let { return it }
        return enterpriseDirectories().firstNotNullOfOrNull { dir ->
            queryPhoneLookup(
                android.provider.ContactsContract.PhoneLookup.ENTERPRISE_CONTENT_FILTER_URI,
                address, dir
            )
        }
    }

    /**
     * Enterprise directory ids worth asking, cached for the process: the list
     * changes only when a work profile appears, while asking per lookup put a
     * provider query on every cache miss (#640).
     */
    private fun enterpriseDirectories(): List<Long> {
        enterpriseDirectoryIds?.let { return it }
        val dirs = try {
            context.contentResolver.query(
                android.provider.ContactsContract.Directory.ENTERPRISE_CONTENT_URI,
                arrayOf(android.provider.ContactsContract.Directory._ID),
                null, null, null
            )?.use { c ->
                val ids = mutableListOf<Long>()
                while (c.moveToNext()) ids.add(c.getLong(0))
                ids
            } ?: emptyList()
        } catch (_: Exception) {
            return emptyList()
        }
        val filtered = dirs.filter { it != android.provider.ContactsContract.Directory.DEFAULT }
        enterpriseDirectoryIds = filtered
        return filtered
    }

    private fun queryPhoneLookup(base: android.net.Uri, address: String, directoryId: Long?): String? {
        return try {
            var uri = android.net.Uri.withAppendedPath(base, android.net.Uri.encode(address))
            if (directoryId != null) {
                uri = uri.buildUpon().appendQueryParameter("directory", directoryId.toString()).build()
            }
            context.contentResolver.query(
                uri,
                arrayOf(android.provider.ContactsContract.PhoneLookup.DISPLAY_NAME),
                null, null, null
            )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Fills the avatar store for [addresses] from the contact index in one pass.
     * The list screen calls this when its rows change, so no avatar in the list
     * has to run its own Contacts query while composing. It uses the same
     * resolver as an avatar composed on its own ([ContactLookup.photoFor]), so
     * the batch cannot store "no photo" for a number that resolves elsewhere.
     */
    fun refreshContactPhotos(addresses: List<String>) {
        if (addresses.isEmpty()) return
        Thread({
            val now = System.currentTimeMillis()
            val values = LinkedHashMap<String, String>()
            for (address in addresses.distinct()) {
                val photo = ContactLookup.photoFor(context, address)
                values[address] = ContactPhotoStore.encode(photo?.first, photo?.second, now)
            }
            ContactPhotoStore.putAll(context, values)
            Log.d("ContactPhotos", "batch=${values.size}")
        }, "contact-photos").start()
    }

    /** Re-resolves display names from ContactsContract for all conversations. */
    fun refreshContactNames() {
        // A photo changed while the app was closed raises no ContentObserver
        // event, so a resume re-resolves every URI. The old entries are kept
        // until the fresh batch lands: expiring them first made every avatar
        // fall back to its initial for as long as the batch took.
        if (!contactRefreshRunning.compareAndSet(false, true)) {
            // A batch is already resolving: queue one more pass so a rename
            // that landed mid-batch is not lost until the next resume.
            contactRefreshPending.set(true)
            return
        }
        Thread {
            try {
                val rows = mutableListOf<Triple<Long, String, String>>()
                db.readableDatabase.rawQuery(
                    "SELECT id,address,COALESCE(name,'') FROM conversations", null
                ).use { c ->
                    while (c.moveToNext()) rows.add(Triple(c.getLong(0), c.getString(1), c.getString(2)))
                }
                val changed = LinkedHashMap<Long, String>()
                for ((id, address, name) in rows) {
                    // A batch still querying while the app is cached is what
                    // the system kills for excessive binder traffic (#640);
                    // the next foreground resume re-runs it.
                    if (!com.redpantyhose.messages_minus.sms.ForegroundTracker.isAppInForeground) return@Thread
                    val resolved = contactNameFor(address) ?: address
                    if (resolved != name) changed[id] = resolved
                }
                if (changed.isNotEmpty()) {
                    // One CASE-based UPDATE instead of a round trip per chat.
                    val cases = changed.entries.joinToString(" ") { (id, name) ->
                        "WHEN $id THEN ${android.database.DatabaseUtils.sqlEscapeString(name)}"
                    }
                    db.writableDatabase.execSQL(
                        "UPDATE conversations SET name = CASE id $cases END WHERE id IN (${changed.keys.joinToString(",")})"
                    )
                }
                val groups = db.readableDatabase.rawQuery(
                    "SELECT conversation_id FROM conversation_recipients GROUP BY conversation_id HAVING count(*)>1", null
                ).use { c -> buildList { while (c.moveToNext()) add(c.getLong(0)) } }
                val renamed = groups.count(::ensureGroupTitle)
                if (changed.isNotEmpty() || renamed > 0) notifyChanged()
            } catch (_: Exception) {
            } finally {
                contactRefreshRunning.set(false)
                if (contactRefreshPending.compareAndSet(true, false)) refreshContactNames()
            }
        }.start()
    }

@Volatile private var syncRunning = false
    private var syncAgain = false
    private val syncLock = Any()

    /** True until a sync that actually had SMS access completes. */
    val needsInitialImport: Boolean get() = !settings.firstImportDone

    /**
     * Records that [sysId] belongs to the row just inserted, which has no
     * handle until the insert's row id is read back.
     */
    private fun linkProviderId(db: Db, sysId: Long, transport: String) {
        db.readableDatabase.rawQuery(
            "SELECT id FROM messages WHERE transport=? AND sys_id=?",
            arrayOf(transport, sysId.toString())
        ).use { c ->
            if (c.moveToFirst()) {
                db.writableDatabase.execSQL(
                    """INSERT OR IGNORE INTO message_provider_ids(message_id, transport, sys_id)
                       VALUES(?,?,?)""",
                    arrayOf(c.getLong(0).toString(), transport, sysId.toString())
                )
            }
        }
    }

    /**
     * Records every provider row this app already stores in the linkage table.
     *
     * Received SMS, sent SMS and imported MMS used to write only
     * `messages.sys_id`, leaving `message_provider_ids` empty for them. The next
     * sync then saw their provider rows as never imported, so it tried to
     * re-insert them (the unique index rejected that) and asked
     * [getOrCreateConversationBlocking] for the address -- which un-trashed a
     * conversation the user had deleted, so deletions came back on restart
     * (#449). Older databases carry the same gap, hence the backfill.
     */
    /**
     * Every write that gives a row its provider id also records it in
     * message_provider_ids ([linkProviderRow]), so the full backfill only
     * has to run once per process start and again after a restore, not on
     * every sync: it scans every message.
     */
    @Volatile
    private var storedProviderIdsLinked = false

    private fun linkStoredProviderIds() {
        if (storedProviderIdsLinked) return
        db.writableDatabase.execSQL(
            """INSERT OR IGNORE INTO message_provider_ids(message_id, transport, sys_id)
               SELECT id, transport, sys_id FROM messages WHERE sys_id>0"""
        )
        storedProviderIdsLinked = true
    }

    /** Records the provider row [sysId] of [transport] for the message that holds it. */
    private fun linkProviderRow(transport: String, sysId: Long) {
        if (sysId <= 0) return
        db.writableDatabase.execSQL(
            """INSERT OR IGNORE INTO message_provider_ids(message_id, transport, sys_id)
               SELECT id, transport, sys_id FROM messages WHERE transport=? AND sys_id=?""",
            arrayOf<Any?>(transport, sysId)
        )
    }

    /** Imports system SMS into the local DB, grouped by address, deduped by sys_id. */
    /**
     * Deletes local message rows whose provider row no longer exists.
     *
     * The local database is the app's own store, not a view of the provider, so
     * a delete performed by another app -- SMS Import / Export's "Wipe messages"
     * being the one users hit -- left every message still on screen even though
     * the phone had none of them.
     *
     * Only rows that came *from* the provider are considered: `sys_id = 0` marks
     * a row that only ever existed locally (an import, or a message this app
     * wrote while not being the default handler), and those must survive a
     * provider that has never heard of them.
     *
     * Returns true when anything was removed.
     */
    fun pruneMessagesMissingFromProvider(): Boolean {
        val resolver = context.contentResolver
        val live = HashSet<Long>()
        for ((uri, idColumn, transport) in PROVIDER_MESSAGE_SOURCES) {
            runCatching {
                resolver.query(
                    uri, arrayOf(idColumn), null, null, null
                    // No cursor means no answer, not an empty store.
                ).let { checkNotNull(it) { "provider gave no cursor" } }.use { c ->
                    val i = c.getColumnIndex(idColumn)
                    if (i >= 0) while (c.moveToNext()) live.add(
                        ProviderPresence.key(transport, c.getLong(i))
                    )
                }
            }.onFailure {
                // Without permission the provider cannot be read, so nothing can
                // be proven missing. Guessing here would delete real messages.
                Log.w("RepoSync", "provider read failed, not pruning: ${it.message}")
                return false
            }
        }

        val database = db.writableDatabase
        val doomed = ArrayList<Long>()
        database.rawQuery("SELECT id, transport, sys_id FROM messages WHERE sys_id>0", null)
            .use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    val transport = c.getString(1) ?: "sms"
                    // SMS and MMS have independent id spaces, so a row only counts
                    // as present if its own transport's id is still there.
                    if (live.contains(ProviderPresence.key(transport, c.getLong(2)))) continue
                    doomed.add(id)
                }
            }
        if (doomed.isEmpty()) return false

        // This deletes user data on the strength of the provider's state, and
        // the local copy is the only one left if the provider was emptied by
        // something else. A copy is taken first so the decision is reversible.
        backUpBeforePrune(doomed.size)

        database.beginTransaction()
        try {
            doomed.forEach { database.delete("messages", "id=?", arrayOf(it.toString())) }
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }
        removeEmptiedConversations()
        Log.i("RepoSync", "pruned ${doomed.size} message(s) deleted outside the app")
        return true
    }

    /**
     * Snapshots the database before a prune removes anything.
     *
     * The prune decides to delete on the strength of what the system provider
     * currently holds, and the local rows are frequently the only surviving copy
     * -- that is exactly the case that made this necessary. If the reconcile is
     * ever wrong, the messages have to be recoverable, so the file is copied
     * aside first and the name says how many rows it was taken for.
     */
    private fun backUpBeforePrune(doomed: Int) {
        runCatching {
            val dbFile = context.getDatabasePath(DB_NAME)
            if (!dbFile.isFile) return
            // Fold the write-ahead log in first, or the copy is missing whatever
            // has not been checkpointed yet.
            val _ = runCatching { db.writableDatabase.rawQuery("PRAGMA wal_checkpoint(FULL)", null).close() }
            val dir = File(context.filesDir, "prune-backups").apply { mkdirs() }
            val stamp = java.text.SimpleDateFormat(
                "yyyyMMdd-HHmmss", java.util.Locale.US
            ).format(java.util.Date())
            val target = File(dir, "before-prune-$stamp-$doomed.db")
            dbFile.copyTo(target, overwrite = true)
            // Keep the three most recent; each is a full copy of the history.
            dir.listFiles()
                ?.filter { it.name.startsWith("before-prune-") }
                ?.sortedByDescending { it.name }
                ?.drop(3)
                ?.forEach { val _ = runCatching { it.delete() } }
            Log.i("RepoSync", "database copied to ${target.name} before pruning $doomed row(s)")
        }.onFailure {
            // Not fatal: the prune is still correct. But say so, because this is
            // the difference between a reversible decision and an irreversible one.
            Log.w("RepoSync", "could not back up before prune: ${it.message}")
        }
    }

    private var providerObserver: android.database.ContentObserver? = null
    private var providerHandler: android.os.Handler? = null
    private val resyncRunnable = Runnable { syncFromSystem() }

    private val PROVIDER_MESSAGE_SOURCES = listOf(
        Triple(
            android.provider.Telephony.Sms.CONTENT_URI,
            android.provider.Telephony.Sms._ID,
            MmsSupport.TRANSPORT_SMS
        ),
        Triple(
            android.provider.Telephony.Mms.CONTENT_URI,
            android.provider.Telephony.Mms._ID,
            MmsSupport.TRANSPORT_MMS
        )
    )

    /**
     * Drops conversations left with no messages, so the list has no empty rows.
     *
     * A group is exempt: it is created as a new, deliberately empty thread, so
     * this running right after one is made would erase it and leave the user on
     * the details page for a chat that no longer exists. Deleting everything in
     * a group trashes it like any other conversation, which is the explicit way
     * to get rid of one.
     */
    private fun removeEmptiedConversations() {
        db.writableDatabase.execSQL(
            "DELETE FROM conversations WHERE deleted_at=0 AND id NOT IN " +
                "(SELECT DISTINCT conversation_id FROM messages) AND id NOT IN " +
                "(SELECT conversation_id FROM conversation_recipients " +
                " GROUP BY conversation_id HAVING count(*)>1) AND id NOT IN " +
                "(SELECT conversation_id FROM sender_cleanup)"
        )
    }

    /**
     * Watches the system SMS/MMS provider and re-syncs when another app changes it.
     *
     * Without this, a delete performed elsewhere -- SMS Import / Export's "Wipe
     * messages" is the one users hit -- was invisible until the app was
     * restarted, because the local database is a store of its own rather than a
     * view of the provider.
     *
     * Notifications are coalesced with a short debounce, because wiping a phone
     * produces one notification per deleted row and re-syncing on each of those
     * would be a great deal of work for the same end state.
     */
    fun observeProviderChanges() {
        if (providerObserver != null) return
        if (providerHandler == null) {
            providerHandler = android.os.Handler(android.os.Looper.getMainLooper())
        }
        val resolver = context.contentResolver
        val observer = object : android.database.ContentObserver(null) {
            override fun onChange(selfChange: Boolean) {
                scheduleProviderResync()
            }

            override fun onChange(selfChange: Boolean, uri: android.net.Uri?) {
                // A row this app just wrote (a received or sent text) needs
                // no sync: the app already holds it.
                if (ProviderSelfWrites.isOwn(uri)) return
                scheduleProviderResync()
            }
        }
        runCatching {
            for ((uri, _, _) in PROVIDER_MESSAGE_SOURCES) {
                resolver.registerContentObserver(uri, true, observer)
            }
        }.onFailure {
            Log.w("RepoSync", "could not observe provider: ${it.message}")
            return
        }
        providerObserver = observer
    }

    private fun scheduleProviderResync() {
        val handler = providerHandler ?: return
        handler.removeCallbacks(resyncRunnable)
        handler.postDelayed(resyncRunnable, PROVIDER_RESYNC_DEBOUNCE_MS)
    }

    private var contactsObserver: android.database.ContentObserver? = null
    private val contactRefreshRunnable = Runnable {
        // The stored name is only rewritten from a fresh lookup, so the cache
        // has to be dropped first or an edit within the TTL is invisible.
        invalidateContactNames()
        refreshContactNames()
        // The pictures the app published outside itself cache too, and #441 is
        // the bubble that kept the contact's previous photo.
        NotificationHelper.refreshContactAvatars(context)
    }

    /**
     * Watches Contacts so a rename, addition or deletion shows in the list right
     * away instead of waiting for a resume that clears the 5-minute refresh gate.
     *
     * Without this the app only re-resolved names on a resume more than five
     * minutes after the previous one, so a contact edited while the app was in
     * front (and the SMS provider untouched) kept its old name -- the reporter's
     * "20 minutes to 2 hours" in #317.
     */
    fun observeContactChanges() {
        if (contactsObserver != null) return
        if (providerHandler == null) {
            providerHandler = android.os.Handler(android.os.Looper.getMainLooper())
        }
        val resolver = context.contentResolver
        val observer = object : android.database.ContentObserver(null) {
            override fun onChange(selfChange: Boolean) {
                scheduleContactRefresh()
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
            Log.w("RepoSync", "could not observe contacts: ${it.message}")
            return
        }
        contactsObserver = observer
    }

    private fun scheduleContactRefresh() {
        val handler = providerHandler ?: return
        handler.removeCallbacks(contactRefreshRunnable)
        handler.postDelayed(contactRefreshRunnable, CONTACT_REFRESH_DEBOUNCE_MS)
    }

    fun syncFromSystem() {
        synchronized(syncLock) {
            // A change that lands while a sync runs may come after its read:
            // run once more when it ends instead of dropping the request.
            if (syncRunning) { syncAgain = true; return }
            syncRunning = true
        }
        syncExecutor.execute {
            try {
                val resolver = context.contentResolver
                val initial = needsInitialImport
                // Heal pre-fix alphanumeric sender rows before importing, so a
                // pending message from the same sender reuses the repaired thread
                // instead of creating a second one.
                var changed = repairAlphanumericSenders()
                changed = changed || repairFabricatedAddresses()
                android.util.Log.d("RepoSync", "Starting syncFromSystem")
                linkStoredProviderIds()
                // Count first so the read phase of the first import (which can take
                // a while on a phone with a large provider) shows a moving bar
                // instead of an apparently frozen loading screen. Later syncs show
                // no bar, so they skip the count.
                val total = if (!initial) 0 else try {
                    resolver.query(
                        android.provider.Telephony.Sms.CONTENT_URI,
                        arrayOf("COUNT(*)"), null, null, null
                    )?.use { if (it.moveToFirst()) it.getInt(0) else 0 } ?: 0
                } catch (_: Exception) { 0 }
                if (initial && total > 0) _initialSyncProgress.value = 0f

                // Read ids first and bodies only for rows not stored yet: a full
                // read of every body ran on each process start (every incoming
                // SMS, alarm and widget update), which on a large inbox is the
                // most expensive thing the app did in the background.
                val providerIds = ArrayList<Long>()
                resolver.query(
                    android.provider.Telephony.Sms.CONTENT_URI,
                    arrayOf(android.provider.Telephony.Sms._ID, android.provider.Telephony.Sms.TYPE),
                    null, null, null
                )?.use { c ->
                    while (c.moveToNext()) {
                        if (SmsSyncPlan.imports(c.getInt(1))) providerIds.add(c.getLong(0))
                    }
                } ?: run { android.util.Log.e("RepoSync", "Cursor is null — READ_SMS not granted?"); return@execute }

                // From the mapping table, not messages.sys_id: a group message
                // owns several provider rows and only one of them is recorded in
                // that column.
                val existing = HashSet<Long>()
                db.readableDatabase.rawQuery(
                    "SELECT sys_id FROM message_provider_ids WHERE transport=?",
                    arrayOf(MmsSupport.TRANSPORT_SMS)
                ).use { c -> while (c.moveToNext()) existing.add(c.getLong(0)) }

                data class SysSms(val sysId: Long, val body: String, val date: Long, val type: Int, val subId: Int)
                val rows = ArrayList<Pair<String, SysSms>>()
                val missing = SmsSyncPlan.missing(providerIds, existing)
                var read = 0
                for (chunk in missing.chunked(SmsSyncPlan.CHUNK)) {
                    resolver.query(
                        android.provider.Telephony.Sms.CONTENT_URI,
                        arrayOf(
                            android.provider.Telephony.Sms._ID,
                            android.provider.Telephony.Sms.ADDRESS,
                            android.provider.Telephony.Sms.BODY,
                            android.provider.Telephony.Sms.DATE,
                            android.provider.Telephony.Sms.TYPE,
                            android.provider.Telephony.Sms.SUBSCRIPTION_ID
                        ),
                        "${android.provider.Telephony.Sms._ID} IN (${chunk.joinToString(",") { "?" }})",
                        chunk.map { it.toString() }.toTypedArray(),
                        null
                    )?.use { c ->
                        while (c.moveToNext()) {
                            val addr = c.getString(1)?.takeIf { it.isNotBlank() } ?: continue
                            val body = c.getString(2) ?: continue
                            rows += addr to SysSms(c.getLong(0), body, c.getLong(3), c.getInt(4), c.getInt(5))
                        }
                    }
                    read += chunk.size
                    if (initial && total > 0) {
                        _initialSyncProgress.value = SyncProgress.read(read, missing.size)
                    }
                }
                // Oldest first, as the single full read used to deliver them, so
                // conversations are created in the order their messages arrived.
                rows.sortWith(compareBy({ it.second.date }, { it.second.sysId }))
                val byAddress = LinkedHashMap<String, MutableList<SysSms>>()
                for ((addr, m) in rows) byAddress.getOrPut(addr) { mutableListOf() }.add(m)

                val pending = byAddress.values.sumOf { list -> list.count { it.sysId !in existing } }
                android.util.Log.d("RepoSync", "Loaded ${byAddress.size} addresses, $pending pending messages")
                if (pending > 0) _initialSyncProgress.value = if (initial) SyncProgress.READ_END else 0f

                var done = 0
                val batchSize = 50
                val pendingMessages = mutableListOf<Triple<String, Long, SysSms>>()
                val addrsWithPending = byAddress.entries.filter { (_, msgs) ->
                    msgs.any { it.sysId !in existing }
                }
                var resolved = 0
                addrsWithPending.forEach { (addr, msgs) ->
                    val cid = getOrCreateConversationBlocking(addr)
                    msgs.filter { it.sysId !in existing }.forEach { m ->
                        pendingMessages.add(Triple(addr, cid, m))
                    }
                    resolved++
                    if (initial) {
                        _initialSyncProgress.value = SyncProgress.resolve(resolved, addrsWithPending.size)
                    }
                }
                pendingMessages.chunked(batchSize).forEach { batch ->
                    db.writableDatabase.beginTransaction()
                    try {
                        for ((_, cid, m) in batch) {
                            val isMe = m.type != android.provider.Telephony.Sms.MESSAGE_TYPE_INBOX
                            // Repaired before it is compared as well as before
                            // it is stored: a row filed from a broken body has
                            // to match the same body read again next sync.
                            val body = MessageBody.inbound(m.body)
                            var localId = -1L
                            db.readableDatabase.rawQuery(
                                """SELECT id FROM messages
                                   WHERE conversation_id=? AND transport=? AND sys_id=0 AND body=? AND is_me=?
                                     AND ABS(timestamp-?) < 86400000
                                   ORDER BY ABS(timestamp-?) LIMIT 1""",
                                arrayOf(cid.toString(), MmsSupport.TRANSPORT_SMS, body, if (isMe) "1" else "0",
                                    m.date.toString(), m.date.toString())
                            ).use { c -> if (c.moveToFirst()) localId = c.getLong(0) }

                            if (localId == -1L) {
                                    // A group send puts one provider row per
                                    // recipient on the wire, so by the time the
                                    // second is reached the first has already
                                    // claimed the only sys_id=0 row. Without this
                                    // second lookup every member beyond the first
                                    // arrived as a brand-new message, and one tap
                                    // showed N bubbles. The window is tight
                                    // because these rows are written in the same
                                    // send loop; 24h would swallow a genuine
                                    // repeat of the same text.
                                    db.readableDatabase.rawQuery(
                                        """SELECT id FROM messages
                                           WHERE conversation_id=? AND transport=? AND body=? AND is_me=?
                                             AND ABS(timestamp-?) < 120000
                                           ORDER BY ABS(timestamp-?) LIMIT 1""",
                                        arrayOf(cid.toString(), MmsSupport.TRANSPORT_SMS, body,
                                            if (isMe) "1" else "0", m.date.toString(), m.date.toString())
                                    ).use { c -> if (c.moveToFirst()) localId = c.getLong(0) }
                                }

                                try {
                                    if (localId != -1L) {
                                        db.writableDatabase.execSQL(
                                            """INSERT OR IGNORE INTO message_provider_ids(message_id, transport, sys_id)
                                               VALUES(?,?,?)""",
                                            arrayOf(localId.toString(), MmsSupport.TRANSPORT_SMS, m.sysId.toString())
                                        )
                                        // messages.sys_id keeps only the primary
                                        // row; the mapping table holds the rest.
                                        db.writableDatabase.execSQL(
                                            "UPDATE messages SET sys_id=? WHERE id=? AND sys_id=0",
                                            arrayOf(m.sysId.toString(), localId.toString())
                                        )
                                    } else {
                                        db.writableDatabase.execSQL(
                                            """INSERT INTO messages(conversation_id,body,timestamp,is_me,status,sys_id,transport,sub_id)
                                               VALUES(?,?,?,?,?,?,?,?)""",
                                            arrayOf<Any?>(cid, body, MmsSupport.milliseconds(m.date) ?: m.date * 1000, if (isMe) 1 else 0,
                                                when (m.type) {
                                                    android.provider.Telephony.Sms.MESSAGE_TYPE_INBOX -> "received"
                                                    android.provider.Telephony.Sms.MESSAGE_TYPE_FAILED -> "failed"
                                                    else -> "sent"
                                                },
                                                m.sysId, MmsSupport.TRANSPORT_SMS, m.subId)
                                        )
                                        linkProviderId(db, m.sysId, MmsSupport.TRANSPORT_SMS)
                                        // An inbound text that arrives while the
                                        // app is not running is imported here,
                                        // not through receiveMessage, so the
                                        // unarchive rule has to hold on this
                                        // path too (#468).
                                        if (m.type == android.provider.Telephony.Sms.MESSAGE_TYPE_INBOX) {
                                            unarchiveForInbound(cid)
                                        }
                                    }
                                } catch (e: android.database.sqlite.SQLiteException) {
                                    android.util.Log.e("RepoSync", "INSERT failed: ${e.message}", e)
                                }
                            existing.add(m.sysId)
                            done++
                            _initialSyncProgress.value = SyncProgress.import(done, pending)
                            changed = true
                        }
                        db.writableDatabase.setTransactionSuccessful()
                    } finally {
                        db.writableDatabase.endTransaction()
                    }
                }

                if (importProviderMms().isNotEmpty()) changed = true
                // MMS imported before #448 were filed by sender; re-file a
                // group's messages into the group once, on the first sync after
                // the upgrade.
                if (repairGroupThreadsBlocking()) changed = true
                // A body that arrived read through the wrong table (#652, #666)
                // is stored as it arrived; read those rows again once.
                if (repairInboundMojibakeBlocking()) changed = true

                val stale = db.readableDatabase.rawQuery(
                    """SELECT COUNT(*) FROM conversations
                       WHERE timestamp=0 AND id IN (SELECT DISTINCT conversation_id FROM messages)""",
                    null
                ).use { c -> c.moveToFirst() && c.getLong(0) > 0 }

                // Messages deleted in the system provider by another app -- most
                // often SMS Import / Export's "Wipe messages" -- have to come out
                // of the local database too. The sync only ever added rows, so
                // without this the app keeps showing messages that no longer
                // exist anywhere on the phone.
                if (pruneMessagesMissingFromProvider()) changed = true

                if (changed || stale) {
                    refreshConversationSnippets()
                    notifyChanged()
                }
                // Fold split threads off the sync thread: runOnIo would block the
                // single sync executor (future.get()) until the O(C²) heal finishes,
                // which on a phone with hundreds of threads delays the "Loading" UI.
                // Queued on the same executor so it stays serialized with imports.
                // Splits only come from newly filed rows (or an import, which
                // clears the flag), so the O(C²) heal skips a sync that added
                // nothing: it used to run on every process start.
                if (changed || !settings.splitMergeDone) {
                    syncExecutor.execute {
                        mergeSplitConversations()
                        settings.splitMergeDone = true
                    }
                }
                settings.firstImportDone = true
            } catch (e: SecurityException) {
                // no SMS access yet — keep firstImportDone=false so grant re-imports
                android.util.Log.e("RepoSync", "syncFromSystem skipped: ${e.message}", e)
            } catch (e: Exception) {
                android.util.Log.e("RepoSync", "syncFromSystem failed: ${e.message}", e)
                settings.firstImportDone = true
            } finally {
                _initialSyncProgress.value = null
                _initialSyncDone.value = true
                val again = synchronized(syncLock) {
                    syncRunning = false
                    syncAgain.also { syncAgain = false }
                }
                if (again) syncFromSystem()
            }
        }
    }

    /** One-shot heal for conversations whose stored address was reduced to bare
     *  digits before issue #207 ("A1 SRB" → "1"). The system provider still
     *  holds the original sender ID, so each affected conversation is
     *  re-addressed from the `sys_id`s of its messages. Idempotent; retries on
     *  the next sync when SMS access is still missing. Returns true when a row
     *  was rewritten. */
    private fun repairAlphanumericSenders(): Boolean {
        if (settings.alphanumericRepairDone) return false
        try {
            val byAddress = LinkedHashMap<String, MutableList<Long>>()
            context.contentResolver.query(
                android.provider.Telephony.Sms.CONTENT_URI,
                arrayOf(
                    android.provider.Telephony.Sms._ID,
                    android.provider.Telephony.Sms.ADDRESS
                ),
                null, null, null
            )?.use { c ->
                while (c.moveToNext()) {
                    val addr = c.getString(1)?.takeIf { it.isNotBlank() } ?: continue
                    if (addr.none { it.isLetter() }) continue
                    byAddress.getOrPut(addr) { mutableListOf() }.add(c.getLong(0))
                }
            }
            if (byAddress.isEmpty()) {
                settings.alphanumericRepairDone = true
                return false
            }
            var changed = false
            db.writableDatabase.beginTransaction()
            try {
                for ((addr, sysIds) in byAddress) {
                    val convoIds = mutableSetOf<Long>()
                    sysIds.chunked(500).forEach { chunk ->
                        val ph = chunk.joinToString(",") { "?" }
                        db.readableDatabase.rawQuery(
                            "SELECT DISTINCT conversation_id FROM messages WHERE transport=? AND sys_id IN ($ph)",
                            arrayOf(MmsSupport.TRANSPORT_SMS) + chunk.map { it.toString() }
                        ).use { q -> while (q.moveToNext()) convoIds.add(q.getLong(0)) }
                    }
                    for (cid in convoIds) {
                        val row = db.readableDatabase.rawQuery(
                            "SELECT address, name FROM conversations WHERE id=?",
                            arrayOf(cid.toString())
                        ).use { q ->
                            if (q.moveToFirst()) q.getString(0) to q.getString(1) else null
                        } ?: continue
                        val (oldAddr, _) = row
                        if (AddressIdentity.samePerson(oldAddr, addr)) continue
                        db.writableDatabase.execSQL(
                            """UPDATE conversations
                               SET address=?, name=CASE WHEN name=? THEN ? ELSE name END
                               WHERE id=?""",
                            arrayOf(addr, oldAddr, addr, cid.toString())
                        )
                        changed = true
                    }
                }
                db.writableDatabase.setTransactionSuccessful()
            } finally {
                db.writableDatabase.endTransaction()
            }
            settings.alphanumericRepairDone = true
            return changed
        } catch (e: SecurityException) {
            android.util.Log.e("RepoSync", "alphanumeric repair skipped: ${e.message}", e)
        } catch (e: Exception) {
            android.util.Log.e("RepoSync", "alphanumeric repair failed: ${e.message}", e)
        }
        return false
    }

    /** One-shot heal for conversations whose address was fabricated as "+10..."
     *  (or "+CC0...") before the trunk-zero guard in [AddressIdentity.canonical]:
     *  a national number whose trunk '0' was not consumed got a bogus country
     *  code prepended. The original national spelling is recovered by dropping
     *  that country code, and the row is re-addressed in place. */
    private fun repairFabricatedAddresses(): Boolean {
        if (settings.fabricatedAddressRepairDone) return false
        try {
            val rows = mutableListOf<Pair<Long, String>>()
            db.readableDatabase.rawQuery(
                "SELECT id, address FROM conversations", null
            ).use { c ->
                while (c.moveToNext()) rows += c.getLong(0) to c.getString(1)
            }
            var changed = false
            db.writableDatabase.beginTransaction()
            try {
                for ((id, addr) in rows) {
                    if (!addr.startsWith("+")) continue
                    val digits = addr.filter { it.isDigit() }
                    val cc = PhoneNumberUtils.countryCodePrefix(digits)
                    if (cc.isEmpty() || cc.length >= digits.length) continue
                    val rest = digits.drop(cc.length)
                    if (!rest.startsWith("0") || rest.length < 4) continue
                    val raw = rest
                    if (raw == addr) continue
                    db.writableDatabase.execSQL(
                        """UPDATE conversations
                           SET address=?, name=CASE WHEN name=? THEN ? ELSE name END
                           WHERE id=?""",
                        arrayOf(raw, addr, raw, id.toString())
                    )
                    // Drop the fabricated participant row; the raw address is not
                    // a parseable E.164 destination.
                    db.writableDatabase.execSQL(
                        "DELETE FROM participants WHERE normalized_destination=?",
                        arrayOf(addr)
                    )
                    changed = true
                }
                db.writableDatabase.setTransactionSuccessful()
            } finally {
                db.writableDatabase.endTransaction()
            }
            settings.fabricatedAddressRepairDone = true
            if (changed) {
                invalidateContactNames()
                refreshContactNames()
            }
            return changed
        } catch (e: Exception) {
            android.util.Log.e("RepoSync", "fabricated-address repair failed: ${e.message}", e)
        }
        return false
    }

    private fun importProviderMms(): List<MmsSupport.InboundMms> = importProviderMmsOnce()

    /**
     * Re-files group MMS that were imported before #448.
     *
     * Those messages sit in each sender's private chat, because the import
     * routed by sender. The provider still knows which thread they belong to, so
     * one pass over the stored MMS ids moves them into the group. It runs once
     * per install and is idempotent anyway, so an interrupted pass simply ends
     * where it stopped.
     *
     * @return true when anything actually moved, so the caller refreshes.
     */
    private fun repairGroupThreadsBlocking(): Boolean {
        if (settings.groupThreadRepairDone) return false
        val threads = runCatching {
            MmsProviderReader(context.contentResolver).threadsById()
        }.getOrNull().orEmpty()
        if (threads.isEmpty()) {
            settings.groupThreadRepairDone = true
            MmsTrace.i(TRACE, "group thread repair: no group threads in the provider")
            return false
        }
        data class Stored(val sysId: Long, val conversationId: Long, val sender: String)
        val rows = mutableListOf<Stored>()
        db.readableDatabase.rawQuery(
            """SELECT m.sys_id, m.conversation_id, m.address, c.address
               FROM messages m JOIN conversations c ON c.id=m.conversation_id
               WHERE m.transport='mms' AND m.sys_id>0""",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val sysId = c.getLong(0)
                if (sysId !in threads) continue
                val sender = c.getString(2).orEmpty().ifBlank { c.getString(3).orEmpty() }
                rows += Stored(sysId, c.getLong(1), sender)
            }
        }
        if (rows.isEmpty()) {
            settings.groupThreadRepairDone = true
            MmsTrace.i(TRACE, "group thread repair: no stored MMS in a group thread")
            return false
        }
        val touched = mutableSetOf<Long>()
        val sources = mutableSetOf<Long>()
        for (row in rows) {
            val thread = threads[row.sysId] ?: continue
            val cid = conversationForProviderThreadBlocking(
                thread.threadId, thread.participants, row.sender
            )
            if (cid == row.conversationId) continue
            db.writableDatabase.execSQL(
                "UPDATE messages SET conversation_id=? WHERE transport='mms' AND sys_id=?",
                arrayOf(cid, row.sysId)
            )
            sources += row.conversationId
            touched += row.conversationId
            touched += cid
        }
        // A chat the wrong routing created held nothing but this group's
        // messages; once they are out it is an empty row with a stranger's name
        // at the top of the list. Same rule the app already applies on leaving a
        // chat: soft-delete, so Trash can bring it back.
        sources.forEach { trashIfEmptyBlocking(it) }
        touched.forEach { refreshConversationSnippetFor(it) }
        if (touched.isNotEmpty()) notifyChanged()
        settings.groupThreadRepairDone = true
        MmsTrace.i(
            TRACE,
            "group thread repair: ${rows.size} stored row(s), ${touched.size} conversation(s) touched"
        )
        return touched.isNotEmpty()
    }

    /**
     * Reads again every stored body that arrived as UTF-8 read through
     * Latin-1 (#652).
     *
     * The rows were filed exactly as the network declared them, so a message
     * that arrived broken stays broken until it is read again. The same
     * unambiguous test that guards arrival guards the rewrite, messages are
     * streamed rather than collected, and the pass marks itself done in the
     * same write that stores the flag — a phone with nothing to repair pays one
     * scan and never another.
     *
     * @return true when a body changed, so the caller refreshes.
     */
    private fun repairInboundMojibakeBlocking(): Boolean {
        if (settings.mojibakeRepairDone && settings.eucKrRepairDone && settings.cjkRepairDone &&
            settings.cp1252RepairDone
        ) return false
        val repaired = mutableListOf<Pair<Long, String>>()
        db.readableDatabase.rawQuery(
            "SELECT id,body FROM messages WHERE body<>''", null
        ).use { c ->
            while (c.moveToNext()) {
                val body = c.getString(1).orEmpty()
                // Encoding only: a stored body must not be trimmed here, or the
                // pass would rewrite rows for a reason it does not report.
                val fixed = Mojibake.repair(body)
                if (fixed != body) repaired += c.getLong(0) to fixed
            }
        }
        if (repaired.isNotEmpty()) {
            db.writableDatabase.beginTransaction()
            try {
                for ((id, body) in repaired) {
                    db.writableDatabase.execSQL(
                        "UPDATE messages SET body=? WHERE id=?", arrayOf<Any>(body, id)
                    )
                }
                db.writableDatabase.setTransactionSuccessful()
            } finally {
                db.writableDatabase.endTransaction()
            }
        }
        settings.mojibakeRepairDone = true
        settings.eucKrRepairDone = true
        settings.cjkRepairDone = true
        settings.cp1252RepairDone = true
        MmsTrace.i(TRACE, "mojibake repair: ${repaired.size} bod(ies) read again")
        return repaired.isNotEmpty()
    }

    /**
     * Stamps the provider thread of an outbox row onto the conversation the
     * message belongs to.
     *
     * The `:mms` store creates the thread from the recipients when it writes the
     * outbox row, so this is the same thread an inbound reply will arrive on. It
     * is what makes a group send adoptable by id rather than only by member set.
     */
    fun adoptProviderThreadFromOutbox(messageId: Long, outboxRowId: Long) {
        if (messageId <= 0 || outboxRowId <= 0) return
        val threadId = runCatching {
            context.contentResolver.query(
                android.net.Uri.parse("content://mms/$outboxRowId"),
                arrayOf("thread_id"), null, null, null
            )?.use { c -> if (c.moveToFirst()) c.getLong(0) else 0L } ?: 0L
        }.getOrDefault(0L)
        if (threadId <= 0) return
        var conversationId = 0L
        db.readableDatabase.rawQuery(
            "SELECT conversation_id FROM messages WHERE id=?", arrayOf(messageId.toString())
        ).use { c -> if (c.moveToFirst()) conversationId = c.getLong(0) }
        if (conversationId <= 0) return
        runCatching {
            db.writableDatabase.execSQL(
                "UPDATE OR IGNORE conversations SET provider_thread_id=? " +
                    "WHERE id=? AND provider_thread_id=0",
                arrayOf(threadId, conversationId)
            )
        }.onFailure {
            MmsTrace.w(TRACE, "could not adopt provider thread $threadId for chat $conversationId", it)
        }
    }

    private fun importProviderMmsOnce(): List<MmsSupport.InboundMms> {
        val storedParts = mutableMapOf<Long, MutableSet<String>>()
        val noticed = mutableSetOf<Long>()
        db.readableDatabase.rawQuery(
            "SELECT sys_id, media_uri, body FROM messages WHERE transport='mms' AND sys_id>0", null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val sysId = cursor.getLong(0)
                storedParts.getOrPut(sysId) { mutableSetOf() }
                    .add(cursor.getString(1).orEmpty())
                if (MmsSupport.carriesNotice(cursor.getString(2).orEmpty())) noticed.add(sysId)
            }
        }
        val existing: Set<Long> = storedParts.keys
        val imported = mutableListOf<MmsSupport.InboundMms>()
        // Counts of what the provider offered and what was taken, because the
        // difference is the whole duplicate story: a sent picture whose outbox
        // row was never linked is imported a second time, and the only evidence
        // is that "offered" grew while "linked" did not.
        var offered = 0
        var linked = 0
        val refreshed = mutableSetOf<Long>()
        val droppedMms = mutableListOf<Long>()
        val reader = MmsProviderReader(context.contentResolver)
        // A provider MMS whose parts are all stored is skipped without reading
        // its addresses or opening a transaction. One part is enough to tell,
        // because the batch part index carries every media part id (#364).
        // A row that still carries the "not displayed" notice is never skipped:
        // the notice is a claim about the parts, so only re-reading them can say
        // whether it is still true.
        // If that index cannot be read, skip everything already linked instead
        // of re-reading the whole provider; the next sync retries the backfill.
        val skip = try {
            val mediaParts = reader.mediaPartsById()
            if (mediaParts == null) existing - noticed
            else MmsSupport.skippableMmsIds(storedParts, mediaParts, noticed)
        } catch (e: Exception) {
            MmsTrace.w(TRACE, "MMS part index unavailable; skipping linked rows only", e)
            existing - noticed
        }
        MmsTrace.i(
            TRACE,
            "MMS import: ${existing.size} provider row(s) linked, ${skip.size} complete"
        )
        try {
            reader.read(skip) { message ->
                runOnIo {
                    offered++
                    val database = db.writableDatabase
                    database.beginTransaction()
                    try {
                        // One provider MMS can carry several pictures. Each
                        // becomes a message row of its own, grouped by sys_id, so
                        // every picture is shown (#398). A row is missing when
                        // its part URI is not linked yet, which also backfills
                        // multi-picture MMS imported before this change.
                        val mediaRows: List<Pair<String, Long?>> =
                            message.content.mediaRows().ifEmpty { listOf("text" to null) }
                        fun partUri(partId: Long?): String =
                            partId?.let { "content://mms/part/$it" } ?: ""
                        val present = mutableSetOf<String>()
                        database.rawQuery(
                            "SELECT media_uri FROM messages WHERE transport='mms' AND sys_id=?",
                            arrayOf(message.id.toString())
                        ).use { cursor ->
                            while (cursor.moveToNext()) present.add(cursor.getString(0).orEmpty())
                        }
                        val missing = mediaRows.filter { partUri(it.second) !in present }
                        // A sender marked "delete on arrival" never gets a row:
                        // the provider copy is removed after this pass so the
                        // next sync does not offer it again.
                        val senderAddress = canonical(message.address).ifEmpty { message.address }
                        val drop = missing.isNotEmpty() && SpamArrival.shouldDrop(
                            message.isMe,
                            if (message.isMe) null else spamModeFor(senderAddress),
                            alreadyStored = present.isNotEmpty()
                        )
                        if (drop) {
                            droppedMms += message.id
                            countSpamArrival(senderAddress)
                            MmsTrace.i(TRACE, "dropped provider MMS row=${message.id} from a spam sender")
                        }
                        if (missing.isNotEmpty() && !drop) {
                            val address = senderAddress
                            // The provider's own thread decides where a group MMS
                            // belongs, not its sender (#448). A 1:1 keeps the
                            // existing rules, including the trash restore.
                            val cid = conversationForProviderThreadBlocking(
                                message.threadId, message.participants, address, message.subId
                            )
                            // Same routing as SMS: a kept spam MMS lands in the
                            // Blocked folder and never notifies.
                            val decision = MmsBlockRouting.decide(
                                isMe = message.isMe,
                                addressBlocked = !message.isMe && isAddressBlocked(address)
                            )
                            if (decision == MmsBlockRouting.Decision.BLOCKED_NUMBER && present.isEmpty()) {
                                countSpamArrival(address)
                            }
                            mediaRows.forEachIndexed { index, (mediaType, partId) ->
                                val uri = partUri(partId)
                                if (uri in present) return@forEachIndexed
                                database.insertOrThrow("messages", null, ContentValues().apply {
                                    put("conversation_id", cid)
                                    // The caption belongs to the message, not to
                                    // each of its pictures.
                                    put("body", if (index == 0) message.content.body else "")
                                    put("timestamp", message.timestamp)
                                    put("is_me", if (message.isMe) 1 else 0)
                                    put("status", if (message.isMe) "sent" else "received")
                                    put("sys_id", message.id)
                                    put("transport", MmsSupport.TRANSPORT_MMS)
                                    put("sub_id", message.subId)
                                    put("media_type", mediaType)
                                    put("media_uri", uri)
                                    put("address", if (message.isMe) "" else address)
                                })
                            }
                            // A backfilled picture must not resurrect an old
                            // conversation as unread: the provider's read flag
                            // never gets set by this app, so every old unread
                            // message would bump its badge again on upgrade.
                            if (MmsSupport.countsAsNewUnread(
                                    message.isMe, message.read, alreadyStored = present.isNotEmpty()
                                ) && MmsBlockRouting.shouldCountUnread(decision) && cid != viewedConversationId
                            ) database.execSQL(
                                "UPDATE conversations SET unread_count=unread_count+1 WHERE id=?", arrayOf(cid)
                            )
                            // An inbound picture is a new message too, so the
                            // conversation comes back to the inbox (#468).
                            if (!message.isMe && decision == MmsBlockRouting.Decision.DELIVER) unarchiveForInbound(cid)
                            if (decision == MmsBlockRouting.Decision.BLOCKED_NUMBER) {
                                database.execSQL(
                                    "UPDATE conversations SET unread_count=0, blocked=1, " +
                                        "blocked_at=CASE WHEN blocked_at>0 THEN blocked_at ELSE ? END WHERE id=?",
                                    arrayOf<Any?>(message.timestamp, cid)
                                )
                            }
                            // The provider row this import just consumed must be
                            // linkable, or a permanent delete cannot purge it and
                            // the thread returns on the next restart (#449). One
                            // row per part: every part shares the provider id.
                            database.execSQL(
                                """INSERT OR IGNORE INTO message_provider_ids(message_id, transport, sys_id)
                                   SELECT id, transport, sys_id FROM messages
                                   WHERE transport=? AND sys_id=?""",
                                arrayOf<Any>(MmsSupport.TRANSPORT_MMS, message.id)
                            )
                            refreshed.add(cid)
                            upsertParticipant(database, address)
                            if (!message.isMe && present.isEmpty() && MmsBlockRouting.shouldNotify(decision)) imported.add(
                                MmsSupport.InboundMms(
                                    address,
                                    message.content.body,
                                    message.timestamp,
                                    imageUri = message.content.imageId?.let { "content://mms/part/$it" },
                                    // Only a pure voice-note MMS surfaces its audio
                                    // as the notification attachment; a picture+audio
                                    // MMS shows the picture (audio is its own row).
                                    audioUri = if (message.content.mediaType == "audio")
                                        message.content.audioId?.let { "content://mms/part/$it" } else null,
                                    contactUri = message.content.contactIds.firstOrNull()
                                        ?.let { "content://mms/part/$it" },
                                    conversationId = cid,
                                    subId = message.subId
                                )
                            )
                            MmsTrace.i(
                                TRACE,
                                "imported provider MMS row=${message.id} " +
                                    "mine=${message.isMe} media=${message.content.mediaType} " +
                                    "parts=${mediaRows.size} sub=${message.subId} read=${message.read}"
                            )
                        } else if (!drop) {
                            linked++
                            MmsTrace.i(TRACE, "provider MMS row=${message.id} already present, skipped")
                        }
                        // The first row carries the message's caption and, on an
                        // import older than #398, the "N additional attachments
                        // not displayed" notice. The provider is the source of
                        // truth, so a re-scan rewrites a body that no longer
                        // matches what the app can show.
                        val firstUri = partUri(mediaRows.firstOrNull()?.second)
                        val freshBody = message.content.body
                        // A row the provider no longer describes at all keeps
                        // whatever it already says.
                        val providerEmpty = freshBody.isBlank() &&
                            message.content.mediaRows().isEmpty()
                        database.rawQuery(
                            "SELECT id,body FROM messages WHERE transport='mms' AND sys_id=?" +
                                " AND media_uri=? LIMIT 1",
                            arrayOf(message.id.toString(), firstUri)
                        ).use { cursor ->
                            if (cursor.moveToFirst()) {
                                val rowId = cursor.getLong(0)
                                val stored = cursor.getString(1).orEmpty()
                                val refreshedBody =
                                    MmsSupport.refreshedBody(stored, freshBody, providerEmpty)
                                if (refreshedBody != stored) {
                                    database.execSQL(
                                        "UPDATE messages SET body=? WHERE id=?",
                                        arrayOf<Any>(refreshedBody, rowId)
                                    )
                                    refreshed.add(
                                        database.rawQuery(
                                            "SELECT conversation_id FROM messages WHERE id=?",
                                            arrayOf(rowId.toString())
                                        ).use { c -> if (c.moveToFirst()) c.getLong(0) else 0L }
                                    )
                                    MmsTrace.i(TRACE, "refreshed provider MMS row=${message.id} body")
                                }
                            }
                        }
                        database.setTransactionSuccessful()
                    } finally {
                        database.endTransaction()
                    }
                }
            }
        } catch (e: Exception) {
            MmsTrace.w(TRACE, "MMS import stopped after $offered row(s); retry on next sync", e)
        }
        if (droppedMms.isNotEmpty()) deleteProviderRows(MmsSupport.TRANSPORT_MMS, droppedMms)
        refreshed.forEach { refreshConversationSnippetFor(it) }
        MmsTrace.i(TRACE, MmsSupport.importSummary(offered, imported.size, linked))
        return imported
    }

    /** Imports MMS that finished downloading and returns the inbound messages
     *  that were new, so the caller can notify. Not wrapped in [runOnIo]:
     *  [importProviderMms] already serializes its writes on the same executor. */
    fun importDownloadedMms(): List<MmsSupport.InboundMms> {
        val imported = importProviderMms()
        // The rows were written straight to the database, so an open chat and
        // the conversation list only learn of them when told: without this a
        // picture that arrives while its chat is on screen stays invisible until
        // something else changes.
        if (imported.isNotEmpty()) notifyChanged()
        return imported
    }

    /** Re-runs [syncFromSystem] with the loading UI active. */
    fun requeryFromSystem() {
        if (syncRunning || !needsInitialImport) return
        _initialSyncDone.value = false
        syncFromSystem()
    }

    /** Recomputes snippet/timestamp/last_is_me from each conversation's newest message. */
    private fun refreshConversationSnippets() {
        db.writableDatabase.execSQL(
            """UPDATE conversations SET
                 snippet=COALESCE((SELECT ${MessagePreview.SQL} FROM messages WHERE conversation_id=conversations.id AND deleted_at=0 ORDER BY timestamp DESC, id DESC LIMIT 1),''),
                 timestamp=COALESCE((SELECT MAX(timestamp) FROM messages WHERE conversation_id=conversations.id AND deleted_at=0),0),
                 last_is_me=COALESCE((SELECT is_me FROM messages WHERE conversation_id=conversations.id AND deleted_at=0 ORDER BY timestamp DESC LIMIT 1),0)
               WHERE id IN (SELECT DISTINCT conversation_id FROM messages WHERE deleted_at=0)"""
        )
    }

    /** Moves everything of the chat [from] into [into] and drops it. What the
     *  user set on either one stays: pin, mute, draft, cleanup rule. */
    private fun foldConversation(from: Long, into: Long) {
        val database = db.writableDatabase
        database.execSQL(
            """UPDATE conversations SET
                 draft=CASE WHEN draft='' THEN (SELECT s.draft FROM conversations s WHERE s.id=?1) ELSE draft END,
                 archived=MAX(archived,(SELECT s.archived FROM conversations s WHERE s.id=?1)),
                 pinned=MAX(pinned,(SELECT s.pinned FROM conversations s WHERE s.id=?1)),
                 muted_until=MAX(muted_until,(SELECT s.muted_until FROM conversations s WHERE s.id=?1))
               WHERE id=?2""",
            arrayOf<Any>(from, into)
        )
        database.execSQL("UPDATE messages SET conversation_id=? WHERE conversation_id=?", arrayOf<Any>(into, from))
        database.execSQL("UPDATE scheduled_messages SET conversation_id=? WHERE conversation_id=?", arrayOf<Any>(into, from))
        database.execSQL("UPDATE OR IGNORE sender_cleanup SET conversation_id=? WHERE conversation_id=?", arrayOf<Any>(into, from))
        database.execSQL("DELETE FROM conversations WHERE id=?", arrayOf<Any>(from))
    }

    /** Folds conversations that [samePerson] considers the same contact into the
     *  earliest one. Heals threads that were already split before the lookup fix
     *  (issue #183). Idempotent; ignores trashed conversations. */
    private fun mergeSplitConversations() {
        val convos = ArrayList<Triple<Long, String, Int>>()
        db.readableDatabase.rawQuery(
            "SELECT id, address, deleted_at FROM conversations ORDER BY id", null
        ).use { c -> while (c.moveToNext()) convos.add(Triple(c.getLong(0), c.getString(1), c.getInt(2))) }
        // A group is a thread in its own right, not a spelling variant of the
        // 1:1 it shares a contact with. Folding it in would delete the group and
        // hand its messages to the private chat, so groups are left alone on
        // both sides of the merge.
        val groups = HashSet<Long>()
        db.readableDatabase.rawQuery(
            "SELECT conversation_id FROM conversation_recipients GROUP BY conversation_id HAVING count(*)>1", null
        ).use { c -> while (c.moveToNext()) groups.add(c.getLong(0)) }
        val canon = convos.map { canonical(it.second) }
        val primary = HashMap<Long, Long>()
        for (i in convos.indices) {
            val a = convos[i]
            if (a.third != 0 || a.first in groups) { primary[a.first] = a.first; continue }
            var base = a.first
            for (j in 0 until i) {
                val b = convos[j]
                if (b.third != 0 || b.first in groups || primary[b.first] != b.first) continue
                val ca = canon[i]
                val same = samePerson(b.second, a.second) ||
                    (ca.isNotEmpty() && ca == canon[j])
                if (same) { base = primary.getValue(b.first); break }
            }
            primary[a.first] = base
        }
        val toMerge = primary.mapNotNull { (id, p) -> if (id == p) null else id to p }
        if (toMerge.isEmpty()) return

        db.writableDatabase.beginTransaction()
        try {
            for ((id, p) in toMerge) {
                foldConversation(id, p)
            }
            db.writableDatabase.setTransactionSuccessful()
        } finally {
            db.writableDatabase.endTransaction()
        }
        refreshConversationSnippets()
        notifyChanged()
    }

    @Volatile private var migrationStarted = false

    /** One-shot (per install) migration to canonical E.164 addresses:
     *  1. rewrites each phone-number conversation's address to its E.164 form,
     *  2. folds conversations whose spellings normalize to the same person,
     *  3. populates the participants table (display form),
     *  4. renames fallback names that still hold the old raw address.
     *  Re-runs its display pass when the device region changes (SIM/locale).
     *  Safe to call repeatedly; actual work happens once. */
    fun migrateParticipants() {
        if (migrationStarted) return
        migrationStarted = true
        runOnIo { runParticipantMigration() }
    }

    /** Imports bring in fresh (possibly raw) conversations; force a re-scan.
     *  Cheap in steady state: every address is already E.164, so the pass
     *  reduces to idempotent participant upserts. */
    fun reMigrateParticipants() {
        settings.participantsMigrated = false
        settings.splitMergeDone = false
        migrationStarted = true
        runOnIo { runParticipantMigration() }
    }

    private fun runParticipantMigration() {
        val region = PhoneNumberUtils.region()
        val firstRun = !settings.participantsMigrated
        val regionChanged = settings.phoneRegion.isNotBlank() && settings.phoneRegion != region

        if (!firstRun && !regionChanged) { settings.phoneRegion = region; return }

        if (regionChanged) {
            db.readableDatabase.rawQuery(
                "SELECT normalized_destination FROM participants", null
            ).use { c ->
                var updated = 0
                while (c.moveToNext()) {
                    val e164 = c.getString(0)
                    db.writableDatabase.execSQL(
                        "UPDATE participants SET display_destination=? WHERE normalized_destination=?",
                        arrayOf(PhoneNumberUtils.displayFor(e164, region), e164)
                    )
                    updated++
                }
            }
        }

        if (firstRun) {
            // The same person split across address spellings (issue #183,
            // generalized). Addresses that don't resolve to a number
            // (alphanumeric IDs, ambiguous locals) are left untouched;
            // samePerson still dedupes them at merge time.
            val chats = mutableListOf<ThreadMerge.Chat>()
            db.readableDatabase.rawQuery(
                "SELECT id, address, deleted_at, NOT ($PRIVATE_CHAT) FROM conversations", null
            ).use { c ->
                while (c.moveToNext()) chats += ThreadMerge.Chat(
                    c.getLong(0), c.getString(1), c.getLong(2) > 0, c.getInt(3) == 1
                )
            }
            val folds = ThreadMerge.plan(chats) { PhoneNumberUtils.toE164(it, region) }

            db.writableDatabase.beginTransaction()
            try {
                for ((e164, keep, folded) in folds) {
                    if (keep.address != e164) {
                        db.writableDatabase.execSQL(
                            """UPDATE conversations
                               SET address=?, name=CASE WHEN name=? THEN ? ELSE name END
                               WHERE id=?""",
                            arrayOf(e164, keep.address, e164, keep.id.toString())
                        )
                        db.writableDatabase.execSQL(
                            "UPDATE OR REPLACE conversation_recipients SET address=? WHERE conversation_id=? AND address=?",
                            arrayOf<Any>(e164, keep.id, keep.address)
                        )
                    }
                    for (chat in folded) foldConversation(chat.id, keep.id)
                    upsertParticipant(db.writableDatabase, e164)
                }
                // Blocked numbers keep their stored spelling; normalize + dedupe.
                db.readableDatabase.rawQuery(
                    "SELECT id, number FROM blocked_numbers", null
                ).use { c ->
                    while (c.moveToNext()) {
                        val id = c.getLong(0)
                        val num = c.getString(1)
                        val e164 = PhoneNumberUtils.toE164(num, region) ?: continue
                        if (e164 != num) {
                            val other = db.writableDatabase.rawQuery(
                                "SELECT id FROM blocked_numbers WHERE number=?", arrayOf(e164)
                            ).use { q -> if (q.moveToFirst()) q.getLong(0) else -1L }
                            if (other != -1L && other != id) {
                                db.writableDatabase.execSQL(
                                    "DELETE FROM blocked_numbers WHERE id=?", arrayOf(id.toString())
                                )
                            } else {
                                db.writableDatabase.execSQL(
                                    "UPDATE blocked_numbers SET number=? WHERE id=?",
                                    arrayOf(e164, id.toString())
                                )
                            }
                        }
                    }
                }
                db.writableDatabase.setTransactionSuccessful()
            } catch (e: Exception) {
                throw e
            } finally {
                db.writableDatabase.endTransaction()
            }
            settings.participantsMigrated = true
            refreshConversationSnippets()
            notifyChanged()
        }
        settings.phoneRegion = region
    }

    /** Writes an outgoing SMS into the system Sent box (required when default app)
     *  and links the new provider id to our local row, preventing re-import dups. */
    fun writeSentToSystem(messageId: Long, address: String, body: String, subId: Int = -1) {
        try {
            val now = System.currentTimeMillis()
            val cv = ContentValues().apply {
                put(android.provider.Telephony.Sms.ADDRESS, address)
                put(android.provider.Telephony.Sms.BODY, body)
                put(android.provider.Telephony.Sms.DATE, now)
                put(android.provider.Telephony.Sms.READ, 1)
                put(
                    android.provider.Telephony.Sms.TYPE,
                    android.provider.Telephony.Sms.MESSAGE_TYPE_SENT
                )
                if (subId > 0) put(android.provider.Telephony.Sms.SUBSCRIPTION_ID, subId)
            }
            val sysId = context.contentResolver.insert(
                android.provider.Telephony.Sms.Sent.CONTENT_URI, cv
            )?.also(ProviderSelfWrites::note)?.lastPathSegment?.toLongOrNull() ?: return
            db.writableDatabase.execSQL(
                "UPDATE messages SET sys_id=? WHERE id=? AND sys_id=0", arrayOf<Any?>(sysId, messageId)
            )
            db.writableDatabase.execSQL(
                "INSERT OR IGNORE INTO message_provider_ids(message_id, transport, sys_id) VALUES(?,?,?)",
                arrayOf<Any?>(messageId, MmsSupport.TRANSPORT_SMS, sysId)
            )
        } catch (e: Exception) {
            Log.w("Repository", "could not copy message $messageId to the Sent box", e)
        }
    }

    /** After a backup import, re-populates the system SMS provider so the rest of
     *  the phone (the phone's own messaging app, other SMS tools) mirrors the
     *  restored history. Best-effort: only possible while this app is the default
     *  handler; rows whose sys_id still exists in the provider are skipped, and
     *  freshly inserted rows get their new provider id written back locally so the
     *  next system sync does not duplicate them.
     *
     *  Only plain SMS is mirrored. Writing MMS into `content://mms` means building
     *  a multipart, uploading each part, then setting the message box, and doing
     *  that wrong leaves malformed entries in the user's system store -- so an
     *  imported MMS stays in this app only, which is deliberate rather than
     *  forgotten.
     *
     *  The existence check for already-mirrored rows is one query per row, which
     *  is a binder round trip each. For a 50k import that dominates the run, so
     *  the set of live provider ids is read once and membership tested in memory.
     */
    fun pushLocalMessagesToProvider() {
        try {
            val resolver = context.contentResolver
            val providerUri = android.provider.Telephony.Sms.CONTENT_URI

            // One read of the live ids, instead of a per-row existence query.
            val live = HashSet<Long>()
            runCatching {
                resolver.query(
                    providerUri, arrayOf(android.provider.Telephony.Sms._ID),
                    null, null, null
                )?.use { c ->
                    while (c.moveToNext()) live.add(c.getLong(0))
                }
            }.onFailure {
                // Without a readable provider nothing can be written anyway, and
                // a half-mirrored history is worse than none.
                Log.w("RepoMirror", "provider not readable, not mirroring: ${it.message}")
                return
            }

            val linked = ArrayList<Pair<Long, Long>>()
            var attempted = 0
            db.readableDatabase.rawQuery(
                "SELECT m.id, c.address, m.body, m.timestamp, m.is_me, m.status, m.sub_id, m.sys_id " +
                    "FROM messages m JOIN conversations c ON c.id = m.conversation_id " +
                    "WHERE m.deleted_at=0 AND m.transport='sms' AND m.media_type='text' AND m.media_uri=''",
                null
            ).use { c ->
                while (c.moveToNext()) {
                    val localId = c.getLong(0)
                    val existingSysId = c.getLong(7)
                    if (existingSysId > 0 && live.contains(existingSysId)) continue
                    val address = c.getString(1) ?: continue
                    val body = c.getString(2) ?: continue
                    val isMe = c.getInt(4) == 1
                    attempted++
                    val cv = ContentValues().apply {
                        put(android.provider.Telephony.Sms.ADDRESS, address)
                        put(android.provider.Telephony.Sms.BODY, body)
                        put(android.provider.Telephony.Sms.DATE, c.getLong(3))
                        put(android.provider.Telephony.Sms.READ, 1)
                        put(android.provider.Telephony.Sms.SEEN, 1)
                        put(
                            android.provider.Telephony.Sms.TYPE,
                            if (isMe) android.provider.Telephony.Sms.MESSAGE_TYPE_SENT
                            else android.provider.Telephony.Sms.MESSAGE_TYPE_INBOX
                        )
                        val pStatus = when (c.getString(5)) {
                            "failed" -> android.provider.Telephony.Sms.STATUS_FAILED
                            "sent", "delivered" -> android.provider.Telephony.Sms.STATUS_COMPLETE
                            else -> 0
                        }
                        put(android.provider.Telephony.Sms.STATUS, pStatus)
                        val subId = c.getInt(6)
                        if (subId > 0) put(android.provider.Telephony.Sms.SUBSCRIPTION_ID, subId)
                    }
                    val sysId = resolver.insert(providerUri, cv)?.lastPathSegment?.toLongOrNull() ?: -1L
                    if (sysId > 0) {
                        live.add(sysId)
                        linked.add(localId to sysId)
                    }
                    // Written back in batches: one transaction per few hundred
                    // rather than one per row, because a 50k import otherwise
                    // spends most of its time committing.
                    if (linked.size >= MIRROR_FLUSH_EVERY) {
                        writeBackSysIds(linked)
                        linked.clear()
                    }
                }
            }
            writeBackSysIds(linked)
            Log.i("RepoMirror", "mirrored $attempted message(s) into the system SMS store")
        } catch (e: Exception) {
            Log.w("RepoMirror", "mirror failed: ${e.message}")
        }
    }

    /** Writes the new provider ids back so a later sync does not re-add the rows. */
    private fun writeBackSysIds(linked: List<Pair<Long, Long>>) {
        if (linked.isEmpty()) return
        val database = db.writableDatabase
        database.beginTransaction()
        try {
            for ((localId, sysId) in linked) {
                database.execSQL(
                    "UPDATE messages SET sys_id=? WHERE id=?",
                    arrayOf(sysId.toString(), localId.toString())
                )
                database.execSQL(
                    """INSERT OR IGNORE INTO message_provider_ids(message_id, transport, sys_id)
                       SELECT id, transport, sys_id FROM messages WHERE id=? AND sys_id>0""",
                    arrayOf(localId.toString())
                )
            }
            database.setTransactionSuccessful()
        } catch (e: SecurityException) {
            // Not the default SMS handler: writing to the provider is not
            // permitted, and the local history is unaffected either way.
            Log.w("RepoMirror", "mirror skipped (not the default SMS app): ${e.message}")
        } catch (e: Exception) {
            Log.w("RepoMirror", "mirror write-back failed: ${e.message}")
        } finally {
            database.endTransaction()
        }
    }

    companion object {
        /**
         * A provider wipe emits one notification per deleted row, so the resync
         * is debounced rather than run per notification.
         */
        const val PROVIDER_RESYNC_DEBOUNCE_MS = 2_000L

        /**
         * A single contact edit writes the name row and the phone row, each with
         * its own notification, so the refresh is debounced to run once.
         */
        const val CONTACT_REFRESH_DEBOUNCE_MS = 500L

        /** Provider ids written back per transaction while mirroring a backup. */
        const val MIRROR_FLUSH_EVERY = 500

        fun serializeReactions(r: Map<String, Int>): String =
            r.entries.filter { it.value > 0 }
                .joinToString(",") { "${it.key}:${it.value}" }

        fun parseReactions(s: String): Map<String, Int> =
            if (s.isBlank()) emptyMap()
            else s.split(',').mapNotNull {
                val parts = it.split(':')
                if (parts.size == 2) parts[0] to (parts[1].toIntOrNull() ?: 0) else null
            }.filter { it.second > 0 }.toMap()
    }
}

private const val SCHEDULED_COLUMNS =
    "id,address,body,timestamp,conversation_id,sub_id," +
        "COALESCE((SELECT group_title FROM conversations c WHERE c.id=conversation_id),'')"

/** SQL for a chat with one person; a group has several recipients. */
private const val PRIVATE_CHAT =
    "(SELECT count(*) FROM conversation_recipients r WHERE r.conversation_id=conversations.id)<=1"

/**
 * The projection every channel decision reads (see
 * [Repository.conversationChannelTargetBlocking]). One definition so adding a
 * column cannot leave one caller behind.
 */
private const val CHANNEL_TARGET_SELECT =
    """SELECT c.id, c.address, c.name,
       COALESCE(p.display_destination, c.address), c.group_title,
       (SELECT count(*) FROM conversation_recipients r WHERE r.conversation_id=c.id)
       FROM conversations c
       LEFT JOIN participants p ON p.normalized_destination = c.address"""

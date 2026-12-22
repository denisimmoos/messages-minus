package com.redpantyhose.messages_minus.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

private const val PREFS_NAME = "messages_schema"
private const val PREF_HEAL_APPLIED = "heal_v1_applied"

class Db(context: Context, name: String = DB_NAME) :
    SQLiteOpenHelper(context, name, null, DB_VERSION) {

    init {
        // WAL lets Flow readers run beside the single writer instead of
        // stalling behind imports/syncs. minSdk 29, always available.
        setWriteAheadLoggingEnabled(true)
    }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        // Without this the ON DELETE CASCADE clauses in the schema are inert
        // and orphan rows depend on every manual cleanup path being complete.
        db.setForeignKeyConstraintsEnabled(true)
    }

    private val schemaPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE conversations(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                address TEXT NOT NULL,
                name TEXT NOT NULL,
                snippet TEXT NOT NULL DEFAULT '',
                timestamp INTEGER NOT NULL DEFAULT 0,
                unread_count INTEGER NOT NULL DEFAULT 0,
                last_is_me INTEGER NOT NULL DEFAULT 0,
                archived INTEGER NOT NULL DEFAULT 0,
                blocked INTEGER NOT NULL DEFAULT 0,
                blocked_at INTEGER NOT NULL DEFAULT 0,
                pinned INTEGER NOT NULL DEFAULT 0,
                draft TEXT NOT NULL DEFAULT '',
                draft_date INTEGER NOT NULL DEFAULT 0,
                deleted_at INTEGER NOT NULL DEFAULT 0,
                deleted_reason TEXT NOT NULL DEFAULT 'manual',
                category TEXT NOT NULL DEFAULT '',
                muted_until INTEGER NOT NULL DEFAULT 0)"""
        )
        db.execSQL(
            """CREATE TABLE messages(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                conversation_id INTEGER NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
                body TEXT NOT NULL,
                timestamp INTEGER NOT NULL,
                is_me INTEGER NOT NULL DEFAULT 0,
                status TEXT NOT NULL DEFAULT 'sent',
                media_type TEXT NOT NULL DEFAULT 'text',
                media_uri TEXT NOT NULL DEFAULT '',
                reactions TEXT NOT NULL DEFAULT '',
                sys_id INTEGER NOT NULL DEFAULT 0,
                transport TEXT NOT NULL DEFAULT 'sms',
                delivered_at INTEGER NOT NULL DEFAULT 0,
                locked INTEGER NOT NULL DEFAULT 0,
                sub_id INTEGER NOT NULL DEFAULT -1,
                deleted_at INTEGER NOT NULL DEFAULT 0,
                blocked_reason TEXT NOT NULL DEFAULT '',
                cleanup_archived INTEGER NOT NULL DEFAULT 0,
                starred INTEGER NOT NULL DEFAULT 0)"""
        )
        db.execSQL("CREATE INDEX idx_messages_conversation ON messages(conversation_id)")
        db.execSQL("CREATE INDEX idx_messages_conv_ts ON messages(conversation_id, timestamp)")
        // One provider MMS can carry several pictures, and each becomes a message
        // row; the part URI is what stays unique per provider row (#398).
        db.execSQL(
            "CREATE UNIQUE INDEX idx_messages_sys_id " +
                "ON messages(transport, sys_id, media_uri) WHERE sys_id>0"
        )
        db.execSQL("CREATE INDEX idx_conversations_list ON conversations(deleted_at, pinned, timestamp)")
        db.execSQL("CREATE INDEX idx_conversations_archived ON conversations(archived) WHERE deleted_at=0")
        db.execSQL(
            """CREATE TABLE blocked_numbers(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                number TEXT NOT NULL UNIQUE,
                timestamp INTEGER NOT NULL,
                mode TEXT NOT NULL DEFAULT 'keep',
                arrivals INTEGER NOT NULL DEFAULT 0)"""
        )
        db.execSQL(
            """CREATE TABLE scheduled_messages(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                address TEXT NOT NULL,
                body TEXT NOT NULL,
                timestamp INTEGER NOT NULL,
                conversation_id INTEGER NOT NULL,
                sub_id INTEGER NOT NULL DEFAULT -1)"""
        )
        db.execSQL("CREATE INDEX idx_scheduled_timestamp ON scheduled_messages(timestamp)")
        createParticipants(db, "participants")
        db.execSQL("ALTER TABLE conversations ADD COLUMN group_title TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE conversations ADD COLUMN group_title_custom INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE conversations ADD COLUMN provider_thread_id INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE conversations ADD COLUMN group_avatar TEXT NOT NULL DEFAULT ''")
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS idx_conv_provider_thread " +
                "ON conversations(provider_thread_id) WHERE provider_thread_id>0"
        )
        db.execSQL("ALTER TABLE messages ADD COLUMN address TEXT NOT NULL DEFAULT ''")
        // `starred` is already in the CREATE TABLE above; re-adding it here made
        // every fresh install crash with "duplicate column name: starred".
        createConversationRecipients(db)
        createMessageProviderIds(db)
        createSenderCleanup(db)
        createCopyPatterns(db)
    }

    /** The user's own tap-to-copy patterns (#3), in the backup with everything else. */
    private fun createCopyPatterns(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS copy_patterns(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                regex TEXT NOT NULL,
                enabled INTEGER NOT NULL DEFAULT 1,
                position INTEGER NOT NULL DEFAULT 0,
                link TEXT)"""
        )
    }

    /** One cleanup rule per conversation; no row means the rule is off. */
    private fun createSenderCleanup(db: SQLiteDatabase, name: String = "sender_cleanup") {
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS $name(
                conversation_id INTEGER PRIMARY KEY REFERENCES conversations(id) ON DELETE CASCADE,
                mode TEXT NOT NULL,
                minutes INTEGER NOT NULL,
                keep_count INTEGER NOT NULL,
                destination TEXT NOT NULL DEFAULT 'archive')"""
        )
    }

    /** How a number is shown, per E.164 number: the list's display form. */
    private fun createParticipants(db: SQLiteDatabase, name: String) {
        db.execSQL(
            """CREATE TABLE $name(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                normalized_destination TEXT NOT NULL UNIQUE,
                display_destination TEXT NOT NULL)"""
        )
    }

    /**
     * v42: drops what nothing reads any more. The per-chat notification
     * table (#339 moved that to Android's channels), the starred-message
     * index, the participant columns only ever written (send form, comparable
     * form, country, SIM) and the cleanup rules' old Skip Trash flag (v38).
     * Participant rows for numbers no chat uses go too; they are refilled on
     * the next message. Tables are rebuilt rather than altered because SQLite
     * on Android 10 and 11 cannot drop a column. `conversations.category` and
     * `messages.starred` stay, empty: other tables reference those two, so a
     * rebuild would cascade.
     */
    private fun dropUnusedSchema(db: SQLiteDatabase) {
        db.execSQL("DROP TABLE IF EXISTS conversation_notifications")
        db.execSQL("DROP INDEX IF EXISTS idx_messages_starred")
        createParticipants(db, "participants_v42")
        db.execSQL(
            """INSERT INTO participants_v42(id, normalized_destination, display_destination)
               SELECT id, normalized_destination, display_destination FROM participants
               WHERE normalized_destination IN (SELECT address FROM conversations)
                  OR normalized_destination IN (SELECT address FROM conversation_recipients)"""
        )
        db.execSQL("DROP TABLE participants")
        db.execSQL("ALTER TABLE participants_v42 RENAME TO participants")
        if (hasColumn(db, "sender_cleanup", "skip_trash")) {
            createSenderCleanup(db, "sender_cleanup_v42")
            db.execSQL(
                """INSERT INTO sender_cleanup_v42(conversation_id, mode, minutes, keep_count, destination)
                   SELECT conversation_id, mode, minutes, keep_count, destination FROM sender_cleanup"""
            )
            db.execSQL("DROP TABLE sender_cleanup")
            db.execSQL("ALTER TABLE sender_cleanup_v42 RENAME TO sender_cleanup")
        }
    }

    /**
     * Which provider rows a local message owns.
     *
     * `messages.sys_id` can only hold one, which is true for a 1:1 and false for
     * a group: sending one message to N members puts N rows in the Sent box,
     * and sync used to adopt the first onto the local row and then import the
     * rest as brand-new messages — so every group text appeared N times.
     *
     * `messages.sys_id` stays as the *primary* provider row so every existing
     * path keeps working; this table holds the full set.
     */
    private fun createMessageProviderIds(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS message_provider_ids(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                message_id INTEGER NOT NULL REFERENCES messages(id) ON DELETE CASCADE,
                transport TEXT NOT NULL,
                sys_id INTEGER NOT NULL,
                UNIQUE(transport, sys_id))"""
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_msg_provider_ids_msg ON message_provider_ids(message_id)"
        )
        db.execSQL(
            """INSERT OR IGNORE INTO message_provider_ids(message_id, transport, sys_id)
               SELECT id, transport, sys_id FROM messages WHERE sys_id>0"""
        )
    }

    /**
     * Who a conversation goes to. `conversations.address` stays as the primary
     * recipient so every existing 1:1 conversation keeps working untouched; a
     * conversation is a group once this table holds more than one row.
     */
    private fun createConversationRecipients(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS conversation_recipients(
                conversation_id INTEGER NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
                address TEXT NOT NULL,
                PRIMARY KEY(conversation_id, address))"""
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_conv_recipients_address ON conversation_recipients(address)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 4) {
            db.execSQL("ALTER TABLE conversations ADD COLUMN archived INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE messages ADD COLUMN reactions TEXT NOT NULL DEFAULT ''")
        }
        if (oldVersion < 5) {
            db.execSQL("ALTER TABLE conversations ADD COLUMN pinned INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE conversations ADD COLUMN draft TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE conversations ADD COLUMN draft_date INTEGER NOT NULL DEFAULT 0")
            db.execSQL(
                """CREATE TABLE blocked_numbers(
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    number TEXT NOT NULL UNIQUE,
                    timestamp INTEGER NOT NULL)"""
            )
            db.execSQL(
                """CREATE TABLE scheduled_messages(
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    address TEXT NOT NULL,
                    body TEXT NOT NULL,
                    timestamp INTEGER NOT NULL,
                    conversation_id INTEGER NOT NULL,
                    sub_id INTEGER NOT NULL DEFAULT -1)"""
            )
        }
        if (oldVersion < 6) {
            db.execSQL("ALTER TABLE messages ADD COLUMN sys_id INTEGER NOT NULL DEFAULT 0")
        }
        if (oldVersion < 7) {
            db.execSQL(
                "DELETE FROM messages WHERE conversation_id IN (SELECT id FROM conversations WHERE address LIKE '+1555123000_')"
            )
            db.execSQL("DELETE FROM conversations WHERE address LIKE '+1555123000_'")
        }
        if (oldVersion < 8) {
            db.execSQL("ALTER TABLE conversations ADD COLUMN deleted_at INTEGER NOT NULL DEFAULT 0")
        }
        if (oldVersion < 9) {
            db.execSQL(
                """CREATE TABLE conversation_notifications(
                    conversation_id INTEGER PRIMARY KEY REFERENCES conversations(id) ON DELETE CASCADE,
                    notifications_enabled INTEGER NOT NULL DEFAULT 1)"""
            )
        }
        if (oldVersion < 10) {
            db.execSQL("ALTER TABLE messages ADD COLUMN locked INTEGER NOT NULL DEFAULT 0")
        }
        if (oldVersion < 11) {
            dedupeSysIds(db)
        }
        if (oldVersion < 12) {
            db.execSQL("ALTER TABLE messages ADD COLUMN sub_id INTEGER NOT NULL DEFAULT -1")
        }
        if (oldVersion < 13) {
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_messages_conv_ts ON messages(conversation_id, timestamp)")
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_conversations_list ON conversations(deleted_at, pinned, timestamp)")
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_conversations_archived ON conversations(archived) WHERE deleted_at=0")
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_scheduled_timestamp ON scheduled_messages(timestamp)")
        }
        if (oldVersion < 14) {
            db.execSQL("ALTER TABLE messages ADD COLUMN deleted_at INTEGER NOT NULL DEFAULT 0")
        }
        if (oldVersion < 15) {
            db.execSQL(
                """CREATE TABLE IF NOT EXISTS participants(
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    normalized_destination TEXT NOT NULL UNIQUE,
                    send_destination TEXT NOT NULL,
                    display_destination TEXT NOT NULL,
                    comparable_destination TEXT NOT NULL,
                    country_code TEXT NOT NULL DEFAULT '',
                    sub_id INTEGER NOT NULL DEFAULT -1)"""
            )
        }
        if (oldVersion < 16) {
            db.execSQL("ALTER TABLE messages ADD COLUMN transport TEXT NOT NULL DEFAULT 'sms'")
            db.execSQL("DROP INDEX IF EXISTS idx_messages_sys_id")
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS idx_messages_sys_id " +
                    "ON messages(transport, sys_id, media_uri) WHERE sys_id>0"
            )
        }
        if (oldVersion < 17) {
            db.execSQL("ALTER TABLE messages ADD COLUMN delivered_at INTEGER NOT NULL DEFAULT 0")
        }
        if (oldVersion < 18) {
            db.execSQL("ALTER TABLE conversations ADD COLUMN deleted_reason TEXT NOT NULL DEFAULT 'manual'")
        }
        if (oldVersion < 19) {
            db.execSQL("ALTER TABLE conversations ADD COLUMN blocked INTEGER NOT NULL DEFAULT 0")
        }
        if (oldVersion < 20) {
            db.execSQL("ALTER TABLE messages ADD COLUMN blocked_reason TEXT NOT NULL DEFAULT ''")
        }
        if (oldVersion < 21) {
            db.execSQL("ALTER TABLE conversations ADD COLUMN blocked_at INTEGER NOT NULL DEFAULT 0")
            // Seed from the conversation's own activity so an already-blocked
            // sender gets a full window from the upgrade rather than being
            // purged the moment it is first seen.
            db.execSQL("UPDATE conversations SET blocked_at=timestamp WHERE blocked=1 AND blocked_at=0")
        }
        if (oldVersion < 22) {
            createConversationRecipients(db)
            // Every existing conversation starts as its own single recipient, so
            // 1:1 chats keep sending exactly where they did before.
            db.execSQL(
                """INSERT OR IGNORE INTO conversation_recipients(conversation_id, address)
                   SELECT id, address FROM conversations WHERE deleted_at=0"""
            )
        }
        if (oldVersion < 23) {
            // Every existing conversation is 1:1, so no group titles yet; they
            // are filled in the moment a second person is added.
            db.execSQL("ALTER TABLE conversations ADD COLUMN group_title TEXT NOT NULL DEFAULT ''")
        }
        if (oldVersion < 24) {
            // Who sent each message. Blank means the conversation's own address
            // (1:1 chats, and everything sent by the user).
            db.execSQL("ALTER TABLE messages ADD COLUMN address TEXT NOT NULL DEFAULT ''")
        }
        if (oldVersion < 25) {
            // A group message owns one provider row per recipient; messages.
            // sys_id can only record one of them. Creating the table also
            // backfills every id already linked.
            createMessageProviderIds(db)
        }
        if (oldVersion < 26) {
            dropConversationAddressUnique(db)
        }
        if (oldVersion < 27) {
            healInflatedTimestamps(db)
        }
        if (oldVersion < 28) {
            // A group name the user typed must survive, while the default name
            // should grow when a member is added. Track which is which; existing
            // groups default to "auto" (0).
            db.execSQL("ALTER TABLE conversations ADD COLUMN group_title_custom INTEGER NOT NULL DEFAULT 0")
        }
        if (oldVersion < 29) {
            // Per-conversation notification sound; empty means inherit the
            // category/global sound, which is what every existing row wants.
            db.execSQL("ALTER TABLE conversation_notifications ADD COLUMN sound TEXT NOT NULL DEFAULT ''")
        }
        if (oldVersion < 30) {
            // Bookmarked messages (#394). Local-only: the provider has no such
            // column, so the flag lives here and survives a re-import because
            // sync inserts rows it does not already own.
            db.execSQL("ALTER TABLE messages ADD COLUMN starred INTEGER NOT NULL DEFAULT 0")
            db.execSQL("CREATE INDEX idx_messages_starred ON messages(starred, timestamp) WHERE starred=1")
        }
        if (oldVersion < 31) {
            // A multi-picture MMS is imported as one message row per picture
            // (#398), so a provider row is no longer unique on its own: the
            // attachment is what makes a row distinct.
            db.execSQL("DROP INDEX IF EXISTS idx_messages_sys_id")
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS idx_messages_sys_id " +
                    "ON messages(transport, sys_id, media_uri) WHERE sys_id>0"
            )
        }
        if (oldVersion < 32) {
            // The provider's own grouping for a group MMS (#448). The thread is
            // what tells two groups that share a sender apart, and it is the
            // only identity both directions agree on: the `:mms` store writes it
            // from the same participant set for a send and a receive.
            db.execSQL("ALTER TABLE conversations ADD COLUMN provider_thread_id INTEGER NOT NULL DEFAULT 0")
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS idx_conv_provider_thread " +
                    "ON conversations(provider_thread_id) WHERE provider_thread_id>0"
            )
        }
        if (oldVersion < 33) {
            // A picture the user picked for a group (#448 follow-up). The path
            // points inside this app's files directory; blank means the
            // generated avatar.
            db.execSQL("ALTER TABLE conversations ADD COLUMN group_avatar TEXT NOT NULL DEFAULT ''")
        }
        if (oldVersion < 35) {
            // The user's own filing rules: a word, or a sender, routed to a tab.
            db.execSQL(
                """CREATE TABLE IF NOT EXISTS category_rules(
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    kind TEXT NOT NULL,
                    pattern TEXT NOT NULL,
                    category TEXT NOT NULL)"""
            )
        }
        if (oldVersion < 34 && !hasColumn(db, "conversations", "category")) {
            // Which tab of the inbox this thread belongs to. Blank means "not
            // classified yet": the inbox classifies it on the next read and
            // writes the result, so every thread that predates this column
            // lands in a tab instead of falling out of all of them.
            db.execSQL("ALTER TABLE conversations ADD COLUMN category TEXT NOT NULL DEFAULT ''")
        }
        if (oldVersion < 36) createSenderCleanup(db)
        if (oldVersion < 37) migrateToMarkAsSpam(db)
        if (oldVersion < 38) migrateToCleanupDestination(db)
        if (oldVersion < 39) dropInboxCategories(db)
        if (oldVersion < 40) createCopyPatterns(db)
        if (oldVersion < 41 && !hasColumn(db, "conversations", "muted_until")) {
            // A chat's own mute (#5): 0 = not muted, Long.MAX_VALUE = always.
            db.execSQL("ALTER TABLE conversations ADD COLUMN muted_until INTEGER NOT NULL DEFAULT 0")
        }
        if (oldVersion < 42) dropUnusedSchema(db)
        // "Open as link" for own patterns (#32).
        if (oldVersion < 43 && !hasColumn(db, "copy_patterns", "link")) {
            db.execSQL("ALTER TABLE copy_patterns ADD COLUMN link TEXT")
        }
    }

    /**
     * v39: the inbox tabs (Personal, Transactions, OTP) and their filing rules
     * were removed. The rules go; the conversations.category column stays,
     * blank, because SQLite on Android 10 and 11 cannot drop a column.
     */
    private fun dropInboxCategories(db: SQLiteDatabase) {
        db.execSQL("DROP TABLE IF EXISTS category_rules")
        db.execSQL("UPDATE conversations SET category='' WHERE category!=''")
    }

    /**
     * v38: a cleanup rule picks Archive, Trash or Delete instead of the Skip
     * Trash switch. Rules saved before keep doing what they did (skip_trash 1 →
     * delete, else trash); new rules default to Archive. Messages a rule
     * archives are trashed rows marked cleanup_archived, so every query that
     * hides trashed messages hides them too.
     */
    private fun migrateToCleanupDestination(db: SQLiteDatabase) {
        if (!hasColumn(db, "sender_cleanup", "destination")) {
            db.execSQL("ALTER TABLE sender_cleanup ADD COLUMN destination TEXT NOT NULL DEFAULT 'archive'")
            db.execSQL("UPDATE sender_cleanup SET destination=CASE skip_trash WHEN 1 THEN 'delete' ELSE 'trash' END")
        }
        if (!hasColumn(db, "messages", "cleanup_archived")) {
            db.execSQL("ALTER TABLE messages ADD COLUMN cleanup_archived INTEGER NOT NULL DEFAULT 0")
        }
    }

    /**
     * v37: the automatic Spam tab and keyword blocking are gone, replaced by
     * Mark as spam. Numbers blocked before keep their messages ("keep"), the
     * Spam tab's filing is cleared so those threads are classified again, and
     * messages a keyword caught are deleted along with the feature.
     */
    private fun migrateToMarkAsSpam(db: SQLiteDatabase) {
        if (!hasColumn(db, "blocked_numbers", "mode")) {
            db.execSQL("ALTER TABLE blocked_numbers ADD COLUMN mode TEXT NOT NULL DEFAULT 'keep'")
        }
        if (!hasColumn(db, "blocked_numbers", "arrivals")) {
            db.execSQL("ALTER TABLE blocked_numbers ADD COLUMN arrivals INTEGER NOT NULL DEFAULT 0")
        }
        db.execSQL("UPDATE conversations SET category='' WHERE category='spam'")
        db.execSQL("DELETE FROM category_rules WHERE category='spam'")
        db.execSQL("DELETE FROM messages WHERE blocked_reason!=''")
        db.execSQL("UPDATE conversations SET deleted_reason='manual' WHERE deleted_reason='blocked_keyword'")
    }

    /**
     * Repairs timestamps that were written in the wrong unit.
     *
     * Two directions, both from the provider being read without normalising:
     * an MMS whose `date` was already milliseconds got scaled twice and landed
     * in the year 58000, sorting above every real message forever (#317); and
     * an SMS `date` in seconds was stored unscaled, so it read as 1970. The
     * list orders by timestamp, so either one hides other conversations.
     *
     * Both tables are fixed in place rather than deriving the conversation value
     * from its messages: a conversation with nothing left would yield NULL, and
     * `timestamp` is NOT NULL -- that crash was caught on device, not guessed.
     */
    private fun healInflatedTimestamps(db: SQLiteDatabase) {
        val floor = MmsSupport.timestampMillisecondsFloor()
        // Order matters. Seconds are scaled up first, which would otherwise put
        // them above the floor and have the very next statement divide them
        // straight back -- leaving the table exactly as it was.
        db.execSQL("UPDATE messages SET timestamp=timestamp*1000 WHERE timestamp<$floor")
        db.execSQL("UPDATE conversations SET timestamp=timestamp*1000 WHERE timestamp<$floor")
        // Milliseconds multiplied a second time, landing in the year 58000.
        db.execSQL(
            "UPDATE messages SET timestamp=timestamp/1000 WHERE timestamp>${floor * 1000}"
        )
        db.execSQL(
            "UPDATE conversations SET timestamp=timestamp/1000 WHERE timestamp>${floor * 1000}"
        )
    }

    /**
     * Rebuilds `conversations` without UNIQUE on `address`.
     *
     * That constraint was standing in for "a conversation is its own lookup
     * key", which is true of a 1:1 but not of a group: starting a group from a
     * chat gives the new thread the same primary contact, and uniqueness made
     * that impossible. Two rows may now share an address, and the inbound
     * lookup ([conversationIdForAddressBlocking]) resolves the tie by
     * preferring the 1:1, which is the thread a bare SMS from that person
     * almost certainly means.
     *
     * SQLite cannot drop a column constraint in place, hence the rebuild.
     */
    private fun dropConversationAddressUnique(db: SQLiteDatabase) {
        db.execSQL("DROP INDEX IF EXISTS idx_conversations_list")
        db.execSQL("DROP INDEX IF EXISTS idx_conversations_archived")
        db.execSQL("ALTER TABLE conversations RENAME TO conversations_preunique")
        db.execSQL(
            """CREATE TABLE conversations(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                address TEXT NOT NULL,
                name TEXT NOT NULL,
                snippet TEXT NOT NULL DEFAULT '',
                timestamp INTEGER NOT NULL DEFAULT 0,
                unread_count INTEGER NOT NULL DEFAULT 0,
                last_is_me INTEGER NOT NULL DEFAULT 0,
                archived INTEGER NOT NULL DEFAULT 0,
                blocked INTEGER NOT NULL DEFAULT 0,
                blocked_at INTEGER NOT NULL DEFAULT 0,
                pinned INTEGER NOT NULL DEFAULT 0,
                draft TEXT NOT NULL DEFAULT '',
                draft_date INTEGER NOT NULL DEFAULT 0,
                deleted_at INTEGER NOT NULL DEFAULT 0,
                deleted_reason TEXT NOT NULL DEFAULT 'manual',
                group_title TEXT NOT NULL DEFAULT '')"""
        )
        db.execSQL(
            """INSERT INTO conversations(
                   id, address, name, snippet, timestamp, unread_count, last_is_me,
                   archived, blocked, blocked_at, pinned, draft, draft_date,
                   deleted_at, deleted_reason, group_title)
               SELECT id, address, name, snippet, timestamp, unread_count, last_is_me,
                   archived, blocked, blocked_at, pinned, draft, draft_date,
                   deleted_at, deleted_reason, group_title
               FROM conversations_preunique"""
        )
        db.execSQL("DROP TABLE conversations_preunique")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_conversations_list ON conversations(deleted_at, pinned, timestamp)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_conversations_archived ON conversations(archived) WHERE deleted_at=0")
    }

    /** Collapses rows that share a system-provider id *and* attachment (legacy
     *  double-imports, e.g. duplicated OTP texts), drops the unlinked local twin
     *  of any already linked message, then enforces uniqueness going forward.
     *
     * The part URI is part of the key: a multi-picture MMS is one provider row
     * with one message row per picture, and grouping by sys_id alone would
     * delete every picture but the first (#398). */
    private fun dedupeSysIds(db: SQLiteDatabase) {
        db.execSQL(
            """DELETE FROM messages WHERE sys_id>0 AND id NOT IN
               (SELECT MIN(id) FROM messages WHERE sys_id>0 GROUP BY sys_id, media_uri)"""
        )
        db.execSQL(
            """DELETE FROM messages WHERE sys_id=0 AND EXISTS(
               SELECT 1 FROM messages m WHERE m.sys_id>0
                 AND m.conversation_id=messages.conversation_id
                 AND m.body=messages.body AND m.is_me=messages.is_me
                 AND ABS(m.timestamp-messages.timestamp)<86400000)"""
        )
    }

    private fun hasColumn(db: SQLiteDatabase, table: String, column: String): Boolean {
        var exists = false
        db.rawQuery("PRAGMA table_info($table)", null).use { c ->
            val nameIdx = c.getColumnIndex("name")
            while (c.moveToNext()) {
                if (c.getString(nameIdx) == column) { exists = true; break }
            }
        }
        return exists
    }

    override fun onOpen(db: SQLiteDatabase) {
        // The ALTER/INDEX healing below only needs to run once per install; running
        // it on every DB open rebuilds the unique index over the whole messages
        // table (and re-throws exceptions) on the main thread at app start.
        if (schemaPrefs.getBoolean(PREF_HEAL_APPLIED, false)) return
        if (!hasColumn(db, "messages", "locked")) {
            try {
                db.execSQL("ALTER TABLE messages ADD COLUMN locked INTEGER NOT NULL DEFAULT 0")
            } catch (_: android.database.sqlite.SQLiteException) {
            }
        }
        try {
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS idx_messages_sys_id " +
                    "ON messages(transport, sys_id) WHERE sys_id>0"
            )
        } catch (_: android.database.sqlite.SQLiteException) {
        }
        if (!hasColumn(db, "messages", "sub_id")) {
            try {
                db.execSQL("ALTER TABLE messages ADD COLUMN sub_id INTEGER NOT NULL DEFAULT -1")
            } catch (_: android.database.sqlite.SQLiteException) {
            }
        }
        schemaPrefs.edit().putBoolean(PREF_HEAL_APPLIED, true).apply()
    }
}

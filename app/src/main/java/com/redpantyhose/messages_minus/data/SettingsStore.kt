package com.redpantyhose.messages_minus.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/** Google-Messages-like customization store. */
class SettingsStore(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        // Written once, on a fresh install, so a later update keeps the look the
        // user first saw instead of falling back with the package's age.
        val stale = staleKeys(prefs.all.keys)
        if (stale.isNotEmpty()) prefs.edit().apply { stale.forEach(::remove) }.apply()
    }

    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision.asStateFlow()

    companion object {
        private const val PREFS_NAME = "messages_settings"

        const val THEME_SYSTEM = "system"
        const val THEME_LIGHT = "light"
        const val THEME_DARK = "dark"
        const val THEME_AMOLED = "amoled"
        const val THEME_DYNAMIC = "dynamic"
        const val THEME_DYNAMIC_AMOLED = "dynamic_amoled"

        const val KEY_THEME = "theme_mode"
        const val KEY_NOTIFICATIONS = "notifications_enabled"
        const val KEY_SOUNDS = "message_sounds_enabled"
        const val KEY_DELIVERY_REPORTS = "delivery_reports_enabled"
        const val KEY_SIM_SUBSCRIPTION_ID = "sim_subscription_id"
        const val KEY_PINNED_ENABLED = "pinned_enabled"
        const val KEY_OTP_RULES_OFF = "otp_rules_off"
        const val KEY_COPY_TYPES_OFF = "copy_types_off"
        const val KEY_COPY_AUTO = "copy_auto"
        const val KEY_ARCHIVE_INBOUND_CHOICE_ASKED = "archive_inbound_choice_asked"
        const val KEY_KEEP_ARCHIVED_ON_INBOUND = "keep_archived_on_inbound"
        const val KEY_SWIPE_ACTIONS_ENABLED = "swipe_actions_enabled"
        const val KEY_BLOCKING_ENABLED = "blocking_enabled"
        const val KEY_RETENTION_TRASH_DAYS = "retention_trash_days"
        const val KEY_RETENTION_SPAM_DAYS = "retention_spam_days"
        const val KEY_RETENTION_ENABLED = "retention_enabled"
        const val KEY_RETENTION_TRASH = "retention_trash"
        const val KEY_RETENTION_BLOCKED = "retention_blocked_senders"
        const val KEY_UNREAD_AT_TOP_ENABLED = "unread_at_top_enabled"
        const val KEY_PINCH_ZOOM = "pinch_zoom_enabled"
        const val KEY_NOTIF_CLEARED_PREFIX = "notif_cleared_"
        const val KEY_DELAYED_SENDING_ENABLED = "delayed_sending_enabled"
        const val KEY_DELAY_SECONDS = "delay_seconds"
        const val KEY_MAP_PROVIDER = "map_provider"
        const val KEY_MAP_TEMPLATE = "map_template"
        const val KEY_HIGHLIGHT_LINKS = "highlight_links"
        const val KEY_HIDE_LINKS = "hide_links"
        const val KEY_PRIVACY_MODE = "privacy_mode"
        const val KEY_APP_LOCK = "app_lock_enabled"
        const val KEY_FIRST_IMPORT_DONE = "first_import_done"
        const val KEY_PARTICIPANTS_MIGRATED = "participants_migrated"
        const val KEY_ALPHANUMERIC_REPAIR_DONE = "alphanumeric_repair_done"

        const val KEY_SPLIT_MERGE_DONE = "split_merge_done"
        const val KEY_FABRICATED_ADDRESS_REPAIR_DONE = "fabricated_address_repair_done"
        const val KEY_GROUP_THREAD_REPAIR_DONE = "group_thread_repair_done"
        const val KEY_MOJIBAKE_REPAIR_DONE = "mojibake_repair_done"
        const val KEY_EUC_KR_REPAIR_DONE = "euc_kr_repair_done"
        const val KEY_CJK_REPAIR_DONE = "cjk_repair_done"
        const val KEY_CP1252_REPAIR_DONE = "cp1252_repair_done"
        const val KEY_PHONE_REGION = "phone_region"
        const val KEY_SEND_SOUND = "send_sound_enabled"
        const val KEY_RECEIVE_SOUND = "receive_sound_enabled"
        const val KEY_NOTIF_ACTION_REPLY = "notif_action_reply"
        const val KEY_NOTIF_ACTION_MARK_READ = "notif_action_mark_read"
        const val KEY_SUGGESTED_REPLIES = "suggested_replies_enabled"
        const val KEY_SHOW_SIM_INDICATOR = "show_sim_indicator"
        const val KEY_MMS_ENABLED = "mms_enabled"
        const val KEY_PERMANENT_DELETE = "permanent_delete_enabled"
        const val KEY_PERMANENT_DELETE_WARN = "permanent_delete_warn"
        const val KEY_REVERSE_SWIPE = "reverse_swipe_enabled"
        const val KEY_SWIPE_LEFT_ACTION = "swipe_left_action"
        const val KEY_SWIPE_RIGHT_ACTION = "swipe_right_action"
        const val KEY_MESSAGE_SWIPE_LEFT = "message_swipe_left"
        const val KEY_MESSAGE_SWIPE_RIGHT = "message_swipe_right"
        const val KEY_MESSAGE_DOUBLE_TAP = "message_double_tap"
        const val KEY_LINK_WARNING = "link_open_warning_enabled"
        const val KEY_PERMISSIONS_SETUP_SEEN = "permissions_setup_seen"
        /** Set once the leftovers of the removed reply nudges were cleared. */
        const val KEY_NUDGE_CLEANUP_DONE = "nudge_cleanup_done"
        /** Preferences of removed features (spam scoring, keyword blocking, inbox tabs). */
        val RETIRED_KEYS = setOf(
            "spam_scoring_enabled", "blocked_keywords", "keyword_allowed_senders",
            "retention_keyword_messages", "use_new_ui", "archiving_enabled",
            "inbox_categories_enabled", "scheduled_messages_enabled", "font_family", "calendar_system",
            "default_sms_prompt_seen", "bubble_back_closes", "forwarding_enabled",
            "drafts_enabled", "emoji_button_enabled", "emoji_recents",
            "notif_action_delete"
        )

        /** Per-conversation preferences of removed features: one key per chat. */
        val RETIRED_KEY_PREFIXES = setOf("bubble_off_")

        /** The stored keys an upgraded install drops. */
        fun staleKeys(stored: Set<String>): List<String> =
            stored.filter { key ->
                key in RETIRED_KEYS || RETIRED_KEY_PREFIXES.any(key::startsWith)
            }
        const val KEY_CHAT_ZOOM_PREFIX = "chat_zoom_"
        const val KEY_BACKUP_TREE_URI = "backup_tree_uri"
        const val KEY_PERIODIC_BACKUP = "periodic_backup_enabled"
        const val KEY_PERIODIC_BACKUP_INTERVAL = "periodic_backup_interval"
        const val KEY_LAST_BACKUP_AT = "last_backup_at"
        const val KEY_LAST_BACKUP_OK = "last_backup_ok"
        const val KEY_LAST_BACKUP_DETAIL = "last_backup_detail"
        const val KEY_A11Y_ENABLED = "a11y_enabled"
        const val KEY_A11Y_FONT_SCALE = "a11y_font_scale"
        const val KEY_A11Y_BOLD = "a11y_bold"
        const val KEY_A11Y_HIGH_CONTRAST = "a11y_high_contrast"
        const val KEY_A11Y_REDUCE_MOTION = "a11y_reduce_motion"
        const val KEY_A11Y_LARGE_TOUCH = "a11y_large_touch"
        const val A11Y_FONT_DEFAULT = 100
        const val A11Y_FONT_MIN = 85
        const val A11Y_FONT_MAX = 130
        const val DEFAULTS_NOTIFICATIONS = true
        const val DEFAULTS_SOUNDS = true
        const val DEFAULTS_DELIVERY = false
        const val DEFAULTS_SIM_SUBSCRIPTION_ID = -1
        const val DEFAULTS_UNREAD_AT_TOP = false

        /** Per-conversation key holding that chat's zoom (#348). */
        fun chatZoomKey(conversationId: Long): String = "$KEY_CHAT_ZOOM_PREFIX$conversationId"

        /**
         * The calendar dates render in. There is no setting: it follows the
         * phone's language, so Persian reads Jalali dates, Arabic Umm al-Qura
         * and everyone else Gregorian.
         */
        @Suppress("UNUSED_PARAMETER")
        fun calendarSystemOf(context: Context, locale: Locale = Locale.getDefault()): CalendarSystem =
            CalendarSystem.forLanguage(locale)
    }

    var themeMode: String
        get() = prefs.getString(KEY_THEME, THEME_SYSTEM) ?: THEME_SYSTEM
        set(v) { prefs.edit().putString(KEY_THEME, v).apply(); _revision.value++ }

    /** The calendar dates render in, from the phone's language; never [CalendarSystem.AUTO]. */
    val calendarSystem: CalendarSystem
        get() = CalendarSystem.forLanguage(Locale.getDefault())

    var notificationsEnabled: Boolean
        get() = prefs.getBoolean(KEY_NOTIFICATIONS, DEFAULTS_NOTIFICATIONS)
        set(v) { prefs.edit().putBoolean(KEY_NOTIFICATIONS, v).apply(); _revision.value++ }

    var soundsEnabled: Boolean
        get() = prefs.getBoolean(KEY_SOUNDS, DEFAULTS_SOUNDS)
        set(v) { prefs.edit().putBoolean(KEY_SOUNDS, v).apply(); _revision.value++ }

    var deliveryReportsEnabled: Boolean
        get() = prefs.getBoolean(KEY_DELIVERY_REPORTS, DEFAULTS_DELIVERY)
        set(v) { prefs.edit().putBoolean(KEY_DELIVERY_REPORTS, v).apply(); _revision.value++ }

    var simSubscriptionId: Int
        get() = prefs.getInt(KEY_SIM_SUBSCRIPTION_ID, DEFAULTS_SIM_SUBSCRIPTION_ID)
        set(v) { prefs.edit().putInt(KEY_SIM_SUBSCRIPTION_ID, v).apply(); _revision.value++ }

    /** Set after every sync; only a real change counts as one, since each
     *  change redraws the home-screen widgets. */
    var firstImportDone: Boolean
        get() = prefs.getBoolean(KEY_FIRST_IMPORT_DONE, false)
        set(v) {
            if (v == firstImportDone) return
            prefs.edit().putBoolean(KEY_FIRST_IMPORT_DONE, v).apply(); _revision.value++
        }

    var participantsMigrated: Boolean
        get() = prefs.getBoolean(KEY_PARTICIPANTS_MIGRATED, false)
        set(v) { prefs.edit().putBoolean(KEY_PARTICIPANTS_MIGRATED, v).apply() }

    /** False until the split-thread heal ran over the current data; an import clears it. */
    var splitMergeDone: Boolean
        get() = prefs.getBoolean(KEY_SPLIT_MERGE_DONE, false)
        set(v) { prefs.edit().putBoolean(KEY_SPLIT_MERGE_DONE, v).apply() }

    var alphanumericRepairDone: Boolean
        get() = prefs.getBoolean(KEY_ALPHANUMERIC_REPAIR_DONE, false)
        set(v) { prefs.edit().putBoolean(KEY_ALPHANUMERIC_REPAIR_DONE, v).apply() }

    var fabricatedAddressRepairDone: Boolean
        get() = prefs.getBoolean(KEY_FABRICATED_ADDRESS_REPAIR_DONE, false)
        set(v) { prefs.edit().putBoolean(KEY_FABRICATED_ADDRESS_REPAIR_DONE, v).apply() }

    /**
     * One-shot: MMS imported before #448 are filed by sender, so a group's
     * messages sit in each member's private chat until they are re-filed.
     */
    var groupThreadRepairDone: Boolean
        get() = prefs.getBoolean(KEY_GROUP_THREAD_REPAIR_DONE, false)
        set(v) { prefs.edit().putBoolean(KEY_GROUP_THREAD_REPAIR_DONE, v).apply() }

    /**
     * One-shot: a body that arrived as UTF-8 read through Latin-1 (#652) is
     * already stored, so the rows filed before the fix have to be read again.
     */
    var mojibakeRepairDone: Boolean
        get() = prefs.getBoolean(KEY_MOJIBAKE_REPAIR_DONE, false)
        set(v) { prefs.edit().putBoolean(KEY_MOJIBAKE_REPAIR_DONE, v).apply() }

    /**
     * One-shot: a body that arrived as EUC-KR read through Latin-1 (#666) is
     * already stored, so the rows filed before that fix have to be read again.
     * Separate from [mojibakeRepairDone]: installs that ran the UTF-8 pass
     * still need this one.
     */
    var eucKrRepairDone: Boolean
        get() = prefs.getBoolean(KEY_EUC_KR_REPAIR_DONE, false)
        set(v) { prefs.edit().putBoolean(KEY_EUC_KR_REPAIR_DONE, v).apply() }

    /**
     * One-shot: a body that arrived as CJK bytes (Shift_JIS, GB2312, Big5)
     * read through Latin-1 is already stored. Separate from the flags above
     * for the same reason: each widening of the repair needs its own pass.
     */
    var cjkRepairDone: Boolean
        get() = prefs.getBoolean(KEY_CJK_REPAIR_DONE, false)
        set(v) { prefs.edit().putBoolean(KEY_CJK_REPAIR_DONE, v).apply() }

    /**
     * One-shot: a body that arrived as UTF-8 read through Windows-1252
     * (#670) is already stored, so rows filed before that fix have to be read
     * again. Separate from the flags above for the same reason.
     */
    var cp1252RepairDone: Boolean
        get() = prefs.getBoolean(KEY_CP1252_REPAIR_DONE, false)
        set(v) { prefs.edit().putBoolean(KEY_CP1252_REPAIR_DONE, v).apply() }

    var phoneRegion: String
        get() = prefs.getString(KEY_PHONE_REGION, "") ?: ""
        set(v) { prefs.edit().putString(KEY_PHONE_REGION, v).apply() }

    /** The built-in one-time code rules the user switched off ([OtpRule.key]s, #3). */
    var otpRulesOff: Set<String>
        get() = prefs.getStringSet(KEY_OTP_RULES_OFF, emptySet())?.toSet() ?: emptySet()
        set(v) { prefs.edit().putStringSet(KEY_OTP_RULES_OFF, v.toSet()).apply(); _revision.value++ }

    /** Tap-to-copy types the user switched off ([CopyType.key]s, #29). */
    var copyTypesOff: Set<String>
        get() = prefs.getStringSet(KEY_COPY_TYPES_OFF, emptySet())?.toSet() ?: emptySet()
        set(v) { prefs.edit().putStringSet(KEY_COPY_TYPES_OFF, v.toSet()).apply(); _revision.value++ }

    /** Copy automatically (#29): off by default. */
    var copyAuto: Boolean
        get() = prefs.getBoolean(KEY_COPY_AUTO, false)
        set(v) { prefs.edit().putBoolean(KEY_COPY_AUTO, v).apply(); _revision.value++ }

    var pinnedEnabled: Boolean
        get() = prefs.getBoolean(KEY_PINNED_ENABLED, true)
        set(v) { prefs.edit().putBoolean(KEY_PINNED_ENABLED, v).apply(); _revision.value++ }

    var blockingEnabled: Boolean
        get() = prefs.getBoolean(KEY_BLOCKING_ENABLED, true)
        set(v) { prefs.edit().putBoolean(KEY_BLOCKING_ENABLED, v).apply(); _revision.value++ }

    var retentionTrashDays: Int
        get() = RetentionPolicy.normalizedDays(
            prefs.getInt(KEY_RETENTION_TRASH_DAYS, RetentionPolicy.DEFAULT_DAYS)
        )
        set(v) {
            prefs.edit().putInt(KEY_RETENTION_TRASH_DAYS, RetentionPolicy.normalizedDays(v)).apply()
            _revision.value++
        }

    /** How long the Blocked folder keeps conversations. */
    var retentionSpamDays: Int
        get() = RetentionPolicy.normalizedDays(
            prefs.getInt(KEY_RETENTION_SPAM_DAYS, RetentionPolicy.DEFAULT_DAYS)
        )
        set(v) {
            prefs.edit().putInt(KEY_RETENTION_SPAM_DAYS, RetentionPolicy.normalizedDays(v)).apply()
            _revision.value++
        }

    var retentionEnabled: Boolean
        get() = prefs.getBoolean(KEY_RETENTION_ENABLED, true)
        set(v) { prefs.edit().putBoolean(KEY_RETENTION_ENABLED, v).apply(); _revision.value++ }

    var retentionTrash: Boolean
        get() = prefs.getBoolean(KEY_RETENTION_TRASH, true)
        set(v) { prefs.edit().putBoolean(KEY_RETENTION_TRASH, v).apply(); _revision.value++ }

    var retentionBlockedSenders: Boolean
        get() = prefs.getBoolean(KEY_RETENTION_BLOCKED, true)
        set(v) { prefs.edit().putBoolean(KEY_RETENTION_BLOCKED, v).apply(); _revision.value++ }

    var unreadAtTopEnabled: Boolean
        get() = prefs.getBoolean(KEY_UNREAD_AT_TOP_ENABLED, DEFAULTS_UNREAD_AT_TOP)
        set(v) { prefs.edit().putBoolean(KEY_UNREAD_AT_TOP_ENABLED, v).apply(); _revision.value++ }

    /**
     * The newest message timestamp the user has already dealt with for this
     * conversation: they either dismissed its notification or read it.
     *
     * A boot or an app update re-posts unread conversations so the launcher
     * badge survives, but without this it also resurrects notifications the user
     * swiped away — the #345 follow-up reported exactly that.
     */
    fun notifClearedUpTo(conversationId: Long): Long =
        prefs.getLong(KEY_NOTIF_CLEARED_PREFIX + conversationId, 0L)

    fun markNotifCleared(conversationId: Long, upTo: Long) {
        if (upTo <= notifClearedUpTo(conversationId)) return
        prefs.edit().putLong(KEY_NOTIF_CLEARED_PREFIX + conversationId, upTo).apply()
    }

    /** Whether the first-start Permissions setup page has been shown (#28). */
    var permissionsSetupSeen: Boolean
        get() = prefs.getBoolean(KEY_PERMISSIONS_SETUP_SEEN, false)
        set(v) { prefs.edit().putBoolean(KEY_PERMISSIONS_SETUP_SEEN, v).apply(); _revision.value++ }

    /** Whether the reply-nudge leftovers were already cleared on this install. */
    var nudgeCleanupDone: Boolean
        get() = prefs.getBoolean(KEY_NUDGE_CLEANUP_DONE, false)
        set(v) { prefs.edit().putBoolean(KEY_NUDGE_CLEANUP_DONE, v).apply() }

    /**
     * Whether pinching a chat scales its text (#348). On by default, and
     * off means the gesture is not installed at all, so a two-finger drag
     * scrolls like any other drag.
     */
    var pinchZoomEnabled: Boolean
        get() = prefs.getBoolean(KEY_PINCH_ZOOM, true)
        set(v) { prefs.edit().putBoolean(KEY_PINCH_ZOOM, v).apply(); _revision.value++ }

    /** Swipes and double-tap on a message bubble (#33). */
    var messageSwipeLeft: MessageGestureAction
        get() = readGesture(KEY_MESSAGE_SWIPE_LEFT, MessageGestures.DEFAULT_SWIPE_LEFT)
        set(v) { writeGesture(KEY_MESSAGE_SWIPE_LEFT, v) }

    var messageSwipeRight: MessageGestureAction
        get() = readGesture(KEY_MESSAGE_SWIPE_RIGHT, MessageGestures.DEFAULT_SWIPE_RIGHT)
        set(v) { writeGesture(KEY_MESSAGE_SWIPE_RIGHT, v) }

    var messageDoubleTap: MessageGestureAction
        get() = readGesture(KEY_MESSAGE_DOUBLE_TAP, MessageGestures.DEFAULT_DOUBLE_TAP)
        set(v) { writeGesture(KEY_MESSAGE_DOUBLE_TAP, v) }

    private fun readGesture(key: String, default: MessageGestureAction): MessageGestureAction =
        MessageGestureAction.fromStorage(prefs.getInt(key, default.storageValue), default)

    private fun writeGesture(key: String, v: MessageGestureAction) {
        prefs.edit().putInt(key, v.storageValue).apply(); _revision.value++
    }

    var delayedSendingEnabled: Boolean
        get() = prefs.getBoolean(KEY_DELAYED_SENDING_ENABLED, false)
        set(v) { prefs.edit().putBoolean(KEY_DELAYED_SENDING_ENABLED, v).apply(); _revision.value++ }

    var highlightLinks: Boolean
        get() = prefs.getBoolean(KEY_HIGHLIGHT_LINKS, true)
        set(v) {
            val editor = prefs.edit().putBoolean(KEY_HIGHLIGHT_LINKS, v)
            if (!v) editor.putBoolean(KEY_LINK_WARNING, false)
            editor.apply()
            _revision.value++
        }

    var hideLinks: Boolean
        get() = prefs.getBoolean(KEY_HIDE_LINKS, false)
        set(v) {
            val editor = prefs.edit().putBoolean(KEY_HIDE_LINKS, v)
            if (v) {
                editor.putBoolean(KEY_HIGHLIGHT_LINKS, false)
                editor.putBoolean(KEY_LINK_WARNING, false)
            }
            editor.apply()
            _revision.value++
        }

    var privacyModeEnabled: Boolean
        get() = prefs.getBoolean(KEY_PRIVACY_MODE, false)
        set(v) { prefs.edit().putBoolean(KEY_PRIVACY_MODE, v).apply(); _revision.value++ }

    var appLockEnabled: Boolean
        get() = prefs.getBoolean(KEY_APP_LOCK, false)
        set(v) { prefs.edit().putBoolean(KEY_APP_LOCK, v).apply(); _revision.value++ }

    var delaySeconds: Int
        get() = DelayedSending.seconds(prefs.getInt(KEY_DELAY_SECONDS, 3))
        set(v) { prefs.edit().putInt(KEY_DELAY_SECONDS, v).apply(); _revision.value++ }

    /** Which map a location sent from the + tray links to. */
    var mapProvider: MapProvider
        get() = MapProvider.fromStorage(prefs.getString(KEY_MAP_PROVIDER, null))
        set(v) { prefs.edit().putString(KEY_MAP_PROVIDER, v.storage).apply(); _revision.value++ }

    /** The user's own map link, with `{lat}` and `{lon}`; used by [MapProvider.CUSTOM]. */
    var mapTemplate: String
        get() = prefs.getString(KEY_MAP_TEMPLATE, "") ?: ""
        set(v) { prefs.edit().putString(KEY_MAP_TEMPLATE, v.trim()).apply(); _revision.value++ }

    var sendSoundEnabled: Boolean
        get() = prefs.getBoolean(KEY_SEND_SOUND, DEFAULTS_SOUNDS)
        set(v) { prefs.edit().putBoolean(KEY_SEND_SOUND, v).apply(); _revision.value++ }

    var receiveSoundEnabled: Boolean
        get() = prefs.getBoolean(KEY_RECEIVE_SOUND, DEFAULTS_SOUNDS)
        set(v) { prefs.edit().putBoolean(KEY_RECEIVE_SOUND, v).apply(); _revision.value++ }

    /** Which actions an incoming-message notification offers. All on by default. */
    var notifActionReply: Boolean
        get() = prefs.getBoolean(KEY_NOTIF_ACTION_REPLY, true)
        set(v) { prefs.edit().putBoolean(KEY_NOTIF_ACTION_REPLY, v).apply(); _revision.value++ }

    var notifActionMarkRead: Boolean
        get() = prefs.getBoolean(KEY_NOTIF_ACTION_MARK_READ, true)
        set(v) { prefs.edit().putBoolean(KEY_NOTIF_ACTION_MARK_READ, v).apply(); _revision.value++ }

    /**
     * One-tap replies above the composer and on the notification (#483). Off by
     * default: a wrong suggestion is worse than none, so the chips are opt-in
     * from Notifications settings, and off removes both places at once.
     */
    var suggestedRepliesEnabled: Boolean
        get() = prefs.getBoolean(KEY_SUGGESTED_REPLIES, false)
        set(v) { prefs.edit().putBoolean(KEY_SUGGESTED_REPLIES, v).apply(); _revision.value++ }

    var showSimIndicator: Boolean
        get() = prefs.getBoolean(KEY_SHOW_SIM_INDICATOR, true)
        set(v) { prefs.edit().putBoolean(KEY_SHOW_SIM_INDICATOR, v).apply(); _revision.value++ }

    /**
     * Whether the app will send MMS at all.
     *
     * Turning it off leaves text messaging untouched: the composer loses its
     * attach button and its tray. Incoming MMS is still received — a
     * picture someone sends is not something the setting should throw away.
     */
    var mmsEnabled: Boolean
        get() = prefs.getBoolean(KEY_MMS_ENABLED, true)
        set(v) { prefs.edit().putBoolean(KEY_MMS_ENABLED, v).apply(); _revision.value++ }

    var permanentDeleteEnabled: Boolean
        get() = prefs.getBoolean(KEY_PERMANENT_DELETE, false)
        set(v) { prefs.edit().putBoolean(KEY_PERMANENT_DELETE, v).apply(); _revision.value++ }

    var permanentDeleteWarn: Boolean
        get() = prefs.getBoolean(KEY_PERMANENT_DELETE_WARN, true)
        set(v) { prefs.edit().putBoolean(KEY_PERMANENT_DELETE_WARN, v).apply(); _revision.value++ }

    val archiveInboundChoiceAsked: Boolean
        get() = prefs.getBoolean(KEY_ARCHIVE_INBOUND_CHOICE_ASKED, false)

    val keepArchivedOnInbound: Boolean
        get() = prefs.getBoolean(KEY_KEEP_ARCHIVED_ON_INBOUND, false)

    fun saveArchiveInboundChoice(keepArchived: Boolean) {
        prefs.edit()
            .putBoolean(KEY_ARCHIVE_INBOUND_CHOICE_ASKED, true)
            .putBoolean(KEY_KEEP_ARCHIVED_ON_INBOUND, keepArchived)
            .apply()
        _revision.value++
    }

    /**
     * Left/right swipe actions. The first read on an install that predates these
     * keys derives them from `swipe_actions_enabled` + `reverse_swipe_enabled`,
     * so upgrading users keep the behaviour they had.
     */
    var swipeLeftAction: SwipeAction
        get() = prefs.getInt(KEY_SWIPE_LEFT_ACTION, -1).takeIf { it >= 0 }?.let(SwipeAction::fromStorage)
            ?: migrateSwipeActions().first
        set(v) { prefs.edit().putInt(KEY_SWIPE_LEFT_ACTION, v.storageValue).apply(); _revision.value++ }

    var swipeRightAction: SwipeAction
        get() = prefs.getInt(KEY_SWIPE_RIGHT_ACTION, -1).takeIf { it >= 0 }?.let(SwipeAction::fromStorage)
            ?: migrateSwipeActions().second
        set(v) { prefs.edit().putInt(KEY_SWIPE_RIGHT_ACTION, v.storageValue).apply(); _revision.value++ }

    /** Writes the derived pair once, then the getters read the new keys. */
    private fun migrateSwipeActions(): Pair<SwipeAction, SwipeAction> {
        val (left, right) = SwipeAction.legacyPair(
            enabled = prefs.getBoolean(KEY_SWIPE_ACTIONS_ENABLED, true),
            reverse = prefs.getBoolean(KEY_REVERSE_SWIPE, false)
        )
        prefs.edit()
            .putInt(KEY_SWIPE_LEFT_ACTION, left.storageValue)
            .putInt(KEY_SWIPE_RIGHT_ACTION, right.storageValue)
            .apply()
        return left to right
    }

    var linkOpenWarningEnabled: Boolean
        get() = prefs.getBoolean(KEY_LINK_WARNING, true)
        set(v) {
            val enabled = v && highlightLinks && !hideLinks
            prefs.edit().putBoolean(KEY_LINK_WARNING, enabled).apply()
            _revision.value++
        }

    /** Master switch for accessibility mode; when off every a11y option is ignored. */
    var a11yEnabled: Boolean
        get() = prefs.getBoolean(KEY_A11Y_ENABLED, false)
        set(v) { prefs.edit().putBoolean(KEY_A11Y_ENABLED, v).apply(); _revision.value++ }

    /** App-level text scale as a percentage applied on top of the system font scale. */
    var a11yFontScalePercent: Int
        get() = prefs.getInt(KEY_A11Y_FONT_SCALE, A11Y_FONT_DEFAULT)
        set(v) {
            prefs.edit().putInt(KEY_A11Y_FONT_SCALE, v.coerceIn(A11Y_FONT_MIN, A11Y_FONT_MAX)).apply()
            _revision.value++
        }

    var a11yBold: Boolean
        get() = prefs.getBoolean(KEY_A11Y_BOLD, false)
        set(v) { prefs.edit().putBoolean(KEY_A11Y_BOLD, v).apply(); _revision.value++ }

    var a11yHighContrast: Boolean
        get() = prefs.getBoolean(KEY_A11Y_HIGH_CONTRAST, false)
        set(v) { prefs.edit().putBoolean(KEY_A11Y_HIGH_CONTRAST, v).apply(); _revision.value++ }

    var a11yReduceMotion: Boolean
        get() = prefs.getBoolean(KEY_A11Y_REDUCE_MOTION, false)
        set(v) { prefs.edit().putBoolean(KEY_A11Y_REDUCE_MOTION, v).apply(); _revision.value++ }

    var a11yLargeTouch: Boolean
        get() = prefs.getBoolean(KEY_A11Y_LARGE_TOUCH, false)
        set(v) { prefs.edit().putBoolean(KEY_A11Y_LARGE_TOUCH, v).apply(); _revision.value++ }

    /** Persisted SAF tree URI for backups; empty means the default Documents/Messages. */
    var backupTreeUri: String
        get() = prefs.getString(KEY_BACKUP_TREE_URI, "") ?: ""
        set(v) { prefs.edit().putString(KEY_BACKUP_TREE_URI, v).apply(); _revision.value++ }

    /** Automatic backup on a schedule (issue #290). Off until the user opts in. */
    var periodicBackupEnabled: Boolean
        get() = prefs.getBoolean(KEY_PERIODIC_BACKUP, false)
        set(v) { prefs.edit().putBoolean(KEY_PERIODIC_BACKUP, v).apply(); _revision.value++ }

    /** [PeriodicBackupScheduler.INTERVAL_DAILY] or `weekly`. */
    var periodicBackupInterval: String
        get() = prefs.getString(KEY_PERIODIC_BACKUP_INTERVAL, PeriodicBackupScheduler.DEFAULT_INTERVAL)
            ?: PeriodicBackupScheduler.DEFAULT_INTERVAL
        set(v) { prefs.edit().putString(KEY_PERIODIC_BACKUP_INTERVAL, v).apply(); _revision.value++ }

    /** Last completed automatic backup attempt, in epoch millis; 0 if none. */
    var lastBackupAt: Long
        get() = prefs.getLong(KEY_LAST_BACKUP_AT, 0L)
        set(v) { prefs.edit().putLong(KEY_LAST_BACKUP_AT, v).apply(); _revision.value++ }

    /** Whether the last automatic backup attempt succeeded. */
    var lastBackupOk: Boolean
        get() = prefs.getBoolean(KEY_LAST_BACKUP_OK, true)
        set(v) { prefs.edit().putBoolean(KEY_LAST_BACKUP_OK, v).apply(); _revision.value++ }

    /** Outcome detail of the last automatic backup, for diagnostics. */
    var lastBackupDetail: String
        get() = prefs.getString(KEY_LAST_BACKUP_DETAIL, "") ?: ""
        set(v) { prefs.edit().putString(KEY_LAST_BACKUP_DETAIL, v).apply(); _revision.value++ }

    /** The zoom the chat with [conversationId] was last left at (#348), so a
     *  pinch survives leaving the chat and an app restart. */
    fun chatZoomFor(conversationId: Long): Float =
        prefs.getFloat(chatZoomKey(conversationId), 1f)

    fun setChatZoomFor(conversationId: Long, zoom: Float) {
        prefs.edit().putFloat(chatZoomKey(conversationId), zoom).apply()
    }
}

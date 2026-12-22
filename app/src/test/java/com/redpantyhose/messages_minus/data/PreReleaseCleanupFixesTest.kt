package com.redpantyhose.messages_minus.data

import com.redpantyhose.messages_minus.sms.BadgePolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Fixes from the review before 0.9.1-beta: battery, races and texts. */
class PreReleaseCleanupFixesTest {

    private fun root(): File = generateSequence(File("").absoluteFile) { it.parentFile }
        .first { File(it, "settings.gradle.kts").isFile }

    private fun main(path: String) =
        File(root(), "app/src/main/java/com/redpantyhose/messages_minus/$path").readText()

    @After
    fun tearDown() = ProviderSelfWrites.clear()

    // ── Self-written provider rows start no sync ──

    @Test
    fun aRowTheAppJustWroteIsItsOwn() {
        ProviderSelfWrites.note("sms", listOf("inbox", "12"), now = 1_000)
        assertTrue(ProviderSelfWrites.isOwn("sms", listOf("12"), now = 2_000))
        assertTrue(ProviderSelfWrites.isOwn("sms", listOf("inbox", "12"), now = 2_000))
    }

    @Test
    fun otherRowsBulkChangesAndLateNoticesStillSync() {
        ProviderSelfWrites.note("sms", listOf("12"), now = 1_000)
        assertFalse(ProviderSelfWrites.isOwn("sms", listOf("13"), now = 2_000))
        assertFalse(ProviderSelfWrites.isOwn("mms", listOf("12"), now = 2_000))
        assertFalse(ProviderSelfWrites.isOwn("sms", emptyList(), now = 2_000))
        assertFalse(ProviderSelfWrites.isOwn("sms", listOf("inbox"), now = 2_000))
        assertFalse(ProviderSelfWrites.isOwn("sms", listOf("12"), now = 1_000 + ProviderSelfWrites.WINDOW_MS + 1))
    }

    @Test
    fun theObserverSkipsOwnRowsAndEveryWriteNotesIt() {
        assertTrue(main("data/Repository.kt").contains("if (ProviderSelfWrites.isOwn(uri)) return"))
        assertTrue(main("data/Repository.kt").contains("?.also(ProviderSelfWrites::note)"))
        assertTrue(main("sms/SmsReceiver.kt").contains("ProviderSelfWrites::note"))
        assertTrue(main("sms/SmsStatusReceiver.kt").contains("ProviderSelfWrites.note(row)"))
    }

    // ── Provider-id backfill once, not on every sync ──

    @Test
    fun theProviderIdBackfillRunsOncePerStartAndAfterARestore() {
        val repo = main("data/Repository.kt")
        assertTrue(repo.contains("if (storedProviderIdsLinked) return"))
        // The field's start value plus the restore and import paths.
        assertEquals(3, Regex("storedProviderIdsLinked = false").findAll(repo).count())
        assertTrue(Regex("linkProviderRow\\(MmsSupport.TRANSPORT_SMS, sysId\\)").findAll(repo).count() >= 2)
    }

    // ── Lazy thread participants, one MMS re-check query ──

    @Test
    fun mmsThreadsAreOnlyReadWhenAnMmsIsImported() {
        assertTrue(main("data/MmsProviderReader.kt").contains("val threads by lazy(LazyThreadSafetyMode.NONE) { threadParticipants() }"))
    }

    @Test
    fun theMmsRecheckQueriesTheProviderOnce() {
        val worker = main("data/MmsRecheckWorker.kt")
        assertFalse(worker.contains("pendingDownloads()"))
        assertTrue(worker.contains("val pending = MmsDownloader.requestPending(app)"))
        assertTrue(main("sms/MmsDownloader.kt").contains("fun requestPending(context: Context): Int"))
    }

    // ── Contact changes re-post only changed cards ──

    @Test
    fun aContactEditRepostsOnlyLiveCardsThatChanged() {
        assertFalse(BadgePolicy.shouldRepostForContact(liveNotification = false, postedWith = null, current = "Ann|"))
        assertFalse(BadgePolicy.shouldRepostForContact(liveNotification = true, postedWith = "Ann|", current = "Ann|"))
        assertTrue(BadgePolicy.shouldRepostForContact(liveNotification = true, postedWith = "Ann|", current = "Anna|"))
        assertTrue(BadgePolicy.shouldRepostForContact(liveNotification = true, postedWith = null, current = "Ann|"))
        val support = main("sms/SmsSupport.kt")
        assertTrue(support.contains("repostChangedContacts(context)"))
    }

    // ── Contact details: one wake when a mute ends, no 30 s ticker ──

    @Test
    fun aTimedMuteWakesTheDetailsPageOnceWhenItEnds() {
        assertEquals(5_000L, ChatMute.msUntilExpiry(mutedUntil = 15_000, now = 10_000))
        assertNull(ChatMute.msUntilExpiry(ChatMute.OFF, now = 10_000))
        assertNull(ChatMute.msUntilExpiry(mutedUntil = 9_000, now = 10_000))
        assertNull(ChatMute.msUntilExpiry(ChatMute.ALWAYS, now = 10_000))
        assertFalse(main("ui/ContactDetailsScreen.kt").contains("delay(30_000L)"))
    }

    // ── Startup ──

    @Test
    fun theReplyNudgeLeftoversAreClearedOncePerInstall() {
        val app = main("MessagesApplication.kt")
        val guard = app.indexOf("if (!repository.settings.nudgeCleanupDone)")
        assertTrue(guard >= 0)
        assertTrue(app.indexOf("cancelUniqueWork(\"messages-reply-nudge\")") > guard)
        assertTrue(app.contains("repository.settings.nudgeCleanupDone = true"))
        assertTrue(main("data/SettingsStore.kt").contains("\"nudge_cleanup_done\""))
    }

    // ── Copy switches ──

    @Test
    fun copySwitchesChangeUnderOneLockAndPublishInOrder() {
        val repo = main("data/Repository.kt")
        assertTrue(repo.contains("fun refreshCopySettings() = runOnIo { publishCopySettings(readCopyPatterns()) }"))
        assertEquals(2, Regex("synchronized\\(copySwitchLock\\)").findAll(repo).count())
    }

    // ── Hidden links keep tappable codes, styled off the main thread ──

    @Test
    fun bubblesAreStyledOffTheMainThread() {
        // #36 removed Hide links; the one remaining path styles off the main thread.
        val chat = main("ui/ChatScreen.kt")
        assertFalse(chat.contains("hideUrls("))
        assertTrue(chat.contains("value = withContext(Dispatchers.Default) {"))
        assertTrue(chat.contains("styledBody(body, linkColor, urls, onLinkClick, effectiveOtpClick, copyConfig, copyableClick, ownLinkClick, ownLinkColor)"))
    }

    // ── Spam delete is a delete, with the same cascade lines as Trash ──

    @Test
    fun spamDeleteDeletesAndSaysWhatGoesWithIt() {
        val spam = main("ui/SpamBlockedScreen.kt")
        assertTrue(spam.contains("vm.deleteSpamConversation(it.id)"))
        assertTrue(spam.contains("vm.emptySpam()"))
        assertTrue(spam.contains("cascadeDeleteText(deleteCounts)"))
        val repo = main("data/Repository.kt")
        assertFalse(repo.contains("fun unblockAllNumbers"))
        assertFalse(repo.contains("fun deleteBlockedConversation"))
    }

    // ── Labels are whole strings, so translations can order them ──

    @Test
    fun countedLabelsAreOneStringInEveryLanguage() {
        assertFalse(main("ui/ArchivedMessages.kt").contains("\" · \""))
        assertFalse(main("ui/ArchivedMessages.kt").contains("\"\$chats · \$chatCount\""))
        assertFalse(main("ui/TapToCopyScreen.kt").contains("stringResource(R.string.copy_sheet_builtin) + \" \""))
        val res = File(root(), "app/src/main/res")
        val dirs = res.listFiles()!!.filter { it.name == "values" || it.name.startsWith("values-") }
            .filter { File(it, "strings_folders.xml").isFile }
        assertEquals(14, dirs.size)
        for (dir in dirs) {
            val folders = File(dir, "strings_folders.xml").readText()
            val copy = File(dir, "strings_copy.xml").readText()
            assertTrue(dir.name, Regex("name=\"folder_chip_count\">[^<]*%1\\\$s[^<]*%2\\\$d").containsMatchIn(folders))
            assertTrue(dir.name, Regex("name=\"copy_sheet_builtin_note\">[^<]*%1\\\$s").containsMatchIn(copy))
        }
    }

    // ── Comments that said the opposite of the code ──

    @Test
    fun theManifestNoLongerSaysFineLocationIsNeverAsked() {
        val manifest = File(root(), "app/src/main/AndroidManifest.xml").readText()
        assertFalse(manifest.contains("fine location is never requested"))
    }
}

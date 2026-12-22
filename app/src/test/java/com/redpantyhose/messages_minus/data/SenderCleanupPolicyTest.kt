package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SenderCleanupPolicyTest {

    private val minute = 60_000L
    private val now = 1_000_000_000_000L

    private fun msg(id: Long, minutesAgo: Long) = CleanupCandidate(id, now - minutesAgo * minute)

    @Test
    fun offCleansNothing() {
        val rule = SenderCleanupRule()
        assertTrue(SenderCleanupPolicy.toClean(rule, listOf(msg(1, 10_000)), now).isEmpty())
        assertNull(SenderCleanupPolicy.nextDueAt(rule, listOf(msg(1, 1))))
    }

    @Test
    fun timeRuleCleansOnlyMessagesOlderThanTheSpan() {
        val rule = SenderCleanupRule(SenderCleanupMode.AFTER_TIME, minutes = 15)
        val messages = listOf(msg(1, 60), msg(2, 15), msg(3, 14), msg(4, 0))
        assertEquals(listOf(1L, 2L), SenderCleanupPolicy.toClean(rule, messages, now))
    }

    @Test
    fun timeRuleAppliesToExistingHistoryOnSave() {
        val rule = SenderCleanupRule(SenderCleanupMode.AFTER_TIME, minutes = 2 * 24 * 60)
        val history = (1L..10L).map { msg(it, it * 24 * 60) }
        assertEquals((2L..10L).toList(), SenderCleanupPolicy.toClean(rule, history, now))
    }

    @Test
    fun nextDueIsTheOldestRemainingPlusTheSpan() {
        val rule = SenderCleanupRule(SenderCleanupMode.AFTER_TIME, minutes = 15)
        val remaining = listOf(msg(3, 14), msg(4, 0))
        assertEquals(now + minute, SenderCleanupPolicy.nextDueAt(rule, remaining))
        assertNull(SenderCleanupPolicy.nextDueAt(rule, emptyList()))
    }

    @Test
    fun aMessageIsCleanedExactlyWhenItsAlarmFires() {
        val rule = SenderCleanupRule(SenderCleanupMode.AFTER_TIME, minutes = 15)
        val m = msg(7, 3)
        val due = SenderCleanupPolicy.nextDueAt(rule, listOf(m))!!
        assertEquals(listOf(7L), SenderCleanupPolicy.toClean(rule, listOf(m), due))
    }

    @Test
    fun keepLastKeepsTheNewestByTimeThenId() {
        val rule = SenderCleanupRule(SenderCleanupMode.KEEP_LAST, keepCount = 2)
        val messages = listOf(msg(1, 30), msg(2, 5), msg(3, 5), msg(4, 50))
        assertEquals(listOf(1L, 4L), SenderCleanupPolicy.toClean(rule, messages, now).sorted())
    }

    @Test
    fun keepLastIgnoresAgeAndNeverArmsATimer() {
        val rule = SenderCleanupRule(SenderCleanupMode.KEEP_LAST, keepCount = 15)
        val messages = (1L..15L).map { msg(it, 1_000_000) }
        assertTrue(SenderCleanupPolicy.toClean(rule, messages, now).isEmpty())
        assertNull(SenderCleanupPolicy.nextDueAt(rule, messages))
    }

    @Test
    fun daysAndMinutesFieldsRoundTrip() {
        assertEquals(15, SenderCleanupPolicy.totalMinutes(0, 15))
        assertEquals(2 * 1440 + 30, SenderCleanupPolicy.totalMinutes(2, 30))
        assertEquals(2 to 30, SenderCleanupPolicy.split(2 * 1440 + 30))
        assertEquals(1, SenderCleanupPolicy.totalMinutes(0, 0))
        assertEquals(SenderCleanupPolicy.MAX_MINUTES, SenderCleanupPolicy.totalMinutes(365, 999))
        assertEquals(SenderCleanupPolicy.MAX_MINUTES, SenderCleanupPolicy.totalMinutes(9999, 0))
    }

    @Test
    fun defaultsMatchTheApprovedDesign() {
        val r = SenderCleanupRule()
        assertEquals(SenderCleanupMode.OFF, r.mode)
        assertEquals(15, r.minutes)
        assertEquals(15, r.keepCount)
        assertEquals(CleanupDestination.ARCHIVE, r.destination)
    }

    @Test
    fun modeKeysSurviveStorage() {
        SenderCleanupMode.entries.forEach { assertEquals(it, SenderCleanupMode.fromKey(it.key)) }
        assertEquals(SenderCleanupMode.OFF, SenderCleanupMode.fromKey("garbage"))
    }

    private val sources: String by lazy {
        val app = generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app") }.first { File(it, "src").isDirectory }
        listOf("data/Repository.kt", "data/Db.kt", "data/RetentionPolicy.kt")
            .joinToString("\n") { File(app, "src/main/java/com/redpantyhose/messages_minus/$it").readText() }
    }

    @Test
    fun theRuleTableIsCreatedAndMigrated() {
        assertTrue(sources.contains("CREATE TABLE IF NOT EXISTS \$name("))
        assertTrue(sources.contains("private fun createSenderCleanup(db: SQLiteDatabase, name: String = \"sender_cleanup\")"))
        assertTrue(Regex("if \\(oldVersion < 36\\) createSenderCleanup\\(db\\)").containsMatchIn(sources))
        assertTrue(Regex("conversation_id INTEGER PRIMARY KEY REFERENCES conversations\\(id\\) ON DELETE CASCADE").containsMatchIn(sources))
    }

    @Test
    fun savingARuleRunsAPassAtOnce() {
        val body = Regex("fun setSenderCleanupRule[\\s\\S]{0,1500}?\\n    }").find(sources)!!.value
        assertTrue(body.contains("applySenderCleanupBlocking()"))
    }

    @Test
    fun skipTrashPurgesProviderRowsBeforeTheLocalDelete() {
        val body = Regex("private fun deleteMessagesForeverBlocking[\\s\\S]{0,800}?\\n    }").find(sources)!!.value
        assertTrue(body.indexOf("purgeProviderRowsForMessages") < body.indexOf("DELETE FROM messages"))
    }

    @Test
    fun trashAutoEmptyCoversSingleMessages() {
        assertTrue(sources.contains("TRASHED_MESSAGE_SQL = \"deleted_at>0 AND blocked_reason='' AND cleanup_archived=0 AND deleted_at<?\""))
        assertTrue(sources.contains("SELECT id FROM messages WHERE \${RetentionPolicy.TRASHED_MESSAGE_SQL}"))
    }

    @Test
    fun destinationKeysSurviveStorageAndUnknownMeansArchive() {
        CleanupDestination.entries.forEach { assertEquals(it, CleanupDestination.fromKey(it.key)) }
        assertEquals(CleanupDestination.ARCHIVE, CleanupDestination.fromKey(null))
        assertEquals(CleanupDestination.ARCHIVE, CleanupDestination.fromKey("garbage"))
    }

    @Test
    fun thePassSendsMessagesWhereTheRuleSays() {
        val body = Regex("private fun applySenderCleanupBlocking[\\s\\S]{0,4000}?\\n    }").find(sources)!!.value
        assertTrue(body.contains("CleanupDestination.ARCHIVE -> trashMessagesBlocking(doomed, now, archived = true)"))
        assertTrue(body.contains("CleanupDestination.TRASH -> trashMessagesBlocking(doomed, now, archived = false)"))
        assertTrue(body.contains("CleanupDestination.DELETE -> deleteMessagesForeverBlocking(doomed)"))
        assertTrue(sources.contains("UPDATE messages SET deleted_at=?,cleanup_archived=? WHERE id IN"))
    }

    @Test
    fun oldRulesKeepTheirBehaviourAfterTheMigration() {
        assertTrue(sources.contains("if (oldVersion < 38) migrateToCleanupDestination(db)"))
        assertTrue(sources.contains("UPDATE sender_cleanup SET destination=CASE skip_trash WHEN 1 THEN 'delete' ELSE 'trash' END"))
        assertTrue(sources.contains("destination TEXT NOT NULL DEFAULT 'archive'"))
        assertTrue(sources.contains("ALTER TABLE messages ADD COLUMN cleanup_archived INTEGER NOT NULL DEFAULT 0"))
    }

    @Test
    fun archivedMessagesStayOutOfTrashAndComeBackClean() {
        assertTrue(FolderRows.TRASHED_SELECT.contains("m.cleanup_archived=0"))
        assertTrue(FolderRows.ARCHIVED_SELECT.contains("m.cleanup_archived=1"))
        assertTrue(FolderRows.TRASHED_WHERE.contains("cleanup_archived=0"))
        assertTrue(sources.contains("SELECT id FROM messages WHERE \${FolderRows.TRASHED_WHERE}"))
        assertTrue(sources.contains("UPDATE messages SET deleted_at=?,cleanup_archived=0 WHERE id=?"))
        assertTrue(sources.contains("UPDATE messages SET deleted_at=0,cleanup_archived=0"))
    }

    @Test
    fun cleanupIsOfferedForOneToOneChatsEvenWhenTheRecipientIsListed() {
        assertTrue(SenderCleanupPolicy.offeredFor(emptyList()))
        assertTrue(SenderCleanupPolicy.offeredFor(listOf("AUTHMSG")))
        assertTrue(SenderCleanupPolicy.offeredFor(listOf("+41791234567")))
        assertEquals(false, SenderCleanupPolicy.offeredFor(listOf("+41791234567", "+41797654321")))
    }

    @Test
    fun bothConversationListsUseTheSameCheck() {
        val root = File(System.getProperty("user.dir")).let { if (File(it, "src").exists()) it else File(it, "app") }
        for (path in listOf("ConversationsScreen.kt")) {
            val text = File(root, "src/main/java/com/redpantyhose/messages_minus/ui/$path").readText()
            assertTrue(path, text.contains("SenderCleanupPolicy.offeredFor(sheetConvo.members)"))
        }
    }

    @Test
    fun keepLastHandsEveryOlderMessageToTheChosenDestination() {
        val messages = (1L..8L).map { CleanupCandidate(it, it * 1000) }
        for (d in CleanupDestination.entries) {
            val rule = SenderCleanupRule(SenderCleanupMode.KEEP_LAST, keepCount = 3, destination = d)
            assertEquals(listOf(5L, 4L, 3L, 2L, 1L), SenderCleanupPolicy.toClean(rule, messages, now = 0L))
        }
        val repo = File(System.getProperty("user.dir")).let { if (File(it, "src").exists()) it else File(it, "app") }
            .resolve("src/main/java/com/redpantyhose/messages_minus/data/Repository.kt").readText()
        assertTrue(repo.contains("CleanupDestination.ARCHIVE -> trashMessagesBlocking(doomed, now, archived = true)"))
        assertTrue(repo.contains("CleanupDestination.TRASH -> trashMessagesBlocking(doomed, now, archived = false)"))
        assertTrue(repo.contains("CleanupDestination.DELETE -> deleteMessagesForeverBlocking(doomed)"))
    }

    @Test
    fun thePassCountsMembersTheWayTheSheetDoes() {
        // The sheet offers the rule when memberList() (blank addresses dropped)
        // has at most one entry; the pass must not skip that same chat.
        val repo = File(System.getProperty("user.dir")).let { if (File(it, "src").exists()) it else File(it, "app") }
            .resolve("src/main/java/com/redpantyhose/messages_minus/data/Repository.kt").readText()
        assertTrue(repo.contains("WHERE r.conversation_id=s.conversation_id AND TRIM(r.address)<>'')<=1"))
    }
}

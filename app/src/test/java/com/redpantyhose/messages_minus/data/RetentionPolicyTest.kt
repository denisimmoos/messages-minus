package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RetentionPolicyTest {

    private val day = 24L * 60 * 60 * 1000

    @Test
    fun defaultsToThirtyDays() {
        assertEquals(30, RetentionPolicy.DEFAULT_DAYS)
        assertEquals(30, RetentionPolicy.normalizedDays(0))
        assertEquals(30, RetentionPolicy.normalizedDays(-5))
    }

    @Test
    fun onlyAdvertisedOptionsSurvive() {
        RetentionPolicy.DAY_OPTIONS.forEach {
            assertEquals(it, RetentionPolicy.normalizedDays(it))
        }
        assertEquals(30, RetentionPolicy.normalizedDays(45))
    }

    @Test
    fun eachFolderKeepsItsOwnWindow() {
        assertEquals(7, RetentionPolicy.daysFor(RetentionBucket.TRASH, 7, 90))
        assertEquals(90, RetentionPolicy.daysFor(RetentionBucket.BLOCKED_SENDERS, 7, 90))
    }

    @Test
    fun eachBucketCutsOffAtItsOwnWindow() {
        val now = 1_700_000_000_000L
        assertEquals(
            now - 7 * day,
            RetentionPolicy.cutoffFor(RetentionBucket.TRASH, now, 7, 90)
        )
        assertEquals(
            now - 90 * day,
            RetentionPolicy.cutoffFor(RetentionBucket.BLOCKED_SENDERS, now, 7, 90)
        )
    }

    @Test
    fun cutoffIgnoresAnUnsupportedWindow() {
        val now = 1_700_000_000_000L
        assertEquals(
            RetentionPolicy.cutoffFor(RetentionBucket.TRASH, now, 999, 30),
            RetentionPolicy.cutoffFor(RetentionBucket.TRASH, now, 30, 30)
        )
    }

    @Test
    fun trashedThreadsAreAgedByWhenTheyWereTrashed() {
        val sql = RetentionPolicy.TRASHED_SQL
        assertTrue(sql.contains("deleted_at>0"))
        assertTrue(sql.contains("deleted_at<?"))
    }

    @Test
    fun blockedSendersAreAgedByWhenTheyWereBlockedNotByLastActivity() {
        val sql = RetentionPolicy.BLOCKED_CONVERSATION_SQL
        assertTrue(sql.contains("blocked=1"))
        assertTrue(sql.contains("blocked_at<?"))
        assertTrue("a blocked sender that keeps texting must still age out",
            !sql.contains("timestamp<?"))
        assertTrue("must not key off deleted_at, which is never set for a blocked sender",
            !sql.contains("deleted_at"))
    }

    @Test
    fun blockedSendersWithAnUnknownBlockDateAreLeftAlone() {
        // blocked_at defaults to 0, so a row that predates the column would
        // otherwise be purged the moment retention runs.
        assertTrue(RetentionPolicy.BLOCKED_CONVERSATION_SQL.contains("blocked_at>0"))
    }

    @Test
    fun aGroupIsNeverDeletedAsSpam() {
        assertTrue(
            RetentionPolicy.BLOCKED_CONVERSATION_SQL.contains(
                "id NOT IN (SELECT conversation_id FROM conversation_recipients GROUP BY conversation_id HAVING count(*)>1)"
            )
        )
    }

    @Test
    fun keywordBlockingIsGoneFromRetention() {
        assertEquals(listOf("TRASH", "BLOCKED_SENDERS"), RetentionBucket.entries.map { it.name })
    }

    @Test
    fun noPredicateUsesATableAlias() {
        listOf(
            RetentionPolicy.TRASHED_SQL,
            RetentionPolicy.BLOCKED_CONVERSATION_SQL
        ).forEach { sql ->
            assertTrue("\"$sql\" must not qualify columns: Android's SQLite rejects " +
                "DELETE FROM <table> <alias>", !Regex("\\b\\w+\\.").containsMatchIn(sql))
        }
    }

    @Test
    fun masterSwitchOffPurgesNothing() {
        assertTrue(
            RetentionPolicy.activeBuckets(
                enabled = false, trash = true, blockedSenders = true
            ).isEmpty()
        )
    }

    @Test
    fun everyBucketCanBeSelectedOnItsOwn() {
        val all = setOf(
            RetentionBucket.TRASH,
            RetentionBucket.BLOCKED_SENDERS
        )
        assertEquals(
            setOf(RetentionBucket.TRASH),
            RetentionPolicy.activeBuckets(true, trash = true, blockedSenders = false)
        )
        assertEquals(
            setOf(RetentionBucket.BLOCKED_SENDERS),
            RetentionPolicy.activeBuckets(true, trash = false, blockedSenders = true)
        )
        assertEquals(
            all,
            RetentionPolicy.activeBuckets(true, trash = true, blockedSenders = true)
        )
    }

    @Test
    fun nothingSelectedPurgesNothing() {
        assertTrue(
            RetentionPolicy.activeBuckets(
                enabled = true, trash = false, blockedSenders = false
            ).isEmpty()
        )
    }

    @Test
    fun eachBucketMapsToItsOwnPredicate() {
        assertEquals(RetentionPolicy.TRASHED_SQL, RetentionPolicy.sql(RetentionBucket.TRASH))
        assertEquals(
            RetentionPolicy.BLOCKED_CONVERSATION_SQL,
            RetentionPolicy.sql(RetentionBucket.BLOCKED_SENDERS)
        )
    }

    @Test
    fun everyDaysPickerOffersOnlyTheOptionsThatSurvive() {
        // A picker that offered 180 saved it, and the store read it back as 30.
        val ui = generateSequence(java.io.File("").absoluteFile) { it.parentFile }
            .map { java.io.File(it, "app/src/main/java/com/redpantyhose/messages_minus/ui") }
            .first { it.isDirectory }
        val literal = Regex("""listOf\(\s*7\s*,\s*30""")
        val hits = ui.walkTopDown().filter { it.isFile && literal.containsMatchIn(it.readText()) }.map { it.name }.toList()
        assertEquals(emptyList<String>(), hits)
        assertTrue(java.io.File(ui, "AdvancedSubScreens.kt").readText().contains("RetentionPolicy.DAY_OPTIONS.forEach"))
    }
}

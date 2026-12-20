package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SmsSyncPlanTest {

    @Test
    fun aSteadyStateSyncReadsNoBodies() {
        val ids = (1L..20_000L).toList()
        assertEquals(emptyList<Long>(), SmsSyncPlan.missing(ids, ids.toSet()))
    }

    @Test
    fun onlyNewRowsAreReadInFull() {
        assertEquals(listOf(4L, 7L), SmsSyncPlan.missing(listOf(1, 2, 4, 3, 7, 4), setOf(1, 2, 3)))
    }

    @Test
    fun draftsAndOutboxAreSkipped() {
        assertFalse(SmsSyncPlan.imports(android.provider.Telephony.Sms.MESSAGE_TYPE_DRAFT))
        assertFalse(SmsSyncPlan.imports(android.provider.Telephony.Sms.MESSAGE_TYPE_OUTBOX))
        assertTrue(SmsSyncPlan.imports(android.provider.Telephony.Sms.MESSAGE_TYPE_INBOX))
        assertTrue(SmsSyncPlan.imports(android.provider.Telephony.Sms.MESSAGE_TYPE_SENT))
    }

    @Test
    fun theSyncNoLongerReadsEveryBody() {
        val repo = generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app/src/main/java/com/redpantyhose/messages_minus/data/Repository.kt") }
            .first { it.isFile }.readText()
        val sync = repo.substring(repo.indexOf("fun syncFromSystem()"), repo.indexOf("val pending = byAddress"))
        assertTrue(sync.contains("SmsSyncPlan.missing(providerIds, existing)"))
        // The only BODY read is the one restricted to missing ids.
        assertEquals(1, Regex("""Telephony\.Sms\.BODY""").findAll(sync).count())
        assertTrue(sync.contains("_ID} IN ("))
    }

    @Test
    fun theSplitThreadHealOnlyRunsWhenSomethingWasFiled() {
        val repo = generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app/src/main/java/com/redpantyhose/messages_minus/data/Repository.kt") }
            .first { it.isFile }.readText()
        val call = repo.indexOf("mergeSplitConversations()\n")
        assertTrue(call > 0)
        assertTrue(repo.substring(call - 250, call).contains("if (changed || !settings.splitMergeDone)"))
        assertTrue(repo.contains("settings.splitMergeDone = false"))
    }
}

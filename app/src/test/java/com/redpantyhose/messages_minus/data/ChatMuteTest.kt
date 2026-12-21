package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ChatMuteTest {
    private val now = 1_766_000_000_000L
    private val hour = 60 * 60_000L
    private val sameDay: (Long, Long) -> Boolean = { a, b -> a / (24 * hour) == b / (24 * hour) }

    @Test
    fun aChatMutedForAnHourAlertsAgainAfterTheHour() {
        val until = ChatMute.until(ChatMute.Duration.HOUR, now)
        assertTrue(ChatMute.isMuted(until, now))
        assertTrue(ChatMute.isMuted(until, now + hour - 1))
        assertFalse(ChatMute.isMuted(until, now + hour))
    }

    @Test
    fun durationsMatchTheDialog() {
        assertEquals(now + 8 * hour, ChatMute.until(ChatMute.Duration.EIGHT_HOURS, now))
        assertEquals(now + 7 * 24 * hour, ChatMute.until(ChatMute.Duration.WEEK, now))
        assertEquals(ChatMute.ALWAYS, ChatMute.until(ChatMute.Duration.ALWAYS, now))
        assertTrue(ChatMute.isMuted(ChatMute.ALWAYS, Long.MAX_VALUE - 1))
        assertFalse(ChatMute.isMuted(ChatMute.OFF, now))
    }

    @Test
    fun labelSaysOffTimeDayOrAlways() {
        val dayStart = now - now % (24 * hour)
        assertEquals(ChatMute.Label.Off, ChatMute.label(ChatMute.OFF, now, sameDay))
        assertEquals(ChatMute.Label.Off, ChatMute.label(now - 1, now, sameDay))
        assertEquals(ChatMute.Label.Always, ChatMute.label(ChatMute.ALWAYS, now, sameDay))
        assertEquals(ChatMute.Label.UntilTime(dayStart + 20 * hour), ChatMute.label(dayStart + 20 * hour, dayStart + hour, sameDay))
        assertEquals(ChatMute.Label.UntilDay(dayStart + 30 * hour), ChatMute.label(dayStart + 30 * hour, dayStart + hour, sameDay))
    }

    @Test
    fun selectModeUnmutesOnlyWhenEverySelectedChatIsMuted() {
        val muted = now + hour
        assertEquals(ChatMute.BulkAction.UNMUTE, ChatMute.bulkAction(listOf(muted, ChatMute.ALWAYS), now))
        assertEquals(ChatMute.BulkAction.CHOOSE, ChatMute.bulkAction(listOf(muted, ChatMute.OFF), now))
        assertEquals(ChatMute.BulkAction.CHOOSE, ChatMute.bulkAction(listOf(now - 1), now))
        assertEquals(ChatMute.BulkAction.CHOOSE, ChatMute.bulkAction(emptyList(), now))
    }

    @Test
    fun theDialogPreselectsEightHoursOrTheClosestMatch() {
        assertEquals(ChatMute.Duration.EIGHT_HOURS, ChatMute.preselect(ChatMute.OFF, now))
        assertEquals(ChatMute.Duration.ALWAYS, ChatMute.preselect(ChatMute.ALWAYS, now))
        assertEquals(ChatMute.Duration.HOUR, ChatMute.preselect(now + 40 * 60_000L, now))
        assertEquals(ChatMute.Duration.WEEK, ChatMute.preselect(now + 5 * 24 * hour, now))
    }

    @Test
    fun backupsWithoutTheColumnRestoreUnmuted() {
        val required = setOf(
            "id", "address", "name", "snippet", "timestamp", "unread_count",
            "last_is_me", "archived", "pinned", "draft", "draft_date", "deleted_at"
        )
        val old = LegacyBackupSchema.conversationsQuery(required + "blocked")
            .removePrefix("SELECT ").substringBefore(" FROM").split(",")
        assertEquals("0", old[LegacyBackupSchema.MUTED_UNTIL_INDEX])
        val now = LegacyBackupSchema.conversationsQuery(required + "muted_until")
            .removePrefix("SELECT ").substringBefore(" FROM").split(",")
        assertEquals("muted_until", now[LegacyBackupSchema.MUTED_UNTIL_INDEX])
    }

    private fun source(path: String) = generateSequence(File("").absoluteFile) { it.parentFile }
        .map { File(it, "app/src/main/java/com/redpantyhose/messages_minus/$path") }
        .first { it.isFile }.readText()

    @Test
    fun theColumnExistsOnFreshInstallsAndAfterAnUpdate() {
        val db = source("data/Db.kt")
        assertTrue(DB_VERSION >= 41)
        val create = db.substringAfter("override fun onCreate(").substringBefore("override fun onUpgrade(")
        assertTrue(create.contains("muted_until INTEGER NOT NULL DEFAULT 0"))
        assertTrue(db.contains("ALTER TABLE conversations ADD COLUMN muted_until INTEGER NOT NULL DEFAULT 0"))
    }

    @Test
    fun aMutedChatPostsSilentlyAndWakesNobody() {
        val sms = source("sms/SmsSupport.kt")
        assertTrue(sms.contains(".setSilent(silentRepost || chatMuted)"))
        assertTrue(sms.contains("!chatMuted && shouldWake("))
    }
}

package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class ScheduledTimeTest {

    private val chicago = ZoneId.of("America/Chicago")
    private val kolkata = ZoneId.of("Asia/Kolkata")
    private val utc = ZoneOffset.UTC

    /** Material's DatePicker hands back midnight UTC of the tapped day. */
    private fun pickerValue(date: LocalDate): Long =
        date.atStartOfDay(utc).toInstant().toEpochMilli()

    // --- the reported bug: picking "today" produced yesterday ------------

    @Test
    fun pickerValueIsReadAsTheCalendarDayNotShiftedByTheZone() {
        assertEquals(
            LocalDate.of(2026, 9, 28),
            ScheduledTime.selectedDate(pickerValue(LocalDate.of(2026, 9, 28)))
        )
    }

    // --- what the pickers open on -----------------------------------------

    @Test
    fun thePickerOpensOnTheLocalDayInEveryZone() {
        // 2026-09-29T02:00Z is still the 28th in Chicago and already the 29th in Kolkata.
        val instant = LocalDate.of(2026, 9, 29).atTime(2, 0).toInstant(utc).toEpochMilli()
        assertEquals(pickerValue(LocalDate.of(2026, 9, 28)), ScheduledTime.pickerDay(instant, chicago))
        assertEquals(pickerValue(LocalDate.of(2026, 9, 29)), ScheduledTime.pickerDay(instant, kolkata))
    }

    @Test
    fun openingAndConfirmingUnchangedKeepsAFutureSchedule() {
        val scheduled = ScheduledTime.atTime(pickerValue(LocalDate.of(2026, 9, 28)), 16, 36, chicago)
        val start = ScheduledTime.timeOfDay(scheduled, chicago)
        assertEquals(
            scheduled,
            ScheduledTime.future(
                ScheduledTime.pickerDay(scheduled, chicago), start.hour, start.minute, scheduled - 1, chicago
            )
        )
    }

    // --- time-of-day -----------------------------------------------------

    @Test
    fun atTimeAppliesThePickedHourAndMinute() {
        val ts = ScheduledTime.atTime(pickerValue(LocalDate.of(2026, 9, 28)), 16, 36, chicago)
        val local = java.time.Instant.ofEpochMilli(ts).atZone(chicago)
        assertEquals(LocalDate.of(2026, 9, 28), local.toLocalDate())
        assertEquals(16, local.hour)
        assertEquals(36, local.minute)
        assertEquals(0, local.second)
    }

    @Test
    fun atTimeIsNotTheUtcMidnightThePickerReturned() {
        val picked = pickerValue(LocalDate.of(2026, 9, 28))
        assertTrue(ScheduledTime.atTime(picked, 9, 0, chicago) != picked)
    }

    @Test
    fun outOfRangeTimePartsAreClamped() {
        val ts = ScheduledTime.atTime(pickerValue(LocalDate.of(2026, 9, 28)), 99, 99, chicago)
        val local = java.time.Instant.ofEpochMilli(ts).atZone(chicago)
        assertEquals(23, local.hour)
        assertEquals(59, local.minute)
    }

    // --- only the future can be scheduled --------------------------------

    @Test
    fun everyMinuteOfTodayIsTakenOnlyWhileItIsAhead() {
        val today = pickerValue(LocalDate.of(2026, 9, 28))
        for (zone in listOf(chicago, kolkata)) {
            val now = ScheduledTime.atTime(today, 15, 36, zone)
            for (hour in 0..23) for (minute in 0..59) {
                val ahead = hour * 60 + minute > 15 * 60 + 36
                val expected = if (ahead) ScheduledTime.atTime(today, hour, minute, zone) else null
                assertEquals("$hour:$minute", expected, ScheduledTime.future(today, hour, minute, now, zone))
            }
        }
    }

    @Test
    fun anyTimeOnALaterDayIsTaken() {
        val now = ScheduledTime.atTime(pickerValue(LocalDate.of(2026, 9, 28)), 23, 59, chicago)
        assertNotNull(ScheduledTime.future(pickerValue(LocalDate.of(2026, 9, 29)), 0, 0, now, chicago))
    }

    @Test
    fun aNewScheduleOpensFiveMinutesFromNowEvenPastMidnight() {
        val today = pickerValue(LocalDate.of(2026, 9, 28))
        fun opensOn(hour: Int, minute: Int): Pair<Long, String> {
            val start = ScheduledTime.suggested(ScheduledTime.atTime(today, hour, minute, chicago))
            return ScheduledTime.pickerDay(start, chicago) to ScheduledTime.timeOfDay(start, chicago).toString()
        }
        assertEquals(today to "15:41", opensOn(15, 36))
        assertEquals(pickerValue(LocalDate.of(2026, 9, 29)) to "00:03", opensOn(23, 58))
    }

    @Test
    fun todayIsNoLongerOfferedInItsLastMinute() {
        val today = pickerValue(LocalDate.of(2026, 9, 28))
        val lastMinute = ScheduledTime.atTime(today, 23, 59, chicago) + 5_000L
        val before = lastMinute - 60_000L
        assertEquals(today, ScheduledTime.pickerDay(ScheduledTime.earliest(before), chicago))
        assertEquals(
            pickerValue(LocalDate.of(2026, 9, 29)),
            ScheduledTime.pickerDay(ScheduledTime.earliest(lastMinute), chicago)
        )
    }
}

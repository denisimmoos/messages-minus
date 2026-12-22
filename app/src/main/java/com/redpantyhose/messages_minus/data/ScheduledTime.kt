package com.redpantyhose.messages_minus.data

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Turning the Material date/time pickers into the instant a scheduled message
 * should fire at.
 *
 * Material's `DatePicker` works in UTC: `selectedDateMillis` is midnight **UTC**
 * of the day the user tapped. Reading that as a local instant shifts the date by
 * a day for anyone west of Greenwich, so picking "today" produced yesterday.
 */
object ScheduledTime {

    /** The calendar day the user tapped, read out of the picker's UTC stamp. */
    fun selectedDate(selectedDateMillis: Long): LocalDate =
        Instant.ofEpochMilli(selectedDateMillis).atZone(ZoneOffset.UTC).toLocalDate()

    /** The picker's stamp for the local day [timestamp] falls on. */
    fun pickerDay(timestamp: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()
            .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    /** The local clock time the time picker opens on. */
    fun timeOfDay(timestamp: Long, zone: ZoneId = ZoneId.systemDefault()): LocalTime =
        Instant.ofEpochMilli(timestamp).atZone(zone).toLocalTime()

    /** The instant at [hour]:[minute] on the day [selectedDateMillis] represents. */
    fun atTime(
        selectedDateMillis: Long,
        hour: Int,
        minute: Int,
        zone: ZoneId = ZoneId.systemDefault()
    ): Long = selectedDate(selectedDateMillis)
        .atTime(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        .atZone(zone)
        .toInstant()
        .toEpochMilli()

    /**
     * A send time the scheduler will accept. Picking a time that has already
     * passed today is clamped forward, because the repository rejects a
     * non-future timestamp outright.
     */
    fun resolve(
        selectedDateMillis: Long,
        hour: Int,
        minute: Int,
        zone: ZoneId = ZoneId.systemDefault(),
        now: Long = System.currentTimeMillis()
    ): Long {
        val chosen = atTime(selectedDateMillis, hour, minute, zone)
        if (chosen > now) return chosen
        val tomorrow = selectedDate(selectedDateMillis)
            .plusDays(1)
            .atTime(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        return maxOf(tomorrow, now + 1_000L)
    }
}

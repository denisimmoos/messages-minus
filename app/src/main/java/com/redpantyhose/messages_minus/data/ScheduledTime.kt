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

    /** What a new schedule opens on: five minutes from now, on the next day when that is past midnight. */
    fun suggested(now: Long): Long = now + 5 * MINUTE

    /** The first time the clock can still name in the future: the next full minute. */
    fun earliest(now: Long): Long = (now / MINUTE + 1) * MINUTE

    /** The chosen time, or null once it has passed: only the future can be scheduled. */
    fun future(
        selectedDateMillis: Long,
        hour: Int,
        minute: Int,
        now: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): Long? = atTime(selectedDateMillis, hour, minute, zone).takeIf { it > now }

    private const val MINUTE = 60_000L
}

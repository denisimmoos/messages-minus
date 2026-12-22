package com.redpantyhose.messages_minus.ui

import com.redpantyhose.messages_minus.data.CalendarSystem
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The calendar choice (#363). ICU itself cannot run off-device, so these tests
 * pin the decisions — which calendar a language gets, which calendar reaches
 * the renderer, how the resolved pattern is cleaned — while the rendering
 * itself is checked on-device by scripts/test-calendar.sh.
 */
class CalendarDatesTest {

    private val fa = Locale.forLanguageTag("fa-IR")
    private val ar = Locale.forLanguageTag("ar-EG")
    private val en = Locale.ENGLISH
    private val TS = 1_793_016_000_000L // 2026-10-26T12:00Z

    @Test
    fun persianPhonesDefaultToJalali() {
        assertEquals(CalendarSystem.PERSIAN, CalendarSystem.forLanguage(fa))
    }

    @Test
    fun arabicPhonesDefaultToHijri() {
        assertEquals(CalendarSystem.HIJRI_UMALQURA, CalendarSystem.forLanguage(ar))
    }

    @Test
    fun otherLanguagesDefaultToGregorian() {
        for (tag in listOf("en-US", "de-DE", "ja-JP", "tr-TR", "hi-IN", "pt-BR")) {
            assertEquals(tag, CalendarSystem.GREGORIAN, CalendarSystem.forLanguage(Locale.forLanguageTag(tag)))
        }
    }

    /** Only Gregorian may use the off-device-tested java.time path; every other
     *  calendar must name the ICU keyword that renders it. */
    @Test
    fun everyNonGregorianCalendarNamesItsIcuKeyword() {
        assertNull(CalendarSystem.GREGORIAN.icuKeyword)
        for (system in CalendarSystem.entries - CalendarSystem.GREGORIAN) {
            assertTrue("${system.name} has no ICU keyword", !system.icuKeyword.isNullOrBlank())
        }
        val keywords = CalendarSystem.entries.mapNotNull { it.icuKeyword }
        assertEquals("two calendars share an ICU keyword", keywords.size, keywords.toSet().size)
    }

    @Test
    fun formattingPassesTheResolvedCalendarToTheRenderer() {
        val seen = mutableListOf<CalendarSystem>()
        val recorder = DateRenderer { _, calendar, _, _, _ -> seen += calendar; "" }
        formatDate(0L, DateStyle.Day, CalendarSystem.PERSIAN, en, ZoneId.of("UTC"), recorder)
        formatDate(0L, DateStyle.Day, CalendarSystem.GREGORIAN, en, ZoneId.of("UTC"), recorder)
        assertEquals(
            listOf(CalendarSystem.PERSIAN, CalendarSystem.GREGORIAN),
            seen
        )
    }

    @Test
    fun formattingHandsTheSkeletonAndZoneThrough() {
        var style: DateStyle? = null
        var zone: ZoneId? = null
        val recorder = DateRenderer { s, _, _, _, z -> style = s; zone = z; "" }
        val tokyo = ZoneId.of("Asia/Tokyo")
        formatDate(0L, DateStyle.DayWithFullWeekdayAndYear, CalendarSystem.HIJRI_UMALQURA, en, tokyo, recorder)
        assertEquals(DateStyle.DayWithFullWeekdayAndYear, style)
        assertEquals(tokyo, zone)
    }

    /** CLDR appends an era to every non-Gregorian date; the app drops it. */
    @Test
    fun theEraSuffixIsStrippedFromResolvedPatterns() {
        assertEquals("MMM d, y", stripEra("MMM d, y G"))
        assertEquals("d MMMM y", stripEra("d MMMM y G"))
        assertEquals("EEEE, d MMMM y", stripEra("EEEE, d MMMM y G"))
        assertEquals("MMM d", stripEra("MMM d"))
        assertEquals("d MMM y", stripEra("d MMM y"))
    }

    @Test
    fun quotedTextIsNotMistakenForAnEra() {
        assertEquals("MMM d 'G'", stripEra("MMM d 'G'"))
        assertEquals("MMM d, y", stripEra("MMM d, y G"))
    }

    private val companionRenderer = DateRenderer { _, _, ts, locale, zone ->
        java.time.format.DateTimeFormatter.ofPattern("MMM d, y", locale)
            .withZone(zone)
            .format(java.time.Instant.ofEpochMilli(ts))
    }

    /** #363: the details dialog names the Gregorian reading only when the dates
     *  it shows are in another calendar. */
    @Test
    fun gregorianCompanionIsSkippedWhenDatesAlreadyRenderGregorian() {
        assertNull(gregorianCompanion(TS, CalendarSystem.GREGORIAN, en, ZoneOffset.UTC, companionRenderer))
    }

    @Test
    fun gregorianCompanionAppearsWhenAnotherCalendarRenders() {
        assertEquals(
            "Oct 26, 2026",
            gregorianCompanion(TS, CalendarSystem.PERSIAN, en, ZoneOffset.UTC, companionRenderer)
        )
    }

    /** The clock reads the same in every calendar, so the companion is date-only. */
    @Test
    fun gregorianCompanionOmitsTheClock() {
        val text = gregorianCompanion(TS, CalendarSystem.HIJRI_UMALQURA, en, ZoneOffset.UTC, companionRenderer)!!
        assertFalse(text.contains(":"))
    }

    @Test
    fun gregorianCompanionAsksForTheGregorianDayAndTheCallersZone() {
        var style: DateStyle? = null
        var seen: CalendarSystem? = null
        var zone: ZoneId? = null
        val recorder = DateRenderer { s, calendar, _, _, z ->
            style = s
            seen = calendar
            zone = z
            "converted"
        }
        val tokyo = ZoneId.of("Asia/Tokyo")
        assertEquals(
            "converted",
            gregorianCompanion(TS, CalendarSystem.PERSIAN, en, tokyo, recorder)
        )
        assertEquals(DateStyle.DayWithYear, style)
        assertEquals(CalendarSystem.GREGORIAN, seen)
        assertEquals(tokyo, zone)
    }
}

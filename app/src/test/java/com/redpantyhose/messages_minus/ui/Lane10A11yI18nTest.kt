package com.redpantyhose.messages_minus.ui

import androidx.compose.ui.unit.dp
import com.redpantyhose.messages_minus.data.SettingsStore
import com.redpantyhose.messages_minus.diagnostics.resolvedBackgroundHex
import com.redpantyhose.messages_minus.ui.theme.reduceMotionFromScale
import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Lane 10 (accessibility & i18n) regressions: per-locale time formatters,
 * system reduce-motion, diagnostics colours, grapheme initials and touch
 * targets. Text size follows Android's font size alone.
 * Plural-category parity itself is covered by TranslationParityTest.
 */
class Lane10A11yI18nTest {

    @After
    fun clearCaches() {
        clearDateFormatterCache()
    }

    // --- TimeFormat: no stale top-level locale formatters ------------------

    @Test
    fun timeOnlyFormatterIsCachedPerLocale() {
        clearTimeFormatterCache()
        val resolver = SkeletonResolver { locale, skeleton ->
            when (locale.language) {
                "fr" -> if (skeleton == "HHmm") "HH'h'mm" else "h:mm a"
                else -> if (skeleton == "HHmm") "HH:mm" else "h:mm a"
            }
        }
        val french = timeOnlyFormatter(true, Locale.FRENCH, resolver)
        val english = timeOnlyFormatter(true, Locale.ENGLISH, resolver)
        assertNotEquals(french, english)
        // Same locale + skeleton returns the cached instance; a language
        // change therefore cannot keep formatting in the old language.
        assertSame(french, timeOnlyFormatter(true, Locale.FRENCH, resolver))
        assertSame(english, timeOnlyFormatter(true, Locale.ENGLISH, resolver))
        clearTimeFormatterCache()
        assertNotEquals(french, timeOnlyFormatter(true, Locale.FRENCH, resolver))
    }

    @Test
    fun timeOnlyFormatterFallsBackToTheLiteralPatternWhenTheResolverHasNone() {
        clearTimeFormatterCache()
        val at = ZonedDateTime.of(2026, 1, 1, 13, 5, 0, 0, ZoneId.of("UTC"))
        val formatter = timeOnlyFormatter(true, Locale.US, SkeletonResolver { _, _ -> "" })
        assertEquals("13:05", formatter.format(at))
    }

    @Test
    fun timeSkeletonStripsSeparatorsButKeepsTheClockChoice() {
        assertEquals("HHmm", timeSkeleton(true))
        assertEquals("hmma", timeSkeleton(false))
        assertEquals("HH:mm", timePattern(true))
        assertEquals("h:mm a", timePattern(false))
    }

    @Test
    fun timeFormatSourceHasNoStaleTopLevelLocaleFormatters() {
        val src = mainFile("java/com/redpantyhose/messages_minus/ui/TimeFormat.kt").readText()
        assertFalse(src.contains("private val timeFormat12"))
        assertFalse(src.contains("private val timeFormat24"))
        assertTrue(src.contains("timeCache"))
        assertTrue(src.contains("toLanguageTag()"))
    }

    // --- Reduce motion follows Android's "Remove animations" switch ---------

    @Test
    fun reduceMotionFollowsTheSystemAnimatorScaleOnly() {
        assertTrue(reduceMotionFromScale(0f))
        assertFalse(reduceMotionFromScale(1f))
        assertFalse(reduceMotionFromScale(0.5f))
    }

    // --- Diagnostics: resolved colours ---------------------------------------

    @Test
    fun diagnosticsResolvedBackgroundMatchesTheTheme() {
        assertEquals(
            "#F8F9FC",
            resolvedBackgroundHex(SettingsStore.THEME_LIGHT, systemIsDark = false)
        )
        assertEquals(
            "#131314",
            resolvedBackgroundHex(SettingsStore.THEME_DARK, systemIsDark = true)
        )
    }

    // --- Avatar initials: grapheme clusters, locale uppercase ---------------

    @Test
    fun initialsKeepCombiningMarksWhole() {
        assertEquals("E\u0301", BidiText.initials("e\u0301lise", Locale.ENGLISH))
    }

    @Test
    fun initialsUppercaseInTheGivenLocale() {
        assertEquals("\u0130", BidiText.initials("istanbul", Locale.forLanguageTag("tr")))
        assertEquals("I", BidiText.initials("istanbul", Locale.ENGLISH))
    }

    @Test
    fun initialsSkipEmojiAndFlagsToTheFirstLetter() {
        assertEquals("S", BidiText.initials("\uD83D\uDE00sam", Locale.ENGLISH))
        assertEquals("R", BidiText.initials("\uD83C\uDDE6\uD83C\uDDF3raj", Locale.ENGLISH))
    }

    @Test
    fun initialsKeepAnEmojiOnlyNameAsOneWholeGrapheme() {
        val grin = "\uD83D\uDE00"
        assertEquals(grin, BidiText.initials(grin + grin, Locale.ENGLISH))
    }

    @Test
    fun initialsHandleSupplementaryPlaneLetters() {
        // Deseret capital letter: one code point, two UTF-16 chars.
        val deseret = "\uD801\uDC00abc"
        assertEquals("\uD801\uDC00", BidiText.initials(deseret, Locale.ENGLISH))
    }

    @Test
    fun initialsAreNullForBlankNames() {
        assertNull(BidiText.initials(null))
        assertNull(BidiText.initials("  "))
        assertEquals("A", BidiText.initials("alice", Locale.ENGLISH))
    }

    // --- Touch targets -------------------------------------------------------

    @Test
    fun touchTargetsHaveA48dpFloor() {
        assertEquals(48.dp, A11y.touchTarget(32.dp))
        assertEquals(64.dp, A11y.touchTarget(64.dp))
    }

    // --- Widget text follows the system font size -----------------------------

    @Test
    fun widgetTextUsesPlainSpWhichFollowsTheSystemScale() {
        val ui = mainFile("java/com/redpantyhose/messages_minus/widget/WidgetUi.kt").readText()
        val unread = mainFile("java/com/redpantyhose/messages_minus/widget/UnreadWidget.kt").readText()
        assertFalse(ui.contains("scaledSp") || unread.contains("scaledSp"))
        assertTrue(ui.contains("fontSize = 13.sp"))
        assertTrue(unread.contains("fontSize = 15.sp"))
        assertTrue(unread.contains("R.plurals.widget_unread_content_description"))
    }

    private fun mainFile(path: String): File {
        var dir: File? = File("").absoluteFile
        while (dir != null && !File(dir, "app/src/main").isDirectory) dir = dir.parentFile
        return File(dir ?: error("app/src/main not found"), "src/main/$path")
            .takeIf { it.isFile }
            ?: File(dir!!, "app/src/main/$path")
    }
}

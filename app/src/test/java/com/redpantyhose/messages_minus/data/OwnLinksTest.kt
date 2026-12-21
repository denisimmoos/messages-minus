package com.redpantyhose.messages_minus.data

import com.redpantyhose.messages_minus.ui.OtpDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** #32: an own pattern that opens its match as a link. */
class OwnLinksTest {

    private fun own(vararg p: OwnPattern) = CopyConfig(own = p.toList())

    @Test
    fun matchFillsTheWholeMatch() {
        assertEquals(
            "https://tickets.example.com/TICKET-4821",
            OwnLinks.sample("Your ticket TICKET-4821 was updated.", "TICKET-\\d+", "https://tickets.example.com/{match}")
        )
    }

    @Test
    fun numberedPlaceholdersFillTheirBracket() {
        assertEquals(
            "https://x.ch/view?n=4821&k=INC",
            OwnLinks.sample("see INC-4821", "(INC)-(\\d+)", "https://x.ch/view?n={2}&k={1}")
        )
    }

    @Test
    fun theInsertedTextIsEncoded() {
        assertEquals(
            "https://x.ch/a%20b%26c%2Fd",
            OwnLinks.sample("ref: a b&c/d.", "ref: ([^.]+)", "https://x.ch/{1}")
        )
    }

    @Test
    fun noMatchOpensNothing() {
        assertNull(OwnLinks.sample("nothing here", "TICKET-\\d+", "https://x.ch/{match}"))
    }

    @Test
    fun onlyWebAddressesWithATypedHost() {
        val re = "TICKET-(\\d+)"
        assertNull(OwnLinks.problemOf("https://tickets.example.com/{match}", re))
        assertNull(OwnLinks.problemOf("http://intranet/inc?id={1}", re))
        assertNull(OwnLinks.problemOf("HTTPS://x.ch/{1}", re))
        for (bad in listOf("tickets.example.com/{1}", "tel:{1}", "intent://x", "javascript:alert(1)", "file:///sdcard/{1}", "https://", "https://x.ch/a b"))
            assertEquals(bad, OwnLinks.Problem.NOT_WEB, OwnLinks.problemOf(bad, re))
        for (bad in listOf("https://{1}.example.com/", "https://{match}/", "https://evil.ch@{1}/"))
            assertEquals(bad, OwnLinks.Problem.HOST_FROM_TEXT, OwnLinks.problemOf(bad, re))
        assertEquals(OwnLinks.Problem.NOT_WEB, OwnLinks.problemOf("https://x.ch/" + "a".repeat(OwnLinks.MAX_LENGTH), re))
    }

    @Test
    fun aBracketThePatternLacksIsRefused() {
        assertEquals(OwnLinks.Problem.MISSING_GROUP, OwnLinks.problemOf("https://x.ch/{2}", "TICKET-(\\d+)"))
        assertEquals(2, OwnLinks.missingGroup("https://x.ch/{1}/{2}", "TICKET-(\\d+)"))
        assertEquals(1, OwnLinks.missingGroup("https://x.ch/{1}", "TICKET-\\d+"))
        assertNull(OwnLinks.missingGroup("https://x.ch/{match}", "TICKET-\\d+"))
        assertEquals(Int.MAX_VALUE, OwnLinks.missingGroup("https://x.ch/{99999999999}", "(a)"))
    }

    @Test
    fun normalizeTrimsEmptiesAndLowersTheScheme() {
        assertNull(OwnLinks.normalize("   "))
        assertNull(OwnLinks.normalize(null))
        assertEquals("https://X.ch/{1}", OwnLinks.normalize("  HTTPS://X.ch/{1} "))
        assertEquals("x.ch/{1}", OwnLinks.shown("https://x.ch/{1}"))
    }

    @Test
    fun aLinkPatternUnderlinesTheWholeMatchAndIsNotCopied() {
        val config = own(OwnPattern(1, "Incident", "INC(\\d+)", link = "https://itsm.example.com/{1}"))
        val body = "Your verification code is in INC123456"
        val found = CopyPatterns.ownMatches(body, config.ownCompiled)
        assertEquals(listOf(OwnMatch(29..37, "https://itsm.example.com/123456")), found)
        // The built-in code rules never take "123456" out of it, and nothing is copied.
        assertEquals(emptyList<IntRange>(), OtpDetector.findRanges(body, "CH", config))
    }

    @Test
    fun overlappingOwnPatternsKeepTheLongerMatchThenTheHigherOne() {
        val body = "INC123456 and 777"
        val config = own(
            OwnPattern(1, "digits", "\\d+"),
            OwnPattern(2, "incident", "INC\\d+", link = "https://x.ch/{match}"),
            OwnPattern(3, "sevens", "7+", link = "https://y.ch/{match}"),
        )
        val found = CopyPatterns.ownMatches(body, config.ownCompiled)
        assertEquals(
            listOf(OwnMatch(14..16, null), OwnMatch(0..8, "https://x.ch/INC123456")),
            found
        )
    }

    @Test
    fun aBrokenLinkFallsBackToCopying() {
        val config = own(OwnPattern(1, "t", "T-(\\d+)", link = "https://{1}.evil.ch/"))
        assertEquals(listOf(OwnMatch(2..5, null)), CopyPatterns.ownMatches("T-4821", config.ownCompiled))
    }

    private fun source(path: String) = generateSequence(File("").absoluteFile) { it.parentFile }
        .map { File(it, "app/src/main/java/com/redpantyhose/messages_minus/$path") }
        .first { it.isFile }.readText()

    @Test
    fun theLinkColumnExistsOnFreshInstallsAfterAnUpdateAndInRestores() {
        assertTrue(DB_VERSION >= 43)
        val db = source("data/Db.kt")
        assertTrue(db.contains("link TEXT)"))
        assertTrue(db.contains("if (oldVersion < 43 && !hasColumn(db, \"copy_patterns\", \"link\"))"))
        assertTrue(db.contains("ALTER TABLE copy_patterns ADD COLUMN link TEXT"))
        val repo = source("data/Repository.kt")
        assertTrue(repo.contains("backupHasColumn(backup, \"copy_patterns\", \"link\")"))
        assertTrue(repo.contains("OwnLinks.problemOf(it, regex) == null"))
    }

    @Test
    fun spacesAtTheEndsOfALinkMatchAreNotUnderlined() {
        val config = own(OwnPattern(1, "inc", "INC\\d+\\s", link = "https://x.ch/{match}"))
        assertEquals(
            listOf(OwnMatch(0..9, "https://x.ch/INC4151865%20")),
            CopyPatterns.ownMatches("INC4151865 3CLogic", config.ownCompiled)
        )
    }

    @Test
    fun aLinkMatchIsPaintedInItsOwnColour() {
        val chat = source("ui/ChatScreen.kt")
        assertTrue(chat.contains("styles = TextLinkStyles(SpanStyle(color = ownLinkColor, textDecoration = TextDecoration.Underline))"))
        assertTrue(chat.contains("val ownLinkColor = MaterialTheme.colorScheme.error"))
    }

    @Test
    fun denisIncidentTextsUnderlineTheWholeNumber() {
        val config = own(OwnPattern(1, "inc", "(INC\\d+)", link = "https://x.ch/{1}"))
        val texts = mapOf(
            "INC3889729; Hafas; Echtzeitdaten werden seit 11:18 Uhr wieder angezeigt" to OwnMatch(0..9, "https://x.ch/INC3889729"),
            "Telefonie für SBB Agenten beeinträchtigt; INC4151865" to OwnMatch(42..51, "https://x.ch/INC4151865"),
            "INC4151865 3CLogic CCaaS; Beginn Major 15:35 Uhr" to OwnMatch(0..9, "https://x.ch/INC4151865"),
        )
        for ((body, expected) in texts) {
            assertEquals(body, listOf(expected), CopyPatterns.ownMatches(body, config.ownCompiled))
            assertEquals(body, emptyList<IntRange>(), OtpDetector.findRanges(body, "CH", config))
        }
    }

    @Test
    fun invisibleCharactersInsideAMatchAreSkipped() {
        val config = own(OwnPattern(1, "inc", "(INC\\d+)", link = "https://test.ch/{1}"))
        val body = "beeinträchtigt; INC\u200B4151\u00AD865"
        assertEquals(
            listOf(OwnMatch(16..27, "https://test.ch/INC4151865")),
            CopyPatterns.ownMatches(body, config.ownCompiled)
        )
        assertEquals(emptyList<IntRange>(), OtpDetector.findRanges(body, "CH", config))
        assertEquals(listOf(16..27), CopyPatterns.ranges(body, Regex("INC\\d+")))
    }

    @Test
    fun controlCharactersFromTheGatewayAreSkippedButLineBreaksStay() {
        val config = own(OwnPattern(1, "inc", "(INC\\d+)", link = "https://test.ch/{1}"))
        val body = "beeinträchtigt; INC\u00004151865"
        assertEquals(
            listOf(OwnMatch(16..26, "https://test.ch/INC4151865")),
            CopyPatterns.ownMatches(body, config.ownCompiled)
        )
        assertEquals(emptyList<IntRange>(), OtpDetector.findRanges(body, "CH", config))
        assertEquals(listOf(0..2), CopyPatterns.ranges("a\nb c", Regex("a\\sb")))
    }

    @Test
    fun aSpaceTheKeyboardLeftAtTheEndOfTheRegexIsDropped() {
        // Phone test: "(INC\\d+) " only matched when a space followed the number.
        assertEquals("(INC\\d+)", CopyPatterns.clean("(INC\\d+) "))
        assertEquals("a\\s", CopyPatterns.clean(" a\\s\n"))
        val config = own(OwnPattern(1, "inc", CopyPatterns.clean("(INC\\d+) "), link = "https://test.ch/{1}"))
        assertEquals(
            listOf(OwnMatch(24..33, "https://test.ch/INC3889729")),
            CopyPatterns.ownMatches("werden nicht angezeigt: INC3889729", config.ownCompiled)
        )
        val repo = source("data/Repository.kt")
        assertEquals(2, Regex("""val regex = CopyPatterns.clean\(typed\)""").findAll(repo).count())
    }
}

package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** #3: own patterns, their limit and validation, and the copy_patterns table. */
class CopyPatternsTest {

    @Test
    fun atMostFiftyOwnPatterns() {
        assertTrue(CopyPatterns.canAdd(0))
        assertTrue(CopyPatterns.canAdd(49))
        assertFalse(CopyPatterns.canAdd(50))
    }

    @Test
    fun badPatternsAreRefusedWhileTyping() {
        assertEquals(CopyPatterns.Problem.EMPTY, CopyPatterns.problemOf(" "))
        assertEquals(CopyPatterns.Problem.INVALID, CopyPatterns.problemOf("code:(\\d{4"))
        assertEquals(CopyPatterns.Problem.MATCHES_EMPTY, CopyPatterns.problemOf("\\d*"))
        assertNull(CopyPatterns.problemOf("code:\\s*(\\d{4,8})"))
    }

    @Test
    fun theBracketedPartIsWhatGetsCopied() {
        assertEquals("4821", CopyPatterns.sample("code: 4821", "code:\\s*(\\d{4,8})"))
        assertEquals("123456", CopyPatterns.sample("your 123456 here", "\\d{6}"))
        assertEquals("A1B2C3", CopyPatterns.sample("Use A1B2C3", "[A-Z0-9]{6}"))
        assertNull(CopyPatterns.sample("nothing here", "\\d{6}"))
    }

    @Test
    fun aPatternThatRunsTooLongIsSkipped() {
        val evil = Regex("(a+)+b")
        val text = "a".repeat(40) + "c"
        val started = System.nanoTime()
        assertEquals(emptyList<IntRange>(), CopyPatterns.ranges(text, evil))
        assertTrue((System.nanoTime() - started) < 5_000_000_000L)
    }

    @Test
    fun aRepeatInsideARepeatIsRefused() {
        // Android's regex engine copies the text first, so the step budget
        // above never fires on a phone: these shapes must not get saved.
        for (bad in listOf("(a+)+b", "(\\w*\\s?)*x", "((ab)*c)+", "(x|y+){2,}", "(?:\\d+-)*z", "([a-z]+)*\\d"))
            assertEquals(bad, CopyPatterns.Problem.TOO_SLOW, CopyPatterns.problemOf(bad))
        for (ok in listOf("code:\\s*(\\d{4,8})", "(\\d{3})-(\\d{3})", "[(+)]+\\d", "(ab){2,5}", "(a+)b+", "\\(a+\\)+", "\\Q(a+)+\\E", "(?:TAN|PIN):\\s?(\\d+)"))
            assertNull(ok, CopyPatterns.problemOf(ok))
        assertNull(CopyPatterns.sample("aaaa", "(a+)+"))
    }

    @Test
    fun aRestoredOrOldNestedRepeatIsNotUsed() {
        val config = CopyConfig(own = listOf(OwnPattern(1, "old", "(a+)+b"), OwnPattern(2, "fine", "TAN:(\\d{6})")))
        assertEquals(listOf("TAN:(\\d{6})"), config.ownCompiled.map { it.regex.pattern })
    }

    @Test
    fun onlyTheStartOfALongTextIsRead() {
        val text = "x".repeat(CopyPatterns.MAX_TEXT) + " 123456"
        assertEquals(emptyList<IntRange>(), CopyPatterns.ranges(text, Regex("\\d{6}")))
    }

    @Test
    fun aRestoreChecksAndRepublishesThePatterns() {
        val repo = generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app/src/main/java/com/redpantyhose/messages_minus/data/Repository.kt") }
            .first { it.isFile }.readText()
        assertTrue(repo.contains("if (CopyPatterns.problemOf(regex) != null || !known.add(regex)) continue"))
        assertFalse(Regex("""\n\s+copyConfigLoaded = false""").containsMatchIn(repo))
        // The two restore paths, plus refreshCopySettings, which reads and
        // publishes on the db thread so quick switch taps stay in order.
        assertEquals(3, Regex("""publishCopySettings\(readCopyPatterns\(\)\)""").findAll(repo).count())
    }

    @Test
    fun aDisabledOrBrokenOwnPatternIsNotUsed() {
        val config = CopyConfig(
            own = listOf(
                OwnPattern(1, "on", "TAN:(\\d{6})"),
                OwnPattern(2, "off", "\\d{3}", enabled = false),
                OwnPattern(3, "broken", "(\\d"),
            )
        )
        assertEquals(listOf("TAN:(\\d{6})"), config.ownCompiled.map { it.regex.pattern })
    }

    @Test
    fun ruleKeysRoundTrip() {
        for (rule in OtpRule.entries) assertEquals(rule, OtpRule.fromKey(rule.key))
        assertNull(OtpRule.fromKey("gone"))
    }

    private val db = generateSequence(File("").absoluteFile) { it.parentFile }
        .map { File(it, "app/src/main/java/com/redpantyhose/messages_minus/data/Db.kt") }
        .first { it.isFile }.readText()

    @Test
    fun theTableExistsOnFreshInstallsAndAfterAnUpdate() {
        assertTrue(DB_VERSION >= 40)
        val create = db.substringAfter("override fun onCreate(").substringBefore("override fun onUpgrade(")
        assertTrue(create.contains("createCopyPatterns(db)"))
        assertTrue(db.contains("if (oldVersion < 40) createCopyPatterns(db)"))
        assertTrue(db.contains("CREATE TABLE IF NOT EXISTS copy_patterns("))
    }
}

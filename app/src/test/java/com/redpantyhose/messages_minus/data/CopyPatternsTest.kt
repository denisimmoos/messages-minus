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
    fun aDisabledOrBrokenOwnPatternIsNotUsed() {
        val config = CopyConfig(
            own = listOf(
                OwnPattern(1, "on", "TAN:(\\d{6})"),
                OwnPattern(2, "off", "\\d{3}", enabled = false),
                OwnPattern(3, "broken", "(\\d"),
            )
        )
        assertEquals(listOf("TAN:(\\d{6})"), config.ownRegexes.map { it.pattern })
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
        assertEquals(40, DB_VERSION)
        val create = db.substringAfter("override fun onCreate(").substringBefore("override fun onUpgrade(")
        assertTrue(create.contains("createCopyPatterns(db)"))
        assertTrue(db.contains("if (oldVersion < 40) createCopyPatterns(db)"))
        assertTrue(db.contains("CREATE TABLE IF NOT EXISTS copy_patterns("))
    }
}

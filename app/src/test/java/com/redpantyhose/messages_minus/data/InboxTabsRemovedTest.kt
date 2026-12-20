package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** v39 drops the inbox tabs: their rules table goes, the stored tab is blanked. */
class InboxTabsRemovedTest {

    private fun main(path: String) = generateSequence(File("").absoluteFile) { it.parentFile }
        .map { File(it, "app/src/main/java/com/redpantyhose/messages_minus/$path") }
        .first { it.isFile }.readText()

    private val db = main("data/Db.kt")

    @Test
    fun theVersionIsRaised() {
        assertEquals(39, DB_VERSION)
        assertTrue(db.contains("if (oldVersion < 39) dropInboxCategories(db)"))
    }

    @Test
    fun theUpgradeDropsTheRulesAndBlanksTheTab() {
        val step = db.substringAfter("private fun dropInboxCategories(").substringBefore("\n    }\n")
        assertTrue(step.contains("DROP TABLE IF EXISTS category_rules"))
        assertTrue(step.contains("UPDATE conversations SET category=''"))
    }

    @Test
    fun aFreshInstallHasNoRulesTable() {
        val create = db.substringAfter("override fun onCreate(").substringBefore("override fun onUpgrade(")
        assertFalse(create.contains("category_rules"))
    }

    @Test
    fun nothingFilesThreadsIntoTabsAnyMore() {
        val repo = main("data/Repository.kt")
        assertFalse(repo.contains("category_rules"))
        assertFalse(repo.contains("SET category=?"))
        assertFalse(main("ui/ConversationsScreen.kt").contains("InboxCategory"))
    }
}

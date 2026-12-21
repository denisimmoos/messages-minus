package com.redpantyhose.messages_minus.data

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v42 drops schema nothing reads: the per-chat notification table, the
 * starred index, four write-only participant columns and the cleanup rules'
 * old Skip Trash flag. SQLite is not available off-device, so these read the
 * source; the SQL itself was run against SQLite 3 with foreign keys on.
 */
class UnusedSchemaDropTest {

    private val main: File by lazy {
        val app = generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app") }
            .firstOrNull { File(it, "src").isDirectory }
            ?: error("app/src not found")
        File(app, "src/main/java/com/redpantyhose/messages_minus")
    }
    private val db by lazy { File(main, "data/Db.kt").readText() }
    private val repository by lazy { File(main, "data/Repository.kt").readText() }

    private fun body(signature: String): String {
        val start = db.indexOf(signature)
        assertTrue("$signature not found", start >= 0)
        var depth = 0
        var i = db.indexOf('{', start)
        val open = i
        while (i < db.length) {
            if (db[i] == '{') depth++
            if (db[i] == '}' && --depth == 0) return db.substring(open, i + 1)
            i++
        }
        error("unbalanced $signature")
    }

    @Test
    fun theVersionIs42AndTheUpgradeRunsTheDrop() {
        assertTrue(repository.contains("DB_VERSION = 42"))
        assertTrue(body("override fun onUpgrade(").contains("if (oldVersion < 42) dropUnusedSchema(db)"))
    }

    @Test
    fun theDropRebuildsInsteadOfDroppingColumns() {
        val drop = body("private fun dropUnusedSchema(")
        assertTrue(drop.contains("DROP TABLE IF EXISTS conversation_notifications"))
        assertTrue(drop.contains("DROP INDEX IF EXISTS idx_messages_starred"))
        // Android 10 ships SQLite 3.22, which has no DROP COLUMN.
        assertFalse(drop.contains("DROP COLUMN"))
        assertTrue(drop.contains("ALTER TABLE participants_v42 RENAME TO participants"))
        assertTrue(drop.contains("ALTER TABLE sender_cleanup_v42 RENAME TO sender_cleanup"))
        // Only numbers some chat still uses keep their participant row.
        assertTrue(drop.contains("normalized_destination IN (SELECT address FROM conversations)"))
        assertTrue(drop.contains("normalized_destination IN (SELECT address FROM conversation_recipients)"))
        // Older databases may lack the flag; the rebuild runs only when it is there.
        assertTrue(drop.contains("hasColumn(db, \"sender_cleanup\", \"skip_trash\")"))
    }

    @Test
    fun freshInstallsGetTheSlimTables() {
        val participants = body("private fun createParticipants(")
        val columns = Regex("""\n\s+(\w+) (?:INTEGER|TEXT)""").findAll(participants).map { it.groupValues[1] }.toList()
        assertEquals(listOf("id", "normalized_destination", "display_destination"), columns)
        assertFalse(body("private fun createSenderCleanup(").contains("skip_trash"))
        val onCreate = body("override fun onCreate(")
        assertFalse(onCreate.contains("conversation_notifications"))
        assertTrue(onCreate.contains("createParticipants(db, \"participants\")"))
    }

    @Test
    fun openingTheDatabaseNoLongerRecreatesTheNotificationTable() {
        assertFalse(body("override fun onOpen(").contains("conversation_notifications"))
    }

    @Test
    fun noCodeOutsideTheMigrationsNamesTheDroppedColumns() {
        val dropped = listOf("send_destination", "comparable_destination", "country_code", "conversation_notifications")
        val hits = main.walkTopDown()
            .filter { it.isFile && it.extension == "kt" && it.name != "Db.kt" }
            .flatMap { file -> dropped.filter { file.readText().contains(it) }.map { "${file.name}: $it" } }
            .toList()
        assertEquals(emptyList<String>(), hits)
    }
}

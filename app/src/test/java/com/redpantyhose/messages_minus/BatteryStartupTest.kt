package com.redpantyhose.messages_minus

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** A process start (every SMS, alarm or broadcast) must not refresh widgets for nothing. */
class BatteryStartupTest {

    private val app = generateSequence(File("").absoluteFile) { it.parentFile }
        .map { File(it, "app/src/main/java/com/redpantyhose/messages_minus/MessagesApplication.kt") }
        .first { it.isFile }.readText()

    @Test
    fun settingsChangesRefreshWidgetsButTheStartingValueDoesNot() {
        assertTrue(app.contains("repository.settings.revision.drop(1).collect {"))
        assertFalse(app.contains("repository.settings.revision.collect {"))
    }
}

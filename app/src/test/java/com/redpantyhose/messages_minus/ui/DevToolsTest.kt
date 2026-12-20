package com.redpantyhose.messages_minus.ui

import android.content.pm.ApplicationInfo
import com.redpantyhose.messages_minus.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DevToolsTest {

    @Test
    fun onlyADebuggableBuildShowsThem() {
        assertTrue(DevTools.shown(ApplicationInfo.FLAG_DEBUGGABLE))
        assertFalse(DevTools.shown(0))
    }

    @Test
    fun theyAreDiagnosticsAndTheTransferLog() {
        assertEquals(setOf(R.string.transfer_log_title, R.string.diagnostics_title), DevTools.ROWS)
    }

    @Test
    fun advancedGatesBothRowsAndTheirSearchResults() {
        val screen = generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app/src/main/java/com/redpantyhose/messages_minus/ui/AdvancedSettingsScreen.kt") }
            .first { it.isFile }.readText()
        val gate = screen.substringAfter("if (devTools) {").substringBefore("\n                }\n")
        assertTrue(gate.contains("R.string.transfer_log_title"))
        assertTrue(gate.contains("R.string.diagnostics_title"))
        assertTrue(screen.contains("option.rowRes in DevTools.ROWS -> devTools"))
    }
}

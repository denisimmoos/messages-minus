package com.redpantyhose.messages_minus.data

import com.redpantyhose.messages_minus.data.PermissionStatus.Permission
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** #28: one place decides what is allowed, and every caller asks it. */
class PermissionStatusTest {

    private fun source(path: String): String =
        generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app/src/main/java/com/redpantyhose/messages_minus/$path") }
            .firstOrNull { it.isFile }
            ?.readText()
            ?: error("$path not found")

    @Test
    fun rowsListNeededBeforeOptional() {
        val rows = PermissionStatus.rows { true }
        assertEquals(Permission.entries.toList(), rows.map { it.permission })
        val firstOptional = rows.indexOfFirst { !it.permission.needed }
        assertTrue(rows.drop(firstOptional).none { it.permission.needed })
        assertEquals(
            listOf(Permission.DEFAULT_SMS, Permission.NOTIFICATIONS, Permission.EXACT_ALARMS, Permission.FULL_SCREEN),
            rows.take(firstOptional).map { it.permission }
        )
    }

    @Test
    fun missingNeededIgnoresOptional() {
        val rows = PermissionStatus.rows { it != Permission.EXACT_ALARMS && it != Permission.LOCATION }
        assertEquals(listOf(Permission.EXACT_ALARMS), PermissionStatus.missingNeeded(rows))
        assertTrue(PermissionStatus.missingNeeded(PermissionStatus.rows { true }).isEmpty())
        assertEquals(4, PermissionStatus.missingNeeded(PermissionStatus.rows { false }).size)
    }

    @Test
    fun exactAlarmsNeedAGrantFromAndroid12() {
        assertTrue(PermissionStatus.exactAlarmsAllowed(30) { false })
        assertFalse(PermissionStatus.exactAlarmsAllowed(31) { false })
        assertTrue(PermissionStatus.exactAlarmsAllowed(31) { true })
    }

    @Test
    fun fullScreenNeedsAGrantFromAndroid14() {
        assertTrue(PermissionStatus.fullScreenAllowed(33) { false })
        assertFalse(PermissionStatus.fullScreenAllowed(34) { false })
        assertTrue(PermissionStatus.fullScreenAllowed(34) { true })
    }

    @Test
    fun schedulingWarnsOnlyWithoutExactAlarms() {
        assertTrue(PermissionStatus.warnBeforeScheduling(exactAllowed = false))
        assertFalse(PermissionStatus.warnBeforeScheduling(exactAllowed = true))
    }

    @Test
    fun setupShowsOnce() {
        assertTrue(PermissionStatus.showSetup(setupSeen = false))
        assertFalse(PermissionStatus.showSetup(setupSeen = true))
        assertTrue(source("data/SettingsStore.kt").contains("\"permissions_setup_seen\""))
    }

    @Test
    fun alarmsAndDiagnosticsAskTheProbe() {
        for (path in listOf("sms/ScheduledMessageSender.kt", "sms/SenderCleanupAlarm.kt", "diagnostics/DiagnosticsReport.kt")) {
            val text = source(path)
            assertTrue("$path must use PermissionProbe", text.contains("PermissionProbe."))
            assertFalse("$path must not decide exact alarms itself", text.contains("canScheduleExactAlarms"))
        }
    }

    @Test
    fun screensAreWiredIn() {
        val chat = source("ui/ChatScreen.kt")
        assertTrue(chat.contains("PermissionStatus.warnBeforeScheduling("))
        assertTrue(chat.contains("ScheduleLateDialog("))
        assertTrue(source("ui/SettingsScreen.kt").contains("R.string.settings_permissions_title"))
        val main = source("MainActivity.kt")
        assertTrue(Regex("\"permissions\" -> [\\w.]*PermissionsSettingsScreen\\(").containsMatchIn(main))
        assertTrue(Regex("\"setup\" -> [\\w.]*PermissionSetupRoute\\(").containsMatchIn(main))
        assertTrue(Regex("PermissionStatus\\s*\\.showSetup\\(").containsMatchIn(main))
    }

    @Test
    fun locationIsPreciseOnlyWithFineLocation() {
        assertEquals(PermissionStatus.LocationAccess.NONE, PermissionStatus.locationAccess(coarse = false, fine = false))
        assertEquals(PermissionStatus.LocationAccess.APPROXIMATE, PermissionStatus.locationAccess(coarse = true, fine = false))
        assertEquals(PermissionStatus.LocationAccess.PRECISE, PermissionStatus.locationAccess(coarse = true, fine = true))
    }

    @Test
    fun approximateLocationIsAPartialGrant() {
        val rows = PermissionStatus.rows(partial = { it == Permission.LOCATION }) { true }
        assertTrue(rows.single { it.permission == Permission.LOCATION }.partial)
        assertTrue(rows.filter { it.permission != Permission.LOCATION }.none { it.partial })
        val off = PermissionStatus.rows(partial = { true }) { false }
        assertTrue("an ungranted row is never partial", off.none { it.partial })
    }
}

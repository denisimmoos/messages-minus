package com.redpantyhose.messages_minus.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The dialog's wiring: it asks for a fix when it opens, Reload asks again,
 * Send is dead until there is something to send, and closing it stops the
 * request so the radio does not stay awake for a message already sent.
 */
class LocationDialogWiringTest {

    private val dialog: String by lazy { source("ui/LocationDialog.kt") }
    private val share: String by lazy { source("ui/LocationShare.kt") }

    private fun source(name: String): String {
        val file = generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app/src/main/java/com/redpantyhose/messages_minus/$name") }
            .firstOrNull { it.isFile }
            ?: error("$name not found")
        return file.readText()
    }

    @Test
    fun itAsksForAFixWhenItOpens() {
        assertTrue(dialog.contains("LaunchedEffect(Unit)"))
        assertTrue(dialog.contains("LocationShare.requestFix(context)"))
        assertTrue(
            "the permission has to be asked for before the fix, not after",
            dialog.contains("ACCESS_COARSE_LOCATION")
        )
    }

    @Test
    fun reloadAsksAgainAndKeepsTheOldFix() {
        assertTrue(dialog.contains("onReload = {"))
        assertTrue(
            "the previous fix is what keeps a reload from blanking the dialog",
            share.contains("LocationFixState.Locating(previous)")
        )
    }

    @Test
    fun sendIsDeadUntilThereIsAFix() {
        assertTrue(dialog.contains("enabled = ready != null"))
        assertTrue(dialog.contains("MapLinks.link(provider, fix.latitude, fix.longitude, template)"))
    }

    @Test
    fun theDialogNamesTheMapPickedInSettingsNotGoogle() {
        assertTrue(dialog.contains("stringResource(R.string.chat_location_body, mapName)"))
        assertTrue(dialog.contains("mapName = provider.brand ?: stringResource(R.string.settings_map_custom)"))
        val res = generateSequence(java.io.File("").absoluteFile) { it.parentFile }
            .map { java.io.File(it, "app/src/main/res") }
            .first { it.isDirectory }
        res.listFiles { f -> f.name.startsWith("values") }!!.forEach { dir ->
            val chat = java.io.File(dir, "strings_chat.xml").takeIf { it.isFile } ?: return@forEach
            val body = Regex("<string name=\"chat_location_body\">(.*?)</string>")
                .find(chat.readText())?.groupValues?.get(1) ?: return@forEach
            assertTrue("${dir.name} must name the picked map", body.contains("%1\$s"))
            assertTrue("${dir.name} still says Google", !body.contains("Google"))
        }
    }

    @Test
    fun precisePermissionIsAskedAndItsAbsenceWarned() {
        val manifest = generateSequence(java.io.File("").absoluteFile) { it.parentFile }
            .map { java.io.File(it, "app/src/main/AndroidManifest.xml") }
            .first { it.isFile }.readText()
        assertTrue(manifest.contains("android.permission.ACCESS_FINE_LOCATION"))
        assertTrue(dialog.contains("Manifest.permission.ACCESS_FINE_LOCATION"))
        assertTrue(dialog.contains("approximate = access == PermissionStatus.LocationAccess.APPROXIMATE"))
        assertTrue(dialog.contains("PreciseLocationWarning(onTurnOn = onTurnOnPrecise)"))
    }

    @Test
    fun closingStopsTheRequest() {
        assertTrue(dialog.contains("DisposableEffect(Unit)"))
        assertTrue(dialog.contains("cancel?.invoke()"))
        assertTrue(
            "the listener is removed on every exit path",
            share.contains("manager.removeUpdates(this)")
        )
    }

    @Test
    fun aFreshRequestIsBounded() {
        assertTrue(
            "a request with no timeout would spin forever on a phone indoors",
            share.contains("FIX_TIMEOUT_MS")
        )
        assertFalse(
            "the dialog must not fall back to the stale last-known fix silently",
            dialog.contains("lastKnown(")
        )
    }
}

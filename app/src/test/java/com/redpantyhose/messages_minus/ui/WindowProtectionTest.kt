package com.redpantyhose.messages_minus.ui

import com.redpantyhose.messages_minus.hidesWindowContent
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WindowProtectionTest {

    private fun src(rel: String) =
        File("src/main/java/com/redpantyhose/messages_minus/$rel").readText()

    @Test
    fun eitherSettingHidesTheWindow() {
        assertTrue(hidesWindowContent(privacyModeEnabled = true, appLockEnabled = false))
        assertTrue(hidesWindowContent(privacyModeEnabled = false, appLockEnabled = true))
        assertTrue(hidesWindowContent(privacyModeEnabled = true, appLockEnabled = true))
        assertFalse(hidesWindowContent(privacyModeEnabled = false, appLockEnabled = false))
    }

    @Test
    fun theOpenWindowFollowsBothSettings() {
        val follow = src("MainActivity.kt").substringAfter("private fun followWindowProtection(")
            .substringBefore("override fun ")
        assertTrue(follow.contains(".collect { appLockEnabled = it }"))
        assertTrue(follow.contains("hidesWindowContent(settings.privacyModeEnabled, settings.appLockEnabled)"))
    }

    @Test
    fun turningTheLockOnUnlocksThisSessionFirst() {
        val settings = src("ui/SettingsScreen.kt")
        val grant = settings.indexOf("if (enable) LockSession.grant()")
        assertTrue(grant in 0 until settings.indexOf("vm.settings.appLockEnabled = enable"))
    }
}

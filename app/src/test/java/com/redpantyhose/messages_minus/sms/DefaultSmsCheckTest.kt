package com.redpantyhose.messages_minus.sms

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Without the SMS role incoming messages go elsewhere, so the app keeps asking. */
class DefaultSmsCheckTest {

    @Test
    fun asksWhenNotDefaultAndNeverAsked() {
        assertTrue(DefaultSmsCheck.shouldAsk(isDefault = false, lastAskedAt = 0L, now = 1_000L))
    }

    @Test
    fun neverAsksWhenAlreadyDefault() {
        assertFalse(DefaultSmsCheck.shouldAsk(isDefault = true, lastAskedAt = 0L, now = 1_000L))
    }

    @Test
    fun notNowHoldsOffOnlyForTheSnooze() {
        val asked = 10_000_000L
        assertFalse(DefaultSmsCheck.shouldAsk(false, asked, asked + 60_000L))
        assertTrue(DefaultSmsCheck.shouldAsk(false, asked, asked + DefaultSmsCheck.SNOOZE_MS))
    }

    @Test
    fun checkRunsOnEveryResumeNotOncePerInstall() {
        val main = File("src/main/java/com/redpantyhose/messages_minus/MainActivity.kt").readText()
        val resume = main.substringAfter("override fun onResume()").substringBefore("override fun ")
        assertTrue(resume.contains("DefaultSmsCheck.shouldAsk(smsRoleHeld()"))
        assertFalse(main.contains("defaultSmsPromptSeen"))
        val store = File("src/main/java/com/redpantyhose/messages_minus/data/SettingsStore.kt").readText()
        assertFalse(store.contains("var defaultSmsPromptSeen"))
    }
}

package com.redpantyhose.messages_minus.sms

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/** Turning app lock or privacy mode on reaches what is already in the shade. */
class PrivacyRefreshWiringTest {

    private fun src(path: String) = File("src/main/java/com/redpantyhose/messages_minus/$path").readText()

    @Test
    fun aChangeOfTheRuleRefreshesTheShade() {
        val collect = src("MessagesApplication.kt")
            .substringAfter(".map { repository.settings.hidesNotificationText }")
            .substringBefore("}\n        }")
        assertTrue(collect.contains(".distinctUntilChanged()"))
        assertTrue(collect.contains("NotificationHelper.refreshForPrivacy("))
    }

    @Test
    fun cardsShortcutsAndScheduledCardsFollow() {
        val refresh = src("sms/SmsSupport.kt")
            .substringAfter("fun refreshForPrivacy(").substringBefore("\n    }\n")
        assertTrue(refresh.contains(".forEach { repost(context, it) }"))
        val hidden = refresh.substringAfter("if (app.repository.settings.hidesNotificationText) {").substringBefore("}")
        assertTrue(hidden.contains("hideFailedNames(context)"))
        assertTrue(hidden.contains("ConversationShortcut.removeAll(context)"))
        assertTrue(refresh.contains("ScheduledNotifications.sync(context)"))
    }

    @Test
    fun aScheduledCardHidesTheNameToo() {
        assertTrue(
            Regex("""setSubText\(\s*if \(privacy\) null else""")
                .containsMatchIn(src("sms/ScheduledNotifications.kt"))
        )
    }
}

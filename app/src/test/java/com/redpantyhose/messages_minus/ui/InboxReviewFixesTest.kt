package com.redpantyhose.messages_minus.ui

import com.redpantyhose.messages_minus.data.ScheduledMessage
import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InboxReviewFixesTest {

    private fun ui(name: String) = File(
        LocaleCatalog.repoRoot(), "app/src/main/java/com/redpantyhose/messages_minus/ui/$name.kt"
    ).readText()

    private val inbox = ui("ConversationsScreen")

    @Test
    fun theRowShowsTheNextScheduledTextNotTheLast() {
        fun text(chat: Long, body: String, at: Long) =
            ScheduledMessage(address = "+15551230000", body = body, timestamp = at, conversationId = chat)
        assertEquals(
            mapOf(1L to "first", 2L to "only"),
            nextScheduledBodies(listOf(text(1, "later", 30), text(1, "first", 10), text(2, "only", 20), text(1, "mid", 20)))
        )
    }

    /** A local created inside the provider is one no skeleton row can read. */
    @Test
    fun theShimmerIsProvidedToTheRowsThatReadIt() {
        val provider = ui("Components").substringAfter("fun ProvideShimmer(").substringBefore("\n}")
        assertTrue(provider.contains("LocalShimmerTranslate provides translateAnim"))
    }

    @Test
    fun theSelectionBarUnarchivesInsideTheArchive() {
        val body = inbox.substringAfter("fun archiveSelection()").substringBefore("\n    }")
        val inArchive = body.substringAfter("if (showArchived) {").substringBefore("return")
        assertTrue(inArchive.contains("vm.unarchiveConversation(it)"))
        assertTrue("archiving stays out of the Archive's branch", body.substringAfter("return\n        }").contains("vm.archiveConversation(it)"))
        assertTrue(inbox.contains("archived = showArchived,"))
        assertTrue(ui("ConversationSelectionBar").contains("if (archived) R.string.sheet_unarchive else R.string.access_archive"))
    }

    @Test
    fun theSheetNamesAGroupLikeItsRow() {
        val sheet = inbox.substringAfter("ModalBottomSheet(").substringBefore("HorizontalDivider(")
        assertTrue(sheet.contains("ContactDetails.listLabel("))
        assertTrue(sheet.contains("sheetConvo.groupTitle"))
    }

    @Test
    fun aScheduledGroupTextDrawsTheGroupsAvatar() {
        val screen = ui("ScheduledMessagesScreen")
        assertTrue(screen.contains("groupTitle = sm.groupTitle"))
        assertTrue(screen.contains("ConversationAvatar(name = address, address = address, groupTitle = groupTitle)"))
    }
}

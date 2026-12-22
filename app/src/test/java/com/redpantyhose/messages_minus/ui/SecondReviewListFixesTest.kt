package com.redpantyhose.messages_minus.ui

import com.redpantyhose.messages_minus.data.Conversation
import com.redpantyhose.messages_minus.data.ConversationList
import com.redpantyhose.messages_minus.i18n.LocaleCatalog
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The list and contact bugs of the second whole-app review. */
class SecondReviewListFixesTest {

    private fun source(path: String): String =
        File(LocaleCatalog.repoRoot(), "app/src/main/java/com/redpantyhose/messages_minus/$path").readText()

    private fun plain(text: String) = text.filter { it != BidiText.LRI && it != BidiText.PDI }

    private fun group(id: Long, name: String, title: String) = Conversation(
        id = id, address = "+41791112233", name = name, snippet = "", timestamp = 0,
        unreadCount = 0, isMe = false, groupTitle = title, members = listOf("+41791112233", "+41794445566")
    )

    private fun found(query: String, vararg list: Conversation) =
        ConversationList.filter(list.toList(), false, query, snippetFor = { it.snippet }).map { it.id }

    @Test
    fun erasingABatchAsksFirstUnlessTheWarningIsOff() {
        assertTrue(BulkDelete.asksFirst(permanentDeleteEnabled = true, warn = true))
        assertFalse(BulkDelete.asksFirst(permanentDeleteEnabled = true, warn = false))
        assertFalse(BulkDelete.asksFirst(permanentDeleteEnabled = false, warn = true))
        val body = source("ui/ConversationsScreen.kt")
            .substringAfter("fun trashSelection() {").substringBefore("\n    }\n")
        assertTrue(body.contains("BulkDelete.asksFirst("))
    }

    @Test
    fun aTextSenderIdKeepsItsLetters() {
        assertEquals("VM-HDFCBK", plain(formatPhoneNumber("VM-HDFCBK", "IN")))
        assertEquals("A1 SRB", plain(formatPhoneNumber("A1 SRB", "RS")))
        assertEquals("198", plain(formatPhoneNumber("1 98", "CH")))
    }

    @Test
    fun aGroupIsFoundByItsTitle() {
        val family = group(1, name = "", title = "Family")
        val other = group(2, name = "Anna", title = "Anna, Bruno")
        assertEquals(listOf(1L), found("family", family, other))
        assertEquals(listOf(2L), found("bruno", family, other))
        assertEquals("", ConversationList.handoffQuery(family, "family"))
        assertEquals(listOf(1L, 2L), ConversationList.nameMatchesFirst(listOf(other, family), "family").map { it.id })
    }

    @Test
    fun aContactWithACommaIsOnePerson() {
        val spec = conversationAvatarSpec("Weber, Anna", "+41791112233", "")
        assertFalse(spec.isGroup)
        assertEquals("+41791112233", spec.key)
        assertEquals(1, spec.initials.size)
    }

    @Test
    fun archivedMessagesOfferNoChatSelection() {
        val screen = source("ui/ConversationsScreen.kt")
        assertTrue(screen.contains("if (showingCleaned) endSelection()"))
        assertTrue(screen.contains("if (!showingCleaned) {"))
    }

    @Test
    fun undoOfADeleteInTheArchiveGoesBackThere() {
        val screen = source("ui/ConversationsScreen.kt")
        assertTrue(screen.contains("vm.restoreFromTrash(convo.id, archived = convo.archived)"))
        assertTrue(screen.contains("vm.restoreFromTrash(it, archived = fromArchive)"))
    }

    @Test
    fun aChatReadOrDeletedInTheListLeavesNoNotification() {
        assertFalse(source("ui/ConversationsScreen.kt").contains("vm.markRead("))
        val delete = source("MainActivity.kt")
            .substringAfter("fun deleteConversation(id: Long)").substringBefore("\n    }\n")
        assertTrue(delete.contains("NotificationHelper.clearConversationNotification("))
    }

    @Test
    fun anUntouchedGroupNameStaysGeneratedAndATypedOneSurvivesLeaving() {
        val details = source("ui/ContactDetailsScreen.kt")
        assertTrue(details.contains("if (draft.text != groupTitle) vm.setGroupTitle("))
        assertTrue(details.contains("BackHandler(onBack = ::leave)"))
        assertTrue(details.contains("DetailsTopBar(::leave)"))
    }

    @Test
    fun spammersShowTheNameOfAPrivateChat() {
        // A private chat lists its own address as its one member.
        assertTrue(source("ui/InboxSettingsScreen.kt").contains("!it.isGroup && it.name != it.address"))
    }

    @Test
    fun peopleToAddAreFoundLikeInTheOtherPickers() {
        assertTrue(contactMatchesQuery("Anna", "079 123 45 67", "07912"))
        assertTrue(source("ui/AddPeopleScreen.kt").contains("contactMatchesQuery(it.name, it.number, query)"))
    }
}

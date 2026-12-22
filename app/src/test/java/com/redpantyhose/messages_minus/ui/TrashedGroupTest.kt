package com.redpantyhose.messages_minus.ui

import com.redpantyhose.messages_minus.data.Conversation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** A group in Trash keeps its name, picture and members instead of looking like its first member. */
class TrashedGroupTest {

    private val main: File by lazy {
        generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app/src/main/java/com/redpantyhose/messages_minus") }
            .first { it.isDirectory }
    }

    private fun chat(groupTitle: String) = Conversation(
        id = 1, address = "+15551230001", name = "Sarah", snippet = "", timestamp = 0,
        unreadCount = 0, isMe = false, groupTitle = groupTitle
    )

    @Test
    fun aGroupIsCalledByItsOwnName() {
        assertEquals(BidiText.groupTitle("Hiking club"), chatLabel(chat("Hiking club")))
        assertEquals("Sarah", chatLabel(chat("")))
    }

    @Test
    fun theTrashListKeepsTheGroupFields() {
        val query = File(main, "data/Repository.kt").readText()
            .substringAfter("fun trashedConversations()").substringBefore("\n    }\n")
        assertTrue(query.contains("readConversations("))
        assertFalse("the group's name, picture or members are dropped", query.contains("copy("))
    }

    @Test
    fun anOpenedGroupShowsItsNameAndPicture() {
        assertTrue(File(main, "ui/TrashScreen.kt").readText().contains("chat = openChat"))
        val header = File(main, "ui/ArchivedMessages.kt").readText()
            .substringAfter("fun FolderThreadView(").substringBefore("LazyColumn(")
        assertTrue(header.contains("photoModel = group.groupAvatar"))
        assertTrue(header.contains("memberAddresses = group.members"))
        assertTrue(header.contains("group?.let(::chatLabel)"))
    }

    @Test
    fun theDeleteQuestionNamesTheGroup() {
        val dialog = File(main, "ui/FolderParts.kt").readText().substringAfter("fun DeleteChatsDialog(")
        assertTrue(dialog.contains("{ chatLabel(it) }"))
    }
}

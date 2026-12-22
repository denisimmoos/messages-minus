package com.redpantyhose.messages_minus.ui

import com.redpantyhose.messages_minus.data.Conversation
import com.redpantyhose.messages_minus.data.FolderRows
import com.redpantyhose.messages_minus.data.Message
import com.redpantyhose.messages_minus.data.memberList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Groups in Trash and Archive, and single messages from one, keep the group's name, picture and members. */
class TrashedGroupTest {

    private val main: File by lazy {
        generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app/src/main/java/com/redpantyhose/messages_minus") }
            .first { it.isDirectory }
    }

    private fun source(path: String) = File(main, path).readText()

    private val group = Conversation(
        id = 1, address = "+15551230001", name = "Sarah", snippet = "", timestamp = 0,
        unreadCount = 0, isMe = false, groupTitle = "Hiking club", groupAvatar = "/a.png",
        members = listOf("+15551230001", "+15551230002")
    )

    @Test
    fun aGroupIsCalledByItsOwnName() {
        assertEquals(BidiText.groupTitle("Hiking club"), chatLabel("Hiking club", "Sarah", "+15551230001"))
        assertEquals("Sarah", chatLabel("", "Sarah", "+15551230001"))
    }

    @Test
    fun theTrashListKeepsTheGroupFields() {
        val query = source("data/Repository.kt")
            .substringAfter("fun trashedConversations()").substringBefore("\n    }\n")
        assertTrue(query.contains("readConversations("))
        assertFalse("the group's name, picture or members are dropped", query.contains("copy("))
    }

    @Test
    fun anOpenedGroupPassesItsLookToEveryMessage() {
        val message = Message(id = 5, conversationId = 1, body = "Hi", timestamp = 1, isMe = false, status = "")
        val row = folderMessages(group, listOf(message)).single()
        assertEquals("Hiking club", row.groupTitle)
        assertEquals("/a.png", row.groupAvatar)
        assertEquals(group.members, row.members)
    }

    @Test
    fun singleMessagesAreReadWithTheirGroup() {
        for (sql in listOf(FolderRows.TRASHED_SELECT, FolderRows.ARCHIVED_SELECT)) {
            val columns = sql.removePrefix("SELECT ").split(",")
            assertEquals("c.group_title", columns[FolderRows.COL_GROUP_TITLE])
            assertEquals("c.group_avatar", columns[FolderRows.COL_GROUP_AVATAR])
            assertTrue(columns[FolderRows.COL_MEMBERS].startsWith("COALESCE((SELECT group_concat(address"))
        }
        assertEquals(group.members, memberList("+15551230001\u001F+15551230002"))
        assertEquals(emptyList<String>(), memberList(""))
    }

    @Test
    fun theFoldersDrawTheGroupEverywhere() {
        val folders = source("ui/ArchivedMessages.kt")
        assertTrue("sender row", folders.contains("FolderAvatar(thread.latest)"))
        assertTrue("opened chat", folders.contains("FolderAvatar(first, size = 36.dp)"))
        assertFalse("a name drawn without its group", Regex("""[^n] senderLabel\((thread|first)\.""").containsMatchIn(folders))
        assertFalse(folders.contains("PersonAvatar("))
        assertTrue(source("ui/FolderParts.kt").contains("{ chatLabel(it.groupTitle, it.name, it.address) }"))
    }
}

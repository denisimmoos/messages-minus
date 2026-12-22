package com.redpantyhose.messages_minus.data

/** Column layout + SQL for the Trash → Messages rows.
 *
 *  Column [COL_NAME] is `c.name` — the contacts-resolved sender name (a saved
 *  contact's name, or the canonical address for unknown senders). The folder
 *  screens render that name and fall back to a formatted number only when it
 *  equals the address. Keeping the projection and the index contract here lets
 *  JUnit pin the mapping so a display number can't be smuggled into [COL_NAME]
 *  again. */
internal object FolderRows {
    const val COL_ID = 0
    const val COL_CONVERSATION_ID = 1
    const val COL_ADDRESS = 2
    const val COL_NAME = 3
    const val COL_BODY = 4
    const val COL_TIMESTAMP = 5
    const val COL_DELETED_AT = 6
    const val COL_IS_ME = 7
    const val COL_CHAT_ARCHIVED = 8
    const val COL_CHAT_DELETED_AT = 9
    const val COL_MEDIA_TYPE = 10
    const val COL_LOCKED = 11
    const val COL_GROUP_TITLE = 12
    const val COL_GROUP_AVATAR = 13
    const val COL_MEMBERS = 14

    /** Single messages in Trash: not blocked, not archived by Auto-cleanup. */
    const val TRASHED_WHERE = "deleted_at>0 AND blocked_reason='' AND cleanup_archived=0"

    private const val FOLDER_SELECT =
        "SELECT m.id,m.conversation_id,c.address,c.name,m.body,m.timestamp,m.deleted_at,m.is_me,c.archived,c.deleted_at,m.media_type,m.locked," +
            "c.group_title,c.group_avatar,$MEMBERS_SQL " +
            "FROM messages m JOIN conversations c ON c.id=m.conversation_id "

    const val TRASHED_SELECT = FOLDER_SELECT +
        "WHERE m.deleted_at>0 AND m.blocked_reason='' AND m.cleanup_archived=0 ORDER BY m.timestamp DESC"

    /** Archive → Messages, newest message first. A chat in Trash takes its
     *  archived messages with it. */
    const val ARCHIVED_SELECT = FOLDER_SELECT +
        "WHERE m.deleted_at>0 AND m.cleanup_archived=1 AND c.deleted_at=0 ORDER BY m.timestamp DESC"

    fun trashedMessage(
        id: Long,
        conversationId: Long,
        address: String,
        name: String,
        body: String,
        timestamp: Long,
        deletedAt: Long,
        isMe: Boolean = false,
        chatArchived: Boolean = false,
        chatDeletedAt: Long = 0L,
        groupTitle: String = "",
        groupAvatar: String = "",
        members: List<String> = emptyList()
    ): TrashedMessage = TrashedMessage(
        id, conversationId, address, name, body, timestamp, deletedAt, isMe,
        chatArchived = chatArchived,
        chatTrashed = chatDeletedAt > 0,
        groupTitle = groupTitle,
        groupAvatar = groupAvatar,
        members = members
    )
}
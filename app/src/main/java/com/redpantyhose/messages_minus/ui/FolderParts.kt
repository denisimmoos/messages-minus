package com.redpantyhose.messages_minus.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.redpantyhose.messages_minus.R
import com.redpantyhose.messages_minus.data.Conversation
import com.redpantyhose.messages_minus.data.Message
import com.redpantyhose.messages_minus.data.MessagePreview
import com.redpantyhose.messages_minus.data.TrashedMessage

/** Folder rows are plain inbox rows: no swipe, no pin, no Block. */
private val folderRowSettings = RowSettings(
    showPins = false,
    swipeEnabled = false
)

/** A folder's chats (Trash, Spam) as inbox rows. Tap opens, long-press starts
 *  Select mode; while selecting, a tap ticks the row. */
@Composable
internal fun FolderChatList(
    conversations: List<Conversation>,
    selected: Set<Long>,
    listState: LazyListState,
    onOpen: (Conversation) -> Unit,
    onToggle: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val selecting = selected.isNotEmpty()
    LazyColumn(state = listState, modifier = modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        items(conversations, key = { it.id }) { convo ->
            ConversationRow(
                modifier = Modifier.animateItem(),
                context = context,
                settings = folderRowSettings,
                convo = convo,
                workProfile = false,
                showArchived = false,
                onClick = { if (selecting) onToggle(convo.id) else onOpen(convo) },
                onLongClick = { onToggle(convo.id) },
                selected = convo.id in selected,
                selectionMode = selecting
            )
        }
    }
}

/** What a folder calls a chat: the group's name, or like [senderLabel]. */
internal fun chatLabel(groupTitle: String, name: String, address: String): String =
    if (groupTitle.isNotBlank()) BidiText.groupTitle(groupTitle) else senderLabel(name, address)

/** The picture of the chat [message] is from: the group's, or the sender's. */
@Composable
internal fun FolderAvatar(message: TrashedMessage, size: Dp = 48.dp) {
    if (message.groupTitle.isBlank()) {
        PersonAvatar(message.address, size = size)
        return
    }
    ConversationAvatar(
        name = message.name,
        address = message.address,
        groupTitle = message.groupTitle,
        size = size,
        photoModel = message.groupAvatar.takeIf { it.isNotBlank() },
        memberAddresses = message.members
    )
}

/** Asks before [chats] go for good; [cascade] says which hidden messages go with them. */
@Composable
internal fun DeleteChatsDialog(
    chats: List<Conversation>,
    cascade: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val names = chats.joinToString(", ") { chatLabel(it.groupTitle, it.name, it.address) }
    val question = String.format(LocalContext.current.getString(R.string.trash_delete_forever_confirm), names)
    ConfirmDeleteDialog(
        title = stringResource(R.string.trash_delete_conversation),
        text = if (cascade.isEmpty()) question else "$question\n\n$cascade",
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}

/** The bar that replaces a folder's title while chats are selected: the
 *  folder's way back ([primaryIcon]), Delete forever and Select all. */
@Composable
internal fun FolderSelectionBar(
    count: Int,
    primaryIcon: ImageVector,
    primaryLabel: String,
    onPrimary: () -> Unit,
    onDelete: () -> Unit,
    onSelectAll: () -> Unit,
    onClear: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onClear) {
            Icon(Icons.Rounded.Close, stringResource(R.string.access_clear_selection))
        }
        Text(
            LocalContext.current.resources.getQuantityString(R.plurals.contact_people_selected, count, count),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onPrimary) {
            Icon(primaryIcon, primaryLabel, tint = MaterialTheme.colorScheme.primary)
        }
        IconButton(onClick = onDelete) {
            Icon(
                Icons.Rounded.DeleteForever,
                stringResource(R.string.access_delete_forever),
                tint = MaterialTheme.colorScheme.error
            )
        }
        IconButton(onClick = onSelectAll) {
            Icon(Icons.Rounded.SelectAll, stringResource(R.string.chat_select_all))
        }
    }
}

/** A whole chat's messages in the shape the folder thread view draws. */
internal fun folderMessages(convo: Conversation, messages: List<Message>): List<TrashedMessage> =
    messages.sortedWith(compareBy<Message> { it.timestamp }.thenBy { it.id }).map {
        TrashedMessage(
            id = it.id,
            conversationId = convo.id,
            address = convo.address,
            name = convo.name,
            body = MessagePreview.of(it.body, it.mediaType, it.locked),
            timestamp = it.timestamp,
            deletedAt = convo.deletedAt,
            isMe = it.isMe,
            groupTitle = convo.groupTitle,
            groupAvatar = convo.groupAvatar,
            members = convo.members
        )
    }

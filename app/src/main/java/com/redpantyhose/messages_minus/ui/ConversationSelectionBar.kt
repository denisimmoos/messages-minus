package com.redpantyhose.messages_minus.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.redpantyhose.messages_minus.R

/**
 * The contextual bar that replaces the inbox title while conversations are
 * selected (#340).
 */
@Composable
fun ConversationSelectionBar(
    selectedCount: Int,
    onClear: () -> Unit,
    onDelete: () -> Unit,
    onArchive: () -> Unit,
    onMarkRead: () -> Unit,
    onSelectAll: () -> Unit,
    allMuted: Boolean = false,
    /** In the Archive, [onArchive] takes the selected chats out of it. */
    archived: Boolean = false,
    onMute: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(ConversationHeader.HEIGHT)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClear) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.access_clear_selection)
                )
            }
            Text(
                text = if (selectedCount == 0) {
                    stringResource(R.string.conversations_select)
                } else {
                    androidx.compose.ui.platform.LocalContext.current
                        .resources.getQuantityString(R.plurals.contact_people_selected, selectedCount, selectedCount)
                },
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Rounded.Delete,
                    contentDescription = stringResource(R.string.common_delete),
                    tint = MaterialTheme.colorScheme.error
                )
            }
            IconButton(onClick = onArchive) {
                Icon(
                    if (archived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                    contentDescription = stringResource(if (archived) R.string.sheet_unarchive else R.string.access_archive)
                )
            }
            IconButton(onClick = onMute) {
                Icon(
                    if (allMuted) Icons.Rounded.Notifications else Icons.Rounded.NotificationsOff,
                    contentDescription = stringResource(if (allMuted) R.string.mute_unmute else R.string.mute_action)
                )
            }
            IconButton(onClick = onMarkRead) {
                Icon(
                    Icons.Rounded.MarkEmailRead,
                    contentDescription = stringResource(R.string.access_mark_read)
                )
            }
            IconButton(onClick = onSelectAll) {
                Icon(
                    Icons.Rounded.SelectAll,
                    contentDescription = stringResource(R.string.chat_select_all)
                )
            }
        }
    }
}

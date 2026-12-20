package com.redpantyhose.messages_minus.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextOverflow
import com.redpantyhose.messages_minus.data.CleanedThreads
import com.redpantyhose.messages_minus.ui.theme.incomingBubble
import com.redpantyhose.messages_minus.ui.theme.outgoingBubble
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.redpantyhose.messages_minus.R
import com.redpantyhose.messages_minus.data.TrashedMessage

/** Chats / Cleaned-up messages, shown in the Archive view once Auto-cleanup
 *  has archived something. */
@Composable
internal fun ArchiveTabs(cleanedCount: Int, showCleaned: Boolean, onShowCleaned: (Boolean) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        FilterChip(
            selected = !showCleaned,
            onClick = { onShowCleaned(false) },
            label = { Text(stringResource(R.string.archive_tab_chats)) }
        )
        FilterChip(
            selected = showCleaned,
            onClick = { onShowCleaned(true) },
            label = { Text(stringResource(R.string.archive_tab_cleaned) + " · " + cleanedCount) }
        )
    }
}

/** The sender line of a cleaned-up thread: the contact's name, or the number. */
private fun senderLabel(name: String, address: String): String =
    if (name.isBlank() || name == address) BidiText.ltr(formatPhoneNumber(address)) else name

/**
 * Archive → Cleaned-up messages, one row per sender like the inbox. Tapping a
 * sender opens their cleaned-up messages as a chat, where each one can be
 * restored to its chat or deleted, or all of them at once.
 */
@Composable
internal fun CleanedUpMessagesList(
    messages: List<TrashedMessage>,
    onRestore: (Long) -> Unit,
    onDeleteForever: (Long) -> Unit,
    modifier: Modifier = Modifier,
    initialOpen: Long? = null
) {
    var openId by remember { mutableStateOf(initialOpen) }
    val open = openId
    if (open != null) {
        val thread = CleanedThreads.messagesOf(messages, open)
        // Restoring or deleting the last message closes the empty thread.
        LaunchedEffect(thread.isEmpty()) { if (thread.isEmpty()) openId = null }
        if (thread.isNotEmpty()) {
            BackHandler { openId = null }
            CleanedThreadView(
                messages = thread,
                onBack = { openId = null },
                onRestore = onRestore,
                onDeleteForever = onDeleteForever,
                modifier = modifier
            )
            return
        }
    }
    if (messages.isEmpty()) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                stringResource(R.string.archive_cleaned_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }
    val threads = remember(messages) { CleanedThreads.group(messages) }
    Column(modifier) {
        Text(
            stringResource(R.string.archive_cleaned_intro),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            items(threads, key = { it.conversationId }) { thread ->
                CleanedSenderRow(thread) { openId = thread.conversationId }
            }
        }
    }
}

/** One sender in Archive → Cleaned: avatar, name, how many, the newest text. */
@Composable
internal fun CleanedSenderRow(thread: CleanedThreads.Thread, onClick: () -> Unit) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PersonAvatar(thread.address)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    senderLabel(thread.name, thread.address),
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    formatListTime(thread.latest.timestamp, ctx = context),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        thread.count.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 7.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    thread.latest.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** One sender's cleaned-up messages as a chat, oldest first. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CleanedThreadView(
    messages: List<TrashedMessage>,
    onBack: () -> Unit,
    onRestore: (Long) -> Unit,
    onDeleteForever: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val first = messages.first()
    var actionTarget by remember { mutableStateOf<TrashedMessage?>(null) }
    var deleteTarget by remember { mutableStateOf<TrashedMessage?>(null) }
    var deleteAll by remember { mutableStateOf(false) }
    Column(modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.icon_back))
            }
            PersonAvatar(first.address, size = 36.dp)
            Spacer(Modifier.width(12.dp))
            Text(
                senderLabel(first.name, first.address),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                messages.size.toString(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 16.dp)
            )
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                Box(
                    Modifier.fillMaxWidth(),
                    contentAlignment = if (msg.isMe) Alignment.CenterEnd else Alignment.CenterStart
                ) {
                    Surface(
                        color = if (msg.isMe) MaterialTheme.colorScheme.outgoingBubble
                        else MaterialTheme.colorScheme.incomingBubble,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .widthIn(max = 300.dp)
                            .combinedClickable(
                                onClick = { actionTarget = msg },
                                onLongClick = { actionTarget = msg }
                            )
                    ) {
                        Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                            Text(msg.body, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                formatListTime(msg.timestamp, ctx = context),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        ) {
            OutlinedButton(onClick = { deleteAll = true }, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.archive_delete_all), color = MaterialTheme.colorScheme.error)
            }
            Button(
                onClick = { messages.forEach { onRestore(it.id) } },
                modifier = Modifier.weight(1f)
            ) { Text(stringResource(R.string.archive_restore_all)) }
        }
    }
    actionTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { actionTarget = null },
            text = { DialogText(target.body) },
            confirmButton = {
                TextButton(onClick = { onRestore(target.id); actionTarget = null }) {
                    Text(stringResource(R.string.access_restore))
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = target; actionTarget = null }) {
                    Text(stringResource(R.string.access_delete_forever), color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }
    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.trash_delete_message)) },
            text = { DialogText(String.format(context.getString(R.string.trash_delete_forever_confirm), target.body)) },
            confirmButton = {
                TextButton(onClick = { onDeleteForever(target.id); deleteTarget = null }) {
                    Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
    if (deleteAll) {
        AlertDialog(
            onDismissRequest = { deleteAll = false },
            title = { Text(stringResource(R.string.archive_delete_all)) },
            text = {
                DialogText(
                    String.format(
                        context.getString(R.string.archive_delete_all_confirm),
                        senderLabel(first.name, first.address)
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = { messages.forEach { onDeleteForever(it.id) }; deleteAll = false }) {
                    Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteAll = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}

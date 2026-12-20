package com.anindra.messages.ui

import android.widget.Toast
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anindra.messages.AppViewModel
import com.anindra.messages.R
import com.anindra.messages.data.Conversation

/** The Blocked folder: conversations from numbers marked as spam with
 *  "Keep in the Blocked folder". Numbers marked "Delete as they arrive"
 *  never store anything, so they never show up here. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpamBlockedScreen(
    vm: AppViewModel,
    onBack: () -> Unit,
    onOpenConversation: (Long) -> Unit = {},
    conversationListState: LazyListState = rememberLazyListState()
) {
    BackHandler(onBack = onBack)
    val conversations by vm.conversations.collectAsStateWithLifecycle(emptyList())
    val blockedConversations = remember(conversations) { conversations.filter { it.blocked } }
    val context = LocalContext.current
    var showEmptyDialog by remember { mutableStateOf(false) }
    var spamDays by remember(vm.settings.revision) { mutableStateOf(vm.settings.retentionSpamDays) }

    // Same stale-anchor hazard as Trash: emptying a folder must not leave the
    // hoisted state pointing past the end, or a later row is off screen.
    ClampToItemCount(conversationListState, true, blockedConversations.size)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.conversations_spam_blocked)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.icon_back))
                    }
                },
                actions = {
                    AutoDeleteDurationAction(
                        days = spamDays,
                        active = vm.settings.retentionEnabled && vm.settings.retentionBlockedSenders,
                        onPick = { vm.settings.retentionSpamDays = it; spamDays = it }
                    )
                    if (blockedConversations.isNotEmpty()) {
                        // Icon only, so the label has to live on the icon itself or
                        // TalkBack has nothing to announce.
                        IconButton(onClick = { showEmptyDialog = true }) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = stringResource(R.string.spam_empty),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            ConversationsTab(
                blocked = blockedConversations,
                listState = conversationListState,
                onOpenConversation = onOpenConversation,
                onUnblock = { convo ->
                    vm.unblockNumber(convo.address)
                    Toast.makeText(context, context.getString(R.string.chat_number_unblocked), Toast.LENGTH_SHORT).show()
                },
                onDelete = { convo ->
                    vm.deleteBlockedConversation(convo.id, convo.address)
                    Toast.makeText(context, context.getString(R.string.spam_conversation_deleted), Toast.LENGTH_SHORT).show()
                }
            )
        }
    }

    if (showEmptyDialog) {
        val count = blockedConversations.size
        AlertDialog(
            onDismissRequest = { showEmptyDialog = false },
            title = { Text(stringResource(R.string.spam_empty)) },
            text = { DialogText(context.resources.getQuantityString(R.plurals.spam_empty_confirm, count, count)) },
            confirmButton = {
                TextButton(onClick = {
                    vm.unblockAllNumbers()
                    Toast.makeText(context, context.getString(R.string.spam_conversations_cleared), Toast.LENGTH_SHORT).show()
                    showEmptyDialog = false
                }) {
                    Text(stringResource(R.string.spam_empty), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyDialog = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}

@Composable
internal fun ConversationsTab(
    blocked: List<Conversation>,
    listState: LazyListState,
    onOpenConversation: (Long) -> Unit,
    onUnblock: (Conversation) -> Unit,
    onDelete: (Conversation) -> Unit
) {
    if (blocked.isEmpty()) {
        EmptyFolder(Icons.Rounded.Block, stringResource(R.string.conversations_spam_blocked_empty))
        return
    }
    val context = LocalContext.current
    val now = LocalNowTick.current
    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
        items(blocked, key = { it.id }) { convo ->
            val sender = if (convo.name == convo.address) BidiText.ltr(convo.display) else convo.name
            val blockedLabel = stringResource(R.string.access_blocked)
            Row(
                Modifier
                    .fillMaxWidth()
                    .animateItem()
                    .semantics(mergeDescendants = true) {
                        contentDescription = A11y.describe(
                            sender, blockedLabel, formatListTime(convo.timestamp, now, context)
                        )
                        role = Role.Button
                        onClick(label = context.getString(R.string.access_open_conversation)) {
                            onOpenConversation(convo.id)
                            true
                        }
                    }
                    .clickable { onOpenConversation(convo.id) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PersonAvatar(convo.address)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = sender,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = formatListTime(convo.timestamp, now, context),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                // Same two ideas as everywhere else: undo puts the conversation
                // back in the inbox, X removes it for good.
                IconButton(onClick = { onUnblock(convo) }) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = stringResource(R.string.chat_unblock),
                        modifier = Modifier.size(22.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = { onDelete(convo) }) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.common_delete),
                        modifier = Modifier.size(22.dp),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
internal fun EmptyFolder(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
    }
}

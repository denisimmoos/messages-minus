package com.redpantyhose.messages_minus.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.redpantyhose.messages_minus.AppViewModel
import com.redpantyhose.messages_minus.R
import com.redpantyhose.messages_minus.data.Conversation

/** The Spam folder: chats from numbers marked as spam with "Keep in the
 *  Spam folder". Numbers marked "Delete as they arrive" never store anything,
 *  so they never show up here. Built from the same pieces as Trash (#14). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpamBlockedScreen(
    vm: AppViewModel,
    onBack: () -> Unit,
    conversationListState: LazyListState = rememberLazyListState()
) {
    // null until the first read: an open chat is only closed once the list has loaded.
    val loadedConversations by vm.conversations.collectAsStateWithLifecycle(null as List<Conversation>?)
    val blockedConversations = remember(loadedConversations) { loadedConversations.orEmpty().filter { it.blocked } }
    val context = LocalContext.current
    var showEmptyDialog by remember { mutableStateOf(false) }
    var spamDays by remember(vm.settings.revision) { mutableStateOf(vm.settings.retentionSpamDays) }
    var selected by remember { mutableStateOf(emptySet<Long>()) }
    var openChatId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deleteTargets by remember { mutableStateOf<List<Conversation>>(emptyList()) }
    var deleteCounts by remember { mutableStateOf<com.redpantyhose.messages_minus.data.HiddenMessageCounts?>(null) }
    // The same cascade lines as Trash (#25): archived or trashed messages of
    // the chat go with it, and the dialog says how many.
    LaunchedEffect(deleteTargets) {
        deleteCounts = null
        if (deleteTargets.isEmpty()) return@LaunchedEffect
        val counts = deleteTargets.map { vm.hiddenMessageCounts(it.id) }
        deleteCounts = com.redpantyhose.messages_minus.data.HiddenMessageCounts(
            counts.sumOf { it.archived }, counts.sumOf { it.trashed }
        )
    }

    val visibleIds = blockedConversations.map { it.id }
    LaunchedEffect(visibleIds) { selected = ConversationSelection.prune(selected, visibleIds) }
    val openChat = blockedConversations.firstOrNull { it.id == openChatId }
    LaunchedEffect(openChat == null, loadedConversations != null) {
        if (openChat == null && loadedConversations != null) openChatId = null
    }

    fun notSpam(targets: List<Conversation>) {
        targets.forEach { vm.unblockNumber(it.address) }
        if (targets.isNotEmpty()) {
            Toast.makeText(context, context.getString(R.string.chat_number_unblocked), Toast.LENGTH_SHORT).show()
        }
    }

    BackHandler {
        when {
            selected.isNotEmpty() -> selected = emptySet()
            openChat != null -> openChatId = null
            else -> onBack()
        }
    }

    // Same stale-anchor hazard as Trash: emptying a folder must not leave the
    // hoisted state pointing past the end, or a later row is off screen.
    ClampToItemCount(conversationListState, true, blockedConversations.size)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (selected.isNotEmpty()) {
                FolderSelectionBar(
                    count = selected.size,
                    primaryIcon = Icons.AutoMirrored.Rounded.Undo,
                    primaryLabel = stringResource(R.string.chat_unblock),
                    onPrimary = {
                        notSpam(blockedConversations.filter { it.id in selected })
                        selected = emptySet()
                    },
                    onDelete = { deleteTargets = blockedConversations.filter { it.id in selected } },
                    onSelectAll = { selected = ConversationSelection.selectAll(visibleIds) },
                    onClear = { selected = emptySet() }
                )
            } else {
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
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            when {
                openChat != null -> {
                    val chatMessages by remember(openChat.id) { vm.messages(openChat.id) }
                        .collectAsStateWithLifecycle(emptyList())
                    FolderThreadView(
                        messages = remember(chatMessages, openChat) { folderMessages(openChat, chatMessages) },
                        onBack = { openChatId = null },
                        deleteLabel = stringResource(R.string.archive_delete_all),
                        onDelete = { deleteTargets = listOf(openChat) },
                        primaryLabel = stringResource(R.string.chat_unblock),
                        onPrimary = { notSpam(listOf(openChat)) },
                        modifier = Modifier.weight(1f)
                    )
                }
                blockedConversations.isEmpty() ->
                    EmptyFolder(Icons.Rounded.Block, stringResource(R.string.conversations_spam_blocked_empty))
                else -> FolderChatList(
                    conversations = blockedConversations,
                    selected = selected,
                    listState = conversationListState,
                    onOpen = { openChatId = it.id },
                    onToggle = { selected = ConversationSelection.toggle(selected, it) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (deleteTargets.isNotEmpty()) {
        val names = deleteTargets.joinToString(", ") { senderLabel(it.name, it.address) }
        val cascade = cascadeDeleteText(deleteCounts)
        AlertDialog(
            onDismissRequest = { deleteTargets = emptyList() },
            title = { Text(stringResource(R.string.trash_delete_conversation)) },
            text = {
                DialogText(
                    String.format(context.getString(R.string.trash_delete_forever_confirm), names) +
                        if (cascade.isEmpty()) "" else "\n\n$cascade"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    deleteTargets.forEach { vm.deleteSpamConversation(it.id) }
                    deleteTargets = emptyList()
                    selected = emptySet()
                    Toast.makeText(context, context.getString(R.string.spam_conversation_deleted), Toast.LENGTH_SHORT).show()
                }) {
                    Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTargets = emptyList() }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }

    if (showEmptyDialog) {
        val count = blockedConversations.size
        AlertDialog(
            onDismissRequest = { showEmptyDialog = false },
            title = { Text(stringResource(R.string.spam_empty)) },
            text = { DialogText(context.resources.getQuantityString(R.plurals.spam_empty_confirm, count, count)) },
            confirmButton = {
                TextButton(onClick = {
                    vm.emptySpam()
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

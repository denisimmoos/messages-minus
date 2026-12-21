package com.redpantyhose.messages_minus.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.rememberUpdatedState

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.redpantyhose.messages_minus.AppViewModel
import com.redpantyhose.messages_minus.R
import com.redpantyhose.messages_minus.data.Conversation
import com.redpantyhose.messages_minus.data.HiddenMessageCounts

/**
 * Pulls a hoisted [LazyListState] back into range when its anchor index is past
 * the end of a list that shrank. Without this a row restored into an emptied
 * list is not composed, so it reads as "Undo did nothing".
 */
@Composable
internal fun ClampToItemCount(
    listState: LazyListState,
    active: Boolean,
    itemCount: Int
) {
    val count by rememberUpdatedState(itemCount)
    LaunchedEffect(listState, active, itemCount) {
        if (!active) return@LaunchedEffect
        val n = count
        if (n > 0 && listState.firstVisibleItemIndex > n - 1) {
            listState.scrollToItem(n - 1)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(
    vm: AppViewModel,
    onBack: () -> Unit,
    conversationListState: LazyListState = rememberLazyListState(),
    messageListState: LazyListState = rememberLazyListState()
) {
    // null until the first read: an open chat is only closed once the list has loaded.
    val loadedConversations by remember(vm) { vm.trashedConversations() }
        .collectAsStateWithLifecycle(null as List<Conversation>?)
    val conversations = loadedConversations.orEmpty()
    val messages by remember(vm) { vm.trashedMessages() }.collectAsStateWithLifecycle(emptyList())
    val context = LocalContext.current

    var showMessages by rememberSaveable { mutableStateOf(false) }
    var trashDays by remember(vm.settings.revision) { mutableStateOf(vm.settings.retentionTrashDays) }
    var showEmptyTrashDialog by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(emptySet<Long>()) }
    var openChatId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deleteTargets by remember { mutableStateOf<List<Long>>(emptyList()) }
    var deleteCounts by remember { mutableStateOf<HiddenMessageCounts?>(null) }

    val visibleIds = conversations.map { it.id }
    LaunchedEffect(visibleIds) { selected = ConversationSelection.prune(selected, visibleIds) }
    val openChat = conversations.firstOrNull { it.id == openChatId }
    LaunchedEffect(openChat == null, loadedConversations != null) {
        if (openChat == null && loadedConversations != null) openChatId = null
    }
    LaunchedEffect(deleteTargets) {
        deleteCounts = null
        if (deleteTargets.isEmpty()) return@LaunchedEffect
        val counts = deleteTargets.map { vm.hiddenMessageCounts(it) }
        deleteCounts = HiddenMessageCounts(counts.sumOf { it.archived }, counts.sumOf { it.trashed })
    }

    BackHandler {
        when {
            selected.isNotEmpty() -> selected = emptySet()
            openChat != null -> openChatId = null
            else -> onBack()
        }
    }

    // A hoisted LazyListState outlives the list it was pointing at. Emptying the
    // folder (delete, or "Empty trash") leaves firstVisibleItemIndex past the end,
    // and a row restored by Undo then lands off screen because index 0 is never
    // composed. Pull the anchor back into range whenever it drifts out.
    ClampToItemCount(conversationListState, !showMessages, conversations.size)
    ClampToItemCount(messageListState, showMessages, messages.size)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (selected.isNotEmpty()) {
                FolderSelectionBar(
                    count = selected.size,
                    primaryIcon = Icons.AutoMirrored.Rounded.Undo,
                    primaryLabel = stringResource(R.string.access_restore),
                    onPrimary = {
                        ConversationSelection.trashTargets(selected, visibleIds).forEach { vm.restoreFromTrash(it) }
                        selected = emptySet()
                    },
                    onDelete = { deleteTargets = ConversationSelection.trashTargets(selected, visibleIds) },
                    onSelectAll = { selected = ConversationSelection.selectAll(visibleIds) },
                    onClear = { selected = emptySet() }
                )
            } else {
                TopAppBar(
                    title = { Text(stringResource(R.string.trash_title)) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.icon_back))
                        }
                    },
                    actions = {
                        AutoDeleteDurationAction(
                            days = trashDays,
                            active = vm.settings.retentionEnabled && vm.settings.retentionTrash,
                            onPick = { vm.settings.retentionTrashDays = it; trashDays = it }
                        )
                        if (conversations.isNotEmpty() || messages.isNotEmpty()) {
                            // Icon only, matching the Empty action in Spam. The
                            // label has to live on the icon or TalkBack has nothing to
                            // announce.
                            IconButton(onClick = { showEmptyTrashDialog = true }) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = stringResource(R.string.trash_empty),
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
            FolderTabs(
                chatCount = conversations.size,
                messageCount = messages.size,
                showMessages = showMessages,
                onShowMessages = { showMessages = it; selected = emptySet(); openChatId = null }
            )
            if (showMessages) {
                CleanedUpMessagesList(
                    messages = messages,
                    hint = stringResource(R.string.folder_trash_messages_hint),
                    emptyText = stringResource(R.string.trash_messages_empty),
                    onRestore = { vm.restoreMessage(it) },
                    onDeleteForever = { vm.deleteMessageForever(it) },
                    onRestoreChat = { vm.restoreFromTrash(it) },
                    modifier = Modifier.weight(1f),
                    listState = messageListState
                )
            } else if (openChat != null) {
                val chatMessages by remember(openChat.id) { vm.messages(openChat.id) }
                    .collectAsStateWithLifecycle(emptyList())
                FolderThreadView(
                    messages = remember(chatMessages, openChat) { folderMessages(openChat, chatMessages) },
                    onBack = { openChatId = null },
                    deleteLabel = stringResource(R.string.access_delete_forever),
                    onDelete = { deleteTargets = listOf(openChat.id) },
                    primaryLabel = stringResource(R.string.access_restore),
                    onPrimary = { vm.restoreFromTrash(openChat.id) },
                    modifier = Modifier.weight(1f)
                )
            } else if (conversations.isEmpty()) {
                EmptyTrash(
                    title = stringResource(R.string.trash_empty_is_empty),
                    message = stringResource(R.string.trash_empty_message)
                )
            } else {
                FolderHint(stringResource(R.string.trash_empty_message))
                FolderChatList(
                    conversations = conversations,
                    selected = selected,
                    listState = conversationListState,
                    onOpen = { openChatId = it.id },
                    onToggle = { selected = ConversationSelection.toggle(selected, it) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (showEmptyTrashDialog) {
            AlertDialog(
                onDismissRequest = { showEmptyTrashDialog = false },
                title = { Text(stringResource(R.string.trash_empty)) },
                text = {
                    DialogText(
                        context.resources.getQuantityString(R.plurals.trash_empty_confirm, conversations.size + messages.size, conversations.size + messages.size)
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        vm.emptyTrash()
                        vm.emptyMessageTrash()
                        showEmptyTrashDialog = false
                        Toast.makeText(context, context.getString(R.string.trash_emptied), Toast.LENGTH_SHORT).show()
                    }) {
                        Text(stringResource(R.string.trash_empty), color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showEmptyTrashDialog = false }) {
                        Text(stringResource(R.string.common_cancel))
                    }
                }
            )
        }

        if (deleteTargets.isNotEmpty()) {
            val names = conversations.filter { it.id in deleteTargets }
                .joinToString(", ") { senderLabel(it.name, it.address) }
            val cascade = cascadeDeleteText(deleteCounts)
            AlertDialog(
                onDismissRequest = { deleteTargets = emptyList() },
                title = { Text(stringResource(R.string.trash_delete_conversation)) },
                text = {
                    DialogText(
                        (String.format(context.getString(R.string.trash_delete_forever_confirm), names) +
                            if (cascade.isEmpty()) "" else "\n\n$cascade")
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        deleteTargets.forEach { vm.deleteForever(it) }
                        deleteTargets = emptyList()
                        selected = emptySet()
                        Toast.makeText(context, context.getString(R.string.toast_trash_deleted), Toast.LENGTH_SHORT).show()
                    }) {
                        Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { deleteTargets = emptyList() }) {
                        Text(stringResource(R.string.common_cancel))
                    }
                }
            )
        }
    }
}

@Composable
internal fun EmptyTrash(title: String, message: String) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Outlined.DeleteOutline,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.height(6.dp))
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

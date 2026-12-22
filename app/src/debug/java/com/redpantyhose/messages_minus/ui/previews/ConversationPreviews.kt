package com.redpantyhose.messages_minus.ui.previews

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Drafts
import androidx.compose.material.icons.rounded.MarkChatRead
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.redpantyhose.messages_minus.data.SwipeAction
import com.redpantyhose.messages_minus.ui.ChangeAffordance
import com.redpantyhose.messages_minus.ui.ConversationRow
import com.redpantyhose.messages_minus.ui.ConversationSelectionBar
import com.redpantyhose.messages_minus.ui.SearchScope
import com.redpantyhose.messages_minus.ui.SearchScopeChips
import com.redpantyhose.messages_minus.ui.SheetActionRow
import com.redpantyhose.messages_minus.ui.StartChatFab
import com.redpantyhose.messages_minus.ui.SwipeActionDialog
import com.redpantyhose.messages_minus.ui.MapProviderDialog
import com.redpantyhose.messages_minus.data.MapProvider

/** The long-press action sheet, in both the destructive and the neutral tone. */
@PreviewLightDark
@Preview(name = "Conversation action sheet rows", showBackground = true, widthDp = 380)
@Composable
private fun SheetActionRowsPreview() {
    Stage {
        SheetActionRow(Icons.Rounded.PushPin, "Pin", MaterialTheme.colorScheme.onSurface) {}
        SheetActionRow(Icons.Rounded.MarkChatRead, "Mark as read", MaterialTheme.colorScheme.onSurface) {}
        SheetActionRow(Icons.Rounded.Drafts, "Mark as unread", MaterialTheme.colorScheme.onSurface) {}
        SheetActionRow(Icons.Rounded.Archive, "Archive", MaterialTheme.colorScheme.onSurface) {}
        SheetActionRow(Icons.Rounded.Block, "Block", MaterialTheme.colorScheme.error) {}
        SheetActionRow(Icons.Rounded.Delete, "Delete", MaterialTheme.colorScheme.error) {}
    }
}

@PreviewLightDark
@Preview(name = "New chat FAB", showBackground = true, widthDp = 380)
@Composable
private fun StartChatFabPreview() {
    Stage {
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            StartChatFab(expanded = false) {}
            StartChatFab(expanded = true) {}
        }
    }
}

@PreviewLightDark
@Preview(name = "Conversation rows", showBackground = true, widthDp = 380)
@Composable
private fun ConversationRowsPreview() {
    Stage {
        ConversationRow(
            context = androidx.compose.ui.platform.LocalContext.current,
            settings = fullRowSettings,
            convo = sampleConversation(1, "Priya Raman", "Are we still on for tomorrow?", unreadCount = 2),
            workProfile = false,
            showArchived = false,
            onClick = {}
        )
        ConversationRow(
            context = androidx.compose.ui.platform.LocalContext.current,
            settings = fullRowSettings,
            convo = sampleConversation(2, "+15551239999", "Ok sounds good 👍", isMe = true),
            workProfile = false,
            showArchived = false,
            onClick = {}
        )
        ConversationRow(
            context = androidx.compose.ui.platform.LocalContext.current,
            settings = fullRowSettings,
            convo = sampleConversation(3, "Work group", "Ana: pushed the fix", groupTitle = "Ana, Ben, Chi"),
            workProfile = true,
            showArchived = false,
            onClick = {}
        )
        ConversationRow(
            context = androidx.compose.ui.platform.LocalContext.current,
            settings = fullRowSettings,
            convo = sampleConversation(4, "Draft thread", "last message", draft = "typing a reply"),
            workProfile = false,
            showArchived = false,
            onClick = {}
        )
    }
}

/** The multi-select bar and the selected/unselected rows it drives (#340). */
@PreviewLightDark
@Preview(name = "Conversation selection", showBackground = true, widthDp = 380)
@Composable
private fun ConversationSelectionPreview() {
    Stage {
        ConversationSelectionBar(
            selectedCount = 2,
            onClear = {},
            onDelete = {},
            onArchive = {},
            onMarkRead = {},
            onSelectAll = {}
        )
        ConversationSelectionBar(
            selectedCount = 2,
            onClear = {},
            onDelete = {},
            onArchive = {},
            onMarkRead = {},
            onSelectAll = {},
            archived = true
        )
        ConversationRow(
            context = androidx.compose.ui.platform.LocalContext.current,
            settings = fullRowSettings,
            convo = sampleConversation(5, "Priya Raman", "Are we still on for tomorrow?", unreadCount = 2),
            workProfile = false,
            showArchived = false,
            onClick = {},
            selectionMode = true,
            selected = true
        )
        ConversationRow(
            context = androidx.compose.ui.platform.LocalContext.current,
            settings = fullRowSettings,
            convo = sampleConversation(6, "+15551239999", "Ok sounds good 👍"),
            workProfile = false,
            showArchived = false,
            onClick = {},
            selectionMode = true,
            selected = false
        )
    }
}

@PreviewLightDark
@Preview(name = "Conversation row (archived, pinned, blocked)", showBackground = true, widthDp = 380)
@Composable
private fun ConversationRowFlagsPreview() {
    // The flag badges share a row, so they are previewed together rather than
    // one at a time; an overlap only shows up when they coexist.
    Stage {
        ConversationRow(
            context = androidx.compose.ui.platform.LocalContext.current,
            settings = fullRowSettings,
            convo = sampleConversation(5, "Pinned thread", "stuck to the top", pinned = true),
            workProfile = false,
            showArchived = false,
            onClick = {}
        )
        ConversationRow(
            context = androidx.compose.ui.platform.LocalContext.current,
            settings = fullRowSettings,
            convo = sampleConversation(6, "Archived thread", "moved out of the inbox", archived = true),
            workProfile = false,
            showArchived = true,
            onClick = {}
        )
        ConversationRow(
            context = androidx.compose.ui.platform.LocalContext.current,
            settings = fullRowSettings,
            convo = sampleConversation(7, "Spam sender", "WIN A PRIZE", blocked = true, unreadCount = 9),
            workProfile = false,
            showArchived = false,
            onClick = {}
        )
    }
}

@PreviewLightDark
@Preview(name = "Swipe action dialog", showBackground = true, widthDp = 380)
@Composable
private fun SwipeActionDialogPreview() {
    Stage {
        SwipeActionDialog(current = SwipeAction.DELETE, onPick = {}, onDismiss = {})
    }
}

@PreviewLightDark
@Preview(name = "Location links dialog", showBackground = true, widthDp = 380)
@Composable
private fun MapProviderDialogPreview() {
    Stage {
        MapProviderDialog(selected = MapProvider.CUSTOM, template = "https://example.org/?lat={lat}&lon={lon}", onPick = { _, _ -> }, onDismiss = {})
    }
}

@PreviewLightDark
@Preview(name = "Change affordance label", showBackground = true, widthDp = 380)
@Composable
private fun ChangeAffordancePreview() {
    // The section heading above the swipe action pickers.
    Stage { ChangeAffordance() }
}

@PreviewLightDark
@Preview(name = "Search scopes", showBackground = true, widthDp = 380)
@Composable
private fun SearchScopeChipsPreview() {
    Stage {
        SearchScopeChips(selected = SearchScope.Unread, onSelect = {})
        SearchScopeChips(selected = SearchScope.All, onSelect = {})
    }
}

@PreviewLightDark
@Preview(name = "Sender auto-cleanup dialog", showBackground = true, widthDp = 380, heightDp = 720)
@Composable
private fun SenderCleanupDialogPreview() {
    Stage {
        com.redpantyhose.messages_minus.ui.SenderCleanupDialog(
            senderName = "PostFinance",
            initial = com.redpantyhose.messages_minus.data.SenderCleanupRule(
                mode = com.redpantyhose.messages_minus.data.SenderCleanupMode.AFTER_TIME,
                minutes = 15
            ),
            onSave = {},
            onDismiss = {}
        )
    }
}

@PreviewLightDark
@Preview(name = "Cleanup destination picker", showBackground = true, widthDp = 380)
@Composable
private fun CleanupDestinationPickerPreview() {
    Stage {
        com.redpantyhose.messages_minus.ui.CleanupDestinationPicker(
            selected = com.redpantyhose.messages_minus.data.CleanupDestination.ARCHIVE,
            enabled = true,
            onSelect = {}
        )
        com.redpantyhose.messages_minus.ui.CleanupDestinationPicker(
            selected = com.redpantyhose.messages_minus.data.CleanupDestination.DELETE,
            enabled = true,
            onSelect = {}
        )
    }
}

@PreviewLightDark
@Preview(name = "Sender auto-cleanup parts", showBackground = true, widthDp = 380)
@Composable
private fun SenderCleanupPartsPreview() {
    Stage {
        val rule = com.redpantyhose.messages_minus.data.SenderCleanupRule(
            mode = com.redpantyhose.messages_minus.data.SenderCleanupMode.KEEP_LAST,
            keepCount = 15
        )
        SheetActionRow(
            androidx.compose.material.icons.Icons.Rounded.Delete,
            "Auto-cleanup",
            MaterialTheme.colorScheme.primary,
            onClick = {},
            subtitle = com.redpantyhose.messages_minus.ui.senderCleanupSummary(rule)
        )
        com.redpantyhose.messages_minus.ui.ChoiceRow("Keep only the last messages", selected = true, onSelect = {})
        com.redpantyhose.messages_minus.ui.CleanupNumberField("Messages", "15", enabled = true) {}
        com.redpantyhose.messages_minus.ui.CleanupNumberField("Days", "0", enabled = false) {}
    }
}

/** Mute (#5): a muted row's bell-off, and the dialog unmuted and muted. */
@PreviewLightDark
@Preview(name = "Mute a chat", showBackground = true, widthDp = 380)
@Composable
private fun ChatMutePreview() {
    Stage {
        ConversationSelectionBar(
            selectedCount = 1,
            onClear = {},
            onDelete = {},
            onArchive = {},
            onMarkRead = {},
            onSelectAll = {},
            allMuted = true
        )
        ConversationRow(
            context = androidx.compose.ui.platform.LocalContext.current,
            settings = fullRowSettings,
            convo = sampleConversation(7, "Priya Raman", "See you at 8 then!")
                .copy(mutedUntil = com.redpantyhose.messages_minus.data.ChatMute.ALWAYS),
            workProfile = false,
            showArchived = false,
            onClick = {}
        )
    }
}

@PreviewLightDark
@Preview(name = "Mute dialog", showBackground = true, widthDp = 380, heightDp = 560)
@Composable
private fun ChatMuteDialogPreview() {
    Stage {
        com.redpantyhose.messages_minus.ui.ChatMuteDialog(
            title = "Mute Priya Raman",
            preselected = com.redpantyhose.messages_minus.data.ChatMute.DEFAULT,
            currentLabel = null,
            onMute = {},
            onUnmute = {},
            onDismiss = {}
        )
    }
}

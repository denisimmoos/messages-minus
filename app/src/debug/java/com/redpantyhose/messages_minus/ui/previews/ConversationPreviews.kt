package com.redpantyhose.messages_minus.ui.previews

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ChatBubble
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
import com.redpantyhose.messages_minus.ui.ExpressiveTab
import com.redpantyhose.messages_minus.ui.ExpressiveTabs
import com.redpantyhose.messages_minus.data.StarredMessage
import com.redpantyhose.messages_minus.ui.SearchScope
import com.redpantyhose.messages_minus.data.CategoryRule
import com.redpantyhose.messages_minus.data.InboxCategory
import com.redpantyhose.messages_minus.data.RuleKind
import com.redpantyhose.messages_minus.ui.AddCategoryRuleForm
import com.redpantyhose.messages_minus.ui.RuleSection
import com.redpantyhose.messages_minus.ui.InboxCategoryChip
import com.redpantyhose.messages_minus.ui.InboxCategoryChips
import com.redpantyhose.messages_minus.ui.SearchScopeChips
import com.redpantyhose.messages_minus.ui.SheetActionRow
import com.redpantyhose.messages_minus.ui.StarredHitRow
import com.redpantyhose.messages_minus.ui.StartChatFab
import com.redpantyhose.messages_minus.ui.SwipeActionDialog
import com.redpantyhose.messages_minus.R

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
            archivingEnabled = true,
            onClear = {},
            onDelete = {},
            onArchive = {},
            onSelectAll = {}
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
@Preview(name = "Change affordance label", showBackground = true, widthDp = 380)
@Composable
private fun ChangeAffordancePreview() {
    // The section heading above the swipe action pickers.
    Stage { ChangeAffordance() }
}

@PreviewLightDark
@Preview(name = "Connected tabs", showBackground = true, widthDp = 380)
@Composable
private fun ExpressiveTabsPreview() {
    Stage {
        ExpressiveTabs(
            tabs = listOf(
                ExpressiveTab(R.string.trash_tab_conversations, Icons.Rounded.ChatBubble),
                ExpressiveTab(R.string.trash_tab_messages, Icons.AutoMirrored.Rounded.Chat)
            ),
            selected = 0,
            onSelect = {}
        )
    }
}


@PreviewLightDark
@Preview(name = "Search scopes", showBackground = true, widthDp = 380)
@Composable
private fun SearchScopeChipsPreview() {
    Stage {
        SearchScopeChips(selected = SearchScope.Starred, onSelect = {})
        SearchScopeChips(selected = SearchScope.All, onSelect = {})
    }
}

@PreviewLightDark
@Preview(name = "Search filter chips", showBackground = true, widthDp = 380)
@Composable
private fun SearchFilterChipsPreview() {
    val resolved = com.redpantyhose.messages_minus.ui.rememberSearchQueryFilters(
        "from:\"Kami 0910\" has:attachment before:2026/11/1 invoices",
        com.redpantyhose.messages_minus.data.CalendarSystem.GREGORIAN
    )
    Stage {
        com.redpantyhose.messages_minus.ui.SearchFilterChips(resolved, onRemove = {})
    }
}

@PreviewLightDark
@Preview(name = "Add category rule", showBackground = true, widthDp = 380)
@Composable
private fun AddCategoryRuleFormPreview() {
    Stage {
        AddCategoryRuleForm(onCancel = {}, onAdd = { _, _, _ -> })
    }
}

@PreviewLightDark
@Preview(name = "Rule sections", showBackground = true, widthDp = 380)
@Composable
private fun RuleSectionPreview() {
    Stage {
        RuleSection(
            category = InboxCategory.TRANSACTIONS,
            rules = listOf(
                CategoryRule(1, RuleKind.KEYWORD, "invoice", InboxCategory.TRANSACTIONS),
                CategoryRule(2, RuleKind.SENDER, "HDFCBK", InboxCategory.TRANSACTIONS)
            ),
            onDelete = {}
        )
        RuleSection(category = InboxCategory.OTP, rules = emptyList(), onDelete = {})
    }
}

@PreviewLightDark
@Preview(name = "Inbox categories", showBackground = true, widthDp = 380)
@Composable
private fun InboxCategoryChipsPreview() {
    Stage {
        InboxCategoryChips(selected = null, onSelect = {})
        InboxCategoryChips(selected = InboxCategory.TRANSACTIONS, onSelect = {})
        InboxCategoryChips(selected = InboxCategory.OTP, onSelect = {})
        InboxCategoryChip(label = "Personal", selected = true, onClick = {})
    }
}

@PreviewLightDark
@Preview(name = "Starred hit (RTL + LTR)", showBackground = true, widthDp = 380)
@Composable
private fun StarredHitRowPreview() {
    Stage {
        StarredHitRow(
            hit = StarredMessage(
                messageId = 1,
                conversationId = 1,
                body = "🎁ام هر ماه، هدیه ویژه همراه اول برای 8",
                timestamp = 1_790_000_000_000,
                isMe = false,
                chatName = "MCI Offers",
                address = "+9830000",
                locked = false
            ),
            now = 1_790_000_600_000,
            onClick = {}
        )
        StarredHitRow(
            hit = StarredMessage(
                messageId = 2,
                conversationId = 2,
                body = "Booked the table for seven, see you there",
                timestamp = 1_790_000_000_000,
                isMe = true,
                chatName = "Sara",
                address = "+989120001111",
                locked = false
            ),
            now = 1_790_000_600_000,
            onClick = {}
        )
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
        com.redpantyhose.messages_minus.ui.CleanupModeRow("Keep only the last messages", selected = true) {}
        com.redpantyhose.messages_minus.ui.CleanupNumberField("Messages", "15", enabled = true) {}
        com.redpantyhose.messages_minus.ui.CleanupNumberField("Days", "0", enabled = false) {}
    }
}

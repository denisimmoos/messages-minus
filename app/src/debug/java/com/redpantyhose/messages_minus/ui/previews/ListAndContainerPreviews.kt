package com.redpantyhose.messages_minus.ui.previews

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import com.redpantyhose.messages_minus.data.SwipeAction
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import com.redpantyhose.messages_minus.ui.EmptyFolder
import com.redpantyhose.messages_minus.ui.GroupedRowList
import com.redpantyhose.messages_minus.ui.ImageBubble
import com.redpantyhose.messages_minus.ui.MmsSupportScreen
import com.redpantyhose.messages_minus.ui.RowPosition
import com.redpantyhose.messages_minus.ui.SettingsGroup
import com.redpantyhose.messages_minus.ui.SettingsRow
import com.redpantyhose.messages_minus.ui.SettingsSectionHeader
import com.redpantyhose.messages_minus.ui.SwipeActionsScreen

@PreviewLightDark
@Preview(name = "Settings group (new UI)", showBackground = true, widthDp = 380)
@Composable
private fun SettingsGroupPreview() {
    // The new UI separates the gap from the rounding, so the two containers are
    // previewed separately: SettingsGroup owns the gap, GroupedRowList the card.
    Stage {
        SettingsGroup {
            SettingsRow(title = "Notifications", position = RowPosition.FIRST, onClick = {})
            SettingsRow(title = "Notification sound", position = RowPosition.LAST, onClick = {})
        }
        GroupedRowList {
            SettingsRow(title = "Linked devices", position = RowPosition.FIRST, onClick = {})
            SettingsRow(title = "Storage", position = RowPosition.MIDDLE, onClick = {})
            SettingsRow(title = "Help", position = RowPosition.LAST, onClick = {})
        }
    }
}

@PreviewLightDark
@Preview(name = "Settings: About card and headed groups", showBackground = true, widthDp = 380)
@Composable
private fun SettingsSectionsPreview() {
    Stage {
        SettingsGroup {
            SettingsRow(
                title = "About",
                subtitle = "Version 0.9.0-beta (90)",
                position = RowPosition.SINGLE,
                emphasized = true,
                onClick = {}
            )
            SettingsSectionHeader("Chats")
            SettingsRow(title = "Inbox settings", position = RowPosition.FIRST, onClick = {})
            SettingsRow(
                title = "Scheduled messages",
                subtitle = "No scheduled messages",
                position = RowPosition.LAST,
                onClick = {}
            )
            SettingsSectionHeader("Privacy")
            SettingsRow(title = "App lock", position = RowPosition.FIRST, checked = true, onChecked = {})
            SettingsRow(title = "Privacy mode", position = RowPosition.LAST, checked = false, onChecked = {})
        }
    }
}

@PreviewLightDark
@Preview(name = "Image bubble", showBackground = true, widthDp = 380)
@Composable
private fun ImageBubblePreview() {
    // A content:// URI with no provider behind it: the point is the bubble's
    // shape, caption layout and corner handling, not the decoded bitmap, which
    // a preview has no file access to load anyway.
    Stage {
        ImageBubble(uri = "", isMe = false)
        ImageBubble(uri = "", isMe = true)
    }
}

@PreviewLightDark
@Preview(name = "Spam: chats", showBackground = true, widthDp = 380, heightDp = 560)
@Composable
private fun SpamConversationsTabPreview() {
    Stage {
        com.redpantyhose.messages_minus.ui.FolderChatList(
            conversations = listOf(
                sampleConversation(1, "WINNER", "You have won a prize", blocked = true, unreadCount = 4),
                sampleConversation(2, "Offers", "50% off today only", blocked = true)
            ),
            selected = emptySet(),
            listState = androidx.compose.foundation.lazy.rememberLazyListState(),
            onOpen = {},
            onToggle = {}
        )
    }
}

@PreviewLightDark
@Preview(name = "Trash empty state", showBackground = true, widthDp = 380, heightDp = 400)
@Composable
private fun TrashEmptyStatePreview() {
    Stage {
        EmptyFolder(
            icon = Icons.Outlined.DeleteOutline,
            title = "Trash is empty",
            message = "Deleted messages and conversations stay here for 30 days."
        )
    }
}

@PreviewLightDark
@Preview(name = "MMS support check", showBackground = true, widthDp = 380, heightDp = 560)
@Composable
private fun MmsSupportPreview() {
    // Reads the real carrier config, which a preview cannot reach, so this
    // renders the no-SIMs state. That state is worth pinning: it is what a
    // device with no SIMs shows, and it is easy to break the branch on.
    Stage {
        MmsSupportScreen(onBack = {})
    }
}

@PreviewLightDark
@Preview(name = "Swipe actions", showBackground = true, widthDp = 380)
@Composable
private fun SwipeActionsPreview() {
    Stage {
        SwipeActionsScreen(
            leftAction = SwipeAction.ARCHIVE,
            rightAction = SwipeAction.DELETE,
            onLeftChange = {},
            onRightChange = {},
            onBack = {}
        )
    }
}

package com.redpantyhose.messages_minus.ui.previews

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.redpantyhose.messages_minus.crash.CrashReportDialog
import com.redpantyhose.messages_minus.diagnostics.DiagnosticsDialog
import com.redpantyhose.messages_minus.ui.ArchiveInboundChoiceDialog
import com.redpantyhose.messages_minus.ui.AutoDeleteDurationAction
import com.redpantyhose.messages_minus.data.BlockedNumber
import com.redpantyhose.messages_minus.ui.SpammersDialog
import com.redpantyhose.messages_minus.ui.MarkAsSpamDialog
import com.redpantyhose.messages_minus.ui.ChoiceRow
import com.redpantyhose.messages_minus.ui.SpammerRow
import com.redpantyhose.messages_minus.data.SpamMode
import com.redpantyhose.messages_minus.ui.DetailActionButton
import com.redpantyhose.messages_minus.ui.DetailCardRow
import com.redpantyhose.messages_minus.ui.DetailsLoading
import com.redpantyhose.messages_minus.ui.DetailsTopBar
import com.redpantyhose.messages_minus.ui.EmptyFolder
import com.redpantyhose.messages_minus.ui.GroupedRowCard
import com.redpantyhose.messages_minus.ui.ImportChoiceCard
import com.redpantyhose.messages_minus.ui.PermanentDeleteConfirmDialog
import com.redpantyhose.messages_minus.ui.SchedulePicker
import com.redpantyhose.messages_minus.ui.RowPosition
import com.redpantyhose.messages_minus.ui.SettingsFooter
import com.redpantyhose.messages_minus.ui.SettingsScaffold

@PreviewLightDark
@Preview(name = "Contact details loading", showBackground = true, widthDp = 380)
@Composable
private fun DetailsLoadingPreview() {
    Stage {
        DetailsLoading(onBack = {})
    }
}

@PreviewLightDark
@Preview(name = "Details top bar", showBackground = true, widthDp = 380)
@Composable
private fun DetailsTopBarPreview() {
    Stage {
        DetailsTopBar(onBack = {})
    }
}

@PreviewLightDark
@Preview(name = "Contact detail rows", showBackground = true, widthDp = 380)
@Composable
private fun DetailRowsPreview() {
    Stage {
        DetailCardRow(Icons.Rounded.Person, "Priya Raman")
        DetailCardRow(Icons.Rounded.Call, "Call", onClick = {})
        DetailCardRow(
            Icons.Rounded.Flag,
            "Blocked",
            titleColor = MaterialTheme.colorScheme.error,
            iconColor = MaterialTheme.colorScheme.error
        )
        DetailCardRow(
            Icons.AutoMirrored.Rounded.Chat,
            "Send message",
            onClick = {},
            trailing = { DetailActionButton(Icons.Rounded.Call, "Call", {}) }
        )
    }
}

@PreviewLightDark
@Preview(name = "Detail action buttons", showBackground = true, widthDp = 380)
@Composable
private fun DetailActionButtonsPreview() {
    Stage {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            DetailActionButton(Icons.Rounded.Call, "Call") {}
            DetailActionButton(Icons.AutoMirrored.Rounded.Chat, "Message") {}
            DetailActionButton(Icons.Rounded.DeleteForever, "Delete", onClick = {})
        }
    }
}

@PreviewLightDark
@Preview(name = "Settings scaffold", showBackground = true, widthDp = 380, heightDp = 300)
@Composable
private fun SettingsScaffoldPreview() {
    // The scaffold only exists to supply the top bar, so it is previewed with
    // a body to confirm the content insets sit below the bar.
    Stage {
        SettingsScaffold(title = "Advanced settings", onBack = {}) {
            SettingsFooter("Content is inset below the top bar.")
        }
    }
}

@PreviewLightDark
@Preview(name = "Settings grouped cards", showBackground = true, widthDp = 380)
@Composable
private fun GroupedRowCardPreview() {
    // Each RowPosition decides which corners soften, so a run of them is shown
    // together: the seam between two cards is the thing being checked.
    Stage {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            listOf(
                RowPosition.FIRST,
                RowPosition.MIDDLE,
                RowPosition.MIDDLE,
                RowPosition.LAST
            ).forEach { position ->
                GroupedRowCard(position) {
                    SettingsFooter("position = ${position.name.lowercase()}")
                }
            }
        }
    }
}

@PreviewLightDark
@Preview(name = "Import choices", showBackground = true, widthDp = 380)
@Composable
private fun ImportChoiceCardPreview() {
    Stage {
        Column {
            ImportChoiceCard(
                title = "Add to my messages",
                subtitle = "Keeps what you have and adds the chats and messages from the backup",
                onClick = {}
            )
            ImportChoiceCard(
                title = "Replace all",
                subtitle = "Deletes your current messages and restores the backup",
                destructive = true,
                onClick = {}
            )
        }
    }
}

@PreviewLightDark
@Preview(name = "Spammers dialog", showBackground = true, widthDp = 380)
@Composable
private fun SpammersDialogPreview() {
    Stage {
        SpammersDialog(
            spammers = (1..12).map { i ->
                BlockedNumber(
                    id = i.toLong(),
                    number = "+1555123%04d".format(i),
                    mode = if (i % 3 == 0) SpamMode.KEEP else SpamMode.DELETE,
                    arrivals = i
                )
            },
            nameFor = { if (it.endsWith("1")) "Promo Deals" else null },
            onUnblock = {},
            onUndo = {},
            onDismiss = {}
        )
    }
}

@PreviewLightDark
@Preview(name = "Mark as spam dialog", showBackground = true, widthDp = 380)
@Composable
private fun MarkAsSpamDialogPreview() {
    Stage {
        MarkAsSpamDialog(senderName = "+1 555-123-0001", onConfirm = { _, _ -> }, onDismiss = {})
    }
}

@PreviewLightDark
@Preview(name = "Spam rows", showBackground = true, widthDp = 380)
@Composable
private fun SpamRowsPreview() {
    Stage {
        ChoiceRow("Delete as they arrive", selected = true, onSelect = {}, hint = "Never stored, no notification")
        SpammerRow("Promo Deals", "Marked 20 Dec 2026 · deleted on arrival · 3 since", "Unblock", onAction = {})
    }
}

@PreviewLightDark
@Preview(name = "Permanent delete confirmation", showBackground = true, widthDp = 380)
@Composable
private fun PermanentDeleteConfirmDialogPreview() {
    Stage { PermanentDeleteConfirmDialog(onConfirm = {}, onDismiss = {}) }
}

@PreviewLightDark
@Composable
private fun PermanentDeleteManyConfirmDialogPreview() {
    Stage { PermanentDeleteConfirmDialog(onConfirm = {}, onDismiss = {}, count = 5) }
}

@PreviewLightDark
@Preview(name = "Crash report dialog", showBackground = true, widthDp = 380)
@Composable
private fun CrashReportDialogPreview() {
    Stage { CrashReportDialog(reportCount = 3, onExportZip = {}, onCopy = {}, onDelete = {}) }
}

@PreviewLightDark
@Preview(name = "Archive inbound choice", showBackground = true, widthDp = 380)
@Composable
private fun ArchiveInboundChoiceDialogPreview() {
    Stage { ArchiveInboundChoiceDialog(onBringToInbox = {}, onKeepArchived = {}) }
}

@PreviewLightDark
@Preview(name = "Diagnostics dialog", showBackground = true, widthDp = 380, heightDp = 620)
@Composable
private fun DiagnosticsDialogPreview() {
    Stage {
        DiagnosticsDialog(
            report = """
                App version: 1.0.27
                Default SMS handler: true
                Device: vivo I2214 (Android 16, SDK 36)
                SIM 1: Jio
                  MCC/MNC: 40445
                  enabledMMS: true
                  maxMessageSize: 10485760
                SIM 2: Airtel
                  MCC/MNC: 40402
                  enabledMMS: absent
                  maxMessageSize: null
            """.trimIndent(),
            onCopy = {},
            onDismiss = {}
        )
    }
}

@PreviewLightDark
@Preview(name = "Auto delete durations", showBackground = true, widthDp = 380)
@Composable
private fun AutoDeleteDurationPreview() {
    Stage {
        // Inactive and active side by side: the active state is the only
        // difference, so it is easier to see wrong in a pair.
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(7, 30, 90).forEach { days ->
                AutoDeleteDurationAction(days, active = days == 30) {}
            }
        }
    }
}

@PreviewLightDark
@Preview(name = "Folder: messages per sender", showBackground = true, widthDp = 380, heightDp = 420)
@Composable
private fun CleanedUpMessagesPreview() {
    Stage {
        com.redpantyhose.messages_minus.ui.FolderTabs(chatCount = 3, messageCount = 4, showMessages = true, onShowMessages = {})
        com.redpantyhose.messages_minus.ui.CleanedUpMessagesList(
            messages = sampleCleanedMessages,
            hint = "Messages you archived, or that Auto-cleanup moved here.",
            emptyText = "No archived messages",
            onRestore = {},
            onDeleteForever = {},
            onRestoreChat = {}
        )
    }
}

private val sampleCleanedMessages = listOf(
    sampleTrashedMessage(1, "PostFinance", "Your code is 482913. Valid for 5 minutes.", conversationId = 10),
    sampleTrashedMessage(2, "PostFinance", "Your code is 120554. Valid for 5 minutes.", conversationId = 10),
    sampleTrashedMessage(3, "PostFinance", "Thanks", conversationId = 10, isMe = true),
    sampleTrashedMessage(4, "DHL Express", "Your parcel arrives today 10:00 to 14:00.", conversationId = 20)
)

@PreviewLightDark
@Preview(name = "Folder: sender row", showBackground = true, widthDp = 380)
@Composable
private fun CleanedSenderRowPreview() {
    Stage {
        com.redpantyhose.messages_minus.ui.CleanedSenderRow(
            thread = com.redpantyhose.messages_minus.data.CleanedThreads.group(sampleCleanedMessages).first(),
            onClick = {}
        )
    }
}

@PreviewLightDark
@Preview(name = "Folder: one sender's messages", showBackground = true, widthDp = 380, heightDp = 520)
@Composable
private fun CleanedThreadViewPreview() {
    Stage {
        com.redpantyhose.messages_minus.ui.CleanedThreadView(
            messages = com.redpantyhose.messages_minus.data.CleanedThreads.messagesOf(sampleCleanedMessages, 10),
            onBack = {},
            onRestore = {},
            onDeleteForever = {},
            onRestoreChat = {}
        )
    }
}

@PreviewLightDark
@Preview(name = "Folder: a chat in Spam", showBackground = true, widthDp = 380, heightDp = 520)
@Composable
private fun FolderThreadViewPreview() {
    Stage {
        com.redpantyhose.messages_minus.ui.FolderThreadView(
            messages = com.redpantyhose.messages_minus.data.CleanedThreads.messagesOf(sampleCleanedMessages, 20),
            onBack = {},
            deleteLabel = "Delete all",
            onDelete = {},
            primaryLabel = "Not spam",
            onPrimary = {}
        )
    }
}

@PreviewLightDark
@Preview(name = "Folder: a group's and a sender's picture", showBackground = true, widthDp = 380)
@Composable
private fun FolderAvatarPreview() {
    Stage {
        com.redpantyhose.messages_minus.ui.FolderAvatar(sampleTrashedMessage(5, "Priya Raman", "", groupTitle = "Priya, Marco"))
        com.redpantyhose.messages_minus.ui.FolderAvatar(sampleTrashedMessage(6, "Marco", ""))
    }
}

@PreviewLightDark
@Preview(name = "Folder: a group in Trash", showBackground = true, widthDp = 380, heightDp = 520)
@Composable
private fun FolderGroupThreadPreview() {
    Stage {
        com.redpantyhose.messages_minus.ui.FolderThreadView(
            messages = listOf(sampleTrashedMessage(5, "Priya Raman", "See you there", groupTitle = "Hiking club")),
            onBack = {},
            deleteLabel = "Delete forever",
            onDelete = {},
            primaryLabel = "Restore",
            onPrimary = {}
        )
    }
}

@PreviewLightDark
@Preview(name = "Folder: chats with one selected", showBackground = true, widthDp = 380, heightDp = 360)
@Composable
private fun FolderChatListPreview() {
    Stage {
        com.redpantyhose.messages_minus.ui.FolderSelectionBar(
            count = 1,
            primaryIcon = Icons.AutoMirrored.Rounded.Undo,
            primaryLabel = "Restore",
            onPrimary = {},
            onDelete = {},
            onSelectAll = {},
            onClear = {}
        )
        com.redpantyhose.messages_minus.ui.FolderHint("Deleted conversations are permanently removed after 30 days")
        com.redpantyhose.messages_minus.ui.FolderChatList(
            conversations = listOf(
                sampleConversation(1, "Priya Raman", "See you at the station at 7"),
                sampleConversation(2, "Marco", "Thanks, got it!")
            ),
            selected = setOf(1L),
            listState = androidx.compose.foundation.lazy.rememberLazyListState(),
            onOpen = {},
            onToggle = {}
        )
    }
}

@PreviewLightDark
@Preview(name = "Folder: restore blocked", showBackground = true, widthDp = 380, heightDp = 400)
@Composable
private fun RestoreBlockedDialogPreview() {
    Stage {
        com.redpantyhose.messages_minus.ui.RestoreBlockedDialog(
            block = com.redpantyhose.messages_minus.data.MessageRestoreGuard.Block.CHAT_ARCHIVED,
            onRestoreChat = {},
            onDismiss = {}
        )
    }
}

@PreviewLightDark
@Preview(name = "Folder: no messages", showBackground = true, widthDp = 380, heightDp = 200)
@Composable
private fun CleanedUpMessagesEmptyPreview() {
    Stage {
        com.redpantyhose.messages_minus.ui.CleanedUpMessagesList(
            messages = emptyList(),
            hint = "",
            emptyText = "No archived messages",
            onRestore = {},
            onDeleteForever = {},
            onRestoreChat = {}
        )
    }
}

@PreviewLightDark
@Preview(name = "Empty states", showBackground = true, widthDp = 380, heightDp = 300)
@Composable
private fun EmptyStatesPreview() {
    Stage {
        EmptyFolder(Icons.Rounded.Flag, "Nothing is blocked")
        EmptyFolder(Icons.Rounded.DeleteForever, "Trash is empty")
    }
}

@PreviewLightDark
@Preview(name = "Schedule picker", showBackground = true, widthDp = 380)
@Composable
private fun SchedulePickerPreview() {
    Stage { SchedulePicker(initial = SAMPLE_TS, onSchedule = {}, onDismiss = {}) }
}

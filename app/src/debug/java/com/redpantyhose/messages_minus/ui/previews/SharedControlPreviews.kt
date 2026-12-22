package com.redpantyhose.messages_minus.ui.previews

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import com.redpantyhose.messages_minus.ui.BackButton
import com.redpantyhose.messages_minus.ui.BareSearchField
import com.redpantyhose.messages_minus.ui.CardDialog
import com.redpantyhose.messages_minus.ui.ChoiceRow
import com.redpantyhose.messages_minus.ui.ConfirmDeleteDialog
import com.redpantyhose.messages_minus.ui.ContactNumberText
import com.redpantyhose.messages_minus.ui.DeleteChatsDialog
import com.redpantyhose.messages_minus.ui.HeaderSearchField
import com.redpantyhose.messages_minus.ui.HintedTextField
import com.redpantyhose.messages_minus.ui.SettingsTopBar
import com.redpantyhose.messages_minus.ui.StartChatTopBar
import com.redpantyhose.messages_minus.ui.ToRow

@PreviewLightDark
@Preview(name = "Bars and fields", showBackground = true, widthDp = 380)
@Composable
private fun BarsAndFieldsPreview() {
    Stage {
        Column {
            SettingsTopBar("Settings", onBack = {})
            StartChatTopBar("New chat", onBack = {})
            BackButton(onBack = {})
            HeaderSearchField("", {}, "Search conversations", Modifier.fillMaxWidth())
            BareSearchField("Anna", {}, "Search contacts", Modifier.fillMaxWidth())
            ToRow { HintedTextField(remember { TextFieldState() }, "Name or number", Modifier.weight(1f)) }
            ContactNumberText("+41791234567")
        }
    }
}

@PreviewLightDark
@Preview(name = "Dialog choices", showBackground = true, widthDp = 380)
@Composable
private fun ChoiceRowPreview() {
    Stage {
        Column {
            ChoiceRow("System", selected = true, onSelect = {})
            ChoiceRow("Dark", selected = false, onSelect = {})
        }
    }
}

@PreviewLightDark
@Preview(name = "Confirm delete", showBackground = true, widthDp = 380, heightDp = 320)
@Composable
private fun ConfirmDeletePreview() {
    Stage { ConfirmDeleteDialog("Empty trash", "Delete 3 items forever?", onConfirm = {}, onDismiss = {}) }
}

@PreviewLightDark
@Preview(name = "Delete chats", showBackground = true, widthDp = 380, heightDp = 320)
@Composable
private fun DeleteChatsPreview() {
    Stage {
        DeleteChatsDialog(
            listOf(sampleConversation(1, "Anna", "See you at 8")),
            cascade = "2 archived messages go too.",
            onConfirm = {},
            onDismiss = {}
        )
    }
}

@PreviewLightDark
@Preview(name = "Card dialog", showBackground = true, widthDp = 380, heightDp = 320)
@Composable
private fun CardDialogPreview() {
    Stage { CardDialog("Licences", onDismiss = {}) { Text("Apache 2.0") } }
}

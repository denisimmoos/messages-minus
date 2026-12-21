package com.redpantyhose.messages_minus.ui.previews

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import com.redpantyhose.messages_minus.data.CopyConfig
import com.redpantyhose.messages_minus.data.OtpRule
import com.redpantyhose.messages_minus.data.OwnPattern
import com.redpantyhose.messages_minus.ui.OtpPatternsScreen
import com.redpantyhose.messages_minus.ui.OwnPatternDialog
import com.redpantyhose.messages_minus.ui.OwnPatternsSection
import com.redpantyhose.messages_minus.ui.PatternSheet
import com.redpantyhose.messages_minus.ui.PatternSheetBody
import com.redpantyhose.messages_minus.ui.PatternSheetContent
import com.redpantyhose.messages_minus.ui.PatternLink
import com.redpantyhose.messages_minus.ui.PatternText
import com.redpantyhose.messages_minus.ui.TapToCopyScreen
import com.redpantyhose.messages_minus.ui.theme.MessagesTheme

private val sampleOwn = listOf(
    OwnPattern(1, "Bank TAN", """(?i)TAN:\s*(\d{6})"""),
    OwnPattern(2, "Parking code", """(?i)parkcode\s+([A-Z0-9]{5})""", enabled = false),
    OwnPattern(3, "Ticket", """TICKET-\d+""", link = "https://tickets.example.com/{match}"),
)

@PreviewLightDark
@Composable
private fun TapToCopyScreenPreview() {
    MessagesTheme(mode = "system") {
        TapToCopyScreen(
            config = CopyConfig(own = sampleOwn), onBack = {}, onOpenOtp = {}, onOtpLongPress = {}, onAutoCopy = {}, onTypeToggle = { _, _ -> }, onTypeLongPress = {},
            onOwnLongPress = {}, onAdd = {}, onEdit = {}, onToggle = { _, _ -> }, onDelete = {}
        )
    }
}

@PreviewLightDark
@Composable
private fun OwnPatternsSectionPreview() {
    MessagesTheme(mode = "system") {
        OwnPatternsSection(sampleOwn, onLongPress = {}, onAdd = {}, onEdit = {}, onToggle = { _, _ -> }, onDelete = {})
    }
}

@PreviewLightDark
@Composable
private fun OtpPatternsScreenPreview() {
    MessagesTheme(mode = "system") {
        OtpPatternsScreen(off = setOf(OtpRule.LONE_NUMBER), onBack = {}, onToggle = { _, _ -> }, onLongPress = {})
    }
}

@PreviewLightDark
@Composable
private fun OwnPatternDialogPreview() {
    MessagesTheme(mode = "system") { OwnPatternDialog(initial = sampleOwn[0], onSave = { _, _, _ -> }, onDismiss = {}) }
}

@PreviewLightDark
@Composable
private fun OwnPatternLinkDialogPreview() {
    MessagesTheme(mode = "system") { OwnPatternDialog(initial = sampleOwn[2], onSave = { _, _, _ -> }, onDismiss = {}) }
}

@PreviewLightDark
@Composable
private fun PatternSheetBodyPreview() {
    MessagesTheme(mode = "system") {
        PatternSheetBody(
            PatternSheetContent("IBANs", "Built-in, read-only.", listOf("IBAN" to """\b[A-Z]{2}\d{2}[A-Z0-9]{11,30}\b""")),
            onCopy = {}, onDismiss = {}
        )
    }
}

@PreviewLightDark
@Composable
private fun PatternTextPreview() {
    MessagesTheme(mode = "system") { PatternText("""(?<!\d)(\d{6})(?!\d)""") }
}

@PreviewLightDark
@Composable
private fun PatternSheetPreview() {
    MessagesTheme(mode = "system") {
        PatternSheet(PatternSheetContent("IBANs", "Built-in, read-only.", emptyList()), onCopy = {}, onDismiss = {})
    }
}

@PreviewLightDark
@Composable
private fun PhoneNumberActionsDialogPreview() {
    MessagesTheme(mode = "system") { com.redpantyhose.messages_minus.ui.PhoneNumberActionsDialog("0791234567", onDismiss = {}) }
}

@PreviewLightDark
@Composable
private fun PatternLinkPreview() {
    MessagesTheme(mode = "system") { PatternLink("https://tickets.example.com/{match}") }
}

package com.redpantyhose.messages_minus.ui.previews

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import com.redpantyhose.messages_minus.data.PermissionStatus
import com.redpantyhose.messages_minus.data.PermissionStatus.Permission
import com.redpantyhose.messages_minus.ui.PermissionGroups
import com.redpantyhose.messages_minus.ui.PermissionRow
import com.redpantyhose.messages_minus.ui.PermissionSetupScreen
import com.redpantyhose.messages_minus.ui.PermissionState
import com.redpantyhose.messages_minus.ui.PermissionsMissingBanner
import com.redpantyhose.messages_minus.ui.PermissionsScreen
import com.redpantyhose.messages_minus.ui.RowPosition
import com.redpantyhose.messages_minus.ui.ScheduleLateDialog
import com.redpantyhose.messages_minus.ui.theme.MessagesTheme

/** Exact alarms and location off: one needed and one optional permission missing. */
private val sampleRows = PermissionStatus.rows { it != Permission.EXACT_ALARMS && it != Permission.LOCATION }

@PreviewLightDark
@Composable
private fun PermissionsScreenPreview() {
    MessagesTheme(mode = "system") {
        PermissionsScreen(rows = sampleRows, onBack = {}, onOpen = {})
    }
}

@PreviewLightDark
@Composable
private fun PermissionsMissingBannerPreview() {
    MessagesTheme(mode = "system") { PermissionsMissingBanner() }
}

@PreviewLightDark
@Composable
private fun PermissionGroupsPreview() {
    MessagesTheme(mode = "system") { PermissionGroups(rows = sampleRows, onOpen = {}) }
}

@PreviewLightDark
@Composable
private fun PermissionRowPreview() {
    MessagesTheme(mode = "system") {
        PermissionRow(
            row = PermissionStatus.Row(Permission.EXACT_ALARMS, allowed = false),
            position = RowPosition.SINGLE,
            onOpen = {}
        )
    }
}

@PreviewLightDark
@Composable
private fun PermissionStatePreview() {
    MessagesTheme(mode = "system") {
        PermissionState(row = PermissionStatus.Row(Permission.NOTIFICATIONS, allowed = true), onAllow = {})
    }
}

@PreviewLightDark
@Composable
private fun PermissionStateApproximatePreview() {
    MessagesTheme(mode = "system") {
        PermissionState(
            row = PermissionStatus.Row(Permission.LOCATION, allowed = true, partial = true),
            onAllow = {}
        )
    }
}

@PreviewLightDark
@Composable
private fun PermissionSetupScreenPreview() {
    MessagesTheme(mode = "system") {
        PermissionSetupScreen(rows = sampleRows, onOpen = {}, onLater = {}, onContinue = {})
    }
}

@PreviewLightDark
@Composable
private fun ScheduleLateDialogPreview() {
    MessagesTheme(mode = "system") {
        ScheduleLateDialog(onAllow = {}, onScheduleAnyway = {}, onDismiss = {})
    }
}

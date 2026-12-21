package com.redpantyhose.messages_minus.ui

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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.redpantyhose.messages_minus.AppViewModel
import com.redpantyhose.messages_minus.R
import com.redpantyhose.messages_minus.data.PermissionProbe
import com.redpantyhose.messages_minus.data.PermissionStatus
import com.redpantyhose.messages_minus.data.PermissionStatus.Permission

/** What each permission is called and what it is for, in page order. */
internal object PermissionLabels {
    fun title(permission: Permission): Int = when (permission) {
        Permission.DEFAULT_SMS -> R.string.permission_default_sms
        Permission.NOTIFICATIONS -> R.string.permission_notifications
        Permission.EXACT_ALARMS -> R.string.permission_exact_alarms
        Permission.FULL_SCREEN -> R.string.permission_full_screen
        Permission.CONTACTS -> R.string.permission_contacts
        Permission.PHONE -> R.string.permission_phone
        Permission.LOCATION -> R.string.permission_location
    }

    fun purpose(permission: Permission): Int = when (permission) {
        Permission.DEFAULT_SMS -> R.string.permission_default_sms_desc
        Permission.NOTIFICATIONS -> R.string.permission_notifications_desc
        Permission.EXACT_ALARMS -> R.string.permission_exact_alarms_desc
        Permission.FULL_SCREEN -> R.string.permission_full_screen_desc
        Permission.CONTACTS -> R.string.permission_contacts_desc
        Permission.PHONE -> R.string.permission_phone_desc
        Permission.LOCATION -> R.string.permission_location_desc
    }

    fun icon(permission: Permission): ImageVector = when (permission) {
        Permission.DEFAULT_SMS -> Icons.AutoMirrored.Rounded.Chat
        Permission.NOTIFICATIONS -> Icons.Rounded.Notifications
        Permission.EXACT_ALARMS -> Icons.Rounded.Schedule
        Permission.FULL_SCREEN -> Icons.Rounded.Info
        Permission.CONTACTS -> Icons.Rounded.Person
        Permission.PHONE -> Icons.Rounded.Phone
        Permission.LOCATION -> Icons.Rounded.LocationOn
    }
}

/** The permission rows, read again each time the app comes back from Android's pages. */
@Composable
internal fun rememberPermissionRows(): List<PermissionStatus.Row> {
    val context = LocalContext.current
    var rows by remember { mutableStateOf(PermissionProbe.rows(context)) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) rows = PermissionProbe.rows(context)
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    return rows
}

/** Settings › Permissions (#28). */
@Composable
fun PermissionsSettingsScreen(vm: AppViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val rows = rememberPermissionRows()
    BackHandler(onBack = onBack)
    PermissionsScreen(rows = rows, onBack = onBack, onOpen = { PermissionProbe.open(context, it) })
}

@Composable
internal fun PermissionsScreen(
    rows: List<PermissionStatus.Row>,
    onBack: () -> Unit,
    onOpen: (Permission) -> Unit
) {
    SettingsScaffold(title = stringResource(R.string.settings_permissions_title), onBack = onBack) {
        if (PermissionStatus.missingNeeded(rows).isNotEmpty()) {
            PermissionsMissingBanner()
            Spacer(Modifier.height(SettingsLayout.ROW_GAP))
        }
        PermissionGroups(rows, onOpen)
        SettingsFooter(stringResource(R.string.permissions_footer))
    }
}

@Composable
internal fun PermissionsMissingBanner() {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Rounded.ErrorOutline, contentDescription = null)
            Text(
                stringResource(R.string.permissions_needed_off),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
internal fun PermissionGroups(rows: List<PermissionStatus.Row>, onOpen: (Permission) -> Unit) {
    val needed = rows.filter { it.permission.needed }
    val optional = rows.filterNot { it.permission.needed }
    SettingsSectionHeader(stringResource(R.string.permissions_section_needed))
    needed.forEachIndexed { i, row -> PermissionRow(row, positionOf(i, needed.size), onOpen) }
    SettingsSectionHeader(stringResource(R.string.permissions_section_optional))
    optional.forEachIndexed { i, row -> PermissionRow(row, positionOf(i, optional.size), onOpen) }
}

private fun positionOf(index: Int, size: Int): RowPosition = when {
    size == 1 -> RowPosition.SINGLE
    index == 0 -> RowPosition.FIRST
    index == size - 1 -> RowPosition.LAST
    else -> RowPosition.MIDDLE
}

@Composable
internal fun PermissionRow(
    row: PermissionStatus.Row,
    position: RowPosition,
    onOpen: (Permission) -> Unit
) {
    val permission = row.permission
    SettingsRow(
        title = stringResource(PermissionLabels.title(permission)),
        subtitle = stringResource(PermissionLabels.purpose(permission)),
        onClick = { onOpen(permission) },
        position = position,
        trailing = { PermissionState(row, onAllow = { onOpen(permission) }) }
    )
}

@Composable
internal fun PermissionState(row: PermissionStatus.Row, onAllow: () -> Unit) {
    when {
        row.allowed && row.partial -> Text(
            stringResource(R.string.permission_approximate),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.error
        )
        row.allowed -> Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                Icons.Rounded.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                stringResource(R.string.permission_allowed),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
        row.permission.needed -> Button(onClick = onAllow) {
            Text(stringResource(R.string.permission_allow))
        }
        else -> Text(
            stringResource(R.string.permission_off),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** The first-start setup (#28): shown once, then reachable from Settings. */
@Composable
fun PermissionSetupRoute(vm: AppViewModel, onDone: () -> Unit) {
    val context = LocalContext.current
    val rows = rememberPermissionRows()
    val finish = {
        vm.settings.permissionsSetupSeen = true
        onDone()
    }
    BackHandler(onBack = finish)
    PermissionSetupScreen(
        rows = rows,
        onOpen = { PermissionProbe.open(context, it) },
        onLater = finish,
        onContinue = finish
    )
}

@Composable
internal fun PermissionSetupScreen(
    rows: List<PermissionStatus.Row>,
    onOpen: (Permission) -> Unit,
    onLater: () -> Unit,
    onContinue: () -> Unit
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = SettingsLayout.SCREEN_PADDING)
            ) {
                Spacer(Modifier.height(32.dp))
                Text(
                    stringResource(R.string.setup_title),
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    stringResource(R.string.setup_message),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                PermissionGroups(rows, onOpen)
                Spacer(Modifier.height(SettingsLayout.GROUP_GAP))
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = onLater) { Text(stringResource(R.string.setup_later)) }
                Button(onClick = onContinue) { Text(stringResource(R.string.setup_continue)) }
            }
        }
    }
}

/** Asked before scheduling when Android may hold the send back (#28). */
@Composable
internal fun ScheduleLateDialog(
    onAllow: () -> Unit,
    onScheduleAnyway: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Schedule, contentDescription = null) },
        title = { DialogText(stringResource(R.string.schedule_late_title)) },
        text = { DialogText(stringResource(R.string.schedule_late_message)) },
        confirmButton = {
            TextButton(onClick = onAllow) { Text(stringResource(R.string.permission_allow)) }
        },
        dismissButton = {
            TextButton(onClick = onScheduleAnyway) { Text(stringResource(R.string.schedule_late_anyway)) }
        }
    )
}

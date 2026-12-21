package com.redpantyhose.messages_minus.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import android.content.Intent
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.redpantyhose.messages_minus.AppViewModel
import com.redpantyhose.messages_minus.R
import com.redpantyhose.messages_minus.data.MmsVerdict
import com.redpantyhose.messages_minus.data.RetentionPolicy
import com.redpantyhose.messages_minus.data.SimMmsCheck
import com.redpantyhose.messages_minus.sms.SimMmsProbe

private const val DAYS_TRASH = "trash"
private const val DAYS_SPAM = "spam"

/**
 * Sound and delivery options. The tone itself lives in Android's channel page:
 * a channel's sound cannot be changed once it exists, so an app-side picker
 * could only disagree with what the channel actually plays (#339).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationSettingsScreen(vm: AppViewModel, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val revision by vm.settings.revision.collectAsStateWithLifecycle()

    var suggestedReplies by remember(revision) { mutableStateOf(vm.settings.suggestedRepliesEnabled) }

    SettingsScaffold(
        title = stringResource(R.string.settings_notif_title),
        onBack = onBack
    ) {
        SettingsGroup {
            SettingsRow(
                position = RowPosition.FIRST,
                title = stringResource(R.string.settings_notif_manage_channels),
                subtitle = stringResource(R.string.settings_notif_manage_channels_subtitle),
                onClick = { openSystemChannelSettings(context) }
            )
            SettingsRow(
                position = RowPosition.LAST,
                title = stringResource(R.string.settings_suggested_replies_title),
                subtitle = stringResource(R.string.settings_suggested_replies_subtitle),
                checked = suggestedReplies,
                onChecked = { suggestedReplies = it; vm.settings.suggestedRepliesEnabled = it }
            )
        }

        SettingsFooter(stringResource(R.string.settings_notif_footer))
    }
}

/** Auto-delete master switch, what it purges, and how long each bucket is kept. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutoDeleteSettingsScreen(vm: AppViewModel, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val revision by vm.settings.revision.collectAsStateWithLifecycle()

    var retentionOn by remember(revision) { mutableStateOf(vm.settings.retentionEnabled) }
    var retentionTrash by remember(revision) { mutableStateOf(vm.settings.retentionTrash) }
    var retentionBlocked by remember(revision) { mutableStateOf(vm.settings.retentionBlockedSenders) }
    var trashDays by remember(revision) { mutableIntStateOf(vm.settings.retentionTrashDays) }
    var spamDays by remember(revision) { mutableIntStateOf(vm.settings.retentionSpamDays) }
    var permanentDelete by remember(revision) { mutableStateOf(vm.settings.permanentDeleteEnabled) }
    var daysDialog by remember { mutableStateOf(false) }
    var daysTarget by remember { mutableStateOf(DAYS_TRASH) }

    SettingsScaffold(
        title = stringResource(R.string.settings_retention_title),
        onBack = onBack
    ) {
        SettingsGroup {
            SettingsRow(
                position = RowPosition.FIRST,
                title = stringResource(R.string.settings_retention_title),
                checked = retentionOn,
                onChecked = { retentionOn = it; vm.settings.retentionEnabled = it }
            )
            // Permanent delete is not a child of auto-delete: it changes where a
            // delete goes, not whether anything is deleted on a schedule, so it
            // stays available either way.
            SettingsRow(
                position = if (retentionOn) RowPosition.MIDDLE else RowPosition.LAST,
                title = stringResource(R.string.settings_advanced_permanent_delete),
                checked = permanentDelete,
                onChecked = {
                    permanentDelete = it
                    vm.settings.permanentDeleteEnabled = it
                    if (!it) vm.settings.permanentDeleteWarn = true
                }
            )
            // Which buckets auto-delete covers is meaningless while it is off, so
            // the whole run is hidden rather than greyed out. The footer already
            // says nothing is erased while it is off.
            if (retentionOn) {
                SettingsRow(
                    position = RowPosition.MIDDLE,
                    title = stringResource(R.string.settings_retention_trash),
                    checked = retentionTrash,
                    onChecked = { retentionTrash = it; vm.settings.retentionTrash = it }
                )
                if (retentionTrash) {
                    SettingsRow(
                        position = RowPosition.MIDDLE,
                        title = stringResource(R.string.settings_retention_keep_trash),
                        subtitle = context.resources.getQuantityString(R.plurals.settings_retention_days, trashDays, trashDays),
                        onClick = { daysDialog = true; daysTarget = DAYS_TRASH }
                    )
                }
                SettingsRow(
                    position = if (retentionBlocked) RowPosition.MIDDLE else RowPosition.LAST,
                    title = stringResource(R.string.settings_retention_blocked),
                    checked = retentionBlocked,
                    onChecked = { retentionBlocked = it; vm.settings.retentionBlockedSenders = it }
                )
                if (retentionBlocked) {
                    SettingsRow(
                        position = RowPosition.LAST,
                        title = stringResource(R.string.settings_retention_keep_spam),
                        subtitle = context.resources.getQuantityString(R.plurals.settings_retention_days, spamDays, spamDays),
                        onClick = { daysDialog = true; daysTarget = DAYS_SPAM }
                    )
                }
            }
        }

        SettingsFooter(stringResource(R.string.settings_auto_delete_footer))
    }

    if (daysDialog) {
        val editingTrash = daysTarget == DAYS_TRASH
        val current = if (editingTrash) trashDays else spamDays
        AlertDialog(
            onDismissRequest = { daysDialog = false },
            title = {
                Text(
                    stringResource(
                        if (editingTrash) R.string.settings_retention_keep_trash
                        else R.string.settings_retention_keep_spam
                    )
                )
            },
            text = {
                Column {
                    RetentionPolicy.DAY_OPTIONS.forEach { days ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                        ) {
                            RadioButton(
                                selected = current == days,
                                onClick = {
                                    if (editingTrash) {
                                        trashDays = days; vm.settings.retentionTrashDays = days
                                    } else {
                                        spamDays = days; vm.settings.retentionSpamDays = days
                                    }
                                    daysDialog = false
                                }
                            )
                            Spacer(Modifier.padding(start = 8.dp))
                            Text(context.resources.getQuantityString(R.plurals.settings_retention_days, days, days))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { daysDialog = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}

/**
 * Per-SIM MMS capability. MMS itself has no switch (#36); the verdicts are
 * ordinary settings rows, so their padding and corners match the Advanced
 * settings page.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MmsSupportScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val checks = remember { SimMmsProbe.run(context) }

    SettingsScaffold(
        title = stringResource(R.string.mms_check_title),
        onBack = onBack
    ) {
        SettingsGroup {
            if (checks.isEmpty()) {
                SettingsRow(
                    position = RowPosition.SINGLE,
                    title = stringResource(R.string.mms_check_no_sims)
                )
            } else {
                checks.forEachIndexed { index, check ->
                    SettingsRow(
                        position = when {
                            checks.size == 1 -> RowPosition.SINGLE
                            index == 0 -> RowPosition.FIRST
                            index == checks.lastIndex -> RowPosition.LAST
                            else -> RowPosition.MIDDLE
                        },
                        title = check.carrierName?.takeIf { it.isNotBlank() }
                            ?: stringResource(R.string.settings_sim_unknown),
                        subtitle = mmsCheckSubtitle(check)
                    )
                }
            }
        }

        SettingsFooter(stringResource(R.string.mms_check_footer))
    }
}

@Composable
private fun mmsCheckSubtitle(check: SimMmsCheck): String {
    val verdict = stringResource(
        when (check.verdict) {
            MmsVerdict.SUPPORTED -> R.string.mms_check_verdict_supported
            MmsVerdict.CARRIER_DISABLED -> R.string.mms_check_verdict_disabled
            MmsVerdict.SHUT_DOWN -> R.string.mms_check_verdict_shut_down
            MmsVerdict.NO_CARRIER -> R.string.mms_check_verdict_no_carrier
            MmsVerdict.UNKNOWN -> R.string.mms_check_verdict_unknown
        }
    )
    val country = listOfNotNull(check.callingCode, check.region)
        .takeIf { it.isNotEmpty() }
        ?.let { stringResource(R.string.mms_check_country, it.first(), it.last()) }
    val source = check.number ?: stringResource(R.string.mms_check_number_hidden)
    return listOfNotNull(verdict, country, source).joinToString(" · ")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable () -> Unit
) {
    val scrollState = rememberScrollState()
    Scaffold(
        // Same sheet as General settings: page and app bar are surfaceContainer,
        // rows are inset at the page background.
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            stringResource(R.string.icon_back)
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = SettingsLayout.SCREEN_PADDING)
        ) {
            Spacer(Modifier.height(SettingsLayout.TOP_GAP))
            content()
            Spacer(Modifier.height(SettingsLayout.GROUP_GAP))
        }
    }
}

/** Opens Android's own notification settings for this app, listing its channels. */
private fun openSystemChannelSettings(context: android.content.Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    }
    val _ = runCatching { context.startActivity(intent) }
}

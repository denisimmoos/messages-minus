package com.redpantyhose.messages_minus.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.material3.OutlinedTextField
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.Arrangement
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Button
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.redpantyhose.messages_minus.AppViewModel
import com.redpantyhose.messages_minus.R
import com.redpantyhose.messages_minus.data.DelayedSending
import com.redpantyhose.messages_minus.data.SwipeAction


/**
 * Trailing hint that the whole row opens the picker. The row already looks
 * tappable and the row's own click handler does the work, so this is a label
 * rather than a second control.
 */
@Composable
internal fun ChangeAffordance() {
    Text(
        text = stringResource(R.string.settings_swipe_actions_change),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/**
 * Per-conversation behaviour, split out of General settings so the top level
 * stays short. Every row is a switch with no description, matching the rest of
 * the settings list.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxSettingsScreen(
    vm: AppViewModel,
    onBack: () -> Unit,
    onOpenLinks: () -> Unit = {},
    scrollState: ScrollState = rememberScrollState()
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val revision by vm.settings.revision.collectAsStateWithLifecycle()

    var pinned by remember(revision) { mutableStateOf(vm.settings.pinnedEnabled) }
    var leftAction by remember(revision) { mutableStateOf(vm.settings.swipeLeftAction) }
    var rightAction by remember(revision) { mutableStateOf(vm.settings.swipeRightAction) }
    var showSwipeActions by remember { mutableStateOf(false) }
    var showMessageGestures by rememberSaveable { mutableStateOf(false) }
    var gestureLeft by remember(revision) { mutableStateOf(vm.settings.messageSwipeLeft) }
    var gestureRight by remember(revision) { mutableStateOf(vm.settings.messageSwipeRight) }
    var gestureDoubleTap by remember(revision) { mutableStateOf(vm.settings.messageDoubleTap) }
    var showTapToCopy by rememberSaveable { mutableStateOf(false) }
    var deliveryReports by remember(revision) { mutableStateOf(vm.settings.deliveryReportsEnabled) }
    var simIndicator by remember(revision) { mutableStateOf(vm.settings.showSimIndicator) }
    var unreadAtTop by remember(revision) { mutableStateOf(vm.settings.unreadAtTopEnabled) }
    var delayChoice by remember(revision) {
        mutableIntStateOf(DelayedSending.choice(vm.settings.delayedSendingEnabled, vm.settings.delaySeconds))
    }
    var delayDialog by remember { mutableStateOf(false) }
    var mapProvider by remember(revision) { mutableStateOf(vm.settings.mapProvider) }
    var mapTemplate by remember(revision) { mutableStateOf(vm.settings.mapTemplate) }
    var mapDialog by remember { mutableStateOf(false) }
    var showBlocked by remember { mutableStateOf(false) }
    val blockedNumbers by remember(vm) { vm.blockedNumbers() }.collectAsStateWithLifecycle(emptyList())
    val conversations by vm.conversations.collectAsStateWithLifecycle(emptyList())

    if (showSwipeActions) {
        SwipeActionsScreen(
            leftAction = leftAction,
            rightAction = rightAction,
            onLeftChange = { picked ->
                leftAction = picked
                vm.settings.swipeLeftAction = picked
            },
            onRightChange = { picked ->
                rightAction = picked
                vm.settings.swipeRightAction = picked
            },
            onBack = { showSwipeActions = false }
        )
        return
    }

    if (showMessageGestures) {
        MessageGesturesScreen(
            swipeLeft = gestureLeft,
            swipeRight = gestureRight,
            doubleTap = gestureDoubleTap,
            onSwipeLeftChange = { gestureLeft = it; vm.settings.messageSwipeLeft = it },
            onSwipeRightChange = { gestureRight = it; vm.settings.messageSwipeRight = it },
            onDoubleTapChange = { gestureDoubleTap = it; vm.settings.messageDoubleTap = it },
            onBack = { showMessageGestures = false }
        )
        return
    }

    if (showTapToCopy) {
        TapToCopyRoute(vm = vm, onBack = { showTapToCopy = false })
        return
    }

    Scaffold(
        // Same sheet as General settings: page and app bar are surfaceContainer,
        // rows are inset at the page background.
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                title = { Text(stringResource(R.string.settings_inbox_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.icon_back))
                    }
                }
            )
        }
    ) { padding ->
        ProvideSettingsSearchJump(scrollState) {
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = SettingsLayout.SCREEN_PADDING)
        ) {
            SearchableSettingsCard(0) {
                SettingsSectionHeader(stringResource(R.string.settings_chats_section_inbox))
                SettingsRow(
                    position = RowPosition.FIRST,
                    title = stringResource(R.string.settings_pinned_title),
                    checked = pinned,
                    onChecked = { pinned = it; vm.settings.pinnedEnabled = it; if (!it) vm.unpinAll() }
                )
                SettingsRow(
                    position = RowPosition.MIDDLE,
                    title = stringResource(R.string.settings_swipe_actions_title),
                    trailing = { ChangeAffordance() },
                    onClick = { showSwipeActions = true }
                )
                SettingsRow(
                    position = RowPosition.MIDDLE,
                    title = stringResource(R.string.settings_unread_top_title),
                    checked = unreadAtTop,
                    onChecked = { unreadAtTop = it; vm.settings.unreadAtTopEnabled = it }
                )
                SettingsRow(
                    position = RowPosition.LAST,
                    title = stringResource(R.string.settings_blocking_title),
                    subtitle = context.resources.getQuantityString(
                        R.plurals.settings_blocked_numbers_count, blockedNumbers.size, blockedNumbers.size
                    ),
                    onClick = { showBlocked = true }
                )
                SettingsSectionHeader(stringResource(R.string.settings_chats_section_in_chat))
                SettingsRow(
                    position = RowPosition.FIRST,
                    title = stringResource(R.string.copy_title),
                    subtitle = stringResource(R.string.copy_subtitle),
                    trailing = { ChangeAffordance() },
                    onClick = { showTapToCopy = true }
                )
                SettingsRow(
                    position = RowPosition.MIDDLE,
                    title = stringResource(R.string.message_gestures_title),
                    subtitle = stringResource(
                        R.string.message_gestures_summary,
                        stringResource(gestureLeft.labelRes()),
                        stringResource(gestureRight.labelRes()),
                        stringResource(gestureDoubleTap.labelRes())
                    ),
                    trailing = { ChangeAffordance() },
                    onClick = { showMessageGestures = true }
                )
                SettingsRow(
                    position = RowPosition.MIDDLE,
                    title = stringResource(R.string.settings_link_behaviour_title),
                    subtitle = stringResource(R.string.settings_link_behaviour_subtitle),
                    onClick = onOpenLinks
                )
                SettingsRow(
                    position = RowPosition.MIDDLE,
                    title = stringResource(R.string.settings_pinch_zoom_title),
                    checked = vm.settings.pinchZoomEnabled,
                    onChecked = { vm.settings.pinchZoomEnabled = it }
                )
                SettingsRow(
                    position = RowPosition.LAST,
                    title = stringResource(R.string.settings_sim_indicator),
                    subtitle = stringResource(R.string.settings_sim_indicator_desc),
                    checked = simIndicator,
                    onChecked = { simIndicator = it; vm.settings.showSimIndicator = it }
                )
                SettingsSectionHeader(stringResource(R.string.settings_chats_section_sending))
                SettingsRow(
                    position = RowPosition.FIRST,
                    title = stringResource(R.string.settings_delayed_title),
                    subtitle = if (delayChoice == DelayedSending.OFF) {
                        stringResource(R.string.settings_delay_off)
                    } else {
                        String.format(context.getString(R.string.settings_delay_with_value), delayChoice)
                    },
                    onClick = { delayDialog = true }
                )
                SettingsRow(
                    position = RowPosition.MIDDLE,
                    title = stringResource(R.string.settings_delivery_reports_title),
                    subtitle = stringResource(R.string.settings_delivery_reports_subtitle),
                    checked = deliveryReports,
                    onChecked = {
                        deliveryReports = it
                        vm.settings.deliveryReportsEnabled = it
                    }
                )
                SettingsRow(
                    position = RowPosition.LAST,
                    title = stringResource(R.string.settings_map_links_title),
                    subtitle = mapProvider.brand ?: mapTemplate,
                    onClick = { mapDialog = true }
                )
            }
            Spacer(Modifier.height(SettingsLayout.BOTTOM_GAP))
        }
        }
    }

    if (showBlocked) {
        SpammersDialog(
            spammers = blockedNumbers,
            nameFor = { number ->
                conversations.firstOrNull {
                    it.members.isEmpty() && it.name != it.address &&
                        com.redpantyhose.messages_minus.data.AddressIdentity.samePerson(it.address, number)
                }?.name
            },
            onUnblock = { vm.unblockNumber(it.number) },
            onUndo = vm::restoreSpamMarker,
            onDismiss = { showBlocked = false }
        )
    }

    if (mapDialog) {
        MapProviderDialog(
            selected = mapProvider,
            template = mapTemplate,
            onPick = { picked, template ->
                mapProvider = picked
                vm.settings.mapProvider = picked
                if (picked == com.redpantyhose.messages_minus.data.MapProvider.CUSTOM) {
                    mapTemplate = template.trim()
                    vm.settings.mapTemplate = template
                }
                mapDialog = false
            },
            onDismiss = { mapDialog = false }
        )
    }

    if (delayDialog) {
        fun pick(secs: Int) {
            delayChoice = secs
            vm.settings.delayedSendingEnabled = secs != DelayedSending.OFF
            if (secs != DelayedSending.OFF) vm.settings.delaySeconds = secs
            delayDialog = false
        }
        AlertDialog(
            onDismissRequest = { delayDialog = false },
            title = { Text(stringResource(R.string.settings_delayed_title)) },
            text = {
                Column {
                    DialogText(
                        stringResource(R.string.settings_choose_delay),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    DelayedSending.CHOICES.forEach { secs ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { pick(secs) }
                                .heightIn(min = A11y.MIN_TOUCH_DP.dp)
                        ) {
                            RadioButton(selected = delayChoice == secs, onClick = { pick(secs) })
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (secs == DelayedSending.OFF) {
                                    stringResource(R.string.settings_delay_off)
                                } else {
                                    context.getString(R.string.settings_countdown_placeholder, secs)
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { delayDialog = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SwipeActionDialog(
    current: SwipeAction,
    onPick: (SwipeAction) -> Unit,
    onDismiss: () -> Unit
) {
    val options = SwipeAction.entries
    AlertDialog(
        onDismissRequest = onDismiss,
        text = {
            Column {
                // OFF is always offered: it is how a direction gets disabled now
                // that there is no separate master switch.
                options.forEach { option ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            // The whole row is the choice, not just the radio, so
                            // tapping the label works.
                            .selectable(
                                selected = current == option,
                                onClick = { onPick(option) }
                            )
                            // 2.dp left the six options ~25dp apart, so each
                            // row's touch target overlapped its neighbours and
                            // the list read as crowded. A choice row wants the
                            // standard minimum.
                            .heightIn(min = A11y.MIN_TOUCH_DP.dp)
                    ) {
                        RadioButton(selected = current == option, onClick = null)
                        Text(
                            text = stringResource(option.labelRes()),
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) }
        }
    )
}

/**
 * Picks which map a location sent from the + tray links to. A named provider
 * is picked with one tap; "Your own link" opens a field and is saved with OK
 * once the link carries both variables.
 */
@Composable
internal fun MapProviderDialog(
    selected: com.redpantyhose.messages_minus.data.MapProvider,
    template: String,
    onPick: (com.redpantyhose.messages_minus.data.MapProvider, String) -> Unit,
    onDismiss: () -> Unit
) {
    val custom = com.redpantyhose.messages_minus.data.MapProvider.CUSTOM
    var choice by remember { mutableStateOf(selected) }
    var draft by remember { mutableStateOf(template) }
    val draftValid = com.redpantyhose.messages_minus.data.MapLinks.isValidTemplate(draft)
    fun pick(provider: com.redpantyhose.messages_minus.data.MapProvider) {
        choice = provider
        if (provider != custom) onPick(provider, draft)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_map_links_title)) },
        text = {
            Column {
                DialogText(
                    stringResource(R.string.settings_map_links_choose),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                com.redpantyhose.messages_minus.data.MapProvider.entries.forEach { provider ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { pick(provider) }
                            .heightIn(min = A11y.MIN_TOUCH_DP.dp)
                    ) {
                        RadioButton(selected = choice == provider, onClick = { pick(provider) })
                        Spacer(Modifier.width(8.dp))
                        Text(provider.brand ?: stringResource(R.string.settings_map_custom))
                    }
                }
                if (choice == custom) {
                    androidx.compose.material3.OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        singleLine = true,
                        isError = draft.isNotBlank() && !draftValid,
                        placeholder = { Text("https://…?lat={lat}&lon={lon}") },
                        supportingText = { Text(stringResource(R.string.settings_map_custom_hint)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    )
                }
            }
        },
        confirmButton = {
            if (choice == custom) {
                TextButton(onClick = { onPick(custom, draft) }, enabled = draftValid) {
                    Text(stringResource(R.string.common_ok))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}

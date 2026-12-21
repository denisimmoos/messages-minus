package com.redpantyhose.messages_minus.ui

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.redpantyhose.messages_minus.R
import com.redpantyhose.messages_minus.data.ChatMute
import com.redpantyhose.messages_minus.data.SettingsStore

/** "Off", "Until 15:42", "Until Mon, Dec 28, 14:42" or "Always". */
fun chatMuteLabel(context: Context, mutedUntil: Long, now: Long): String =
    when (val label = ChatMute.label(mutedUntil, now, ::sameDay)) {
        ChatMute.Label.Off -> context.getString(R.string.mute_off)
        ChatMute.Label.Always -> context.getString(R.string.mute_always)
        is ChatMute.Label.UntilTime -> context.getString(
            R.string.mute_until,
            formatTimeOnly(label.at, android.text.format.DateFormat.is24HourFormat(context))
        )
        is ChatMute.Label.UntilDay -> context.getString(
            R.string.mute_until,
            formatDateTime(
                label.at,
                DateStyle.DayWithAbbrevWeekday,
                android.text.format.DateFormat.is24HourFormat(context),
                SettingsStore.calendarSystemOf(context)
            )
        )
    }

@Composable
private fun durationLabel(duration: ChatMute.Duration): String = stringResource(
    when (duration) {
        ChatMute.Duration.HOUR -> R.string.mute_1_hour
        ChatMute.Duration.EIGHT_HOURS -> R.string.mute_8_hours
        ChatMute.Duration.WEEK -> R.string.mute_1_week
        ChatMute.Duration.ALWAYS -> R.string.mute_always
    }
)

/**
 * Picks how long to mute (#5). [currentLabel] is set when the chat is already
 * muted: the dialog then says until when and offers [onUnmute].
 */
@Composable
fun ChatMuteDialog(
    title: String,
    preselected: ChatMute.Duration,
    currentLabel: String?,
    onMute: (ChatMute.Duration) -> Unit,
    onUnmute: () -> Unit,
    onDismiss: () -> Unit
) {
    var choice by remember { mutableStateOf(preselected) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Text(
                    if (currentLabel != null) stringResource(R.string.mute_dialog_current, currentLabel)
                    else stringResource(R.string.mute_dialog_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Column(Modifier.selectableGroup()) {
                    ChatMute.Duration.entries.forEach { duration ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .selectable(
                                    selected = choice == duration,
                                    onClick = { choice = duration },
                                    role = Role.RadioButton
                                )
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = choice == duration, onClick = null)
                            Spacer(Modifier.padding(start = 12.dp))
                            Text(durationLabel(duration), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onMute(choice) }) { Text(stringResource(R.string.mute_action)) }
        },
        dismissButton = {
            Row {
                if (currentLabel != null) {
                    TextButton(onClick = onUnmute) { Text(stringResource(R.string.mute_unmute)) }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.icon_cancel)) }
            }
        }
    )
}

package com.redpantyhose.messages_minus.ui

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.TimePickerDialogDefaults
import androidx.compose.material3.TimePickerDisplayMode
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.redpantyhose.messages_minus.R
import com.redpantyhose.messages_minus.data.ScheduledTime
import kotlinx.coroutines.delay

/**
 * Android's standard date picker, then its time picker, for a new schedule and
 * for moving an existing one. Opens on [initial] and only takes a time in the
 * future: past days are greyed out, and a passed time today can't be confirmed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SchedulePicker(initial: Long, onSchedule: (Long) -> Unit, onDismiss: () -> Unit) {
    val earliest = remember { ScheduledTime.earliest(System.currentTimeMillis()) }
    val start = maxOf(initial, earliest)
    val firstDay = ScheduledTime.pickerDay(earliest)
    val firstYear = ScheduledTime.selectedDate(firstDay).year
    val dateState = rememberDatePickerState(
        initialSelectedDateMillis = ScheduledTime.pickerDay(start),
        yearRange = firstYear..DatePickerDefaults.YearRange.last,
        selectableDates = remember(firstDay) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= firstDay
                override fun isSelectableYear(year: Int) = year >= firstYear
            }
        }
    )
    var choosingTime by rememberSaveable { mutableStateOf(false) }
    val picked = dateState.selectedDateMillis

    if (!choosingTime || picked == null) {
        DatePickerDialog(
            onDismissRequest = onDismiss,
            confirmButton = {
                TextButton(onClick = { choosingTime = true }, enabled = picked != null) {
                    Text(stringResource(R.string.common_next))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
            }
        ) {
            DatePicker(dateState, Modifier.verticalScroll(rememberScrollState()))
        }
    } else {
        val startTime = ScheduledTime.timeOfDay(start)
        val timeState = rememberTimePickerState(
            initialHour = startTime.hour,
            initialMinute = startTime.minute,
            is24Hour = is24HourFormat(LocalContext.current)
        )
        // The clock keeps running while the dialog is open.
        val now by produceState(System.currentTimeMillis()) {
            while (true) {
                delay(1_000L)
                value = System.currentTimeMillis()
            }
        }
        val chosen = ScheduledTime.future(picked, timeState.hour, timeState.minute, now)
        TimePickerDialog(
            onDismissRequest = onDismiss,
            title = { TimePickerDialogDefaults.Title(TimePickerDisplayMode.Picker) },
            confirmButton = {
                TextButton(onClick = { chosen?.let(onSchedule) }, enabled = chosen != null) {
                    Text(stringResource(R.string.chat_schedule))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
            }
        ) {
            TimePicker(timeState)
            // Always takes its line, so the clock doesn't jump under the finger.
            Text(
                if (chosen == null) stringResource(R.string.chat_schedule_past) else "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
    }
}

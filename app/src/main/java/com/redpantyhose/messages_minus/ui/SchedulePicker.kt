package com.redpantyhose.messages_minus.ui

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.redpantyhose.messages_minus.R
import com.redpantyhose.messages_minus.data.ScheduledTime

/**
 * Android's standard date picker, then its time picker, for a new schedule and
 * for moving an existing one. Opens on [initial]; past days can't be picked.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SchedulePicker(initial: Long, onSchedule: (Long) -> Unit, onDismiss: () -> Unit) {
    val today = remember { ScheduledTime.pickerDay(System.currentTimeMillis()) }
    val firstYear = ScheduledTime.selectedDate(today).year
    val dateState = rememberDatePickerState(
        initialSelectedDateMillis = maxOf(ScheduledTime.pickerDay(initial), today),
        yearRange = firstYear..DatePickerDefaults.YearRange.last,
        selectableDates = remember(today) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= today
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
                    Text(stringResource(R.string.chat_next))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.chat_cancel)) }
            }
        ) {
            DatePicker(dateState, Modifier.verticalScroll(rememberScrollState()))
        }
    } else {
        val start = remember { ScheduledTime.timeOfDay(initial) }
        val timeState = rememberTimePickerState(
            initialHour = start.hour,
            initialMinute = start.minute,
            is24Hour = is24HourFormat(LocalContext.current)
        )
        TimePickerDialog(
            onDismissRequest = onDismiss,
            title = { TimePickerDialogDefaults.Title(TimePickerDisplayMode.Picker) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSchedule(ScheduledTime.resolve(picked, timeState.hour, timeState.minute))
                    }
                ) { Text(stringResource(R.string.chat_schedule)) }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.chat_cancel)) }
            }
        ) {
            TimePicker(timeState)
        }
    }
}

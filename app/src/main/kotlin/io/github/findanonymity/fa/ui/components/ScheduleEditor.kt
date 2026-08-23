package io.github.findanonymity.fa.ui.components

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.findanonymity.fa.R
import io.github.findanonymity.fa.data.model.ToggleRuleConfig
import io.github.findanonymity.fa.ui.theme.CorpoAccentMuted
import io.github.findanonymity.fa.ui.theme.CorpoAccent

private val WEEKDAY_LABELS = intArrayOf(
    R.string.weekday_mon, R.string.weekday_tue, R.string.weekday_wed, R.string.weekday_thu,
    R.string.weekday_fri, R.string.weekday_sat, R.string.weekday_sun,
)

fun formatMinuteOfDay(minute: Int): String = "%02d:%02d".format(minute / 60, minute % 60)

/** Which end of the window a time-picker dialog is editing. */
private enum class WindowEdge { START, END }

/**
 * Weekday chips + from/to time pickers + an "on during window" switch for [ToggleMode.SCHEDULED].
 * Overnight windows (start after end, e.g. 22:00 → 06:00) are allowed; the scheduler wraps them.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ScheduleFields(rule: ToggleRuleConfig, onChange: (ToggleRuleConfig) -> Unit) {
    val context = LocalContext.current
    var editing by remember { mutableStateOf<WindowEdge?>(null) }

    editing?.let { edge ->
        val initial = if (edge == WindowEdge.START) rule.scheduleStartMinute else rule.scheduleEndMinute
        val state = rememberTimePickerState(
            initialHour = initial / 60,
            initialMinute = initial % 60,
            is24Hour = DateFormat.is24HourFormat(context),
        )
        AlertDialog(
            onDismissRequest = { editing = null },
            title = {
                Text(stringResource(if (edge == WindowEdge.START) R.string.schedule_from else R.string.schedule_to))
            },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val minute = state.hour * 60 + state.minute
                        onChange(
                            if (edge == WindowEdge.START) rule.copy(scheduleStartMinute = minute)
                            else rule.copy(scheduleEndMinute = minute),
                        )
                        editing = null
                    },
                ) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { editing = null }) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Matches the breathing room the other titleSmall section headers get from FormContainer,
        // so the header does not sit flush against whatever rendered above it.
        Text(
            stringResource(R.string.schedule_days),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(top = 4.dp),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            for (bit in 0..6) {
                val selected = (rule.scheduleDaysMask shr bit) and 1 == 1
                FilterChip(
                    selected = selected,
                    onClick = { onChange(rule.copy(scheduleDaysMask = rule.scheduleDaysMask xor (1 shl bit))) },
                    label = { Text(stringResource(WEEKDAY_LABELS[bit])) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CorpoAccentMuted.copy(alpha = 0.20f),
                        selectedLabelColor = CorpoAccentMuted,
                    ),
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CorpoOutlinedButton(
                text = "${stringResource(R.string.schedule_from)} ${formatMinuteOfDay(rule.scheduleStartMinute)}",
                onClick = { editing = WindowEdge.START },
                accent = CorpoAccentMuted,
                modifier = Modifier.weight(1f),
            )
            CorpoOutlinedButton(
                text = "${stringResource(R.string.schedule_to)} ${formatMinuteOfDay(rule.scheduleEndMinute)}",
                onClick = { editing = WindowEdge.END },
                accent = CorpoAccentMuted,
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(
                    value = rule.scheduleOnDuringWindow,
                    role = Role.Switch,
                    onValueChange = { onChange(rule.copy(scheduleOnDuringWindow = it)) },
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(
                    if (rule.scheduleOnDuringWindow) R.string.schedule_on_during else R.string.schedule_off_during,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = if (rule.scheduleOnDuringWindow) CorpoAccent else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            Switch(checked = rule.scheduleOnDuringWindow, onCheckedChange = null)
        }
    }
}

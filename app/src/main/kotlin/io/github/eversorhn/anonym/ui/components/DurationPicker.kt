package io.github.eversorhn.anonym.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.eversorhn.anonym.R
import io.github.eversorhn.anonym.data.model.CycleTimeUnit
import io.github.eversorhn.anonym.data.model.Duration2

/**
 * Number + unit picker for a [Duration2].
 *
 * An empty or zero amount is reported back as `value = 0` (so callers can treat the duration as
 * invalid and disable Save) and the field is shown in its error state; it is never silently
 * swallowed while the previous amount lives on underneath.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DurationPicker(
    label: String,
    value: Duration2,
    onValueChange: (Duration2) -> Unit,
    modifier: Modifier = Modifier,
) {
    var textValue by remember { mutableStateOf(value.value.toString()) }
    var expanded by remember { mutableStateOf(false) }
    // Keep the text in sync with external changes, but never overwrite what the user is typing:
    // "" and "0" both map to 0 and must stay as typed.
    LaunchedEffect(value.value) {
        if ((textValue.toLongOrNull() ?: 0L) != value.value) textValue = value.value.toString()
    }
    val invalid = (textValue.toLongOrNull() ?: 0L) <= 0L

    Column(modifier = modifier) {
        Row(modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = textValue,
                onValueChange = { input ->
                    textValue = input.filter { it.isDigit() }
                    onValueChange(value.copy(value = textValue.toLongOrNull() ?: 0L))
                },
                label = { Text(label) },
                singleLine = true,
                isError = invalid,
                supportingText = if (invalid) ({ Text("≥ 1") }) else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = { expanded = it },
                modifier = Modifier.weight(1.25f),
            ) {
                OutlinedTextField(
                    value = stringResource(value.unit.labelRes),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(stringResource(R.string.duration_picker_unit_label)) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                )
                ExposedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                ) {
                    CycleTimeUnit.entries.forEach { unit ->
                        DropdownMenuItem(
                            text = { Text(stringResource(unit.labelRes)) },
                            onClick = {
                                onValueChange(value.copy(unit = unit))
                                expanded = false
                            },
                        )
                    }
                }
            }
        }
        if (value.unit == CycleTimeUnit.MONTHS || value.unit == CycleTimeUnit.YEARS) {
            Text(
                text = stringResource(R.string.duration_picker_approx_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

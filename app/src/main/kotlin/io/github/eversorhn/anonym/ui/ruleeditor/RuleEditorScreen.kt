package io.github.eversorhn.anonym.ui.ruleeditor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.eversorhn.anonym.R
import io.github.eversorhn.anonym.data.model.AppConfig
import io.github.eversorhn.anonym.data.model.CycleTimeUnit
import io.github.eversorhn.anonym.data.model.Duration2
import io.github.eversorhn.anonym.data.model.RebootRuleConfig
import io.github.eversorhn.anonym.data.model.ToggleMode
import io.github.eversorhn.anonym.data.model.ToggleRuleConfig
import io.github.eversorhn.anonym.data.model.ToggleTarget
import io.github.eversorhn.anonym.ui.components.CorpoButton
import io.github.eversorhn.anonym.ui.components.DurationPicker
import io.github.eversorhn.anonym.ui.components.FormContainer
import io.github.eversorhn.anonym.ui.components.ScheduleFields
import io.github.eversorhn.anonym.ui.theme.CorpoDanger

private fun ruleFor(config: AppConfig, target: ToggleTarget): ToggleRuleConfig = when (target) {
    ToggleTarget.WIFI -> config.wifiRule
    ToggleTarget.MOBILE_DATA -> config.dataRule
    ToggleTarget.AIRPLANE_MODE -> config.airplaneModeRule
    ToggleTarget.BLUETOOTH -> config.bluetoothRule
    ToggleTarget.LOCATION -> config.locationRule
}

/**
 * Valid iff the rule can actually drive the scheduler:
 * cyclical needs `0 < active < cycle`; scheduled needs a non-empty window (start != end — an
 * overnight window that wraps past midnight is fine) and at least one weekday.
 */
private fun ToggleRuleConfig.isValid(): Boolean = when (mode) {
    ToggleMode.CYCLICAL ->
        activeDuration.toMillis() in 1 until cycleInterval.toMillis().coerceAtLeast(1)
    ToggleMode.SCHEDULED ->
        scheduleStartMinute != scheduleEndMinute && scheduleDaysMask != 0
    else -> true
}

/** Top bar shared by all three editors, so back/title exist even while the config is still loading. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorTopBar(title: String, onBack: () -> Unit) {
    TopAppBar(
        title = { Text(title) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
            }
        },
    )
}

@Composable
fun ToggleRuleEditorScreen(
    target: ToggleTarget,
    onBack: () -> Unit,
    viewModel: RuleEditorViewModel = viewModel(),
) {
    val config by viewModel.configFlow.collectAsStateWithLifecycle()
    var rule by remember(target) { mutableStateOf<ToggleRuleConfig?>(null) }
    LaunchedEffect(config, target) {
        val loaded = config ?: return@LaunchedEffect
        if (rule == null) rule = ruleFor(loaded, target)
    }

    Scaffold(
        topBar = { EditorTopBar(stringResource(target.labelRes), onBack) },
    ) { padding ->
        FormContainer(scaffoldPadding = padding) {
            // Only the body waits for the config; the bar above stays interactive meanwhile.
            val currentRule = rule
            if (currentRule != null) {
                val isValid = currentRule.isValid()

                Text(stringResource(R.string.rule_editor_mode), style = MaterialTheme.typography.titleSmall)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ToggleMode.entries.forEach { mode ->
                        ModeOptionRow(
                            label = stringResource(mode.labelRes),
                            selected = currentRule.mode == mode,
                            // Choosing a managing mode arms the rule in one tap; "unmanaged" turns it off.
                            onClick = { rule = currentRule.copy(mode = mode, enabled = mode != ToggleMode.UNMANAGED) },
                        )
                    }
                }

                if (currentRule.mode == ToggleMode.CYCLICAL) {
                    DurationPicker(
                        label = stringResource(R.string.rule_editor_cycle),
                        value = currentRule.cycleInterval,
                        onValueChange = { rule = currentRule.copy(cycleInterval = it) },
                    )
                    DurationPicker(
                        label = stringResource(R.string.rule_editor_active_duration),
                        value = currentRule.activeDuration,
                        onValueChange = { rule = currentRule.copy(activeDuration = it) },
                    )
                    SwitchRow(
                        label = stringResource(R.string.rule_editor_start_on),
                        checked = currentRule.startOn,
                        onCheckedChange = { rule = currentRule.copy(startOn = it) },
                    )
                    if (!isValid) {
                        Text(
                            stringResource(R.string.rule_editor_validation_error),
                            color = CorpoDanger,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }

                if (currentRule.mode == ToggleMode.SCHEDULED) {
                    ScheduleFields(currentRule) { rule = it }
                    if (!isValid) {
                        Text(stringResource(R.string.schedule_validation_error), color = CorpoDanger, style = MaterialTheme.typography.bodySmall)
                    }
                }

                CorpoButton(
                    text = stringResource(R.string.common_save),
                    onClick = { viewModel.saveToggleRule(target, currentRule); onBack() },
                    enabled = isValid,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
fun RebootRuleEditorScreen(
    onBack: () -> Unit,
    viewModel: RuleEditorViewModel = viewModel(),
) {
    val config by viewModel.configFlow.collectAsStateWithLifecycle()
    var rule by remember { mutableStateOf<RebootRuleConfig?>(null) }
    LaunchedEffect(config) {
        val loaded = config ?: return@LaunchedEffect
        if (rule == null) rule = loaded.rebootRule
    }

    Scaffold(
        topBar = { EditorTopBar(stringResource(R.string.rule_editor_reboot_title), onBack) },
    ) { padding ->
        FormContainer(scaffoldPadding = padding) {
            val currentRule = rule
            if (currentRule != null) {
                // DurationPicker reports an empty/zero amount as 0 rather than swallowing it, so a
                // blanked-out interval blocks Save instead of silently keeping the old value.
                val isValid = currentRule.interval.value > 0L

                SwitchRow(
                    label = stringResource(R.string.rule_editor_enabled),
                    checked = currentRule.enabled,
                    onCheckedChange = { rule = currentRule.copy(enabled = it) },
                    labelStyle = MaterialTheme.typography.titleSmall,
                )
                DurationPicker(
                    label = stringResource(R.string.rule_editor_reboot_interval),
                    value = currentRule.interval,
                    onValueChange = { rule = currentRule.copy(interval = it) },
                )
                if (currentRule.enabled) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = currentRule.forced,
                                role = Role.Switch,
                                onValueChange = { rule = currentRule.copy(forced = it) },
                            ),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(stringResource(R.string.rule_editor_force_title), style = MaterialTheme.typography.titleSmall)
                            Text(
                                stringResource(R.string.rule_editor_force_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = currentRule.forced, onCheckedChange = null)
                    }
                }
                Text(
                    stringResource(R.string.rule_editor_reboot_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                CorpoButton(
                    text = stringResource(R.string.common_save),
                    onClick = { viewModel.saveRebootRule(currentRule); onBack() },
                    enabled = isValid,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
fun BulkRuleEditorScreen(
    onBack: () -> Unit,
    viewModel: RuleEditorViewModel = viewModel(),
) {
    var rule by remember {
        mutableStateOf(
            ToggleRuleConfig(
                enabled = true,
                mode = ToggleMode.CYCLICAL,
                cycleInterval = Duration2(60, CycleTimeUnit.MINUTES),
                activeDuration = Duration2(5, CycleTimeUnit.MINUTES),
            ),
        )
    }
    val isValid = rule.isValid()

    Scaffold(
        topBar = { EditorTopBar(stringResource(R.string.rule_editor_bulk_title), onBack) },
    ) { padding ->
        FormContainer(scaffoldPadding = padding) {
            Text(
                stringResource(R.string.rule_editor_bulk_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(stringResource(R.string.rule_editor_mode), style = MaterialTheme.typography.titleSmall)
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ToggleMode.entries.forEach { mode ->
                    ModeOptionRow(
                        label = stringResource(mode.labelRes),
                        selected = rule.mode == mode,
                        onClick = { rule = rule.copy(mode = mode, enabled = mode != ToggleMode.UNMANAGED) },
                    )
                }
            }
            if (rule.mode == ToggleMode.CYCLICAL) {
                DurationPicker(
                    label = stringResource(R.string.rule_editor_cycle),
                    value = rule.cycleInterval,
                    onValueChange = { rule = rule.copy(cycleInterval = it) },
                )
                DurationPicker(
                    label = stringResource(R.string.rule_editor_active_duration),
                    value = rule.activeDuration,
                    onValueChange = { rule = rule.copy(activeDuration = it) },
                )
                SwitchRow(
                    label = stringResource(R.string.rule_editor_start_on),
                    checked = rule.startOn,
                    onCheckedChange = { rule = rule.copy(startOn = it) },
                )
                if (!isValid) {
                    Text(stringResource(R.string.rule_editor_validation_error), color = CorpoDanger, style = MaterialTheme.typography.bodySmall)
                }
            }
            if (rule.mode == ToggleMode.SCHEDULED) {
                ScheduleFields(rule) { rule = it }
                if (!isValid) {
                    Text(stringResource(R.string.schedule_validation_error), color = CorpoDanger, style = MaterialTheme.typography.bodySmall)
                }
            }

            CorpoButton(
                text = stringResource(R.string.rule_editor_bulk_apply),
                onClick = { viewModel.saveAllToggleRules(rule); onBack() },
                enabled = isValid,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** One radio option: the whole row is the single a11y target (the RadioButton is decorative). */
@Composable
private fun ModeOptionRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

/** Label + switch where tapping anywhere on the row toggles it, as one a11y target. */
@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    labelStyle: TextStyle = MaterialTheme.typography.bodyMedium,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = labelStyle,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
        )
        Switch(checked = checked, onCheckedChange = null)
    }
}

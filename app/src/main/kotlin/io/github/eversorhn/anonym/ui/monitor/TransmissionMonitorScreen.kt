package io.github.eversorhn.anonym.ui.monitor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.eversorhn.anonym.R
import io.github.eversorhn.anonym.ui.components.FormContainer
import io.github.eversorhn.anonym.ui.components.TerminalCard
import io.github.eversorhn.anonym.ui.theme.CorpoWarn
import io.github.eversorhn.anonym.ui.theme.CorpoAccentMuted
import io.github.eversorhn.anonym.ui.theme.CorpoDanger
import io.github.eversorhn.anonym.ui.theme.CorpoAccent
import io.github.eversorhn.anonym.ui.theme.MonoData

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1_000_000_000 -> "%.2f GB".format(bytes / 1_000_000_000.0)
    bytes >= 1_000_000 -> "%.2f MB".format(bytes / 1_000_000.0)
    bytes >= 1_000 -> "%.1f kB".format(bytes / 1_000.0)
    else -> "$bytes B"
}

private fun formatRate(bytesPerSecond: Long): String = "${formatBytes(bytesPerSecond)}/s"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransmissionMonitorScreen(
    onBack: () -> Unit,
    viewModel: TransmissionMonitorViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    DisposableEffect(Unit) {
        viewModel.start()
        onDispose { viewModel.stop() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.monitor_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                },
            )
        },
    ) { padding ->
        FormContainer(scaffoldPadding = padding) {
            if (state.leak) {
                TerminalCard(modifier = Modifier.fillMaxWidth(), accent = CorpoDanger) {
                    Text(
                        stringResource(R.string.monitor_leak_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = CorpoDanger,
                    )
                    Text(
                        stringResource(R.string.monitor_leak_body),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }

            if (state.airplaneBypassed) {
                TerminalCard(modifier = Modifier.fillMaxWidth(), accent = CorpoWarn) {
                    Text(
                        stringResource(R.string.monitor_bypass_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = CorpoWarn,
                    )
                    Text(
                        stringResource(R.string.monitor_bypass_body),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }

            // ── Live traffic ────────────────────────────────────────────────────────────────
            val active = state.txRate > 0 || state.rxRate > 0
            val trafficAccent = if (active) CorpoAccent else CorpoAccentMuted
            TerminalCard(modifier = Modifier.fillMaxWidth(), accent = trafficAccent) {
                Text(stringResource(R.string.monitor_traffic), style = MaterialTheme.typography.titleSmall, color = trafficAccent)
                Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    RateColumn(
                        iconRes = R.drawable.ic_upload,
                        label = stringResource(R.string.monitor_sent),
                        rate = state.txRate,
                        session = state.txSession,
                        accent = if (state.txRate > 0) CorpoAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    RateColumn(
                        iconRes = R.drawable.ic_download,
                        label = stringResource(R.string.monitor_received),
                        rate = state.rxRate,
                        session = state.rxSession,
                        // Same weight as sent: hue used to tell the two apart, lightness must not,
                        // or received traffic would read as the less important of the two.
                        accent = if (state.rxRate > 0) CorpoAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                }
                val peak = state.history.maxOrNull() ?: 0L
                val sparklineDescription = if (peak > 0L) {
                    stringResource(R.string.monitor_traffic) + " " + stringResource(R.string.monitor_sent) +
                        " " + formatRate(peak)
                } else {
                    stringResource(R.string.monitor_quiet)
                }
                Sparkline(
                    values = state.history,
                    color = if (state.leak) CorpoDanger else CorpoAccent,
                    contentDescription = sparklineDescription,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .padding(top = 10.dp),
                )
                if (!active) {
                    Text(
                        stringResource(R.string.monitor_quiet),
                        style = MaterialTheme.typography.bodySmall,
                        color = CorpoAccentMuted,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }

            // ── Radio states ────────────────────────────────────────────────────────────────
            // Monochrome on purpose: radios being on is the information this screen reports, not a
            // fault. Amber is left to the leak and bypass cards, which flag an actual contradiction.
            val radiosAccent = if (state.radiosSilent) CorpoAccentMuted else CorpoAccent
            TerminalCard(modifier = Modifier.fillMaxWidth(), accent = radiosAccent) {
                Text(stringResource(R.string.monitor_radios), style = MaterialTheme.typography.titleSmall, color = radiosAccent)
                Column(modifier = Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    RadioRow(R.drawable.ic_airplane, stringResource(R.string.target_airplane_mode), state.airplaneOn, onIsSilent = true)
                    RadioRow(R.drawable.ic_wifi, stringResource(R.string.target_wifi), state.wifiOn)
                    RadioRow(R.drawable.ic_data, stringResource(R.string.target_mobile_data), state.dataOn)
                    RadioRow(R.drawable.ic_bluetooth, stringResource(R.string.target_bluetooth), state.bluetoothOn)
                    RadioRow(R.drawable.ic_location, stringResource(R.string.target_location), state.locationOn)
                }
            }

            // ── Outbound connections ────────────────────────────────────────────────────────
            val connections = state.connections
            val connectionsAccent = if (!connections.isNullOrEmpty()) CorpoAccent else CorpoAccentMuted
            TerminalCard(
                modifier = Modifier.fillMaxWidth(),
                accent = connectionsAccent,
            ) {
                Text(stringResource(R.string.monitor_connections), style = MaterialTheme.typography.titleSmall, color = connectionsAccent)
                when {
                    !state.hasBackend -> Text(
                        stringResource(R.string.monitor_connections_need_backend),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    state.connectionsError != null -> Text(
                        stringResource(R.string.monitor_connections_failed, state.connectionsError!!),
                        style = MaterialTheme.typography.bodySmall,
                        color = CorpoWarn,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    connections.isNullOrEmpty() -> Text(
                        stringResource(R.string.monitor_connections_none),
                        style = MaterialTheme.typography.bodySmall,
                        color = CorpoAccentMuted,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    else -> {
                        Text(
                            stringResource(R.string.monitor_connections_count, connections.size),
                            style = MaterialTheme.typography.bodyMedium,
                            color = CorpoAccent,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        Column(modifier = Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            connections.take(MAX_LISTED_CONNECTIONS).forEach { c ->
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        c.proto,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        c.peer,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (connections.size > MAX_LISTED_CONNECTIONS) {
                                Text(
                                    "+${connections.size - MAX_LISTED_CONNECTIONS}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            // ── The "mobile data off is not radio off" explainer ─────────────────────────────
            // Always present and purely educational, so it stays monochrome; an amber card that
            // never goes away trains the user to ignore amber.
            TerminalCard(modifier = Modifier.fillMaxWidth(), accent = CorpoAccentMuted) {
                Text(
                    stringResource(R.string.monitor_hint_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = CorpoAccentMuted,
                )
                Text(
                    stringResource(R.string.monitor_hint_body),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

private const val MAX_LISTED_CONNECTIONS = 12

@Composable
private fun RateColumn(
    iconRes: Int,
    label: String,
    rate: Long,
    session: Long,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(iconRes), contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(formatRate(rate), style = MaterialTheme.typography.titleMedium.merge(MonoData), color = accent)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                formatBytes(session),
                style = MaterialTheme.typography.bodySmall.merge(MonoData),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                stringResource(R.string.monitor_total_session),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
    }
}

@Composable
private fun RadioRow(iconRes: Int, label: String, on: Boolean, onIsSilent: Boolean = false) {
    // Airplane mode is the one radio where "ON" means silence, so it is the inverse of the others.
    // Emitting reads bright, silent reads muted — lightness alone, so nothing here competes with
    // the amber of a real warning elsewhere on the screen.
    val silent = if (onIsSilent) on else !on
    val accent = if (silent) CorpoAccentMuted else CorpoAccent
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Icon(painterResource(iconRes), contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            stringResource(if (on) R.string.monitor_state_on else R.string.monitor_state_off),
            style = MaterialTheme.typography.labelMedium,
            color = accent,
        )
    }
}

/** Sixty-second history of bytes sent per second — makes the "on" bursts visible at a glance. */
@Composable
private fun Sparkline(
    values: List<Long>,
    color: Color,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val outline = MaterialTheme.colorScheme.outline
    val description = contentDescription
    // A bare Canvas is invisible to accessibility services - describe the peak it is showing.
    Canvas(modifier = modifier.semantics { this.contentDescription = description }) {
        val baseline = size.height
        drawLine(outline, Offset(0f, baseline), Offset(size.width, baseline), strokeWidth = 1f)
        if (values.isEmpty()) return@Canvas
        val max = (values.maxOrNull() ?: 0L).coerceAtLeast(1L).toFloat()
        val step = size.width / HISTORY_SLOTS
        values.takeLast(HISTORY_SLOTS.toInt()).forEachIndexed { index, value ->
            val h = (value / max) * size.height
            if (h > 0f) {
                val x = index * step
                drawLine(
                    color = color,
                    start = Offset(x, baseline),
                    end = Offset(x, baseline - h),
                    strokeWidth = (step * 0.6f).coerceAtLeast(1.5f),
                )
            }
        }
    }
}

private const val HISTORY_SLOTS = 60f

package io.github.eversorhn.anonym.ui.panic

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.os.Build
import android.os.PersistableBundle
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.eversorhn.anonym.AnonymApp
import io.github.eversorhn.anonym.R
import io.github.eversorhn.anonym.core.exec.BackendState
import io.github.eversorhn.anonym.panic.PanicDaemonInstaller
import io.github.eversorhn.anonym.ui.components.CorpoButton
import io.github.eversorhn.anonym.ui.components.CorpoOutlinedButton
import io.github.eversorhn.anonym.ui.components.FormContainer
import io.github.eversorhn.anonym.ui.components.TerminalCard
import io.github.eversorhn.anonym.ui.theme.CorpoWarn
import io.github.eversorhn.anonym.ui.theme.CorpoDanger
import io.github.eversorhn.anonym.ui.theme.CorpoAccent
import io.github.eversorhn.anonym.ui.theme.MonoData

/** Minimums the generator/daemon enforce anyway — surfaced here so the fields never lie. */
private const val MIN_PASSWORD_LENGTH = 4
private const val MIN_PRESS_COUNT = 2
private const val MIN_WINDOW_SECONDS = 1L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PanicSetupScreen(
    onBack: () -> Unit,
    onOpenPermissions: () -> Unit,
    viewModel: PanicViewModel = viewModel(),
) {
    val context = LocalContext.current
    val app = context.applicationContext as AnonymApp
    val backendState by app.executorManager.state.collectAsStateWithLifecycle()
    val rootAvailable = backendState == BackendState.RootAvailable
    val shizukuOnly = backendState == BackendState.ShizukuAvailable && !rootAvailable
    val canArm = rootAvailable || backendState == BackendState.ShizukuAvailable

    val config by viewModel.configFlow.collectAsStateWithLifecycle()
    val pendingPassword by viewModel.pendingPassword.collectAsStateWithLifecycle()
    val armResult by viewModel.armResult.collectAsStateWithLifecycle()
    val daemonRunning by viewModel.daemonRunning.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val hasStoredCredential by viewModel.hasStoredCredential.collectAsStateWithLifecycle()
    val panic = config?.panicLock

    // Check whether the detached watcher is actually alive whenever the screen shows ARMED.
    LaunchedEffect(panic?.armed, backendState) {
        if (panic?.armed == true) viewModel.refreshDaemonStatus()
    }

    var currentCredential by remember { mutableStateOf("") }
    // Seeded once, when the config first arrives — re-seeding on every emission would fight typing.
    var seeded by remember { mutableStateOf(false) }
    var passwordLength by remember { mutableStateOf("") }
    var pressCount by remember { mutableStateOf("") }
    var windowSeconds by remember { mutableStateOf("") }
    LaunchedEffect(panic) {
        val loaded = panic ?: return@LaunchedEffect
        if (!seeded) {
            passwordLength = loaded.passwordLength.toString()
            pressCount = loaded.pressCount.toString()
            windowSeconds = (loaded.windowMillis / 1000).toString()
            seeded = true
        }
    }
    var backupConfirmed by remember { mutableStateOf(false) }
    // Two staged confirmations before arming: type a fixed three-word phrase, then a freshly
    // generated six-digit code. Typing exact text cannot happen by accident in a pocket.
    var armStep by remember { mutableIntStateOf(0) }
    var phraseInput by remember { mutableStateOf("") }
    var codeInput by remember { mutableStateOf("") }
    var verifyCode by remember { mutableStateOf("") }

    if (panic != null && armStep > 0) {
        val phrase = stringResource(R.string.panic_confirm_phrase)
        val phraseOk = phraseInput.trim().replace(Regex("""\s+"""), " ").equals(phrase, ignoreCase = true)

        if (armStep == 1) {
            AlertDialog(
                onDismissRequest = { armStep = 0 },
                title = { Text(stringResource(R.string.panic_arm_dialog_title), color = CorpoDanger) },
                text = {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        Text(
                            stringResource(
                                R.string.panic_arm_dialog_body,
                                passwordLength.toIntOrNull() ?: panic.passwordLength,
                                pressCount.toIntOrNull() ?: panic.pressCount,
                                windowSeconds.toIntOrNull() ?: (panic.windowMillis / 1000).toInt(),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            stringResource(R.string.panic_confirm_phrase_instruction),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                        Text(
                            phrase,
                            style = MaterialTheme.typography.titleMedium,
                            color = CorpoAccent,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                        OutlinedTextField(
                            value = phraseInput,
                            onValueChange = { phraseInput = it },
                            singleLine = true,
                            isError = phraseInput.isNotEmpty() && !phraseOk,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = phraseOk,
                        onClick = {
                            codeInput = ""
                            verifyCode = (1..6).map { "0123456789".random() }.joinToString("")
                            armStep = 2
                        },
                    ) {
                        Text(stringResource(R.string.panic_confirm_continue), color = if (phraseOk) CorpoDanger else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { armStep = 0; phraseInput = "" }) {
                        Text(stringResource(R.string.panic_dialog_cancel))
                    }
                },
            )
        }

        if (armStep == 2) {
            val codeOk = codeInput.trim() == verifyCode
            AlertDialog(
                onDismissRequest = { armStep = 0 },
                title = { Text(stringResource(R.string.panic_confirm_code_title), color = CorpoDanger) },
                text = {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        Text(stringResource(R.string.panic_confirm_code_body), style = MaterialTheme.typography.bodySmall)
                        Text(
                            verifyCode,
                            style = MaterialTheme.typography.titleLarge,
                            color = CorpoAccent,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                        OutlinedTextField(
                            value = codeInput,
                            onValueChange = { codeInput = it.filter { c -> c.isDigit() }.take(6) },
                            singleLine = true,
                            isError = codeInput.isNotEmpty() && !codeOk,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = codeOk,
                        onClick = {
                            armStep = 0
                            phraseInput = ""
                            codeInput = ""
                            viewModel.confirmBackupAndArm()
                        },
                    ) {
                        Text(stringResource(R.string.panic_arm), color = if (codeOk) CorpoDanger else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { armStep = 0; phraseInput = ""; codeInput = "" }) {
                        Text(stringResource(R.string.panic_dialog_cancel))
                    }
                },
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.panic_setup_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                },
            )
        },
    ) { padding ->
        FormContainer(scaffoldPadding = padding) {
            TerminalCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    stringResource(R.string.panic_warning_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = CorpoDanger,
                )
                Text(
                    stringResource(R.string.panic_warning_body),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            // Everything below needs the persisted panic config; the bar and the warning above
            // render immediately so the screen is never a bare black frame while it loads.
            when {
                panic == null -> Unit

                panic.armed -> {
                    TerminalCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            stringResource(R.string.panic_status_armed),
                            style = MaterialTheme.typography.titleMedium,
                            color = CorpoDanger,
                        )
                        val (daemonText, daemonColor) = when (daemonRunning) {
                            null -> R.string.panic_daemon_checking to MaterialTheme.colorScheme.onSurfaceVariant
                            true -> R.string.panic_daemon_running to CorpoAccent
                            false -> R.string.panic_daemon_not_running to CorpoDanger
                        }
                        Text(
                            stringResource(daemonText),
                            style = MaterialTheme.typography.bodySmall,
                            color = daemonColor,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        // Disarming is the safe direction, so it stays a single tap — no dialog.
                        CorpoButton(
                            text = stringResource(if (isBusy) R.string.common_working else R.string.panic_disarm),
                            onClick = { viewModel.disarm() },
                            enabled = !isBusy,
                            container = CorpoDanger,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        )
                    }
                }

                // A missing backend is the same condition the dashboard flags in amber, so it is
                // amber here too — and it offers the way out, or this screen is a dead end that
                // says "not usable" without saying where to go.
                !canArm -> {
                    TerminalCard(modifier = Modifier.fillMaxWidth(), accent = CorpoWarn) {
                        Text(
                            stringResource(R.string.panic_backend_required),
                            style = MaterialTheme.typography.bodySmall,
                            color = CorpoWarn,
                        )
                        CorpoOutlinedButton(
                            text = stringResource(R.string.home_backend_setup),
                            onClick = onOpenPermissions,
                            accent = CorpoWarn,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        )
                    }
                }

                else -> {
                    if (shizukuOnly) {
                        TerminalCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                stringResource(R.string.panic_shizuku_experimental_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = CorpoWarn,
                            )
                            Text(
                                stringResource(R.string.panic_shizuku_experimental_body),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }

                    TerminalCard(modifier = Modifier.fillMaxWidth()) {
                        // A credential kept from a previous visit still counts: the field starts
                        // empty on re-entry, and typing here replaces what is stored.
                        val usingStored = hasStoredCredential && currentCredential.isEmpty()
                        OutlinedTextField(
                            value = currentCredential,
                            onValueChange = {
                                currentCredential = it
                                viewModel.setCurrentCredential(it)
                            },
                            label = { Text(stringResource(R.string.panic_current_credential_label)) },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            supportingText = if (usingStored) {
                                { Text(stringResource(R.string.panic_credential_stored_hint)) }
                            } else {
                                null
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            stringResource(R.string.panic_current_credential_hint),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }

                    TerminalCard(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = passwordLength,
                            onValueChange = { passwordLength = it.filter { c -> c.isDigit() } },
                            label = { Text(stringResource(R.string.panic_password_length)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = pressCount,
                            onValueChange = { pressCount = it.filter { c -> c.isDigit() } },
                            label = { Text(stringResource(R.string.panic_press_count)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                        )
                        OutlinedTextField(
                            value = windowSeconds,
                            onValueChange = { windowSeconds = it.filter { c -> c.isDigit() } },
                            label = { Text(stringResource(R.string.panic_window)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                        )
                        CorpoButton(
                            text = stringResource(R.string.panic_generate_preview),
                            onClick = {
                                val length = (passwordLength.toIntOrNull() ?: 100).coerceAtLeast(MIN_PASSWORD_LENGTH)
                                val presses = (pressCount.toIntOrNull() ?: 5).coerceAtLeast(MIN_PRESS_COUNT)
                                val window = (windowSeconds.toLongOrNull() ?: 3L).coerceAtLeast(MIN_WINDOW_SECONDS)
                                // Write the coerced values back so the fields show what was
                                // actually used instead of the rejected input.
                                passwordLength = length.toString()
                                pressCount = presses.toString()
                                windowSeconds = window.toString()
                                viewModel.updateTuning(presses, window * 1000)
                                viewModel.generateNextPassword(length)
                            },
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        )
                    }

                    if (pendingPassword != null) {
                        TerminalCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                stringResource(R.string.panic_next_password_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = CorpoAccent,
                            )
                            SelectionContainer {
                                Text(
                                    pendingPassword.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium.merge(MonoData),
                                    modifier = Modifier.padding(top = 8.dp),
                                )
                            }
                            val copiedMessage = stringResource(R.string.panic_copied)
                            CorpoButton(
                                text = stringResource(R.string.panic_copy_password),
                                onClick = {
                                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                                    val clip = ClipData.newPlainText("ANONYM", pendingPassword.orEmpty()).apply {
                                        description.extras = PersistableBundle().apply {
                                            putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                                        }
                                    }
                                    clipboard.setPrimaryClip(clip)
                                    // Android 13+ shows its own clipboard confirmation overlay.
                                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                                        Toast.makeText(context, copiedMessage, Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            )
                        }

                        TerminalCard(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = backupConfirmed,
                                    onCheckedChange = { backupConfirmed = it },
                                )
                                Text(
                                    stringResource(R.string.panic_backup_confirm_label),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                            CorpoButton(
                                text = stringResource(if (isBusy) R.string.common_working else R.string.panic_arm),
                                onClick = { phraseInput = ""; armStep = 1 },
                                enabled = backupConfirmed &&
                                    (currentCredential.isNotEmpty() || hasStoredCredential) &&
                                    !isBusy,
                                container = CorpoDanger,
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            )
                            // Failures belong next to the button that caused them, not at the
                            // bottom of a long scroll.
                            ArmFailureText(armResult, Modifier.padding(top = 8.dp))
                        }
                    } else {
                        ArmFailureText(armResult, Modifier)
                    }
                }
            }
        }
    }
}

/** Renders the failure branches of [PanicDaemonInstaller.ArmResult]; nothing for success/idle. */
@Composable
private fun ArmFailureText(
    armResult: PanicDaemonInstaller.ArmResult?,
    modifier: Modifier = Modifier,
) {
    when (armResult) {
        is PanicDaemonInstaller.ArmResult.CommandFailed ->
            Text(armResult.message, color = CorpoDanger, style = MaterialTheme.typography.bodySmall, modifier = modifier)
        PanicDaemonInstaller.ArmResult.NoPowerKeyDeviceFound ->
            Text(
                stringResource(R.string.panic_no_power_device),
                color = CorpoDanger,
                style = MaterialTheme.typography.bodySmall,
                modifier = modifier,
            )
        PanicDaemonInstaller.ArmResult.CredentialRejected ->
            Text(
                stringResource(R.string.panic_credential_rejected),
                color = CorpoDanger,
                style = MaterialTheme.typography.bodySmall,
                modifier = modifier,
            )
        else -> Unit
    }
}

package io.github.eversorhn.anonym.ui.panic

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.eversorhn.anonym.AnonymApp
import io.github.eversorhn.anonym.core.exec.BackendState
import io.github.eversorhn.anonym.data.model.AppConfig
import io.github.eversorhn.anonym.data.model.PanicLockConfig
import io.github.eversorhn.anonym.panic.PanicDaemonInstaller
import io.github.eversorhn.anonym.panic.PasswordGenerator
import io.github.eversorhn.anonym.panic.SecureCredentialStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PanicViewModel(application: Application) : AndroidViewModel(application) {

    private val app get() = getApplication<AnonymApp>()
    private val credentialStore = SecureCredentialStore(app)

    /**
     * Picks the panic backend: root (strong, reboot-persistent) when available, otherwise the
     * experimental Shizuku path. Resolved per action so a backend that appears/disappears
     * mid-session is honoured. Returns null when neither backend is usable.
     */
    private fun daemonInstaller(): PanicDaemonInstaller? = when (app.executorManager.state.value) {
        BackendState.RootAvailable -> PanicDaemonInstaller(app.executorManager.rootOnlyExecutor())
        BackendState.ShizukuAvailable -> PanicDaemonInstaller(app.executorManager.shizukuOnlyExecutor())
        else -> null
    }

    val configFlow: StateFlow<AppConfig?> = app.configRepository.configFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), null,
    )

    private val _pendingPassword = MutableStateFlow(credentialStore.getNextPassword())
    val pendingPassword: StateFlow<String?> = _pendingPassword.asStateFlow()

    private val _armResult = MutableStateFlow<PanicDaemonInstaller.ArmResult?>(null)
    val armResult: StateFlow<PanicDaemonInstaller.ArmResult?> = _armResult.asStateFlow()

    /**
     * True while a privileged arm/disarm round-trip is in flight. Those shell out to root/Shizuku
     * and can take seconds, so the UI needs something to disable and something to say.
     */
    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    /**
     * Whether a lock-screen credential is already in the Keystore from a previous visit. The
     * password field starts empty on re-entry, so without this the Arm button would look broken.
     */
    private val _hasStoredCredential = MutableStateFlow(!credentialStore.getCurrentCredential().isNullOrEmpty())
    val hasStoredCredential: StateFlow<Boolean> = _hasStoredCredential.asStateFlow()

    /** null = check in progress, true/false = watcher daemon alive or not. */
    private val _daemonRunning = MutableStateFlow<Boolean?>(null)
    val daemonRunning: StateFlow<Boolean?> = _daemonRunning.asStateFlow()

    /**
     * Verifies the armed state against reality: the config may say ARMED while the detached
     * watcher died (crash, OEM task killer, Shizuku reboot). Surfacing that beats a false
     * sense of protection.
     */
    fun refreshDaemonStatus() {
        _daemonRunning.value = null
        viewModelScope.launch {
            _daemonRunning.value = daemonInstaller()?.isWatcherRunning() ?: false
        }
    }

    fun generateNextPassword(length: Int) {
        _armResult.value = null
        val password = PasswordGenerator.generate(length)
        credentialStore.saveNextPassword(password)
        _pendingPassword.value = password
        updatePanicConfig { it.copy(passwordLength = length, backupConfirmedAtEpochMillis = null) }
    }

    fun setCurrentCredential(value: String) {
        credentialStore.saveCurrentCredential(value)
        _hasStoredCredential.value = value.isNotEmpty()
    }

    fun updateTuning(pressCount: Int, windowMillis: Long) {
        updatePanicConfig { it.copy(pressCount = pressCount, windowMillis = windowMillis) }
    }

    fun confirmBackupAndArm() {
        if (_isBusy.value) return
        _armResult.value = null
        val old = credentialStore.getCurrentCredential()
        val next = credentialStore.getNextPassword()
        if (old.isNullOrEmpty() || next.isNullOrEmpty()) {
            _armResult.value = PanicDaemonInstaller.ArmResult.CommandFailed("Missing credential or pending password")
            return
        }
        val installer = daemonInstaller()
        if (installer == null) {
            _armResult.value = PanicDaemonInstaller.ArmResult.CommandFailed("No privileged backend available (root or Shizuku)")
            return
        }
        _isBusy.value = true
        viewModelScope.launch {
            try {
                val config = configFlow.value?.panicLock ?: PanicLockConfig()
                val result = installer.arm(old, next, config.pressCount, config.windowMillis / 1000)
                _armResult.value = result
                if (result is PanicDaemonInstaller.ArmResult.Armed) {
                    _daemonRunning.value = true
                    updatePanicConfig {
                        it.copy(
                            armed = true,
                            backupConfirmedAtEpochMillis = System.currentTimeMillis(),
                        )
                    }
                    // The daemon holds both secrets in RAM and has shredded its plaintext on-disk
                    // copies. We deliberately KEEP the app's Keystore-encrypted copies (never
                    // plaintext) while armed: they are what BootReceiver re-arms the daemon from
                    // after a reboot — including this app's own scheduled reboot. Cleared on disarm.
                    _pendingPassword.value = null
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun disarm() {
        if (_isBusy.value) return
        _armResult.value = null
        _isBusy.value = true
        viewModelScope.launch {
            try {
                daemonInstaller()?.disarm()
                credentialStore.clear()
                _pendingPassword.value = null
                _hasStoredCredential.value = false
                updatePanicConfig { PanicLockConfig() }
            } finally {
                _isBusy.value = false
            }
        }
    }

    private fun updatePanicConfig(transform: (PanicLockConfig) -> PanicLockConfig) {
        viewModelScope.launch {
            app.configRepository.update { it.copy(panicLock = transform(it.panicLock)) }
        }
    }
}

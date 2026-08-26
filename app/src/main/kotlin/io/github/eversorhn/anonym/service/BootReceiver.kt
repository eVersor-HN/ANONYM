package io.github.eversorhn.anonym.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.eversorhn.anonym.AnonymApp
import io.github.eversorhn.anonym.data.BootFlagMirror
import io.github.eversorhn.anonym.data.model.PanicLockConfig
import io.github.eversorhn.anonym.panic.PanicDaemonInstaller
import io.github.eversorhn.anonym.panic.SecureCredentialStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }

        val app = context.applicationContext as AnonymApp
        val isBoot = intent.action == Intent.ACTION_BOOT_COMPLETED

        // Keep the process alive across the async work: reboot bookkeeping, panic re-arm, and
        // (re)starting the foreground service all need to finish after onReceive() returns.
        val pending = goAsync()
        app.appScope.launch {
            try {
                if (isBoot) {
                    app.configRepository.update { config ->
                        config.copy(rebootRule = config.rebootRule.copy(lastRebootEpochMillis = System.currentTimeMillis()))
                    }
                    // A reboot (including our own scheduled one) kills the detached panic daemon.
                    // If the user left it armed, bring it back up so protection is not silently lost.
                    val config = app.configRepository.configFlow.first()
                    if (config.panicLock.armed && !rearmPanic(app, config.panicLock)) {
                        // Fail-visible: mark it disarmed and tell the user, instead of silently
                        // pretending protection survived the reboot.
                        app.configRepository.update {
                            it.copy(panicLock = it.panicLock.copy(armed = false))
                        }
                        NotificationHelper.notifyPanicRearmFailed(app)
                    }
                    // Re-arm the forced-reboot daemon so the protective reboot keeps recurring
                    // across boots (root; under Shizuku it will not be running this early).
                    if (config.rebootRule.enabled && config.rebootRule.forced) {
                        RebootDaemonInstaller(app.executorManager::exec)
                            .arm(config.rebootRule.interval.toMillis() / 1000)
                    }
                }

                if (BootFlagMirror.read(context)) {
                    AutomationService.start(context)
                }
            } finally {
                pending.finish()
            }
        }
    }

    /**
     * Re-installs the panic daemon from the Keystore-encrypted credentials. Fail-closed for the
     * password itself: if the credentials are missing or root is unavailable, no password is
     * touched. After an untriggered reboot the stored `old` credential is still the current one,
     * so this restores the exact armed state. If a trigger had already rotated the password, the
     * stale `old` simply makes a future trigger a no-op (the lock screen stays on the new
     * password) until the user reconfigures — never a lockout.
     *
     * @return true when the watcher daemon is armed again, false when protection is lost.
     */
    private suspend fun rearmPanic(app: AnonymApp, panic: PanicLockConfig): Boolean {
        val store = SecureCredentialStore(app)
        val old = store.getCurrentCredential()
        val next = store.getNextPassword()
        if (old.isNullOrEmpty() || next.isNullOrEmpty()) return false

        val installer = PanicDaemonInstaller(app.executorManager.rootOnlyExecutor())
        return installer.arm(old, next, panic.pressCount, panic.windowMillis / 1000) is
            PanicDaemonInstaller.ArmResult.Armed
    }
}

package io.github.eversorhn.anonym.core.exec

import android.content.Context
import io.github.eversorhn.anonym.data.model.BackendPreference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface BackendState {
    data object NoneAvailable : BackendState
    data object RootAvailable : BackendState
    data object ShizukuNeedsPermission : BackendState
    data object ShizukuAvailable : BackendState
}

/** Independent Shizuku availability, so the setup screen can show it regardless of preference. */
enum class ShizukuAvailability { UNREACHABLE, NEEDS_PERMISSION, AVAILABLE }

/**
 * Detects and selects between the Root and Shizuku backends. Deliberately re-probes on every
 * exec() failure rather than caching "unavailable" forever — lets the app self-heal once Shizuku
 * is reopened by the user after a reboot, or once root access is granted mid-session.
 */
class PrivilegedExecutorManager(context: Context) {

    private val appContext = context.applicationContext
    private val rootExecutor = RootExecutor()
    private val shizukuExecutor = ShizukuExecutor(appContext)

    // Effective backend given the current preference (drives the home card, panic, exec routing).
    private val _state = MutableStateFlow<BackendState>(BackendState.NoneAvailable)
    val state: StateFlow<BackendState> = _state.asStateFlow()

    // Raw, preference-independent availabilities (drive the setup screen's two cards).
    private val _rootAvailable = MutableStateFlow(false)
    val rootAvailable: StateFlow<Boolean> = _rootAvailable.asStateFlow()
    private val _shizukuAvailability = MutableStateFlow(ShizukuAvailability.UNREACHABLE)
    val shizukuAvailability: StateFlow<ShizukuAvailability> = _shizukuAvailability.asStateFlow()

    var preference: BackendPreference = BackendPreference.AUTO

    suspend fun refreshState() {
        val root = rootExecutor.hasPermission()
        val shizuku = probeShizuku()
        _rootAvailable.value = root
        _shizukuAvailability.value = shizuku
        _state.value = effectiveState(preference, root, shizuku)
    }

    private suspend fun probeShizuku(): ShizukuAvailability {
        if (!shizukuExecutor.isAvailable()) return ShizukuAvailability.UNREACHABLE
        return if (shizukuExecutor.hasPermission()) {
            ShizukuAvailability.AVAILABLE
        } else {
            ShizukuAvailability.NEEDS_PERMISSION
        }
    }

    /** The backend the app will actually use — honours [preference] rather than always root-first. */
    private fun effectiveState(pref: BackendPreference, root: Boolean, shizuku: ShizukuAvailability): BackendState {
        fun shizukuState(): BackendState = when (shizuku) {
            ShizukuAvailability.AVAILABLE -> BackendState.ShizukuAvailable
            ShizukuAvailability.NEEDS_PERMISSION -> BackendState.ShizukuNeedsPermission
            ShizukuAvailability.UNREACHABLE -> BackendState.NoneAvailable
        }
        return when (pref) {
            BackendPreference.ROOT -> if (root) BackendState.RootAvailable else BackendState.NoneAvailable
            BackendPreference.SHIZUKU -> shizukuState()
            BackendPreference.AUTO -> if (root) BackendState.RootAvailable else shizukuState()
        }
    }

    suspend fun requestShizukuPermission(): Boolean {
        val granted = shizukuExecutor.requestPermission()
        refreshState()
        return granted
    }

    suspend fun checkRoot(): Boolean {
        val granted = rootExecutor.requestPermission()
        refreshState()
        return granted
    }

    /**
     * Executes [command] on whichever backend is currently usable, honoring [preference].
     *
     * If the primary backend fails (or none is usable), the availability state is re-probed
     * (self-healing) and — in AUTO mode only — the *other* concrete backend is tried, provided it
     * currently has permission. With an explicit ROOT/SHIZUKU preference there is no other backend.
     *
     * The result of the last backend that actually ran is always returned, so a genuine command
     * failure (non-zero exit, stderr) reaches the caller instead of being masked. The synthetic
     * "No privileged access available" result is only returned when no backend ran at all.
     */
    suspend fun exec(command: String): ShellResult {
        val primary = selectExecutor()
        var primaryResult: ShellResult? = null
        if (primary != null) {
            primaryResult = primary.exec(command)
            if (primaryResult.isSuccess) return primaryResult
        }

        // Primary failed or unavailable: re-probe (so the state flows self-heal) and pick the other backend.
        refreshState()
        val fallback = selectFallbackExecutor(primary)
        if (fallback != null) {
            return fallback.exec(command)
        }
        return primaryResult
            ?: ShellResult(-1, emptyList(), listOf("No privileged access available (neither root nor Shizuku)"))
    }

    /**
     * The concrete backend that is NOT [primary] and currently has permission, or null. Only AUTO
     * may fall over; an explicit ROOT/SHIZUKU preference has no alternative backend.
     */
    private suspend fun selectFallbackExecutor(primary: PrivilegedExecutor?): PrivilegedExecutor? {
        if (preference != BackendPreference.AUTO) return null
        return when {
            primary === rootExecutor -> shizukuExecutor.takeIf { it.hasPermission() }
            primary === shizukuExecutor -> rootExecutor.takeIf { it.hasPermission() }
            // No primary ran at all: after the re-probe, try anything that is usable now.
            else -> selectExecutor()
        }
    }

    private suspend fun selectExecutor(): PrivilegedExecutor? {
        return when (preference) {
            BackendPreference.ROOT -> rootExecutor.takeIf { it.hasPermission() }
            BackendPreference.SHIZUKU -> shizukuExecutor.takeIf { it.hasPermission() }
            BackendPreference.AUTO -> when {
                rootExecutor.hasPermission() -> rootExecutor
                shizukuExecutor.hasPermission() -> shizukuExecutor
                else -> null
            }
        }
    }

    /** Root executor — the strong, reboot-persistent backend for the panic-lock. */
    fun rootOnlyExecutor(): PrivilegedExecutor = rootExecutor

    /**
     * Shizuku executor — the experimental panic-lock backend. Weaker guarantee than root:
     * the watcher orphans to a shell-uid (2000) process that survives until reboot, but there
     * is no auto re-arm on boot (Shizuku is not running that early), and `locksettings
     * set-password` from shell uid is not guaranteed across all OEM/Android versions.
     */
    fun shizukuOnlyExecutor(): PrivilegedExecutor = shizukuExecutor
}

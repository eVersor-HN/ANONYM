package io.github.eversorhn.anonym.service

import android.content.Context
import android.content.Intent
import android.bluetooth.BluetoothManager
import android.content.pm.ServiceInfo
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.os.IBinder
import android.provider.Settings
import androidx.core.app.ServiceCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import io.github.eversorhn.anonym.AnonymApp
import io.github.eversorhn.anonym.data.AppConfigRepository
import io.github.eversorhn.anonym.data.model.AppConfig
import io.github.eversorhn.anonym.data.model.RebootRuleConfig
import io.github.eversorhn.anonym.data.model.ToggleRuleConfig
import io.github.eversorhn.anonym.data.model.ToggleTarget
import io.github.eversorhn.anonym.core.CountdownFormat
import io.github.eversorhn.anonym.core.exec.PrivilegedExecutorManager
import io.github.eversorhn.anonym.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class AutomationService : LifecycleService() {

    private lateinit var configRepository: AppConfigRepository
    private lateinit var executorManager: PrivilegedExecutorManager
    private var wifiManager: WifiManager? = null

    override fun onCreate() {
        super.onCreate()
        val app = application as AnonymApp
        configRepository = app.configRepository
        executorManager = app.executorManager
        wifiManager = applicationContext.getSystemService(WIFI_SERVICE) as? WifiManager

        ServiceCompat.startForeground(
            this,
            NotificationHelper.NOTIFICATION_ID,
            NotificationHelper.buildStatusNotification(this, getString(R.string.notification_initializing)),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
        )

        lifecycleScope.launch {
            configRepository.configFlow.collectLatest { config ->
                if (!config.masterAutomationEnabled) {
                    stopSelf()
                    return@collectLatest
                }
                runAllRules(config)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        return START_STICKY
    }

    override fun onBind(intent: Intent): IBinder? {
        super.onBind(intent)
        return null
    }

    private suspend fun runAllRules(config: AppConfig) = coroutineScope {
        launch { runToggleLoop(ToggleTarget.WIFI, config.wifiRule) }
        launch { runToggleLoop(ToggleTarget.MOBILE_DATA, config.dataRule) }
        launch { runToggleLoop(ToggleTarget.AIRPLANE_MODE, config.airplaneModeRule) }
        launch { runToggleLoop(ToggleTarget.BLUETOOTH, config.bluetoothRule) }
        launch { runToggleLoop(ToggleTarget.LOCATION, config.locationRule) }
        launch { runRebootLoop(config.rebootRule) }
        launch { runStatusNotificationLoop(config) }
    }

    private suspend fun runToggleLoop(target: ToggleTarget, ruleConfig: ToggleRuleConfig) {
        if (!ruleConfig.enabled) return
        val effectiveAnchor = ruleConfig.cycleAnchorEpochMillis ?: System.currentTimeMillis()
        val stableConfig = ruleConfig.copy(cycleAnchorEpochMillis = effectiveAnchor)
        while (true) {
            val now = System.currentTimeMillis()
            val phase = RuleScheduler.computeTogglePhase(stableConfig, now) ?: return
            ensureToggleState(target, phase.shouldBeOn)
            delay(phase.millisUntilNextTransition.coerceAtMost(WATCHDOG_INTERVAL_MS).coerceAtLeast(1_000L))
        }
    }

    private suspend fun runRebootLoop(rebootConfig: RebootRuleConfig) {
        // Forced reboots are handled by a detached daemon (survives the app being stopped), so the
        // in-service loop must not also reboot.
        if (!rebootConfig.enabled || rebootConfig.forced) return
        val effectiveLast = rebootConfig.lastRebootEpochMillis ?: System.currentTimeMillis()
        val stableConfig = rebootConfig.copy(lastRebootEpochMillis = effectiveLast)
        while (true) {
            val now = System.currentTimeMillis()
            if (RuleScheduler.isRebootDue(stableConfig, now)) {
                executorManager.exec("reboot")
                return // device is rebooting; BootReceiver will restart everything fresh
            }
            val sleep = RuleScheduler.millisUntilReboot(stableConfig, now).coerceAtMost(WATCHDOG_INTERVAL_MS)
            delay(sleep.coerceAtLeast(1_000L))
        }
    }

    private suspend fun runStatusNotificationLoop(config: AppConfig) {
        while (true) {
            updateNotification(buildStatusText(config))
            delay(1_000L)
        }
    }

    private fun buildStatusText(config: AppConfig): String {
        val now = System.currentTimeMillis()
        val parts = buildList {
            listOf(
                ToggleTarget.WIFI to config.wifiRule,
                ToggleTarget.MOBILE_DATA to config.dataRule,
                ToggleTarget.AIRPLANE_MODE to config.airplaneModeRule,
                ToggleTarget.BLUETOOTH to config.bluetoothRule,
                ToggleTarget.LOCATION to config.locationRule,
            ).forEach { (target, rule) ->
                val phase = RuleScheduler.computeTogglePhase(rule, now)
                val targetName = getString(target.labelRes)
                when {
                    !rule.enabled -> Unit // no line: an unused rule is just noise in the countdown list
                    phase == null -> add(getString(R.string.notification_unmanaged, targetName))
                    else -> {
                        val state = getString(if (phase.shouldBeOn) R.string.home_state_on else R.string.home_state_off)
                        val eta = CountdownFormat.format(this@AutomationService, phase.millisUntilNextTransition)
                        add(getString(R.string.notification_toggle_line, targetName, state, eta))
                    }
                }
            }
            if (config.rebootRule.enabled) {
                add(
                    getString(
                        R.string.notification_reboot_line,
                        CountdownFormat.format(this@AutomationService, RuleScheduler.millisUntilReboot(config.rebootRule, now)),
                    ),
                )
            }
        }
        // Every rule disabled: say so rather than showing an empty notification body.
        if (parts.isEmpty()) return getString(R.string.notification_no_timed_changes)
        return parts.joinToString("\n")
    }

    private suspend fun ensureToggleState(target: ToggleTarget, desiredOn: Boolean) {
        val actualOn = readActualState(target)
        if (actualOn == desiredOn) return
        val command = if (desiredOn) target.command.on else target.command.off
        executorManager.exec(command)
    }

    /**
     * Best-effort read of the target's real current state so commands are only issued when the
     * device disagrees with the schedule (instead of on every transition). Null means "unknown",
     * in which case the command is sent unconditionally — never worse than the old behaviour.
     */
    private fun readActualState(target: ToggleTarget): Boolean? = runCatching {
        when (target) {
            ToggleTarget.WIFI -> wifiManager?.isWifiEnabled
            ToggleTarget.MOBILE_DATA -> when (Settings.Global.getInt(contentResolver, "mobile_data", -1)) {
                1 -> true
                0 -> false
                else -> null
            }
            ToggleTarget.AIRPLANE_MODE -> when (Settings.Global.getInt(contentResolver, Settings.Global.AIRPLANE_MODE_ON, -1)) {
                1 -> true
                0 -> false
                else -> null
            }
            ToggleTarget.BLUETOOTH -> getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled
            ToggleTarget.LOCATION -> getSystemService(LocationManager::class.java)?.isLocationEnabled
        }
    }.getOrNull() // SecurityException (missing BLUETOOTH_CONNECT etc.) or any other failure -> unknown

    private fun updateNotification(text: String) {
        NotificationHelper.ensureChannel(this)
        val notification = NotificationHelper.buildStatusNotification(this, text)
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        manager.notify(NotificationHelper.NOTIFICATION_ID, notification)
    }

    companion object {
        private val WATCHDOG_INTERVAL_MS = TimeUnit.SECONDS.toMillis(60)

        fun start(context: Context) {
            val intent = Intent(context, AutomationService::class.java)
            androidx.core.content.ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, AutomationService::class.java))
        }
    }
}

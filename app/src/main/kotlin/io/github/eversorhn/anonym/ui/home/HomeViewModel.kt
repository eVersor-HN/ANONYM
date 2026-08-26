package io.github.eversorhn.anonym.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.eversorhn.anonym.AnonymApp
import io.github.eversorhn.anonym.core.exec.BackendState
import io.github.eversorhn.anonym.data.model.AppConfig
import io.github.eversorhn.anonym.service.AutomationService
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val app get() = getApplication<AnonymApp>()

    val configFlow: StateFlow<AppConfig> = app.configRepository.configFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), AppConfig(),
    )

    val backendState: StateFlow<BackendState> = app.executorManager.state

    fun setMasterEnabled(enabled: Boolean) {
        viewModelScope.launch {
            app.configRepository.update { it.copy(masterAutomationEnabled = enabled) }
            if (enabled) {
                AutomationService.start(app)
            } else {
                AutomationService.stop(app)
            }
        }
    }

    /** Triggers Shizuku's own "connect / grant permission" dialog (the Canta-style flow). */
    fun connectShizuku() {
        viewModelScope.launch { app.executorManager.requestShizukuPermission() }
    }
}

package com.familycall.launcher.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.familycall.launcher.FamilyCallApp
import com.familycall.launcher.data.Child
import com.familycall.launcher.data.Settings
import com.familycall.launcher.domain.LaunchPlan
import com.familycall.launcher.telegram.LaunchResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class Screen { HOME, SETUP, EDIT, APPS }

/** Full-screen message on top of the photos. */
sealed interface HomeMessage {
    /** [plan] is null for the short moment while we work out what Telegram can do. */
    data class Opening(val child: Child, val plan: LaunchPlan?) : HomeMessage
    data object TelegramMissing : HomeMessage
    data class Failed(val child: Child) : HomeMessage
}

data class HomeUiState(
    val loaded: Boolean = false,
    val children: List<Child> = emptyList(),
    val settings: Settings = Settings(),
    /** True after the green Call button: the same photos now make normal phone calls. */
    val phoneMode: Boolean = false,
    val message: HomeMessage? = null,
    val screen: Screen = Screen.HOME,
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as FamilyCallApp

    private data class Local(
        val phoneMode: Boolean = false,
        val message: HomeMessage? = null,
        val screen: Screen = Screen.HOME,
    )

    private val local = MutableStateFlow(Local())

    val state: StateFlow<HomeUiState> =
        combine(app.children.observeAll(), app.settings.settings, local) { children, settings, now ->
            HomeUiState(
                loaded = true,
                children = children,
                settings = settings,
                phoneMode = now.phoneMode,
                message = now.message,
                screen = now.screen,
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, HomeUiState())

    /** Repeated taps while something is opening are ignored, so shaky hands cannot start it twice. */
    fun onChildTapped(child: Child) {
        if (local.value.message != null) return
        val opening = HomeMessage.Opening(child, null)
        local.update { it.copy(message = opening) }
        viewModelScope.launch {
            val plan = app.telegram.planFor(child)
            local.update { now ->
                when {
                    now.message != opening -> now // Home was pressed meanwhile.
                    plan == LaunchPlan.TelegramMissing -> now.copy(message = HomeMessage.TelegramMissing)
                    else -> now.copy(message = HomeMessage.Opening(child, plan))
                }
            }
        }
    }

    fun onLaunchResult(child: Child, result: LaunchResult) {
        if (result == LaunchResult.FAILED) local.update { it.copy(message = HomeMessage.Failed(child)) }
    }

    fun dismissMessage() = local.update { it.copy(message = null) }

    fun setPhoneMode(on: Boolean) = local.update { it.copy(phoneMode = on) }

    fun show(screen: Screen) = local.update { it.copy(screen = screen, phoneMode = false, message = null) }

    /** The Home button always brings Mom back to the photos. */
    fun goHome() {
        local.value = Local()
    }

    /** Another app is in front now, so the next time Mom sees us she should see the photos. */
    fun onLeftScreen() = local.update { it.copy(phoneMode = false, message = null) }
}

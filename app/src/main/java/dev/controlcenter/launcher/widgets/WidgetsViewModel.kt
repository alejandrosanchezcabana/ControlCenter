package dev.controlcenter.launcher.widgets

import android.app.Application
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What the activity must do next to finish adding a widget. */
sealed interface AddStep {
    /** Show the system "allow this launcher to create widgets" dialog. */
    data class Bind(val intent: Intent) : AddStep

    /** Start the widget's own configuration screen. */
    data class Configure(val id: Int) : AddStep

    data object Done : AddStep
}

class WidgetsViewModel(
    application: Application,
    private val saved: SavedStateHandle,
) : AndroidViewModel(application) {

    val repository = WidgetRepository(application)

    val stacks: StateFlow<Map<WidgetStack, List<Int>>?> =
        repository.stacks.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Stack the picker is adding to, or null when the picker is closed. */
    var pickerFor by mutableStateOf<WidgetStack?>(null)
        private set

    private class Pending(val stack: WidgetStack, val id: Int)

    /**
     * The add in progress. Kept in saved state: the launcher can be killed while the bind
     * dialog or the widget's setup screen is in front, and the result must still land.
     */
    private var pending: Pending?
        get() {
            val id = saved.get<Int>(KEY_PENDING_ID) ?: return null
            val stack = WidgetStack.entries.firstOrNull { it.id == saved.get<String>(KEY_PENDING_STACK) } ?: return null
            return Pending(stack, id)
        }
        set(value) {
            saved[KEY_PENDING_ID] = value?.id
            saved[KEY_PENDING_STACK] = value?.stack?.id
        }

    init {
        // Ids from adds that never finished (app killed mid-way) would leak otherwise.
        viewModelScope.launch { repository.deleteOrphans(keep = pending?.id) }
    }

    fun openPicker(stack: WidgetStack) {
        pickerFor = stack
    }

    fun closePicker() {
        pickerFor = null
    }

    fun options(): List<WidgetOption> = repository.options()

    fun startAdd(stack: WidgetStack, info: AppWidgetProviderInfo): AddStep {
        closePicker()
        pending?.let { repository.discard(it.id) }
        val id = repository.allocateId()
        pending = Pending(stack, id)
        if (repository.bindIfAllowed(id, info)) return afterBind(info)
        val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)
        return AddStep.Bind(intent)
    }

    fun onBindResult(granted: Boolean): AddStep {
        val current = pending ?: return AddStep.Done
        val info = repository.info(current.id)
        if (!granted || info == null) {
            cancel()
            return AddStep.Done
        }
        return afterBind(info)
    }

    fun onConfigureResult(ok: Boolean) {
        if (ok) commit() else cancel()
    }

    /** The configure screen couldn't be started. */
    fun onConfigureFailed() = cancel()

    fun remove(stack: WidgetStack, id: Int) {
        viewModelScope.launch { repository.remove(stack, id) }
    }

    private fun afterBind(info: AppWidgetProviderInfo): AddStep {
        val current = pending ?: return AddStep.Done
        if (repository.needsConfiguration(info)) return AddStep.Configure(current.id)
        commit()
        return AddStep.Done
    }

    private fun commit() {
        val current = pending ?: return
        pending = null
        viewModelScope.launch { repository.add(current.stack, current.id) }
    }

    private fun cancel() {
        val current = pending ?: return
        pending = null
        repository.discard(current.id)
    }

    private companion object {
        const val KEY_PENDING_ID = "pending_widget_id"
        const val KEY_PENDING_STACK = "pending_widget_stack"
    }
}

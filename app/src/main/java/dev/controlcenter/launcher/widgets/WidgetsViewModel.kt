package dev.controlcenter.launcher.widgets

import android.app.Application
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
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

class WidgetsViewModel(application: Application) : AndroidViewModel(application) {

    val repository = WidgetRepository(application)

    val stacks: StateFlow<Map<WidgetStack, List<Int>>?> =
        repository.stacks.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Stack the picker is adding to, or null when the picker is closed. */
    var pickerFor by mutableStateOf<WidgetStack?>(null)
        private set

    private class Pending(val stack: WidgetStack, val id: Int)

    private var pending: Pending? = null

    init {
        // Ids from adds that never finished (app killed mid-way) would leak otherwise.
        viewModelScope.launch { repository.deleteOrphans(repository.stacks.first()) }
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
}

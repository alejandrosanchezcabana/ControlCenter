package dev.controlcenter.launcher.home

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.controlcenter.launcher.apps.AppIndex
import dev.controlcenter.launcher.apps.AppInfo
import dev.controlcenter.launcher.apps.AppRepository
import dev.controlcenter.launcher.apps.IconCache
import dev.controlcenter.launcher.favorites.FavoritesStore
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class HomeMode { Favorites, AllApps }

data class HomeState(
    /** Null until the first app list has loaded. */
    val apps: List<AppInfo>? = null,
    val sections: List<Pair<Char, List<AppInfo>>> = emptyList(),
    val favorites: List<AppInfo> = emptyList(),
    val favoriteKeys: Set<String> = emptySet(),
    val query: String = "",
    val results: List<AppInfo> = emptyList(),
    val mode: HomeMode = HomeMode.Favorites,
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val iconSizePx = (ICON_SIZE_DP * application.resources.displayMetrics.density).toInt()
    private val repository = AppRepository(application, IconCache(application, iconSizePx))
    private val favoritesStore = FavoritesStore(application)

    val icons: IconCache get() = repository.icons

    /**
     * Search text. Snapshot state, not a flow, so the text field reads it back synchronously;
     * a round trip through a flow drops keystrokes on fast or predictive input.
     */
    var query by mutableStateOf("")
        private set

    private val mode = MutableStateFlow(HomeMode.Favorites)

    private val _resets = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Fires when the UI should go back to its resting state (Home pressed, app launched). */
    val resets: SharedFlow<Unit> = _resets.asSharedFlow()

    private val apps = repository.apps().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val state: StateFlow<HomeState> =
        combine(apps, favoritesStore.keys, snapshotFlow { query }, mode) { apps, favoriteKeys, query, mode ->
            val all = apps.orEmpty()
            val byKey = all.associateBy { it.key }
            HomeState(
                apps = apps,
                sections = AppIndex.sections(all, AppInfo::label),
                favorites = favoriteKeys.mapNotNull(byKey::get),
                favoriteKeys = favoriteKeys.toSet(),
                query = query,
                results = AppIndex.search(all, query, AppInfo::label),
                mode = mode,
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, HomeState())

    fun onQueryChange(value: String) {
        query = value
    }

    fun showAllApps() {
        mode.value = HomeMode.AllApps
    }

    /** Back: clear the search first, then leave the all-apps list. */
    fun back() {
        when {
            query.isNotEmpty() -> query = ""
            else -> mode.value = HomeMode.Favorites
        }
    }

    fun reset() {
        query = ""
        mode.value = HomeMode.Favorites
        _resets.tryEmit(Unit)
    }

    fun launch(app: AppInfo) {
        if (repository.launch(app)) reset()
    }

    fun toggleFavorite(app: AppInfo) {
        viewModelScope.launch { favoritesStore.toggle(app.key) }
    }

    fun moveFavorite(app: AppInfo, delta: Int) {
        val visible = state.value.favorites.mapTo(HashSet()) { it.key }
        viewModelScope.launch { favoritesStore.move(app.key, delta, visible) }
    }

    fun openAppInfo(app: AppInfo) = repository.openAppInfo(app)

    fun canUninstall(app: AppInfo): Boolean = repository.canUninstall(app)

    fun uninstall(app: AppInfo) = repository.uninstall(app)

    companion object {
        const val ICON_SIZE_DP = 36
    }
}

package dev.controlcenter.launcher.home

import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.controlcenter.launcher.apps.AppIndex
import dev.controlcenter.launcher.apps.AppInfo
import dev.controlcenter.launcher.apps.AppRepository
import dev.controlcenter.launcher.apps.AppShortcut
import dev.controlcenter.launcher.apps.AppShortcuts
import dev.controlcenter.launcher.apps.IconCache
import dev.controlcenter.launcher.clock.SystemShortcuts
import dev.controlcenter.launcher.clock.WeatherUi
import dev.controlcenter.launcher.favorites.FavoritesStore
import dev.controlcenter.launcher.media.MediaActions
import dev.controlcenter.launcher.media.MediaWatcher
import dev.controlcenter.launcher.media.NowPlaying
import dev.controlcenter.launcher.notifications.NotificationDots
import dev.controlcenter.launcher.style.ClockStyle
import dev.controlcenter.launcher.style.IconStyle
import dev.controlcenter.launcher.style.Look
import dev.controlcenter.launcher.style.LookStyle
import dev.controlcenter.launcher.style.StyleSettings
import dev.controlcenter.launcher.style.StyleStore
import dev.controlcenter.launcher.wallpaper.DesignWallpaper
import dev.controlcenter.launcher.wallpaper.WallpaperRepository
import dev.controlcenter.launcher.wallpaper.WallpaperTarget
import dev.controlcenter.launcher.weather.WeatherRepository
import kotlinx.coroutines.Job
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
    val mode: HomeMode = HomeMode.Favorites,
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val iconSizePx = (Look.MAX_ICON_SIZE.value * application.resources.displayMetrics.density).toInt()
    private val repository = AppRepository(application, IconCache(application, iconSizePx))
    private val appShortcuts = AppShortcuts(application, iconSizePx)
    private val media = MediaWatcher(application)

    /** What's playing, for the strip under the clock; null when nothing is (or without notification access). */
    val nowPlaying: StateFlow<NowPlaying?> = media.nowPlaying

    val mediaActions = MediaActions(
        onOpen = media::open,
        onPrevious = media::previous,
        onPlayPause = media::playPause,
        onNext = media::next,
    )

    /** Media sessions are only followed while the launcher is visible. */
    fun startMedia() = media.start()

    fun stopMedia() = media.stop()
    private val favoritesStore = FavoritesStore(application)
    private val weatherRepository = WeatherRepository(application)
    private val shortcuts = SystemShortcuts(application)
    private val styleStore = StyleStore(application)
    private val wallpapers = WallpaperRepository(application)
    private var wallpaperJob: Job? = null

    /** Null until the saved style has loaded, so the screen never flashes the default one. */
    val style: StateFlow<StyleSettings?> =
        styleStore.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setClockStyle(style: ClockStyle) {
        viewModelScope.launch { styleStore.setClock(style) }
    }

    fun setLookStyle(style: LookStyle) {
        viewModelScope.launch { styleStore.setLook(style) }
    }

    fun setIconStyle(style: IconStyle) {
        viewModelScope.launch { styleStore.setIcons(style) }
    }

    suspend fun wallpaperThumbnail(design: DesignWallpaper, widthPx: Int): ImageBitmap =
        wallpapers.thumbnail(design, widthPx).asImageBitmap()

    fun setWallpaper(design: DesignWallpaper, target: WallpaperTarget) {
        applyWallpaper { wallpapers.apply(design, target) }
    }

    fun setWallpaper(picture: Uri, target: WallpaperTarget) {
        applyWallpaper { wallpapers.apply(picture, target) }
    }

    fun openWallpaperPicker() = wallpapers.openSystemPicker()

    /** One at a time: a second tap while a full-size wallpaper is still being set is ignored. */
    private fun applyWallpaper(block: suspend () -> Unit) {
        if (wallpaperJob?.isActive == true) return
        wallpaperJob = viewModelScope.launch { block() }
    }
    private val prefs = application.getSharedPreferences("home", Context.MODE_PRIVATE)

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
        combine(apps, favoritesStore.keys, mode) { apps, favoriteKeys, mode ->
            val all = apps.orEmpty()
            val byKey = all.associateBy { it.key }
            HomeState(
                apps = apps,
                sections = AppIndex.sections(all, AppInfo::label),
                favorites = favoriteKeys.mapNotNull(byKey::get),
                favoriteKeys = favoriteKeys.toSet(),
                mode = mode,
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, HomeState())

    fun refreshApps() = repository.refresh()

    private val _weather = MutableStateFlow<WeatherUi>(WeatherUi.Hidden)
    val weather: StateFlow<WeatherUi> = _weather
    private var weatherJob: Job? = null
    private var weatherFetchedAt = 0L

    /** Fetches weather if allowed and the last result is older than [WEATHER_TTL_MS] (or [force]). */
    fun refreshWeather(force: Boolean = false) {
        if (!weatherRepository.hasPermission()) {
            val declined = prefs.getBoolean(KEY_LOCATION_DECLINED, false)
            _weather.value = if (declined) WeatherUi.Hidden else WeatherUi.NeedsPermission
            return
        }
        if (weatherJob?.isActive == true) return
        val fresh = SystemClock.elapsedRealtime() - weatherFetchedAt < WEATHER_TTL_MS
        if (!force && _weather.value is WeatherUi.Ready && fresh) return
        if (_weather.value == WeatherUi.NeedsPermission) _weather.value = WeatherUi.Hidden
        weatherJob = viewModelScope.launch {
            val current = weatherRepository.fetch() ?: return@launch
            _weather.value = WeatherUi.Ready(current.temperature, current.condition.label(current.isDay))
            weatherFetchedAt = SystemClock.elapsedRealtime()
        }
    }

    /** Declining hides the prompt for good; granting later in Settings brings weather back. */
    fun onLocationPermissionResult(granted: Boolean) {
        if (!granted) prefs.edit { putBoolean(KEY_LOCATION_DECLINED, true) }
        refreshWeather(force = true)
    }

    fun openClock() = shortcuts.openClock()

    fun openCalendar() = shortcuts.openCalendar()

    fun openWeather() = shortcuts.openWeather()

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

    /** Whether the user has granted notification access, so dots can show. Rechecked on resume. */
    var dotsAllowed by mutableStateOf(NotificationDots.isAllowed(application))
        private set

    fun refreshDotsAllowed() {
        dotsAllowed = NotificationDots.isAllowed(getApplication())
    }

    fun openDotsAccess() = NotificationDots.openAccessSettings(getApplication())

    suspend fun shortcuts(app: AppInfo): List<AppShortcut> = appShortcuts.load(app)

    fun launchShortcut(shortcut: AppShortcut) {
        if (appShortcuts.start(shortcut)) reset()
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

    override fun onCleared() {
        media.stop()
    }

    private companion object {
        const val WEATHER_TTL_MS = 30 * 60 * 1000L
        const val KEY_LOCATION_DECLINED = "location_declined"
    }
}

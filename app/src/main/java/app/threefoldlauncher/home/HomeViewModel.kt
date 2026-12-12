package app.threefoldlauncher.home

import android.app.Application
import android.app.UiModeManager
import android.content.res.Configuration
import androidx.car.app.connection.CarConnection
import androidx.lifecycle.Observer
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.IntentFilter
import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.threefoldlauncher.apps.AppIndex
import app.threefoldlauncher.apps.AppInfo
import app.threefoldlauncher.apps.AppRemovals
import app.threefoldlauncher.apps.AppRepository
import app.threefoldlauncher.apps.AppShortcut
import app.threefoldlauncher.apps.AppShortcuts
import app.threefoldlauncher.apps.IconCache
import app.threefoldlauncher.clock.SystemShortcuts
import app.threefoldlauncher.clock.WeatherUi
import app.threefoldlauncher.media.MediaActions
import app.threefoldlauncher.media.MediaWatcher
import app.threefoldlauncher.media.NowPlaying
import app.threefoldlauncher.notifications.NotificationDots
import app.threefoldlauncher.scenes.OverrideCheck
import app.threefoldlauncher.scenes.SceneConfig
import app.threefoldlauncher.scenes.SceneOverride
import app.threefoldlauncher.scenes.SceneState
import app.threefoldlauncher.scenes.Fix
import app.threefoldlauncher.scenes.Place
import app.threefoldlauncher.scenes.PlaceTrack
import app.threefoldlauncher.scenes.PlaceMatch
import app.threefoldlauncher.scenes.Places
import app.threefoldlauncher.scenes.SceneLocation
import app.threefoldlauncher.scenes.SceneStore
import app.threefoldlauncher.scenes.Signals
import app.threefoldlauncher.scenes.Scenes
import app.threefoldlauncher.scenes.StoredScenes
import app.threefoldlauncher.scenes.TimeWindow
import app.threefoldlauncher.style.ClockStyle
import app.threefoldlauncher.style.IconStyle
import app.threefoldlauncher.style.Look
import app.threefoldlauncher.style.LookStyle
import app.threefoldlauncher.style.StyleSettings
import app.threefoldlauncher.style.StyleStore
import app.threefoldlauncher.tags.AppTags
import app.threefoldlauncher.tags.TagStore
import app.threefoldlauncher.wallpaper.DesignWallpaper
import app.threefoldlauncher.wallpaper.WallpaperRepository
import app.threefoldlauncher.wallpaper.WallpaperTarget
import app.threefoldlauncher.weather.WeatherRepository
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.UUID
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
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
    /** The all-apps list's apps, by letter. Tags have their own section above. */
    val sections: List<Pair<Char, List<ListEntry>>> = emptyList(),
    /** Tags that at least one installed app has, by name. */
    val tags: List<ListEntry.Tag> = emptyList(),
    /** Each app's tags, by app key. */
    val appTags: Map<String, List<String>> = emptyMap(),
    /** What the favorites list shows: Always plus the scenes that are on, or the override scene. */
    val favorites: List<AppInfo> = emptyList(),
    /** The group each shown favorite is under, for Move up and Move down. */
    val favoriteGroups: Map<String, String> = emptyMap(),
    val mode: HomeMode = HomeMode.Favorites,
    val scenes: SceneConfig = SceneConfig(listOf(app.threefoldlauncher.scenes.Always(emptyList()))),
    val sceneStates: Map<String, SceneState> = emptyMap(),
    /** The manual override's scene, or null on Auto. */
    val overrideId: String? = null,
    /** Today as of the scene clock, for judging pauses. */
    val today: LocalDate = LocalDate.now(),
)

/** The scene line above favorites: null when there are no scenes. */
data class SceneLine(val names: List<String>, val manual: Boolean)

val HomeState.sceneLine: SceneLine?
    get() {
        if (scenes.scenes.isEmpty()) return null
        overrideId?.let { id -> return SceneLine(listOfNotNull(scenes.scene(id)?.name), manual = true) }
        return SceneLine(scenes.scenes.filter { sceneStates[it.id] == SceneState.On }.map { it.name }, manual = false)
    }

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val iconSizePx = (Look.MAX_ICON_SIZE.value * application.resources.displayMetrics.density).toInt()
    private val repository = AppRepository(application, IconCache(application, iconSizePx))
    private val appShortcuts = AppShortcuts(application, iconSizePx)
    private val media = MediaWatcher(application, viewModelScope)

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
    private val sceneStore = SceneStore(application)
    private val tagStore = TagStore(application)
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

    val wallpaperAspect: Float get() = wallpapers.screenAspect()

    suspend fun wallpaperThumbnail(design: DesignWallpaper, widthPx: Int, night: Boolean): ImageBitmap =
        wallpapers.thumbnail(design, widthPx, night).asImageBitmap()

    fun setWallpaper(design: DesignWallpaper, target: WallpaperTarget) {
        applyWallpaper { wallpapers.apply(design, target) }
    }

    fun followTheme(design: DesignWallpaper) {
        applyWallpaper { wallpapers.followTheme(design) }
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
     * Search text, edited by the search field in place. Keeping the field's own state here means
     * there is no round trip to drop keystrokes on fast or predictive input.
     */
    val search = TextFieldState()

    val query: String get() = search.text.toString()

    private val mode = MutableStateFlow(HomeMode.Favorites)

    /** The tag whose apps are shown (by [ListEntry.Tag.id]), over the list or the search results. */
    var openTag by mutableStateOf<String?>(null)
        private set

    private val _resets = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Fires when the UI should go back to its resting state (Home pressed, app launched). */
    val resets: SharedFlow<Unit> = _resets.asSharedFlow()

    private val apps = repository.apps().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val scenes = sceneStore.stored.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Now, for time rules. Moved on at each window start or end while the launcher is started. */
    private val clock = MutableStateFlow(ZonedDateTime.now())

    /** What the phone knows about its situation, for rules other than time. Unknown while stopped. */
    private val signals = MutableStateFlow(Signals())

    private val carConnection = CarConnection(application)
    private var carType: Int? = null

    /** True during observeForever, which replays the value from the last time we listened. */
    private var carReplay = false
    private val carObserver = Observer<Int> { type ->
        if (carReplay) return@Observer
        carType = type
        updateAndroidAuto()
    }

    /**
     * Android Auto counts as connected when CarConnection reports a car, or when the phone is in
     * car mode (a fallback in case CarConnection doesn't report wireless projection). Car mode
     * changes recreate the activity, so reading it on start keeps it current.
     */
    private fun updateAndroidAuto() {
        val type = carType
        val carMode = getApplication<Application>().getSystemService(UiModeManager::class.java)
            ?.currentModeType == Configuration.UI_MODE_TYPE_CAR
        val connected = when {
            carMode -> true
            type == null -> null
            else -> type != CarConnection.CONNECTION_TYPE_NOT_CONNECTED
        }
        signals.value = signals.value.copy(androidAuto = connected)
    }

    val state: StateFlow<HomeState> =
        combine(combine(apps, tagStore.tags, ::Pair), scenes, clock, signals, mode) { (apps, savedTags), stored, now, signals, mode ->
            val all = apps.orEmpty()
            val byKey = all.associateBy { it.key }
            val tags = AppIndex.sort(
                AppTags.group(savedTags, all.map { it.key }).map { tag ->
                    ListEntry.Tag(tag.name, tag.appKeys.map(byKey::getValue))
                },
                ListEntry::label,
            )
            val config = stored?.config ?: Scenes.migrate(emptyList())
            val states = Scenes.states(config, now.toLocalDateTime(), signals)
            val overrideId = stored?.override?.takeIf {
                Scenes.checkOverride(it, config, states, now) is OverrideCheck.Continue
            }?.sceneId
            val shown = Scenes.favorites(config, states, overrideId).filter { it.key in byKey }
            HomeState(
                // Nothing to show until both the apps and the favorites have loaded.
                apps = apps.takeIf { stored != null },
                sections = AppIndex.sections(all.map(ListEntry::App), ListEntry::label),
                tags = tags,
                appTags = savedTags,
                favorites = shown.map { byKey.getValue(it.key) },
                favoriteGroups = shown.associate { it.key to it.groupId },
                mode = mode,
                scenes = config,
                sceneStates = states,
                overrideId = overrideId,
                today = now.toLocalDate(),
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, HomeState())

    init {
        // Typing leaves an open tag, so the results show.
        viewModelScope.launch {
            snapshotFlow { search.text.toString() }.drop(1).collect { openTag = null }
        }
        // An uninstalled app leaves no trace, so a reinstall starts fresh. The manifest receiver
        // covers the launcher's own profile while it isn't running; this covers every profile.
        viewModelScope.launch {
            repository.removals().collect { (packageName, user) ->
                AppRemovals.forget(getApplication(), packageName, user)
            }
        }
        // Ends the override, or saves new baselines in its snapshot, as the scenes change.
        viewModelScope.launch {
            combine(scenes, clock, signals) { stored, now, signals -> Triple(stored, now, signals) }.collect { (stored, now, signals) ->
                val override = stored?.override ?: return@collect
                val states = Scenes.states(stored.config, now.toLocalDateTime(), signals)
                when (val check = Scenes.checkOverride(override, stored.config, states, now)) {
                    OverrideCheck.Ended -> sceneStore.replaceOverride(override, null)
                    is OverrideCheck.Continue -> if (check.override != override) sceneStore.replaceOverride(override, check.override)
                }
            }
        }
    }

    private var clockJob: Job? = null
    private val timeChanged = MutableStateFlow(0)
    private val timeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            timeChanged.value++
        }
    }

    /** Time rules are only followed while the launcher is visible; coming back catches up at once. */
    fun startScenes() {
        if (clockJob?.isActive == true) return
        // At once, so coming back never shows scenes from when the launcher was last on screen.
        clock.value = ZonedDateTime.now()
        // The replayed value may be stale; becoming active starts a fresh query, whose result
        // always arrives. Until then the connection is unknown (car mode still counts at once).
        carReplay = true
        carConnection.type.observeForever(carObserver)
        carReplay = false
        updateAndroidAuto()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        getApplication<Application>().registerReceiver(timeReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        // Held matches at once, without waiting for the stored scenes to be read again.
        scenes.value?.config?.livePlaces(LocalDate.now())?.let(::publishPlaces)
        placeJob = viewModelScope.launch { followPlaces() }
        clockJob = viewModelScope.launch {
            combine(sceneStore.stored, timeChanged) { stored, _ -> stored }.collectLatest { stored ->
                while (true) {
                    val now = ZonedDateTime.now()
                    clock.value = now
                    delay(untilNextChange(stored, now))
                }
            }
        }
    }

    fun stopScenes() {
        val job = clockJob ?: return
        job.cancel()
        clockJob = null
        placeJob?.cancel()
        placeJob = null
        carConnection.type.removeObserver(carObserver)
        carType = null
        signals.value = Signals()
        val _ = runCatching { getApplication<Application>().unregisterReceiver(timeReceiver) }
    }

    private val location = SceneLocation(application)
    private var placeJob: Job? = null

    /** When the location was last read for places, kept across stops for the [PLACE_FETCH_GAP_MS] limit. */
    private var placeLastFetch = Long.MIN_VALUE / 2

    /** Each place's last match; kept while stopped, since a match holds for a while by itself. */
    private val placeTracks = HashMap<String, PlaceTrack>()

    /** Bumped when location permission may have changed, to look again at once. */
    private val placePermission = MutableStateFlow(0)

    /**
     * Reads the location when the launcher comes to the front, again shortly before a match's
     * hold runs out, and at most every [PLACE_FETCH_GAP_MS]; publishes each place's match, which
     * also turns Unknown by itself when its hold runs out.
     */
    private suspend fun followPlaces() {
        // The clock moves on when a pause ends, bringing that scene's places back.
        val places = combine(sceneStore.stored, clock) { stored, now -> stored.config.livePlaces(now.toLocalDate()) }
            .distinctUntilChanged()
        combine(places, placePermission) { list, _ -> list }.collectLatest { list ->
            placeTracks.keys.retainAll(list.mapTo(HashSet()) { it.id })
            // A place just saved starts from the fix it was saved at, rather than unknown until the next read.
            savedFix?.let { (fix, at) ->
                if (System.currentTimeMillis() - at < PLACE_FETCH_GAP_MS) {
                    list.filter { it.id !in placeTracks }.forEach { place ->
                        Places.next(null, place, fix, at)?.let { placeTracks[place.id] = it }
                    }
                }
            }
            if (list.isEmpty()) {
                publishPlaces(list)
                return@collectLatest
            }
            // Coming to the front reads the location (unless one was read moments ago), whatever the holds say.
            var arriving = true
            while (true) {
                // What's known first, so the list doesn't wait for a fix.
                publishPlaces(list)
                val now = System.currentTimeMillis()
                val due = if (arriving) placeLastFetch + PLACE_FETCH_GAP_MS else nextFetch(list, placeLastFetch, now)
                arriving = false
                if (now >= due && location.hasPrecise()) {
                    val fix = location.fix(list.minOf { it.radiusMeters }.toFloat())
                    // Only a read that finished counts: one cancelled by leaving mustn't skip the next arrival.
                    placeLastFetch = now
                    updatePlaces(list, fix, System.currentTimeMillis())
                    publishPlaces(list)
                }
                val after = System.currentTimeMillis()
                val expiries = placeTracks.values.map { it.confirmedAt + Places.HOLD_MS }.filter { it > after }
                // Without permission there's nothing to read until it changes (which restarts this).
                val fetchAt = if (location.hasPrecise()) nextFetch(list, placeLastFetch, after) else Long.MAX_VALUE
                val wake = (expiries + fetchAt).min()
                delay((wake - after).coerceIn(CLOCK_SLACK_MS, MAX_CLOCK_WAIT_MS))
            }
        }
    }

    /** When to read the location next: [PLACE_REFRESH_BEFORE_MS] before the first hold ends, or now for an unknown place. */
    private fun nextFetch(places: List<Place>, lastFetch: Long, now: Long): Long {
        val due = places.minOf { place ->
            val track = placeTracks[place.id]
            if (track == null || Places.match(track, now) == PlaceMatch.Unknown) now
            else track.confirmedAt + Places.HOLD_MS - PLACE_REFRESH_BEFORE_MS
        }
        return maxOf(due, lastFetch + PLACE_FETCH_GAP_MS)
    }

    private fun updatePlaces(places: List<Place>, fix: Fix?, now: Long) {
        for (place in places) {
            Places.next(placeTracks[place.id], place, fix, now)?.let { placeTracks[place.id] = it }
        }
    }

    private fun publishPlaces(places: List<Place>) {
        val now = System.currentTimeMillis()
        signals.value = signals.value.copy(places = places.associate { it.id to Places.match(placeTracks[it.id], now) })
    }

    /** Whether place rules can work; they need precise location. */
    fun hasPreciseLocation(): Boolean = location.hasPrecise()

    /** After the permission dialog: look again at once. */
    fun onPlacePermissionResult() {
        placePermission.value++
    }

    fun locationOn(): Boolean = location.isEnabled()

    /** The fix the last place was saved at, and when, to start its track. */
    private var savedFix: Pair<Fix, Long>? = null

    /** A precise fix for saving a place, or null if there's none good enough. */
    suspend fun currentFix(): Fix? =
        location.fix(PLACE_SAVE_ACCURACY)?.takeIf { it.accuracyMeters <= PLACE_SAVE_ACCURACY }
            ?.also { savedFix = it to System.currentTimeMillis() }

    /** Like other rule edits, new places make the scene unknown to the override. */
    fun setPlaces(sceneId: String, places: List<Place>) {
        viewModelScope.launch {
            sceneStore.edit(
                overrideChange = { it?.copy(snapshot = it.snapshot + (sceneId to SceneState.Unknown)) },
            ) { Scenes.setPlaces(it, sceneId, places) }
        }
    }

    /** Until the next window start or end or a pause's end, the override's 04:00 end or a daylight-saving change; at most [MAX_CLOCK_WAIT_MS]. */
    private fun untilNextChange(stored: StoredScenes, now: ZonedDateTime): Long {
        val window = Scenes.nextBoundary(stored.config, now.toLocalDateTime())?.atZone(now.zone)
        val overrideEnd = stored.override?.let { Scenes.overrideEnd(it.setAt, now.zone) }
        // Windows are judged on local time, so a daylight-saving jump can move a boundary: look again then.
        val zoneChange = now.zone.rules.nextTransition(now.toInstant())?.instant?.atZone(now.zone)
        val next = listOfNotNull(window, overrideEnd, zoneChange).filter { it.isAfter(now) }.minOrNull()
            ?: return MAX_CLOCK_WAIT_MS
        // A little past the boundary, so the new minute has certainly started.
        return (Duration.between(now, next).toMillis() + CLOCK_SLACK_MS).coerceIn(CLOCK_SLACK_MS, MAX_CLOCK_WAIT_MS)
    }

    fun refreshApps() = repository.refresh()

    private val _weather = MutableStateFlow<WeatherUi>(WeatherUi.Hidden)
    val weather: StateFlow<WeatherUi> = _weather
    private var weatherJob: Job? = null
    private var weatherFetchedAt = 0L
    private val _weatherLoadedAt = MutableStateFlow<Long?>(null)
    /** When weather last loaded (epoch ms) since the launcher started, for the About screen. */
    val weatherLoadedAt: StateFlow<Long?> = _weatherLoadedAt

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
            _weatherLoadedAt.value = System.currentTimeMillis()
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

    fun clearSearch() {
        search.clearText()
    }

    fun showTag(tag: ListEntry.Tag) {
        openTag = tag.id
    }

    fun closeTag() {
        openTag = null
    }

    fun addTag(app: AppInfo, name: String) {
        viewModelScope.launch { tagStore.add(app.key, name) }
    }

    fun removeTag(app: AppInfo, name: String) {
        viewModelScope.launch { tagStore.remove(app.key, name) }
    }

    /** Removes the tag from every app. */
    fun deleteTag(tag: ListEntry.Tag) {
        if (openTag == tag.id) openTag = null
        viewModelScope.launch { tagStore.delete(tag.name) }
    }

    fun showAllApps() {
        mode.value = HomeMode.AllApps
    }

    /** Back: close an open tag, then clear the search, then leave the all-apps list. */
    fun back() {
        when {
            openTag != null -> openTag = null
            query.isNotEmpty() -> search.clearText()
            else -> mode.value = HomeMode.Favorites
        }
    }

    fun reset() {
        search.clearText()
        openTag = null
        mode.value = HomeMode.Favorites
        _resets.tryEmit(Unit)
    }

    fun launch(app: AppInfo) {
        if (repository.launch(app)) reset()
    }

    private val webSearch = WebSearchLauncher(application)

    /** Opens the search text in the default browser. */
    fun searchWeb() {
        if (webSearch.search(query)) reset()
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

    fun setAlways(key: String, on: Boolean): Unit = editScenes { Scenes.setAlways(it, key, on) }

    fun setInScene(key: String, sceneId: String, on: Boolean): Unit = editScenes { Scenes.setInScene(it, sceneId, key, on) }

    /** A new scene, last in the order, with [firstApp] in it when given. */
    fun addScene(name: String, firstApp: String? = null) {
        if (name.isBlank()) return
        val id = UUID.randomUUID().toString()
        editScenes { Scenes.addScene(it, id, name, firstApp) }
    }

    fun renameScene(sceneId: String, name: String) {
        if (name.isBlank()) return
        editScenes { Scenes.renameScene(it, sceneId, name) }
    }

    /** An override on the deleted scene goes with it. */
    fun deleteScene(sceneId: String) {
        viewModelScope.launch {
            sceneStore.edit(overrideChange = { it?.takeIf { o -> o.sceneId != sceneId } }) { Scenes.deleteScene(it, sceneId) }
        }
    }

    /** New rules make the scene's state unknown to the override, so editing them doesn't end it by itself. */
    fun setTimes(sceneId: String, times: List<TimeWindow>) {
        viewModelScope.launch {
            sceneStore.edit(
                overrideChange = { it?.copy(snapshot = it.snapshot + (sceneId to SceneState.Unknown)) },
            ) { Scenes.setTimes(it, sceneId, times) }
        }
    }

    /** Like new times, a changed rule makes the scene unknown to the override. */
    fun setAndroidAuto(sceneId: String, on: Boolean) {
        viewModelScope.launch {
            sceneStore.edit(
                overrideChange = { it?.copy(snapshot = it.snapshot + (sceneId to SceneState.Unknown)) },
            ) { Scenes.setAndroidAuto(it, sceneId, on) }
        }
    }

    /**
     * Like a rule change, pausing, resuming or changing a pause's end makes the scene unknown to
     * the override, so it doesn't end the override by itself.
     */
    fun setPaused(sceneId: String, paused: Boolean, until: LocalDate?) {
        viewModelScope.launch {
            sceneStore.edit(
                overrideChange = { it?.copy(snapshot = it.snapshot + (sceneId to SceneState.Unknown)) },
            ) { Scenes.setPaused(it, sceneId, paused, until) }
        }
    }

    fun moveGroup(groupId: String, delta: Int): Unit = editScenes { Scenes.moveGroup(it, groupId, delta) }

    /** Moves an app within a group in Scenes settings, among its installed apps. */
    fun moveInGroup(groupId: String, key: String, delta: Int) {
        val installed = state.value.apps.orEmpty().mapTo(HashSet()) { it.key }
        editScenes { Scenes.moveApp(it, groupId, key, delta, installed) }
    }

    /** Move up or down in the favorites list: within the group it's shown in, among what's shown there. */
    fun moveFavorite(app: AppInfo, delta: Int) {
        val current = state.value
        val group = current.favoriteGroups[app.key] ?: return
        val visible = current.favoriteGroups.filterValues { it == group }.keys
        editScenes { Scenes.moveApp(it, group, app.key, delta, visible) }
    }

    /** Picks a scene by hand, or Auto with null. */
    fun pickScene(sceneId: String?) {
        val config = state.value.scenes
        // States as of now, not the last clock tick, so the next tick doesn't read as a change.
        val now = ZonedDateTime.now()
        val override = sceneId?.let {
            SceneOverride(it, now.toInstant().toEpochMilli(), Scenes.states(config, now.toLocalDateTime(), signals.value))
        }
        viewModelScope.launch { sceneStore.setOverride(override) }
    }

    private fun editScenes(transform: (SceneConfig) -> SceneConfig) {
        viewModelScope.launch { sceneStore.edit(transform = transform) }
    }

    fun openAppInfo(app: AppInfo) = repository.openAppInfo(app)

    fun canUninstall(app: AppInfo): Boolean = repository.canUninstall(app)

    fun uninstall(app: AppInfo) = repository.uninstall(app)

    override fun onCleared() {
        media.stop()
        stopScenes()
    }

    private companion object {
        const val WEATHER_TTL_MS = 30 * 60 * 1000L
        const val KEY_LOCATION_DECLINED = "location_declined"
        const val MAX_CLOCK_WAIT_MS = 15 * 60 * 1000L
        const val CLOCK_SLACK_MS = 1000L
        const val PLACE_FETCH_GAP_MS = 2 * 60 * 1000L
        const val PLACE_REFRESH_BEFORE_MS = 2 * 60 * 1000L
        const val PLACE_SAVE_ACCURACY = 150f
    }
}

package app.threefoldlauncher.scenes

import app.threefoldlauncher.favorites.FavoritesOrder
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.json.JSONArray
import org.json.JSONObject

/** Id of the [Always] group (shown as Default), which every config has exactly once. */
const val ALWAYS_ID = "always"

/** A group of favorites, in display order. Apps are [app.threefoldlauncher.apps.AppInfo.key]s. */
sealed interface Group {
    val id: String
    val apps: List<String>
}

/** Apps shown in every situation, called Default on screen. Never shares an app with a [Scene]. */
data class Always(override val apps: List<String>) : Group {
    override val id: String get() = ALWAYS_ID
}

data class Scene(
    override val id: String,
    val name: String,
    override val apps: List<String>,
    val times: List<TimeWindow> = emptyList(),
    /** Only while Android Auto is connected. */
    val androidAuto: Boolean = false,
    /** At any of these places. */
    val places: List<Place> = emptyList(),
    /** Never on by itself while paused, whatever its rules; still reachable through the manual override. */
    val paused: Boolean = false,
    /** With [paused], the day it comes back on, from that day's start; null pauses it until turned off. */
    val pausedUntil: LocalDate? = null,
) : Group {
    /** A scene without rules only shows through the manual override. */
    val hasRules: Boolean get() = times.isNotEmpty() || androidAuto || places.isNotEmpty()

    /** Whether it's paused on [today]: a pause whose day has come is over. */
    fun pausedOn(today: LocalDate): Boolean = paused && (pausedUntil == null || today.isBefore(pausedUntil))
}

/**
 * What the phone knows about its situation; null or a missing place means not known (yet).
 * [places] is keyed by [Place.id].
 */
data class Signals(val androidAuto: Boolean? = null, val places: Map<String, PlaceMatch> = emptyMap())

/**
 * Days plus a start and end time. An end before the start runs past midnight and belongs to the
 * day it starts on. Start and end both at midnight is the whole of each day.
 */
data class TimeWindow(val days: Set<DayOfWeek>, val start: LocalTime, val end: LocalTime) {
    val allDay: Boolean get() = start == LocalTime.MIDNIGHT && end == LocalTime.MIDNIGHT
}

/** Every group in display order; [Always] is in it exactly once. */
data class SceneConfig(val groups: List<Group>) {
    val always: Always get() = groups.filterIsInstance<Always>().first()
    val scenes: List<Scene> get() = groups.filterIsInstance<Scene>()
    fun scene(id: String): Scene? = scenes.firstOrNull { it.id == id }

    /** Places of the scenes not paused on [today]: the only ones worth reading the location for. */
    fun livePlaces(today: LocalDate): List<Place> = scenes.filterNot { it.pausedOn(today) }.flatMap { it.places }
}

enum class SceneState { On, Off, Unknown }

/**
 * A scene picked by hand. [snapshot] is every scene's state when it was picked (or when a scene
 * first became known), so a real change ends it even after the process restarts.
 */
data class SceneOverride(val sceneId: String, val setAt: Long, val snapshot: Map<String, SceneState>)

sealed interface OverrideCheck {
    data object Ended : OverrideCheck
    data class Continue(val override: SceneOverride) : OverrideCheck
}

/** A favorite on screen and the group it's shown in. */
data class ShownFavorite(val key: String, val groupId: String)

/** Pure scene logic: which scenes are on, what the favorites list shows, edits and storage format. */
object Scenes {

    fun migrate(oldKeys: List<String>): SceneConfig = SceneConfig(listOf(Always(oldKeys.distinct())))

    // --- Evaluation ---

    /**
     * Each scene's state. Every rule type a scene uses must match: any known non-match makes it
     * Off, else any unknown signal makes it Unknown (shown as not on), else On. No rules, or
     * paused on [now]'s day, is Off.
     */
    fun states(config: SceneConfig, now: LocalDateTime, signals: Signals = Signals()): Map<String, SceneState> =
        config.scenes.associate { scene ->
            if (scene.pausedOn(now.toLocalDate())) return@associate scene.id to SceneState.Off
            val results = buildList {
                if (scene.times.isNotEmpty()) add(known(scene.times.any { it.contains(now) }))
                if (scene.androidAuto) add(signals.androidAuto?.let(::known) ?: SceneState.Unknown)
                if (scene.places.isNotEmpty()) {
                    val matches = scene.places.map { signals.places[it.id] ?: PlaceMatch.Unknown }
                    add(
                        when {
                            PlaceMatch.Inside in matches -> SceneState.On
                            matches.all { it == PlaceMatch.Outside } -> SceneState.Off
                            else -> SceneState.Unknown
                        },
                    )
                }
            }
            scene.id to when {
                results.isEmpty() -> SceneState.Off
                SceneState.Off in results -> SceneState.Off
                SceneState.Unknown in results -> SceneState.Unknown
                else -> SceneState.On
            }
        }

    private fun known(match: Boolean) = if (match) SceneState.On else SceneState.Off

    /** Always plus the scenes that are on (or only the override scene), in group order, each app once. */
    fun favorites(config: SceneConfig, states: Map<String, SceneState>, overrideId: String?): List<ShownFavorite> {
        val shown = LinkedHashMap<String, String>()
        for (group in config.groups) {
            val include = when (group) {
                is Always -> true
                is Scene -> if (overrideId != null) group.id == overrideId else states[group.id] == SceneState.On
            }
            if (include) group.apps.forEach { shown.putIfAbsent(it, group.id) }
        }
        return shown.map { (key, group) -> ShownFavorite(key, group) }
    }

    /**
     * Whether [override] still holds. It ends when its scene is gone, at the next 04:00 after it
     * was set, or when a scene known in its snapshot is now known and different. A scene unknown
     * in the snapshot takes its first known state as its baseline; one unknown now is ignored.
     */
    fun checkOverride(
        override: SceneOverride,
        config: SceneConfig,
        states: Map<String, SceneState>,
        now: ZonedDateTime,
    ): OverrideCheck {
        if (config.scene(override.sceneId) == null) return OverrideCheck.Ended
        if (!now.isBefore(overrideEnd(override.setAt, now.zone))) return OverrideCheck.Ended
        val snapshot = HashMap<String, SceneState>()
        for ((id, state) in states) {
            val before = override.snapshot[id] ?: SceneState.Unknown
            snapshot[id] = when {
                state == SceneState.Unknown -> before
                before == SceneState.Unknown -> state
                before != state -> return OverrideCheck.Ended
                else -> before
            }
        }
        return OverrideCheck.Continue(override.copy(snapshot = snapshot))
    }

    /** The first 04:00 after [setAt]. */
    fun overrideEnd(setAt: Long, zone: ZoneId): ZonedDateTime {
        val set = Instant.ofEpochMilli(setAt).atZone(zone)
        val sameDay = set.toLocalDate().atTime(OVERRIDE_END).atZone(zone)
        return if (sameDay.isAfter(set)) sameDay else set.toLocalDate().plusDays(1).atTime(OVERRIDE_END).atZone(zone)
    }

    /**
     * The next moment after [now] when a time window starts or ends, or a paused scene comes back,
     * or null if there are none. A paused scene's windows don't count; its return does.
     */
    fun nextBoundary(config: SceneConfig, now: LocalDateTime): LocalDateTime? {
        var next: LocalDateTime? = null
        val today = now.toLocalDate()
        for (scene in config.scenes) if (scene.pausedOn(today)) {
            val back = scene.pausedUntil?.atStartOfDay() ?: continue
            if (next == null || back.isBefore(next)) next = back
        }
        for (scene in config.scenes) if (!scene.pausedOn(today)) for (window in scene.times) {
            for (offset in -1L..7L) {
                val day = today.plusDays(offset)
                if (day.dayOfWeek !in window.days) continue
                val (start, end) = window.span(day)
                for (moment in listOf(start, end)) {
                    if (moment.isAfter(now) && (next == null || moment.isBefore(next))) next = moment
                }
            }
        }
        return next
    }

    // --- Edits ---

    /** Takes the apps whose keys [matches] out of Always and every scene. */
    fun forget(config: SceneConfig, matches: (String) -> Boolean): SceneConfig = config.map { group ->
        when (group) {
            is Always -> group.copy(apps = group.apps.filterNot(matches))
            is Scene -> group.copy(apps = group.apps.filterNot(matches))
        }
    }

    /** Adding to Always takes the app out of every scene. */
    fun setAlways(config: SceneConfig, key: String, on: Boolean): SceneConfig = config.map { group ->
        when (group) {
            is Always -> group.copy(apps = if (on) (group.apps - key) + key else group.apps - key)
            is Scene -> if (on) group.copy(apps = group.apps - key) else group
        }
    }

    /** Refused while the app is in Always. */
    fun setInScene(config: SceneConfig, sceneId: String, key: String, on: Boolean): SceneConfig {
        if (on && key in config.always.apps) return config
        return config.map { group ->
            if (group is Scene && group.id == sceneId) {
                group.copy(apps = if (on) (group.apps - key) + key else group.apps - key)
            } else {
                group
            }
        }
    }

    fun moveGroup(config: SceneConfig, groupId: String, delta: Int): SceneConfig {
        val from = config.groups.indexOfFirst { it.id == groupId }
        if (from < 0) return config
        val to = (from + delta).coerceIn(0, config.groups.lastIndex)
        if (to == from) return config
        return SceneConfig(config.groups.toMutableList().apply { add(to, removeAt(from)) })
    }

    /** Moves [key] within [groupId], among the [visible] keys (those shown under that group). */
    fun moveApp(config: SceneConfig, groupId: String, key: String, delta: Int, visible: Set<String>): SceneConfig =
        config.map { group ->
            if (group.id != groupId) return@map group
            val apps = FavoritesOrder.move(group.apps, key, delta, visible)
            when (group) {
                is Always -> group.copy(apps = apps)
                is Scene -> group.copy(apps = apps)
            }
        }

    /** A new scene goes last; [firstApp] joins it unless it's in Always. */
    fun addScene(config: SceneConfig, id: String, name: String, firstApp: String? = null): SceneConfig {
        val apps = listOfNotNull(firstApp?.takeIf { it !in config.always.apps })
        return SceneConfig(config.groups + Scene(id, name.trim(), apps))
    }

    fun renameScene(config: SceneConfig, sceneId: String, name: String): SceneConfig =
        updateScene(config, sceneId) { it.copy(name = name.trim()) }

    fun deleteScene(config: SceneConfig, sceneId: String): SceneConfig =
        SceneConfig(config.groups.filterNot { it is Scene && it.id == sceneId })

    fun setTimes(config: SceneConfig, sceneId: String, times: List<TimeWindow>): SceneConfig =
        updateScene(config, sceneId) { it.copy(times = times) }

    fun setAndroidAuto(config: SceneConfig, sceneId: String, on: Boolean): SceneConfig =
        updateScene(config, sceneId) { it.copy(androidAuto = on) }

    fun setPlaces(config: SceneConfig, sceneId: String, places: List<Place>): SceneConfig =
        updateScene(config, sceneId) { it.copy(places = places) }

    /** Pauses until [until]'s start, or until turned off when it's null; resuming drops the date. */
    fun setPaused(config: SceneConfig, sceneId: String, paused: Boolean, until: LocalDate? = null): SceneConfig =
        updateScene(config, sceneId) { it.copy(paused = paused, pausedUntil = until.takeIf { paused }) }

    private fun updateScene(config: SceneConfig, sceneId: String, change: (Scene) -> Scene) =
        config.map { if (it is Scene && it.id == sceneId) change(it) else it }

    private inline fun SceneConfig.map(transform: (Group) -> Group) = SceneConfig(groups.map(transform))

    // --- Storage format ---

    fun encode(config: SceneConfig): String {
        val groups = JSONArray()
        for (group in config.groups) {
            val json = JSONObject().put("apps", JSONArray(group.apps))
            when (group) {
                is Always -> json.put("type", "always")
                is Scene -> {
                    json.put("type", "scene").put("id", group.id).put("name", group.name)
                    json.put("times", JSONArray(group.times.map(::encodeWindow)))
                    json.put("androidAuto", group.androidAuto)
                    json.put("places", JSONArray(group.places.map(::encodePlace)))
                    json.put("paused", group.paused)
                    group.pausedUntil?.let { json.put("pausedUntil", it.toString()) }
                }
            }
            groups.put(json)
        }
        return JSONObject().put("version", VERSION).put("groups", groups).toString()
    }

    /** Null when [raw] can't be read by this build (garbage, a newer version, no Always group). */
    fun decode(raw: String): SceneConfig? = runCatching {
        val root = JSONObject(raw)
        if (root.getInt("version") != VERSION) return null
        val array = root.getJSONArray("groups")
        val groups = (0 until array.length()).map { index ->
            val json = array.getJSONObject(index)
            val apps = json.getJSONArray("apps").strings().distinct()
            when (json.getString("type")) {
                "always" -> Always(apps)
                "scene" -> {
                    val times = json.getJSONArray("times")
                    Scene(
                        id = json.getString("id"),
                        name = json.getString("name"),
                        apps = apps,
                        times = (0 until times.length()).map { decodeWindow(times.getJSONObject(it)) },
                        // Optional: absent in configs saved before the rule existed.
                        androidAuto = json.optBoolean("androidAuto", false),
                        places = json.optJSONArray("places")?.let { places ->
                            (0 until places.length()).map { decodePlace(places.getJSONObject(it)) }
                        }.orEmpty(),
                        paused = json.optBoolean("paused", false),
                        // Absent in configs saved before pauses could end: paused until turned off.
                        pausedUntil = json.optString("pausedUntil").takeIf { it.isNotEmpty() }?.let(LocalDate::parse),
                    )
                }
                else -> return null
            }
        }
        if (groups.count { it is Always } != 1) return null
        if (groups.map { it.id }.toSet().size != groups.size) return null
        SceneConfig(groups)
    }.getOrNull()

    fun encodeOverride(override: SceneOverride): String =
        JSONObject()
            .put("scene", override.sceneId)
            .put("setAt", override.setAt)
            .put("snapshot", JSONObject(override.snapshot.mapValues { it.value.name }))
            .toString()

    fun decodeOverride(raw: String): SceneOverride? = runCatching {
        val json = JSONObject(raw)
        val snapshot = json.getJSONObject("snapshot")
        SceneOverride(
            sceneId = json.getString("scene"),
            setAt = json.getLong("setAt"),
            snapshot = snapshot.keys().asSequence().associateWith { SceneState.valueOf(snapshot.getString(it)) },
        )
    }.getOrNull()

    private fun encodeWindow(window: TimeWindow) = JSONObject()
        .put("days", JSONArray(window.days.sorted().map { it.value }))
        .put("start", window.start.toString())
        .put("end", window.end.toString())

    private fun decodeWindow(json: JSONObject): TimeWindow {
        val days = json.getJSONArray("days")
        return TimeWindow(
            days = (0 until days.length()).mapTo(HashSet()) { DayOfWeek.of(days.getInt(it)) },
            start = LocalTime.parse(json.getString("start")),
            end = LocalTime.parse(json.getString("end")),
        )
    }

    private fun encodePlace(place: Place) = JSONObject()
        .put("id", place.id)
        .put("name", place.name)
        .put("lat", place.lat)
        .put("lon", place.lon)
        .put("radius", place.radiusMeters)

    private fun decodePlace(json: JSONObject) = Place(
        id = json.getString("id"),
        name = json.getString("name"),
        lat = json.getDouble("lat"),
        lon = json.getDouble("lon"),
        radiusMeters = json.getInt("radius"),
    )

    private fun JSONArray.strings() = (0 until length()).map { getString(it) }

    private const val VERSION = 1
    private val OVERRIDE_END: LocalTime = LocalTime.of(4, 0)
}

/** Where this window runs when it starts on [day]. */
internal fun TimeWindow.span(day: java.time.LocalDate): Pair<LocalDateTime, LocalDateTime> {
    val start = day.atTime(start)
    val end = if (end.isAfter(this.start)) day.atTime(end) else day.plusDays(1).atTime(end)
    return start to end
}

/** Whether [now] falls in a run of this window that started today or yesterday. */
internal fun TimeWindow.contains(now: LocalDateTime): Boolean = (0L..1L).any { back ->
    val day = now.toLocalDate().minusDays(back)
    if (day.dayOfWeek !in days) return@any false
    val (start, end) = span(day)
    !now.isBefore(start) && now.isBefore(end)
}

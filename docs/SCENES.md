# Scenes

Favorites that change with what you're doing. Some apps are always there (WhatsApp), some only matter at work (Outlook), while driving (Waze) or at the climbing gym (Boardsesh). A **scene** is a named group of favorites with rules for when it's active. The favorites list shows the **Default** apps plus the apps of every active scene. (Default was called Always until #167; the code still calls the group `Always`, and it's stored as `always`.)

Tracked in #61. All three phases are in: time rules (#68), Android Auto (#69) and places (#70). This page describes how scenes work today; [Phases](#phases) records how they were built.

## Decisions

- **Scenes are the user's to define.** The launcher ships with no scenes and no built-in apps or rules. Work, Driving and Gym, and the apps in them, are only examples. In Scenes settings you can create as many scenes as you need, name them, pick their apps and rules, reorder them and delete them at any time.
- **Order sets precedence.** Scenes are kept in an order you choose, and Default is one entry in that order. The favorites list follows that order, so a scene above Default shows its apps first.
- **Default and scenes never share an app.** Putting an app in Default takes it out of every scene. While it's in Default, the scene checkboxes for it are disabled.
- **An app can be in several scenes.** If two of its scenes are active, it shows once, in the group of the scene ranked higher.
- **A scene can be paused**, until switched back on or until a date. A paused scene never turns on by itself, whatever its rules say, but keeps them, so it comes back as it was (after a holiday, say). A pause until a date ends as that day starts: paused until Monday means on again on Monday. It can still be picked by hand, which doesn't end the pause.
- **Rules for now:** time and days, Android Auto, and a place with a radius (GPS). Bluetooth devices and Wi-Fi networks stay possible later (see [Later](#later)).
- **No background service.** The launcher only needs the right scene while it's on screen, so it works out scenes when it comes to the front and keeps them up to date while it stays there. No background location, no geofencing library, no battery cost.
- **Migration is invisible.** Today's favorites become the Default group, in the same order. Nothing changes on screen until you make a scene.

## Model

```kotlin
data class SceneConfig(val groups: List<Group>)   // in display order, Always included exactly once

sealed interface Group { val id: String; val apps: List<String> }  // apps: AppInfo.key, ordered
data class Always(override val apps: List<String>) : Group { override val id = ALWAYS_ID }  // "always"
data class Scene(
    override val id: String,                       // stable random id, survives renames
    val name: String,
    override val apps: List<String>,
    val times: List<TimeWindow> = emptyList(),     // any window matches
    val androidAuto: Boolean = false,              // true = only while Android Auto is connected
    val places: List<Place> = emptyList(),         // any place matches
    val paused: Boolean = false,                   // true = never on by itself; rules kept
    val pausedUntil: LocalDate? = null,            // with paused: back on from this day's start; null = until switched off
) : Group { val hasRules: Boolean; fun pausedOn(today: LocalDate): Boolean }

data class TimeWindow(val days: Set<DayOfWeek>, val start: LocalTime, val end: LocalTime) { val allDay: Boolean }
data class Place(val id: String, val name: String, val lat: Double, val lon: Double, val radiusMeters: Int)
```

- **A scene is active when every rule type it uses matches** (AND across types). Within a type, any entry matches (OR): two time windows, two gyms. "Work" is `times = [Mon–Fri 9:00–18:00]`. "Driving" is `androidAuto = true`. "Gym" is `places = [gym, 1 km]`, and can also have a time window.
- **A paused scene is `Off`**, whatever its rules and signals. `pausedOn(today)` says whether it's paused: `paused`, and `pausedUntil` null or still ahead. A pause whose day has come is simply over; nothing clears the stored date, and the Paused switch shows off. A paused scene's time windows don't wake the clock (`nextBoundary` skips them, but wakes it at the start of the `pausedUntil` day) and its places aren't tracked (`SceneConfig.livePlaces(today)`, which `HomeViewModel` recomputes on each clock tick, so the places come back with the scene), so a paused place scene costs no location reads.
- **A scene with no rules is never active automatically.** It's only reachable through the manual override (useful for "Travel", say).
- **Time windows:** `end` before `start` crosses midnight. The window belongs to the day it starts on, so "Fri 22:00–02:00" covers early Saturday too. `start == end` must be `00:00–00:00` (`allDay`) and means the whole of each selected day (00:00–24:00); the editor offers it as an "All day" toggle rather than letting other equal times through.

### Pure logic (JVM unit tests)

`Scenes` object in `scenes/`, like `FavoritesOrder` and `News`:

- `states(config, now: LocalDateTime, signals: Signals = Signals()): Map<String, SceneState>`, with `SceneState` one of `On`, `Off` or `Unknown` per scene. `Signals(androidAuto: Boolean? = null, places: Map<String, PlaceMatch> = emptyMap())`, keyed by `Place.id`, where `PlaceMatch` is `Inside`, `Outside` or `Unknown`. Three-valued logic: within a rule type, any match wins (for places: any `Inside` matches, all `Outside` doesn't match, anything else is unknown). Across types, any known non-match gives `Off`, else any unknown gives `Unknown` (shown as not active), else `On`. A scene with no rules, or one paused on `now`'s day, is always `Off`.
- `Places.next(previous: PlaceTrack?, place, fix: Fix?, now: Long): PlaceTrack?`: the per-place hysteresis and hold (see [Notes per signal](#notes-per-signal)). `fix` is null when no reading came back (timeout, location off, no precise permission). A null fix, or one less accurate than the radius, returns `previous` unchanged. `PlaceTrack` is the current `PlaceMatch` plus when it was last confirmed by a good fix.
  - A good fix within `radius` gives `Inside`, beyond `radius × 1.25` gives `Outside`, and in between keeps the previous match, taken as `Places.match(previous, now)` so an expired track counts as `Unknown` (`Outside` when there was none or it was `Unknown`). Every good fix, including one in that band, updates the last-confirmed time.
  - Without a new good fix, the previous match holds while its 15-minute hold lasts. Once the hold has run out the place is `Unknown`, and a request in flight doesn't revive it: coming back to the front after a long time shows the scene only once a good fix confirms it. `Places.match(track, now): PlaceMatch` gives the track's match, or `Unknown` once its hold has passed, so expiry depends on `now` alone. `HomeViewModel` keeps one track per place in memory and rebuilds `Signals.places` with `Places.match` after each read and whenever a hold runs out (the place loop wakes then). Pure, so the hysteresis and hold are unit-tested too.
- `favorites(config, states, overrideId: String?): List<ShownFavorite>`: walk the groups in order, keep Always and `On` scenes (or only Always and the override scene, while an override is set), and drop keys already shown. `ShownFavorite` is the app key plus the id of the group it's shown under. An override whose scene no longer exists shows Always only, but `checkOverride` ends it first, so in practice it counts as Auto.
- `checkOverride(override, config, states, now: ZonedDateTime): Ended | Continue(override)`: see [Manual override](#manual-override). It also ends when the override's scene is gone. `Continue` carries the override with any new baselines written into its snapshot, and the store saves it when it changed. `overrideEnd(setAt, zone)` gives the next 04:00, and `nextBoundary(config, now)` the next time-window start or end, or the start of a paused scene's `pausedUntil` day.
- Editing: `setAlways(config, key, on)` (adding removes the key from every scene), `setInScene(config, sceneId, key, on)` (refused while the key is in Always), `moveGroup(config, groupId, delta)`, `moveApp(config, groupId, key, delta, visible)` (Always is addressed as `ALWAYS_ID`; reuses `FavoritesOrder.move` within that group, with `visible` the keys actually shown under it after duplicates are dropped), `addScene(config, id, name, firstApp)`, `renameScene`, `deleteScene` (its apps simply leave the list; `HomeViewModel.deleteScene` also clears an override pointing at it), `setTimes`, `setAndroidAuto` and `setPlaces` for the rules, and `setPaused(config, sceneId, paused, until: LocalDate? = null)` (resuming drops the date).
- `encode` / `decode` to JSON (`org.json`), with a `version` field (`pausedUntil` is an ISO date, left out when null, so configs and settings exports saved before it existed read as paused until switched off), and `encodeOverride` / `decodeOverride` for the stored override. Garbage or an unknown version decodes to "unreadable" so the launcher still starts (see [Storage](#storage)).
- `migrate(oldKeys)`: `SceneConfig(listOf(Always(oldKeys)))`.

### Storage

`SceneStore` in `scenes/` replaces `FavoritesStore` and owns the one `preferencesDataStore(name = "favorites")` delegate (two delegates on one file make DataStore throw), so `keys` and `scenes` always go through the same instance and the same `edit { }`. A new `scenes` key holds the JSON. The usual conventions apply: `resilient()` reads, `ReplaceFileCorruptionHandler`, and writes catch `IOException`.

- No `scenes` key: reads show `migrate(keys)` in memory only, never saved from a value the flow emitted (`resilient()` emits empty preferences after a read error, which would otherwise save an empty Always). The first real edit writes `scenes` inside its `dataStore.edit { }` transaction, migrating from that transaction's own `keys` when `scenes` is still absent there. The old `keys` value is left in place for one release, so going back to an older build doesn't lose favorites. Later it's removed only inside a `dataStore.edit { }` that first writes `scenes = migrate(keys)` when `scenes` is still absent, never on its own.
- An unreadable or unknown-version `scenes` value (after a downgrade, say) is not overwritten. The launcher shows `migrate(old keys)`, or `[Always([])]` if there are none, in memory only, and only writes once you make an edit. That first write copies the unreadable value to a `scenes_unreadable` key, which is never overwritten, so a newer build's scenes can still be recovered.
- The manual override is stored in the same file, so it survives the launcher process being killed. It holds the scene id, when it was set, and a snapshot of every scene's `SceneState` at that moment (see [Manual override](#manual-override)).

## Signals

Gathered in `HomeViewModel`. `MainActivity.onStart` and `onStop` call `startScenes()` and `stopScenes()`, so signals are only read while the launcher is on screen.

| Signal | Source | When it's read | Permission |
| --- | --- | --- | --- |
| Clock | `ZonedDateTime.now()` | When the launcher comes to the front, then at the next of: a window start or end, the override's 04:00 end or a daylight-saving change, waiting at most 15 minutes at a time; and on `TIME_SET` and `TIMEZONE_CHANGED` broadcasts | None |
| Android Auto | `androidx.car.app.connection.CarConnection.type` (LiveData: not connected, native, projection) | Observed while started; it updates by itself on connect and disconnect | None |
| Place | `LocationManager`, fused provider (GPS when there's none): last known fix only if it's under 30 s old and its accuracy is within the smallest place radius, else `getCurrentLocation` with a 10 s timeout. Unlike `WeatherRepository`, there's no fallback to an older fix: a timeout counts as no new fix | When the launcher comes to the front, and 2 minutes before a place hold runs out while it stays there, and while any place is unknown (the place loop also wakes when a hold expires, waiting at most 15 minutes at a time), at most once every 2 minutes, and only if some scene has a place rule | `ACCESS_FINE_LOCATION`, foreground only |

### Notes per signal

- **Android Auto:** uses `androidx.car.app:app` (the `CarConnection` class only, no car app). Connected means `CarConnection` reports a car, or `UiModeManager` is in car mode (`UI_MODE_TYPE_CAR`), in case `CarConnection` misses wireless projection. Car mode is read on start; a car-mode change recreates the activity, so that keeps it current.
- **Place, accuracy:** the radius can be big (GPS was chosen over Wi-Fi for indoor places like a gym), so a fix is good enough when its accuracy is at most the radius. A worse fix, or a timeout, counts as no new fix: it doesn't change the place's current match. Saving a place needs a fix accurate to 150 m or better.
- **Place, flicker:** the scene enters at `radius` and only leaves beyond `radius × 1.25`, so standing at the edge doesn't make it flicker. The last match is kept for 15 minutes after the last good fix (indoors, a gym roof), and also while a fix request is in flight, so the scene doesn't drop out mid-session or while a new fix arrives. Only when that hold runs out does the place become `Unknown`.
- **Place, permissions:**
  - Weather only needs coarse location. `ACCESS_FINE_LOCATION` is added to the manifest and requested together with `ACCESS_COARSE_LOCATION` (Android ignores a request for fine alone) the first time you add a place, not at startup.
  - Place rules need precise location. Approximate fixes are snapped to a grid with an accuracy of 2 km or worse, which is too rough both for saving a place's centre and for the check. With only approximate location granted, place rules are unknown, and the editor shows "Places need precise location." with an **Allow** button (once the scene has places, or right after a refused request). If Android no longer shows the dialog (denied twice, so `shouldShowRequestPermissionRationale` is false and the request comes back denied at once), the button opens the app's page in system settings (`ACTION_APPLICATION_DETAILS_SETTINGS`) instead.
  - Without any location permission, place rules are unknown too, with the same note.

## Manual override

- Tapping the scene line (below) opens a small sheet:
  - **Auto** (the default).
  - Every scene by name.
  - **Edit scenes…**
  - Above Edit scenes…, a note: "A scene picked by hand stays until a scene turns on or off by itself, or until 4:00."
- While overridden, the list shows Default plus that scene only, and the line shows its name with a marker (for example `GYM · MANUAL`).
- **The override ends** at the first of:
  - Auto is picked, or the overridden scene is deleted.
  - **A real change:** some scene that was `On` or `Off` in the stored snapshot is now known and different (Gym is picked, then later Android Auto connects: back to Auto). A scene missing from the snapshot (added during the override) counts as `Unknown` there. Editing a scene's rules, or pausing, resuming or changing a pause's date, during the override resets its snapshot entry to `Unknown` (in `HomeViewModel`), so editing Work's hours from "Edit scenes…" doesn't end the override by itself. A pause reaching its day is not an edit: if the scene then turns `On`, that's a real change and ends the override. A scene that is `Unknown` now (right after a cold start, before Android Auto or location report; the place hold running out) is ignored. A scene that was `Unknown` in the snapshot and first becomes `On` or `Off` has that state written into the stored snapshot as its baseline, so its next known change ends the override. Since the snapshot is stored, this works the same after the process is killed.
  - **The next 04:00 local time** after it was set. So a forgotten override, such as Travel on a weekend with nothing else changing, lasts one day at most.

## UI

Follow [DESIGN.md](DESIGN.md). All text goes through `strings.xml` and `cased()`.

- **Scene line:** a single small meta-style line above the favorites with the active scene names in order, for example `WORK · DRIVING`.
  - It's hidden when no scenes exist, so nothing changes for a setup without scenes.
  - With scenes but none active, it shows `DEFAULT`, which keeps it tappable.
- **Favorites list:** still one flat text-first list in group order, with no headers between groups. Move up and Move down in the long-press menu move an app within the group it's shown in (the highest-ranked active group that has it, or the override scene).
- **App long-press menu:** "Add to favorites" / "Remove from favorites" becomes **Favorites…**, which opens a sheet with checkboxes:
  - Default.
  - Every scene.
  - A **New scene** field with an **Add** button.
  - While Default is checked, the scene checkboxes and the new-scene field are disabled, with a short note ("In Default, so shown everywhere") once any scene exists.
- **Scenes settings** (opened from "Edit scenes…", and from a new **Scenes** row in the style picker so it's reachable before any scene exists):
  - A short note above the list says what a scene is: favorites that show while its rules match (at certain times, with Android Auto or at a place) or when you pick it, Default apps always shown, and whatever is higher in the list shows its apps first.
  - One ordered list with Default and the scenes, reordered with up and down like feeds. Each scene row shows a one-line summary of its rules (`MON–FRI 9:00–18:00`, `ANDROID AUTO`, `BLOCKS GYM · 1 KM`), led by `PAUSED` (or `PAUSED UNTIL MON 21 DEC`, in the phone's date format) while it's paused, and whether it's active now. Default's row says "Always shown".
  - Scene detail: name, apps (reorder or remove), and rules. A note under Rules says how they combine: "On when each kind of rule it has matches. For times and places, any one is enough. With no rules, pick it by hand."
    - **Paused:** a switch at the top of the rules. While it's on, two choices sit under it: **Until I turn it off** (the default) and **Until a date…**, which opens the date picker, a week from today unless a date is already set, with tomorrow the earliest day; once set, the row reads **Until Mon 21 Dec**. A note says the scene never turns on by itself, keeps its rules, can still be picked by hand, and that a pause until a date ends as that day starts.
    - **Times:** add a window with day chips plus start and end pickers.
    - **Android Auto:** a switch.
    - **Places:** **Add place** saves the current location (needs a precise fix, see [Notes per signal](#notes-per-signal)) with a name and a radius slider from 200 m to 5 km in 100 m steps, defaulting to 1 km. The place's coordinates are only kept on the phone.
  - Delete scene (asks first).

## Phases

Each phase is its own issue and PR, built, tested on the phone and reviewed as in [WORKFLOW.md](WORKFLOW.md).

1. **Scenes with time rules.** This already covers Outlook during work hours.
   - `Scenes` pure logic plus tests (precedence, no duplicates, Always exclusivity, midnight and all-day windows, migration, decode of garbage, removing `keys` only together with writing `scenes`, backing up an unreadable `scenes` value on the first write, override ending including an `Unknown` scene taking its first known state as baseline, scenes added or edited during an override, OR across places with an unknown one, rule-less scenes always `Off`, unreadable stored config).
   - `SceneStore` with migration.
   - Clock signal.
   - Scene line, manual override, the Favorites… sheet, and Scenes settings with the time rule editor.
2. **Android Auto.** `CarConnection` signal and the switch in the editor. Checked in the car: Waze appears when Android Auto connects and goes away when it disconnects.
3. **Places.** Location signal, `Places.next` and `Places.match` (accuracy check, hysteresis including the band, the 15-minute hold and its expiry by time alone, a band fix after the hold expired, pending and failed fixes) with tests. Precise location asked on first use. Place editor. Checked at the gym: Boardsesh appears on arrival.

## Later

- **Bluetooth device rule** (a specific headset or car without Android Auto). Needs `BLUETOOTH_CONNECT`.
- **Wi-Fi network rule**, if GPS turns out to be unreliable inside the gym. Reading the network name needs precise location.
- **Calendar rule** ("in a meeting").
- **Do Not Disturb or Modes rule**, if Android's modes expose something readable.

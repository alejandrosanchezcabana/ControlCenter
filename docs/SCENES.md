# Scenes

Favorites that change with what I'm doing. Some apps are always there (WhatsApp), some only matter at work (Outlook), while driving (Waze) or at the climbing gym (Boardsesh). A **scene** is a named group of favorites with rules for when it's active. The favorites list shows the **Always** apps plus the apps of every active scene.

Tracked in #61. All three phases are in: time rules (#68), Android Auto (#69) and places (#70).

## Decisions

- **Scenes are mine to define.** The launcher ships with no scenes and no built-in apps or rules. Work, Driving and Gym, and the apps in them, are only examples. In Scenes settings I can create as many scenes as I need, name them, pick their apps and rules, reorder them and delete them at any time.
- **Order sets precedence.** Scenes are kept in an order I choose, and Always is one entry in that order. The favorites list follows that order, so a scene above Always shows its apps first.
- **Always and scenes never share an app.** Putting an app in Always takes it out of every scene. While it's in Always, the scene checkboxes for it are disabled.
- **An app can be in several scenes.** If two of its scenes are active, it shows once, in the group of the scene ranked higher.
- **Rules for now:** time and days, Android Auto, and a place with a radius (GPS). Bluetooth devices and Wi-Fi networks stay possible later (see [Later](#later)).
- **No background service.** The launcher only needs the right scene while it's on screen, so it works out scenes when it comes to the front and keeps them up to date while it stays there. No background location, no geofencing library, no battery cost.
- **Migration is invisible.** Today's favorites become the Always group, in the same order. Nothing changes on screen until I make a scene.

## Model

```kotlin
data class SceneConfig(val groups: List<Group>)   // in display order, Always included exactly once

sealed interface Group { val id: String; val apps: List<String> }  // apps: AppInfo.key, ordered
data class Always(override val apps: List<String>) : Group { override val id = ALWAYS_ID }  // "always"
data class Scene(
    override val id: String,     // stable random id, survives renames
    val name: String,
    override val apps: List<String>,
    val rules: Rules,
) : Group

data class Rules(
    val times: List<TimeWindow> = emptyList(),   // any window matches
    val androidAuto: Boolean = false,            // true = only while Android Auto is connected
    val places: List<Place> = emptyList(),       // any place matches
)
data class TimeWindow(val days: Set<DayOfWeek>, val start: LocalTime, val end: LocalTime)
data class Place(val name: String, val lat: Double, val lon: Double, val radiusMeters: Int)
```

- **A scene is active when every rule type it uses matches** (AND across types). Within a type, any entry matches (OR): two time windows, two gyms. "Work" is `times = [Mon–Fri 9:00–18:00]`. "Driving" is `androidAuto = true`. "Gym" is `places = [gym, 1 km]`, and can also have a time window if I want.
- **A scene with no rules is never active automatically.** It's only reachable through the manual override (useful for "Travel", say).
- **Time windows:** `end` before `start` crosses midnight. The window belongs to the day it starts on, so "Fri 22:00–02:00" covers early Saturday too. `start == end` must be `00:00–00:00` and means the whole of each selected day (00:00–24:00); the editor offers it as an "All day" toggle rather than letting other equal times through.

### Pure logic (JVM unit tests)

`Scenes` object in `scenes/`, like `FavoritesOrder` and `News`:

- `states(config, now: ZonedDateTime, signals: Signals): Map<String, SceneState>`, with `SceneState` one of `On`, `Off` or `Unknown` per scene. `Signals(androidAuto: Boolean?, places: Map<Place, PlaceMatch>)`, where `PlaceMatch` is `Inside`, `Outside` or `Unknown`. Three-valued logic: within a rule type, any match wins (for places: any `Inside` matches, all `Outside` doesn't match, anything else is unknown). Across types, any known non-match gives `Off`, else any unknown gives `Unknown` (shown as not active), else `On`. A scene with no rules is always `Off`.
- `Places.next(previous: PlaceTrack?, place, input: FixInput, now): PlaceTrack`: the per-place hysteresis and hold (see [Notes per signal](#notes-per-signal)). `FixInput` is `Good(fix)`, `Pending` (a request is in flight) or `Failed` (timeout, or accuracy worse than the radius). `PlaceTrack` is the current `PlaceMatch` plus when it was last confirmed by a good fix.
  - A good fix within `radius` gives `Inside`, beyond `radius × 1.25` gives `Outside`, and in between keeps the previous match, taken as `Places.match(previous, now)` so an expired track counts as `Unknown` (`Outside` when there was none or it was `Unknown`). Every good fix, including one in that band, updates the last-confirmed time.
  - `Pending` and `Failed` keep the previous match while its 15-minute hold lasts. Once the hold has run out the place is `Unknown`, and `Pending` doesn't revive it: coming back to the front after a long time shows the scene only once a good fix confirms it. `Places.match(track, now): PlaceMatch` gives the track's match, or `Unknown` once its hold has passed, so expiry depends on `now` alone. `SceneSignals` keeps one track per place in memory and builds `Signals.places` with `Places.match` on every evaluation. Pure, so the hysteresis and hold are unit-tested too.
- `favorites(config, states, override): List<String>`: walk the groups in order, keep Always and `On` scenes (or only Always and the override scene, while an override is set), and drop keys already shown. An override pointing at a scene that no longer exists counts as Auto.
- `checkOverride(override, states, now): Ended | Continue(override)`: see [Manual override](#manual-override). `Continue` carries the override with any new baselines written into its snapshot, and the store saves it when it changed.
- Editing: `setAlways(config, key, on)` (adding removes the key from every scene), `setInScene(config, sceneId, key, on)` (refused while the key is in Always), `moveGroup(config, groupId, delta)`, `moveApp(config, groupId, key, delta, visible)` (Always is addressed as `ALWAYS_ID`; reuses `FavoritesOrder.move` within that group, with `visible` the keys actually shown under it after duplicates are dropped), `addScene`, `renameScene`, `deleteScene` (its apps simply leave the list, and an override pointing at it is cleared), `setRules`.
- `encode` / `decode` to JSON (`org.json`), with a `version` field. Garbage or an unknown version decodes to "unreadable" so the launcher still starts (see [Storage](#storage)).
- `migrate(oldKeys)`: `SceneConfig(listOf(Always(oldKeys)))`.

### Storage

`SceneStore` in `scenes/` replaces `FavoritesStore` and owns the one `preferencesDataStore(name = "favorites")` delegate (two delegates on one file make DataStore throw), so `keys` and `scenes` always go through the same instance and the same `edit { }`. A new `scenes` key holds the JSON. The usual conventions apply: `resilient()` reads, `ReplaceFileCorruptionHandler`, and writes catch `IOException`.

- No `scenes` key: reads show `migrate(keys)` in memory only, never saved from a value the flow emitted (`resilient()` emits empty preferences after a read error, which would otherwise save an empty Always). The first real edit writes `scenes` inside its `dataStore.edit { }` transaction, migrating from that transaction's own `keys` when `scenes` is still absent there. The old `keys` value is left in place for one release, so going back to an older build doesn't lose favorites. Later it's removed only inside a `dataStore.edit { }` that first writes `scenes = migrate(keys)` when `scenes` is still absent, never on its own.
- An unreadable or unknown-version `scenes` value (after a downgrade, say) is not overwritten. The launcher shows `migrate(old keys)`, or `[Always([])]` if there are none, in memory only, and only writes once I make an edit. That first write copies the unreadable value to a `scenes_unreadable` key, which is never overwritten, so a newer build's scenes can still be recovered.
- The manual override is stored in the same file, so it survives the launcher process being killed. It holds the scene id, when it was set, and a snapshot of every scene's `SceneState` at that moment (see [Manual override](#manual-override)).

## Signals

Gathered by a `SceneSignals` class that the home view model observes while the activity is started (`repeatOnLifecycle(STARTED)`).

| Signal | Source | When it's read | Permission |
| --- | --- | --- | --- |
| Clock | `ZonedDateTime.now()` | When the launcher comes to the front, then at the next of: a window start or end, a place hold running out, or the override's 04:00 end (a delay to that moment, not a ticker), and on `TIME_SET` and `TIMEZONE_CHANGED` broadcasts | None |
| Android Auto | `androidx.car.app.connection.CarConnection.type` (LiveData: not connected, native, projection) | Observed while started; it updates by itself on connect and disconnect | None |
| Place | `LocationManager` fused provider: last known fix only if it's under 30 s old and its accuracy is within the smallest place radius, else `getCurrentLocation` with a 10 s timeout. Unlike `WeatherRepository`, there's no fallback to an older fix: a timeout counts as no new fix | When the launcher comes to the front, and 2 minutes before a place hold runs out while it stays there, at most once every 2 minutes, and only if some scene has a place rule | `ACCESS_FINE_LOCATION`, foreground only |

### Notes per signal

- **Android Auto:** adds `androidx.car.app:app` (the `CarConnection` class only, no car app). Check on the phone in phase 2 that it reports projection for both wired and wireless Android Auto. If it doesn't, the fallback is `UiModeManager` car mode: read `currentModeType == Configuration.UI_MODE_TYPE_CAR` when the launcher comes to the front, then listen to `ACTION_ENTER_CAR_MODE` / `ACTION_EXIT_CAR_MODE` while it stays there.
- **Place, accuracy:** the radius can be big (I chose GPS over Wi-Fi for the gym), so a fix is good enough when its accuracy is at most the radius. A worse fix, or a timeout, counts as no new fix: it doesn't change the place's current match.
- **Place, flicker:** the scene enters at `radius` and only leaves beyond `radius × 1.25`, so standing at the edge doesn't make it flicker. The last match is kept for 15 minutes after the last good fix (indoors, a gym roof), and also while a fix request is in flight, so the scene doesn't drop out mid-session or while a new fix arrives. Only when that hold runs out does the place become `Unknown`.
- **Place, permissions:**
  - Weather only needs coarse location. `ACCESS_FINE_LOCATION` is added to the manifest and requested together with `ACCESS_COARSE_LOCATION` (Android ignores a request for fine alone) the first time I add a place, not at startup.
  - Place rules need precise location. Approximate fixes are snapped to a grid with an accuracy of 2 km or worse, which is too rough both for saving a place's centre and for the check. With only approximate location granted, place rules are unknown and the editor shows "Needs precise location" with a button to ask again. If Android no longer shows the dialog (denied twice, so `shouldShowRequestPermissionRationale` is false and the request comes back denied at once), the button opens the app's page in system settings (`ACTION_APPLICATION_DETAILS_SETTINGS`) instead.
  - Without any location permission, place rules are unknown too, with the same note.

## Manual override

- Tapping the scene line (below) opens a small sheet:
  - **Auto** (the default).
  - Every scene by name.
  - **Edit scenes…**
- While overridden, the list shows Always plus that scene only, and the line shows its name with a marker (for example `GYM ·  MANUAL`).
- **The override ends** at the first of:
  - I pick Auto, or delete the overridden scene.
  - **A real change:** some scene that was `On` or `Off` in the stored snapshot is now known and different (I pick Gym, then later Android Auto connects: back to Auto). A scene missing from the snapshot (added during the override) counts as `Unknown` there. `setRules` on a scene during the override resets its snapshot entry to `Unknown`, so editing Work's hours from "Edit scenes…" doesn't end the override by itself. A scene that is `Unknown` now (right after a cold start, before Android Auto or location report; the place hold running out) is ignored. A scene that was `Unknown` in the snapshot and first becomes `On` or `Off` has that state written into the stored snapshot as its baseline, so its next known change ends the override. Since the snapshot is stored, this works the same after the process is killed.
  - **The next 04:00 local time** after it was set. So a forgotten override, such as Travel on a weekend with nothing else changing, lasts one day at most.

## UI

Follow [DESIGN.md](DESIGN.md). All text goes through `strings.xml` and `cased()`.

- **Scene line:** a single small meta-style line above the favorites with the active scene names in order, for example `WORK · DRIVING`.
  - It's hidden when no scenes exist, so nothing changes for a setup without scenes.
  - With scenes but none active, it shows `ALWAYS`, which keeps it tappable.
- **Favorites list:** still one flat text-first list in group order, with no headers between groups. Move up and Move down in the long-press menu move an app within the group it's shown in (the highest-ranked active group that has it, or the override scene).
- **App long-press menu:** "Add to favorites" / "Remove from favorites" becomes **Favorites…**, which opens a sheet with checkboxes:
  - Always.
  - Every scene.
  - **New scene…**
  - While Always is checked, the scene checkboxes and **New scene…** are disabled, with a short note ("In Always, so shown everywhere").
- **Scenes settings** (opened from "Edit scenes…", and from a new **Scenes** row in the style picker so it's reachable before any scene exists):
  - One ordered list with Always and the scenes, reordered with up and down like feeds. Each scene row shows a one-line summary of its rules (`MON–FRI 9:00–18:00`, `ANDROID AUTO`, `BLOCKS GYM · 1 KM`) and whether it's active now.
  - Scene detail: name, apps (reorder or remove), and rules.
    - **Times:** add a window with day chips plus start and end pickers.
    - **Android Auto:** a switch.
    - **Places:** "Add current location" (needs a precise fix, see [Notes per signal](#notes-per-signal)) with a name and a radius slider from 200 m to 5 km, defaulting to 1 km. The place's coordinates are only kept on the phone.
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
- **Do Not Disturb or Modes rule**, if Samsung's Modes expose something readable.

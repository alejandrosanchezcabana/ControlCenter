package app.threefoldlauncher.scenes

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.threefoldlauncher.R
import app.threefoldlauncher.style.LocalLook
import app.threefoldlauncher.style.cased
import app.threefoldlauncher.ui.DestructiveButton
import app.threefoldlauncher.ui.QuietButton
import app.threefoldlauncher.ui.TestTags
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.UUID
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** Everything the scene sheets can change. */
class SceneActions(
    val setAlways: (key: String, on: Boolean) -> Unit,
    val setInScene: (key: String, sceneId: String, on: Boolean) -> Unit,
    val addScene: (name: String, firstApp: String?) -> Unit,
    val renameScene: (sceneId: String, name: String) -> Unit,
    val deleteScene: (sceneId: String) -> Unit,
    val setTimes: (sceneId: String, times: List<TimeWindow>) -> Unit,
    val setAndroidAuto: (sceneId: String, on: Boolean) -> Unit,
    val setPlaces: (sceneId: String, places: List<Place>) -> Unit,
    val setPaused: (sceneId: String, paused: Boolean, until: LocalDate?) -> Unit,
    val places: PlaceActions,
    val moveGroup: (groupId: String, delta: Int) -> Unit,
    val moveInGroup: (groupId: String, key: String, delta: Int) -> Unit,
    val pick: (sceneId: String?) -> Unit,
)

/** Location for place rules: permission state, asking for it, and a fix to save a place at. */
class PlaceActions(
    val hasPrecise: () -> Boolean,
    val onPermissionResult: () -> Unit,
    val currentFix: suspend () -> Fix?,
    val locationOn: () -> Boolean,
)

/** From an app's long-press menu: which groups it's in. Default excludes every scene. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesSheet(
    appKey: String,
    appLabel: String,
    config: SceneConfig,
    actions: SceneActions,
    onDismiss: () -> Unit,
) {
    val inAlways = appKey in config.always.apps
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.navigationBarsPadding().imePadding().padding(bottom = 16.dp)) {
            Title(appLabel)
            CheckRow(stringResource(R.string.scenes_always), checked = inAlways) { actions.setAlways(appKey, it) }
            if (inAlways && config.scenes.isNotEmpty()) Note(stringResource(R.string.scenes_in_always))
            config.scenes.forEach { scene ->
                CheckRow(scene.name, checked = appKey in scene.apps, enabled = !inAlways) {
                    actions.setInScene(appKey, scene.id, it)
                }
            }
            NameField(
                label = stringResource(R.string.scenes_new),
                button = stringResource(R.string.scenes_add),
                enabled = !inAlways,
                onSubmit = { actions.addScene(it, appKey) },
            )
        }
    }
}

/** From the scene line: Auto, or a scene picked by hand. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SceneSwitcher(
    config: SceneConfig,
    overrideId: String?,
    onPick: (String?) -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 16.dp)) {
            Title(stringResource(R.string.scenes_title))
            Column(Modifier.selectableGroup()) {
                RadioRow(stringResource(R.string.scenes_auto), selected = overrideId == null) { onPick(null) }
                config.scenes.forEach { scene ->
                    RadioRow(scene.name, selected = overrideId == scene.id) { onPick(scene.id) }
                }
            }
            Note(stringResource(R.string.scenes_manual_note))
            QuietButton(onClick = onEdit, modifier = Modifier.padding(horizontal = 12.dp)) {
                Text(cased(stringResource(R.string.scenes_edit)), letterSpacing = LocalLook.current.letterSpacing)
            }
        }
    }
}

/** Scenes settings: the groups in order, then one scene's apps and times. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScenesSettings(
    config: SceneConfig,
    states: Map<String, SceneState>,
    today: LocalDate,
    labels: Map<String, String>,
    actions: SceneActions,
    onDismiss: () -> Unit,
) {
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val scene = editing?.let(config::scene)
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.navigationBarsPadding().imePadding()) {
            if (scene != null) {
                SceneDetail(scene, today, labels, actions, onBack = { editing = null })
            } else {
                GroupList(config, states, today, actions, onOpen = { editing = it })
            }
        }
    }
}

@Composable
private fun ColumnScope.GroupList(
    config: SceneConfig,
    states: Map<String, SceneState>,
    today: LocalDate,
    actions: SceneActions,
    onOpen: (String) -> Unit,
) {
    Title(stringResource(R.string.scenes_title))
    Note(stringResource(R.string.scenes_intro))
    LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false)) {
        itemsIndexed(config.groups, key = { _, group -> group.id }) { index, group ->
            val name = when (group) {
                is Always -> stringResource(R.string.scenes_always)
                is Scene -> group.name
            }
            val summary = when (group) {
                is Always -> stringResource(R.string.scenes_always_note)
                is Scene -> listOfNotNull(
                    pausedText(group, today),
                    if (group.hasRules) ruleText(group) else stringResource(R.string.scenes_manual_only),
                    stringResource(R.string.scenes_on_now).takeIf { states[group.id] == SceneState.On },
                ).joinToString(" · ")
            }
            MenuRow(
                title = name,
                subtitle = summary,
                onClick = if (group is Scene) ({ onOpen(group.id) }) else null,
                canMoveUp = index > 0,
                canMoveDown = index < config.groups.lastIndex,
                onMove = { actions.moveGroup(group.id, it) },
            )
        }
    }
    NameField(
        label = stringResource(R.string.scenes_new),
        button = stringResource(R.string.scenes_add),
        onSubmit = { actions.addScene(it, null) },
    )
}

@Composable
private fun SceneDetail(scene: Scene, today: LocalDate, labels: Map<String, String>, actions: SceneActions, onBack: () -> Unit) {
    var addingTime by rememberSaveable { mutableStateOf(false) }
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    val pausedNow = scene.pausedOn(today)
    var addingPlace by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val spacing = LocalLook.current.letterSpacing
    LazyColumn(Modifier.fillMaxWidth()) {
        item(key = "name") {
            NameField(
                label = stringResource(R.string.scenes_name),
                button = stringResource(R.string.scenes_save),
                initial = scene.name,
                clearOnSubmit = false,
                onSubmit = { actions.renameScene(scene.id, it) },
            )
        }
        header("apps", R.string.scenes_apps)
        // Apps not there right now (a locked profile, say) stay in the scene but aren't listed.
        val apps = scene.apps.filter { it in labels }
        if (apps.isEmpty()) item(key = "no-apps") { Note(stringResource(R.string.scenes_no_apps)) }
        itemsIndexed(apps, key = { _, key -> "app:$key" }) { index, key ->
            MenuRow(
                title = labels.getValue(key),
                canMoveUp = index > 0,
                canMoveDown = index < apps.lastIndex,
                onMove = { actions.moveInGroup(scene.id, key, it) },
                remove = stringResource(R.string.scenes_remove) to { actions.setInScene(key, scene.id, false) },
            )
        }
        header("rules", R.string.scenes_rules)
        item(key = "rules-note") { Note(stringResource(R.string.scenes_rules_note)) }
        item(key = "paused") {
            Box(Modifier.padding(horizontal = 24.dp)) {
                SwitchRow(stringResource(R.string.scenes_paused), pausedNow) { actions.setPaused(scene.id, it, null) }
            }
        }
        if (pausedNow) {
            item(key = "paused-until") {
                val until = scene.pausedUntil
                Column(Modifier.selectableGroup()) {
                    RadioRow(stringResource(R.string.scenes_paused_no_end), selected = until == null) {
                        actions.setPaused(scene.id, true, null)
                    }
                    RadioRow(
                        label = until?.let { stringResource(R.string.scenes_paused_until, dateText(it)) }
                            ?: stringResource(R.string.scenes_paused_until_date),
                        selected = until != null,
                    ) { pickingDate = true }
                }
            }
            item(key = "paused-note") { Note(stringResource(R.string.scenes_paused_note)) }
        }
        item(key = "android-auto") {
            Box(Modifier.padding(horizontal = 24.dp)) {
                SwitchRow(stringResource(R.string.scenes_android_auto), scene.androidAuto) { actions.setAndroidAuto(scene.id, it) }
            }
        }
        header("times", R.string.scenes_times)
        if (scene.times.isEmpty()) item(key = "no-times") { Note(stringResource(R.string.scenes_no_times)) }
        itemsIndexed(scene.times, key = { index, _ -> "time:$index" }) { index, window ->
            MenuRow(
                title = windowText(window),
                remove = stringResource(R.string.scenes_remove_time) to {
                    actions.setTimes(scene.id, scene.times.filterIndexed { i, _ -> i != index })
                },
            )
        }
        item(key = "add-time") {
            QuietButton(onClick = { addingTime = true }, modifier = Modifier.padding(horizontal = 12.dp)) {
                Text(cased(stringResource(R.string.scenes_add_time)), letterSpacing = spacing)
            }
        }
        header("places", R.string.scenes_places)
        if (scene.places.isEmpty()) item(key = "no-places") { Note(stringResource(R.string.scenes_no_places)) }
        itemsIndexed(scene.places, key = { _, place -> "place:${place.id}" }) { _, place ->
            MenuRow(
                title = stringResource(R.string.scenes_place_summary, place.name, radiusText(place.radiusMeters)),
                remove = stringResource(R.string.scenes_remove_place) to {
                    actions.setPlaces(scene.id, scene.places.filterNot { it.id == place.id })
                },
            )
        }
        item(key = "add-place") {
            PlaceButtons(scene.places.isNotEmpty(), actions.places, onAdd = { addingPlace = true })
        }
        item(key = "actions") {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                QuietButton(onClick = onBack) { Text("‹ " + cased(stringResource(R.string.scenes_title)), letterSpacing = spacing) }
                Spacer(Modifier.weight(1f))
                QuietButton(onClick = { confirmDelete = true }) {
                    Text(cased(stringResource(R.string.scenes_delete)), letterSpacing = spacing)
                }
            }
        }
    }
    if (addingTime) {
        TimeWindowDialog(
            onDismiss = { addingTime = false },
            onAdd = { window ->
                addingTime = false
                actions.setTimes(scene.id, scene.times + window)
            },
        )
    }
    if (pickingDate) {
        // A week from today unless it already has a day: one tap pauses it for a week.
        PauseDatePicker(
            today = today,
            initial = scene.pausedUntil?.takeIf { it.isAfter(today) } ?: today.plusWeeks(1),
            onDismiss = { pickingDate = false },
        ) { day ->
            pickingDate = false
            actions.setPaused(scene.id, true, day)
        }
    }
    if (addingPlace) {
        AddPlaceDialog(
            currentFix = actions.places.currentFix,
            locationOn = actions.places.locationOn,
            onDismiss = { addingPlace = false },
            onAdd = { place ->
                addingPlace = false
                actions.setPlaces(scene.id, scene.places + place)
            },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            text = { Text(stringResource(R.string.scenes_delete_confirm, scene.name)) },
            confirmButton = {
                DestructiveButton(onClick = {
                    confirmDelete = false
                    onBack()
                    actions.deleteScene(scene.id)
                }) { Text(cased(stringResource(R.string.scenes_delete)), letterSpacing = spacing) }
            },
            dismissButton = {
                QuietButton(onClick = { confirmDelete = false }) {
                    Text(cased(stringResource(R.string.scenes_cancel)), letterSpacing = spacing)
                }
            },
        )
    }
}

/**
 * "Add place", which first asks for precise location if needed. When Android no longer shows its
 * dialog (denied twice), the request comes back denied at once, and the app's settings page opens
 * instead. A note and "Allow" show when existing places can't work for lack of precise location.
 */
@Composable
private fun PlaceButtons(hasPlaces: Boolean, actions: PlaceActions, onAdd: () -> Unit) {
    val activity = LocalActivity.current
    val context = LocalContext.current
    val spacing = LocalLook.current.letterSpacing
    // Re-read on every composition: it changes in the system dialog and in Settings.
    var precise by remember { mutableStateOf(actions.hasPrecise()) }
    LifecycleResumeEffect(Unit) {
        precise = actions.hasPrecise()
        onPauseOrDispose {}
    }
    // Whether the pending request came from Add place (then the dialog follows a grant) and when it started.
    var addAfterGrant by remember { mutableStateOf(false) }
    // Asked and not given precise (approximate only, or denied): say why nothing happened.
    var refused by remember { mutableStateOf(false) }
    var askedAt by remember { mutableLongStateOf(0L) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { _ ->
        actions.onPermissionResult()
        precise = actions.hasPrecise()
        val rationale = activity?.shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION) == true
        val instant = SystemClock.elapsedRealtime() - askedAt < NO_DIALOG_MS
        refused = !precise
        when {
            precise -> if (addAfterGrant) onAdd()
            // Denied before any dialog could be seen: Android won't ask any more.
            instant && !rationale -> {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val _ = runCatching { context.startActivity(intent) }
            }
        }
        addAfterGrant = false
    }
    val ask: (Boolean) -> Unit = { thenAdd ->
        addAfterGrant = thenAdd
        askedAt = SystemClock.elapsedRealtime()
        // Android ignores a request for fine location alone.
        request.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }
    Column {
        val explain = (hasPlaces || refused) && !precise
        if (explain) Note(stringResource(R.string.scenes_needs_precise))
        Row(Modifier.padding(horizontal = 12.dp)) {
            QuietButton(onClick = { if (precise) onAdd() else ask(true) }) {
                Text(cased(stringResource(R.string.scenes_add_place)), letterSpacing = spacing)
            }
            if (explain) {
                QuietButton(onClick = { ask(false) }) { Text(cased(stringResource(R.string.scenes_allow)), letterSpacing = spacing) }
            }
        }
    }
}

/** Name and radius; saving takes the phone's current, precise location as the centre. */
@Composable
private fun AddPlaceDialog(
    currentFix: suspend () -> Fix?,
    locationOn: () -> Boolean,
    onDismiss: () -> Unit,
    onAdd: (Place) -> Unit,
) {
    val context = LocalContext.current
    var off by remember { mutableStateOf(false) }
    // Back from the location settings: drop the warning once it's on.
    LifecycleResumeEffect(Unit) {
        if (off) off = !locationOn()
        onPauseOrDispose {}
    }
    var name by rememberSaveable { mutableStateOf("") }
    var radius by rememberSaveable { mutableIntStateOf(Places.DEFAULT_RADIUS_METERS) }
    val radiusSlider = remember {
        SliderState(radius.toFloat(), 0, Places.MIN_RADIUS_METERS.toFloat()..Places.MAX_RADIUS_METERS.toFloat())
    }
    var locating by remember { mutableStateOf(false) }
    var failed by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val spacing = LocalLook.current.letterSpacing
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(cased(stringResource(R.string.scenes_add_place)), letterSpacing = spacing) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text(cased(stringResource(R.string.scenes_place_name)), letterSpacing = spacing) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = cased(stringResource(R.string.scenes_radius, radiusText(radius))),
                    letterSpacing = spacing,
                    modifier = Modifier.padding(top = 16.dp),
                )
                Slider(
                    state = radiusSlider,
                    onValueChange = {
                        radius = (it / RADIUS_STEP).roundToInt() * RADIUS_STEP
                        radiusSlider.value = radius.toFloat()
                    },
                )
                Note(stringResource(R.string.scenes_place_here))
                when {
                    locating -> Note(stringResource(R.string.scenes_locating))
                    off -> {
                        Text(stringResource(R.string.scenes_location_off), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        QuietButton(onClick = {
                            val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            val _ = runCatching { context.startActivity(intent) }
                        }) { Text(cased(stringResource(R.string.scenes_turn_on_location)), letterSpacing = spacing) }
                    }
                    failed -> Text(stringResource(R.string.scenes_no_fix), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank() && !locating, onClick = {
                failed = false
                off = !locationOn()
                if (!off) {
                    locating = true
                    scope.launch {
                        val fix = currentFix()
                        locating = false
                        if (fix == null) {
                            failed = true
                        } else {
                            onAdd(Place(UUID.randomUUID().toString(), name.trim(), fix.lat, fix.lon, radius))
                        }
                    }
                }
            }) { Text(cased(stringResource(R.string.scenes_save)), letterSpacing = spacing) }
        },
        dismissButton = {
            QuietButton(onClick = onDismiss) { Text(cased(stringResource(R.string.scenes_cancel)), letterSpacing = spacing) }
        },
    )
}

/** "800 m" or "1.5 km". */
private fun radiusText(meters: Int): String =
    if (meters < 1000) "$meters m" else "%.1f km".format(java.util.Locale.ROOT, meters / 1000.0).replace(".0 km", " km")

private const val RADIUS_STEP = 100

/** A permission result faster than this came back without showing a dialog. */
private const val NO_DIALOG_MS = 400L

/** Days, all day or a start and end. Start and end may cross midnight. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimeWindowDialog(onDismiss: () -> Unit, onAdd: (TimeWindow) -> Unit) {
    var days by rememberSaveable { mutableStateOf(DayOfWeek.entries.take(5).map { it.value }) }
    var allDay by rememberSaveable { mutableStateOf(false) }
    var start by rememberSaveable { mutableIntStateOf(9 * 60) }
    var end by rememberSaveable { mutableIntStateOf(18 * 60) }
    var picking by rememberSaveable { mutableStateOf<String?>(null) }
    val spacing = LocalLook.current.letterSpacing
    val locale = LocalConfiguration.current.locales[0]
    val valid = days.isNotEmpty() && (allDay || start != end)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(cased(stringResource(R.string.scenes_add_time)), letterSpacing = spacing) },
        text = {
            Column {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DayOfWeek.entries.forEach { day ->
                        FilterChip(
                            selected = day.value in days,
                            onClick = { days = if (day.value in days) days - day.value else days + day.value },
                            label = { Text(day.getDisplayName(TextStyle.SHORT, locale)) },
                            // Selected days are filled with the ink colour, text in the surface colour: a choice, not the red signal.
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.inverseSurface,
                                selectedLabelColor = MaterialTheme.colorScheme.inverseOnSurface,
                            ),
                        )
                    }
                }
                SwitchRow(stringResource(R.string.scenes_all_day), allDay) { allDay = it }
                if (!allDay) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuietButton(onClick = { picking = "start" }) {
                            Text(cased(stringResource(R.string.scenes_start)) + "  " + minutesText(start), letterSpacing = spacing)
                        }
                        QuietButton(onClick = { picking = "end" }) {
                            Text(cased(stringResource(R.string.scenes_end)) + "  " + minutesText(end), letterSpacing = spacing)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = {
                val window = if (allDay) {
                    TimeWindow(days.mapTo(HashSet(), DayOfWeek::of), LocalTime.MIDNIGHT, LocalTime.MIDNIGHT)
                } else {
                    TimeWindow(days.mapTo(HashSet(), DayOfWeek::of), LocalTime.of(start / 60, start % 60), LocalTime.of(end / 60, end % 60))
                }
                onAdd(window)
            }) { Text(cased(stringResource(R.string.scenes_add)), letterSpacing = spacing) }
        },
        dismissButton = {
            QuietButton(onClick = onDismiss) { Text(cased(stringResource(R.string.scenes_cancel)), letterSpacing = spacing) }
        },
    )
    picking?.let { which ->
        val initial = if (which == "start") start else end
        TimePickerDialog(initial, onDismiss = { picking = null }) { minutes ->
            if (which == "start") start = minutes else end = minutes
            picking = null
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerDialog(initialMinutes: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val state = rememberTimePickerState(initialHour = initialMinutes / 60, initialMinute = initialMinutes % 60, is24Hour = true)
    val spacing = LocalLook.current.letterSpacing
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { TimePicker(state) },
        confirmButton = {
            TextButton(onClick = { onPick(state.hour * 60 + state.minute) }) {
                Text(cased(stringResource(R.string.scenes_save)), letterSpacing = spacing)
            }
        },
        dismissButton = {
            QuietButton(onClick = onDismiss) { Text(cased(stringResource(R.string.scenes_cancel)), letterSpacing = spacing) }
        },
    )
}

/** The day a pause ends: tomorrow at the earliest, since it ends at that day's start. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PauseDatePicker(today: LocalDate, initial: LocalDate, onDismiss: () -> Unit, onPick: (LocalDate) -> Unit) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial.toEpochDay() * DAY_MS,
        selectableDates = remember(today) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = Math.floorDiv(utcTimeMillis, DAY_MS) > today.toEpochDay()
                override fun isSelectableYear(year: Int) = year >= today.year
            }
        },
    )
    val spacing = LocalLook.current.letterSpacing
    val picked = state.selectedDateMillis?.let { LocalDate.ofEpochDay(Math.floorDiv(it, DAY_MS)) }?.takeIf { it.isAfter(today) }
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(enabled = picked != null, onClick = { picked?.let(onPick) }, modifier = Modifier.testTag(TestTags.PAUSE_DATE_SAVE)) {
                Text(cased(stringResource(R.string.scenes_save)), letterSpacing = spacing)
            }
        },
        dismissButton = {
            QuietButton(onClick = onDismiss) { Text(cased(stringResource(R.string.scenes_cancel)), letterSpacing = spacing) }
        },
    ) {
        DatePicker(state, title = null, headline = null, showModeToggle = false)
    }
}

/** "Paused", or "Paused until Mon 21 Dec"; null when it isn't paused [today]. */
@Composable
private fun pausedText(scene: Scene, today: LocalDate): String? {
    if (!scene.pausedOn(today)) return null
    val until = scene.pausedUntil ?: return stringResource(R.string.scenes_paused)
    return stringResource(R.string.scenes_paused_until_summary, dateText(until))
}

/** A short date in the phone's language, such as "Mon 21 Dec". */
@Composable
private fun dateText(date: LocalDate): String {
    val locale = LocalConfiguration.current.locales[0]
    val format = remember(locale) { DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEdMMM"), locale) }
    return format.format(date)
}

private const val DAY_MS = 24 * 60 * 60 * 1000L

/** A scene's rules in one line: its times, Android Auto, then its places. */
@Composable
private fun ruleText(scene: Scene): String =
    (
        scene.times.map { windowText(it) } +
            listOfNotNull(stringResource(R.string.scenes_android_auto).takeIf { scene.androidAuto }) +
            scene.places.map { stringResource(R.string.scenes_place_summary, it.name, radiusText(it.radiusMeters)) }
        ).joinToString(" · ")

/** "Mon–Fri 9:00–18:00" or "Sat all day". */
@Composable
private fun windowText(window: TimeWindow): String {
    val locale = LocalConfiguration.current.locales[0]
    val days = SceneText.days(window.days) { it.getDisplayName(TextStyle.SHORT, locale) }
    return if (window.allDay) {
        stringResource(R.string.scenes_time_all_day, days)
    } else {
        stringResource(R.string.scenes_time_range, days, timeText(window.start), timeText(window.end))
    }
}

private fun timeText(time: LocalTime) = minutesText(time.hour * 60 + time.minute)

private fun minutesText(minutes: Int) = "%d:%02d".format(java.util.Locale.ROOT, minutes / 60, minutes % 60)

// --- Rows ---

@Composable
internal fun Title(text: String) {
    Text(
        text = cased(text),
        style = MaterialTheme.typography.titleMedium,
        letterSpacing = LocalLook.current.letterSpacing,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
    )
}

@Composable
private fun Note(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = LocalContentColor.current.copy(alpha = 0.6f),
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
    )
}

private fun LazyListScope.header(key: String, label: Int) {
    item(key = key) {
        Text(
            text = cased(stringResource(label)),
            style = MaterialTheme.typography.labelLarge,
            letterSpacing = LocalLook.current.letterSpacing,
            color = LocalContentColor.current.copy(alpha = 0.6f),
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 4.dp),
        )
    }
}

@Composable
internal fun CheckRow(label: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onChange)
            .padding(horizontal = 16.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
        Text(
            text = cased(label),
            letterSpacing = LocalLook.current.letterSpacing,
            color = LocalContentColor.current.copy(alpha = if (enabled) 1f else 0.4f),
            modifier = Modifier.padding(start = 12.dp),
        )
    }
}

@Composable
private fun RadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(cased(label), letterSpacing = LocalLook.current.letterSpacing, modifier = Modifier.padding(start = 12.dp))
    }
}

@Composable
private fun SwitchRow(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = on, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(cased(label), letterSpacing = LocalLook.current.letterSpacing, modifier = Modifier.weight(1f))
        // A white thumb, like the other switches: the looks only swap the primary colour.
        Switch(checked = on, onCheckedChange = null, colors = SwitchDefaults.colors(checkedThumbColor = Color.White))
    }
}

/** A row that opens a small menu: move up and down when allowed, and an optional remove. */
@Composable
private fun MenuRow(
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    canMoveUp: Boolean = false,
    canMoveDown: Boolean = false,
    onMove: (Int) -> Unit = {},
    remove: Pair<String, () -> Unit>? = null,
) {
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    val look = LocalLook.current
    val hasMenu = canMoveUp || canMoveDown || remove != null
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(enabled = onClick != null || hasMenu) { if (onClick != null) onClick() else menuOpen = true }
                .padding(start = 24.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(cased(title), letterSpacing = look.letterSpacing, maxLines = 1, overflow = TextOverflow.Ellipsis)
                subtitle?.let {
                    Text(
                        text = cased(it),
                        style = MaterialTheme.typography.bodySmall,
                        letterSpacing = look.letterSpacing,
                        color = LocalContentColor.current.copy(alpha = 0.6f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            // Rows that open something keep their menu on a separate handle.
            if (onClick != null && hasMenu) {
                Spacer(Modifier.width(8.dp))
                QuietButton(onClick = { menuOpen = true }) { Text("⋯") }
            }
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            if (canMoveUp) {
                MenuItem(stringResource(R.string.menu_move_up)) {
                    menuOpen = false
                    onMove(-1)
                }
            }
            if (canMoveDown) {
                MenuItem(stringResource(R.string.menu_move_down)) {
                    menuOpen = false
                    onMove(1)
                }
            }
            remove?.let { (label, action) ->
                MenuItem(label) {
                    menuOpen = false
                    action()
                }
            }
        }
    }
}

@Composable
private fun MenuItem(label: String, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(cased(label), letterSpacing = LocalLook.current.letterSpacing) },
        onClick = onClick,
    )
}

@Composable
internal fun NameField(
    label: String,
    button: String,
    onSubmit: (String) -> Unit,
    enabled: Boolean = true,
    initial: String = "",
    clearOnSubmit: Boolean = true,
) {
    var text by rememberSaveable(initial) { mutableStateOf(initial) }
    val spacing = LocalLook.current.letterSpacing
    val submit = {
        if (text.isNotBlank()) {
            onSubmit(text.trim())
            if (clearOnSubmit) text = ""
        }
    }
    Row(
        Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 8.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            enabled = enabled,
            singleLine = true,
            label = { Text(cased(label), letterSpacing = spacing) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = submit, enabled = enabled && text.isNotBlank() && text.trim() != initial) {
            Text(cased(button), letterSpacing = spacing)
        }
    }
}

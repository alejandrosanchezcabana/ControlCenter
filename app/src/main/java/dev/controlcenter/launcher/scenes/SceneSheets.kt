package dev.controlcenter.launcher.scenes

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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.controlcenter.launcher.R
import dev.controlcenter.launcher.style.LocalLook
import dev.controlcenter.launcher.style.cased
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.TextStyle

/** Everything the scene sheets can change. */
class SceneActions(
    val setAlways: (key: String, on: Boolean) -> Unit,
    val setInScene: (key: String, sceneId: String, on: Boolean) -> Unit,
    val addScene: (name: String, firstApp: String?) -> Unit,
    val renameScene: (sceneId: String, name: String) -> Unit,
    val deleteScene: (sceneId: String) -> Unit,
    val setTimes: (sceneId: String, times: List<TimeWindow>) -> Unit,
    val setAndroidAuto: (sceneId: String, on: Boolean) -> Unit,
    val moveGroup: (groupId: String, delta: Int) -> Unit,
    val moveInGroup: (groupId: String, key: String, delta: Int) -> Unit,
    val pick: (sceneId: String?) -> Unit,
)

/** From an app's long-press menu: which groups it's in. Always excludes every scene. */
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
            TextButton(onClick = onEdit, modifier = Modifier.padding(horizontal = 12.dp)) {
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
    labels: Map<String, String>,
    actions: SceneActions,
    onDismiss: () -> Unit,
) {
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val scene = editing?.let(config::scene)
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.navigationBarsPadding().imePadding()) {
            if (scene != null) {
                SceneDetail(scene, labels, actions, onBack = { editing = null })
            } else {
                GroupList(config, states, actions, onOpen = { editing = it })
            }
        }
    }
}

@Composable
private fun ColumnScope.GroupList(
    config: SceneConfig,
    states: Map<String, SceneState>,
    actions: SceneActions,
    onOpen: (String) -> Unit,
) {
    Title(stringResource(R.string.scenes_title))
    LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false)) {
        itemsIndexed(config.groups, key = { _, group -> group.id }) { index, group ->
            val name = when (group) {
                is Always -> stringResource(R.string.scenes_always)
                is Scene -> group.name
            }
            val summary = when (group) {
                is Always -> null
                is Scene -> listOfNotNull(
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
private fun SceneDetail(scene: Scene, labels: Map<String, String>, actions: SceneActions, onBack: () -> Unit) {
    var addingTime by rememberSaveable { mutableStateOf(false) }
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
        // Uninstalled apps stay in the scene but aren't listed.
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
        item(key = "actions") {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                TextButton(onClick = onBack) { Text("‹ " + cased(stringResource(R.string.scenes_title)), letterSpacing = spacing) }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { addingTime = true }) {
                    Text(cased(stringResource(R.string.scenes_add_time)), letterSpacing = spacing)
                }
                TextButton(onClick = { confirmDelete = true }) {
                    Text(cased(stringResource(R.string.scenes_delete)), letterSpacing = spacing, color = MaterialTheme.colorScheme.error)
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
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            text = { Text(stringResource(R.string.scenes_delete_confirm, scene.name)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onBack()
                    actions.deleteScene(scene.id)
                }) { Text(cased(stringResource(R.string.scenes_delete)), letterSpacing = spacing) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(cased(stringResource(R.string.scenes_cancel)), letterSpacing = spacing)
                }
            },
        )
    }
}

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
                        )
                    }
                }
                SwitchRow(stringResource(R.string.scenes_all_day), allDay) { allDay = it }
                if (!allDay) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { picking = "start" }) {
                            Text(cased(stringResource(R.string.scenes_start)) + "  " + minutesText(start), letterSpacing = spacing)
                        }
                        TextButton(onClick = { picking = "end" }) {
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
            TextButton(onClick = onDismiss) { Text(cased(stringResource(R.string.scenes_cancel)), letterSpacing = spacing) }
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
            TextButton(onClick = onDismiss) { Text(cased(stringResource(R.string.scenes_cancel)), letterSpacing = spacing) }
        },
    )
}

/** A scene's rules in one line: its times, then Android Auto. */
@Composable
private fun ruleText(scene: Scene): String =
    (scene.times.map { windowText(it) } + listOfNotNull(stringResource(R.string.scenes_android_auto).takeIf { scene.androidAuto }))
        .joinToString(" · ")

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
private fun Title(text: String) {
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
private fun CheckRow(label: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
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
                TextButton(onClick = { menuOpen = true }) { Text("⋯") }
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
private fun NameField(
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

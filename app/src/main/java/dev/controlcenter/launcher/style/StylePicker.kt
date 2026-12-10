package dev.controlcenter.launcher.style

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.controlcenter.launcher.R
import dev.controlcenter.launcher.wallpaper.WallpaperActions
import dev.controlcenter.launcher.wallpaper.WallpaperRow

/**
 * Bottom sheet to pick the clock layout, the launcher look, app icons (all apply live) and the
 * wallpaper, with ways into Scenes and About.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StylePicker(
    settings: StyleSettings,
    onClock: (ClockStyle) -> Unit,
    onLook: (LookStyle) -> Unit,
    onIcons: (IconStyle) -> Unit,
    dotsOn: Boolean,
    onDots: () -> Unit,
    wallpapers: WallpaperActions,
    onScenes: () -> Unit,
    onAbout: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            Section(stringResource(R.string.style_clock), ClockStyle.entries, settings.clock, { it.label }, onClock)
            Spacer(Modifier.height(8.dp))
            Section(stringResource(R.string.style_look), LookStyle.entries, settings.look, { it.label }, onLook)
            Spacer(Modifier.height(8.dp))
            Section(stringResource(R.string.style_icons), IconStyle.entries, settings.icons, { it.label }, onIcons)
            DotsSwitch(dotsOn, onDots)
            OpenRow(stringResource(R.string.scenes_title), onScenes)
            Spacer(Modifier.height(8.dp))
            SectionTitle(stringResource(R.string.style_wallpaper))
            WallpaperRow(wallpapers, Modifier.padding(top = 4.dp, bottom = 8.dp))
            OpenRow(stringResource(R.string.about_title), onAbout)
        }
    }
}

@Composable
private fun <T> Section(
    title: String,
    options: List<T>,
    selected: T,
    label: (T) -> Int,
    onSelect: (T) -> Unit,
) {
    SectionTitle(title)
    Column(Modifier.selectableGroup()) {
        options.forEach { option ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(selected = option == selected, role = Role.RadioButton) { onSelect(option) }
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = option == selected, onClick = null)
                Text(
                    text = cased(stringResource(label(option))),
                    letterSpacing = LocalLook.current.letterSpacing,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
        }
    }
}

/**
 * Notification dots follow the system's notification access for the launcher, so the switch
 * shows that and opens the system screen to change it. It updates when the launcher resumes.
 */
@Composable
private fun DotsSwitch(on: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = on, role = Role.Switch, onValueChange = { onClick() })
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = cased(stringResource(R.string.notification_dots)),
            style = MaterialTheme.typography.titleMedium,
            letterSpacing = LocalLook.current.letterSpacing,
            modifier = Modifier.weight(1f),
        )
        // A white thumb, like the feed switches: one accent per control (the track).
        Switch(checked = on, onCheckedChange = null, colors = SwitchDefaults.colors(checkedThumbColor = Color.White))
    }
}

/** A row that opens another sheet. */
@Composable
private fun OpenRow(title: String, onClick: () -> Unit) {
    Text(
        text = cased(title) + "  ›",
        style = MaterialTheme.typography.titleMedium,
        letterSpacing = LocalLook.current.letterSpacing,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp),
    )
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = cased(title),
        style = MaterialTheme.typography.titleMedium,
        letterSpacing = LocalLook.current.letterSpacing,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
    )
}

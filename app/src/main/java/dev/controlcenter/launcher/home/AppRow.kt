package dev.controlcenter.launcher.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import dev.controlcenter.launcher.R
import dev.controlcenter.launcher.apps.AppIcon
import dev.controlcenter.launcher.apps.AppInfo
import dev.controlcenter.launcher.apps.IconCache
import dev.controlcenter.launcher.style.IconStyle
import dev.controlcenter.launcher.style.LocalLook
import dev.controlcenter.launcher.style.cased

/** Actions offered in an app's long-press menu. Null entries are hidden. */
class AppActions(
    val onLaunch: (AppInfo) -> Unit,
    val onToggleFavorite: (AppInfo) -> Unit,
    val onAppInfo: (AppInfo) -> Unit,
    val onUninstall: ((AppInfo) -> Unit)?,
    val onMove: ((AppInfo, Int) -> Unit)? = null,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppRow(
    app: AppInfo,
    icons: IconCache,
    isFavorite: Boolean,
    actions: AppActions,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    canUninstall: Boolean = false,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val look = LocalLook.current
    val locale = LocalConfiguration.current.locales[0]

    Box(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = { actions.onLaunch(app) },
                    // combinedClickable already vibrates on long-press.
                    onLongClick = { menuOpen = true },
                )
                .padding(horizontal = 24.dp, vertical = look.rowPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (look.showIcons) {
                AppIcon(app, icons, look.iconSize, mono = look.icons == IconStyle.Mono)
                Spacer(Modifier.width(16.dp))
            }
            Text(
                text = if (look.uppercase) app.label.uppercase(locale) else app.label,
                fontSize = fontSize,
                fontWeight = look.labelWeight,
                letterSpacing = look.letterSpacing,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            MenuItem(if (isFavorite) R.string.menu_remove_favorite else R.string.menu_add_favorite) {
                menuOpen = false
                actions.onToggleFavorite(app)
            }
            actions.onMove?.let { move ->
                MenuItem(R.string.menu_move_up) {
                    menuOpen = false
                    move(app, -1)
                }
                MenuItem(R.string.menu_move_down) {
                    menuOpen = false
                    move(app, 1)
                }
            }
            MenuItem(R.string.menu_app_info) {
                menuOpen = false
                actions.onAppInfo(app)
            }
            val uninstall = actions.onUninstall
            if (uninstall != null && canUninstall) {
                MenuItem(R.string.menu_uninstall) {
                    menuOpen = false
                    uninstall(app)
                }
            }
        }
    }
}

@Composable
private fun MenuItem(label: Int, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(cased(stringResource(label)), letterSpacing = LocalLook.current.letterSpacing) },
        onClick = onClick,
    )
}

@Composable
private fun AppIcon(app: AppInfo, icons: IconCache, iconSize: Dp, mono: Boolean) {
    // A fresh state per app and mode, so the other mode's icon is never drawn under this mode's filter.
    val icon: AppIcon? = key(app, mono) {
        produceState(icons.peek(app, mono)) { value = icons.load(app, mono) }.value
    }
    val size = Modifier.size(iconSize)
    val tint = LocalContentColor.current
    icon?.let {
        val filter = when {
            it.mask -> ColorFilter.tint(tint)
            mono -> GREYSCALE
            else -> null
        }
        Box(size) {
            Image(bitmap = it.bitmap, contentDescription = null, modifier = size, colorFilter = filter)
            it.badge?.let { badge -> Image(bitmap = badge, contentDescription = null, modifier = size) }
        }
    } ?: Spacer(size)
}

private val GREYSCALE = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

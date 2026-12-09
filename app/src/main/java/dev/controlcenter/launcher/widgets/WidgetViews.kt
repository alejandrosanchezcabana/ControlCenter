package dev.controlcenter.launcher.widgets

import android.os.Bundle
import android.util.SizeF
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dev.controlcenter.launcher.R
import dev.controlcenter.launcher.style.LocalLook
import dev.controlcenter.launcher.style.cased

/** One entry of a widget's long-press menu. */
class WidgetMenuItem(val label: Int, val onClick: () -> Unit)

/**
 * Main's widget row: cells side by side, each a swipeable stack, all at the row's [RowHeight]. A cell's width follows
 * the widest default size of its widgets, so a 2x1 gauge and a 4x2 calendar share fairly.
 */
@Composable
fun WidgetRow(
    layout: WidgetLayout,
    repository: WidgetRepository,
    onAdd: (AddTarget) -> Unit,
    onRemove: (Int) -> Unit,
    onMoveCell: (Int, Int) -> Unit,
    onResize: (Int, CellWidth) -> Unit,
    onHeight: (RowHeight) -> Unit,
    onSettings: (Int) -> Unit,
    onEditStack: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val row = layout.row
    if (row.isEmpty()) {
        AddTile(onClick = { onAdd(AddTarget.RowNewCell(null)) }, modifier = modifier.padding(horizontal = 16.dp))
        return
    }
    Row(
        modifier = modifier.padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        row.forEachIndexed { index, cell ->
            // Keyed by a widget it holds, so a cell's pager position and views move with it. The
            // smallest id, not the first, so reordering the stack keeps the key.
            key(cell.min()) {
                val width = layout.widthOf(cell)
                WidgetCell(
                    ids = cell,
                    repository = repository,
                    menu = { id ->
                        buildList {
                            replaceItem(repository, id, onAdd)?.let(::add)
                            settingsItem(repository, id, onSettings)?.let(::add)
                            add(WidgetMenuItem(R.string.widget_add_to_stack) { onAdd(AddTarget.RowCell(id)) })
                            if (cell.size > 1) add(WidgetMenuItem(R.string.widget_edit_stack) { onEditStack(id) })
                            add(WidgetMenuItem(R.string.widget_add_beside) { onAdd(AddTarget.RowNewCell(id)) })
                            if (row.size > 1) {
                                CellWidth.entries.filter { it != width }.forEach { option ->
                                    add(WidgetMenuItem(option.label) { onResize(id, option) })
                                }
                            }
                            RowHeight.entries.filter { it != layout.height }.forEach { option ->
                                add(WidgetMenuItem(option.label) { onHeight(option) })
                            }
                            if (index > 0) add(WidgetMenuItem(R.string.widget_move_left) { onMoveCell(index, -1) })
                            if (index < row.lastIndex) add(WidgetMenuItem(R.string.widget_move_right) { onMoveCell(index, 1) })
                            add(WidgetMenuItem(R.string.widget_remove) { onRemove(id) })
                        }
                    },
                    modifier = Modifier.weight(width.weight.toFloat()).fillMaxHeight(),
                    // Every cell keeps the dots line, so stacked and single widgets line up.
                    reserveDots = true,
                )
            }
        }
    }
}

/**
 * A widget page (the Widgets page or one added after it): one stack, inset from the screen edges.
 * [onRemovePage] is for added pages only, and is offered once the page is empty, so removing a
 * page never takes widgets with it. An empty page shows its page actions under the add tile.
 */
@Composable
fun WidgetPageStack(
    ids: List<Int>,
    target: AddTarget,
    repository: WidgetRepository,
    onAdd: (AddTarget) -> Unit,
    onRemove: (Int) -> Unit,
    onSettings: (Int) -> Unit,
    onEditStack: (Int) -> Unit,
    onAddPage: () -> Unit,
    onRemovePage: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val inset = modifier.padding(horizontal = 16.dp, vertical = 16.dp)
    if (ids.isEmpty()) {
        Column(inset) {
            AddTile(onClick = { onAdd(target) }, modifier = Modifier.weight(1f).fillMaxWidth())
            // An empty page has no widget to long-press, so its page actions sit under the tile.
            Row(Modifier.align(Alignment.CenterHorizontally)) {
                PageButton(R.string.widget_page_add, onAddPage)
                if (onRemovePage != null) PageButton(R.string.widget_page_remove, onRemovePage)
            }
        }
        return
    }
    WidgetCell(
        ids = ids,
        repository = repository,
        menu = { id ->
            listOfNotNull(
                replaceItem(repository, id, onAdd),
                settingsItem(repository, id, onSettings),
                WidgetMenuItem(R.string.widget_add) { onAdd(target) },
                if (ids.size > 1) WidgetMenuItem(R.string.widget_edit_stack) { onEditStack(id) } else null,
                WidgetMenuItem(R.string.widget_page_add, onAddPage),
                WidgetMenuItem(R.string.widget_remove) { onRemove(id) },
            )
        },
        modifier = inset,
    )
}

@Composable
private fun PageButton(label: Int, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Text(cased(stringResource(label)), letterSpacing = LocalLook.current.letterSpacing)
    }
}

/**
 * A swipeable stack of hosted widgets with position dots, clipped to rounded card corners so a
 * widget's own background reads as a card rather than a band. Long-press a widget for [menu].
 */
@Composable
private fun WidgetCell(
    ids: List<Int>,
    repository: WidgetRepository,
    menu: (Int) -> List<WidgetMenuItem>,
    modifier: Modifier = Modifier,
    reserveDots: Boolean = false,
) {
    val pagerState = rememberPagerState { ids.size }
    Column(modifier) {
        HorizontalPager(
            state = pagerState,
            key = { ids[it] },
            // A single widget has nothing to flip to, so its swipes go straight to the page.
            userScrollEnabled = ids.size > 1,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(WIDGET_SHAPE),
        ) { page ->
            val id = ids[page]
            HostedWidget(id = id, repository = repository, menu = { menu(id) })
        }
        if (ids.size > 1 || reserveDots) {
            Dots(count = if (ids.size > 1) ids.size else 0, current = pagerState.currentPage)
        }
    }
}

@Composable
private fun HostedWidget(
    id: Int,
    repository: WidgetRepository,
    menu: () -> List<WidgetMenuItem>,
) {
    var menuOpen by remember { mutableStateOf(false) }
    var sizeDp by remember { mutableStateOf<SizeF?>(null) }
    val density = LocalDensity.current
    // Looked up again when widget apps come or go, e.g. this widget's app is uninstalled.
    val info = remember(id, repository.host.providersVersion) { repository.info(id) }

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { px: IntSize ->
                with(density) { sizeDp = SizeF(px.width.toDp().value, px.height.toDp().value) }
            },
    ) {
        if (info == null) {
            UnavailableWidget(onMenu = { menuOpen = true })
        } else {
            AndroidView(
                factory = { context ->
                    (repository.host.createView(context, id, info) as LongPressWidgetHostView).apply {
                        setPadding(0, 0, 0, 0)
                    }
                },
                update = { view ->
                    (view as LongPressWidgetHostView).onLongPress = { menuOpen = true }
                    // Size changes broadcast to the widget's app, so only send real changes.
                    val size = sizeDp
                    if (size != null && view.tag != size) {
                        view.tag = size
                        view.updateAppWidgetSize(Bundle(), listOf(size))
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            if (menuOpen) {
                menu().forEach { item ->
                    DropdownMenuItem(
                        text = { Text(cased(stringResource(item.label)), letterSpacing = LocalLook.current.letterSpacing) },
                        onClick = {
                            menuOpen = false
                            item.onClick()
                        },
                    )
                }
            }
        }
    }
}

/**
 * Stands in for a widget whose app was uninstalled (or whose id is gone). The whole card opens
 * the menu on tap or long-press, where it can be replaced or removed. The hint is only shown when
 * it fits whole under the title, so a short, narrow cell (or a large font) never slices it.
 */
@Composable
private fun UnavailableWidget(onMenu: () -> Unit) {
    val color = LocalContentColor.current.copy(alpha = 0.6f)
    val letterSpacing = LocalLook.current.letterSpacing
    Layout(
        content = {
            Text(
                text = cased(stringResource(R.string.widget_unavailable)),
                color = color,
                letterSpacing = letterSpacing,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = cased(stringResource(R.string.widget_unavailable_hint)),
                color = color.copy(alpha = 0.45f),
                style = MaterialTheme.typography.bodySmall,
                letterSpacing = letterSpacing,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        modifier = Modifier
            .fillMaxSize()
            .border(1.dp, color.copy(alpha = 0.3f), WIDGET_SHAPE)
            .clip(WIDGET_SHAPE)
            .combinedClickable(onLongClick = onMenu, onClick = onMenu)
            .padding(8.dp),
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val title = measurables[0].measure(loose)
        val hint = measurables[1].measure(loose.copy(maxHeight = Constraints.Infinity))
            .takeIf { title.height + it.height <= constraints.maxHeight }
        val height = title.height + (hint?.height ?: 0)
        layout(constraints.maxWidth, constraints.maxHeight) {
            var y = (constraints.maxHeight - height) / 2
            title.placeRelative((constraints.maxWidth - title.width) / 2, y)
            y += title.height
            hint?.placeRelative((constraints.maxWidth - hint.width) / 2, y)
        }
    }
}

@Composable
private fun Dots(count: Int, current: Int) {
    val color = LocalContentColor.current
    val accent = LocalLook.current.accent ?: color
    Row(
        modifier = Modifier.fillMaxWidth().height(DOTS_HEIGHT),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        repeat(count) { index ->
            Box(
                Modifier
                    .size(5.dp)
                    .background(if (index == current) accent else color.copy(alpha = 0.35f), CircleShape),
            )
        }
    }
}

@Composable
private fun AddTile(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val color = LocalContentColor.current.copy(alpha = 0.5f)
    Box(
        modifier
            .padding(vertical = 8.dp)
            .border(1.dp, color, WIDGET_SHAPE)
            .clip(WIDGET_SHAPE)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = cased(stringResource(R.string.widget_add_tile)),
            color = color,
            letterSpacing = LocalLook.current.letterSpacing,
            modifier = Modifier.padding(16.dp),
        )
    }
}

/**
 * Widget cards keep soft corners in every look, close to most phone makers' own widgets; the square
 * Industrial corners suit menus and sheets but made widgets look cut out.
 */
internal val WIDGET_SHAPE = RoundedCornerShape(20.dp)

private val DOTS_HEIGHT = 17.dp

/** For a widget whose app is gone: pick another widget to take its place. */
private fun replaceItem(repository: WidgetRepository, id: Int, onAdd: (AddTarget) -> Unit): WidgetMenuItem? =
    if (repository.info(id) == null) WidgetMenuItem(R.string.widget_replace) { onAdd(AddTarget.Replace(id)) } else null

/**
 * The widget's own settings screen, when it has one. This is where widgets such as Samsung's
 * offer background transparency and colour, so several widgets can be made to match.
 */
private fun settingsItem(repository: WidgetRepository, id: Int, onSettings: (Int) -> Unit): WidgetMenuItem? =
    repository.info(id)?.let(repository::settingsActivity)?.let { WidgetMenuItem(R.string.widget_settings) { onSettings(id) } }

private val RowHeight.label: Int
    get() = when (this) {
        RowHeight.Short -> R.string.widget_height_short
        RowHeight.Medium -> R.string.widget_height_medium
        RowHeight.Tall -> R.string.widget_height_tall
    }

private val CellWidth.label: Int
    get() = when (this) {
        CellWidth.Narrow -> R.string.widget_width_narrow
        CellWidth.Half -> R.string.widget_width_half
        CellWidth.Wide -> R.string.widget_width_wide
    }

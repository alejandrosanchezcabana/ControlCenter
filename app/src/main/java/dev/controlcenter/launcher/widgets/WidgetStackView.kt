package dev.controlcenter.launcher.widgets

import android.os.Bundle
import android.util.SizeF
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dev.controlcenter.launcher.R
import dev.controlcenter.launcher.style.LocalLook
import dev.controlcenter.launcher.style.cased

/**
 * A swipeable stack of hosted widgets with position dots. Long-press a widget for
 * "Add widget" / "Remove widget". An empty stack shows an add tile instead.
 */
@Composable
fun WidgetStackView(
    stack: WidgetStack,
    ids: List<Int>,
    repository: WidgetRepository,
    onAdd: (WidgetStack) -> Unit,
    onRemove: (WidgetStack, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (ids.isEmpty()) {
        AddTile(onClick = { onAdd(stack) }, modifier = modifier)
        return
    }
    val pagerState = rememberPagerState { ids.size }
    Column(modifier) {
        HorizontalPager(
            state = pagerState,
            key = { ids[it] },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { page ->
            val id = ids[page]
            HostedWidget(
                id = id,
                repository = repository,
                onAdd = { onAdd(stack) },
                onRemove = { onRemove(stack, id) },
            )
        }
        if (ids.size > 1) {
            Dots(count = ids.size, current = pagerState.currentPage)
        }
    }
}

@Composable
private fun HostedWidget(
    id: Int,
    repository: WidgetRepository,
    onAdd: () -> Unit,
    onRemove: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    var sizeDp by remember { mutableStateOf<SizeF?>(null) }
    val density = LocalDensity.current
    val info = remember(id) { repository.info(id) }

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { px: IntSize ->
                with(density) { sizeDp = SizeF(px.width.toDp().value, px.height.toDp().value) }
            },
    ) {
        if (info == null) {
            // Provider uninstalled or widget gone: offer to remove the slot.
            Text(
                text = cased(stringResource(R.string.widget_unavailable)),
                color = LocalContentColor.current.copy(alpha = 0.6f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .clickable { menuOpen = true },
            )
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
            MenuItem(R.string.widget_add) {
                menuOpen = false
                onAdd()
            }
            MenuItem(R.string.widget_remove) {
                menuOpen = false
                onRemove()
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
private fun Dots(count: Int, current: Int) {
    val color = LocalContentColor.current
    val accent = LocalLook.current.accent ?: color
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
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
            .padding(horizontal = 24.dp, vertical = 8.dp)
            .border(1.dp, color, MaterialTheme.shapes.small)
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

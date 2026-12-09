package dev.controlcenter.launcher.widgets

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.controlcenter.launcher.R
import dev.controlcenter.launcher.scenes.Title
import dev.controlcenter.launcher.style.LocalLook
import dev.controlcenter.launcher.style.cased
import java.util.Locale

/**
 * From a stacked widget's long-press menu: the stack's widgets in swipe order, each with move
 * up and down. Every move is saved at once, so there's nothing to confirm.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StackEditor(
    ids: List<Int>,
    repository: WidgetRepository,
    onMove: (id: Int, delta: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val unavailable = stringResource(R.string.widget_unavailable)
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 16.dp)) {
            Title(stringResource(R.string.widget_stack_title))
            LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false)) {
                itemsIndexed(ids, key = { _, id -> id }) { index, id ->
                    val label = remember(id, repository.host.providersVersion) { repository.label(id) } ?: unavailable
                    StackRow(
                        position = index + 1,
                        label = label,
                        canMoveUp = index > 0,
                        canMoveDown = index < ids.lastIndex,
                        onMove = { onMove(id, it) },
                    )
                }
            }
        }
    }
}

@Composable
private fun StackRow(position: Int, label: String, canMoveUp: Boolean, canMoveDown: Boolean, onMove: (Int) -> Unit) {
    val letterSpacing = LocalLook.current.letterSpacing
    Row(
        Modifier.fillMaxWidth().padding(start = 24.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "%02d".format(Locale.ROOT, position),
            letterSpacing = letterSpacing,
            color = LocalContentColor.current.copy(alpha = 0.6f),
            modifier = Modifier.padding(end = 16.dp),
        )
        Text(
            text = cased(label),
            letterSpacing = letterSpacing,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        MoveButton("↑", stringResource(R.string.menu_move_up), canMoveUp) { onMove(-1) }
        MoveButton("↓", stringResource(R.string.menu_move_down), canMoveDown) { onMove(1) }
    }
}

@Composable
private fun MoveButton(glyph: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.semantics { contentDescription = description },
    ) {
        Text(glyph)
    }
}

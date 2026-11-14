package dev.controlcenter.launcher.news

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.controlcenter.launcher.R
import dev.controlcenter.launcher.style.LocalLook
import dev.controlcenter.launcher.style.cased

/** Bottom sheet with the feed list: tap a feed to move or remove it, type a URL to add one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedSettings(
    feeds: List<FeedRow>,
    onAdd: (String) -> Boolean,
    onRemove: (String) -> Unit,
    onMove: (String, Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = LocalLook.current.letterSpacing
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.navigationBarsPadding().imePadding()) {
            Text(
                text = cased(stringResource(R.string.news_feeds)),
                style = MaterialTheme.typography.titleMedium,
                letterSpacing = spacing,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
            LazyColumn(Modifier.weight(1f, fill = false)) {
                itemsIndexed(feeds, key = { _, feed -> feed.url }) { index, feed ->
                    FeedItemRow(
                        feed = feed,
                        canMoveUp = index > 0,
                        canMoveDown = index < feeds.lastIndex,
                        onMove = { delta -> onMove(feed.url, delta) },
                        onRemove = { onRemove(feed.url) },
                    )
                }
            }
            AddFeedField(onAdd)
        }
    }
}

@Composable
private fun FeedItemRow(
    feed: FeedRow,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit,
) {
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    val look = LocalLook.current
    val faded = LocalContentColor.current.copy(alpha = 0.6f)
    Box {
        Column(
            Modifier
                .fillMaxWidth()
                .clickable { menuOpen = true }
                .padding(horizontal = 24.dp, vertical = 10.dp),
        ) {
            Text(cased(feed.title), letterSpacing = look.letterSpacing, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = if (feed.failed) stringResource(R.string.news_feed_failed, feed.url) else feed.url,
                style = MaterialTheme.typography.bodySmall,
                color = if (feed.failed) MaterialTheme.colorScheme.error else faded,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            if (canMoveUp) {
                MenuItem(R.string.menu_move_up) {
                    menuOpen = false
                    onMove(-1)
                }
            }
            if (canMoveDown) {
                MenuItem(R.string.menu_move_down) {
                    menuOpen = false
                    onMove(1)
                }
            }
            MenuItem(R.string.news_feed_remove) {
                menuOpen = false
                onRemove()
            }
        }
    }
}

@Composable
private fun AddFeedField(onAdd: (String) -> Boolean) {
    var text by rememberSaveable { mutableStateOf("") }
    var invalid by rememberSaveable { mutableStateOf(false) }
    val spacing = LocalLook.current.letterSpacing
    val submit = {
        if (onAdd(text)) {
            text = ""
            invalid = false
        } else {
            invalid = true
        }
    }
    Row(
        Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 8.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = {
                text = it
                invalid = false
            },
            singleLine = true,
            isError = invalid,
            label = { Text(cased(stringResource(R.string.news_feed_url)), letterSpacing = spacing) },
            supportingText = if (invalid) {
                { Text(stringResource(R.string.news_feed_invalid)) }
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = submit, enabled = text.isNotBlank()) {
            Text(cased(stringResource(R.string.news_feed_add)), letterSpacing = spacing)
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

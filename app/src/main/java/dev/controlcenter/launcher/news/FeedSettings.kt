package dev.controlcenter.launcher.news

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.controlcenter.launcher.R
import dev.controlcenter.launcher.style.LocalLook
import dev.controlcenter.launcher.style.cased

/**
 * Bottom sheet with the feeds: those switched on first (tap one to move or remove it), then the
 * ones switched off, by category. The switch on each row turns a feed on or off; a URL field adds one.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedSettings(
    feeds: List<FeedRow>,
    onAdd: (String) -> Boolean,
    onRemove: (String) -> Unit,
    onMove: (String, Int) -> Unit,
    onEnabled: (String, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = LocalLook.current.letterSpacing
    val on = remember(feeds) { feeds.filter { it.enabled } }
    val offByCategory = remember(feeds) {
        feeds.filter { !it.enabled }.groupBy { it.category }.toSortedMap().toList()
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.navigationBarsPadding().imePadding()) {
            Text(
                text = cased(stringResource(R.string.news_feeds)),
                style = MaterialTheme.typography.titleMedium,
                letterSpacing = spacing,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
            LazyColumn(Modifier.weight(1f, fill = false)) {
                if (on.isNotEmpty()) {
                    header("header-on", R.string.news_feeds_on)
                    itemsIndexed(on, key = { _, feed -> feed.url }) { index, feed ->
                        FeedItemRow(
                            feed = feed,
                            canMoveUp = index > 0,
                            canMoveDown = index < on.lastIndex,
                            onMove = { delta -> onMove(feed.url, delta) },
                            onRemove = { onRemove(feed.url) },
                            onEnabled = { onEnabled(feed.url, it) },
                        )
                    }
                }
                for ((category, rows) in offByCategory) {
                    header("header-${category.name}", category.label)
                    itemsIndexed(rows, key = { _, feed -> feed.url }) { _, feed ->
                        FeedItemRow(
                            feed = feed,
                            canMoveUp = false,
                            canMoveDown = false,
                            onMove = {},
                            onRemove = { onRemove(feed.url) },
                            onEnabled = { onEnabled(feed.url, it) },
                        )
                    }
                }
            }
            AddFeedField(onAdd)
        }
    }
}

private val FeedCategory.label: Int
    get() = when (this) {
        FeedCategory.Tech -> R.string.news_category_tech
        FeedCategory.Finance -> R.string.news_category_finance
        FeedCategory.World -> R.string.news_category_world
        FeedCategory.Science -> R.string.news_category_science
        FeedCategory.Other -> R.string.news_category_other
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
private fun FeedItemRow(
    feed: FeedRow,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit,
    onEnabled: (Boolean) -> Unit,
) {
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    val look = LocalLook.current
    val faded = LocalContentColor.current.copy(alpha = 0.6f)
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { menuOpen = true }
                .padding(start = 24.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(cased(feed.title), letterSpacing = look.letterSpacing, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = if (feed.failed) stringResource(R.string.news_feed_failed, feed.url) else feed.url,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (feed.failed) MaterialTheme.colorScheme.error else faded,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = feed.enabled,
                onCheckedChange = onEnabled,
                // The looks only swap the primary colour, so the default thumb (onPrimary) clashes with it.
                colors = SwitchDefaults.colors(checkedThumbColor = Color.White),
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

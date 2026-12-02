package dev.controlcenter.launcher.tags

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.controlcenter.launcher.R
import dev.controlcenter.launcher.scenes.CheckRow
import dev.controlcenter.launcher.scenes.NameField
import dev.controlcenter.launcher.scenes.Title

/** From an app's long-press menu: tick the tags it has, or add a new one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TagsSheet(
    appLabel: String,
    /** The app's own tags. */
    tags: List<String>,
    /** Every tag shown in the list, to pick from. */
    allTags: List<String>,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val has = tags.mapTo(HashSet(), AppTags::id)
    // Every tag seen while the sheet is open stays listed, even unticked from its last app, so a
    // slip can be undone. Only adds, so updating it while composing gives the same list every time.
    val seen = remember { LinkedHashMap<String, String>() }
    (allTags + tags).forEach { seen.putIfAbsent(AppTags.id(it), it) }
    val names = seen.values.toList()
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.navigationBarsPadding().imePadding()) {
            Title(appLabel)
            LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false)) {
                items(names, key = AppTags::id) { name ->
                    CheckRow(name, checked = AppTags.id(name) in has) { on ->
                        if (on) onAdd(name) else onRemove(name)
                    }
                }
            }
            NameField(
                label = stringResource(R.string.tags_new),
                button = stringResource(R.string.tags_add),
                onSubmit = onAdd,
            )
        }
    }
}

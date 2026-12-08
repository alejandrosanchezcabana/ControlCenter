package dev.controlcenter.launcher.widgets

import android.appwidget.AppWidgetProviderInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import dev.controlcenter.launcher.R
import dev.controlcenter.launcher.home.SearchField
import dev.controlcenter.launcher.style.LocalLook
import dev.controlcenter.launcher.style.cased

/** Bottom sheet listing installed widgets by app, with search; tapping one starts adding it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetPicker(
    loadOptions: () -> List<WidgetOption>,
    onPick: (AppWidgetProviderInfo) -> Unit,
    onDismiss: () -> Unit,
) {
    val options = remember { loadOptions() }
    val search = rememberTextFieldState()
    val query = search.text.toString()
    val byApp = remember(options, query) {
        WidgetSearch.filter(options, query, WidgetOption::appLabel, WidgetOption::label)
            .groupBy { it.appLabel }
            .toList()
    }
    val spacing = LocalLook.current.letterSpacing
    val focusManager = LocalFocusManager.current
    val listState = rememberLazyListState()
    // New results start from the top, not wherever the full list was scrolled to.
    // Saved, so a recreation with the same query keeps the restored scroll position.
    var scrolledFor by rememberSaveable { mutableStateOf(query) }
    LaunchedEffect(query) {
        if (query != scrolledFor) {
            scrolledFor = query
            listState.scrollToItem(0)
        }
    }
    // Open fully, so the search field stays above the keyboard.
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Text(
            text = cased(stringResource(R.string.widget_picker_title)),
            style = MaterialTheme.typography.titleMedium,
            letterSpacing = spacing,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )
        SearchField(
            state = search,
            onGo = { focusManager.clearFocus() },
            modifier = Modifier.padding(horizontal = 8.dp),
            imeAction = ImeAction.Search,
        )
        // Full height even with few results, so the sheet doesn't jump while typing.
        LazyColumn(Modifier.fillMaxSize().navigationBarsPadding(), state = listState) {
            if (byApp.isEmpty() && query.isNotBlank()) {
                item(key = "empty") {
                    Text(
                        text = cased(stringResource(R.string.widget_picker_no_match)),
                        letterSpacing = spacing,
                        color = LocalContentColor.current.copy(alpha = 0.6f),
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                    )
                }
            }
            byApp.forEach { (app, widgets) ->
                item(key = "app-$app") {
                    Text(
                        text = cased(app),
                        style = MaterialTheme.typography.labelLarge,
                        letterSpacing = spacing,
                        color = LocalContentColor.current.copy(alpha = 0.6f),
                        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 4.dp),
                    )
                }
                items(widgets, key = { "${it.info.provider.flattenToString()}/${it.info.profile.hashCode()}" }) { option ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onPick(option.info) }
                            .padding(horizontal = 24.dp, vertical = 10.dp),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(PREVIEW_HEIGHT)
                                .clip(WIDGET_SHAPE)
                                .background(LocalContentColor.current.copy(alpha = 0.06f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            WidgetPreview(option.info, Modifier.fillMaxSize().padding(8.dp))
                            // Previews can contain clickable views; this keeps the tap for the picker.
                            Box(Modifier.matchParentSize().clickable { onPick(option.info) })
                        }
                        Text(
                            text = cased(option.label) + sizeHint(option.info),
                            letterSpacing = spacing,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

private val PREVIEW_HEIGHT = 120.dp

/** "  4×2" from the widget's default cell size, when it declares one. */
private fun sizeHint(info: AppWidgetProviderInfo): String =
    if (info.targetCellWidth > 0 && info.targetCellHeight > 0) "  ${info.targetCellWidth}×${info.targetCellHeight}" else ""

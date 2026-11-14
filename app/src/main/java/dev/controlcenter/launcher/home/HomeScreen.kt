package dev.controlcenter.launcher.home

import android.Manifest
import android.appwidget.AppWidgetProviderInfo
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.controlcenter.launcher.R
import dev.controlcenter.launcher.apps.AppIndex
import dev.controlcenter.launcher.apps.AppInfo
import dev.controlcenter.launcher.apps.IconCache
import dev.controlcenter.launcher.clock.ClockHeader
import dev.controlcenter.launcher.clock.HeaderActions
import dev.controlcenter.launcher.clock.TickRule
import dev.controlcenter.launcher.style.LocalLook
import dev.controlcenter.launcher.style.LookTheme
import dev.controlcenter.launcher.style.cased
import dev.controlcenter.launcher.style.SearchStyle
import dev.controlcenter.launcher.style.StylePicker
import dev.controlcenter.launcher.widgets.WidgetPicker
import dev.controlcenter.launcher.widgets.AddTarget
import dev.controlcenter.launcher.widgets.WidgetPageStack
import dev.controlcenter.launcher.widgets.WidgetRow
import dev.controlcenter.launcher.widgets.WidgetsViewModel
import kotlinx.coroutines.launch

/**
 * Main page: favorites (default), all apps (via the A-Z rail) or search results,
 * with the search field at the bottom for one-handed use.
 */
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    widgets: WidgetsViewModel,
    isDefaultHome: Boolean,
    onSetDefaultHome: () -> Unit,
    onAddWidget: (AddTarget, AppWidgetProviderInfo) -> Unit,
    onWidgetSettings: (Int) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val weather by viewModel.weather.collectAsStateWithLifecycle()
    val loadedStyle by viewModel.style.collectAsStateWithLifecycle()
    val loadedLayout by widgets.layout.collectAsStateWithLifecycle()
    // Wallpaper only for the few milliseconds until the saved style and widgets are read.
    val style = loadedStyle ?: return
    val widgetLayout = loadedLayout ?: return
    val pagerState = rememberPagerState(initialPage = MAIN_PAGE) { PAGE_COUNT }
    val scope = rememberCoroutineScope()
    val look = style.look.look
    var stylePickerOpen by remember { mutableStateOf(false) }
    var railHoldsLayout by remember { mutableStateOf(false) }
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.onLocationPermissionResult(it)
    }
    val focusManager = LocalFocusManager.current
    // Computed here from the live query so results never lag the text field.
    val results = remember(state.apps, viewModel.query) {
        AppIndex.search(state.apps.orEmpty(), viewModel.query, AppInfo::label)
    }
    val allAppsListState = rememberLazyListState()

    LaunchedEffect(viewModel) {
        viewModel.resets.collect {
            stylePickerOpen = false
            widgets.closePicker()
            if (pagerState.currentPage != MAIN_PAGE) scope.launch { pagerState.animateScrollToPage(MAIN_PAGE) }
            focusManager.clearFocus()
            // Non-suspending: scrollToItem would wait for a list that isn't laid out yet.
            allAppsListState.requestScrollToItem(0)
        }
    }

    // A launcher never exits on Back; it steps back to Main, then to favorites.
    BackHandler {
        if (pagerState.currentPage != MAIN_PAGE) {
            scope.launch { pagerState.animateScrollToPage(MAIN_PAGE) }
            return@BackHandler
        }
        if (viewModel.query.isEmpty() && state.mode == HomeMode.Favorites) return@BackHandler
        if (viewModel.query.isNotEmpty()) focusManager.clearFocus()
        viewModel.back()
    }

    val actions = AppActions(
        onLaunch = viewModel::launch,
        onToggleFavorite = viewModel::toggleFavorite,
        onAppInfo = viewModel::openAppInfo,
        onUninstall = viewModel::uninstall,
    )

    LookTheme(look) {
        HorizontalPager(
            state = pagerState,
            // Neighbouring pages stay composed so their widgets don't rebuild on every swipe.
            beyondViewportPageCount = 1,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            when (page) {
                NEWS_PAGE -> NewsPage()
                WIDGETS_PAGE -> WidgetsPage(widgetLayout.page, widgets, onWidgetSettings)
                else ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .systemBarsPadding()
                        .imePadding(),
                ) {
                    if (!isDefaultHome) {
                        TextButton(onClick = onSetDefaultHome, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                            Text(cased(stringResource(R.string.set_default_home)), letterSpacing = look.letterSpacing)
                        }
                    }

                    // Resting state only: the all-apps list and search results get the full height.
                    // While a finger is on the rail the header stays, so the rail doesn't grow
                    // under the finger and land on another letter; it hides on release.
                    if ((state.mode == HomeMode.Favorites && viewModel.query.isEmpty()) || railHoldsLayout) {
                        ClockHeader(
                            style = style.clock,
                            weather = weather,
                            actions = HeaderActions(
                                onClock = viewModel::openClock,
                                onCalendar = viewModel::openCalendar,
                                onWeather = viewModel::openWeather,
                                onEnableWeather = { locationPermission.launch(Manifest.permission.ACCESS_COARSE_LOCATION) },
                                onLongPress = { stylePickerOpen = true },
                            ),
                        )
                        WidgetRow(
                            layout = widgetLayout,
                            repository = widgets.repository,
                            onAdd = widgets::openPicker,
                            onRemove = widgets::remove,
                            onMoveCell = widgets::moveCell,
                            onResize = widgets::setCellWidth,
                            onSettings = onWidgetSettings,
                            modifier = Modifier.fillMaxWidth().height(MAIN_ROW_HEIGHT),
                        )
                    }

                    Row(Modifier.weight(1f)) {
                        Box(Modifier.weight(1f).fillMaxSize()) {
                            when {
                                viewModel.query.isNotBlank() -> SearchResults(results, state, viewModel.icons, actions, viewModel::canUninstall)
                                state.mode == HomeMode.AllApps -> AllAppsList(state, viewModel.icons, actions, viewModel::canUninstall, allAppsListState)
                                else -> FavoritesList(
                                    state = state,
                                    icons = viewModel.icons,
                                    actions = AppActions(
                                        onLaunch = actions.onLaunch,
                                        onToggleFavorite = actions.onToggleFavorite,
                                        onAppInfo = actions.onAppInfo,
                                        onUninstall = actions.onUninstall,
                                        onMove = viewModel::moveFavorite,
                                    ),
                                    canUninstall = viewModel::canUninstall,
                                )
                            }
                        }
                        val available = remember(state.sections) { state.sections.map { it.first } }
                        AlphabetRail(
                            letters = AppIndex.RAIL,
                            available = available.toSet(),
                            onTouching = { touching ->
                                // Only hold a layout that has the header: from search or the
                                // list there is nothing to keep.
                                railHoldsLayout = touching && state.mode == HomeMode.Favorites && viewModel.query.isEmpty()
                            },
                            onLetter = { letter ->
                                val section = AppIndex.nearestSection(available, letter) ?: return@AlphabetRail
                                focusManager.clearFocus()
                                viewModel.onQueryChange("")
                                viewModel.showAllApps()
                                allAppsListState.requestScrollToItem(sectionStartIndex(state.sections, section))
                            },
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    }

                    SearchField(
                        query = viewModel.query,
                        onQueryChange = viewModel::onQueryChange,
                        onGo = { results.firstOrNull()?.let(viewModel::launch) },
                    )
                }
            }
        }

        if (stylePickerOpen) {
            StylePicker(
                settings = style,
                onClock = viewModel::setClockStyle,
                onLook = viewModel::setLookStyle,
                onDismiss = { stylePickerOpen = false },
            )
        }
        widgets.pickerFor?.let { target ->
            WidgetPicker(
                loadOptions = widgets::options,
                onPick = { info -> onAddWidget(target, info) },
                onDismiss = widgets::closePicker,
            )
        }
    }
}

@Composable
private fun NewsPage() {
    val look = LocalLook.current
    Column(
        Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(24.dp),
    ) {
        Text(cased(stringResource(R.string.news_title)), fontSize = 28.sp, letterSpacing = look.letterSpacing)
        Text(
            text = cased(stringResource(R.string.news_coming)),
            color = LocalContentColor.current.copy(alpha = 0.6f),
            letterSpacing = look.letterSpacing,
        )
    }
}

@Composable
private fun WidgetsPage(ids: List<Int>, widgets: WidgetsViewModel, onSettings: (Int) -> Unit) {
    WidgetPageStack(
        ids = ids,
        repository = widgets.repository,
        onAdd = widgets::openPicker,
        onRemove = widgets::remove,
        onSettings = onSettings,
        // Fills the page down to the bottom edge: there's no dock.
        modifier = Modifier.fillMaxSize().systemBarsPadding(),
    )
}

private const val NEWS_PAGE = 0
private const val MAIN_PAGE = 1
private const val WIDGETS_PAGE = 2
private const val PAGE_COUNT = 3
private val MAIN_ROW_HEIGHT = 168.dp

/** Index of [letter]'s header in [AllAppsList]: each section is one header plus its apps. */
private fun sectionStartIndex(sections: List<Pair<Char, List<AppInfo>>>, letter: Char): Int {
    var index = 0
    for ((sectionLetter, apps) in sections) {
        if (sectionLetter == letter) return index
        index += 1 + apps.size
    }
    return 0
}

@Composable
private fun FavoritesList(
    state: HomeState,
    icons: IconCache,
    actions: AppActions,
    canUninstall: (AppInfo) -> Boolean,
) {
    if (state.apps != null && state.favorites.isEmpty()) {
        Hint(stringResource(R.string.favorites_empty))
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Bottom,
    ) {
        items(state.favorites, key = { it.key }) { app ->
            AppRow(
                app, icons,
                isFavorite = true,
                actions = actions,
                fontSize = LocalLook.current.favoriteSize,
                canUninstall = canUninstall(app),
            )
        }
    }
}

@Composable
private fun AllAppsList(
    state: HomeState,
    icons: IconCache,
    actions: AppActions,
    canUninstall: (AppInfo) -> Boolean,
    listState: LazyListState,
) {
    LazyColumn(modifier = Modifier.fillMaxSize(), state = listState) {
        state.sections.forEach { (letter, apps) ->
            item(key = "header-$letter") {
                SectionHeader(letter)
            }
            items(apps, key = { it.key }) { app ->
                AppRow(
                    app, icons,
                    isFavorite = app.key in state.favoriteKeys,
                    actions = actions,
                    fontSize = LocalLook.current.listSize,
                    canUninstall = canUninstall(app),
                )
            }
        }
    }
}

@Composable
private fun SearchResults(
    results: List<AppInfo>,
    state: HomeState,
    icons: IconCache,
    actions: AppActions,
    canUninstall: (AppInfo) -> Boolean,
) {
    if (results.isEmpty()) {
        Hint(stringResource(R.string.no_results))
        return
    }
    // Best match sits at the bottom, next to the search field.
    LazyColumn(modifier = Modifier.fillMaxSize(), reverseLayout = true) {
        items(results, key = { it.key }) { app ->
            AppRow(
                app, icons,
                isFavorite = app.key in state.favoriteKeys,
                actions = actions,
                fontSize = LocalLook.current.favoriteSize,
                canUninstall = canUninstall(app),
            )
        }
    }
}

@Composable
private fun SectionHeader(letter: Char) {
    val look = LocalLook.current
    val color = LocalContentColor.current.copy(alpha = 0.6f)
    Row(
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = letter.toString(), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = color)
        if (look.rules) {
            Spacer(Modifier.width(12.dp))
            TickRule(Modifier.weight(1f), color = color.copy(alpha = 0.3f))
        }
    }
}

@Composable
private fun Hint(text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.BottomCenter) {
        Text(
            text = cased(text),
            textAlign = TextAlign.Center,
            letterSpacing = LocalLook.current.letterSpacing,
            color = LocalContentColor.current.copy(alpha = 0.7f),
        )
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit, onGo: () -> Unit) {
    val color = LocalContentColor.current
    val look = LocalLook.current
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        textStyle = TextStyle(color = color, fontSize = 18.sp, fontFamily = look.fontFamily),
        cursorBrush = SolidColor(color),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { onGo() }),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        decorationBox = { inner ->
            val shape = Modifier
                .fillMaxWidth()
                .let {
                    when (look.search) {
                        SearchStyle.Pill -> it.background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
                        SearchStyle.Line, SearchStyle.Ticks -> it.drawBehind {
                            val stroke = 1.dp.toPx()
                            val y = size.height - stroke
                            val lineColor = color.copy(alpha = 0.5f)
                            drawLine(lineColor, Offset(0f, y), Offset(size.width, y), stroke)
                            if (look.search == SearchStyle.Ticks) {
                                val tick = 6.dp.toPx()
                                drawLine(lineColor, Offset(stroke / 2, y - tick), Offset(stroke / 2, y), stroke)
                                drawLine(lineColor, Offset(size.width - stroke / 2, y - tick), Offset(size.width - stroke / 2, y), stroke)
                            }
                        }
                    }
                }
                .padding(horizontal = 20.dp, vertical = 14.dp)
            Box(modifier = shape) {
                if (query.isEmpty()) {
                    val hint = stringResource(R.string.search_hint)
                    Text(
                        text = cased(hint),
                        color = color.copy(alpha = 0.6f),
                        fontSize = 18.sp,
                        letterSpacing = look.letterSpacing,
                    )
                }
                inner()
            }
        },
    )
}

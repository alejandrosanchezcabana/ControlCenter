package app.threefoldlauncher.home

import android.Manifest
import android.appwidget.AppWidgetProviderInfo
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.threefoldlauncher.R
import app.threefoldlauncher.apps.AppIndex
import app.threefoldlauncher.apps.AppInfo
import app.threefoldlauncher.apps.IconCache
import app.threefoldlauncher.clock.ClockHeader
import app.threefoldlauncher.clock.HeaderActions
import app.threefoldlauncher.clock.TickRule
import app.threefoldlauncher.favorites.FavoritesOrder
import app.threefoldlauncher.news.NewsPage
import app.threefoldlauncher.news.NewsViewModel
import app.threefoldlauncher.style.LocalLook
import app.threefoldlauncher.style.LookTheme
import app.threefoldlauncher.media.NowPlayingStrip
import app.threefoldlauncher.style.StylePicker
import app.threefoldlauncher.about.AboutSheet
import app.threefoldlauncher.scenes.FavoritesSheet
import app.threefoldlauncher.scenes.PlaceActions
import app.threefoldlauncher.scenes.SceneActions
import app.threefoldlauncher.scenes.SceneSwitcher
import app.threefoldlauncher.scenes.ScenesSettings
import app.threefoldlauncher.style.cased
import app.threefoldlauncher.tags.AppTags
import app.threefoldlauncher.tags.TagsSheet
import app.threefoldlauncher.ui.TestTags
import app.threefoldlauncher.wallpaper.FreeBand
import app.threefoldlauncher.wallpaper.SendFreeBand
import app.threefoldlauncher.wallpaper.WallpaperActions
import app.threefoldlauncher.wallpaper.WallpaperBlur
import app.threefoldlauncher.widgets.AddTarget
import app.threefoldlauncher.widgets.StackEditor
import app.threefoldlauncher.widgets.WidgetPageStack
import app.threefoldlauncher.widgets.WidgetPicker
import app.threefoldlauncher.widgets.WidgetRow
import app.threefoldlauncher.ui.theme.HeaderPlate
import app.threefoldlauncher.ui.theme.Inked
import app.threefoldlauncher.widgets.WidgetsViewModel
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Main page: favorites (default), all apps (via the A-Z rail) or search results,
 * with the search field at the bottom for one-handed use.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    widgets: WidgetsViewModel,
    news: NewsViewModel,
    isDefaultHome: Boolean,
    onSetDefaultHome: () -> Unit,
    onHomeSettings: () -> Unit,
    onAddWidget: (AddTarget, AppWidgetProviderInfo) -> Unit,
    onWidgetSettings: (Int) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val weather by viewModel.weather.collectAsStateWithLifecycle()
    val nowPlaying by viewModel.nowPlaying.collectAsStateWithLifecycle()
    val loadedStyle by viewModel.style.collectAsStateWithLifecycle()
    val loadedLayout by widgets.layout.collectAsStateWithLifecycle()
    // Wallpaper only for the few milliseconds until the saved style and widgets are read.
    val style = loadedStyle ?: return
    val widgetLayout = loadedLayout ?: return
    val pageCount = FIXED_PAGES + widgetLayout.extraPages.size
    val pagerState = rememberPagerState(initialPage = MAIN_PAGE) { pageCount }
    val defaultPageConnection = PagerDefaults.pageNestedScrollConnection(pagerState, Orientation.Horizontal)
    val minFlingVelocity = with(LocalDensity.current) { MIN_FLING_VELOCITY.toPx() }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val pageConnection = remember(pagerState, defaultPageConnection, minFlingVelocity, rtl) {
        ChildFlingSettlesPage(pagerState, defaultPageConnection, minFlingVelocity, rtl)
    }
    // The indicator only appears once pages were added; every page then leaves room for it.
    val showIndicator = pageCount > FIXED_PAGES
    val indicatorSpace = if (showIndicator) INDICATOR_SPACE else 0.dp
    // A page just added is shown right away.
    var knownPages by remember { mutableIntStateOf(pageCount) }
    LaunchedEffect(pageCount) {
        if (pageCount > knownPages) pagerState.animateScrollToPage(pageCount - 1)
        knownPages = pageCount
    }
    val scope = rememberCoroutineScope()
    val look = style.look.look.copy(icons = style.icons)
    // Saveable, so the sheet (and a photo picker started from it) survives activity recreation.
    var stylePickerOpen by rememberSaveable { mutableStateOf(false) }
    // The app whose Favorites… sheet is open, by key.
    var favoritesFor by rememberSaveable { mutableStateOf<String?>(null) }
    // The app whose Tags… sheet is open, by key.
    var tagsFor by rememberSaveable { mutableStateOf<String?>(null) }
    var sceneSwitcherOpen by rememberSaveable { mutableStateOf(false) }
    var scenesOpen by rememberSaveable { mutableStateOf(false) }
    var aboutOpen by rememberSaveable { mutableStateOf(false) }
    var railHoldsLayout by remember { mutableStateOf(false) }
    // Where the main page's free band is, in window pixels, for the live wallpaper (#203).
    var widgetsBottom by remember { mutableFloatStateOf(0f) }
    var favoritesTop by remember { mutableFloatStateOf(0f) }
    var columnLeft by remember { mutableFloatStateOf(0f) }
    var columnRight by remember { mutableFloatStateOf(0f) }
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.onLocationPermissionResult(it)
    }
    val focusManager = LocalFocusManager.current
    // Computed here from the live query so results never lag the text field.
    // Apps first, so at the same rank Go launches an app rather than opening a tag.
    val searchable = remember(state.tags, state.apps) { state.apps.orEmpty().map(ListEntry::App) + state.tags }
    val results = remember(searchable, state.appTags, viewModel.query) {
        AppIndex.search(
            items = searchable,
            query = viewModel.query,
            aliases = { entry -> (entry as? ListEntry.App)?.let { state.appTags[it.app.key] }.orEmpty() },
            label = ListEntry::label,
        )
    }
    val openTag = viewModel.openTag?.let { id -> state.tags.firstOrNull { it.id == id } }
    // A tag that's gone (removed from its last app, or its apps uninstalled) closes.
    LaunchedEffect(viewModel.openTag, openTag, state.apps) {
        if (viewModel.openTag != null && openTag == null && state.apps != null) viewModel.closeTag()
    }
    val onOpenTag = { tag: ListEntry.Tag ->
        focusManager.clearFocus()
        viewModel.showTag(tag)
    }
    val allAppsListState = rememberLazyListState()

    LaunchedEffect(viewModel) {
        viewModel.resets.collect {
            stylePickerOpen = false
            favoritesFor = null
            tagsFor = null
            sceneSwitcherOpen = false
            scenesOpen = false
            aboutOpen = false
            widgets.closePicker()
            widgets.closeStackEditor()
            news.closeSettings()
            if (pagerState.currentPage != MAIN_PAGE) scope.launch { pagerState.animateScrollToPage(MAIN_PAGE) }
            focusManager.clearFocus()
            // Non-suspending: scrollToItem would wait for a list that isn't laid out yet.
            allAppsListState.requestScrollToItem(0)
        }
    }

    // Opening News refreshes it when the cache is more than a few minutes old.
    LaunchedEffect(pagerState.currentPage) {
        if (pagerState.currentPage == NEWS_PAGE) news.refresh(force = false)
    }

    // A launcher never exits on Back; it steps back to Main, then to favorites.
    BackHandler {
        if (pagerState.currentPage != MAIN_PAGE) {
            scope.launch { pagerState.animateScrollToPage(MAIN_PAGE) }
            return@BackHandler
        }
        if (viewModel.openTag == null && viewModel.query.isEmpty() && state.mode == HomeMode.Favorites) return@BackHandler
        if (viewModel.query.isNotEmpty()) focusManager.clearFocus()
        viewModel.back()
    }

    val actions = AppActions(
        onLaunch = viewModel::launch,
        onFavorites = { favoritesFor = it.key },
        onTags = { tagsFor = it.key },
        onAppInfo = viewModel::openAppInfo,
        onUninstall = viewModel::uninstall,
        shortcuts = viewModel::shortcuts,
        onShortcut = viewModel::launchShortcut,
        onOpenTag = { name -> state.tags.firstOrNull { it.id == AppTags.id(name) }?.let(onOpenTag) },
    )

    SendFreeBand {
        FreeBand.forHome(
            scrolling = pagerState.isScrollInProgress,
            loading = state.apps == null,
            onMainPage = pagerState.settledPage == MAIN_PAGE,
            resting = state.mode == HomeMode.Favorites && viewModel.query.isEmpty() && viewModel.openTag == null,
            widgetsBottom = widgetsBottom,
            favoritesTop = favoritesTop,
            left = columnLeft,
            right = columnRight,
        )
    }

    LookTheme(look) {
        Box(Modifier.fillMaxSize()) {
            // Headlines are hard to read over a busy wallpaper, so News softens it as it swipes in.
            WallpaperBlur(amount = {
                val position = pagerState.currentPage + pagerState.currentPageOffsetFraction
                1f - abs(position - NEWS_PAGE)
            })
            HorizontalPager(
                state = pagerState,
                // Neighbouring pages stay composed so their widgets don't rebuild on every swipe.
                beyondViewportPageCount = 1,
                // Stable keys, so a page's remembered state (its stack position) stays with it when an
                // added page before it is removed. An empty added page has no state to keep.
                key = { page ->
                    when {
                        page < FIXED_PAGES -> "fixed:$page"
                        // The smallest id, so reordering the page's stack keeps its key.
                        else -> widgetLayout.extraPages.getOrNull(page - FIXED_PAGES)?.minOrNull()?.let { "page:$it" }
                            ?: "empty:$page"
                    }
                },
                pageNestedScrollConnection = pageConnection,
                modifier = Modifier.fillMaxSize().testTag(TestTags.HOME_PAGER),
            ) { page ->
                when (page) {
                    NEWS_PAGE -> Box(Modifier.padding(bottom = indicatorSpace)) { NewsPage(news, onScreen = pagerState.settledPage == NEWS_PAGE) }
                    WIDGETS_PAGE -> WidgetsPage(
                        ids = widgetLayout.page,
                        target = AddTarget.Page,
                        widgets = widgets,
                        onSettings = onWidgetSettings,
                        onRemovePage = null,
                        bottomSpace = indicatorSpace,
                    )
                    in FIXED_PAGES until pageCount -> {
                        val index = page - FIXED_PAGES
                        WidgetsPage(
                            ids = widgetLayout.extraPages[index],
                            target = AddTarget.ExtraPage(index),
                            widgets = widgets,
                            onSettings = onWidgetSettings,
                            onRemovePage = { widgets.removeEmptyPage(index, widgetLayout.extraPages.size) },
                            bottomSpace = indicatorSpace,
                        )
                    }
                    else ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .systemBarsPadding()
                            // The keyboard covers the indicator, so its room isn't needed above the keyboard.
                            .padding(bottom = if (WindowInsets.isImeVisible) 0.dp else indicatorSpace)
                            .imePadding(),
                    ) {
                        if (!isDefaultHome) {
                            Inked(Modifier.align(Alignment.CenterHorizontally)) {
                                TextButton(onClick = onSetDefaultHome) {
                                    Text(cased(stringResource(R.string.set_default_home)), letterSpacing = look.letterSpacing)
                                }
                            }
                        }

                        // Resting state only: the all-apps list and search results get the full height.
                        // While a finger is on the rail the header stays, so the rail doesn't grow
                        // under the finger and land on another letter; it hides on release.
                        if ((state.mode == HomeMode.Favorites && viewModel.query.isEmpty() && viewModel.openTag == null) || railHoldsLayout) {
                            Inked {
                                HeaderPlate {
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
                                }
                            }
                            // Fades and folds away instead of popping, showing the last track while it goes.
                            var lastPlaying by remember { mutableStateOf(nowPlaying) }
                            nowPlaying?.let { lastPlaying = it }
                            AnimatedVisibility(
                                visible = nowPlaying != null,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically(),
                            ) {
                                lastPlaying?.let { Inked { NowPlayingStrip(it, viewModel.mediaActions, Modifier.padding(bottom = 4.dp)) } }
                            }
                            WidgetRow(
                                layout = widgetLayout,
                                repository = widgets.repository,
                                onAdd = widgets::openPicker,
                                onRemove = widgets::remove,
                                onMoveCell = widgets::moveCell,
                                onResize = widgets::setCellWidth,
                                onHeight = widgets::setRowHeight,
                                onSettings = onWidgetSettings,
                                onEditStack = widgets::openStackEditor,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(widgetLayout.height.dp.dp)
                                    .onGloballyPositioned { widgetsBottom = it.boundsInWindow().bottom },
                            )
                        }

                        Row(Modifier.weight(1f)) {
                            Box(
                                Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    // Beside the rail, whichever side it's on.
                                    .onGloballyPositioned { box ->
                                        box.boundsInWindow().let {
                                            columnLeft = it.left
                                            columnRight = it.right
                                        }
                                    },
                            ) {
                                when {
                                    openTag != null -> TagApps(openTag, state.appTags, viewModel.icons, actions, viewModel::canUninstall)
                                    viewModel.query.isNotBlank() -> SearchResults(
                                        results, viewModel.query, state.appTags, viewModel.icons, actions, viewModel::canUninstall,
                                        onOpenTag, viewModel::deleteTag, viewModel::searchWeb,
                                    )
                                    state.mode == HomeMode.AllApps -> AllAppsList(state, viewModel.icons, actions, viewModel::canUninstall, allAppsListState, onOpenTag, viewModel::deleteTag)
                                    else -> FavoritesList(
                                        state = state,
                                        icons = viewModel.icons,
                                        actions = AppActions(
                                            onLaunch = actions.onLaunch,
                                            onFavorites = actions.onFavorites,
                                            onTags = actions.onTags,
                                            onAppInfo = actions.onAppInfo,
                                            onUninstall = actions.onUninstall,
                                            shortcuts = actions.shortcuts,
                                            onShortcut = actions.onShortcut,
                                            onMove = viewModel::moveFavorite,
                                        ),
                                        canUninstall = viewModel::canUninstall,
                                        onSceneLine = { sceneSwitcherOpen = true },
                                        onTop = { favoritesTop = it },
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
                                    railHoldsLayout = touching && state.mode == HomeMode.Favorites && viewModel.query.isEmpty() &&
                                        viewModel.openTag == null
                                },
                                onLetter = { letter ->
                                    val section = AppIndex.nearestSection(available, letter) ?: return@AlphabetRail
                                    focusManager.clearFocus()
                                    viewModel.clearSearch()
                                    viewModel.closeTag()
                                    viewModel.showAllApps()
                                    allAppsListState.requestScrollToItem(sectionStartIndex(state, section))
                                },
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        }

                        Inked {
                            SearchField(
                                state = viewModel.search,
                                onGo = {
                                    when (val first = results.firstOrNull()) {
                                        is ListEntry.App -> viewModel.launch(first.app)
                                        is ListEntry.Tag -> onOpenTag(first)
                                        // Nothing on the phone matches: take it to the web.
                                        null -> viewModel.searchWeb()
                                    }
                                },
                            )
                        }
                    }
                }
            }

            if (stylePickerOpen) {
                StylePicker(
                    settings = style,
                    onClock = viewModel::setClockStyle,
                    onLook = viewModel::setLookStyle,
                    onIcons = viewModel::setIconStyle,
                    dotsOn = viewModel.dotsAllowed,
                    onDots = viewModel::openDotsAccess,
                    wallpapers = remember(viewModel) {
                        WallpaperActions(
                            thumbnail = viewModel::wallpaperThumbnail,
                            screenAspect = viewModel.wallpaperAspect,
                            onDesign = viewModel::setWallpaper,
                            onFollowTheme = viewModel::followTheme,
                            onPhoto = viewModel::setWallpaper,
                            onMore = viewModel::openWallpaperPicker,
                        )
                    },
                    onScenes = {
                        stylePickerOpen = false
                        scenesOpen = true
                    },
                    onAbout = {
                        stylePickerOpen = false
                        aboutOpen = true
                    },
                    onDismiss = { stylePickerOpen = false },
                )
            }
            if (aboutOpen) {
                val newsLoadedAt by news.lastLoaded.collectAsStateWithLifecycle()
                val weatherLoadedAt by viewModel.weatherLoadedAt.collectAsStateWithLifecycle()
                AboutSheet(
                    newsLoadedAt = newsLoadedAt,
                    weatherLoadedAt = weatherLoadedAt,
                    isDefaultHome = isDefaultHome,
                    onSetDefaultHome = onSetDefaultHome,
                    onHomeSettings = onHomeSettings,
                    onDismiss = { aboutOpen = false },
                )
            }
            val sceneActions = remember(viewModel) {
                SceneActions(
                    setAlways = viewModel::setAlways,
                    setInScene = viewModel::setInScene,
                    addScene = viewModel::addScene,
                    renameScene = viewModel::renameScene,
                    deleteScene = viewModel::deleteScene,
                    setTimes = viewModel::setTimes,
                    setAndroidAuto = viewModel::setAndroidAuto,
                    setPlaces = viewModel::setPlaces,
                    setPaused = viewModel::setPaused,
                    places = PlaceActions(
                        hasPrecise = viewModel::hasPreciseLocation,
                        onPermissionResult = viewModel::onPlacePermissionResult,
                        currentFix = viewModel::currentFix,
                        locationOn = viewModel::locationOn,
                    ),
                    moveGroup = viewModel::moveGroup,
                    moveInGroup = viewModel::moveInGroup,
                    pick = viewModel::pickScene,
                )
            }
            favoritesFor?.let { key ->
                val app = state.apps?.firstOrNull { it.key == key }
                if (app == null) {
                    // Uninstalled while its sheet was open, or still loading after a restart.
                    if (state.apps != null) favoritesFor = null
                } else {
                    FavoritesSheet(
                        appKey = key,
                        appLabel = app.label,
                        config = state.scenes,
                        actions = sceneActions,
                        onDismiss = { favoritesFor = null },
                    )
                }
            }
            tagsFor?.let { key ->
                val app = state.apps?.firstOrNull { it.key == key }
                if (app == null) {
                    // Uninstalled while its sheet was open, or still loading after a restart.
                    if (state.apps != null) tagsFor = null
                } else {
                    TagsSheet(
                        appLabel = app.label,
                        tags = state.appTags[key].orEmpty(),
                        allTags = remember(state.tags) { state.tags.map { it.name }.sortedWith(String.CASE_INSENSITIVE_ORDER) },
                        onAdd = { viewModel.addTag(app, it) },
                        onRemove = { viewModel.removeTag(app, it) },
                        onDismiss = { tagsFor = null },
                    )
                }
            }
            if (sceneSwitcherOpen) {
                SceneSwitcher(
                    config = state.scenes,
                    overrideId = state.overrideId,
                    onPick = {
                        sceneSwitcherOpen = false
                        viewModel.pickScene(it)
                    },
                    onEdit = {
                        sceneSwitcherOpen = false
                        scenesOpen = true
                    },
                    onDismiss = { sceneSwitcherOpen = false },
                )
            }
            if (scenesOpen) {
                ScenesSettings(
                    config = state.scenes,
                    states = state.sceneStates,
                    today = state.today,
                    labels = remember(state.apps) { state.apps.orEmpty().associate { it.key to it.label } },
                    actions = sceneActions,
                    onDismiss = { scenesOpen = false },
                )
            }
            widgets.editingStack?.let { anchor ->
                val stack = widgetLayout.stackOf(anchor)
                if (stack == null || stack.size < 2) {
                    // Removed, or down to one widget, while the editor was open: nothing left to order.
                    SideEffect { widgets.closeStackEditor() }
                } else {
                    StackEditor(
                        ids = stack,
                        repository = widgets.repository,
                        onMove = widgets::moveInStack,
                        onDismiss = widgets::closeStackEditor,
                    )
                }
            }
            widgets.pickerFor?.let { target ->
                WidgetPicker(
                    loadOptions = widgets::options,
                    onPick = { info -> onAddWidget(target, info) },
                    onDismiss = widgets::closePicker,
                )
            }
            if (showIndicator) {
                PageIndicator(
                    count = pageCount,
                    current = pagerState.currentPage,
                    modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun WidgetsPage(
    ids: List<Int>,
    target: AddTarget,
    widgets: WidgetsViewModel,
    onSettings: (Int) -> Unit,
    onRemovePage: (() -> Unit)?,
    bottomSpace: Dp,
) {
    WidgetPageStack(
        ids = ids,
        target = target,
        repository = widgets.repository,
        onAdd = widgets::openPicker,
        onRemove = widgets::remove,
        onSettings = onSettings,
        onEditStack = widgets::openStackEditor,
        onAddPage = widgets::addPage,
        onRemovePage = onRemovePage,
        // Fills the page down to the bottom edge (no dock), less the page indicator's room.
        modifier = Modifier.fillMaxSize().systemBarsPadding().padding(bottom = bottomSpace),
    )
}

/** Dots for the pages, the current one in the accent colour. Shown only with more than the three fixed pages. */
@Composable
private fun PageIndicator(count: Int, current: Int, modifier: Modifier = Modifier) {
    val idle = LocalContentColor.current.copy(alpha = 0.35f)
    val accent = MaterialTheme.colorScheme.primary
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(count) { page ->
            Box(Modifier.size(5.dp).background(if (page == current) accent else idle, CircleShape))
        }
    }
}

private const val NEWS_PAGE = 0
private const val MAIN_PAGE = 1
private const val WIDGETS_PAGE = 2

/** News, Main and Widgets; added pages follow. */
private const val FIXED_PAGES = 3

/** Room each page leaves at the bottom for the page indicator: the 5dp dots and some air. */
private val INDICATOR_SPACE = 16.dp

/** Per second: a release this fast counts as a flick. Matches Compose's pager default. */
private val MIN_FLING_VELOCITY = 400.dp

/**
 * Index of [letter]'s header in [AllAppsList]: the tags section (a header plus its tags, if any),
 * then each letter's header plus its apps. The first letter goes to the very top, tags included.
 */
private fun sectionStartIndex(state: HomeState, letter: Char): Int {
    if (state.sections.firstOrNull()?.first == letter) return 0
    var index = if (state.tags.isEmpty()) 0 else 1 + state.tags.size
    for ((sectionLetter, entries) in state.sections) {
        if (sectionLetter == letter) return index
        index += 1 + entries.size
    }
    return 0
}

@Composable
private fun FavoritesList(
    state: HomeState,
    icons: IconCache,
    actions: AppActions,
    canUninstall: (AppInfo) -> Boolean,
    onSceneLine: () -> Unit,
    /** Where the top row (or the empty hint) starts, in window pixels, as it moves. */
    onTop: (Float) -> Unit,
) {
    val line = state.sceneLine
    val currentOnTop by rememberUpdatedState(onTop)
    if (state.apps != null && state.favorites.isEmpty() && line == null) {
        Hint(stringResource(R.string.favorites_empty), Modifier.onGloballyPositioned { currentOnTop(it.boundsInWindow().top) })
        return
    }
    val listState = rememberLazyListState()
    var viewportTop by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(listState) {
        // Rows sit at the bottom, so the first one's offset is where the open space above them ends.
        snapshotFlow {
            val layout = listState.layoutInfo
            FreeBand.favoritesTop(viewportTop, layout.visibleItemsInfo.firstOrNull()?.offset, layout.viewportEndOffset)
        }.collect { currentOnTop(it) }
    }
    // Moves stay within a group, so Move up/down hide at each group's ends.
    val moves = remember(state.favorites, state.favoriteGroups) {
        FavoritesOrder.moves(state.favorites.map { it.key }, state.favoriteGroups)
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().onGloballyPositioned { viewportTop = it.positionInWindow().y },
        verticalArrangement = Arrangement.Bottom,
    ) {
        if (line != null) item(key = "scene-line") { Inked { SceneLineRow(line, onSceneLine) } }
        items(state.favorites, key = { it.key }) { app ->
            val move = moves[app.key]
            Inked {
                AppRow(
                    app, icons,
                    actions = actions,
                    fontSize = LocalLook.current.favoriteSize,
                    canUninstall = canUninstall(app),
                    canMoveUp = move?.up == true,
                    canMoveDown = move?.down == true,
                )
            }
        }
    }
}

/** The active scenes, or the one picked by hand; tap to switch. */
@Composable
private fun SceneLineRow(line: SceneLine, onClick: () -> Unit) {
    val names = line.names.ifEmpty { listOf(stringResource(R.string.scenes_always)) }.joinToString(" · ")
    val text = if (line.manual) stringResource(R.string.scenes_line_manual, names) else names
    Text(
        text = cased(text),
        style = MaterialTheme.typography.labelMedium,
        letterSpacing = LocalLook.current.letterSpacing,
        color = LocalContentColor.current.copy(alpha = 0.6f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 8.dp),
    )
}

@Composable
private fun AllAppsList(
    state: HomeState,
    icons: IconCache,
    actions: AppActions,
    canUninstall: (AppInfo) -> Boolean,
    listState: LazyListState,
    onOpenTag: (ListEntry.Tag) -> Unit,
    onDeleteTag: (ListEntry.Tag) -> Unit,
) {
    LazyColumn(modifier = Modifier.fillMaxSize(), state = listState) {
        if (state.tags.isNotEmpty()) {
            item(key = "header-tags") { SectionHeader(cased(stringResource(R.string.tags_title))) }
            items(state.tags, key = { it.key }) { tag ->
                Inked { TagRow(tag, LocalLook.current.listSize, onOpen = onOpenTag, onDelete = onDeleteTag) }
            }
        }
        state.sections.forEach { (letter, entries) ->
            item(key = "header-$letter") {
                SectionHeader(letter.toString())
            }
            items(entries, key = { it.key }) { entry ->
                EntryRow(entry, state.appTags, icons, actions, canUninstall, LocalLook.current.listSize, onOpenTag, onDeleteTag)
            }
        }
    }
}

@Composable
private fun EntryRow(
    entry: ListEntry,
    appTags: Map<String, List<String>>,
    icons: IconCache,
    actions: AppActions,
    canUninstall: (AppInfo) -> Boolean,
    fontSize: TextUnit,
    onOpenTag: (ListEntry.Tag) -> Unit,
    onDeleteTag: (ListEntry.Tag) -> Unit,
) = Inked {
    when (entry) {
        is ListEntry.App -> AppRow(
            entry.app, icons,
            actions = actions,
            fontSize = fontSize,
            canUninstall = canUninstall(entry.app),
            tags = AppTags.shown(appTags[entry.app.key].orEmpty()),
        )
        is ListEntry.Tag -> TagRow(entry, fontSize, onOpen = onOpenTag, onDelete = onDeleteTag)
    }
}

/** An open tag: its name, then its apps, each with its other tags. */
@Composable
private fun TagApps(
    tag: ListEntry.Tag,
    appTags: Map<String, List<String>>,
    icons: IconCache,
    actions: AppActions,
    canUninstall: (AppInfo) -> Boolean,
) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item(key = "header") { SectionHeader("# " + cased(tag.name)) }
        items(tag.apps, key = { it.key }) { app ->
            Inked {
                AppRow(
                    app, icons,
                    actions = actions,
                    fontSize = LocalLook.current.listSize,
                    canUninstall = canUninstall(app),
                    tags = AppTags.shown(appTags[app.key].orEmpty(), except = tag.name),
                )
            }
        }
    }
}

@Composable
private fun SearchResults(
    results: List<ListEntry>,
    query: String,
    appTags: Map<String, List<String>>,
    icons: IconCache,
    actions: AppActions,
    canUninstall: (AppInfo) -> Boolean,
    onOpenTag: (ListEntry.Tag) -> Unit,
    onDeleteTag: (ListEntry.Tag) -> Unit,
    onSearchWeb: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (results.isEmpty()) {
                Hint(stringResource(R.string.no_results))
            } else {
                // Best match sits at the bottom, next to the search field.
                LazyColumn(modifier = Modifier.fillMaxSize(), reverseLayout = true) {
                    items(results, key = { it.key }) { entry ->
                        EntryRow(entry, appTags, icons, actions, canUninstall, LocalLook.current.favoriteSize, onOpenTag, onDeleteTag)
                    }
                }
            }
        }
        // Apps come first; the web is one row below them, always in the same place.
        Inked { WebSearchRow(query.trim(), onSearchWeb) }
    }
}

@Composable
private fun SectionHeader(title: String) = Inked {
    val look = LocalLook.current
    val color = LocalContentColor.current.copy(alpha = 0.6f)
    Row(
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (look.rules) {
            Spacer(Modifier.width(12.dp))
            TickRule(Modifier.weight(1f), color = color.copy(alpha = 0.3f))
        }
    }
}

/** [modifier] goes on the text itself, so a caller can find where the text sits. */
@Composable
private fun Hint(text: String, modifier: Modifier = Modifier) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.BottomCenter) {
        // Inked around the text alone, so it takes the ink for where the text is, not the empty area above.
        Inked {
            Text(
                modifier = modifier,
                text = cased(text),
                textAlign = TextAlign.Center,
                letterSpacing = LocalLook.current.letterSpacing,
                color = LocalContentColor.current.copy(alpha = 0.7f),
            )
        }
    }
}

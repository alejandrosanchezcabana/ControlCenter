package dev.controlcenter.launcher.news

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import dev.controlcenter.launcher.R
import dev.controlcenter.launcher.style.LocalLook
import dev.controlcenter.launcher.style.cased
import kotlinx.coroutines.delay

/**
 * Left page: articles from every configured feed, newest first. Pull down to refresh. [onScreen] is
 * whether the pager has settled on this page; each visit starts at the top.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewsPage(viewModel: NewsViewModel, onScreen: Boolean) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val look = LocalLook.current
    // Ages tick once a minute while the page is shown.
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(60_000)
            value = System.currentTimeMillis()
        }
    }

    val listState = rememberLazyListState()
    // Back to the newest once the page is out of view, so the jump isn't seen.
    LaunchedEffect(onScreen) {
        if (!onScreen) listState.requestScrollToItem(0)
    }
    // A refresh puts new articles above the first one, and the list keeps the first one in place,
    // so they'd land out of view. If the list was at the top (or had nothing), stay at the top.
    // Checked by key: by the time this runs the list may have been laid out again, with the old
    // first article further down. Saveable like the list's position, so recreating the activity
    // (a theme switch) keeps both.
    val newest = state.articles?.firstOrNull()?.link
    var shownNewest by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(newest) {
        if (newest == shownNewest) return@LaunchedEffect
        val first = listState.layoutInfo.visibleItemsInfo.firstOrNull()
        val atTop = first == null || first.key == shownNewest && first.offset >= 0
        if (shownNewest == null || atTop) listState.requestScrollToItem(0)
        shownNewest = newest
    }

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                cased(stringResource(R.string.news_title)),
                fontSize = 28.sp,
                letterSpacing = look.letterSpacing,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = viewModel::openSettings) {
                Text(cased(stringResource(R.string.news_feeds)), letterSpacing = look.letterSpacing)
            }
        }

        PullToRefreshBox(
            isRefreshing = viewModel.refreshing,
            onRefresh = { viewModel.refresh(force = true) },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            val articles = state.articles
            when {
                articles == null -> Unit
                articles.isEmpty() -> EmptyHint(
                    if (state.feeds.none { it.enabled }) R.string.news_no_feeds else R.string.news_empty,
                )
                else -> LazyColumn(Modifier.fillMaxSize(), state = listState) {
                    items(articles, key = { it.link }) { article ->
                        ArticleRow(article, now, onClick = { viewModel.open(article) })
                    }
                }
            }
        }
    }

    if (viewModel.settingsOpen) {
        FeedSettings(
            feeds = state.feeds,
            onAdd = viewModel::add,
            onRemove = viewModel::remove,
            onMove = viewModel::move,
            onEnabled = viewModel::setEnabled,
            onDismiss = viewModel::closeSettings,
        )
    }
}

@Composable
private fun ArticleRow(article: Article, now: Long, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        ArticleText(article, now, Modifier.weight(1f))
        article.image?.let { Thumbnail(it) }
    }
}

/**
 * The article's preview picture; drops out (leaving a text-only row) if it can't be loaded. Failures
 * are remembered outside the row: Coil doesn't cache errors, so otherwise the row would retry and
 * jump every time it scrolled back into view. They expire, since many are passing (offline, timeout).
 */
@Composable
private fun Thumbnail(url: String) {
    val failedAt = failedThumbnails[url]
    if (failedAt != null && System.currentTimeMillis() - failedAt < THUMBNAIL_RETRY_MS) return
    AsyncImage(
        model = url,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        onError = { failedThumbnails[url] = System.currentTimeMillis() },
        modifier = Modifier
            .padding(start = 12.dp, top = 2.dp)
            .size(width = 128.dp, height = 96.dp)
            .clip(THUMBNAIL_SHAPE)
            .background(LocalContentColor.current.copy(alpha = 0.08f)),
    )
}

private val THUMBNAIL_SHAPE = RoundedCornerShape(12.dp)

/** When each thumbnail URL last failed to load, for this process. */
private val failedThumbnails = mutableStateMapOf<String, Long>()

private const val THUMBNAIL_RETRY_MS = 5 * 60_000L

@Composable
private fun ArticleText(article: Article, now: Long, modifier: Modifier = Modifier) {
    val look = LocalLook.current
    Column(modifier) {
        // Headlines are content, so they keep their own casing even in the Industrial look.
        Text(
            text = article.title,
            fontSize = 17.sp,
            fontWeight = look.labelWeight,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = cased(stringResource(R.string.news_meta, article.source, ageText(News.age(now, article.publishedAt)))),
            fontSize = 13.sp,
            letterSpacing = look.letterSpacing,
            color = LocalContentColor.current.copy(alpha = 0.6f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun ageText(age: Age): String = when (age.unit) {
    AgeUnit.Now -> stringResource(R.string.news_age_now)
    AgeUnit.Minutes -> stringResource(R.string.news_age_minutes, age.value)
    AgeUnit.Hours -> stringResource(R.string.news_age_hours, age.value)
    AgeUnit.Days -> stringResource(R.string.news_age_days, age.value)
    AgeUnit.Weeks -> stringResource(R.string.news_age_weeks, age.value)
}

/** Scrollable so pull to refresh still works on an empty page. */
@Composable
private fun EmptyHint(text: Int) {
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = cased(stringResource(text)),
                    textAlign = TextAlign.Center,
                    letterSpacing = LocalLook.current.letterSpacing,
                    color = LocalContentColor.current.copy(alpha = 0.7f),
                )
            }
        }
    }
}

package dev.controlcenter.launcher.news

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Intent
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A configured feed as the settings sheet shows it. */
data class FeedRow(
    val url: String,
    val title: String,
    val failed: Boolean,
    val enabled: Boolean,
    val category: FeedCategory,
)

data class NewsState(
    /** Null until the cache has been read. */
    val articles: List<Article>? = null,
    val feeds: List<FeedRow> = emptyList(),
)

class NewsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = NewsRepository.get(application)

    val state: StateFlow<NewsState> =
        combine(repository.feeds, repository.snapshots) { feeds, snapshots ->
            val byUrl = snapshots.orEmpty().associateBy { it.url }
            NewsState(
                articles = snapshots?.let { News.timeline(feeds.filter { it.enabled }.map { it.url }, it) },
                feeds = feeds.map { (url, enabled) ->
                    val snapshot = byUrl[url]
                    FeedRow(
                        url = url,
                        title = FeedList.catalogEntry(url)?.name ?: snapshot?.title?.ifEmpty { null } ?: News.hostOf(url),
                        // Off feeds aren't loaded, so an old failure no longer applies.
                        failed = enabled && snapshot?.failed == true,
                        enabled = enabled,
                        category = FeedList.category(url),
                    )
                },
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, NewsState())

    /** When the news last loaded (epoch ms), for the About screen. */
    val lastLoaded: StateFlow<Long?> =
        repository.snapshots.map { it?.let(News::lastLoaded) }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    var refreshing by mutableStateOf(false)
        private set

    var settingsOpen by mutableStateOf(false)
        private set

    private var refreshJob: Job? = null

    init {
        viewModelScope.launch { repository.load() }
        NewsRefreshWorker.schedule(application)
    }

    /** Pull to refresh ([force]) or the News page coming into view (only when the cache is stale). */
    fun refresh(force: Boolean) {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            repository.load()
            val newest = repository.snapshots.value.orEmpty().maxOfOrNull { it.fetchedAt } ?: 0L
            if (!force && System.currentTimeMillis() - newest < STALE_AFTER_MS) return@launch
            refreshing = true
            val loaded = try {
                repository.refresh()
            } finally {
                refreshing = false
            }
            // Its own job, after the spinner is gone, so it doesn't hold up the next pull to refresh.
            // Only after feeds loaded: if they couldn't, the pages would fail too and stay empty.
            if (loaded) viewModelScope.launch { repository.fillPageImages() }
        }
    }

    fun openSettings() {
        settingsOpen = true
    }

    fun closeSettings() {
        settingsOpen = false
    }

    /** False when [input] can't be a feed address; otherwise saves it and loads it right away. */
    fun add(input: String): Boolean {
        val url = News.normalizeFeedUrl(input) ?: return false
        viewModelScope.launch {
            repository.add(url)
            if (repository.refresh(only = url)) repository.fillPageImages()
        }
        return true
    }

    /** Switching a feed on loads it right away. */
    fun setEnabled(url: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.setEnabled(url, enabled)
            if (enabled) repository.refresh(only = url)
        }
    }

    fun remove(url: String) {
        viewModelScope.launch { repository.remove(url) }
    }

    fun move(url: String, delta: Int) {
        viewModelScope.launch { repository.move(url, delta) }
    }

    fun open(article: Article) {
        val intent = Intent(Intent.ACTION_VIEW, article.link.toUri())
            .addCategory(Intent.CATEGORY_BROWSABLE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            getApplication<Application>().startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "Nothing can open ${article.link}", e)
        } catch (e: SecurityException) {
            Log.w(TAG, "Not allowed to open ${article.link}", e)
        }
    }

    private companion object {
        const val TAG = "NewsViewModel"
        const val STALE_AFTER_MS = 15 * 60 * 1000L
    }
}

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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A configured feed as the settings sheet shows it. */
data class FeedRow(val url: String, val title: String, val failed: Boolean)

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
                articles = snapshots?.let { News.timeline(feeds, it) },
                feeds = feeds.map { url ->
                    val snapshot = byUrl[url]
                    FeedRow(url, snapshot?.title?.ifEmpty { null } ?: News.hostOf(url), snapshot?.failed == true)
                },
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, NewsState())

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
            try {
                repository.refresh()
            } finally {
                refreshing = false
            }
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
            repository.refresh(only = url)
        }
        return true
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

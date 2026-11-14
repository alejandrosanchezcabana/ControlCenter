package dev.controlcenter.launcher.news

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Feeds and their cached articles. One per process, so the background worker and the News page
 * see the same state. The cache is a small JSON file; refreshes replace it atomically.
 */
class NewsRepository private constructor(context: Context) {

    private val store = FeedStore(context)
    private val cache = AtomicFile(File(context.filesDir, CACHE_FILE))
    private val mutex = Mutex()
    private var loaded = false
    private val _snapshots = MutableStateFlow<List<FeedSnapshot>?>(null)

    val feeds: Flow<List<FeedEntry>> = store.feeds

    /** Null until the cache has been read. */
    val snapshots: StateFlow<List<FeedSnapshot>?> = _snapshots.asStateFlow()

    suspend fun load() = mutex.withLock { ensureLoaded() }

    /**
     * Downloads [only] (or every feed that's on) and saves the result. Feeds that are off or
     * gone are dropped from the cache. Returns false when every feed tried failed.
     */
    suspend fun refresh(only: String? = null): Boolean = mutex.withLock {
        ensureLoaded()
        val urls = store.feeds.first().filter { it.enabled }.map { it.url }
        val targets = if (only != null) listOf(only).filter { it in urls } else urls
        val old = _snapshots.value.orEmpty().associateBy { it.url }
        val results = coroutineScope {
            targets.map { url -> async(Dispatchers.IO) { url to fetch(url) } }.awaitAll()
        }.toMap()
        val now = System.currentTimeMillis()
        val updated = urls.mapNotNull { url ->
            if (url in results) News.update(url, old[url], results[url], now) else old[url]
        }
        _snapshots.value = updated
        save(updated)
        targets.isEmpty() || results.values.any { it != null }
    }

    suspend fun add(url: String) = store.add(url)

    suspend fun remove(url: String) = store.remove(url)

    suspend fun move(url: String, delta: Int) = store.move(url, delta)

    suspend fun setEnabled(url: String, enabled: Boolean) = store.setEnabled(url, enabled)

    private suspend fun ensureLoaded() {
        if (loaded) return
        val text = withContext(Dispatchers.IO) {
            try {
                cache.readFully().decodeToString()
            } catch (_: FileNotFoundException) {
                null
            } catch (e: IOException) {
                Log.w(TAG, "Couldn't read the news cache", e)
                null
            }
        }
        _snapshots.value = text?.let(News::decode).orEmpty()
        loaded = true
    }

    private suspend fun save(snapshots: List<FeedSnapshot>) = withContext(Dispatchers.IO) {
        val stream = try {
            cache.startWrite()
        } catch (e: IOException) {
            Log.w(TAG, "Couldn't save the news cache", e)
            return@withContext
        }
        try {
            stream.write(News.encode(snapshots).encodeToByteArray())
            cache.finishWrite(stream)
        } catch (e: IOException) {
            Log.w(TAG, "Couldn't save the news cache", e)
            cache.failWrite(stream)
        }
    }

    /** Null on any network or parse failure; the caller keeps the old articles. */
    private fun fetch(url: String): ParsedFeed? = try {
        val (finalUrl, body) = download(url)
        FeedParser.parse(ByteArrayInputStream(body), finalUrl)
    } catch (e: Exception) {
        Log.w(TAG, "Feed failed: $url", e)
        null
    }

    /** Follows redirects (upgrading http to https, since cleartext is blocked) and caps the size. */
    private fun download(url: String): Pair<String, ByteArray> {
        var current = url
        repeat(MAX_REDIRECTS) {
            val connection = URL(current).openConnection() as HttpURLConnection
            try {
                connection.instanceFollowRedirects = false
                connection.connectTimeout = NETWORK_TIMEOUT_MS
                connection.readTimeout = NETWORK_TIMEOUT_MS
                connection.setRequestProperty("User-Agent", USER_AGENT)
                connection.setRequestProperty("Accept", ACCEPT)
                val code = connection.responseCode
                if (code in 300..399) {
                    val location = connection.getHeaderField("Location") ?: throw IOException("Redirect without Location")
                    val next = URL(URL(current), location)
                    current = if (next.protocol == "http") {
                        URL("https", next.host, if (next.port == 80) -1 else next.port, next.file).toString()
                    } else {
                        next.toString()
                    }
                    if (!current.startsWith("https://")) throw IOException("Unsupported redirect: $current")
                } else {
                    if (code != HttpURLConnection.HTTP_OK) throw IOException("HTTP $code")
                    return current to connection.inputStream.use(::readCapped)
                }
            } finally {
                connection.disconnect()
            }
        }
        throw IOException("Too many redirects")
    }

    private fun readCapped(input: InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            out.write(buffer, 0, read)
            if (out.size() > MAX_FEED_BYTES) throw IOException("Feed larger than $MAX_FEED_BYTES bytes")
        }
        return out.toByteArray()
    }

    companion object {
        private const val TAG = "NewsRepository"
        private const val CACHE_FILE = "news_cache.json"
        private const val MAX_REDIRECTS = 5
        private const val NETWORK_TIMEOUT_MS = 15_000
        private const val MAX_FEED_BYTES = 5 * 1024 * 1024
        private const val USER_AGENT = "ControlCenter-Launcher"
        private const val ACCEPT = "application/rss+xml, application/atom+xml, application/xml;q=0.9, text/xml;q=0.8, */*;q=0.5"

        @Volatile
        private var instance: NewsRepository? = null

        fun get(context: Context): NewsRepository =
            instance ?: synchronized(this) {
                instance ?: NewsRepository(context.applicationContext).also { instance = it }
            }
    }
}

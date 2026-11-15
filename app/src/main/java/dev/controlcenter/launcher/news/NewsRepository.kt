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
import java.net.SocketException
import java.net.UnknownHostException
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
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/**
 * Feeds and their cached articles. One per process, so the background worker and the News page
 * see the same state. The cache is a small JSON file; refreshes replace it atomically.
 */
class NewsRepository private constructor(context: Context) {

    private val store = FeedStore(context)
    private val cache = AtomicFile(File(context.filesDir, CACHE_FILE))
    private val mutex = Mutex()

    /** One page-image pass at a time, so two don't fetch the same pages. */
    private val pageMutex = Mutex()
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

    /**
     * Fills in pictures for articles whose feed has none, from their pages. Separate from [refresh]
     * and run after it, so new headlines (and the pull-to-refresh spinner) don't wait for this; the
     * pages are fetched without holding the lock, and the results are merged into whatever the
     * articles are by then.
     */
    suspend fun fillPageImages() = pageMutex.withLock {
        load()
        val results = lookUpPageImages(News.pageLookups(_snapshots.value.orEmpty(), MAX_PAGE_LOOKUPS))
        val found = results.mapNotNull { (link, result) -> (result as? PageResult.Done)?.let { link to it.image } }.toMap()
        // Only network failures: most likely offline, so don't count it against these pages. A
        // server that answered (even with 503 or 429) shows we're online, so that try counts.
        if (results.values.all { it == PageResult.Offline }) return@withLock
        val failed = results.filterValues { it !is PageResult.Done }.keys
        mutex.withLock {
            val withImages = News.withPageImages(_snapshots.value.orEmpty(), found, failed)
            _snapshots.value = withImages
            save(withImages)
        }
    }

    /** Each link's lookup result. */
    private suspend fun lookUpPageImages(links: List<String>): Map<String, PageResult> {
        if (links.isEmpty()) return emptyMap()
        val gate = Semaphore(PAGE_PARALLELISM)
        return coroutineScope {
            links.map { link -> async(Dispatchers.IO) { link to gate.withPermit { pageImage(link) } } }.awaitAll()
        }.toMap()
    }

    private sealed interface PageResult {
        /** A final answer: the page's image, or null for none. */
        class Done(val image: String?) : PageResult

        /** The server answered but may do better later (5xx, 408, 429). */
        data object Busy : PageResult

        /** No network got through (no DNS, no connection). */
        data object Offline : PageResult
    }

    /**
     * The preview image declared by the article page at [link]. [PageResult.Busy] and
     * [PageResult.Offline] are tried again on a later refresh. Anything else (not HTML, 4xx,
     * redirect loops, TLS errors, timeouts) counts as no image, so a page that will never work
     * doesn't take a lookup slot on every refresh.
     */
    private fun pageImage(link: String): PageResult = try {
        val https = if (link.startsWith("http://", ignoreCase = true)) "https://" + link.substring("http://".length) else link
        download(https, PAGE_ACCEPT, PAGE_TIMEOUT_MS) { finalUrl, connection ->
            val type = connection.contentType.orEmpty().lowercase()
            if ("html" !in type) {
                PageResult.Done(null)
            } else {
                PageResult.Done(PageImage.find(connection.inputStream.use(::readPageStart), finalUrl))
            }
        }
    } catch (e: HttpStatusException) {
        if (e.code >= 500 || e.code == 408 || e.code == 429) PageResult.Busy else PageResult.Done(null)
    } catch (e: UnknownHostException) {
        PageResult.Offline
    } catch (e: SocketException) {
        // ConnectException, NoRouteToHostException, a dropped connection: no network right now.
        PageResult.Offline
    } catch (e: Exception) {
        Log.w(TAG, "Page image lookup failed: $link", e)
        PageResult.Done(null)
    }

    /** The start of an HTML page, up to where [PageImage] has what it needs (or a size cap). */
    private fun readPageStart(input: InputStream): String {
        val bytes = ByteArrayOutputStream()
        // Latin-1 maps each byte to one char, so tags can be spotted without decoding mid-character.
        val scan = StringBuilder()
        val buffer = ByteArray(16 * 1024)
        while (bytes.size() < MAX_PAGE_BYTES) {
            val read = input.read(buffer)
            if (read < 0) break
            bytes.write(buffer, 0, read)
            val from = scan.length - SCAN_OVERLAP
            scan.append(String(buffer, 0, read, Charsets.ISO_8859_1))
            if (PageImage.enough(scan, from)) break
        }
        return bytes.toString(Charsets.UTF_8.name())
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
        val (finalUrl, body) = download(url, FEED_ACCEPT, NETWORK_TIMEOUT_MS) { at, connection ->
            at to connection.inputStream.use(::readCapped)
        }
        FeedParser.parse(ByteArrayInputStream(body), finalUrl)
    } catch (e: Exception) {
        Log.w(TAG, "Feed failed: $url", e)
        null
    }

    private class HttpStatusException(val code: Int) : IOException("HTTP $code")

    /**
     * Follows redirects (upgrading http to https, since cleartext is blocked) and hands the final
     * URL and its 200 response to [read]. Any other status throws [HttpStatusException].
     */
    private fun <T> download(url: String, accept: String, timeoutMs: Int, read: (String, HttpURLConnection) -> T): T {
        var current = url
        repeat(MAX_REDIRECTS) {
            val connection = URL(current).openConnection() as HttpURLConnection
            try {
                connection.instanceFollowRedirects = false
                connection.connectTimeout = timeoutMs
                connection.readTimeout = timeoutMs
                connection.setRequestProperty("User-Agent", USER_AGENT)
                connection.setRequestProperty("Accept", accept)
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
                    if (code != HttpURLConnection.HTTP_OK) throw HttpStatusException(code)
                    return read(current, connection)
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
        private const val PAGE_ACCEPT = "text/html, application/xhtml+xml;q=0.9, */*;q=0.1"
        private const val PAGE_TIMEOUT_MS = 10_000
        private const val PAGE_PARALLELISM = 4

        /** Per refresh; the rest wait for the next one. The first run on a new feed is the big one. */
        private const val MAX_PAGE_LOOKUPS = 40

        /** Heads run large on news sites (CNBC's is ~600 KB), but reading stops at og:image. */
        private const val MAX_PAGE_BYTES = 1024 * 1024

        /** Enough to catch a tag split across two chunks. */
        private const val SCAN_OVERLAP = 2048
        private const val FEED_ACCEPT = "application/rss+xml, application/atom+xml, application/xml;q=0.9, text/xml;q=0.8, */*;q=0.5"

        @Volatile
        private var instance: NewsRepository? = null

        fun get(context: Context): NewsRepository =
            instance ?: synchronized(this) {
                instance ?: NewsRepository(context.applicationContext).also { instance = it }
            }
    }
}

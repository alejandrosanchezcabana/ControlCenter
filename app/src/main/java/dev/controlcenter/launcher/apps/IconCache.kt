package dev.controlcenter.launcher.apps

import android.content.Context
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger

/** Loads app icons off the main thread and keeps the recent ones in memory. */
class IconCache(context: Context, private val sizePx: Int) {

    private val densityDpi = context.resources.displayMetrics.densityDpi
    private val cache = LruCache<String, ImageBitmap>(MAX_ICONS)

    /** Bumped on every eviction so a load that started before it doesn't re-cache a stale icon. */
    private val generation = AtomicInteger()

    fun peek(app: AppInfo): ImageBitmap? = cache.get(app.key)

    suspend fun load(app: AppInfo): ImageBitmap = cache.get(app.key) ?: withContext(Dispatchers.Default) {
        val startedAt = generation.get()
        app.info.getBadgedIcon(densityDpi)
            .toBitmap(sizePx, sizePx)
            .asImageBitmap()
            .also { if (generation.get() == startedAt) cache.put(app.key, it) }
    }

    /** Drops cached icons of [packageName] so an updated app shows its new icon. */
    fun evict(packageName: String) {
        generation.incrementAndGet()
        cache.snapshot().keys
            .filter { it.substringAfter('/').startsWith("$packageName/") }
            .forEach { cache.remove(it) }
    }

    private companion object {
        const val MAX_ICONS = 300
    }
}

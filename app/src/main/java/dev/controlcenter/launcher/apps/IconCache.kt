package dev.controlcenter.launcher.apps

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger

/** An icon ready to draw. A [mask] is a one-colour shape for the caller to tint; otherwise it's the full icon. */
class AppIcon(val bitmap: ImageBitmap, val mask: Boolean)

/** Loads app icons off the main thread and keeps the recent ones in memory, in colour or mono. */
class IconCache(context: Context, private val sizePx: Int) {

    private val densityDpi = context.resources.displayMetrics.densityDpi
    private val packageManager = context.applicationContext.packageManager
    private val cache = LruCache<String, AppIcon>(MAX_ICONS)

    /** Bumped on every eviction so a load that started before it doesn't re-cache a stale icon. */
    private val generation = AtomicInteger()

    fun peek(app: AppInfo, mono: Boolean): AppIcon? = cache.get(cacheKey(app, mono))

    suspend fun load(app: AppInfo, mono: Boolean): AppIcon = cache.get(cacheKey(app, mono)) ?: withContext(Dispatchers.Default) {
        val startedAt = generation.get()
        render(app, mono).also { if (generation.get() == startedAt) cache.put(cacheKey(app, mono), it) }
    }

    /** Drops cached icons of [packageName] so an updated app shows its new icon. */
    fun evict(packageName: String) {
        generation.incrementAndGet()
        cache.snapshot().keys
            .filter { it.substringAfter('|').substringAfter('/').startsWith("$packageName/") }
            .forEach { cache.remove(it) }
    }

    /**
     * Mono uses the app's themed-icon layer (the monochrome layer of its adaptive icon), shaped like
     * the other icons and kept as a mask. Apps without one fall back to their full icon, which the
     * caller greys out.
     */
    private fun render(app: AppInfo, mono: Boolean): AppIcon {
        val monochrome = if (mono) (app.info.getIcon(densityDpi) as? AdaptiveIconDrawable)?.monochrome else null
        if (monochrome != null) {
            val shaped = AdaptiveIconDrawable(ColorDrawable(Color.TRANSPARENT), monochrome)
            // The work-profile badge comes along and is tinted with the rest.
            val badged = packageManager.getUserBadgedIcon(shaped, app.user)
            return AppIcon(badged.toBitmap(sizePx, sizePx).asImageBitmap(), mask = true)
        }
        return AppIcon(app.info.getBadgedIcon(densityDpi).toBitmap(sizePx, sizePx).asImageBitmap(), mask = false)
    }

    private fun cacheKey(app: AppInfo, mono: Boolean) = (if (mono) "mono|" else "colour|") + app.key

    private companion object {
        const val MAX_ICONS = 300
    }
}

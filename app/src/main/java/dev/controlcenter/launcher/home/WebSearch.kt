package dev.controlcenter.launcher.home

import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import android.widget.Toast
import androidx.core.net.toUri
import dev.controlcenter.launcher.R
import java.net.URLEncoder

/** Pure parts of a web search: what to search for and where, kept apart so they can be unit tested. */
object WebSearch {
    /** Used only when the default browser doesn't take web-search intents with its own engine. */
    private const val FALLBACK_URL = "https://www.google.com/search?q="

    /** The text to search for, or null when there's nothing worth sending. */
    fun terms(query: String): String? = query.trim().takeIf { it.isNotEmpty() }

    fun fallbackUrl(terms: String): String = FALLBACK_URL + URLEncoder.encode(terms, Charsets.UTF_8.name())

    /**
     * The default browser's package, from what a plain web link resolves to. With no default
     * chosen, Android resolves to its chooser, which lives in the `android` package: that is no
     * browser, so the caller leaves the intent open rather than pinning it there.
     */
    fun browserPackage(resolved: String?): String? = resolved?.takeIf { it.isNotEmpty() && it != "android" }
}

/** Sends a query to the default browser: its own search engine when it takes one, a search URL otherwise. */
class WebSearchLauncher(private val context: Context) {

    /** True when a browser opened. */
    fun search(query: String): Boolean {
        val terms = WebSearch.terms(query) ?: return false
        val pm = context.packageManager
        val browser = WebSearch.browserPackage(
            pm.resolveActivity(
                Intent(Intent.ACTION_VIEW, "https://".toUri()).addCategory(Intent.CATEGORY_BROWSABLE),
                PackageManager.MATCH_DEFAULT_ONLY,
            )?.activityInfo?.packageName,
        )
        val webSearch = browser?.let {
            Intent(Intent.ACTION_WEB_SEARCH).setPackage(it).putExtra(SearchManager.QUERY, terms)
        }?.takeIf { pm.resolveActivity(it, PackageManager.MATCH_DEFAULT_ONLY) != null }
        val url = Intent(Intent.ACTION_VIEW, WebSearch.fallbackUrl(terms).toUri())
            .addCategory(Intent.CATEGORY_BROWSABLE)
            .apply { browser?.let(::setPackage) }
        // The browser's own engine first; if it turns the intent down after all, the URL.
        return (webSearch != null && start(webSearch)) || start(url) || failed()
    }

    private fun start(intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: ActivityNotFoundException) {
        Log.w(TAG, "Couldn't open ${intent.action}", e)
        false
    } catch (e: SecurityException) {
        Log.w(TAG, "Couldn't open ${intent.action}", e)
        false
    }

    private fun failed(): Boolean {
        Toast.makeText(context, R.string.cant_search_web, Toast.LENGTH_SHORT).show()
        return false
    }

    private companion object {
        const val TAG = "WebSearch"
    }
}

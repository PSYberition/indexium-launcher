package com.psyberition.indexium.data

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.net.Uri

/** Where the magnifier button (or its long-press menu) can run a text search. */
sealed interface SearchTarget {
    /** Stable id used to remember the default search in prefs. */
    val key: String

    /** Name shown in the picker and the long-press menu. */
    val label: String
}

/** A built-in web search provider, opened as a URL (ACTION_VIEW). */
enum class WebSearchProvider(
    override val key: String,
    override val label: String,
    private val template: String,
    private val fallbackTemplate: String? = null,
) : SearchTarget {
    Google("web:google", "Google", "https://www.google.com/search?q={q}"),
    DuckDuckGo("web:duckduckgo", "DuckDuckGo", "https://duckduckgo.com/?q={q}"),
    Bing("web:bing", "Bing", "https://www.bing.com/search?q={q}"),
    Brave("web:brave", "Brave", "https://search.brave.com/search?q={q}"),
    YouTube("web:youtube", "YouTube", "https://www.youtube.com/results?search_query={q}"),
    Wikipedia("web:wikipedia", "Wikipedia", "https://en.wikipedia.org/w/index.php?search={q}"),
    GoogleMaps("web:maps", "Google Maps", "https://www.google.com/maps/search/?api=1&query={q}"),
    PlayStore(
        "web:play", "Play Store", "market://search?q={q}",
        fallbackTemplate = "https://play.google.com/store/search?q={q}&c=apps",
    ),
    ;

    /** The search URL for [query], with the query percent-encoded. */
    fun url(query: String): String = template.replace("{q}", encodeQueryComponent(query.trim()))

    /** A web URL to try when [url] can't be opened (Play Store without the Play app), or null. */
    fun fallbackUrl(query: String): String? = fallbackTemplate?.replace("{q}", encodeQueryComponent(query.trim()))

    companion object {
        val Default: WebSearchProvider = Google

        fun fromKey(key: String?): WebSearchProvider? = entries.firstOrNull { it.key == key }
    }
}

/** An installed app that handles Intent.ACTION_WEB_SEARCH (searched via SearchManager.QUERY). */
data class WebSearchApp(val packageName: String, val appLabel: String) : SearchTarget {
    override val key: String get() = "$APP_PREFIX$packageName"
    override val label: String get() = "Search with $appLabel"

    companion object {
        const val APP_PREFIX = "app:"
    }
}

object WebSearch {
    /**
     * Every search target: the built-in providers, then installed web-search apps. The saved default
     * ([defaultKey]) comes first; if it is missing (an app that was uninstalled) the default is Google.
     */
    fun targets(apps: List<WebSearchApp>, defaultKey: String?): List<SearchTarget> {
        val all = catalog(apps)
        val default = all.firstOrNull { it.key == defaultKey } ?: WebSearchProvider.Default
        return listOf(default) + all.filter { it.key != default.key }
    }

    /** Every search target in a fixed order: built-in providers, then installed web-search apps. */
    fun catalog(apps: List<WebSearchApp>): List<SearchTarget> = WebSearchProvider.entries + apps.distinctBy { it.packageName }

    /** The saved default, or Google when it isn't available any more. */
    fun defaultTarget(apps: List<WebSearchApp>, defaultKey: String?): SearchTarget = targets(apps, defaultKey).first()
}

/**
 * Percent-encodes [value] for use in a URL query string (RFC 3986): unreserved characters stay,
 * everything else becomes UTF-8 %XX. Spaces become %20, so "+" in the query stays a plus sign.
 */
fun encodeQueryComponent(value: String): String {
    val out = StringBuilder()
    for (byte in value.toByteArray(Charsets.UTF_8)) {
        val c = byte.toInt() and 0xFF
        val ch = c.toChar()
        if (ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9' || ch == '-' || ch == '.' || ch == '_' || ch == '~') {
            out.append(ch)
        } else {
            out.append('%').append(HEX[c shr 4]).append(HEX[c and 0x0F])
        }
    }
    return out.toString()
}

private const val HEX = "0123456789ABCDEF"

/** What tapping the magnifier button does while the search pill has text. */
enum class SearchButtonTap {
    /** Open the top result (History and drawer) or the top matching setting (Settings). */
    OpenTopResult,

    /** Run the query with the default search target. */
    WebSearch,

    /** Nothing to do. */
    Nothing,
}

/**
 * The magnifier tap. A blank query (empty or whitespace) does nothing. Otherwise the top result is
 * opened when there is one, like pressing Enter; with no results, a web search runs on pages that
 * allow it (History and the drawer, not the settings search).
 */
fun searchButtonTap(query: String, hasTopResult: Boolean, webSearchWhenEmpty: Boolean): SearchButtonTap = when {
    query.isBlank() -> SearchButtonTap.Nothing
    hasTopResult -> SearchButtonTap.OpenTopResult
    webSearchWhenEmpty -> SearchButtonTap.WebSearch
    else -> SearchButtonTap.Nothing
}

/** Finds installed apps that handle Intent.ACTION_WEB_SEARCH, and opens search targets. */
object WebSearchLauncher {

    fun installedApps(context: Context): List<WebSearchApp> {
        val pm = context.packageManager
        val found = LinkedHashMap<String, WebSearchApp>()
        val results = runCatching { pm.queryIntentActivities(Intent(Intent.ACTION_WEB_SEARCH), 0) }.getOrDefault(emptyList())
        for (ri in results) {
            val pkg = ri.activityInfo?.packageName ?: continue
            if (pkg == context.packageName || pkg in found) continue
            val appInfo = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull() ?: continue
            found[pkg] = WebSearchApp(pkg, pm.getApplicationLabel(appInfo).toString())
        }
        return found.values.sortedBy { it.appLabel.lowercase() }
    }

    /** Runs [query] on [target]. False if nothing could open it. */
    fun search(context: Context, target: SearchTarget, query: String): Boolean {
        val q = query.trim()
        if (q.isEmpty()) return false
        return when (target) {
            is WebSearchProvider -> view(context, target.url(q)) ||
                (target.fallbackUrl(q)?.let { view(context, it) } ?: false)
            is WebSearchApp -> start(
                context,
                Intent(Intent.ACTION_WEB_SEARCH)
                    .setPackage(target.packageName)
                    .putExtra(SearchManager.QUERY, q),
            )
        }
    }

    private fun view(context: Context, url: String): Boolean = start(context, Intent(Intent.ACTION_VIEW, Uri.parse(url)))

    private fun start(context: Context, intent: Intent): Boolean = runCatching {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess
}

/** Prefix of the icon key used to load an installed web-search app's own icon. */
const val SEARCH_APP_ICON_PREFIX = "websearchapp:"

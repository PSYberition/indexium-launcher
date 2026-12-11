package com.psyberition.indexium.data

import android.app.SearchManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri

/** An installed app that can run a text search (an "app search"). */
data class SearchApp(
    val packageName: String,
    /** The app's own label. */
    val label: String,
    /** How the query is handed to the app. */
    val launch: SearchLaunch,
) {
    /** Stable id used to remember the default search app in prefs. */
    val key: String get() = "$APP_PREFIX$packageName"

    companion object {
        const val APP_PREFIX = "app:"
    }
}

/** How a [SearchApp] receives the query. */
sealed interface SearchLaunch {
    /** [action] (ACTION_WEB_SEARCH or ACTION_SEARCH) sent to one activity, query in SearchManager.QUERY. */
    data class IntentAction(val action: String, val className: String) : SearchLaunch

    /** A deep link with the query (market://search?q=, geo:0,0?q=, spotify:search:). */
    data class DeepLink(val template: String) : SearchLaunch
}

/** Well-known apps with their own search deep links, added when installed and not found otherwise. */
enum class KnownSearchApp(val packageName: String, val launch: SearchLaunch) {
    PlayStore("com.android.vending", SearchLaunch.DeepLink("market://search?q={q}")),
    GoogleMaps("com.google.android.apps.maps", SearchLaunch.DeepLink("geo:0,0?q={q}")),
    YouTube("com.google.android.youtube", SearchLaunch.IntentAction(Intent.ACTION_SEARCH, "")),
    Spotify("com.spotify.music", SearchLaunch.DeepLink("spotify:search:{q}")),
}

object SearchApps {
    const val GOOGLE_APP_PACKAGE = "com.google.android.googlequicksearchbox"

    /** Old 0.7.0 web-provider defaults mapped to the app that replaces them. */
    private val LEGACY_WEB_DEFAULTS = mapOf(
        "web:google" to GOOGLE_APP_PACKAGE,
        "web:duckduckgo" to "com.duckduckgo.mobile.android",
        "web:bing" to "com.microsoft.bing",
        "web:brave" to "com.brave.browser",
        "web:youtube" to "com.google.android.youtube",
        "web:wikipedia" to "org.wikipedia",
        "web:maps" to "com.google.android.apps.maps",
        "web:play" to "com.android.vending",
    )

    /**
     * Merges search apps found from different sources into one entry per package (the first source
     * wins), drops Indexium itself and targets without a real name (see [hasRealName]), and sorts
     * them: the Google app first, then by label.
     */
    fun merge(found: List<SearchApp>, ownPackage: String): List<SearchApp> =
        found.asSequence()
            .filter { it.packageName != ownPackage }
            .filter { hasRealName(it.label, it.packageName) }
            .distinctBy { it.packageName }
            .sortedWith(compareBy<SearchApp> { it.packageName != GOOGLE_APP_PACKAGE }.thenBy { it.label.lowercase() })
            .toList()

    /**
     * The default search app. A saved app key is used while that app is still available. An old
     * web-provider value is mapped to its app when installed. Otherwise (or when unset) the Google
     * app if installed, else the first available app; null when there are no search apps.
     */
    fun defaultApp(apps: List<SearchApp>, savedKey: String?): SearchApp? {
        if (apps.isEmpty()) return null
        val wanted = when {
            savedKey == null -> null
            savedKey.startsWith("web:") -> LEGACY_WEB_DEFAULTS[savedKey]?.let { SearchApp.APP_PREFIX + it }
            else -> savedKey
        }
        apps.firstOrNull { it.key == wanted }?.let { return it }
        return apps.firstOrNull { it.packageName == GOOGLE_APP_PACKAGE } ?: apps.first()
    }

    /**
     * True when [label] is a real app name. Blank labels and labels that are just the package or
     * component name (for example "com.example.app" or "com.example.app/.SearchActivity") are not.
     */
    fun hasRealName(label: String?, packageName: String, className: String? = null): Boolean {
        val t = label?.trim().orEmpty()
        if (t.isEmpty()) return false
        val names = listOfNotNull(packageName, className, className?.let { "$packageName/$it" })
        if (names.any { t.equals(it, ignoreCase = true) }) return false
        // Dotted with no spaces and sharing the package's start ("com.example.other"): a package id.
        if ('.' in t && t.none { it.isWhitespace() }) {
            val lower = t.lowercase()
            val pkg = packageName.lowercase()
            if (lower.startsWith("$pkg.") || pkg.startsWith("$lower.")) return false
        }
        return true
    }

    /**
     * The first of [candidates] that is a real name (try the activity label, then the application
     * label), or null when none is.
     */
    fun realName(packageName: String, className: String?, vararg candidates: String?): String? =
        candidates.firstOrNull { hasRealName(it, packageName, className) }?.trim()

    const val YOUTUBE_PACKAGE = "com.google.android.youtube"
    const val PLAY_STORE_PACKAGE = "com.android.vending"

    /**
     * The search apps enabled on first setup, among [available] (packages of the search targets):
     * the default browser, the default music app, the Google app, YouTube and the Play Store.
     */
    fun defaultEnabled(available: Collection<String>, defaultBrowser: String?, defaultMusic: String?): Set<String> {
        val roles = setOfNotNull(defaultBrowser, defaultMusic, GOOGLE_APP_PACKAGE, YOUTUBE_PACKAGE, PLAY_STORE_PACKAGE)
        return available.filter { it in roles }.toSet()
    }

    /** [apps] whose package is in the enabled set [enabled] (same order). */
    fun enabledOnly(apps: List<SearchApp>, enabled: Set<String>): List<SearchApp> =
        apps.filter { it.packageName in enabled }

    /**
     * Removes [packageName] from the enabled search apps ("Remove from search" in the search apps
     * bar's long-press menu). The saved default key is left alone: when it names a removed app,
     * [defaultApp] on the remaining enabled apps falls back to the Google app, else the first one.
     */
    fun withoutSearchApp(enabled: Set<String>, packageName: String): Set<String> = enabled - packageName

    /** [apps] with the default app moved to the front (the search apps bar order). */
    fun defaultFirst(apps: List<SearchApp>, default: SearchApp?): List<SearchApp> {
        if (default == null) return apps
        val first = apps.firstOrNull { it.packageName == default.packageName } ?: return apps
        return listOf(first) + apps.filter { it.packageName != first.packageName }
    }

    /**
     * The search apps bar order against the favorites dock. [favoritePackages] is the dock in order,
     * one entry per favorite: the package of an app, or null for a contact or shortcut.
     *
     * Apps in both lists are "shared". With equal counts every shared app keeps its exact dock slot
     * (the rest fill the free slots in their given order), so they don't jump when the bar replaces
     * the dock while searching. With different counts the shared apps come first in dock order,
     * followed by the remaining apps.
     */
    fun alignToFavorites(apps: List<SearchApp>, favoritePackages: List<String?>): List<SearchApp> {
        val byPackage = apps.associateBy { it.packageName }
        val slots = LinkedHashMap<String, Int>() // shared package -> first dock slot
        favoritePackages.forEachIndexed { slot, pkg ->
            if (pkg != null && pkg in byPackage) slots.putIfAbsent(pkg, slot)
        }
        if (slots.isEmpty()) return apps
        val rest = apps.filter { it.packageName !in slots }
        if (favoritePackages.size != apps.size) {
            return slots.keys.map { byPackage.getValue(it) } + rest
        }
        val result = arrayOfNulls<SearchApp>(apps.size)
        for ((pkg, slot) in slots) result[slot] = byPackage.getValue(pkg)
        val remaining = rest.iterator()
        for (i in result.indices) if (result[i] == null && remaining.hasNext()) result[i] = remaining.next()
        return result.filterNotNull()
    }

    /** A resolved default handler: its package and activity class (either may be null). */
    data class Resolved(val packageName: String?, val className: String?)

    /** Packages that stand for the system resolver / chooser rather than a real app. */
    private val RESOLVER_PACKAGES = setOf("android", "com.android.intentresolver", "com.android.internal.app")

    /**
     * The package of a resolved default handler, or null when nothing resolved or the system
     * resolver/chooser answered (no default is set).
     */
    fun realHandler(resolved: Resolved?): String? {
        val pkg = resolved?.packageName ?: return null
        if (pkg in RESOLVER_PACKAGES) return null
        val cls = resolved.className.orEmpty()
        if (cls.startsWith("com.android.internal.app.ResolverActivity") ||
            cls.startsWith("com.android.internal.app.ChooserActivity")
        ) return null
        return pkg
    }

    /** Well-known music apps, in fallback order, used when no default music app resolves. */
    val KNOWN_MUSIC_PACKAGES = listOf(
        "com.spotify.music",
        "com.google.android.apps.youtube.music",
        "com.apple.android.music",
        "com.aspiro.tidal",
        "deezer.android.app",
        "com.amazon.mp3",
        "com.soundcloud.android",
        "com.pandora.android",
        "com.maxmpz.audioplayer",
    )

    /**
     * The default music app among the search targets [available]: the resolved default when it is a
     * real app that is a search target, otherwise the first of [KNOWN_MUSIC_PACKAGES] that is.
     */
    fun pickDefaultMusic(resolved: Resolved?, available: Collection<String>): String? {
        realHandler(resolved)?.takeIf { it in available }?.let { return it }
        return KNOWN_MUSIC_PACKAGES.firstOrNull { it in available }
    }

    /**
     * Order in which a search app's launcher components are tried for an icon-pack lookup:
     * [launcherClasses] (the app's launcher activities, as the drawer lists them) first, then
     * [launchIntentClass] (from getLaunchIntentForPackage), deduplicated. The search activity is
     * never used, since icon packs map the launcher component.
     */
    fun iconLookupClasses(launcherClasses: List<String>, launchIntentClass: String? = null): List<String> =
        (launcherClasses + listOfNotNull(launchIntentClass)).filter { it.isNotBlank() }.distinct()

    /**
     * One-time 0.7.3 upgrade of the stored enabled search apps: turns the default music app
     * [music] on, and changes nothing else. Null (first setup not done) stays null.
     */
    fun withDefaultMusicEnabled(enabled: Set<String>?, music: String?): Set<String>? =
        if (enabled == null || music == null) enabled else enabled + music

}

/** What tapping the magnifier button does while the search pill has text. */
enum class SearchButtonTap {
    /** Open the top result (History and drawer) or the top matching setting (Settings). */
    OpenTopResult,

    /** Run the query in the default search app. */
    DefaultSearchApp,

    /** Nothing to do. */
    Nothing,
}

/**
 * The magnifier tap. A blank query (empty or whitespace) does nothing. Otherwise the top result is
 * opened when there is one, like pressing Enter; with no results, the default search app is used on
 * pages that allow it (History and the drawer, not the settings search).
 */
fun searchButtonTap(query: String, hasTopResult: Boolean, searchAppWhenEmpty: Boolean): SearchButtonTap = when {
    query.isBlank() -> SearchButtonTap.Nothing
    hasTopResult -> SearchButtonTap.OpenTopResult
    searchAppWhenEmpty -> SearchButtonTap.DefaultSearchApp
    else -> SearchButtonTap.Nothing
}

/**
 * Percent-encodes [value] for use in a URL (RFC 3986): unreserved characters stay, everything else
 * becomes UTF-8 %XX. Spaces become %20, so "+" in the query stays a plus sign.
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

/** Finds installed apps that can run a text search, and opens them with a query. */
object SearchAppLauncher {

    fun installedApps(context: Context): List<SearchApp> {
        val pm = context.packageManager
        val found = ArrayList<SearchApp>()
        // Declared search handlers first, so they win over the deep-link fallbacks.
        for (action in listOf(Intent.ACTION_WEB_SEARCH, Intent.ACTION_SEARCH)) {
            val results = runCatching { pm.queryIntentActivities(Intent(action), 0) }.getOrDefault(emptyList())
            for (ri in results) {
                val info = ri.activityInfo ?: continue
                if (!info.exported) continue
                if (!isLaunchable(pm, info.packageName)) continue
                val label = SearchApps.realName(
                    info.packageName, info.name,
                    runCatching { ri.loadLabel(pm)?.toString() }.getOrNull(),
                    appLabel(pm, info.packageName),
                ) ?: continue
                found += SearchApp(info.packageName, label, SearchLaunch.IntentAction(action, info.name))
            }
        }
        for (known in KnownSearchApp.entries) {
            if (!isInstalled(pm, known.packageName)) continue
            if (!isLaunchable(pm, known.packageName)) continue
            val label = SearchApps.realName(known.packageName, null, appLabel(pm, known.packageName)) ?: continue
            // An empty class name means "target the package" (YouTube: ACTION_SEARCH to the app).
            found += SearchApp(known.packageName, label, known.launch)
        }
        return SearchApps.merge(found, context.packageName)
    }

    /** True if [pkg] has a launcher activity (it shows up in the app drawer). */
    private fun isLaunchable(pm: PackageManager, pkg: String): Boolean =
        runCatching { pm.getLaunchIntentForPackage(pkg) != null }.getOrDefault(false)

    /**
     * The user's default browser package: the app that handles ACTION_VIEW https as the default, or
     * null when there is none (the system resolver/chooser doesn't count).
     */
    fun defaultBrowserPackage(context: Context): String? =
        SearchApps.realHandler(resolve(context, Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).addCategory(Intent.CATEGORY_BROWSABLE)))

    /**
     * The user's default music app package among the search targets [available] (MAIN with the
     * APP_MUSIC selector), falling back to a known music app (see [pickDefaultMusic]).
     */
    fun defaultMusicPackage(context: Context, available: Collection<String>): String? =
        SearchApps.pickDefaultMusic(resolve(context, Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC)), available)

    private fun resolve(context: Context, intent: Intent): SearchApps.Resolved? =
        runCatching {
            context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
                ?.activityInfo?.let { SearchApps.Resolved(it.packageName, it.name) }
        }.getOrNull()

    private fun appLabel(pm: PackageManager, pkg: String): String? =
        runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrNull()

    private fun isInstalled(pm: PackageManager, pkg: String): Boolean =
        runCatching { pm.getApplicationInfo(pkg, 0) }.isSuccess

    /** Runs [query] in [app]. False if nothing could open it. */
    fun search(context: Context, app: SearchApp, query: String): Boolean {
        val q = query.trim()
        if (q.isEmpty()) return false
        val intent = when (val launch = app.launch) {
            is SearchLaunch.IntentAction -> {
                val i = Intent(launch.action).putExtra(SearchManager.QUERY, q)
                if (launch.className.isEmpty() || launch.className == app.packageName) i.setPackage(app.packageName)
                else i.setComponent(ComponentName(app.packageName, launch.className))
            }
            is SearchLaunch.DeepLink ->
                Intent(Intent.ACTION_VIEW, Uri.parse(launch.template.replace("{q}", encodeQueryComponent(q))))
                    .setPackage(app.packageName)
        }
        return runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    }
}

/** Prefix of the icon key used to load a search app's own icon (shaped like app icons). */
const val SEARCH_APP_ICON_PREFIX = "searchapp:"

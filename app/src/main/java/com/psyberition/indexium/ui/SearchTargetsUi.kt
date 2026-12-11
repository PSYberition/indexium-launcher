package com.psyberition.indexium.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.psyberition.indexium.R
import com.psyberition.indexium.data.SEARCH_APP_ICON_PREFIX
import com.psyberition.indexium.data.SearchApp
import com.psyberition.indexium.data.SearchApps

/** Icon key for a search app's own icon (see [AppListViewModel.loadIcon]). */
internal fun SearchApp.iconKey(): String = SEARCH_APP_ICON_PREFIX + packageName

/** Picks the default search app (Settings > Search). Choosing one saves it and closes the dialog. */
@Composable
fun DefaultSearchDialog(
    apps: List<SearchApp>,
    vm: AppListViewModel,
    selectedKey: String?,
    onSelect: (SearchApp) -> Unit,
    onDismiss: () -> Unit,
) {
    SettingsDialogFrame(title = "Default search", onDismiss = onDismiss) {
        if (apps.isEmpty()) {
            DialogOptionRow("No search apps found", false, onDismiss) {}
        }
        for (app in apps) {
            DialogOptionRow(app.label, app.key == selectedKey, { onSelect(app) }) {
                Box(Modifier.size(28.dp)) {
                    KeyIcon(app.iconKey(), vm, 28.dp, fallbackRes = R.drawable.ic_search)
                }
            }
        }
    }
}

/** Every available search app (Google app first, then by label), for the "Search apps" toggles. */
@Composable
fun rememberSearchApps(vm: AppListViewModel): List<SearchApp> {
    val apps by vm.searchApps.collectAsState()
    return apps
}

/** The enabled packages, or empty while the first-setup defaults aren't stored yet. */
@Composable
fun rememberEnabledSearchApps(vm: AppListViewModel): Set<String> {
    val enabled by vm.enabledSearchApps.collectAsState()
    return enabled ?: emptySet()
}

/** The enabled search apps only (Google app first, then by label), for the default picker. */
@Composable
fun rememberEnabledSearchAppList(vm: AppListViewModel): List<SearchApp> {
    val apps = rememberSearchApps(vm)
    val enabled = rememberEnabledSearchApps(vm)
    return remember(apps, enabled) { SearchApps.enabledOnly(apps, enabled) }
}

/** Installed search apps with the default first, for the search apps bar. */
@Composable
fun rememberSearchAppsBar(vm: AppListViewModel, favoriteCapacity: Int): List<SearchApp> {
    val apps = rememberEnabledSearchAppList(vm)
    val default = rememberDefaultSearchApp(vm)
    val favorites by vm.favorites.collectAsState()
    return remember(apps, default, favorites, favoriteCapacity) {
        // Shared apps line up with the favorites dock (see SearchApps.alignToFavorites).
        val dock = favorites.take(favoriteCapacity).map { (it as? AppItem)?.app?.componentName?.packageName }
        SearchApps.alignToFavorites(SearchApps.defaultFirst(apps, default), dock)
    }
}

/** The default search app (the Google app unless changed in Settings > Search), or null if none. */
@Composable
fun rememberDefaultSearchApp(vm: AppListViewModel): SearchApp? {
    val key by vm.defaultSearch.collectAsState()
    val apps = rememberEnabledSearchAppList(vm)
    return remember(key, apps) { SearchApps.defaultApp(apps, key) }
}

/** Runs [query] in the default search app, then [onRan] (which clears the query). */
@Composable
fun rememberRunDefaultSearch(vm: AppListViewModel): (query: String, onRan: () -> Unit) -> Unit {
    val app = rememberDefaultSearchApp(vm)
    return remember(vm, app) {
        { query, onRan ->
            if (query.isNotBlank() && app != null) {
                vm.runAppSearch(app, query)
                onRan()
            }
        }
    }
}

/** Settings > Search > "Search apps": a toggle per available search app (on = shown in the bar). */
@Composable
fun SearchAppsDialog(
    apps: List<SearchApp>,
    enabled: Set<String>,
    vm: AppListViewModel,
    onToggle: (SearchApp, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    SettingsDialogFrame(title = "Search apps", onDismiss = onDismiss) {
        if (apps.isEmpty()) {
            DialogOptionRow("No search apps found", false, onDismiss) {}
        } else {
            DialogNote("Choose which apps the search apps bar and the default search offer.")
        }
        for (app in apps) {
            val on = app.packageName in enabled
            DialogOptionRow(app.label, false, { onToggle(app, !on) }, trailing = { MiniSwitch(on) }) {
                Box(Modifier.size(28.dp)) {
                    KeyIcon(app.iconKey(), vm, 28.dp, fallbackRes = R.drawable.ic_search)
                }
            }
        }
    }
}

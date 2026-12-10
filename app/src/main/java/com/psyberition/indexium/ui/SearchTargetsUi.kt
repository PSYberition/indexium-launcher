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

/** Installed search apps in a fixed order (Google app first, then by label), for the picker. */
@Composable
fun rememberSearchApps(vm: AppListViewModel): List<SearchApp> {
    val apps by vm.searchApps.collectAsState()
    return apps
}

/** Installed search apps with the default first, for the search apps bar. */
@Composable
fun rememberSearchAppsBar(vm: AppListViewModel): List<SearchApp> {
    val apps by vm.searchApps.collectAsState()
    val default = rememberDefaultSearchApp(vm)
    return remember(apps, default) { SearchApps.defaultFirst(apps, default) }
}

/** The default search app (the Google app unless changed in Settings > Search), or null if none. */
@Composable
fun rememberDefaultSearchApp(vm: AppListViewModel): SearchApp? {
    val key by vm.defaultSearch.collectAsState()
    val apps by vm.searchApps.collectAsState()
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

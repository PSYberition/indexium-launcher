package com.psyberition.indexium.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.psyberition.indexium.R
import com.psyberition.indexium.data.SearchTarget
import com.psyberition.indexium.data.WebSearch
import com.psyberition.indexium.data.SEARCH_APP_ICON_PREFIX
import com.psyberition.indexium.data.WebSearchApp

/** Icon key for an installed web-search app's own icon (see [AppListViewModel.loadIcon]). */
internal fun SearchTarget.appIconKey(): String? = (this as? WebSearchApp)?.let { SEARCH_APP_ICON_PREFIX + it.packageName }

/** All search targets for the long-press menu, the chosen default first. */
@Composable
fun rememberSearchTargets(vm: AppListViewModel, defaultKey: String): List<SearchTarget> {
    val apps by vm.webSearchApps.collectAsState()
    return remember(apps, defaultKey) { WebSearch.targets(apps, defaultKey) }
}

/** Long-press menu of the magnifier: every place the typed [query] can be searched, default first. */
@Composable
fun SearchOptionsDialog(
    query: String,
    targets: List<SearchTarget>,
    vm: AppListViewModel,
    onPick: (SearchTarget) -> Unit,
    onDismiss: () -> Unit,
) {
    LauncherDialog(onDismiss) {
        DialogTitle("Search \"${query.trim()}\"", alignEnd = true)
        Column(Modifier.padding(start = 8.dp, end = 8.dp, bottom = 12.dp)) {
            for (target in targets) {
                ActionRow(
                    iconRes = R.drawable.ic_search,
                    text = target.label,
                    // Installed apps show their own icon; providers keep the magnifier.
                    leading = target.appIconKey()?.let { key -> { KeyIcon(key, vm, 24.dp, fallbackRes = R.drawable.ic_search) } },
                    onClick = { onPick(target) },
                )
            }
        }
    }
}

/** Picks the default search target (Settings > Search). Choosing one saves it and closes the dialog. */
@Composable
fun DefaultSearchDialog(
    targets: List<SearchTarget>,
    vm: AppListViewModel,
    selectedKey: String,
    onSelect: (SearchTarget) -> Unit,
    onDismiss: () -> Unit,
) {
    SettingsDialogFrame(title = "Default search", onDismiss = onDismiss) {
        for (target in targets) {
            DialogOptionRow(target.label, target.key == selectedKey, { onSelect(target) }) {
                Box(Modifier.size(28.dp)) {
                    if (target is WebSearchApp) {
                        KeyIcon(target.appIconKey(), vm, 28.dp, fallbackRes = R.drawable.ic_open_in_new)
                    } else {
                        RoundButtonGlyph(R.drawable.ic_search)
                    }
                }
            }
        }
    }
}

/** All search targets in a fixed order (providers, then apps), for the Default search picker. */
@Composable
fun rememberSearchCatalog(vm: AppListViewModel): List<SearchTarget> {
    val apps by vm.webSearchApps.collectAsState()
    return remember(apps) { WebSearch.catalog(apps) }
}

/** The default search target (Google unless changed in Settings > Search). */
@Composable
fun rememberDefaultSearchTarget(vm: AppListViewModel): SearchTarget {
    val key by vm.defaultSearch.collectAsState()
    val apps by vm.webSearchApps.collectAsState()
    return remember(key, apps) { WebSearch.defaultTarget(apps, key) }
}

/** Runs [query] with the default search target, then [onRan] (which clears the query). */
@Composable
fun rememberRunDefaultSearch(vm: AppListViewModel): (query: String, onRan: () -> Unit) -> Unit {
    val target = rememberDefaultSearchTarget(vm)
    return remember(vm, target) {
        { query, onRan ->
            if (query.isNotBlank()) {
                vm.runWebSearch(target, query)
                onRan()
            }
        }
    }
}

/** Shows [SearchOptionsDialog] while [visible]; picking a target runs [query] there and clears it. */
@Composable
fun SearchTargetsOverlay(
    visible: Boolean,
    setVisible: (Boolean) -> Unit,
    query: String,
    vm: AppListViewModel,
    onRan: () -> Unit,
) {
    if (!visible) return
    val defaultKey by vm.defaultSearch.collectAsState()
    val targets = rememberSearchTargets(vm, defaultKey)
    SearchOptionsDialog(
        query = query,
        targets = targets,
        vm = vm,
        onPick = {
            setVisible(false)
            vm.runWebSearch(it, query)
            onRan()
        },
        onDismiss = { setVisible(false) },
    )
}

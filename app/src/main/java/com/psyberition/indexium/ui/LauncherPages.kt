package com.psyberition.indexium.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.psyberition.indexium.R
import com.psyberition.indexium.data.History
import com.psyberition.indexium.data.SearchApp
import com.psyberition.indexium.data.SearchButtonTap
import com.psyberition.indexium.data.searchButtonTap

/**
 * The launcher's main screen: recent launches (apps, contacts, shortcuts), most recent at the
 * bottom right. The search pill does the full search (apps plus contacts and shortcuts when
 * enabled); while a query is typed the results replace the history and hug the bottom.
 *
 * The round button opens the app drawer on tap and Settings on long-press.
 */
@Composable
fun HistoryScreen(
    viewModel: AppListViewModel,
    query: String,
    onQueryChange: (String) -> Unit,
    resetTick: Int,
    iconEpoch: Int,
    iconLarge: Boolean,
    coloredCards: Boolean,
    searchBarHeight: Dp,
    onOpenDrawer: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val directory by viewModel.directory.collectAsState()
    val history by viewModel.history.collectAsState()
    val singleColumn by viewModel.singleColumn.collectAsState()
    val contactsOn by viewModel.contactsEnabled.collectAsState()
    val shortcutsOn by viewModel.shortcutsEnabled.collectAsState()
    val gridState = rememberLazyListState()
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    var overlay by remember { mutableStateOf<Overlay?>(null) }

    val searching = query.isNotBlank()
    val searchResults = remember(directory, query) { if (query.isBlank()) emptyList() else directory.results(query) }
    val historyMax by viewModel.historyMax.collectAsState()
    val iconSize = if (iconLarge) CardIconSizeLarge else CardIconSize

    // The favorites dock: capped to what fits, hidden when empty.
    val favorites by viewModel.favorites.collectAsState()
    val capacity = remember(iconLarge) { viewModel.favoriteCapacity() }
    val dockItems = remember(favorites, capacity) { favorites.take(capacity) }
    // While searching, the search apps bar takes the dock's place.
    val searchApps = rememberSearchAppsBar(viewModel, capacity)
    val showSearchApps = searching && searchApps.isNotEmpty()
    val dockHeight = if (if (searching) showSearchApps else dockItems.isNotEmpty()) cardHeight(iconSize) else 0.dp

    // Back clears the search; with nothing to clear it does nothing (this is the home screen).
    BackHandler {
        if (query.isNotEmpty()) onQueryChange("")
        focusManager.clearFocus(force = true)
        keyboard?.hide()
    }

    // A new query, or coming back to the launcher, starts at the bottom next to the search pill.
    LaunchedEffect(query, resetTick) { gridState.scrollToItem(0) }

    val actions = rememberResultActions(viewModel, setOverlay = { overlay = it }, source = if (searching) MenuSource.Grid else MenuSource.History)
    val runDefaultSearch = rememberRunDefaultSearch(viewModel)
    val hasDefaultSearchApp = rememberDefaultSearchApp(viewModel) != null
    val dockActions = rememberResultActions(viewModel, setOverlay = { overlay = it }, source = MenuSource.Dock)
    HomeOverlays(overlay = overlay, setOverlay = { overlay = it }, vm = viewModel, dir = directory)

    fun runInSearchApp(app: SearchApp) {
        viewModel.runAppSearch(app, query)
        onQueryChange("")
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // What fits on the screen at this icon size, font size and column count, below the top inset and
        // above the search pill (and the dock when it is shown). The keyboard is left out on purpose, so
        // opening it never shortens the history.
        val config = LocalConfiguration.current
        val windowHeight = rememberStableHeight(maxHeight, config.screenWidthDp, config.screenHeightDp, config.fontScale)
        val safeTop = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val cardHeightDp = cardHeight(iconSize)
        val fit = History.fitCount(
            availableDp = (windowHeight - safeTop - TopContentExtraPadding -
                searchAreaHeight(navBottom, searchBarHeight, dockSpace(true, dockHeight))).value,
            cardDp = cardHeightDp.value,
            spacingDp = CardSpacing.value,
            columns = if (singleColumn) 1 else 2,
        )
        LaunchedEffect(fit) { viewModel.reportHistoryFit(fit) }
        val limit = History.limit(historyMax, fit)
        val historyItems = remember(history.items, limit) { history.items.take(limit) }
        val items = if (searching) searchResults else historyItems
        // The history scrolls only when it may hold more than fits; search results always scroll.
        val scrollEnabled = searching || History.scrolls(limit, fit)

        ListPageFrame(
            searchBarHeight = searchBarHeight,
            dockHeight = dockHeight,
            dock = {
                if (searching) {
                    SearchAppsBar(
                        apps = searchApps,
                        coloredCards = coloredCards,
                        iconSize = iconSize,
                        capacity = capacity,
                        actions = dockActions,
                        iconEpoch = iconEpoch,
                        onPick = ::runInSearchApp,
                        onLongPress = { overlay = Overlay.SearchAppMenu(it.packageName) },
                    )
                } else FavoritesDock(
                    items = dockItems,
                    coloredCards = coloredCards,
                    iconSize = iconSize,
                    actions = dockActions,
                    iconEpoch = iconEpoch,
                )
            },
            bottomBar = {
                BottomBar(
                    query = query,
                    onQueryChange = onQueryChange,
                    hint = when {
                        contactsOn && shortcutsOn -> "Search everything"
                        contactsOn -> "Search apps and contacts"
                        shortcutsOn -> "Search apps and shortcuts"
                        else -> "Search apps"
                    },
                    buttonDescription = "App drawer (hold for Settings)",
                    onButton = onOpenDrawer,
                    onButtonLongClick = onOpenSettings,
                    idleIcon = { SplitDrawerSettingsIcon() },
                    onSearch = {
                        when (searchButtonTap(query, hasTopResult = items.isNotEmpty(), searchAppWhenEmpty = hasDefaultSearchApp)) {
                            SearchButtonTap.OpenTopResult -> items.firstOrNull()?.let(actions.onClick)
                            SearchButtonTap.DefaultSearchApp -> runDefaultSearch(query) { onQueryChange("") }
                            SearchButtonTap.Nothing -> Unit
                        }
                    },
                    searchDescription = "Open top result or search in the default search app",
                )
            },
        ) { frost, padding ->
            Box(Modifier.fillMaxSize()) {
                ResultList(
                    items = items,
                    actions = actions,
                    iconEpoch = iconEpoch,
                    iconSize = iconSize,
                    state = gridState,
                    modifier = frost,
                    contentPadding = padding,
                    singleColumn = singleColumn,
                    userScrollEnabled = scrollEnabled,
                    selectedKey = (overlay as? Overlay.Menu)?.item?.key,
                )
                if (!searching && items.isEmpty() && history.ready) EmptyHistory(Modifier.align(Alignment.BottomCenter), padding)
            }
        }
    }
}

/** A quiet hint above the search pill while there is nothing in the history yet. */
@Composable
private fun EmptyHistory(modifier: Modifier, padding: PaddingValues) {
    Text(
        text = "Nothing launched yet.\nApps, contacts and shortcuts you open will show up here.",
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 32.dp, end = 32.dp, bottom = padding.calculateBottomPadding() + 24.dp),
        color = Color.White.copy(alpha = 0.55f),
        style = MaterialTheme.typography.bodyMedium.copy(shadow = LabelShadow),
        textAlign = TextAlign.Center,
    )
}

/**
 * The app drawer: every app, alphabetical, bottom-up. The search only looks at apps. The round
 * button (and system Back) returns to the history page; holding the round button opens Settings,
 * like holding the drawer button on the History page.
 */
@Composable
fun AppDrawerScreen(
    viewModel: AppListViewModel,
    iconEpoch: Int,
    iconLarge: Boolean,
    coloredCards: Boolean,
    searchBarHeight: Dp,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val directory by viewModel.directory.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    val gridState = rememberLazyListState()
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    var overlay by remember { mutableStateOf<Overlay?>(null) }

    // Tag edit mode: tapping an app adds it to the tag (or takes it out) instead of opening it.
    val editingTag by viewModel.editingTag.collectAsState()
    val tagBook by viewModel.tagBook.collectAsState()
    val editing = editingTag != null
    val pickedKeys = remember(tagBook, editingTag) { editingTag?.let { tagBook.appsWith(it) }.orEmpty() }
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current

    val items = remember(directory, query) { directory.appResults(query) }
    val singleColumn by viewModel.singleColumn.collectAsState()

    val back = {
        focusManager.clearFocus(force = true)
        keyboard?.hide()
        onBack()
    }
    BackHandler(onBack = back)
    // Back leaves tag editing first (staying in the drawer).
    val doneEditing = {
        focusManager.clearFocus(force = true)
        keyboard?.hide()
        viewModel.stopTagEdit()
    }
    BackHandler(enabled = editing, onBack = doneEditing)
    LaunchedEffect(query) { gridState.scrollToItem(0) }

    val menuActions = rememberResultActions(viewModel, setOverlay = { overlay = it }, source = MenuSource.Grid)
    val actions = if (!editing) menuActions else remember(menuActions, viewModel) {
        ResultActions(
            cachedIcon = menuActions.cachedIcon,
            loadIcon = menuActions.loadIcon,
            cachedBadge = menuActions.cachedBadge,
            loadBadge = menuActions.loadBadge,
            onClick = { item ->
                if (item is AppItem) {
                    haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                    viewModel.toggleInEditedTag(item.app)
                }
            },
            onLongClick = {},
        )
    }
    HomeOverlays(overlay = overlay, setOverlay = { overlay = it }, vm = viewModel, dir = directory)
    val runDefaultSearch = rememberRunDefaultSearch(viewModel)
    val hasDefaultSearchApp = rememberDefaultSearchApp(viewModel) != null
    // The search apps bar, in the same spot above the pill as History's dock.
    val iconSize = if (iconLarge) CardIconSizeLarge else CardIconSize
    val capacity = remember(iconLarge) { viewModel.favoriteCapacity() }
    val searchApps = rememberSearchAppsBar(viewModel, capacity)
    val showSearchApps = !editing && query.isNotBlank() && searchApps.isNotEmpty()

    ListPageFrame(
        searchBarHeight = searchBarHeight,
        dockHeight = if (editing) TagBannerHeight else if (showSearchApps) cardHeight(iconSize) else 0.dp,
        dock = if (!editing && !showSearchApps) null else ({
            if (editing) {
                TagEditBanner(editingTag.orEmpty(), pickedKeys.size, onDone = doneEditing)
            } else SearchAppsBar(
                apps = searchApps,
                coloredCards = coloredCards,
                iconSize = iconSize,
                capacity = capacity,
                actions = actions,
                iconEpoch = iconEpoch,
                onPick = { app ->
                    viewModel.runAppSearch(app, query)
                    query = ""
                },
                onLongPress = { overlay = Overlay.SearchAppMenu(it.packageName) },
            )
        }),
        bottomBar = {
            BottomBar(
                query = query,
                onQueryChange = { query = it },
                hint = "Search apps",
                buttonDescription = if (editing) "Done editing tag" else "Back (hold for Settings)",
                onButton = if (editing) doneEditing else back,
                onButtonLongClick = if (editing) null else onOpenSettings,
                idleIcon = { RoundButtonGlyph(if (editing) R.drawable.ic_check else R.drawable.ic_back) },
                onSearch = {
                    if (editing) return@BottomBar
                    when (searchButtonTap(query, hasTopResult = items.isNotEmpty(), searchAppWhenEmpty = hasDefaultSearchApp)) {
                        SearchButtonTap.OpenTopResult -> items.firstOrNull()?.let(actions.onClick)
                        SearchButtonTap.DefaultSearchApp -> runDefaultSearch(query) { query = "" }
                        SearchButtonTap.Nothing -> Unit
                    }
                },
                searchDescription = "Open top app or search in the default search app",
            )
        },
    ) { frost, padding ->
        ResultList(
            items = items,
            actions = actions,
            iconEpoch = iconEpoch,
            iconSize = iconSize,
            state = gridState,
            modifier = frost,
            contentPadding = padding,
            singleColumn = singleColumn,
            selectedKey = (overlay as? Overlay.Menu)?.item?.key,
            selectedKeys = if (editing) pickedKeys else emptySet(),
            arriveOnOpen = true,
        )
    }
}

/** Taps and long-presses of result cards, shared by the history page and the drawer. */
@Composable
private fun rememberResultActions(
    vm: AppListViewModel,
    setOverlay: (Overlay?) -> Unit,
    source: MenuSource,
): ResultActions {
    val currentSetOverlay by androidx.compose.runtime.rememberUpdatedState(setOverlay)
    return remember(vm, source) {
        ResultActions(
            cachedIcon = vm::cachedIcon,
            loadIcon = vm::loadIcon,
            cachedBadge = vm::cachedBadge,
            loadBadge = vm::loadBadge,
            onClick = { item ->
                when (item) {
                    is AppItem -> vm.launch(item.app)
                    is ShortcutItem -> vm.launchShortcut(item.shortcut)
                    is ContactItem -> currentSetOverlay(Overlay.Card(item.contact.key))
                }
            },
            onLongClick = { currentSetOverlay(Overlay.Menu(it, source)) },
        )
    }
}

/**
 * The tallest [current] seen for this screen configuration. The window can shrink while the keyboard is up
 * (adjustResize), and the history must not shorten then; a new window size or font size starts over.
 */
@Composable
private fun rememberStableHeight(current: Dp, vararg configKeys: Any): Dp {
    val best = remember(*configKeys) { FloatArray(1) }
    if (current.value > best[0]) best[0] = current.value
    return best[0].dp
}

package com.psyberition.indexium

import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowInsetsController
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.core.view.WindowCompat
import com.psyberition.indexium.data.IconPacks
import com.psyberition.indexium.data.Wallpapers
import kotlinx.coroutines.launch
import com.psyberition.indexium.ui.WallpaperTargetDialog
import com.psyberition.indexium.data.SurfaceStyle
import com.psyberition.indexium.data.SearchButtonTap
import com.psyberition.indexium.data.searchButtonTap
import com.psyberition.indexium.ui.DefaultSearchDialog
import com.psyberition.indexium.ui.RoundButtonGlyph
import com.psyberition.indexium.ui.rememberDefaultSearchApp
import com.psyberition.indexium.ui.rememberSearchApps
import com.psyberition.indexium.ui.rememberEnabledSearchApps
import com.psyberition.indexium.ui.rememberEnabledSearchAppList
import com.psyberition.indexium.ui.SearchAppsDialog
import com.psyberition.indexium.ui.AppInfo
import com.psyberition.indexium.ui.AppListViewModel
import com.psyberition.indexium.ui.AppDrawerScreen
import com.psyberition.indexium.ui.BottomBar
import com.psyberition.indexium.ui.HistoryMaxDialog
import com.psyberition.indexium.ui.LauncherDefaultDialog
import com.psyberition.indexium.ui.ASK_LABEL
import com.psyberition.indexium.data.ContactAction
import com.psyberition.indexium.data.ActionOption
import com.psyberition.indexium.ui.HistoryScreen
import com.psyberition.indexium.ui.CardIconSize
import com.psyberition.indexium.ui.CardIconSizeLarge
import com.psyberition.indexium.ui.cardHeight
import com.psyberition.indexium.ui.SearchBarBottomMargin
import com.psyberition.indexium.ui.DockGap
import com.psyberition.indexium.ui.CreditsPage
import com.psyberition.indexium.update.AppUpdater
import com.psyberition.indexium.update.Updaters
import com.psyberition.indexium.ui.ProvideMotion
import com.psyberition.indexium.ui.ResetHistoryDialog
import com.psyberition.indexium.ui.FactoryResetDialog
import com.psyberition.indexium.data.AppLifecycle
import com.psyberition.indexium.data.FactoryReset
import com.psyberition.indexium.ui.IconPackDialog
import com.psyberition.indexium.ui.IconShapeDialog
import com.psyberition.indexium.ui.IndexiumTheme
import com.psyberition.indexium.ui.LocalSurface
import com.psyberition.indexium.ui.LocalHandedness
import com.psyberition.indexium.ui.Handedness
import com.psyberition.indexium.ui.rememberSurfacePalette
import com.psyberition.indexium.ui.SurfaceStyleDialog
import com.psyberition.indexium.ui.HomeItem
import com.psyberition.indexium.ui.HomeOverlays
import com.psyberition.indexium.ui.ContactItem
import com.psyberition.indexium.ui.AppItem
import com.psyberition.indexium.ui.ShortcutItem
import com.psyberition.indexium.ui.Overlay
import com.psyberition.indexium.ui.ResultActions
import com.psyberition.indexium.ui.ResultList
import com.psyberition.indexium.ui.searchBarHeight
import com.psyberition.indexium.ui.ListPageFrame
import com.psyberition.indexium.ui.SettingId
import com.psyberition.indexium.ui.SettingKind
import com.psyberition.indexium.ui.SettingsDialog
import com.psyberition.indexium.ui.TagManagerDialog
import com.psyberition.indexium.ui.SettingsHandlers
import com.psyberition.indexium.ui.SettingsList
import com.psyberition.indexium.ui.buildSettingEntries
import com.psyberition.indexium.ui.filterSettings
import com.psyberition.indexium.ui.rememberIconPacks

private enum class Page { Home, Drawer, Settings, Credits }

/**
 * The HOME activity over the wallpaper: the history page (main screen), the app drawer, Settings
 * and the credits page.
 */
class MainActivity : ComponentActivity() {

    private val viewModel: AppListViewModel by viewModels()

    /** Self-updater in the GitHub build, a no-op in the Play build. */
    private val updater by lazy { Updaters.get(this) }

    /** Bumped whenever the launcher comes back to the foreground or Home is pressed again. */
    private val homeResetCount = mutableIntStateOf(0)

    /** Bumped on every resume, so screens can refresh state such as "is the default launcher". */
    private val resumeTick = mutableIntStateOf(0)

    /** Set before sending the user to a system screen, so coming back doesn't jump to the app list. */
    private var skipNextHomeReset = false

    private val roleRequest =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { resumeTick.intValue++ }

    private val contactsPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                viewModel.setContactsEnabled(true)
            } else {
                viewModel.setContactsEnabled(false)
                Toast.makeText(
                    this,
                    "Contacts stay off: Indexium needs permission to read your contacts",
                    Toast.LENGTH_LONG,
                ).show()
            }
        }

    /** Switches contacts search on (asking for READ_CONTACTS first if needed) or off. */
    private fun toggleContacts() {
        if (viewModel.contactsEnabled.value) {
            viewModel.setContactsEnabled(false)
        } else if (viewModel.hasContactsPermission()) {
            viewModel.setContactsEnabled(true)
        } else {
            skipNextHomeReset = true
            contactsPermission.launch(android.Manifest.permission.READ_CONTACTS)
        }
    }

    private fun toggleShortcuts() {
        val on = !viewModel.shortcutsEnabled.value
        viewModel.setShortcutsEnabled(on)
        if (on && !isDefaultLauncher()) {
            Toast.makeText(this, "Shortcuts need Indexium to be your default launcher", Toast.LENGTH_LONG).show()
        }
    }

    /** The tutorial's shortcuts button: switches the setting on, and asks for the home role the shortcuts need. */
    private fun turnOnShortcutsFromTutorial() {
        if (!viewModel.shortcutsEnabled.value) viewModel.setShortcutsEnabled(true)
        if (!isDefaultLauncher()) openDefaultLauncherSettings()
    }

    /** Locks the launcher to portrait, or lets the system decide when [forcePortrait] is off. */
    private fun applyOrientation(forcePortrait: Boolean) {
        requestedOrientation = if (forcePortrait) {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    override fun onResume() {
        super.onResume()
        keepSystemBarIconsLight()
        viewModel.refreshSources()
        viewModel.refreshSingleColumnDefault()
        viewModel.refreshLargeIconsDefault()
        updater.onResume()
        resumeTick.intValue++
        // Coming back from the uninstall prompt or App info is not "coming home": stay on the current page.
        val fromSystemScreen = viewModel.consumeReturningFromSystemScreen()
        if (skipNextHomeReset || fromSystemScreen) skipNextHomeReset = false else homeResetCount.intValue++
    }

    private fun isDefaultLauncher(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roles = getSystemService(RoleManager::class.java)
            if (roles.isRoleAvailable(RoleManager.ROLE_HOME)) return roles.isRoleHeld(RoleManager.ROLE_HOME)
        }
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return packageManager.resolveActivity(home, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName == packageName
    }

    /**
     * Opens the system's choose-default-home flow: the role dialog on Android 10+, otherwise (or
     * if Indexium already is the default, to let the user change it) the Home settings screen.
     */
    private fun openDefaultLauncherSettings() {
        skipNextHomeReset = true
        val asked = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && runCatching {
            val roles = getSystemService(RoleManager::class.java)
            if (roles.isRoleAvailable(RoleManager.ROLE_HOME) && !roles.isRoleHeld(RoleManager.ROLE_HOME)) {
                roleRequest.launch(roles.createRequestRoleIntent(RoleManager.ROLE_HOME))
                true
            } else {
                false
            }
        }.getOrDefault(false)
        if (asked) return
        try {
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            skipNextHomeReset = false
            Toast.makeText(this, "Couldn't open the home app settings", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // Home pressed while already on the home screen (singleTask).
        homeResetCount.intValue++
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) keepSystemBarIconsLight()
    }

    /** Forces light status/navigation bar icons and disables the system's contrast scrims. */
    private fun keepSystemBarIconsLight() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.setSystemBarsAppearance(
                0,
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                    WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Draw edge to edge without androidx's enableEdgeToEdge, so nothing it installs (such as
        // its API 35 protection layout or its configuration-change re-setup) can touch the bars.
        // The theme pins light icons and turns off contrast enforcement (see themes.xml).
        WindowCompat.setDecorFitsSystemWindows(window, false)
        @Suppress("DEPRECATION")
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        @Suppress("DEPRECATION")
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        keepSystemBarIconsLight()
        applyOrientation(viewModel.forcePortrait.value)

        setContent {
            IndexiumTheme {
              ProvideMotion {
                val surfaceStyle by viewModel.surfaceStyle.collectAsState()
                val leftHanded by viewModel.leftHanded.collectAsState()
                CompositionLocalProvider(
                    LocalSurface provides rememberSurfacePalette(surfaceStyle),
                    LocalHandedness provides if (leftHanded) Handedness.Left else Handedness.Right,
                ) {
                val focusManager = LocalFocusManager.current
                val keyboard = LocalSoftwareKeyboardController.current
                var page by rememberSaveable { mutableStateOf(Page.Home) }
                val iconStyle by viewModel.iconStyle.collectAsState()
                val iconEpoch by viewModel.iconEpoch.collectAsState()
                val compactSearchBar by viewModel.compactSearchBar.collectAsState()
                val forcePortrait by viewModel.forcePortrait.collectAsState()
                LaunchedEffect(forcePortrait) { applyOrientation(forcePortrait) }
                val barHeight = searchBarHeight(iconStyle.large, compactSearchBar)
                val appInfo = remember {
                    val info = packageManager.getPackageInfo(packageName, 0)
                    AppInfo(
                        name = getString(R.string.app_name),
                        versionName = info.versionName.orEmpty(),
                        versionCode = androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(info),
                        packageName = packageName,
                    )
                }

                val resetCount = homeResetCount.intValue
                var query by rememberSaveable { mutableStateOf("") }
                // Choosing a tag to edit (from Settings or an app's tag dialog) opens the app drawer in edit mode.
                val editingTag by viewModel.editingTag.collectAsState()
                LaunchedEffect(editingTag) {
                    if (editingTag != null && page != Page.Drawer) {
                        page = Page.Drawer
                        query = ""
                    }
                }
                LaunchedEffect(resetCount) {
                    if (resetCount > 0) {
                        viewModel.stopTagEdit()
                        page = Page.Home
                        query = ""
                        focusManager.clearFocus(force = true)
                        keyboard?.hide()
                    }
                }

                Box {
                AnimatedContent(
                    targetState = page,
                    transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
                    label = "page",
                ) { target ->
                when (target) {
                    Page.Home -> HistoryScreen(
                        viewModel = viewModel,
                        query = query,
                        onQueryChange = { query = it },
                        resetTick = resetCount,
                        iconEpoch = iconEpoch,
                        iconLarge = iconStyle.large,
                        coloredCards = iconStyle.coloredCards,
                        searchBarHeight = barHeight,
                        onOpenDrawer = {
                            focusManager.clearFocus(force = true)
                            keyboard?.hide()
                            page = Page.Drawer
                        },
                        onOpenSettings = {
                            focusManager.clearFocus(force = true)
                            keyboard?.hide()
                            page = Page.Settings
                        },
                    )
                    Page.Drawer -> AppDrawerScreen(
                        viewModel = viewModel,
                        iconEpoch = iconEpoch,
                        iconLarge = iconStyle.large,
                        coloredCards = iconStyle.coloredCards,
                        searchBarHeight = barHeight,
                        onBack = { page = Page.Home },
                        onOpenSettings = {
                            focusManager.clearFocus(force = true)
                            keyboard?.hide()
                            page = Page.Settings
                        },
                    )
                    Page.Settings -> {
                        val resume = resumeTick.intValue
                        SettingsScreen(
                            viewModel = viewModel,
                            app = appInfo,
                            isDefaultLauncher = remember(resume) { isDefaultLauncher() },
                            resumeTick = resume,
                            onBack = { page = Page.Home },
                            onOpenCredits = { page = Page.Credits },
                            onSetDefault = ::openDefaultLauncherSettings,
                            onToggleContacts = ::toggleContacts,
                            onToggleShortcuts = ::toggleShortcuts,
                            onLeaveForSystemScreen = { skipNextHomeReset = true },
                            compactSearchBar = compactSearchBar,
                            barHeight = barHeight,
                            surfaceStyle = surfaceStyle,
                            updater = updater,
                        )
                    }
                    Page.Credits -> {
                        BackHandler { page = Page.Settings }
                        CreditsPage(
                            app = appInfo,
                            onBack = { page = Page.Settings },
                        )
                    }
                }
                }
                // Keep the update prompt above the search pill, the dock spot above it and the keyboard / navigation bar.
                val promptBottomInset = WindowInsets.ime.union(WindowInsets.navigationBars)
                    .asPaddingValues().calculateBottomPadding()
                val promptDockReserve = cardHeight(if (iconStyle.large) CardIconSizeLarge else CardIconSize) + DockGap
                updater.Prompt(
                    bottomClearance = promptBottomInset + SearchBarBottomMargin + barHeight + promptDockReserve,
                )
                val tutorial by viewModel.tutorial.collectAsState()
                LaunchedEffect(Unit) { viewModel.showTutorialIfUnseen(com.psyberition.indexium.data.TutorialStore.BASICS) }
                val contactsOn by viewModel.contactsEnabled.collectAsState()
                val shortcutsOn by viewModel.shortcutsEnabled.collectAsState()
                // The tutorial's "Choose favorites" and "Choose icon pack" pickers, shown over the tutorial.
                var tutorialPicker by rememberSaveable { mutableStateOf<com.psyberition.indexium.ui.TutorialAction?>(null) }
                val tutorialPacks = if (tutorial != null) {
                    rememberIconPacks(resumeTick.intValue, viewModel::cachedIconPacks) { viewModel.installedIconPacks() }
                } else null
                val tutorialFavorites by viewModel.favorites.collectAsState()
                val tutorialIconPack by viewModel.iconPack.collectAsState()
                tutorial?.let { id ->
                    com.psyberition.indexium.ui.TutorialOverlay(
                        id = id,
                        onFinish = { tutorialPicker = null; viewModel.finishTutorial() },
                        contactsOn = contactsOn,
                        shortcutsOn = shortcutsOn,
                        onTurnOn = { action ->
                            when (action) {
                                com.psyberition.indexium.ui.TutorialAction.Contacts -> if (!contactsOn) toggleContacts()
                                com.psyberition.indexium.ui.TutorialAction.Shortcuts -> turnOnShortcutsFromTutorial()
                                com.psyberition.indexium.ui.TutorialAction.Favorites,
                                com.psyberition.indexium.ui.TutorialAction.IconPack -> tutorialPicker = action
                            }
                        },
                        favoritesCount = tutorialFavorites.size,
                        iconPacksAvailable = !tutorialPacks.isNullOrEmpty(),
                        iconPackLabel = tutorialIconPack?.let { IconPacks.label(this@MainActivity, it) },
                    )
                    if (tutorialPicker == com.psyberition.indexium.ui.TutorialAction.Favorites) {
                        val directory by viewModel.directory.collectAsState()
                        val favoriteKeys by viewModel.favoriteKeys.collectAsState()
                        val apps = remember(directory) { directory.appResults("") }
                        com.psyberition.indexium.ui.FavoritesPickerDialog(
                            apps = apps,
                            isFavorite = { viewModel.isFavorite(it, favoriteKeys) },
                            onToggle = { if (viewModel.isFavorite(it, favoriteKeys)) viewModel.removeFavorite(it) else viewModel.addFavorite(it) },
                            onDismiss = { tutorialPicker = null },
                            vm = viewModel,
                            iconEpoch = iconEpoch,
                        )
                    } else if (tutorialPicker == com.psyberition.indexium.ui.TutorialAction.IconPack) {
                        IconPackDialog(
                            packs = tutorialPacks,
                            selected = tutorialIconPack,
                            onSelect = {
                                viewModel.setIconPack(it)
                                tutorialPicker = null
                            },
                            onDismiss = { tutorialPicker = null },
                        )
                    }
                }
                }
                }
              }
            }
        }
    }
}

/**
 * The settings page. Laid out exactly like the apps page (same grid, cards, frost and bottom
 * bar); the search filters the settings and the round button goes back to the history page.
 */
@Composable
private fun SettingsScreen(
    viewModel: AppListViewModel,
    app: AppInfo,
    isDefaultLauncher: Boolean,
    resumeTick: Int,
    onBack: () -> Unit,
    onOpenCredits: () -> Unit,
    onSetDefault: () -> Unit,
    onToggleContacts: () -> Unit,
    onToggleShortcuts: () -> Unit,
    onLeaveForSystemScreen: () -> Unit,
    compactSearchBar: Boolean,
    barHeight: Dp,
    surfaceStyle: SurfaceStyle,
    updater: AppUpdater,
) {
    val context = LocalContext.current
    val updateRows = updater.settingRows()
    val style by viewModel.iconStyle.collectAsState()
    val contactsOn by viewModel.contactsEnabled.collectAsState()
    val shortcutsOn by viewModel.shortcutsEnabled.collectAsState()
    val shortcutsAccess by viewModel.shortcutsAccess.collectAsState()
    val iconPack by viewModel.iconPack.collectAsState()
    val iconPackLabel = remember(iconPack) { iconPack?.let { IconPacks.label(context, it) } ?: "System icons" }
    val defaultSearchTarget = rememberDefaultSearchApp(viewModel)
    val defaultSearchLabel = defaultSearchTarget?.label ?: "None"
    val searchCatalog = rememberSearchApps(viewModel)
    val enabledSearchApps = rememberEnabledSearchApps(viewModel)
    val enabledSearchAppList = rememberEnabledSearchAppList(viewModel)
    val searchAppsSummary = "${enabledSearchAppList.size} of ${searchCatalog.size} shown"

    var query by rememberSaveable { mutableStateOf("") }
    var dialog by rememberSaveable { mutableStateOf<SettingsDialog?>(null) }
    val gridState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    // The photo picked for the wallpaper, waiting for the Home / Lock / Both choice.
    var pickedWallpaper by rememberSaveable { mutableStateOf<Uri?>(null) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            pickedWallpaper = uri
            dialog = SettingsDialog.WallpaperTarget
        }
    }
    val packs = rememberIconPacks(resumeTick, viewModel::cachedIconPacks) { viewModel.installedIconPacks() }

    val excludeFavorites by viewModel.excludeFavorites.collectAsState()
    val historyMax by viewModel.historyMax.collectAsState()
    val historyFit by viewModel.historyFit.collectAsState()
    val launcherDefaults by viewModel.launcherDefaults.collectAsState()
    val callDefaultLabel = remember(launcherDefaults.call) { launcherDefaults.call?.let(viewModel::packageLabel) ?: ASK_LABEL }
    val messageDefaultLabel = remember(launcherDefaults.message) { launcherDefaults.message?.let(viewModel::packageLabel) ?: ASK_LABEL }
    var defaultChoices by remember { mutableStateOf<List<ActionOption>?>(null) }
    val forcePortrait by viewModel.forcePortrait.collectAsState()
    val singleColumn by viewModel.singleColumn.collectAsState()
    val leftHanded by viewModel.leftHanded.collectAsState()
    val tagBook by viewModel.tagBook.collectAsState()
    val tagsSummary = when (val n = tagBook.names.size) { 0 -> "None yet"; 1 -> "1 tag"; else -> "$n tags" }
    val all = remember(tagsSummary, isDefaultLauncher, iconPackLabel, style, app, contactsOn, shortcutsOn, shortcutsAccess, compactSearchBar, forcePortrait, singleColumn, leftHanded, excludeFavorites, historyMax, historyFit, surfaceStyle, defaultSearchLabel, searchAppsSummary, updateRows, callDefaultLabel, messageDefaultLabel) {
        buildSettingEntries(
            isDefaultLauncher, iconPackLabel, style, app, contactsOn, shortcutsOn, shortcutsAccess, compactSearchBar,
            forcePortrait, singleColumn, leftHanded, excludeFavorites, historyMax, surfaceStyle, defaultSearchLabel, searchAppsSummary, updateRows,
            historyFit, callDefaultLabel, messageDefaultLabel, tagsSummary,
        )
    }
    val visible = remember(all, query) { filterSettings(all, query) }
    val topSetting = remember(visible, query) {
        if (query.isBlank()) null else visible.firstOrNull { it.kind != SettingKind.Header }
    }


    // The search-options dialog is its own window and handles Back itself.
    BackHandler(onBack = onBack)
    LaunchedEffect(query) { gridState.scrollToItem(0) }

    when (dialog) {
        SettingsDialog.IconPack -> IconPackDialog(
            packs = packs,
            selected = iconPack,
            onSelect = {
                viewModel.setIconPack(it)
                dialog = null
            },
            onDismiss = { dialog = null },
        )
        SettingsDialog.HistoryMax -> HistoryMaxDialog(
            current = historyMax,
            fit = historyFit,
            onSave = {
                viewModel.setHistoryMax(it)
                dialog = null
            },
            onDismiss = { dialog = null },
        )
        SettingsDialog.DefaultCall, SettingsDialog.DefaultMessage -> {
            val action = if (dialog == SettingsDialog.DefaultCall) ContactAction.Call else ContactAction.Message
            LaunchedEffect(action) {
                defaultChoices = null
                defaultChoices = viewModel.launcherDefaultChoices(action)
            }
            LauncherDefaultDialog(
                action = action,
                selected = launcherDefaults.packageFor(action),
                choices = defaultChoices,
                vm = viewModel,
                onSelect = {
                    viewModel.setLauncherDefault(action, it)
                    dialog = null
                },
                onDismiss = { dialog = null },
            )
        }
        SettingsDialog.IconShape -> IconShapeDialog(
            selected = style.shape,
            onSelect = {
                viewModel.setIconShape(it)
                dialog = null
            },
            onDismiss = { dialog = null },
        )
        SettingsDialog.SurfaceStyle -> SurfaceStyleDialog(
            selected = surfaceStyle,
            onSelect = {
                viewModel.setSurfaceStyle(it)
                dialog = null
            },
            onDismiss = { dialog = null },
        )
        SettingsDialog.ResetHistory -> ResetHistoryDialog(
            onConfirm = {
                viewModel.clearHistory()
                dialog = null
                Toast.makeText(context, "History cleared", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { dialog = null },
        )
        SettingsDialog.FactoryReset -> FactoryResetDialog(
            onConfirm = {
                dialog = null
                FactoryReset.wipeAll(context)
                AppLifecycle.restart(context)
            },
            onDismiss = { dialog = null },
        )
        SettingsDialog.DefaultSearch -> DefaultSearchDialog(
            apps = enabledSearchAppList,
            vm = viewModel,
            selectedKey = defaultSearchTarget?.key,
            onSelect = {
                viewModel.setDefaultSearch(it.key)
                dialog = null
            },
            onDismiss = { dialog = null },
        )
        SettingsDialog.SearchApps -> SearchAppsDialog(
            apps = searchCatalog,
            enabled = enabledSearchApps,
            vm = viewModel,
            onToggle = { app, on -> viewModel.setSearchAppEnabled(app.packageName, on) },
            onDismiss = { dialog = null },
        )
        SettingsDialog.Tags -> TagManagerDialog(
            book = tagBook,
            onCreate = viewModel::createTag,
            onRename = viewModel::renameTag,
            onDelete = viewModel::deleteTag,
            onEdit = { tag ->
                dialog = null
                viewModel.startTagEdit(tag)
            },
            onDismiss = { dialog = null },
        )
        SettingsDialog.WallpaperTarget -> WallpaperTargetDialog(
            onSelect = { target ->
                val uri = pickedWallpaper
                dialog = null
                pickedWallpaper = null
                if (uri != null) {
                    scope.launch {
                        val result = Wallpapers.set(context, uri, target)
                        val message = if (result.isSuccess) "Wallpaper set" else "Couldn't set the wallpaper"
                        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onDismiss = {
                dialog = null
                pickedWallpaper = null
            },
        )
        null -> Unit
    }

    val handlers = SettingsHandlers(
        onClick = { id ->
            when (id) {
                SettingId.Reload -> AppLifecycle.restart(context)
                SettingId.FactoryReset -> dialog = SettingsDialog.FactoryReset
                SettingId.ReplayTutorial -> {
                    viewModel.replayBasicsTutorial()
                    onBack()
                }
                SettingId.DefaultLauncher -> onSetDefault()
                SettingId.IconPack -> dialog = SettingsDialog.IconPack
                SettingId.IconShape -> dialog = SettingsDialog.IconShape
                SettingId.HistoryMax -> dialog = SettingsDialog.HistoryMax
                SettingId.DefaultCall -> dialog = SettingsDialog.DefaultCall
                SettingId.DefaultMessage -> dialog = SettingsDialog.DefaultMessage
                SettingId.SurfaceStyle -> dialog = SettingsDialog.SurfaceStyle
                SettingId.DefaultSearch -> dialog = SettingsDialog.DefaultSearch
                SettingId.SearchApps -> dialog = SettingsDialog.SearchApps
                SettingId.Tags -> dialog = SettingsDialog.Tags
                SettingId.LargeIcons -> viewModel.setLargeIcons(!style.large)
                SettingId.ForceShape -> viewModel.setForceShape(!style.force)
                SettingId.ColoredCards -> viewModel.setColoredCards(!style.coloredCards)
                SettingId.CompactSearchBar -> viewModel.setCompactSearchBar(!compactSearchBar)
                SettingId.ForcePortrait -> viewModel.setForcePortrait(!forcePortrait)
                SettingId.SingleColumn -> viewModel.setSingleColumn(!singleColumn)
                SettingId.LeftHanded -> viewModel.setLeftHanded(!leftHanded)
                SettingId.ChangeWallpaper -> {
                    onLeaveForSystemScreen()
                    try {
                        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Change wallpaper"))
                    } catch (_: ActivityNotFoundException) {
                        Toast.makeText(context, "No wallpaper picker found", Toast.LENGTH_SHORT).show()
                    }
                }
                SettingId.PickWallpaper -> {
                    onLeaveForSystemScreen()
                    try {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    } catch (_: ActivityNotFoundException) {
                        Toast.makeText(context, "No photo picker found", Toast.LENGTH_SHORT).show()
                    }
                }
                SettingId.ExcludeFavorites -> viewModel.setExcludeFavorites(!excludeFavorites)
                SettingId.ResetHistory -> dialog = SettingsDialog.ResetHistory
                SettingId.Contacts -> onToggleContacts()
                SettingId.Shortcuts -> onToggleShortcuts()
                SettingId.About -> onOpenCredits()
                else -> updater.onSettingClick(id)
            }
        },
    )

    ListPageFrame(
        searchBarHeight = barHeight,
        bottomBar = {
            BottomBar(
                query = query,
                onQueryChange = { query = it },
                onSearch = {
                    when (searchButtonTap(query, hasTopResult = topSetting != null, searchAppWhenEmpty = false)) {
                        SearchButtonTap.OpenTopResult -> topSetting?.let { handlers.onClick(it.id) }
                        SearchButtonTap.DefaultSearchApp, SearchButtonTap.Nothing -> Unit
                    }
                },
                hint = "Search settings",
                buttonDescription = "Back",
                onButton = onBack,
                idleIcon = { RoundButtonGlyph(R.drawable.ic_back) },
                searchDescription = "Open top setting",
            )
        },
    ) { frost, padding ->
        SettingsList(
            entries = visible,
            handlers = handlers,
            state = gridState,
            modifier = frost,
            contentPadding = padding,
            singleColumn = singleColumn,
        )
    }
}

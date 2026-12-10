package com.psyberition.indexium

import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowInsetsController
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.core.view.WindowCompat
import com.psyberition.indexium.data.IconPacks
import com.psyberition.indexium.ui.AppInfo
import com.psyberition.indexium.ui.AppListViewModel
import com.psyberition.indexium.ui.BottomBar
import com.psyberition.indexium.ui.CardIconSize
import com.psyberition.indexium.ui.CardIconSizeLarge
import com.psyberition.indexium.ui.CreditsPage
import com.psyberition.indexium.ui.IconPackDialog
import com.psyberition.indexium.ui.IconShapeDialog
import com.psyberition.indexium.ui.IndexiumTheme
import com.psyberition.indexium.ui.HomeItem
import com.psyberition.indexium.ui.HomeOverlays
import com.psyberition.indexium.ui.ContactItem
import com.psyberition.indexium.ui.AppItem
import com.psyberition.indexium.ui.ShortcutItem
import com.psyberition.indexium.ui.Overlay
import com.psyberition.indexium.ui.ResultActions
import com.psyberition.indexium.ui.ResultList
import com.psyberition.indexium.ui.ListPageFrame
import com.psyberition.indexium.ui.SettingId
import com.psyberition.indexium.ui.SettingKind
import com.psyberition.indexium.ui.SettingsDialog
import com.psyberition.indexium.ui.SettingsHandlers
import com.psyberition.indexium.ui.SettingsList
import com.psyberition.indexium.ui.buildSettingEntries
import com.psyberition.indexium.ui.filterSettings
import com.psyberition.indexium.ui.rememberIconPacks

private enum class Page { Home, Settings, Credits }

/** The HOME activity: the full app list over the wallpaper, with a search pill at the bottom. */
class MainActivity : ComponentActivity() {

    private val viewModel: AppListViewModel by viewModels()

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

    override fun onResume() {
        super.onResume()
        keepSystemBarIconsLight()
        viewModel.refreshSources()
        resumeTick.intValue++
        if (skipNextHomeReset) skipNextHomeReset = false else homeResetCount.intValue++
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

        setContent {
            IndexiumTheme {
                val focusManager = LocalFocusManager.current
                val keyboard = LocalSoftwareKeyboardController.current
                var page by rememberSaveable { mutableStateOf(Page.Home) }
                val iconStyle by viewModel.iconStyle.collectAsState()
                val iconEpoch by viewModel.iconEpoch.collectAsState()
                val iconPack by viewModel.iconPack.collectAsState()
                val context = LocalContext.current
                val iconPackName = remember(iconPack) { iconPack?.let { IconPacks.label(context, it) } }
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
                LaunchedEffect(resetCount) {
                    if (resetCount > 0) {
                        page = Page.Home
                        query = ""
                        focusManager.clearFocus(force = true)
                        keyboard?.hide()
                    }
                }

                when (page) {
                    Page.Home -> HomeScreen(
                        viewModel = viewModel,
                        query = query,
                        onQueryChange = { query = it },
                        iconEpoch = iconEpoch,
                        iconLarge = iconStyle.large,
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
                        )
                    }
                    Page.Credits -> {
                        BackHandler { page = Page.Settings }
                        CreditsPage(
                            app = appInfo,
                            iconPackName = iconPackName,
                            onBack = { page = Page.Settings },
                        )
                    }
                }
            }
        }
    }
}

/** The apps page: the full app list with a search pill and a settings button at the bottom. */
@Composable
private fun HomeScreen(
    viewModel: AppListViewModel,
    query: String,
    onQueryChange: (String) -> Unit,
    iconEpoch: Int,
    iconLarge: Boolean,
    onOpenSettings: () -> Unit,
) {
    val directory by viewModel.directory.collectAsState()
    val contactsOn by viewModel.contactsEnabled.collectAsState()
    val shortcutsOn by viewModel.shortcutsEnabled.collectAsState()
    val gridState = rememberLazyListState()
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    var overlay by remember { mutableStateOf<Overlay?>(null) }

    // Keyed on the query itself (not captured): every keystroke gets a fresh filter.
    val results = remember(directory, query) { directory.results(query) }

    // Back clears the search first; otherwise it does nothing on the home screen.
    BackHandler {
        if (query.isNotEmpty()) onQueryChange("")
        focusManager.clearFocus(force = true)
        keyboard?.hide()
    }

    // Any new query starts at the bottom of the (reversed) list, next to the search pill.
    LaunchedEffect(query) { gridState.scrollToItem(0) }

    val activate: (HomeItem) -> Unit = remember(viewModel) {
        { item ->
            when (item) {
                is AppItem -> viewModel.launch(item.app)
                is ShortcutItem -> viewModel.launchShortcut(item.shortcut)
                is ContactItem -> overlay = Overlay.Card(item.contact.key)
            }
        }
    }
    val actions = remember(viewModel) {
        ResultActions(
            cachedIcon = viewModel::cachedIcon,
            loadIcon = viewModel::loadIcon,
            cachedBadge = viewModel::cachedBadge,
            loadBadge = viewModel::loadBadge,
            onClick = activate,
            onLongClick = { overlay = Overlay.Menu(it) },
        )
    }

    HomeOverlays(overlay = overlay, setOverlay = { overlay = it }, vm = viewModel, dir = directory)

    ListPageFrame(
        bottomBar = {
            BottomBar(
                query = query,
                onQueryChange = onQueryChange,
                onSearch = { results.firstOrNull()?.let(activate) },
                hint = when {
                    contactsOn && shortcutsOn -> "Search everything"
                    contactsOn -> "Search apps and contacts"
                    shortcutsOn -> "Search apps and shortcuts"
                    else -> "Search apps"
                },
                buttonIcon = R.drawable.ic_menu,
                buttonDescription = "Settings",
                onButton = onOpenSettings,
            )
        },
    ) { frost, padding ->
        ResultList(
            items = results,
            actions = actions,
            iconEpoch = iconEpoch,
            iconSize = if (iconLarge) CardIconSizeLarge else CardIconSize,
            state = gridState,
            modifier = frost,
            contentPadding = padding,
        )
    }
}

/**
 * The settings page. Laid out exactly like the apps page (same grid, cards, frost and bottom
 * bar); the search filters the settings and the round button goes back to the app list.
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
) {
    val context = LocalContext.current
    val style by viewModel.iconStyle.collectAsState()
    val contactsOn by viewModel.contactsEnabled.collectAsState()
    val shortcutsOn by viewModel.shortcutsEnabled.collectAsState()
    val shortcutsAccess by viewModel.shortcutsAccess.collectAsState()
    val iconPack by viewModel.iconPack.collectAsState()
    val iconPackLabel = remember(iconPack) { iconPack?.let { IconPacks.label(context, it) } ?: "System icons" }

    var query by rememberSaveable { mutableStateOf("") }
    var dialog by rememberSaveable { mutableStateOf<SettingsDialog?>(null) }
    val gridState = rememberLazyListState()
    val packs = rememberIconPacks(resumeTick) { viewModel.installedIconPacks() }

    val all = remember(isDefaultLauncher, iconPackLabel, style, app, contactsOn, shortcutsOn, shortcutsAccess) {
        buildSettingEntries(isDefaultLauncher, iconPackLabel, style, app, contactsOn, shortcutsOn, shortcutsAccess)
    }
    val visible = remember(all, query) { filterSettings(all, query) }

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
        SettingsDialog.IconShape -> IconShapeDialog(
            selected = style.shape,
            onSelect = {
                viewModel.setIconShape(it)
                dialog = null
            },
            onDismiss = { dialog = null },
        )
        null -> Unit
    }

    val handlers = SettingsHandlers(
        onClick = { id ->
            when (id) {
                SettingId.Reload -> {
                    viewModel.reloadAll()
                    Toast.makeText(context, "Reloading apps and icons", Toast.LENGTH_SHORT).show()
                }
                SettingId.DefaultLauncher -> onSetDefault()
                SettingId.IconPack -> dialog = SettingsDialog.IconPack
                SettingId.IconShape -> dialog = SettingsDialog.IconShape
                SettingId.LargeIcons -> viewModel.setLargeIcons(!style.large)
                SettingId.ForceShape -> viewModel.setForceShape(!style.force)
                SettingId.Contacts -> onToggleContacts()
                SettingId.Shortcuts -> onToggleShortcuts()
                SettingId.About -> onOpenCredits()
            }
        },
    )

    ListPageFrame(
        bottomBar = {
            BottomBar(
                query = query,
                onQueryChange = { query = it },
                onSearch = { visible.firstOrNull { it.kind != SettingKind.Header }?.let { handlers.onClick(it.id) } },
                hint = "Search settings",
                buttonIcon = R.drawable.ic_back,
                buttonDescription = "Back",
                onButton = onBack,
            )
        },
    ) { frost, padding ->
        SettingsList(
            entries = visible,
            handlers = handlers,
            state = gridState,
            modifier = frost,
            contentPadding = padding,
        )
    }
}

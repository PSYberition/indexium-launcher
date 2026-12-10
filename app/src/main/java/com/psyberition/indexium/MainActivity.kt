package com.psyberition.indexium

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowInsetsController
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.core.view.WindowCompat
import androidx.compose.runtime.collectAsState
import com.psyberition.indexium.ui.AppList
import com.psyberition.indexium.ui.AppListViewModel
import com.psyberition.indexium.ui.CardSpacing
import com.psyberition.indexium.ui.IndexiumTheme
import com.psyberition.indexium.ui.SearchBar
import com.psyberition.indexium.ui.SearchBarBottomMargin
import com.psyberition.indexium.ui.SearchBarHeight
import com.psyberition.indexium.ui.SearchBarSideMargin
import com.psyberition.indexium.ui.BottomFrostExtraHeight
import com.psyberition.indexium.ui.TopFrostExtraHeight
import com.psyberition.indexium.ui.TopContentExtraPadding
import com.psyberition.indexium.ui.edgeFrost
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import com.psyberition.indexium.data.IconPacks
import com.psyberition.indexium.ui.AppInfo
import com.psyberition.indexium.ui.CreditsPage
import com.psyberition.indexium.ui.IconPackPage
import com.psyberition.indexium.ui.MenuButton
import com.psyberition.indexium.ui.SettingsPage
import com.psyberition.indexium.ui.rememberIconPacks
import androidx.compose.ui.platform.LocalContext

private enum class Page { Home, Settings, IconPacks, Credits }

/** The HOME activity: the full app list over the wallpaper, with a search pill at the bottom. */
class MainActivity : ComponentActivity() {

    private val viewModel: AppListViewModel by viewModels()

    /** Bumped whenever the launcher comes back to the foreground or Home is pressed again. */
    private val homeResetCount = mutableIntStateOf(0)

    override fun onResume() {
        super.onResume()
        keepSystemBarIconsLight()
        homeResetCount.intValue++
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
                val apps by viewModel.apps.collectAsState()
                val gridState = rememberLazyGridState()
                val safe = WindowInsets.safeDrawing.asPaddingValues()
                val bottomInset = WindowInsets.ime.union(WindowInsets.navigationBars)
                    .asPaddingValues().calculateBottomPadding()

                // From the screen bottom to the top of the search pill.
                val searchAreaBottom = bottomInset + SearchBarBottomMargin + SearchBarHeight +
                    CardSpacing * 2

                var query by rememberSaveable { mutableStateOf("") }
                val keyboard = LocalSoftwareKeyboardController.current
                val focusManager = LocalFocusManager.current

                var page by rememberSaveable { mutableStateOf(Page.Home) }
                val iconPack by viewModel.iconPack.collectAsState()
                val iconEpoch by viewModel.iconEpoch.collectAsState()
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
                LaunchedEffect(resetCount) {
                    if (resetCount > 0) {
                        page = Page.Home
                        query = ""
                        focusManager.clearFocus(force = true)
                        keyboard?.hide()
                    }
                }

                val filtered by remember(apps) {
                    derivedStateOf {
                        val q = query.trim()
                        if (q.isEmpty()) apps else apps.filter { it.label.contains(q, ignoreCase = true) }
                    }
                }

                // Back clears the search first; otherwise it does nothing on the home screen.
                BackHandler(enabled = page == Page.Home) {
                    if (query.isNotEmpty()) query = ""
                    focusManager.clearFocus(force = true)
                    keyboard?.hide()
                }

                // Back inside settings steps up one level, ending at the launcher.
                BackHandler(enabled = page != Page.Home) {
                    page = if (page == Page.IconPacks || page == Page.Credits) Page.Settings else Page.Home
                }

                // Any new query starts at the bottom of the (reversed) list, next to the search pill.
                LaunchedEffect(query) { gridState.scrollToItem(0) }

                val cachedIcon = remember { viewModel::cachedIcon }
                val loadIcon = remember { viewModel::loadIcon }
                val launch = remember { viewModel::launch }

                if (page == Page.Home) Box(Modifier.fillMaxSize()) {
                    AppList(
                        apps = filtered,
                        cachedIcon = cachedIcon,
                        loadIcon = loadIcon,
                        onAppClick = launch,
                        iconEpoch = iconEpoch,
                        state = gridState,
                        // Top and bottom edge frost is drawn by the grid itself (blurred copy of
                        // its own content), so it needs no separate overlay composables.
                        modifier = Modifier.edgeFrost(
                            topHeight = safe.calculateTopPadding() + TopFrostExtraHeight,
                            bottomHeight = searchAreaBottom + BottomFrostExtraHeight,
                        ),
                        // Reversed grid: bottom padding sits before the first (bottom) row and
                        // keeps it above the search pill; top padding is at the far end, which
                        // scrolls under the top frost.
                        contentPadding = PaddingValues(
                            top = safe.calculateTopPadding() + TopContentExtraPadding,
                            bottom = searchAreaBottom,
                        ),
                    )
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(
                                start = SearchBarSideMargin,
                                end = SearchBarSideMargin,
                                bottom = bottomInset + SearchBarBottomMargin,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SearchBar(
                            query = query,
                            onQueryChange = { query = it },
                            onSearch = { filtered.firstOrNull()?.let(viewModel::launch) },
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(SearchBarSideMargin))
                        MenuButton(onClick = {
                            focusManager.clearFocus(force = true)
                            keyboard?.hide()
                            page = Page.Settings
                        })
                    }
                } else when (page) {
                    Page.Settings -> SettingsPage(
                        iconPackLabel = iconPackName ?: "System icons",
                        app = appInfo,
                        onBack = { page = Page.Home },
                        onOpenIconPacks = { page = Page.IconPacks },
                        onOpenCredits = { page = Page.Credits },
                    )
                    Page.IconPacks -> IconPackPage(
                        packs = rememberIconPacks { viewModel.installedIconPacks() },
                        selected = iconPack,
                        onSelect = viewModel::setIconPack,
                        onBack = { page = Page.Settings },
                    )
                    Page.Credits -> CreditsPage(
                        app = appInfo,
                        iconPackName = iconPackName,
                        onBack = { page = Page.Settings },
                    )
                    Page.Home -> Unit
                }
            }
        }
    }
}

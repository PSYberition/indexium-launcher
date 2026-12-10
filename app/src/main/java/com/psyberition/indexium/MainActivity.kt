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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import com.psyberition.indexium.ui.EdgeFrost
import com.psyberition.indexium.ui.FrostEdge
import com.psyberition.indexium.ui.BottomFrostExtraHeight
import com.psyberition.indexium.ui.TopFrostExtraHeight
import com.psyberition.indexium.ui.TopContentExtraPadding
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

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
                val hazeState = rememberHazeState()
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

                val resetCount = homeResetCount.intValue
                LaunchedEffect(resetCount) {
                    if (resetCount > 0) {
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
                BackHandler(enabled = true) {
                    if (query.isNotEmpty()) query = ""
                    focusManager.clearFocus(force = true)
                    keyboard?.hide()
                }

                Box(Modifier.fillMaxSize()) {
                    AppList(
                        apps = filtered,
                        cachedIcon = viewModel::cachedIcon,
                        loadIcon = viewModel::loadIcon,
                        onAppClick = viewModel::launch,
                        state = gridState,
                        modifier = Modifier.hazeSource(hazeState),
                        // Reversed grid: bottom padding sits before the first (bottom) row and
                        // keeps it above the search pill; top padding is at the far end, which
                        // scrolls under the top frost.
                        contentPadding = PaddingValues(
                            top = safe.calculateTopPadding() + TopContentExtraPadding,
                            bottom = searchAreaBottom,
                        ),
                    )
                    EdgeFrost(
                        hazeState = hazeState,
                        edge = FrostEdge.Bottom,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(searchAreaBottom + BottomFrostExtraHeight),
                    )
                    EdgeFrost(
                        hazeState = hazeState,
                        edge = FrostEdge.Top,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(safe.calculateTopPadding() + TopFrostExtraHeight),
                    )
                    SearchBar(
                        query = query,
                        onQueryChange = { query = it },
                        onSearch = { filtered.firstOrNull()?.let(viewModel::launch) },
                        hazeState = hazeState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(
                                start = SearchBarSideMargin,
                                end = SearchBarSideMargin,
                                bottom = bottomInset + SearchBarBottomMargin,
                            ),
                    )
                }
            }
        }
    }
}

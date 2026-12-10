package com.psyberition.indexium

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.runtime.collectAsState
import com.psyberition.indexium.ui.AppList
import com.psyberition.indexium.ui.AppListViewModel
import com.psyberition.indexium.ui.CardSpacing
import com.psyberition.indexium.ui.IndexiumTheme
import com.psyberition.indexium.ui.StatusBarFrost
import com.psyberition.indexium.ui.StatusBarFrostExtraHeight
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/** The HOME activity. v0 shows the full app list and nothing else, over the wallpaper. */
class MainActivity : ComponentActivity() {

    private val viewModel: AppListViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val transparent = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(transparent),
            navigationBarStyle = SystemBarStyle.dark(transparent),
        )
        setContent {
            IndexiumTheme {
                // Back does nothing on the home screen.
                BackHandler(enabled = true) {}

                val apps by viewModel.apps.collectAsState()
                val hazeState = rememberHazeState()
                val listState = rememberLazyListState()
                val safe = WindowInsets.safeDrawing.asPaddingValues()

                Box(Modifier.fillMaxSize()) {
                    AppList(
                        apps = apps,
                        cachedIcon = viewModel::cachedIcon,
                        loadIcon = viewModel::loadIcon,
                        onAppClick = viewModel::launch,
                        state = listState,
                        modifier = Modifier.hazeSource(hazeState),
                        // Start below the frosted strip; cards scroll up underneath it.
                        contentPadding = PaddingValues(
                            top = safe.calculateTopPadding() + StatusBarFrostExtraHeight + CardSpacing,
                            bottom = safe.calculateBottomPadding() + CardSpacing,
                        ),
                    )
                    StatusBarFrost(
                        hazeState = hazeState,
                        listState = listState,
                        modifier = Modifier.align(Alignment.TopCenter),
                    )
                }
            }
        }
    }
}

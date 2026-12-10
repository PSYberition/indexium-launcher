package com.psyberition.indexium

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.runtime.collectAsState
import com.psyberition.indexium.ui.AppList
import com.psyberition.indexium.ui.AppListViewModel
import com.psyberition.indexium.ui.IndexiumTheme
import com.psyberition.indexium.ui.NavyBackground

/** The HOME activity. v0 shows the full app list and nothing else. */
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
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(NavyBackground)
                ) {
                    AppList(
                        apps = apps,
                        cachedIcon = viewModel::cachedIcon,
                        loadIcon = viewModel::loadIcon,
                        onAppClick = viewModel::launch,
                        contentPadding = WindowInsets.safeDrawing.asPaddingValues(),
                    )
                }
            }
        }
    }
}

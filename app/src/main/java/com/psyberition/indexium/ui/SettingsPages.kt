package com.psyberition.indexium.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.psyberition.indexium.R
import com.psyberition.indexium.data.IconPackInfo

// Settings palette: deep navy over the wallpaper.
private val PageBackground = Color(0xFF060B1F).copy(alpha = 0.86f)
private val CardNavy = Color(0xFF16224F).copy(alpha = 0.62f)
private val SecondaryText = Color(0xFF9DABCB)
private val CardShape = RoundedCornerShape(20.dp)

/** Static facts shown on the Credits & Info page. */
data class AppInfo(val name: String, val versionName: String, val versionCode: Long, val packageName: String)

/** Shared page frame: navy backdrop, back button + bold title, scrolling content with edge frost. */
@Composable
private fun PageScaffold(
    title: String,
    onBack: () -> Unit,
    content: LazyListScope.() -> Unit,
) {
    val safe = WindowInsets.safeDrawing.asPaddingValues()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Box(Modifier.fillMaxSize().background(PageBackground)) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .edgeFrost(
                    topHeight = safe.calculateTopPadding() + 40.dp,
                    bottomHeight = navBottom + 32.dp,
                ),
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = safe.calculateTopPadding() + 8.dp,
                bottom = navBottom + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(CardNavy)
                            .clickable(onClick = onBack),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_back),
                            contentDescription = "Back",
                            colorFilter = ColorFilter.tint(Color.White),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            content()
        }
    }
}

@Composable
private fun NavyCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth().clip(CardShape).background(CardNavy)) { content() }
}

@Composable
private fun Row2(
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            if (subtitle != null) {
                Text(subtitle, color = SecondaryText, style = MaterialTheme.typography.bodyMedium)
            }
        }
        trailing?.invoke()
    }
}

private const val SPONSORS_URL = "https://github.com/sponsors/PSYberition"

// Set to true to show the Support / Donate row on the Credits page once GitHub Sponsors is live.
private const val SPONSORS_ENABLED = false

private val Libraries = listOf(
    "AndroidX Jetpack Compose (UI, Foundation, Material 3)" to "Apache License 2.0",
    "AndroidX Core KTX, Activity, Lifecycle" to "Apache License 2.0",
    "Kotlin and kotlinx.coroutines" to "Apache License 2.0",
    "Material Symbols icons (search, menu, back)" to "Apache License 2.0",
)

@Composable
fun CreditsPage(app: AppInfo, onBack: () -> Unit) {
    val context = LocalContext.current
    PageScaffold(title = "Credits & Info", onBack = onBack) {
        item {
            NavyCard {
                Row2(app.name, "Version ${app.versionName} (build ${app.versionCode})")
                Row2("Package", app.packageName)
                Row2("Made by PSYberition")
            }
        }
        if (SPONSORS_ENABLED) item {
            NavyCard {
                Row2(
                    "Support / Donate",
                    "github.com/sponsors/PSYberition",
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(SPONSORS_URL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    },
                    trailing = {
                        Image(
                            painter = painterResource(R.drawable.ic_open_in_new),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(Color.White),
                            modifier = Modifier.size(20.dp),
                        )
                    },
                )
            }
        }
        item {
            Text(
                "Open-source libraries",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 6.dp, top = 8.dp),
            )
        }
        item {
            NavyCard {
                for ((name, license) in Libraries) Row2(name, license)
            }
        }
    }
}

/** Loads the installed icon packs off the main thread. */
@Composable
fun rememberIconPacks(
    refreshKey: Any?,
    cached: () -> List<IconPackInfo>?,
    load: suspend () -> List<IconPackInfo>,
): List<IconPackInfo>? {
    // The last list shows at once; a fresh one replaces it when the lookup finishes.
    val packs by produceState(initialValue = cached(), refreshKey) { value = load() }
    return packs
}

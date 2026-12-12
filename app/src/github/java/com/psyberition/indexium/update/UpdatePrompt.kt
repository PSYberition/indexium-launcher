package com.psyberition.indexium.update

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.psyberition.indexium.ui.Handedness
import com.psyberition.indexium.ui.LocalHandedness

private val PromptFill = Color(0xF0101A3E)
private val PromptMuted = Color(0xFF9DABCB)

/**
 * A small card at the bottom of the screen, just above the search pill (and the dock above it) and
 * the keyboard, within thumb reach; draws nothing while there is no update to offer.
 * [bottomClearance] is the space those take at the bottom. The buttons sit on the preferred-hand
 * side, so they mirror in left-handed mode.
 */
@Composable
fun UpdatePrompt(updater: GithubUpdater, bottomClearance: Dp = 0.dp) {
    val state by updater.state.collectAsState()
    val release = (state as? UpdateState.Available)?.release ?: return
    val handedness = LocalHandedness.current
    val leftHanded = handedness == Handedness.Left
    Box(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
            .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = bottomClearance + 12.dp),
    ) {
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(PromptFill)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Update available: ${release.version}", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            val notes = UpdateLogic.shortNotes(release.notes)
            if (notes.isNotEmpty()) {
                Text(notes, color = PromptMuted, fontSize = 14.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = if (leftHanded) Arrangement.Start else Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val later: @Composable () -> Unit = {
                    Text(
                        "Later",
                        color = Color.White,
                        fontSize = 15.sp,
                        modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { updater.dismiss() }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
                val download: @Composable () -> Unit = {
                    Text(
                        "Download",
                        color = Color(0xFF16161A),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Color.White)
                            .clickable { updater.openDownload() }
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                    )
                }
                // Download stays on the outer, preferred-hand side.
                if (leftHanded) { download(); later() } else { later(); download() }
            }
        }
    }
}

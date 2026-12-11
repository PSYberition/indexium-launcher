package com.psyberition.indexium.update

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val PromptFill = Color(0xF0101A3E)
private val PromptMuted = Color(0xFF9DABCB)

/** A small card at the top of the screen; draws nothing while there is no update to offer. */
@Composable
fun UpdatePrompt(updater: GithubUpdater) {
    val state by updater.state.collectAsState()
    val release = when (val s = state) {
        is UpdateState.Available -> s.release
        is UpdateState.Downloading -> s.release
        is UpdateState.Installing -> s.release
        else -> return
    }
    Box(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing).padding(12.dp)) {
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(PromptFill)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val title = when (state) {
                is UpdateState.Downloading -> "Downloading ${release.version}…"
                is UpdateState.Installing -> "Installing ${release.version}…"
                else -> "Update available: ${release.version}"
            }
            Text(title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            when (val s = state) {
                is UpdateState.Available -> {
                    val notes = UpdateLogic.shortNotes(release.notes)
                    if (notes.isNotEmpty()) {
                        Text(notes, color = PromptMuted, fontSize = 14.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Later",
                            color = Color.White,
                            fontSize = 15.sp,
                            modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { updater.dismiss() }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                        Text(
                            "Update",
                            color = Color(0xFF16161A),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Color.White)
                                .clickable { updater.startUpdate() }
                                .padding(horizontal = 18.dp, vertical = 10.dp),
                        )
                    }
                }
                is UpdateState.Downloading -> LinearProgressIndicator(progress = { s.progress }, modifier = Modifier.fillMaxWidth())
                else -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

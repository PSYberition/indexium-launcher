package com.psyberition.indexium.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.psyberition.indexium.data.ActionOption
import com.psyberition.indexium.data.RenderedIcon

private val SheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

/**
 * Android-style chooser for a contact's Call or Message button: a bottom sheet with the apps that
 * can do it. Picking an app highlights it; "Just once" uses it this time and "Always" also saves it
 * as the default for every contact. Tapping outside or Back closes it without doing anything.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActionChooserSheet(
    title: String,
    options: List<ActionOption>,
    vm: AppListViewModel,
    onChoose: (option: ActionOption, always: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val chosen = options.firstOrNull { it.packageName == selected }
    val surface = LocalSurface.current
    val animate = animationsEnabled
    val visible = remember { MutableTransitionState(!animate).apply { targetState = true } }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
            contentAlignment = Alignment.BottomCenter,
        ) {
            AnimatedVisibility(
                visibleState = visible,
                enter = slideInVertically(Motion.Sheet) { it } + fadeIn(),
            ) {
                Column(
                    Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxWidth()
                        .clip(SheetShape)
                        .surfaceFill(surface, SheetShape)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 20.dp),
                ) {
                    Text(
                        title,
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        color = surface.content,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
                        textAlign = LocalHandedness.current.textAlign,
                    )
                    Spacer(Modifier.height(14.dp))
                    FlowRow(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (option in options) {
                            ChooserApp(option, option.packageName == selected, vm) { selected = option.packageName }
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    ) {
                        PillButton("Just once", { chosen?.let { onChoose(it, false) } }, Modifier.weight(1f), enabled = chosen != null)
                        PillButton("Always", { chosen?.let { onChoose(it, true) } }, Modifier.weight(1f), primary = true, enabled = chosen != null)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChooserApp(option: ActionOption, selected: Boolean, vm: AppListViewModel, onClick: () -> Unit) {
    val surface = LocalSurface.current
    val shape = RoundedCornerShape(CardCornerRadius)
    Column(
        Modifier
            .width(92.dp)
            .clip(shape)
            .then(if (selected) Modifier.background(surface.selected) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PackageIcon(option.packageName, vm, 48.dp)
        Spacer(Modifier.height(6.dp))
        Text(
            option.label,
            color = surface.content,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The launcher icon of the app [packageName]. */
@Composable
internal fun PackageIcon(packageName: String, vm: AppListViewModel, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    val icon: RenderedIcon? by produceState(vm.cachedPackageIcon(packageName), packageName) {
        value = vm.cachedPackageIcon(packageName) ?: vm.loadPackageIcon(packageName)
    }
    val shown = icon
    if (shown != null) Image(bitmap = shown.image, contentDescription = null, modifier = modifier.size(size))
    else Spacer(modifier.size(size))
}

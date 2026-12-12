package com.psyberition.indexium.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.psyberition.indexium.data.TutorialStore

/** A button a tutorial step can offer to do something right there, using the normal Settings flow. */
/** What a tutorial button does; Favorites and IconPack open a picker and return to the tutorial. */
enum class TutorialAction { Contacts, Shortcuts, Favorites, IconPack }

/** One step of a tutorial: a short title and one or two sentences, and optionally buttons that turn something on. */
data class TutorialStep(val title: String, val body: String, val actions: List<TutorialAction> = emptyList())

/** The steps of the tutorial [id]; empty for an unknown id. */
fun tutorialSteps(id: String): List<TutorialStep> = when (id) {
    TutorialStore.BASICS -> BasicsSteps
    TutorialStore.TAG_EDITOR -> TagEditorSteps
    else -> emptyList()
}

/** The first-launch basics tour: only how Indexium works day to day. */
private val BasicsSteps = listOf(
    TutorialStep(
        "Welcome to Indexium",
        "Type in the search bar at the bottom to find an app, then tap it to open it.",
    ),
    TutorialStep(
        "All your apps",
        "Tap the round button beside the search bar to open the app drawer, where every app is listed.",
    ),
    TutorialStep(
        "App options",
        "Long-press any app to open its menu, with options like favorites, rename and uninstall.",
    ),
    TutorialStep(
        "Favorites",
        "Choose Add to favorites in an app's menu. Your favorites appear in a row above the search bar.",
        actions = listOf(TutorialAction.Favorites, TutorialAction.IconPack),
    ),
    TutorialStep(
        "Search more",
        "Search can also find your contacts and the shortcuts inside your apps, like chats. " +
            "Contacts asks to read your contacts, and App shortcuts needs Indexium to be your default launcher. " +
            "You can change both later in Settings.",
        actions = listOf(TutorialAction.Contacts, TutorialAction.Shortcuts),
    ),
    TutorialStep(
        "Settings",
        "Long-press the round button beside the search bar to open Settings, where you can change how Indexium looks and works.",
    ),
)

/** The tag editor's tutorial, shown the first time it opens: three short cards. */
internal val TagEditorSteps = listOf(
    TutorialStep(
        "Editing a tag",
        "You're editing one tag, shown in the bar above the search field. Tap an app to add it to the tag, and tap it again to take it out.",
    ),
    TutorialStep(
        "What's in the tag",
        "Apps in the tag shrink slightly and get a colored outline and a check. Search for an app to find it faster; your choices are kept.",
    ),
    TutorialStep(
        "When you're done",
        "Tap Done, the check button or Back to leave. You can create, rename and delete tags any time in Settings under Search, or from an app's Edit tags.",
    ),
)

/**
 * A tutorial as a light coach-mark card over a dimmed screen. Every step shows Skip; Next moves on
 * and the last step's Done finishes. Skip, Done and Back all call [onFinish], which marks it seen.
 * The card follows the handedness, the surface style and large fonts (it scrolls when needed).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TutorialOverlay(
    id: String,
    onFinish: () -> Unit,
    contactsOn: Boolean = false,
    shortcutsOn: Boolean = false,
    onTurnOn: (TutorialAction) -> Unit = {},
    favoritesCount: Int = 0,
    iconPacksAvailable: Boolean = false,
    iconPackLabel: String? = null,
) {
    val steps = remember(id) { tutorialSteps(id) }
    if (steps.isEmpty()) {
        onFinish()
        return
    }
    var index by rememberSaveable(id) { mutableIntStateOf(0) }
    val step = steps[index.coerceIn(0, steps.lastIndex)]
    val last = index >= steps.lastIndex
    val surface = LocalSurface.current
    val handedness = LocalHandedness.current
    val accent = rememberAccentColor()

    BackHandler(onBack = onFinish)

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            // Swallow taps so nothing underneath is opened while the tutorial is up.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 24.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        val shape = RoundedCornerShape(28.dp)
        Column(
            Modifier
                .padding(top = 32.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .clip(shape)
                .surfaceFill(surface, shape)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(24.dp),
        ) {
            Column(
                Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = "${index + 1} of ${steps.size}",
                    modifier = Modifier.fillMaxWidth(),
                    color = accent,
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = handedness.textAlign,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = step.title,
                    modifier = Modifier.fillMaxWidth(),
                    color = surface.content,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    textAlign = handedness.textAlign,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = step.body,
                    modifier = Modifier.fillMaxWidth(),
                    color = surface.content,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = handedness.textAlign,
                )
                if (step.actions.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    androidx.compose.foundation.layout.FlowRow(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, handedness.horizontalAlignment),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (action in step.actions) {
                            // The icon pack offer only makes sense when an icon pack is installed.
                            if (action == TutorialAction.IconPack && !iconPacksAvailable) continue
                            when (action) {
                                TutorialAction.Contacts, TutorialAction.Shortcuts -> {
                                    val on = if (action == TutorialAction.Contacts) contactsOn else shortcutsOn
                                    val name = if (action == TutorialAction.Contacts) "contacts" else "app shortcuts"
                                    PillButton(
                                        if (on) "Search $name: on" else "Turn on $name",
                                        onClick = { onTurnOn(action) },
                                        enabled = !on,
                                        iconRes = if (on) com.psyberition.indexium.R.drawable.ic_check else null,
                                    )
                                }
                                TutorialAction.Favorites -> PillButton(
                                    if (favoritesCount > 0) "Choose favorites ($favoritesCount)" else "Choose favorites",
                                    onClick = { onTurnOn(action) },
                                    iconRes = if (favoritesCount > 0) com.psyberition.indexium.R.drawable.ic_check else null,
                                )
                                TutorialAction.IconPack -> PillButton(
                                    if (iconPackLabel != null) "Icon pack: $iconPackLabel" else "Choose icon pack",
                                    onClick = { onTurnOn(action) },
                                    iconRes = if (iconPackLabel != null) com.psyberition.indexium.R.drawable.ic_check else null,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                // Step dots on the outer side, Skip and Next on the other; mirrored when left-handed.
                val dots: @Composable () -> Unit = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        steps.indices.forEach { i ->
                            Box(
                                Modifier
                                    .size(if (i == index) 9.dp else 7.dp)
                                    .clip(CircleShape)
                                    .background(if (i == index) accent else surface.contentMuted.copy(alpha = 0.4f)),
                            )
                        }
                    }
                }
                val buttons: @Composable () -> Unit = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        PillButton("Skip", onClick = onFinish)
                        PillButton(if (last) "Done" else "Next", onClick = { if (last) onFinish() else index++ }, primary = true)
                    }
                }
                if (handedness == Handedness.Right) {
                    dots()
                    Spacer(Modifier.weight(1f).width(8.dp))
                    buttons()
                } else {
                    buttons()
                    Spacer(Modifier.weight(1f).width(8.dp))
                    dots()
                }
            }
        }
    }
}

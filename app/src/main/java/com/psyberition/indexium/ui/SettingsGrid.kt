package com.psyberition.indexium.ui
import com.psyberition.indexium.data.SurfaceStyle

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.psyberition.indexium.R
import com.psyberition.indexium.data.IconStyle

/** The Launcher defaults value when no app is saved: the card asks whenever there is a choice. */
const val ASK_LABEL = "Ask when there's a choice"

enum class SettingKind { Header, Action, Toggle, Choice, About }

/**
 * One row of the settings list. [keywords] are extra words the settings search matches.
 * [subtitle] is a short dynamic value line shown under the title (for example the installed version
 * or the chosen option). [description] is static explanatory text, shown behind the row's info
 * button instead of on the card. The search matches both.
 */
@Immutable
data class SettingEntry(
    val id: String,
    val title: String,
    val kind: SettingKind,
    val subtitle: String? = null,
    val description: String? = null,
    val keywords: String = "",
    val iconRes: Int? = null,
    val checked: Boolean = false,
)

object SettingId {
    const val Reload = "reload"
    const val DefaultLauncher = "default_launcher"
    const val IconPack = "icon_pack"
    const val LargeIcons = "large_icons"
    const val IconShape = "icon_shape"
    const val ForceShape = "force_shape"
    const val Contacts = "search_contacts"
    const val Shortcuts = "search_shortcuts"
    const val ResetHistory = "reset_history"
    const val CompactSearchBar = "compact_search_bar"
    const val ColoredCards = "colored_cards"
    const val ExcludeFavorites = "exclude_favorites"
    const val HistoryMax = "history_max"
    const val DefaultCall = "default_call"
    const val DefaultMessage = "default_message"
    const val SurfaceStyle = "surface_style"
    const val DefaultSearch = "default_search"
    const val SearchApps = "search_apps"
    const val Tags = "tags"
    const val ForcePortrait = "force_portrait"
    const val SingleColumn = "single_column"
    const val LeftHanded = "left_handed"
    const val ChangeWallpaper = "change_wallpaper"
    const val PickWallpaper = "pick_wallpaper"
    const val About = "about"
    const val FactoryReset = "factory_reset"
    const val ReplayTutorial = "replay_tutorial"
}

@Stable
class SettingsHandlers(
    val onClick: (id: String) -> Unit,
)

/**
 * The settings in display order: first = bottom-right (see [BottomUpGrid]). Section headers come
 * after the rows they title, so they appear above them on screen. The Icons section is its own
 * group so it can later move under an Appearance category.
 */
fun buildSettingEntries(
    isDefaultLauncher: Boolean,
    iconPackLabel: String,
    style: IconStyle,
    app: AppInfo,
    contactsEnabled: Boolean = false,
    shortcutsEnabled: Boolean = false,
    shortcutsAccess: Boolean = true,
    compactSearchBar: Boolean = false,
    forcePortrait: Boolean = true,
    singleColumn: Boolean = false,
    leftHanded: Boolean = false,
    excludeFavorites: Boolean = true,
    historyMax: Int? = null,
    surfaceStyle: SurfaceStyle = SurfaceStyle.Default,
    defaultSearchLabel: String = "Google",
    searchAppsSummary: String = "",
    updateRows: List<SettingEntry> = emptyList(),
    historyFit: Int? = null,
    callDefaultLabel: String = ASK_LABEL,
    messageDefaultLabel: String = ASK_LABEL,
    tagsSummary: String = "None yet",
): List<SettingEntry> = listOf(
    SettingEntry(
        SettingId.CompactSearchBar, "Compact search bar", SettingKind.Toggle,
        description = "Smaller search bar (52dp)",
        keywords = "search bar size compact small height layout",
        checked = compactSearchBar,
    ),
    SettingEntry(
        SettingId.ForcePortrait, "Force portrait", SettingKind.Toggle,
        description = "Lock to portrait",
        keywords = "orientation rotate rotation landscape lock screen",
        checked = forcePortrait,
    ),
    SettingEntry(
        SettingId.SingleColumn, "Single column", SettingKind.Toggle,
        description = "One card per row, everywhere",
        keywords = "apps drawer list grid columns layout",
        checked = singleColumn,
    ),
    SettingEntry(
        SettingId.LeftHanded, "Left-handed", SettingKind.Toggle,
        description = "Mirror the layout to the left",
        keywords = "left handed right handed hand mirror alignment side layout",
        checked = leftHanded,
    ),
    SettingEntry("header_general", "General", SettingKind.Header),
    SettingEntry(
        SettingId.SurfaceStyle, "Surface style", SettingKind.Choice,
        subtitle = surfaceStyle.label,
        keywords = "appearance surface style opacity amoled dark transparent light flashbang search bar settings cards dialogs",
    ),
    SettingEntry("header_appearance", "Appearance", SettingKind.Header),
    SettingEntry(
        SettingId.PickWallpaper, "Pick from gallery", SettingKind.Action,
        description = "Choose a photo to set",
        keywords = "wallpaper background photo image picture gallery home lock screen",
        iconRes = R.drawable.ic_image,
    ),
    SettingEntry(
        SettingId.ChangeWallpaper, "Change wallpaper", SettingKind.Action,
        description = "Open the system picker",
        keywords = "wallpaper background theme live system home lock screen",
        iconRes = R.drawable.ic_open_in_new,
    ),
    SettingEntry("header_wallpaper", "Wallpaper", SettingKind.Header),
    SettingEntry(
        SettingId.ResetHistory, "Reset history", SettingKind.Action,
        description = "Clear recent items",
        keywords = "history reset clear recent recents",
        iconRes = R.drawable.ic_delete,
    ),
    SettingEntry(
        SettingId.ExcludeFavorites, "Exclude favorites", SettingKind.Toggle,
        description = "Hide dock items here",
        keywords = "history favorites dock show include hide exclude",
        checked = excludeFavorites,
    ),
    SettingEntry(
        SettingId.HistoryMax, "Max history", SettingKind.Choice,
        subtitle = historyMax?.toString() ?: historyFit?.let { "Fit to screen ($it)" } ?: "Fit to screen",
        description = "Type a number from 1 to 100, or tap Default for what fits your screen. Scrolls only when more than fits",
        keywords = "history maximum max entries recent limit count scroll length",
    ),
    SettingEntry("header_history", "History", SettingKind.Header),
    SettingEntry(
        SettingId.IconPack, "Icon pack", SettingKind.Choice,
        subtitle = iconPackLabel,
        keywords = "icons theme appfilter system",
    ),
    SettingEntry(
        SettingId.LargeIcons, "Large icons", SettingKind.Toggle,
        description = "Bigger app icons",
        keywords = "icons size big bigger",
        checked = style.large,
    ),
    SettingEntry(
        SettingId.IconShape, "Icon shape", SettingKind.Choice,
        subtitle = style.shape.label,
        keywords = "icons mask circle square squircle rounded teardrop random",
    ),
    SettingEntry(
        SettingId.ColoredCards, "Colored cards", SettingKind.Toggle,
        description = "Cards in the icon's background color",
        keywords = "icons colored colour full card background pix",
        checked = style.coloredCards,
    ),
    SettingEntry(
        SettingId.ForceShape, "Force shape", SettingKind.Toggle,
        description = "Shape every icon",
        keywords = "icons shape adaptive mask clip non-adaptive icon pack",
        checked = style.force,
    ),
    SettingEntry("header_icons", "Icons", SettingKind.Header),
    SettingEntry(
        SettingId.Contacts, "Contacts", SettingKind.Toggle,
        description = "Find people by name",
        keywords = "search people phone address book link",
        checked = contactsEnabled,
    ),
    SettingEntry(
        SettingId.Shortcuts, "App shortcuts", SettingKind.Toggle,
        subtitle = if (shortcutsEnabled && !shortcutsAccess) "Needs default launcher" else null,
        description = "Chats and actions inside apps",
        keywords = "search shortcuts discord dm chats actions link",
        checked = shortcutsEnabled,
    ),
    SettingEntry(
        SettingId.DefaultSearch, "Default search", SettingKind.Choice,
        subtitle = defaultSearchLabel,
        keywords = "search web default google duckduckgo bing brave youtube wikipedia maps play store provider",
        iconRes = R.drawable.ic_search,
    ),
    SettingEntry(
        SettingId.SearchApps, "Search apps", SettingKind.Choice,
        subtitle = searchAppsSummary,
        keywords = "search apps bar choose enabled shown browser music google youtube play store",
        iconRes = R.drawable.ic_apps,
    ),
    SettingEntry(
        SettingId.Tags, "Tags", SettingKind.Choice,
        subtitle = tagsSummary,
        description = "Create, rename and delete tags, and pick which apps have each one. Search finds an app by its tags",
        keywords = "tags tag label group organize categories edit apps find",
        iconRes = R.drawable.ic_label,
    ),
    SettingEntry("header_search", "Search", SettingKind.Header),
) + listOf(
    // Launcher defaults sit just below System. Rows are listed bottom-up: header, Call, Message on screen.
    SettingEntry(
        SettingId.DefaultMessage, "Message", SettingKind.Choice,
        subtitle = messageDefaultLabel,
        description = "The app a contact card's Message button opens without asking",
        keywords = "launcher defaults message sms text chat default app always whatsapp signal messages",
        iconRes = R.drawable.ic_sms,
    ),
    SettingEntry(
        SettingId.DefaultCall, "Call", SettingKind.Choice,
        subtitle = callDefaultLabel,
        description = "The app a contact card's Call button opens without asking",
        keywords = "launcher defaults call phone dialer default app always whatsapp signal",
        iconRes = R.drawable.ic_call,
    ),
    SettingEntry("header_launcher_defaults", "Launcher defaults", SettingKind.Header),
    // The System section sits where the Info/Credits entry was (the top of the bottom-up list).
    // Rows are listed bottom-up, so on screen they read: Default launcher, Reload app,
    // Factory reset, Replay tutorial, Updates (GitHub builds), Info and Credits.
    SettingEntry(
        SettingId.About, app.name, SettingKind.About,
        subtitle = "Version ${app.versionName}",
        keywords = "about info credits licenses version system",
        iconRes = R.drawable.ic_info,
    ),
    // GitHub builds: the Updates rows (header, Check for updates, Auto-check) sit between
    // Replay tutorial and Info/Credits. Empty in Play builds.
) + updateRows + listOf(
    SettingEntry(
        SettingId.ReplayTutorial, "Replay tutorial", SettingKind.Action,
        description = "Show the basics tutorial again",
        keywords = "replay tutorial tour basics introduction help guide system",
        iconRes = R.drawable.ic_info_outline,
    ),
    SettingEntry(
        SettingId.FactoryReset, "Factory reset", SettingKind.Action,
        description = "Erase everything and start over like a fresh install",
        keywords = "factory reset wipe clear erase all data defaults customization history favorites tags system",
        iconRes = R.drawable.ic_delete,
    ),
    SettingEntry(
        SettingId.Reload, "Reload app", SettingKind.Action,
        description = "Fully restart Indexium, for debugging",
        keywords = "reload restart force restart reboot refresh rescan apps icons debug system",
        iconRes = R.drawable.ic_refresh,
    ),
    SettingEntry(
        SettingId.DefaultLauncher, "Default launcher", SettingKind.Action,
        subtitle = if (isDefaultLauncher) "Indexium is your default" else "Make Indexium your home app",
        keywords = "home launcher set default role system",
        iconRes = R.drawable.ic_home,
    ),
    SettingEntry("header_system", "System", SettingKind.Header),
)

/** Keeps the settings matching every word of [query] in title, subtitle, description or keywords. No headers when searching. */
fun filterSettings(all: List<SettingEntry>, query: String): List<SettingEntry> {
    val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return all
    return all.filter { entry ->
        entry.kind != SettingKind.Header && run {
            val haystack = "${entry.title} ${entry.subtitle.orEmpty()} ${entry.description.orEmpty()} ${entry.keywords}".lowercase()
            words.all { it in haystack }
        }
    }
}

private val FullSpan: (SettingEntry) -> Boolean = { it.kind == SettingKind.Header }
private val GlyphSlot = CardIconSize

/** The settings list: the same bottom-up two-column grid and card layout as the apps page. */
@Composable
fun SettingsList(
    entries: List<SettingEntry>,
    handlers: SettingsHandlers,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    state: LazyListState = rememberLazyListState(),
    singleColumn: Boolean = false,
) {
    var infoId by remember { mutableStateOf<String?>(null) }
    BottomUpGrid(
        items = entries,
        key = { it.id },
        modifier = modifier,
        contentPadding = contentPadding,
        state = state,
        fullSpan = FullSpan,
        singleColumn = singleColumn,
    ) { entry, iconOnRight, corners ->
        when {
            entry.kind == SettingKind.Header -> SectionHeader(entry.title)
            else -> SettingCard(entry, iconOnRight, corners, onInfo = { infoId = entry.id }, onClick = { handlers.onClick(entry.id) })
        }
    }
    val info = infoId?.let { id -> entries.firstOrNull { it.id == id && it.description != null } }
    if (info != null) SettingInfoDialog(info) { infoId = null }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CardInnerHorizontalPadding)
            .padding(top = 10.dp, bottom = 2.dp),
        textAlign = LocalHandedness.current.textAlign,
        color = CardTextColor,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.titleLarge.copy(shadow = LabelShadow),
    )
}

/**
 * A settings card: same shape, padding and outer-glyph mirroring as an app card. The card shows the
 * title (and a short value line when the row has one). A row with a [SettingEntry.description] gets a
 * small info button at the trailing edge (leading when Left-handed); tapping it opens the description.
 */
@Composable
private fun SettingCard(
    entry: SettingEntry,
    glyphOnRight: Boolean,
    corners: CardCorners,
    onClick: () -> Unit,
    onInfo: () -> Unit,
) {
    val surface = LocalSurface.current
    val shape = remember(corners) { corners.toShape() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(cardHeight(CardIconSize))
            .clip(shape)
            .surfaceFill(surface, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = CardInnerHorizontalPadding, vertical = CardInnerVerticalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val text: @Composable (Modifier, TextAlign) -> Unit = { m, align -> SettingText(entry, align, m) }
        val info: @Composable () -> Unit = { if (entry.description != null) InfoButton(entry.title, onInfo) }
        // Opposite the glyph/switch, so mirrored two-column cards mirror their info buttons too.
        val infoOnLeft = infoButtonOnLeft(glyphOnRight)
        if (infoOnLeft) info()
        if (!glyphOnRight) {
            Glyph(entry)
            Spacer(Modifier.width(CardIconLabelSpacing))
        }
        text(Modifier.weight(1f), if (glyphOnRight) TextAlign.End else TextAlign.Start)
        if (glyphOnRight) {
            Spacer(Modifier.width(CardIconLabelSpacing))
            Glyph(entry)
        }
        if (!infoOnLeft) info()
    }
}

/**
 * Whether a settings card's info button goes on the left edge. The glyph or switch sits on the
 * card's outer edge: left column left, right column right, and full-width cards (single column or
 * a lone card) follow the handedness. All of that is already folded into [glyphOnRight] by the grid,
 * so the info button simply takes the other side. Rows without a switch use the same side.
 */
internal fun infoButtonOnLeft(glyphOnRight: Boolean): Boolean = glyphOnRight

/** The small outlined info icon that opens a setting's description. */
@Composable
private fun InfoButton(title: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(width = 32.dp, height = 44.dp)
            .clip(CircleShape)
            .clickable(onClickLabel = "About $title", onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_info_outline),
            contentDescription = "About $title",
            colorFilter = ColorFilter.tint(LocalSurface.current.contentMuted),
            modifier = Modifier.size(20.dp),
        )
    }
}

/** Shows a setting's title and full description, in the style of the other dialogs. */
@Composable
private fun SettingInfoDialog(entry: SettingEntry, onDismiss: () -> Unit) {
    LauncherDialog(onDismiss) {
        DialogTitle(entry.title)
        Text(
            text = entry.description.orEmpty(),
            modifier = Modifier.padding(horizontal = 24.dp),
            color = LocalSurface.current.contentMuted,
            style = MaterialTheme.typography.bodyMedium,
        )
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, LocalHandedness.current.horizontalAlignment),
        ) {
            PillButton("Close", onDismiss, primary = true)
        }
    }
}

@Composable
private fun SettingText(entry: SettingEntry, align: TextAlign, modifier: Modifier = Modifier) {
    val surface = LocalSurface.current
    val value = entry.subtitle?.takeIf { it.isNotEmpty() }
    Column(modifier) {
        Text(
            text = entry.title,
            modifier = Modifier.fillMaxWidth(),
            color = surface.content,
            style = MaterialTheme.typography.bodyLarge.copy(shadow = surface.contentShadow),
            textAlign = align,
            // A row with a value line keeps the title on one line so both fit the card height.
            maxLines = if (value == null) 2 else 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (value != null) {
            Text(
                text = value,
                modifier = Modifier.fillMaxWidth(),
                color = surface.contentMuted,
                style = MaterialTheme.typography.bodySmall.copy(shadow = surface.contentShadow),
                textAlign = align,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The outer-edge control of a card: its glyph or a switch. */
@Composable
private fun Glyph(entry: SettingEntry) {
    Box(Modifier.size(GlyphSlot), contentAlignment = Alignment.Center) {
        when (entry.kind) {
            SettingKind.Toggle -> MiniSwitch(entry.checked)
            else -> entry.iconRes?.let { WhiteIcon(it) }
        }
    }
}

@Composable
private fun WhiteIcon(res: Int, size: androidx.compose.ui.unit.Dp = 26.dp) {
    Image(
        painter = painterResource(res),
        contentDescription = null,
        colorFilter = ColorFilter.tint(LocalSurface.current.content),
        modifier = Modifier.size(size),
    )
}

@Composable
internal fun MiniSwitch(checked: Boolean) {
    val surface = LocalSurface.current
    val track by animateColorAsState(if (checked) surface.content.copy(alpha = 0.92f) else surface.content.copy(alpha = 0.28f))
    // The on-thumb is the opposite of the content colour, so it stands out on the on-track.
    val thumb by animateColorAsState(if (checked) (if (surface.light) Color.White else SwitchInk) else surface.content)
    val x by animateDpAsState(if (checked) 18.dp else 0.dp)
    Box(
        Modifier
            .size(width = 42.dp, height = 24.dp)
            .clip(CircleShape)
            .background(track)
            .padding(3.dp),
    ) {
        Box(
            Modifier
                .offset(x = x)
                .size(18.dp)
                .clip(CircleShape)
                .background(thumb),
        )
    }
}

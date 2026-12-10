package com.psyberition.indexium.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.psyberition.indexium.R
import com.psyberition.indexium.data.IconPackInfo
import com.psyberition.indexium.data.IconShape
import com.psyberition.indexium.data.IconStyle
import com.psyberition.indexium.data.iconShapePath

enum class SettingKind { Header, Action, Toggle, Expandable, About }

/** One row of the settings list. [keywords] are extra words the settings search matches. */
@Immutable
data class SettingEntry(
    val id: String,
    val title: String,
    val kind: SettingKind,
    val subtitle: String? = null,
    val keywords: String = "",
    val iconRes: Int? = null,
    val checked: Boolean = false,
    val expanded: Boolean = false,
)

object SettingId {
    const val Reload = "reload"
    const val DefaultLauncher = "default_launcher"
    const val IconPack = "icon_pack"
    const val LargeIcons = "large_icons"
    const val IconShape = "icon_shape"
    const val ForceShape = "force_shape"
    const val About = "about"
}

@Stable
class SettingsHandlers(
    val onClick: (id: String) -> Unit,
    val onSelectPack: (String?) -> Unit,
    val onSelectShape: (IconShape) -> Unit,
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
    expandedId: String?,
    app: AppInfo,
): List<SettingEntry> = listOf(
    SettingEntry(
        SettingId.Reload, "Reload apps", SettingKind.Action,
        subtitle = "Rescan apps and icons",
        keywords = "refresh rescan update apps icons list",
        iconRes = R.drawable.ic_refresh,
    ),
    SettingEntry(
        SettingId.DefaultLauncher, "Default launcher", SettingKind.Action,
        subtitle = if (isDefaultLauncher) "Indexium is your default" else "Make Indexium your home app",
        keywords = "home launcher set default role",
        iconRes = R.drawable.ic_home,
    ),
    SettingEntry("header_general", "General", SettingKind.Header),
    SettingEntry(
        SettingId.IconPack, "Icon pack", SettingKind.Expandable,
        subtitle = iconPackLabel,
        keywords = "icons theme appfilter system",
        expanded = expandedId == SettingId.IconPack,
    ),
    SettingEntry(
        SettingId.LargeIcons, "Large icons", SettingKind.Toggle,
        subtitle = "Bigger app icons",
        keywords = "icons size big bigger",
        checked = style.large,
    ),
    SettingEntry(
        SettingId.IconShape, "Icon shape", SettingKind.Expandable,
        subtitle = style.shape.label,
        keywords = "icons mask circle square squircle rounded teardrop random",
        expanded = expandedId == SettingId.IconShape,
    ),
    SettingEntry(
        SettingId.ForceShape, "Force shape", SettingKind.Toggle,
        subtitle = "Shape every icon",
        keywords = "icons shape adaptive mask clip non-adaptive icon pack",
        checked = style.force,
    ),
    SettingEntry("header_icons", "Icons", SettingKind.Header),
    SettingEntry(
        SettingId.About, app.name, SettingKind.About,
        subtitle = "Version ${app.versionName}",
        keywords = "about info credits licenses version",
        iconRes = R.drawable.ic_info,
    ),
)

/** Keeps the settings matching every word of [query] in title, subtitle or keywords. No headers when searching. */
fun filterSettings(all: List<SettingEntry>, query: String): List<SettingEntry> {
    val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return all
    return all.filter { entry ->
        entry.kind != SettingKind.Header && run {
            val haystack = "${entry.title} ${entry.subtitle.orEmpty()} ${entry.keywords}".lowercase()
            words.all { it in haystack }
        }
    }
}

private val FullSpan: (SettingEntry) -> Boolean = { it.kind == SettingKind.Header || it.expanded }
private val SettingMinHeight = CardIconSize + CardInnerVerticalPadding * 2
private val GlyphSlot = CardIconSize
private val SubtitleColor = Color.White.copy(alpha = 0.72f)

/** The settings list: the same bottom-up two-column grid and card layout as the apps page. */
@Composable
fun SettingsList(
    entries: List<SettingEntry>,
    packs: List<IconPackInfo>?,
    selectedPack: String?,
    selectedShape: IconShape,
    handlers: SettingsHandlers,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    state: LazyGridState = rememberLazyGridState(),
) {
    BottomUpGrid(
        items = entries,
        key = { it.id },
        modifier = modifier,
        contentPadding = contentPadding,
        state = state,
        fullSpan = FullSpan,
    ) { entry, iconOnRight ->
        when {
            entry.kind == SettingKind.Header -> SectionHeader(entry.title)
            entry.expanded -> ExpandedSetting(entry, packs, selectedPack, selectedShape, handlers)
            else -> SettingCard(entry, iconOnRight) { handlers.onClick(entry.id) }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = CardInnerHorizontalPadding, top = 10.dp, bottom = 2.dp),
        color = CardTextColor,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.titleLarge.copy(shadow = LabelShadow),
    )
}

/** A settings card: same shape, padding and outer-glyph mirroring as an app card. */
@Composable
private fun SettingCard(entry: SettingEntry, glyphOnRight: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(CardCornerRadius))
            .clickable(onClick = onClick)
            .heightIn(min = SettingMinHeight)
            .padding(horizontal = CardInnerHorizontalPadding, vertical = CardInnerVerticalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val text: @Composable (Modifier, TextAlign) -> Unit = { m, align -> SettingText(entry, align, m) }
        if (glyphOnRight) {
            text(Modifier.weight(1f), TextAlign.End)
            Spacer(Modifier.width(CardIconLabelSpacing))
            Glyph(entry)
        } else {
            Glyph(entry)
            Spacer(Modifier.width(CardIconLabelSpacing))
            text(Modifier.weight(1f), TextAlign.Start)
        }
    }
}

@Composable
private fun SettingText(entry: SettingEntry, align: TextAlign, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            text = entry.title,
            modifier = Modifier.fillMaxWidth(),
            color = CardTextColor,
            style = MaterialTheme.typography.bodyLarge.copy(shadow = LabelShadow),
            textAlign = align,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (entry.subtitle != null) {
            Text(
                text = entry.subtitle,
                modifier = Modifier.fillMaxWidth(),
                color = SubtitleColor,
                style = MaterialTheme.typography.bodySmall.copy(shadow = LabelShadow),
                textAlign = align,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The outer-edge control of a card: its glyph, a switch, or the expand arrow. */
@Composable
private fun Glyph(entry: SettingEntry) {
    Box(Modifier.size(GlyphSlot), contentAlignment = Alignment.Center) {
        when (entry.kind) {
            SettingKind.Toggle -> MiniSwitch(entry.checked)
            SettingKind.Expandable -> WhiteIcon(R.drawable.ic_expand, rotate = if (entry.expanded) 180f else 0f)
            else -> entry.iconRes?.let { WhiteIcon(it) }
        }
    }
}

@Composable
private fun WhiteIcon(res: Int, rotate: Float = 0f, size: androidx.compose.ui.unit.Dp = 26.dp) {
    Image(
        painter = painterResource(res),
        contentDescription = null,
        colorFilter = ColorFilter.tint(Color.White),
        modifier = Modifier.size(size).rotate(rotate),
    )
}

@Composable
private fun MiniSwitch(checked: Boolean) {
    val track by animateColorAsState(if (checked) Color.White.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.28f))
    val thumb by animateColorAsState(if (checked) Color(0xFF1B1B20) else Color.White)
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

/** A full-width expanded setting: its title row (tap to collapse) and the options below. */
@Composable
private fun ExpandedSetting(
    entry: SettingEntry,
    packs: List<IconPackInfo>?,
    selectedPack: String?,
    selectedShape: IconShape,
    handlers: SettingsHandlers,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .animateContentSize(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(CardCornerRadius))
                .clickable { handlers.onClick(entry.id) }
                .heightIn(min = SettingMinHeight)
                .padding(horizontal = CardInnerHorizontalPadding, vertical = CardInnerVerticalPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SettingText(entry, TextAlign.Start, Modifier.weight(1f))
            Glyph(entry)
        }
        when (entry.id) {
            SettingId.IconPack -> IconPackOptions(packs, selectedPack, handlers.onSelectPack)
            SettingId.IconShape -> for (shape in IconShape.entries) {
                OptionRow(
                    label = shape.label,
                    selected = shape == selectedShape,
                    onClick = { handlers.onSelectShape(shape) },
                ) { ShapePreview(shape) }
            }
        }
    }
}

@Composable
private fun IconPackOptions(packs: List<IconPackInfo>?, selected: String?, onSelect: (String?) -> Unit) {
    OptionRow("System icons", selected == null, { onSelect(null) }) { Spacer(Modifier.size(OptionIconSize)) }
    when {
        packs == null -> OptionNote("Looking for icon packs…")
        packs.isEmpty() -> OptionNote("No icon packs installed. Install one and it will show up here.")
        else -> for (pack in packs) {
            OptionRow(pack.label, pack.packageName == selected, { onSelect(pack.packageName) }) {
                val icon = remember(pack.packageName) { pack.icon?.toBitmap(96, 96)?.asImageBitmap() }
                if (icon != null) Image(icon, contentDescription = null, modifier = Modifier.size(OptionIconSize))
                else Spacer(Modifier.size(OptionIconSize))
            }
        }
    }
}

private val OptionIconSize = 32.dp

@Composable
private fun OptionNote(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(horizontal = CardInnerHorizontalPadding, vertical = 8.dp),
        color = SubtitleColor,
        style = MaterialTheme.typography.bodyMedium.copy(shadow = LabelShadow),
    )
}

@Composable
private fun OptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    leading: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CardCornerRadius))
            .clickable(onClick = onClick)
            .padding(horizontal = CardInnerHorizontalPadding + 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Spacer(Modifier.width(CardIconLabelSpacing + 4.dp))
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            color = CardTextColor,
            style = MaterialTheme.typography.bodyLarge.copy(
                shadow = LabelShadow,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (selected) WhiteIcon(R.drawable.ic_check, size = 22.dp)
    }
}

/** Small filled preview of a shape. */
@Composable
private fun ShapePreview(shape: IconShape) {
    Canvas(Modifier.size(OptionIconSize)) {
        val side = size.minDimension * 0.86f
        val path = iconShapePath(if (shape == IconShape.System) IconShape.RoundedSquare else shape, side, seed = 0)
            .asComposePath()
        val inset = (size.minDimension - side) / 2f
        translate(inset, inset) {
            drawPath(path, Color.White.copy(alpha = if (shape == IconShape.System) 0.55f else 0.92f))
        }
    }
}

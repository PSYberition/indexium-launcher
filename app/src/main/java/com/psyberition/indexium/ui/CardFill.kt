package com.psyberition.indexium.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.psyberition.indexium.data.ContactCardFill
import com.psyberition.indexium.data.IconShaper
import com.psyberition.indexium.data.RenderedIcon

/** A card's background ([fill], null = transparent) and its label colour. */
data class CardFill(val fill: Color?, val label: Color)

/**
 * The colours of a grid, history or dock card. App cards use the icon's "Colored cards" colour.
 * Contact cards in "Colored cards" mode use a pastel from the contact photo (dark label), or the
 * current surface style's fill and text colour when the contact has no photo.
 */
@Composable
internal fun cardFill(icon: RenderedIcon?): CardFill {
    when (val contact = icon?.contactFill) {
        is ContactCardFill.Photo -> return CardFill(Color(contact.color), Color(IconShaper.DARK_LABEL))
        ContactCardFill.Surface -> {
            val surface = LocalSurface.current
            return CardFill(surface.fill, surface.content)
        }
        null -> Unit
    }
    val cardColor = icon?.cardColor
    val label = when {
        cardColor == null -> CardTextColor
        icon?.darkLabel == true -> Color(IconShaper.DARK_LABEL)
        else -> Color.White
    }
    return CardFill(cardColor?.let { Color(it) }, label)
}

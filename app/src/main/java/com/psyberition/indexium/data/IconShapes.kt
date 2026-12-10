package com.psyberition.indexium.data

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.InsetDrawable
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

/** Icon mask shapes. [System] keeps the device's own adaptive-icon mask. */
enum class IconShape(val label: String) {
    System("System default"),
    Circle("Circle"),
    Square("Square"),
    Squircle("Squircle"),
    RoundedSquare("Rounded square"),
    Teardrop("Teardrop"),
    RandomTeardrop("Random teardrop"),
}

/** User-facing icon options. [large] enlarges icons, [force] also shapes non-adaptive icons. */
data class IconStyle(
    val large: Boolean = false,
    val shape: IconShape = IconShape.System,
    val force: Boolean = false,
)

/** Builds the outline of [shape] in a [size] x [size] box. [seed] picks the random teardrop's corner. */
fun iconShapePath(shape: IconShape, size: Float, seed: Int = 0): Path {
    val path = Path()
    val rect = RectF(0f, 0f, size, size)
    when (shape) {
        IconShape.System, IconShape.Square -> path.addRect(rect, Path.Direction.CW)
        IconShape.Circle -> path.addOval(rect, Path.Direction.CW)
        IconShape.RoundedSquare -> {
            val r = size * 0.24f
            path.addRoundRect(rect, r, r, Path.Direction.CW)
        }
        IconShape.Squircle -> {
            // Superellipse |x|^4 + |y|^4 = 1.
            val half = size / 2f
            val steps = 96
            for (i in 0 until steps) {
                val t = 2.0 * PI * i / steps
                val c = cos(t)
                val s = sin(t)
                val x = half + half * sign(c).toFloat() * abs(c).pow(0.5).toFloat()
                val y = half + half * sign(s).toFloat() * abs(s).pow(0.5).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
        }
        IconShape.Teardrop -> path.teardrop(size, corner = 1)
        IconShape.RandomTeardrop -> path.teardrop(size, corner = Math.floorMod(seed xor (seed ushr 16), 4))
    }
    return path
}

/** Three round corners and one small one. [corner]: 0 top-left, 1 top-right, 2 bottom-right, 3 bottom-left. */
private fun Path.teardrop(size: Float, corner: Int) {
    val big = size / 2f
    val small = size * 0.1f
    val radii = FloatArray(8) { big }
    radii[corner * 2] = small
    radii[corner * 2 + 1] = small
    addRoundRect(RectF(0f, 0f, size, size), radii, Path.Direction.CW)
}

/**
 * Turns an app's icon drawable into the bitmap shown in the list, applying [IconStyle]:
 *  - adaptive icons get the chosen shape;
 *  - other icons (including most icon-pack icons) are only shaped when [IconStyle.force] is on, in
 *    which case they are placed on a background colour taken from the icon.
 * Results are cached by the caller, so nothing here runs while scrolling.
 */
class IconShaper(private val resources: Resources) {

    fun render(icon: Drawable, sizePx: Int, style: IconStyle, seed: Int): Bitmap {
        val adaptive = icon as? AdaptiveIconDrawable
        val shaped = style.shape != IconShape.System
        if (adaptive != null && !shaped) return icon.toBitmap(sizePx, sizePx)
        if (adaptive == null && !style.force) return icon.toBitmap(sizePx, sizePx)

        val layers = adaptive ?: wrapLegacy(icon, sizePx)
        // System shape: the platform applies the device's own mask.
        if (!shaped) return layers.toBitmap(sizePx, sizePx)

        // Draw both layers over the 108dp-style canvas (the visible area is the centre 72/108)...
        val flat = createBitmap(sizePx, sizePx)
        val canvas = Canvas(flat)
        val pad = (sizePx * 0.25f).roundToInt()
        layers.background?.apply { setBounds(-pad, -pad, sizePx + pad, sizePx + pad); draw(canvas) }
        layers.foreground?.apply { setBounds(-pad, -pad, sizePx + pad, sizePx + pad); draw(canvas) }

        // ...then cut it out with an anti-aliased shape.
        val out = createBitmap(sizePx, sizePx)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = BitmapShader(flat, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
        Canvas(out).drawPath(iconShapePath(style.shape, sizePx.toFloat(), seed), paint)
        flat.recycle()
        return out
    }

    /** Wraps a non-adaptive icon as adaptive layers: a background colour plus the icon, inset. */
    private fun wrapLegacy(icon: Drawable, sizePx: Int): AdaptiveIconDrawable {
        val bitmap = icon.toBitmap(sizePx, sizePx)
        val probe = Bitmap.createScaledBitmap(bitmap, PROBE, PROBE, true)
        var opaque = 0
        var a = 0L
        var r = 0L
        var g = 0L
        var b = 0L
        for (y in 0 until PROBE) for (x in 0 until PROBE) {
            val p = probe.getPixel(x, y)
            val alpha = Color.alpha(p)
            if (alpha >= 250) opaque++
            if (alpha >= 128) {
                a++
                r += Color.red(p)
                g += Color.green(p)
                b += Color.blue(p)
            }
        }
        probe.recycle()
        val count = max(a, 1L).toInt()
        var background = Color.rgb((r / count).toInt(), (g / count).toInt(), (b / count).toInt())
        if (a == 0L) background = Color.DKGRAY
        // A near-white average (e.g. a white glyph) would vanish, so put it on a dark background.
        val luminance = (0.299 * Color.red(background) + 0.587 * Color.green(background) +
            0.114 * Color.blue(background)) / 255.0
        if (luminance > 0.82) background = Color.rgb(48, 48, 52)

        // Full-bleed icons fill the visible area; icons with transparency sit smaller inside it.
        val fullBleed = opaque >= PROBE * PROBE * 0.9
        val inset = if (fullBleed) 0.1667f else 0.2222f
        return AdaptiveIconDrawable(
            ColorDrawable(background),
            InsetDrawable(BitmapDrawable(resources, bitmap), inset),
        )
    }

    private companion object {
        const val PROBE = 24
    }
}

package com.psyberition.indexium.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.util.Xml
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.toBitmap
import org.xmlpull.v1.XmlPullParser

/** An installed icon pack. */
class IconPackInfo(val packageName: String, val label: String, val icon: Drawable?)

/** A loaded icon pack: appfilter component -> drawable resource id. */
class IconPack(
    val packageName: String,
    private val context: Context,
    private val mapping: Map<String, Int>,
    private val densityDpi: Int,
) {
    private val resources = context.packageManager.getResourcesForApplication(packageName)

    /** The pack's drawable for [pkg]/[cls] as a bitmap, or null when the pack doesn't theme it. */
    fun iconFor(pkg: String, cls: String, sizePx: Int): Bitmap? {
        val id = mapping["$pkg/$cls"] ?: return null
        return runCatching {
            ResourcesCompat.getDrawableForDensity(resources, id, densityDpi, null)
                ?.toBitmap(sizePx, sizePx)
        }.getOrNull()
    }
}

/** Finds installed icon packs and parses their appfilter.xml. Call from a background thread. */
object IconPacks {

    private val ACTIONS = listOf(
        "org.adw.launcher.THEMES",
        "com.novalauncher.THEME",
        "com.gau.go.launcherex.theme",
        "com.teslacoilsw.launcher.THEME",
        "org.adw.launcher.icons.ACTION_PICK_ICON",
    )
    private const val ANDDOES_CATEGORY = "com.anddoes.launcher.THEME"

    @Suppress("DEPRECATION")
    fun list(context: Context): List<IconPackInfo> {
        val pm = context.packageManager
        val intents = ACTIONS.map { Intent(it) } +
            Intent(Intent.ACTION_MAIN).addCategory(ANDDOES_CATEGORY)
        val found = LinkedHashMap<String, IconPackInfo>()
        for (intent in intents) {
            for (ri in pm.queryIntentActivities(intent, 0)) {
                val pkg = ri.activityInfo?.packageName ?: continue
                if (pkg == context.packageName || pkg in found) continue
                val appInfo = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull() ?: continue
                found[pkg] = IconPackInfo(
                    packageName = pkg,
                    label = pm.getApplicationLabel(appInfo).toString(),
                    icon = runCatching { pm.getApplicationIcon(pkg) }.getOrNull(),
                )
            }
        }
        return found.values.sortedBy { it.label.lowercase() }
    }

    fun label(context: Context, packageName: String): String? = runCatching {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
    }.getOrNull()

    /** Parses the pack's appfilter.xml (res/xml first, then assets). Null if unusable. */
    fun load(context: Context, packageName: String, densityDpi: Int): IconPack? = runCatching {
        val pm = context.packageManager
        val res = pm.getResourcesForApplication(packageName)
        val parser: XmlPullParser = run {
            val xmlId = res.getIdentifier("appfilter", "xml", packageName)
            if (xmlId != 0) res.getXml(xmlId)
            else Xml.newPullParser().apply {
                val remote = context.createPackageContext(packageName, 0)
                setInput(remote.assets.open("appfilter.xml"), null)
            }
        }
        val mapping = HashMap<String, Int>()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "item") {
                val component = parser.getAttributeValue(null, "component")
                val drawable = parser.getAttributeValue(null, "drawable")
                if (component != null && drawable != null) {
                    val key = normalize(component)
                    if (key != null && key !in mapping) {
                        var id = res.getIdentifier(drawable, "drawable", packageName)
                        if (id == 0) id = res.getIdentifier(drawable, "mipmap", packageName)
                        if (id != 0) mapping[key] = id
                    }
                }
            }
            event = parser.next()
        }
        IconPack(packageName, context, mapping, densityDpi)
    }.getOrNull()

    /** "ComponentInfo{pkg/cls}" -> "pkg/cls" (with a leading-dot class expanded). */
    private fun normalize(component: String): String? {
        val start = component.indexOf('{')
        val end = component.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        val inner = component.substring(start + 1, end)
        val slash = inner.indexOf('/')
        if (slash <= 0) return null
        val pkg = inner.substring(0, slash)
        var cls = inner.substring(slash + 1)
        if (cls.startsWith(".")) cls = pkg + cls
        return "$pkg/$cls"
    }
}

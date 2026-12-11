package com.psyberition.indexium.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.util.Xml
import androidx.core.content.pm.PackageInfoCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.toBitmap
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import org.xmlpull.v1.XmlPullParser

/** An installed icon pack. */
class IconPackInfo(val packageName: String, val label: String, val icon: Bitmap?)

/**
 * A loaded icon pack: appfilter component -> drawable name. Names are turned into resource ids only when an
 * app asks for its icon (so only installed apps cost a lookup), and each lookup is remembered.
 */
class IconPack(
    val packageName: String,
    private val context: Context,
    private val names: Map<String, String>,
    private val densityDpi: Int,
) {
    private val resources = context.packageManager.getResourcesForApplication(packageName)
    private val ids = ConcurrentHashMap<String, Int>()

    private fun resolve(name: String): Int {
        var id = resources.getIdentifier(name, "drawable", packageName)
        if (id == 0) id = resources.getIdentifier(name, "mipmap", packageName)
        return id
    }

    /** The pack's drawable for [pkg]/[cls], or null when the pack doesn't theme it. */
    fun drawableFor(pkg: String, cls: String): Drawable? {
        val name = names["$pkg/$cls"] ?: return null
        val id = ids.getOrPut(name) { resolve(name) }
        if (id == 0) return null
        return runCatching {
            ResourcesCompat.getDrawableForDensity(resources, id, densityDpi, null)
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
                    icon = runCatching { pm.getApplicationIcon(pkg).toBitmap(96, 96) }.getOrNull(),
                )
            }
        }
        return found.values.sortedBy { it.label.lowercase() }
    }

    fun label(context: Context, packageName: String): String? = runCatching {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
    }.getOrNull()

    /**
     * Opens the pack. The component -> drawable-name table comes from a cache file when the pack hasn't been
     * updated since it was written, and is parsed from appfilter.xml (then cached) otherwise. Null if unusable.
     */
    fun load(context: Context, packageName: String, densityDpi: Int): IconPack? = runCatching {
        val names = readCache(context, packageName)
            ?: parse(context, packageName).also { writeCache(context, packageName, it) }
        IconPack(packageName, context, names, densityDpi)
    }.getOrNull()

    /** Parses appfilter.xml (res/xml first, then assets) into component -> drawable name. */
    private fun parse(context: Context, packageName: String): Map<String, String> {
        val res = context.packageManager.getResourcesForApplication(packageName)
        val parser: XmlPullParser = run {
            val xmlId = res.getIdentifier("appfilter", "xml", packageName)
            if (xmlId != 0) res.getXml(xmlId)
            else Xml.newPullParser().apply {
                val remote = context.createPackageContext(packageName, 0)
                setInput(remote.assets.open("appfilter.xml"), null)
            }
        }
        val names = HashMap<String, String>()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "item") {
                val component = parser.getAttributeValue(null, "component")
                val drawable = parser.getAttributeValue(null, "drawable")
                if (component != null && drawable != null) {
                    val key = normalize(component)
                    if (key != null && key !in names) names[key] = drawable
                }
            }
            event = parser.next()
        }
        return names
    }

    private fun cacheFile(context: Context, packageName: String) =
        File(File(context.filesDir, "iconpacks"), "$packageName.tsv")

    /** Identifies this build of the pack, so an updated pack invalidates its cache. */
    private fun stamp(context: Context, packageName: String): String? = runCatching {
        val info = context.packageManager.getPackageInfo(packageName, 0)
        "${PackageInfoCompat.getLongVersionCode(info)}:${info.lastUpdateTime}"
    }.getOrNull()

    private fun readCache(context: Context, packageName: String): Map<String, String>? = runCatching {
        val file = cacheFile(context, packageName)
        val stamp = stamp(context, packageName) ?: return null
        if (!file.isFile) return null
        decodeCache(file.readText(), stamp)
    }.getOrNull()

    private fun writeCache(context: Context, packageName: String, names: Map<String, String>) {
        runCatching {
            val stamp = stamp(context, packageName) ?: return
            val file = cacheFile(context, packageName)
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(encodeCache(stamp, names))
            if (!tmp.renameTo(file)) tmp.delete()
        }
    }

    /** First line: format + [stamp]; then one "component<TAB>drawable" per line. */
    internal fun encodeCache(stamp: String, names: Map<String, String>): String =
        buildString {
            append(CACHE_FORMAT).append('\t').append(stamp).append('\n')
            for ((component, drawable) in names) append(component).append('\t').append(drawable).append('\n')
        }

    /** The table in [text], or null if it was written for another pack build or is damaged. */
    internal fun decodeCache(text: String, stamp: String): Map<String, String>? {
        val lines = text.split('\n')
        if (lines.isEmpty() || lines[0] != "$CACHE_FORMAT\t$stamp") return null
        val names = HashMap<String, String>(lines.size * 2)
        for (i in 1 until lines.size) {
            val line = lines[i]
            if (line.isEmpty()) continue
            val tab = line.indexOf('\t')
            if (tab <= 0 || tab == line.length - 1) return null
            names[line.substring(0, tab)] = line.substring(tab + 1)
        }
        return names
    }

    private const val CACHE_FORMAT = "v1"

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

package com.psyberition.indexium.data

import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.UserHandle
import androidx.compose.runtime.Immutable

/** One app shortcut (a Discord DM, a "New message", a pinned chat...). */
@Immutable
class ShortcutEntry(
    val shortcutId: String,
    val packageName: String,
    val user: UserHandle,
    val label: String,
    val appLabel: String,
    internal val info: ShortcutInfo,
    /** Platform categories of the shortcut (a chat app's conversation shortcuts carry one). */
    val categories: Set<String> = emptySet(),
) {
    val key: String = ItemKeys.SHORTCUT + packageName + "/" + shortcutId + "#" + user.hashCode()
}

/**
 * Indexes launcher shortcuts through [LauncherApps.getShortcuts]. Needs the default home role;
 * without it the platform refuses (SecurityException) and [loadAll] returns null.
 */
class ShortcutsSource(context: Context) {
    private val appContext = context.applicationContext
    private val launcherApps = appContext.getSystemService(LauncherApps::class.java)
    private val densityDpi = appContext.resources.displayMetrics.densityDpi

    private val queryFlags: Int = LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
        LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED or
        // Cached shortcuts are where chat apps keep their conversations (Discord DMs on Android 11+).
        (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) LauncherApps.ShortcutQuery.FLAG_MATCH_CACHED else 0)

    /** True while this app holds the home role, which [LauncherApps.getShortcuts] requires. */
    fun hasAccess(): Boolean = runCatching { launcherApps.hasShortcutHostPermission() }.getOrDefault(false)

    /**
     * All enabled shortcuts of [apps]'s packages, sorted by label, or null when access is missing.
     * Blocking: call off the main thread.
     */
    fun loadAll(apps: List<AppEntry>): List<ShortcutEntry>? {
        if (!hasAccess()) return null
        val out = ArrayList<ShortcutEntry>()
        val seen = HashSet<String>()
        val labels = apps.associate { (it.componentName.packageName to it.user.hashCode()) to it.label }
        for ((pkg, user) in apps.map { it.componentName.packageName to it.user }.distinct()) {
            val query = LauncherApps.ShortcutQuery().setPackage(pkg).setQueryFlags(queryFlags)
            val infos = try {
                launcherApps.getShortcuts(query, user)
            } catch (_: SecurityException) {
                return null
            } catch (_: Exception) {
                null
            } ?: continue
            for (info in infos) {
                if (!info.isEnabled) continue
                val label = (info.shortLabel ?: info.longLabel)?.toString()?.trim().orEmpty()
                if (label.isEmpty()) continue
                val entry = ShortcutEntry(
                    info.id, pkg, user, label, labels[pkg to user.hashCode()] ?: pkg, info,
                    info.categories.orEmpty().toSet(),
                )
                if (seen.add(entry.key)) out += entry
            }
        }
        return out.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
    }

    fun icon(entry: ShortcutEntry): Drawable? =
        runCatching { launcherApps.getShortcutIconDrawable(entry.info, densityDpi) }.getOrNull()

    fun start(entry: ShortcutEntry): Boolean = runCatching {
        launcherApps.startShortcut(entry.packageName, entry.shortcutId, null, null, entry.user)
    }.isSuccess
}

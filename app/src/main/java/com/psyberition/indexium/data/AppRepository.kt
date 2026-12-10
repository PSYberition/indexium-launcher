package com.psyberition.indexium.data

import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.os.UserHandle
import android.util.LruCache
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Data layer for the list of launchable apps. Uses [LauncherApps], which reports
 * activities across all of the user's profiles and delivers package-change callbacks.
 * All loading happens on [Dispatchers.IO].
 */
class AppRepository(
    context: Context,
    private val scope: CoroutineScope,
) {
    private val appContext = context.applicationContext
    private val launcherApps = appContext.getSystemService(LauncherApps::class.java)
    private val densityDpi = appContext.resources.displayMetrics.densityDpi
    private val iconSizePx = (ICON_SIZE_DP * appContext.resources.displayMetrics.density).toInt()

    private val _apps = MutableStateFlow<List<AppEntry>>(emptyList())
    val apps: StateFlow<List<AppEntry>> = _apps.asStateFlow()

    private val prefs = appContext.getSharedPreferences("indexium", Context.MODE_PRIVATE)

    /** Selected icon pack package, or null for system icons. */
    private val _iconPack = MutableStateFlow(prefs.getString(PREF_ICON_PACK, null))
    val iconPack: StateFlow<String?> = _iconPack.asStateFlow()

    /** Bumped whenever icons must be re-read (pack changed or finished loading). */
    private val _iconEpoch = MutableStateFlow(0)
    val iconEpoch: StateFlow<Int> = _iconEpoch.asStateFlow()

    @Volatile private var activePack: IconPack? = null
    private var packJob: Job? = null

    private val iconCache = LruCache<String, Bitmap>(ICON_CACHE_SIZE)
    private val reloadMutex = Mutex()
    private var reloadJob: Job? = null
    private var started = false

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) = reload()
        override fun onPackageAdded(packageName: String, user: UserHandle) = reload()
        override fun onPackageChanged(packageName: String, user: UserHandle) = reload()
        override fun onPackagesAvailable(
            packageNames: Array<out String>, user: UserHandle, replacing: Boolean,
        ) = reload()
        override fun onPackagesUnavailable(
            packageNames: Array<out String>, user: UserHandle, replacing: Boolean,
        ) = reload()
    }

    /** Starts watching for package changes and loads the list. */
    fun start() {
        if (started) return
        started = true
        launcherApps.registerCallback(callback)
        reload()
        applyIconPack(_iconPack.value, persist = false)
    }

    /** Selects an icon pack ([packageName] null = system icons), persists it and refreshes icons. */
    fun setIconPack(packageName: String?) = applyIconPack(packageName, persist = true)

    private fun applyIconPack(packageName: String?, persist: Boolean) {
        if (persist) prefs.edit().apply { if (packageName == null) remove(PREF_ICON_PACK) else putString(PREF_ICON_PACK, packageName) }.apply()
        _iconPack.value = packageName
        packJob?.cancel()
        packJob = scope.launch {
            val pack = if (packageName == null) null
            else withContext(Dispatchers.IO) { IconPacks.load(appContext, packageName, densityDpi) }
            activePack = pack
            iconCache.evictAll()
            _iconEpoch.value++
        }
    }

    suspend fun installedIconPacks(): List<IconPackInfo> =
        withContext(Dispatchers.IO) { IconPacks.list(appContext) }

    fun stop() {
        if (!started) return
        started = false
        launcherApps.unregisterCallback(callback)
    }

    fun reload() {
        reloadJob?.cancel()
        reloadJob = scope.launch {
            reloadMutex.withLock {
                val loaded = withContext(Dispatchers.IO) { loadApps() }
                // Icons may have changed with the package; reload them lazily.
                iconCache.evictAll()
                _apps.value = loaded
            }
        }
    }

    private fun loadApps(): List<AppEntry> =
        launcherApps.profiles
            .flatMap { user ->
                launcherApps.getActivityList(null, user).map { info ->
                    AppEntry(
                        label = info.label?.toString().orEmpty(),
                        componentName = info.componentName,
                        user = user,
                    )
                }
            }
            .sortedAlphabetically()

    /** Returns the app icon, loading it off the main thread and caching the result. */
    suspend fun loadIcon(entry: AppEntry): Bitmap? {
        iconCache.get(entry.key)?.let { return it }
        return withContext(Dispatchers.IO) {
            iconCache.get(entry.key) ?: run {
                val pack = activePack
                val icon = pack?.iconFor(
                    entry.componentName.packageName, entry.componentName.className, iconSizePx,
                ) ?: runCatching {
                    launcherApps.getActivityList(entry.componentName.packageName, entry.user)
                        .firstOrNull { it.componentName == entry.componentName }
                        ?.getBadgedIcon(densityDpi)
                        ?.toBitmap(iconSizePx, iconSizePx)
                }.getOrNull()
                // Don't cache a result computed for a pack that has since been replaced.
                if (icon != null && pack === activePack) iconCache.put(entry.key, icon)
                icon
            }
        }
    }

    /** Cached icon if already loaded, for showing it immediately without a flash. */
    fun cachedIcon(entry: AppEntry): Bitmap? = iconCache.get(entry.key)

    fun launch(entry: AppEntry) {
        runCatching {
            launcherApps.startMainActivity(entry.componentName, entry.user, null, null)
        }
    }

    private companion object {
        const val PREF_ICON_PACK = "icon_pack"
        const val ICON_CACHE_SIZE = 256
        const val ICON_SIZE_DP = 48
    }
}

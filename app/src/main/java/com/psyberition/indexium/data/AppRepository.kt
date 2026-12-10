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
    }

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
            iconCache.get(entry.key) ?: runCatching {
                launcherApps.getActivityList(entry.componentName.packageName, entry.user)
                    .firstOrNull { it.componentName == entry.componentName }
                    ?.getBadgedIcon(densityDpi)
                    ?.toBitmap(iconSizePx, iconSizePx)
            }.getOrNull()?.also { iconCache.put(entry.key, it) }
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
        const val ICON_CACHE_SIZE = 256
        const val ICON_SIZE_DP = 48
    }
}

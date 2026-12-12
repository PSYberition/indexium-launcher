package com.psyberition.indexium.data

import android.content.Context
import android.os.Build
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.UserHandle
import android.util.LruCache
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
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
    private val density = appContext.resources.displayMetrics.density
    private val shaper = IconShaper(appContext.resources)

    /** Installed apps as the system names them (Indexium itself left out). */
    private val rawApps = MutableStateFlow<List<AppEntry>>(emptyList())

    /** Custom app names by [AppEntry.key]; one preference per app, in their own file. */
    private val namePrefs = appContext.getSharedPreferences("indexium_app_names", Context.MODE_PRIVATE)
    private val customNames = MutableStateFlow(
        namePrefs.all.mapNotNull { (key, value) -> (value as? String)?.let { key to it } }.toMap(),
    )

    /** The user's tags by [AppEntry.key]; none by default. One preference per app, in their own file. */
    private val tagPrefs = appContext.getSharedPreferences("indexium_app_tags", Context.MODE_PRIVATE)
    private val customTags = MutableStateFlow(
        tagPrefs.all.mapNotNull { (key, value) -> (value as? String)?.let(::decodeTags)?.takeIf { it.isNotEmpty() }?.let { key to it } }.toMap(),
    )

    /** The apps with custom names and tags applied, sorted by the name shown. */
    val apps: StateFlow<List<AppEntry>> = combine(rawApps, customNames, customTags) { raw, names, tags ->
        raw.withCustomizations(names, tags)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    private val prefs = appContext.getSharedPreferences("indexium", Context.MODE_PRIVATE)

    /** Selected icon pack package, or null for system icons. */
    private val _iconPack = MutableStateFlow(prefs.getString(PREF_ICON_PACK, null))
    val iconPack: StateFlow<String?> = _iconPack.asStateFlow()

    /** Icon size, shape, force-shape and colored-cards options. */
    /** Whether the user ever chose "Large icons" (or changed another icon option, which saves it too). */
    private var largeIconsChosen = prefs.contains(PREF_ICON_LARGE)
    private val _iconStyle = MutableStateFlow(loadIconStyle())
    val iconStyle: StateFlow<IconStyle> = _iconStyle.asStateFlow()

    /** "Compact search bar": the smaller 52dp search pill instead of one as tall as a card. */
    private val _compactSearchBar = MutableStateFlow(prefs.getBoolean(PREF_COMPACT_SEARCH_BAR, false))
    val compactSearchBar: StateFlow<Boolean> = _compactSearchBar.asStateFlow()

    fun setCompactSearchBar(on: Boolean) {
        _compactSearchBar.value = on
        prefs.edit().putBoolean(PREF_COMPACT_SEARCH_BAR, on).apply()
    }

    /** "Force portrait": on by default, locks the launcher to portrait. */
    private val _forcePortrait = MutableStateFlow(prefs.getBoolean(PREF_FORCE_PORTRAIT, true))
    val forcePortrait: StateFlow<Boolean> = _forcePortrait.asStateFlow()

    fun setForcePortrait(on: Boolean) {
        _forcePortrait.value = on
        prefs.edit().putBoolean(PREF_FORCE_PORTRAIT, on).apply()
    }

    /**
     * "Single column": shows every card list as one column instead of the two-column grid. Until the
     * user flips it, the default follows the screen size and font size (on when smallest width / font scale
     * is below 400). The key is
     * only written by [setSingleColumn], so a missing key means never set.
     */
    private var singleColumnChoice: Boolean? = SingleColumn.storedChoice(
        prefs.contains(PREF_SINGLE_COLUMN),
        prefs.getBoolean(PREF_SINGLE_COLUMN, false),
    )
    private val _singleColumn = MutableStateFlow(resolveSingleColumn())
    val singleColumn: StateFlow<Boolean> = _singleColumn.asStateFlow()

    private fun resolveSingleColumn(): Boolean =
        appContext.resources.configuration.let {
            SingleColumn.resolve(singleColumnChoice, it.smallestScreenWidthDp, it.fontScale)
        }

    fun setSingleColumn(on: Boolean) {
        singleColumnChoice = on
        _singleColumn.value = on
        prefs.edit().putBoolean(PREF_SINGLE_COLUMN, on).apply()
    }

    /**
     * Re-applies the screen-size and font-size default after a configuration change (for example the system
     * display or font size). Does nothing once the user has chosen.
     */
    fun refreshSingleColumnDefault() {
        if (singleColumnChoice == null) _singleColumn.value = resolveSingleColumn()
    }

    /**
     * Re-applies the screen-size default for "Large icons" after a configuration change (for example
     * unfolding a foldable). Does nothing once the user has chosen.
     */
    fun refreshLargeIconsDefault() {
        if (largeIconsChosen) return
        val current = _iconStyle.value
        val large = LargeIconsDefault.resolve(null, appContext.resources.configuration.smallestScreenWidthDp)
        if (large == current.large) return
        val style = current.copy(large = large)
        _iconStyle.value = style
        config = RenderConfig(config.pack, style, sizePxFor(style))
        _iconEpoch.value++
    }

    /** "Left-handed": off by default, so the layout leans right; on mirrors it to the left. */
    private val _leftHanded = MutableStateFlow(prefs.getBoolean(PREF_LEFT_HANDED, false))
    val leftHanded: StateFlow<Boolean> = _leftHanded.asStateFlow()

    fun setLeftHanded(on: Boolean) {
        _leftHanded.value = on
        prefs.edit().putBoolean(PREF_LEFT_HANDED, on).apply()
    }

    /** "Max history": how many entries the History page shows; null = as many as fit on the screen. */
    private val _historyMax = MutableStateFlow(
        if (prefs.contains(PREF_HISTORY_MAX)) prefs.getInt(PREF_HISTORY_MAX, 0).takeIf { it > 0 } else null,
    )
    val historyMax: StateFlow<Int?> = _historyMax.asStateFlow()

    fun setHistoryMax(max: Int?) {
        _historyMax.value = max
        prefs.edit().apply { if (max == null) remove(PREF_HISTORY_MAX) else putInt(PREF_HISTORY_MAX, max) }.apply()
    }

    /** "Exclude favorites": on by default, so dock favorites are hidden from the History page. */
    private val _excludeFavorites = MutableStateFlow(loadExcludeFavorites())
    val excludeFavorites: StateFlow<Boolean> = _excludeFavorites.asStateFlow()

    fun setExcludeFavorites(on: Boolean) {
        _excludeFavorites.value = on
        prefs.edit().putBoolean(PREF_EXCLUDE_FAVORITES, on).apply()
    }

    /**
     * Reads "Exclude favorites". A 0.6.2 "Show favorites in history" value is carried over inverted
     * into the new key (and the old key removed), so History shows the same items as before.
     */
    private fun loadExcludeFavorites(): Boolean {
        val excludeSaved = if (prefs.contains(PREF_EXCLUDE_FAVORITES)) prefs.getBoolean(PREF_EXCLUDE_FAVORITES, true) else null
        val legacyShowSaved = if (prefs.contains(PREF_LEGACY_SHOW_FAVORITES_IN_HISTORY)) {
            prefs.getBoolean(PREF_LEGACY_SHOW_FAVORITES_IN_HISTORY, false)
        } else null
        val exclude = History.resolveExcludeFavorites(excludeSaved, legacyShowSaved)
        if (legacyShowSaved != null) {
            prefs.edit().putBoolean(PREF_EXCLUDE_FAVORITES, exclude).remove(PREF_LEGACY_SHOW_FAVORITES_IN_HISTORY).apply()
        }
        return exclude
    }

    /** The look of the search pill, Settings cards and dialogs. Until the user picks one, For you on Android 12+ and Dark below. */
    private val _surfaceStyle = MutableStateFlow(SurfaceStyle.resolve(prefs.getString(PREF_SURFACE_STYLE, null), Build.VERSION.SDK_INT))
    val surfaceStyle: StateFlow<SurfaceStyle> = _surfaceStyle.asStateFlow()

    fun setSurfaceStyle(style: SurfaceStyle) {
        _surfaceStyle.value = style
        prefs.edit().putString(PREF_SURFACE_STYLE, style.name).apply()
    }

    /** "Default search": key of the search app used when the magnifier finds no result (null = auto). */
    private val _defaultSearch = MutableStateFlow<String?>(prefs.getString(PREF_DEFAULT_SEARCH, null))
    val defaultSearch: StateFlow<String?> = _defaultSearch.asStateFlow()

    fun setDefaultSearch(key: String) {
        _defaultSearch.value = key
        prefs.edit().putString(PREF_DEFAULT_SEARCH, key).apply()
    }

    /**
     * Search apps the user shows (packages). Null until first setup, when the default roles
     * (default browser, default music app, Google app, YouTube, Play Store) are stored.
     */
    private val _enabledSearchApps = MutableStateFlow<Set<String>?>(
        if (prefs.contains(PREF_ENABLED_SEARCH_APPS)) prefs.getStringSet(PREF_ENABLED_SEARCH_APPS, emptySet())!!.toSet() else null,
    )
    val enabledSearchApps: StateFlow<Set<String>?> = _enabledSearchApps.asStateFlow()

    /** Stores the first-setup defaults once; later calls do nothing. */
    fun initEnabledSearchApps(defaults: Set<String>) {
        if (_enabledSearchApps.value != null) return
        saveEnabledSearchApps(defaults)
    }

    /** True once the one-time 0.7.3 default-music migration has run. */
    val searchMusicMigrationDone: Boolean get() = prefs.getBoolean(PREF_SEARCH_MUSIC_MIGRATION_073, false)

    /**
     * One-time 0.7.3 migration: turns the default music app [music] on in the stored enabled search
     * apps (nothing else changes), then marks the migration done. If first setup hasn't stored the
     * enabled set yet, nothing is written and the migration waits for a later scan.
     */
    fun migrateSearchMusicDefault(music: String?) {
        if (searchMusicMigrationDone) return
        val current = _enabledSearchApps.value ?: return
        // No music app found yet: leave it pending so a later scan can still turn one on.
        if (music == null) return
        val updated = SearchApps.withDefaultMusicEnabled(current, music) ?: return
        if (updated != current) saveEnabledSearchApps(updated)
        prefs.edit().putBoolean(PREF_SEARCH_MUSIC_MIGRATION_073, true).apply()
    }

    fun setSearchAppEnabled(packageName: String, enabled: Boolean) {
        val current = _enabledSearchApps.value ?: emptySet()
        saveEnabledSearchApps(if (enabled) current + packageName else current - packageName)
    }

    private fun saveEnabledSearchApps(set: Set<String>) {
        _enabledSearchApps.value = set
        prefs.edit().putStringSet(PREF_ENABLED_SEARCH_APPS, set).apply()
    }

    /** Bumped whenever icons must be re-read (pack changed or finished loading). */
    private val _iconEpoch = MutableStateFlow(0)
    val iconEpoch: StateFlow<Int> = _iconEpoch.asStateFlow()

    /** Everything an icon render depends on; replaced as a whole so stale renders can be spotted. */
    private class RenderConfig(
        val pack: IconPack?,
        val style: IconStyle,
        val sizePx: Int,
        /** Rendered icons for exactly this config, so swapping configs swaps the whole set at once. */
        val cache: LruCache<String, RenderedIcon> = LruCache(ICON_CACHE_SIZE),
    )

    @Volatile private var config = RenderConfig(null, _iconStyle.value, sizePxFor(_iconStyle.value))
    private var packJob: Job? = null

    private val iconCache: LruCache<String, RenderedIcon> get() = config.cache
    /** Completes once the saved icon pack is in place, so the first icons are not drawn with system icons. */
    private val initialPackReady = CompletableDeferred<Unit>()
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
            val first = !initialPackReady.isCompleted
            try {
                val pack = if (packageName == null) null
                else withContext(Dispatchers.IO) { IconPacks.load(appContext, packageName, densityDpi) }
                val next = RenderConfig(pack, _iconStyle.value, sizePxFor(_iconStyle.value))
                // Draw the installed apps with the new pack before swapping, so the icons on screen stay
                // until the whole new set is ready instead of going blank and filling back in.
                if (!first) prerender(next)
                config = next
                _iconEpoch.value++
            } finally {
                initialPackReady.complete(Unit)
            }
        }
    }

    /** Fills [cfg]'s cache with the installed apps' icons. */
    private suspend fun prerender(cfg: RenderConfig) = withContext(Dispatchers.IO) {
        val gate = Semaphore(PRERENDER_PARALLELISM)
        coroutineScope {
            for (entry in rawApps.value) {
                launch {
                    gate.withPermit { renderApp(cfg, entry)?.let { cfg.cache.put(entry.key, it) } }
                }
            }
        }
    }

    fun setLargeIcons(large: Boolean) = updateStyle { it.copy(large = large) }

    fun setIconShape(shape: IconShape) = updateStyle { it.copy(shape = shape) }

    fun setForceShape(force: Boolean) = updateStyle { it.copy(force = force) }

    fun setColoredCards(on: Boolean) = updateStyle { it.copy(coloredCards = on) }

    /**
     * Reads the saved icon options. A saved "Full card" shape (0.3.1 to 0.6.0) becomes Colored cards
     * on with the System shape, and the new values are written back.
     */
    private fun loadIconStyle(): IconStyle {
        val savedShape = prefs.getString(PREF_ICON_SHAPE, null)
        val legacyFullCard = savedShape == LEGACY_FULL_CARD_SHAPE
        val style = IconStyle(
            large = LargeIconsDefault.resolve(
                if (prefs.contains(PREF_ICON_LARGE)) prefs.getBoolean(PREF_ICON_LARGE, false) else null,
                appContext.resources.configuration.smallestScreenWidthDp,
            ),
            shape = savedShape?.let { name -> IconShape.entries.firstOrNull { it.name == name } } ?: IconShape.System,
            force = prefs.getBoolean(PREF_ICON_FORCE, false),
            coloredCards = prefs.getBoolean(PREF_COLORED_CARDS, false) || legacyFullCard,
        )
        if (legacyFullCard) {
            prefs.edit()
                .putString(PREF_ICON_SHAPE, style.shape.name)
                .putBoolean(PREF_COLORED_CARDS, true)
                .apply()
        }
        return style
    }

    private fun updateStyle(change: (IconStyle) -> IconStyle) {
        largeIconsChosen = true
        val style = change(_iconStyle.value)
        prefs.edit()
            .putBoolean(PREF_ICON_LARGE, style.large)
            .putString(PREF_ICON_SHAPE, style.shape.name)
            .putBoolean(PREF_ICON_FORCE, style.force)
            .putBoolean(PREF_COLORED_CARDS, style.coloredCards)
            .apply()
        _iconStyle.value = style
        config = RenderConfig(config.pack, style, sizePxFor(style))
        _iconEpoch.value++
    }

    private fun sizePxFor(style: IconStyle): Int =
        ((if (style.large) ICON_SIZE_LARGE_DP else ICON_SIZE_DP) * density).toInt()

    /** Re-queries the installed apps, re-reads the icon pack and redraws every icon. */
    fun reloadAll() {
        reload()
        applyIconPack(_iconPack.value, persist = false)
    }

    @Volatile private var lastIconPacks: List<IconPackInfo>? = null

    /** The pack list from the last lookup, to show at once while a fresh one is gathered. */
    fun cachedIconPacks(): List<IconPackInfo>? = lastIconPacks

    suspend fun installedIconPacks(): List<IconPackInfo> =
        withContext(Dispatchers.IO) { IconPacks.list(appContext).also { lastIconPacks = it } }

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
                rawApps.value = loaded
            }
        }
    }

    private fun loadApps(): List<AppEntry> =
        launcherApps.profiles
            .flatMap { user ->
                launcherApps.getActivityList(null, user)
                    // Indexium never lists itself (drawer, history, search, links and the dock all start here).
                    .filter { it.componentName.packageName != appContext.packageName }
                    .map { info ->
                        AppEntry(
                            label = info.label?.toString().orEmpty(),
                            componentName = info.componentName,
                            user = user,
                        )
                    }
            }
            .sortedAlphabetically()

    /** Replaces the tags of [entry] with [tags] (cleaned; an empty list removes them). */
    fun setAppTags(entry: AppEntry, tags: List<String>) {
        val clean = cleanTags(tags)
        tagPrefs.edit().apply { if (clean.isEmpty()) remove(entry.key) else putString(entry.key, encodeTags(clean)) }.apply()
        customTags.value = customTags.value.toMutableMap().also { if (clean.isEmpty()) it.remove(entry.key) else it[entry.key] = clean }
    }

    /** Gives [entry] the custom name [typed], or goes back to its original name if that is blank or unchanged. */
    fun setAppName(entry: AppEntry, typed: String) {
        val name = cleanAppName(typed, entry.originalLabel)
        namePrefs.edit().apply { if (name == null) remove(entry.key) else putString(entry.key, name) }.apply()
        customNames.value = customNames.value.toMutableMap().also { if (name == null) it.remove(entry.key) else it[entry.key] = name }
    }

    /** Returns the app icon (shaped per the icon style), loading it off the main thread and caching it. */
    suspend fun loadIcon(entry: AppEntry): RenderedIcon? {
        initialPackReady.await()
        iconCache.get(entry.key)?.let { return it }
        return withContext(Dispatchers.IO) {
            iconCache.get(entry.key) ?: run {
                val cfg = config
                val icon = renderApp(cfg, entry)
                // Don't cache a result computed for a pack or style that has since been replaced.
                if (icon != null && cfg === config) cfg.cache.put(entry.key, icon)
                icon
            }
        }
    }

    private fun renderApp(cfg: RenderConfig, entry: AppEntry): RenderedIcon? {
        val drawable = cfg.pack?.drawableFor(
            entry.componentName.packageName, entry.componentName.className,
        ) ?: runCatching {
            launcherApps.getActivityList(entry.componentName.packageName, entry.user)
                .firstOrNull { it.componentName == entry.componentName }
                ?.getBadgedIcon(densityDpi)
        }.getOrNull()
        return drawable?.let {
            runCatching {
                shaper.render(it, cfg.sizePx, cfg.style, entry.componentName.packageName.hashCode())
            }.getOrNull()
        }
    }

    /** Cached icon if already loaded, for showing it immediately without a flash. */
    fun cachedIcon(entry: AppEntry): RenderedIcon? = iconCache.get(entry.key)

    fun cachedIconByKey(key: String): RenderedIcon? = iconCache.get(key)

    /** Icon size in pixels at the current "Large icons" setting. */
    val iconSizePx: Int get() = config.sizePx

    /**
     * Renders a drawable that isn't an app icon (a shortcut's) with the icon style, cached under [key].
     * [drawable] runs on the IO dispatcher.
     */
    suspend fun loadShaped(key: String, seed: Int, drawable: () -> Drawable?): RenderedIcon? {
        iconCache.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            iconCache.get(key) ?: run {
                val cfg = config
                val icon = drawable()?.let {
                    runCatching { shaper.render(it, cfg.sizePx, cfg.style, seed) }.getOrNull()
                }
                if (icon != null && cfg === config) cfg.cache.put(key, icon)
                icon
            }
        }
    }

    /**
     * A contact's avatar (photo or initial) for the grid, history and dock. In "Colored cards" mode it
     * also carries the contact card fill: a pastel from the contact's own photo (Palette), or the
     * surface style when the contact has no photo. Cached under [key].
     */
    suspend fun loadContactIcon(key: String, contact: ContactEntry, photo: (ContactEntry) -> Bitmap?, avatar: (sizePx: Int) -> Bitmap): RenderedIcon? {
        iconCache.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            iconCache.get(key) ?: run {
                val cfg = config
                val icon = runCatching {
                    val avatar = avatar(cfg.sizePx)
                    val fill = if (!cfg.style.coloredCards) null else contactCardFill(
                        photo(contact)?.let { own ->
                            val small = Bitmap.createScaledBitmap(own, 96, 96, true)
                            ContactCardColors.fromPhoto(small).also { if (small !== own) small.recycle() }
                        },
                    )
                    RenderedIcon(avatar, contactFill = fill)
                }.getOrNull()
                if (icon != null && cfg === config) cfg.cache.put(key, icon)
                icon
            }
        }
    }

    /** Caches an unshaped bitmap (contact photo, badge) under [key]. [bitmap] runs on the IO dispatcher. */
    suspend fun loadPlain(key: String, bitmap: (sizePx: Int) -> Bitmap?): RenderedIcon? {
        iconCache.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            iconCache.get(key) ?: run {
                val cfg = config
                val icon = runCatching { bitmap(cfg.sizePx) }.getOrNull()?.let { RenderedIcon(it) }
                if (icon != null && cfg === config) cfg.cache.put(key, icon)
                icon
            }
        }
    }

    /**
     * The icon for a search app (search apps bar and the Search apps dialogs), through the same
     * pipeline as the grid and the dock: the icon pack's entry for the app's launcher component, the
     * shape, Force shape, Large icons and Colored cards. Cached under [key].
     */
    suspend fun loadSearchAppIcon(key: String, packageName: String): RenderedIcon? {
        initialPackReady.await()
        iconCache.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            iconCache.get(key) ?: run {
                val cfg = config
                val drawable = launcherIconDrawable(cfg.pack, packageName)
                val icon = drawable?.let {
                    runCatching { shaper.render(it, cfg.sizePx, cfg.style, packageName.hashCode()) }.getOrNull()
                }
                if (icon != null && cfg === config) cfg.cache.put(key, icon)
                icon
            }
        }
    }

    /**
     * The icon of [packageName]'s launcher activity (the one the app drawer shows), looked up in
     * [pack] by that component so the pack's appfilter entry matches; the system launcher icon
     * otherwise, and the package icon if the app has no launcher activity.
     */
    private fun launcherIconDrawable(pack: IconPack?, packageName: String): Drawable? {
        val me = android.os.Process.myUserHandle()
        val users = listOf(me) + runCatching { launcherApps.profiles.filter { it != me } }.getOrDefault(emptyList())
        val activities = users.flatMap { user ->
            runCatching { launcherApps.getActivityList(packageName, user) }.getOrDefault(emptyList())
        }
        if (pack != null) {
            val launchIntentClass = runCatching {
                appContext.packageManager.getLaunchIntentForPackage(packageName)?.component?.className
            }.getOrNull()
            val classes = SearchApps.iconLookupClasses(activities.map { it.componentName.className }, launchIntentClass)
            for (cls in classes) {
                pack.drawableFor(packageName, cls)?.let { return it }
            }
        }
        return activities.firstOrNull()?.let { info -> runCatching { info.getBadgedIcon(densityDpi) }.getOrNull() }
            ?: runCatching { appContext.packageManager.getApplicationIcon(packageName) }.getOrNull()
    }

    /** The plain launcher icon of the first activity of [packageName], e.g. as a corner badge. */
    fun packageIconDrawable(packageName: String, user: UserHandle): Drawable? = runCatching {
        launcherApps.getActivityList(packageName, user).firstOrNull()?.getBadgedIcon(densityDpi)
    }.getOrNull()

    fun openAppInfo(entry: AppEntry): Boolean =
        runCatching { launcherApps.startAppDetailsActivity(entry.componentName, entry.user, null, null) }.isSuccess

    /** Opens the system App info screen of [packageName]. */
    fun openPackageInfo(packageName: String): Boolean = runCatching {
        appContext.startActivity(
            Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        true
    }.getOrDefault(false)

    /**
     * Whether the system would let the user uninstall [entry]: not a system app (unless it has been
     * updated, when "uninstall" removes the update) and not Indexium itself.
     */
    fun canUninstall(entry: AppEntry): Boolean = runCatching {
        val pkg = entry.componentName.packageName
        if (pkg == appContext.packageName) return false
        val flags = launcherApps.getApplicationInfo(pkg, 0, entry.user)?.flags ?: return false
        val system = flags and ApplicationInfo.FLAG_SYSTEM != 0
        val updatedSystem = flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP != 0
        !system || updatedSystem
    }.getOrDefault(false)

    /** Starts the system uninstall flow for [entry] (in its own profile). False if it couldn't start. */
    fun uninstall(entry: AppEntry): Boolean = runCatching {
        val intent = Intent(Intent.ACTION_DELETE, Uri.fromParts("package", entry.componentName.packageName, null))
            .putExtra(Intent.EXTRA_USER, entry.user)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        appContext.startActivity(intent)
        true
    }.getOrDefault(false)

    /** Starts the launcher activity of [packageName] (for custom links that only name an app). */
    fun launchPackage(packageName: String): Boolean = runCatching {
        val info = launcherApps.profiles.firstNotNullOfOrNull { user ->
            launcherApps.getActivityList(packageName, user).firstOrNull()?.let { it to user }
        } ?: return false
        launcherApps.startMainActivity(info.first.componentName, info.second, null, null)
        true
    }.getOrDefault(false)

    fun launch(entry: AppEntry) {
        runCatching {
            launcherApps.startMainActivity(entry.componentName, entry.user, null, null)
        }
    }

    private companion object {
        const val PREF_ICON_PACK = "icon_pack"
        const val PREF_HISTORY_MAX = "history_max"
        const val ICON_CACHE_SIZE = 384
        const val PRERENDER_PARALLELISM = 4
        const val PREF_ICON_LARGE = "icon_large"
        const val PREF_ICON_SHAPE = "icon_shape"
        const val PREF_ICON_FORCE = "icon_force"
        const val PREF_COLORED_CARDS = "colored_cards"
        const val PREF_COMPACT_SEARCH_BAR = "compact_search_bar"
        const val PREF_FORCE_PORTRAIT = "force_portrait"
        const val PREF_SINGLE_COLUMN = "single_column"
        const val PREF_LEFT_HANDED = "left_handed"
        const val PREF_EXCLUDE_FAVORITES = "exclude_favorites"
        const val PREF_LEGACY_SHOW_FAVORITES_IN_HISTORY = "show_favorites_in_history"
        const val PREF_SURFACE_STYLE = "surface_style"
        const val PREF_DEFAULT_SEARCH = "default_search"
        const val PREF_ENABLED_SEARCH_APPS = "search_apps_enabled"
        const val PREF_SEARCH_MUSIC_MIGRATION_073 = "search_music_migration_073"
        const val ICON_SIZE_DP = 48
        const val ICON_SIZE_LARGE_DP = 60
    }
}

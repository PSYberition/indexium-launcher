package com.psyberition.indexium.ui
import com.psyberition.indexium.data.SurfaceStyle

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.psyberition.indexium.data.AppEntry
import com.psyberition.indexium.data.ActionOption
import com.psyberition.indexium.data.ActionShortcut
import com.psyberition.indexium.data.AppRepository
import com.psyberition.indexium.data.ContactAction
import com.psyberition.indexium.data.ContactActionOptions
import com.psyberition.indexium.data.LauncherDefaultApps
import com.psyberition.indexium.data.LauncherDefaultsStore
import com.psyberition.indexium.data.ShortcutFolding
import kotlinx.coroutines.withContext
import com.psyberition.indexium.data.ContactDetails
import com.psyberition.indexium.data.ContactEntry
import com.psyberition.indexium.data.Favorites
import com.psyberition.indexium.data.FavoritesStore
import com.psyberition.indexium.data.History
import com.psyberition.indexium.data.HistoryStore
import com.psyberition.indexium.data.IconShape
import com.psyberition.indexium.data.IconStyle
import com.psyberition.indexium.data.ItemKeys
import com.psyberition.indexium.data.LinkState
import com.psyberition.indexium.data.RenderedIcon
import com.psyberition.indexium.data.SearchRepository
import com.psyberition.indexium.data.ShortcutEntry
import com.psyberition.indexium.data.TagBook
import com.psyberition.indexium.data.TutorialStore
import kotlinx.coroutines.Dispatchers
import com.psyberition.indexium.data.SEARCH_APP_ICON_PREFIX
import com.psyberition.indexium.data.SearchApp
import com.psyberition.indexium.data.SearchAppLauncher
import com.psyberition.indexium.data.SearchApps
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

/** The history page's cards, and whether they are final (saved history and apps both loaded). */
data class HistoryState(val items: List<HomeItem>, val ready: Boolean)

/** Exposes the app list, optional contacts and shortcuts, and the links between them to the UI. */
class AppListViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AppRepository(application, viewModelScope)
    private val search = SearchRepository(application, viewModelScope, repository.apps)

    private val historyStore = HistoryStore(application, viewModelScope)
    private val favoriteStore = FavoritesStore(application)
    private val tutorials = TutorialStore(application)

    private val _tutorial = MutableStateFlow<String?>(null)

    /** The tutorial on screen (an id such as [TutorialStore.BASICS]), or null. */
    val tutorial: StateFlow<String?> = _tutorial.asStateFlow()

    /** Shows the tutorial [id] if it hasn't been seen yet (for the first time its screen opens). */
    fun showTutorialIfUnseen(id: String) {
        if (_tutorial.value == null && !tutorials.isSeen(id)) _tutorial.value = id
    }

    /** Skip, Done or Back: closes the tutorial on screen and marks it seen. */
    fun finishTutorial() {
        _tutorial.value?.let(tutorials::markSeen)
        _tutorial.value = null
    }

    /** Settings > System > Replay tutorial: shows the basics tour again. */
    fun replayBasicsTutorial() {
        tutorials.reset(TutorialStore.BASICS)
        _tutorial.value = TutorialStore.BASICS
    }

    val apps: StateFlow<List<AppEntry>> = repository.apps

    val iconPack: StateFlow<String?> = repository.iconPack
    val iconEpoch: StateFlow<Int> = repository.iconEpoch

    val iconStyle: StateFlow<IconStyle> = repository.iconStyle

    val contactsEnabled: StateFlow<Boolean> = search.contactsEnabled
    val shortcutsEnabled: StateFlow<Boolean> = search.shortcutsEnabled
    val shortcutsAccess: StateFlow<Boolean> = search.shortcutsAccess

    /** All searchable things plus the links between them, as one snapshot. */
    val directory: StateFlow<Directory> = combine(
        repository.apps, search.contacts, search.shortcuts, search.links,
    ) { apps, contacts, shortcuts, links -> Directory(apps, contacts, shortcuts, links) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Directory(emptyList(), emptyList(), emptyList(), LinkState()))

    /** The history page: recent launches as cards, built off the main thread whenever something changes. */
    val history: StateFlow<HistoryState> = combine(
        directory, historyStore.entries, historyStore.loaded, favoriteStore.entries, repository.excludeFavorites,
    ) { dir, stored, loaded, favorites, excludeFavorites ->
        HistoryState(items = dir.history(stored, favorites, showFavorites = !excludeFavorites), ready = loaded && dir.apps.isNotEmpty())
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, HistoryState(emptyList(), false))

    /** The favorites dock's items in order, built off the main thread whenever something changes. */
    val favorites: StateFlow<List<HomeItem>> = combine(directory, favoriteStore.entries) { dir, stored ->
        dir.favorites(stored)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** How many favorites the dock holds on this screen at the current icon size. */
    fun favoriteCapacity(): Int = Favorites.capacity(
        widthDp = getApplication<Application>().resources.configuration.screenWidthDp.toFloat(),
        iconDp = (if (iconStyle.value.large) CardIconSizeLarge else CardIconSize).value,
    )

    /** Whether [item] is in the dock (a linked item counts as its contact). */
    fun isFavorite(item: HomeItem, stored: List<String>): Boolean =
        History.canonicalKey(item.historyKey, directory.value.links) in Favorites.normalize(stored, directory.value.links)

    val favoriteKeys: StateFlow<List<String>> = favoriteStore.entries

    fun addFavorite(item: HomeItem) {
        val capacity = favoriteCapacity()
        if (favorites.value.size >= capacity) {
            toast("Favorites are full ($capacity). Remove one first.")
            return
        }
        favoriteStore.change { Favorites.add(it, item.historyKey, directory.value.links) }
    }

    fun removeFavorite(item: HomeItem) =
        favoriteStore.change { Favorites.remove(it, item.historyKey, directory.value.links) }

    /** Moves [item] one place left ([delta] -1) or right (+1) in the dock. */
    fun moveFavorite(item: HomeItem, delta: Int) {
        val links = directory.value.links
        val visible = favorites.value.map { History.canonicalKey(it.historyKey, links) }
        val from = visible.indexOf(History.canonicalKey(item.historyKey, links))
        val to = from + delta
        if (from < 0 || to !in visible.indices) return
        favoriteStore.change { Favorites.swap(Favorites.normalize(it, links), visible[from], visible[to]) }
    }

    /** Gives [entry] a custom name, or goes back to its own name if [name] is blank or the original. */
    fun renameApp(entry: AppEntry, name: String) = repository.setAppName(entry, name)

    /** The user's tags: every tag with the apps that carry it. */
    val tagBook: StateFlow<TagBook> = repository.tags.book

    private val _editingTag = MutableStateFlow<String?>(null)

    /** The tag the app drawer is editing (tapping apps adds or removes them), or null outside edit mode. */
    val editingTag: StateFlow<String?> = _editingTag.asStateFlow()

    /** Puts the app drawer into edit mode for [tag]; the tag editor's tutorial shows the first time. */
    fun startTagEdit(tag: String) {
        _editingTag.value = tag
        showTutorialIfUnseen(TutorialStore.TAG_EDITOR)
    }

    fun stopTagEdit() {
        _editingTag.value = null
    }

    /** Taps in edit mode: adds the app to the tag being edited, or takes it out. */
    fun toggleInEditedTag(app: AppEntry) {
        _editingTag.value?.let { repository.tags.toggle(app.key, it) }
    }

    /** Creates an empty tag; returns its name, or null if it is blank or already exists. */
    fun createTag(typed: String): String? = repository.tags.create(typed)

    fun renameTag(old: String, typed: String): Boolean = repository.tags.rename(old, typed)

    fun deleteTag(tag: String) {
        if (_editingTag.value == tag) _editingTag.value = null
        repository.tags.delete(tag)
    }

    /** Replaces the user's tags on [entry]. */
    fun setAppTags(entry: AppEntry, tags: List<String>) = repository.setAppTags(entry, tags)

    fun setLargeIcons(large: Boolean) = repository.setLargeIcons(large)
    fun setIconShape(shape: IconShape) = repository.setIconShape(shape)
    fun setForceShape(force: Boolean) = repository.setForceShape(force)
    fun setColoredCards(on: Boolean) = repository.setColoredCards(on)

    val compactSearchBar: StateFlow<Boolean> = repository.compactSearchBar
    fun setCompactSearchBar(on: Boolean) = repository.setCompactSearchBar(on)

    val forcePortrait: StateFlow<Boolean> = repository.forcePortrait
    fun setForcePortrait(on: Boolean) = repository.setForcePortrait(on)

    val singleColumn: StateFlow<Boolean> = repository.singleColumn
    fun setSingleColumn(on: Boolean) = repository.setSingleColumn(on)
    fun refreshSingleColumnDefault() = repository.refreshSingleColumnDefault()
    fun refreshLargeIconsDefault() = repository.refreshLargeIconsDefault()

    val leftHanded: StateFlow<Boolean> = repository.leftHanded
    fun setLeftHanded(on: Boolean) = repository.setLeftHanded(on)

    val historyMax: StateFlow<Int?> = repository.historyMax
    fun setHistoryMax(max: Int?) = repository.setHistoryMax(max)

    private val _historyFit = MutableStateFlow<Int?>(null)

    /** How many History entries fit the screen right now (what Max history's Default means); null until the home page has measured it. */
    val historyFit: StateFlow<Int?> = _historyFit.asStateFlow()
    fun reportHistoryFit(fit: Int) { _historyFit.value = fit }

    val excludeFavorites: StateFlow<Boolean> = repository.excludeFavorites
    fun setExcludeFavorites(on: Boolean) = repository.setExcludeFavorites(on)

    val surfaceStyle: StateFlow<SurfaceStyle> = repository.surfaceStyle
    fun setSurfaceStyle(style: SurfaceStyle) = repository.setSurfaceStyle(style)

    val defaultSearch: StateFlow<String?> = repository.defaultSearch
    fun setDefaultSearch(key: String) = repository.setDefaultSearch(key)

    /** Search apps the user shows (packages); null until the first-setup defaults are stored. */
    val enabledSearchApps: StateFlow<Set<String>?> = repository.enabledSearchApps
    fun setSearchAppEnabled(packageName: String, enabled: Boolean) = repository.setSearchAppEnabled(packageName, enabled)

    /** "Remove from search": turns [packageName] off in the Search apps set (the bar updates live). */
    fun removeSearchApp(packageName: String) =
        repository.setSearchAppEnabled(packageName, false)

    private val _searchApps = MutableStateFlow<List<SearchApp>>(emptyList())

    /** Installed apps that can run a text search, re-read whenever the launcher resumes. */
    val searchApps: StateFlow<List<SearchApp>> = _searchApps.asStateFlow()

    /** Runs [query] in the search app [app]. Records nothing in history. */
    fun runAppSearch(app: SearchApp, query: String) {
        if (!SearchAppLauncher.search(getApplication(), app, query)) toast("Couldn't search in ${app.label}")
    }

    /** Empties the launch history. Favorites, tags and custom names are untouched. */
    fun clearHistory() = historyStore.clear()

    /** Re-queries apps, re-reads the icon pack and redraws all icons. */
    fun reloadAll() {
        repository.reloadAll()
        search.refresh(force = true)
    }

    fun setIconPack(packageName: String?) = repository.setIconPack(packageName)

    suspend fun installedIconPacks() = repository.installedIconPacks()

    fun cachedIconPacks() = repository.cachedIconPacks()

    fun hasContactsPermission() = search.hasContactsPermission()
    fun setContactsEnabled(enabled: Boolean) = search.setContactsEnabled(enabled)
    fun setShortcutsEnabled(enabled: Boolean) = search.setShortcutsEnabled(enabled)

    /** Call when the launcher returns to the front: re-reads shortcuts (the home role may have changed). */
    fun refreshSources() {
        search.refresh()
        viewModelScope.launch(Dispatchers.IO) {
            val apps = SearchAppLauncher.installedApps(getApplication())
            // First setup: enable only the default roles (an empty scan waits for the next one).
            if (apps.isNotEmpty()) {
                val context = getApplication<Application>()
                val packages = apps.map { it.packageName }
                if (repository.enabledSearchApps.value == null) {
                    repository.initEnabledSearchApps(
                        SearchApps.defaultEnabled(
                            packages,
                            SearchAppLauncher.defaultBrowserPackage(context),
                            SearchAppLauncher.defaultMusicPackage(context, packages),
                        ),
                    )
                } else if (!repository.searchMusicMigrationDone) {
                    // Upgrade from 0.7.2: re-run only the default-music detection and turn it on.
                    repository.migrateSearchMusicDefault(SearchAppLauncher.defaultMusicPackage(context, packages))
                }
            }
            _searchApps.value = apps
        }
        if (pendingUninstallRefresh) {
            pendingUninstallRefresh = false
            repository.reload()
        }
    }

    init {
        tutorials.settleBasics()
        historyStore.start()
        repository.start()
        search.start()
    }

    // ---- Launching ----

    fun launch(entry: AppEntry) {
        repository.launch(entry)
        recordLaunch(entry.linkKey)
    }

    fun launchShortcut(entry: ShortcutEntry) {
        if (search.startShortcut(entry)) recordLaunch(entry.key) else toast("Couldn't open ${entry.label}")
    }

    /** Puts [key] (an app, shortcut or contact) at the front of the history; linked items count as their contact. */
    fun recordLaunch(key: String) = historyStore.record(key, directory.value.links)

    fun removeFromHistory(key: String) = historyStore.remove(key, directory.value.links)

    /** True when CALL_PHONE is granted, so the contact card's call button can place the call directly. */
    fun hasCallPermission(): Boolean =
        androidx.core.content.ContextCompat.checkSelfPermission(getApplication(), android.Manifest.permission.CALL_PHONE) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED

    /**
     * Places a call to [number] directly (ACTION_CALL, needs CALL_PHONE). The in-call screen opens in
     * the phone app's own task, so hanging up returns to Indexium. False if it couldn't start.
     */
    fun placeCall(contact: ContactEntry, number: String): Boolean =
        launchContactAction(contact, Intent(Intent.ACTION_CALL, Uri.fromParts("tel", number, null)))

    /** Opens the dialer with [number] filled in (ACTION_DIAL), the fallback when CALL_PHONE is denied. */
    fun openDialer(contact: ContactEntry, number: String): Boolean =
        launchContactAction(contact, Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)))

    /** Starts [intent] for [contact] (call, message, email, open in Contacts) and records the launch if it worked. */
    fun launchContactAction(contact: ContactEntry, intent: Intent): Boolean =
        startActivity(intent).also { if (it) recordLaunch(contact.key) }

    /** Opens the system App info screen; coming back keeps the current page and scroll position. */
    fun openAppInfo(entry: AppEntry) {
        if (repository.openAppInfo(entry)) returningFromSystemScreen = true else toast("Couldn't open App info")
    }

    /** The system App info screen of [packageName] (search apps bar menu). */
    fun openPackageInfo(packageName: String) {
        if (repository.openPackageInfo(packageName)) returningFromSystemScreen = true else toast("Couldn't open App info")
    }

    /** False for system apps that can't be removed (and for Indexium itself). */
    fun canUninstall(entry: AppEntry): Boolean = repository.canUninstall(entry)

    /** Opens the system uninstall prompt; the app list refreshes when the launcher is next resumed. */
    fun uninstall(entry: AppEntry) {
        if (repository.uninstall(entry)) {
            pendingUninstallRefresh = true
            returningFromSystemScreen = true
        } else {
            toast("Couldn't start the uninstall")
        }
    }

    /**
     * True once after a menu action sent the user to a system screen (the uninstall prompt, App info),
     * so the resume that follows keeps the current page and scroll position instead of going home.
     */
    fun consumeReturningFromSystemScreen(): Boolean = returningFromSystemScreen.also { returningFromSystemScreen = false }

    private var returningFromSystemScreen = false

    private var pendingUninstallRefresh = false

    /**
     * Opens whatever [key] stands for (a linked app, shortcut, contact or custom link), from the card
     * of [contactKey]. The history records the contact, not the linked item.
     */
    // ---- Call and Message defaults ----

    private val launcherDefaultsStore = LauncherDefaultsStore(application)

    /** The apps chosen with "Always" for the contact card's Call and Message buttons. */
    val launcherDefaults: StateFlow<LauncherDefaultApps> = launcherDefaultsStore.defaults

    /** Saves [packageName] as the default app for [action], or clears it (null) so the chooser shows again. */
    fun setLauncherDefault(action: ContactAction, packageName: String?) =
        launcherDefaultsStore.set(action, packageName?.takeIf { it.isNotBlank() })

    private fun systemIntent(action: ContactAction): Intent = when (action) {
        ContactAction.Call -> Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", "0", null))
        ContactAction.Message -> Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", "0", null))
    }

    /** The app Android itself uses for [action]: the default dialer or SMS app. */
    fun systemOption(action: ContactAction): ActionOption {
        val app = getApplication<Application>()
        val pm = app.packageManager
        val handlers = runCatching {
            pm.queryIntentActivities(systemIntent(action), android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)
        }.getOrDefault(emptyList())
        val packages = handlers.map { it.activityInfo.packageName }.filter { it != "android" }.distinct()
        val preferred = runCatching {
            when (action) {
                ContactAction.Call -> app.getSystemService(android.telecom.TelecomManager::class.java).defaultDialerPackage
                ContactAction.Message -> android.provider.Telephony.Sms.getDefaultSmsPackage(app)
            }
        }.getOrNull()
        val pkg = preferred?.takeIf { it in packages } ?: packages.firstOrNull().orEmpty()
        val label = handlers.firstOrNull { it.activityInfo.packageName == pkg }?.loadLabel(pm)?.toString()
            ?: if (action == ContactAction.Call) "Phone" else "Messages"
        return ActionOption(pkg, label)
    }

    /**
     * The ways to [action] [contact]: the system app, plus the contact's linked calling or messaging
     * shortcuts, one per app.
     */
    fun contactActionOptions(action: ContactAction, dir: Directory, contact: ContactEntry): List<ActionOption> {
        val shortcuts = dir.links.childrenOf(contact.key).mapNotNull(dir::shortcut)
            .filter { !ShortcutFolding.isContactsApp(it.packageName) }
            .filter { ShortcutFolding.classify(it.label, it.packageName, it.categories) == action }
            .map { ActionShortcut(it.key, it.label, it.packageName, it.appLabel) }
        return ContactActionOptions.build(systemOption(action), shortcuts)
    }

    /** Opens the shortcut [shortcutKey] for [contact] (a chosen Call or Message app) and records the contact in the history. */
    fun launchContactShortcut(contact: ContactEntry, shortcutKey: String): Boolean {
        val shortcut = directory.value.shortcut(shortcutKey) ?: return false
        val ok = search.startShortcut(shortcut)
        if (ok) recordLaunch(contact.key) else toast("Couldn't open ${shortcut.label}")
        return ok
    }

    /** Apps that can be picked as the default for [action] in Settings: the system app and the chat apps seen in shortcuts. */
    suspend fun launcherDefaultChoices(action: ContactAction): List<ActionOption> = withContext(Dispatchers.IO) {
        val system = systemOption(action)
        val fromShortcuts = directory.value.shortcuts
            .filter { !ShortcutFolding.isContactsApp(it.packageName) }
            .filter { ShortcutFolding.classify(it.label, it.packageName, it.categories) == action }
            .map { ActionOption(it.packageName, it.appLabel) }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
        val saved = launcherDefaults.value.packageFor(action)
        val extra = if (saved != null) listOf(ActionOption(saved, packageLabel(saved))) else emptyList()
        (listOf(system) + fromShortcuts + extra).filter { it.packageName.isNotBlank() }.distinctBy { it.packageName }
    }

    /** The name of the app [packageName], or the package itself when it can't be read. */
    fun packageLabel(packageName: String): String = runCatching {
        val pm = getApplication<Application>().packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
    }.getOrDefault(packageName)

    fun cachedPackageIcon(packageName: String): RenderedIcon? = repository.cachedIconByKey("pkg:$packageName")

    /** The launcher icon of [packageName], for the chooser and the defaults page. */
    suspend fun loadPackageIcon(packageName: String): RenderedIcon? =
        repository.loadPlain("pkg:$packageName") { size ->
            val pm = getApplication<Application>().packageManager
            (repository.packageIconDrawable(packageName, android.os.Process.myUserHandle())
                ?: runCatching { pm.getApplicationIcon(packageName) }.getOrNull())
                ?.toBitmap(size, size)
        }

    fun openLinked(key: String, contactKey: String) {
        openLinkedItem(key)
        recordLaunch(contactKey)
    }

    private fun openLinkedItem(key: String) {
        val dir = directory.value
        when {
            dir.app(key) != null -> repository.launch(dir.app(key)!!)
            dir.shortcut(key) != null -> dir.shortcut(key)!!.let {
                if (!search.startShortcut(it)) toast("Couldn't open ${it.label}")
            }
            dir.contact(key) != null -> startActivity(
                Intent(Intent.ACTION_VIEW, dir.contact(key)!!.lookupUri),
            )
            dir.custom(key) != null -> {
                val link = dir.custom(key)!!
                val ok = when {
                    link.url.isNotBlank() -> startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse(link.url.trim())).also { i ->
                            link.openWithPackage?.let { i.setPackage(it) }
                        },
                    )
                    link.openWithPackage != null -> repository.launchPackage(link.openWithPackage)
                    else -> false
                }
                if (!ok) toast("Couldn't open ${link.label}")
            }
        }
    }

    /** Starts an external activity; false if nothing can handle it. */
    fun startActivity(intent: Intent): Boolean = runCatching {
        getApplication<Application>().startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess

    fun toast(message: String) =
        Toast.makeText(getApplication(), message, Toast.LENGTH_SHORT).show()

    // ---- Icons ----

    /** Cached icon if already loaded, for showing it immediately without a flash. */
    fun cachedIcon(iconKey: String): RenderedIcon? = repository.cachedIconByKey(cacheKey(iconKey))

    /**
     * Loads the picture for [iconKey]: an app's launcher icon, a shortcut's icon, a contact's photo (or
     * initial), or the app a custom link opens with. Cached, and never on the main thread.
     */
    suspend fun loadIcon(iconKey: String): RenderedIcon? {
        if (iconKey.startsWith(SEARCH_APP_ICON_PREFIX)) {
            val pkg = iconKey.removePrefix(SEARCH_APP_ICON_PREFIX)
            // Shaped and coloured like the app's own grid icon, so Colored cards works in the bar.
            return repository.loadSearchAppIcon(iconKey, pkg)
        }
        val dir = directory.value
        dir.app(iconKey)?.let { return repository.loadIcon(it) }
        dir.shortcut(iconKey)?.let { s ->
            return repository.loadShaped(s.key, s.packageName.hashCode()) { search.shortcutIcon(s) }
        }
        dir.contact(iconKey)?.let { c ->
            return repository.loadContactIcon(c.key, c, search::contactPhoto) { size -> search.contactAvatar(c, size) }
        }
        dir.custom(iconKey)?.openWithPackage?.let { pkg ->
            return repository.loadPlain(iconKey) { size ->
                repository.packageIconDrawable(pkg, android.os.Process.myUserHandle())
                    ?.toBitmap(size, size)
            }
        }
        return null
    }

    private fun cacheKey(iconKey: String) =
        if (iconKey.startsWith(ItemKeys.APP)) iconKey.removePrefix(ItemKeys.APP) else iconKey

    /** The small app-icon badge of a shortcut. */
    fun cachedBadge(shortcut: ShortcutEntry): RenderedIcon? = repository.cachedIconByKey(badgeKey(shortcut))

    suspend fun loadBadge(shortcut: ShortcutEntry): RenderedIcon? =
        repository.loadPlain(badgeKey(shortcut)) { size ->
            repository.packageIconDrawable(shortcut.packageName, shortcut.user)
                ?.toBitmap(size, size)
        }

    private fun badgeKey(s: ShortcutEntry) = "badge:${s.packageName}#${s.user.hashCode()}"

    // ---- Contact card ----

    suspend fun contactDetails(contact: ContactEntry): ContactDetails = search.contactDetails(contact)

    suspend fun contactBigAvatar(contact: ContactEntry) = search.contactBigAvatar(contact)

    // ---- Links ----

    fun link(primary: String, child: String) = search.link(primary, child)
    fun unlink(child: String) = search.unlink(child)
    fun unlinkAll(primary: String) = search.unlinkAll(primary)
    fun setPhotoChoice(primary: String, child: String?) = search.setPhotoChoice(primary, child)
    fun addCustomLink(primary: String, label: String, url: String, openWithPackage: String?) =
        search.addCustomLink(primary, label, url, openWithPackage)

    override fun onCleared() {
        repository.stop()
        search.stop()
    }
}

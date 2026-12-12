package com.psyberition.indexium.data

import android.content.Context
import android.content.pm.LauncherApps
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.provider.ContactsContract
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * The optional search sources (contacts and app shortcuts, both off by default) and the links
 * between things. Everything loads on IO and is cached in state flows, so the UI never waits.
 */
class SearchRepository(
    context: Context,
    private val scope: CoroutineScope,
    private val apps: StateFlow<List<AppEntry>>,
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("indexium", Context.MODE_PRIVATE)
    private val launcherApps = appContext.getSystemService(LauncherApps::class.java)
    private val contactsSource = ContactsSource(appContext)
    private val shortcutsSource = ShortcutsSource(appContext)

    private val _contactsEnabled = MutableStateFlow(prefs.getBoolean(PREF_CONTACTS, false))
    val contactsEnabled: StateFlow<Boolean> = _contactsEnabled.asStateFlow()

    private val _shortcutsEnabled = MutableStateFlow(prefs.getBoolean(PREF_SHORTCUTS, false))
    val shortcutsEnabled: StateFlow<Boolean> = _shortcutsEnabled.asStateFlow()

    private val _contacts = MutableStateFlow<List<ContactEntry>>(emptyList())
    val contacts: StateFlow<List<ContactEntry>> = _contacts.asStateFlow()

    private val _shortcuts = MutableStateFlow<List<ShortcutEntry>>(emptyList())
    val shortcuts: StateFlow<List<ShortcutEntry>> = _shortcuts.asStateFlow()

    /** False when shortcuts are on but the home role is missing, so none can be read. */
    private val _shortcutsAccess = MutableStateFlow(true)
    val shortcutsAccess: StateFlow<Boolean> = _shortcutsAccess.asStateFlow()

    private val _links = MutableStateFlow(loadLinks())
    val links: StateFlow<LinkState> = _links.asStateFlow()

    private var contactsJob: Job? = null
    private var shortcutsJob: Job? = null
    private var started = false
    private var lastShortcutLoad = 0L

    private val contactsObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = reloadContacts(delayMs = 800)
    }

    private val shortcutCallback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) {}
        override fun onPackageAdded(packageName: String, user: UserHandle) {}
        override fun onPackageChanged(packageName: String, user: UserHandle) {}
        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) {}
        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) {}
        override fun onShortcutsChanged(packageName: String, shortcuts: MutableList<android.content.pm.ShortcutInfo>, user: UserHandle) {
            if (_shortcutsEnabled.value) reloadShortcuts(delayMs = 1500)
        }
    }

    fun start() {
        if (started) return
        started = true
        launcherApps.registerCallback(shortcutCallback)
        scope.launch { apps.collect { if (_shortcutsEnabled.value) reloadShortcuts(delayMs = 0) } }
        if (_contactsEnabled.value) watchContacts()
        refresh()
    }

    fun stop() {
        if (!started) return
        started = false
        launcherApps.unregisterCallback(shortcutCallback)
        appContext.contentResolver.unregisterContentObserver(contactsObserver)
    }

    fun hasContactsPermission() = contactsSource.hasPermission()

    /** Turns contacts search on or off. Turning it on needs READ_CONTACTS to have been granted. */
    fun setContactsEnabled(enabled: Boolean) {
        val on = enabled && contactsSource.hasPermission()
        prefs.edit().putBoolean(PREF_CONTACTS, on).apply()
        _contactsEnabled.value = on
        if (on) {
            watchContacts()
            reloadContacts(0)
        } else {
            appContext.contentResolver.unregisterContentObserver(contactsObserver)
            contactsJob?.cancel()
            _contacts.value = emptyList()
        }
    }

    fun setShortcutsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(PREF_SHORTCUTS, enabled).apply()
        _shortcutsEnabled.value = enabled
        if (enabled) reloadShortcuts(0) else {
            shortcutsJob?.cancel()
            _shortcuts.value = emptyList()
            _shortcutsAccess.value = true
        }
    }

    /** Re-reads whatever is switched on. Also called when the launcher comes back to the front. */
    fun refresh(force: Boolean = false) {
        if (_contactsEnabled.value && !contactsSource.hasPermission()) {
            // The permission was taken away in system settings: the option can't work, so switch it off.
            setContactsEnabled(false)
        } else if (_contactsEnabled.value) {
            reloadContacts(0)
        }
        // Shortcut changes arrive by callback, so on a plain resume only re-read when it is stale or
        // access was missing (the user may just have set Indexium as the home app).
        val stale = System.currentTimeMillis() - lastShortcutLoad > SHORTCUT_REFRESH_MS
        if (_shortcutsEnabled.value && (force || stale || !_shortcutsAccess.value)) reloadShortcuts(0)
    }

    private fun watchContacts() {
        appContext.contentResolver.unregisterContentObserver(contactsObserver)
        runCatching {
            appContext.contentResolver.registerContentObserver(ContactsContract.Contacts.CONTENT_URI, true, contactsObserver)
        }
    }

    private fun reloadContacts(delayMs: Long) {
        contactsJob?.cancel()
        contactsJob = scope.launch {
            if (delayMs > 0) delay(delayMs)
            val loaded = withContext(Dispatchers.IO) { contactsSource.loadAll() }
            if (_contactsEnabled.value) {
                _contacts.value = loaded
                autoFoldShortcuts()
            }
        }
    }

    private fun reloadShortcuts(delayMs: Long) {
        shortcutsJob?.cancel()
        shortcutsJob = scope.launch {
            if (delayMs > 0) delay(delayMs)
            val loaded = withContext(Dispatchers.IO) { shortcutsSource.loadAll(apps.value) }
            if (!_shortcutsEnabled.value) return@launch
            _shortcutsAccess.value = loaded != null
            lastShortcutLoad = System.currentTimeMillis()
            // Without access keep what we had (empty at first) rather than flashing to nothing.
            if (loaded != null) {
                _shortcuts.value = loaded
                autoFoldShortcuts()
            }
        }
    }

    // ---- Icons and details ----

    suspend fun contactDetails(contact: ContactEntry): ContactDetails =
        withContext(Dispatchers.IO) { contactsSource.details(contact) }

    /** A large avatar for the contact card. */
    suspend fun contactBigAvatar(contact: ContactEntry): android.graphics.Bitmap =
        withContext(Dispatchers.IO) { contactsSource.avatar(contact, 384, highRes = true) }

    fun contactAvatar(contact: ContactEntry, sizePx: Int) = contactsSource.avatar(contact, sizePx)

    /** The contact's own photo, or null when it has none. */
    fun contactPhoto(contact: ContactEntry): android.graphics.Bitmap? = contactsSource.photo(contact)

    fun shortcutIcon(entry: ShortcutEntry) = shortcutsSource.icon(entry)

    fun startShortcut(entry: ShortcutEntry) = shortcutsSource.start(entry)

    // ---- Links ----

    fun link(primary: String, child: String) = updateLinks { it.link(primary, child) }
    fun unlink(child: String) = updateLinks { it.unlink(child) }
    fun unlinkAll(primary: String) = updateLinks { it.unlinkAll(primary) }
    fun setPhotoChoice(primary: String, child: String?) = updateLinks { it.withPhotoChoice(primary, child) }

    /**
     * Links calling and messaging shortcuts, and Contacts app shortcuts, to the contact they are named after (see [ShortcutFolding]).
     * Runs whenever the contacts or the shortcuts were just re-read.
     */
    private fun autoFoldShortcuts() {
        val contacts = _contacts.value
        val shortcuts = _shortcuts.value
        if (contacts.isEmpty() || shortcuts.isEmpty()) return
        updateLinks { links ->
            val pairs = ShortcutFolding.plan(
                shortcuts.map { FoldShortcut(it.key, it.label, it.packageName, it.categories) },
                contacts.map { FoldContact(it.key, it.name) },
                links,
            )
            if (pairs.isEmpty()) links else links.withAutoLinks(pairs)
        }
    }

    /** Saves a custom link and links it under [primary]. */
    fun addCustomLink(primary: String, label: String, url: String, openWithPackage: String?) {
        val link = CustomLink(java.util.UUID.randomUUID().toString().take(8), label.trim(), url.trim(), openWithPackage)
        updateLinks { it.withCustom(link).link(primary, ItemKeys.custom(link.id)) }
    }

    private fun updateLinks(change: (LinkState) -> LinkState) {
        val next = change(_links.value)
        if (next == _links.value) return
        _links.value = next
        prefs.edit().putString(PREF_LINKS, encode(next)).apply()
    }

    private fun loadLinks(): LinkState = runCatching {
        decode(prefs.getString(PREF_LINKS, null) ?: return@runCatching LinkState())
    }.getOrDefault(LinkState())

    private companion object {
        const val PREF_CONTACTS = "search_contacts"
        const val PREF_SHORTCUTS = "search_shortcuts"
        const val PREF_LINKS = "links_json"
        const val SHORTCUT_REFRESH_MS = 30_000L

        fun encode(state: LinkState): String {
            val root = JSONObject()
            root.put("links", JSONObject().also { o -> state.links.forEach { (p, kids) -> o.put(p, JSONArray(kids)) } })
            root.put("photo", JSONObject(state.photoChoice as Map<*, *>))
            root.put("noAuto", JSONArray(state.autoSkip.toList()))
            root.put("custom", JSONArray().also { a ->
                state.custom.values.forEach {
                    a.put(JSONObject().put("id", it.id).put("label", it.label).put("url", it.url).put("pkg", it.openWithPackage ?: ""))
                }
            })
            return root.toString()
        }

        fun decode(json: String): LinkState {
            val root = JSONObject(json)
            val links = LinkedHashMap<String, List<String>>()
            root.optJSONObject("links")?.let { o ->
                o.keys().forEach { p -> links[p] = o.getJSONArray(p).let { a -> List(a.length()) { a.getString(it) } } }
            }
            val photo = HashMap<String, String>()
            root.optJSONObject("photo")?.let { o -> o.keys().forEach { photo[it] = o.getString(it) } }
            val custom = LinkedHashMap<String, CustomLink>()
            root.optJSONArray("custom")?.let { a ->
                for (i in 0 until a.length()) {
                    val o = a.getJSONObject(i)
                    custom[o.getString("id")] = CustomLink(
                        o.getString("id"), o.getString("label"), o.optString("url"),
                        o.optString("pkg").ifEmpty { null },
                    )
                }
            }
            val noAuto = HashSet<String>()
            root.optJSONArray("noAuto")?.let { a -> for (i in 0 until a.length()) noAuto += a.getString(i) }
            return LinkState(links, photo, custom, noAuto)
        }
    }
}

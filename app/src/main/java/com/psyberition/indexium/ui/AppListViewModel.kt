package com.psyberition.indexium.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.psyberition.indexium.data.AppEntry
import com.psyberition.indexium.data.AppRepository
import com.psyberition.indexium.data.ContactDetails
import com.psyberition.indexium.data.ContactEntry
import com.psyberition.indexium.data.IconShape
import com.psyberition.indexium.data.IconStyle
import com.psyberition.indexium.data.ItemKeys
import com.psyberition.indexium.data.LinkState
import com.psyberition.indexium.data.RenderedIcon
import com.psyberition.indexium.data.SearchRepository
import com.psyberition.indexium.data.ShortcutEntry
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** Exposes the app list, optional contacts and shortcuts, and the links between them to the UI. */
class AppListViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AppRepository(application, viewModelScope)
    private val search = SearchRepository(application, viewModelScope, repository.apps)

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

    fun setLargeIcons(large: Boolean) = repository.setLargeIcons(large)
    fun setIconShape(shape: IconShape) = repository.setIconShape(shape)
    fun setForceShape(force: Boolean) = repository.setForceShape(force)

    /** Re-queries apps, re-reads the icon pack and redraws all icons. */
    fun reloadAll() {
        repository.reloadAll()
        search.refresh(force = true)
    }

    fun setIconPack(packageName: String?) = repository.setIconPack(packageName)

    suspend fun installedIconPacks() = repository.installedIconPacks()

    fun hasContactsPermission() = search.hasContactsPermission()
    fun setContactsEnabled(enabled: Boolean) = search.setContactsEnabled(enabled)
    fun setShortcutsEnabled(enabled: Boolean) = search.setShortcutsEnabled(enabled)

    /** Call when the launcher returns to the front: re-reads shortcuts (the home role may have changed). */
    fun refreshSources() = search.refresh()

    init {
        repository.start()
        search.start()
    }

    // ---- Launching ----

    fun launch(entry: AppEntry) = repository.launch(entry)

    fun launchShortcut(entry: ShortcutEntry) {
        if (!search.startShortcut(entry)) toast("Couldn't open ${entry.label}")
    }

    fun openAppInfo(entry: AppEntry) = repository.openAppInfo(entry)

    /** Opens whatever [key] stands for (a linked app, shortcut, contact or custom link). */
    fun openLinked(key: String) {
        val dir = directory.value
        when {
            dir.app(key) != null -> launch(dir.app(key)!!)
            dir.shortcut(key) != null -> launchShortcut(dir.shortcut(key)!!)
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
        val dir = directory.value
        dir.app(iconKey)?.let { return repository.loadIcon(it) }
        dir.shortcut(iconKey)?.let { s ->
            return repository.loadShaped(s.key, s.packageName.hashCode()) { search.shortcutIcon(s) }
        }
        dir.contact(iconKey)?.let { c ->
            return repository.loadPlain(c.key) { size -> search.contactAvatar(c, size) }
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

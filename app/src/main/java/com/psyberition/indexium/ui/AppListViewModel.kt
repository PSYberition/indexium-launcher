package com.psyberition.indexium.ui

import android.app.Application
import com.psyberition.indexium.data.RenderedIcon
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.psyberition.indexium.data.AppEntry
import com.psyberition.indexium.data.AppRepository
import com.psyberition.indexium.data.IconShape
import com.psyberition.indexium.data.IconStyle
import kotlinx.coroutines.flow.StateFlow

/** Exposes the launchable-app list to the UI. Later this can feed an app drawer. */
class AppListViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AppRepository(application, viewModelScope)

    val apps: StateFlow<List<AppEntry>> = repository.apps

    val iconPack: StateFlow<String?> = repository.iconPack
    val iconEpoch: StateFlow<Int> = repository.iconEpoch

    val iconStyle: StateFlow<IconStyle> = repository.iconStyle

    fun setLargeIcons(large: Boolean) = repository.setLargeIcons(large)
    fun setIconShape(shape: IconShape) = repository.setIconShape(shape)
    fun setForceShape(force: Boolean) = repository.setForceShape(force)

    /** Re-queries apps, re-reads the icon pack and redraws all icons. */
    fun reloadAll() = repository.reloadAll()

    fun setIconPack(packageName: String?) = repository.setIconPack(packageName)

    suspend fun installedIconPacks() = repository.installedIconPacks()

    init {
        repository.start()
    }

    fun launch(entry: AppEntry) = repository.launch(entry)

    fun cachedIcon(entry: AppEntry): RenderedIcon? = repository.cachedIcon(entry)

    suspend fun loadIcon(entry: AppEntry): RenderedIcon? = repository.loadIcon(entry)

    override fun onCleared() {
        repository.stop()
    }
}

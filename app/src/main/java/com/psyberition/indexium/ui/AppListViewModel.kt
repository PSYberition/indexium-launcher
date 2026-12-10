package com.psyberition.indexium.ui

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.psyberition.indexium.data.AppEntry
import com.psyberition.indexium.data.AppRepository
import kotlinx.coroutines.flow.StateFlow

/** Exposes the launchable-app list to the UI. Later this can feed an app drawer. */
class AppListViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AppRepository(application, viewModelScope)

    val apps: StateFlow<List<AppEntry>> = repository.apps

    val iconPack: StateFlow<String?> = repository.iconPack
    val iconEpoch: StateFlow<Int> = repository.iconEpoch

    fun setIconPack(packageName: String?) = repository.setIconPack(packageName)

    suspend fun installedIconPacks() = repository.installedIconPacks()

    init {
        repository.start()
    }

    fun launch(entry: AppEntry) = repository.launch(entry)

    fun cachedIcon(entry: AppEntry): Bitmap? = repository.cachedIcon(entry)

    suspend fun loadIcon(entry: AppEntry): Bitmap? = repository.loadIcon(entry)

    override fun onCleared() {
        repository.stop()
    }
}

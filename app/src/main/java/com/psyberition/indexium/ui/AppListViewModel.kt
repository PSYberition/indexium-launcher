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

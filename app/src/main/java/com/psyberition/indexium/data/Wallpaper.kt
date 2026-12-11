package com.psyberition.indexium.data

import android.app.WallpaperManager
import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Which screen a picked wallpaper is set on. */
enum class WallpaperTarget(val label: String, val flags: Int) {
    Home("Home screen", WallpaperManager.FLAG_SYSTEM),
    Lock("Lock screen", WallpaperManager.FLAG_LOCK),
    Both("Home and lock screen", WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK),
}

object Wallpapers {
    /**
     * Sets the image at [uri] as the wallpaper of [target]. The image is streamed to the system on
     * [Dispatchers.IO] (no bitmap is decoded in the app, so large photos are fine). The result holds
     * the failure when the image can't be read or the system refuses it.
     */
    suspend fun set(context: Context, uri: Uri, target: WallpaperTarget): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val app = context.applicationContext
            val manager = WallpaperManager.getInstance(app)
            val stream = app.contentResolver.openInputStream(uri) ?: error("Couldn't open the image")
            stream.use { manager.setStream(it, null, true, target.flags) }
            Unit
        }
    }
}

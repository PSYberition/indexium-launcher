package com.psyberition.indexium.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import com.psyberition.indexium.R
import com.psyberition.indexium.ui.SettingEntry
import com.psyberition.indexium.ui.SettingKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** What the update prompt shows. */
sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class Available(val release: ReleaseInfo) : UpdateState
    data class Downloading(val release: ReleaseInfo, val progress: Float) : UpdateState
    data class Installing(val release: ReleaseInfo) : UpdateState
}

object UpdateSettingId {
    const val Check = "check_updates"
    const val Auto = "auto_check_updates"
}

/**
 * Self-updater for builds distributed through GitHub Releases. It reads the latest release of
 * [REPO] without authentication, downloads the matching `indexium-X.Y.Z.apk` into the app cache
 * and installs it through a PackageInstaller session (the system shows its own confirmation).
 */
class GithubUpdater(private val context: Context) : AppUpdater {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prefs = context.getSharedPreferences("updater", Context.MODE_PRIVATE)
    private val main = Handler(Looper.getMainLooper())
    private val installed: Version? = UpdateLogic.parseVersion(
        context.packageManager.getPackageInfo(context.packageName, 0).versionName,
    )
    private val versionName: String = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()
    private val _auto = MutableStateFlow(prefs.getBoolean(KEY_AUTO, true))
    private val _dismissed = MutableStateFlow(prefs.getString(KEY_DISMISSED, null))
    private var job: Job? = null
    private var lastAttemptMs = 0L

    override fun onResume() {
        if (!_auto.value || _state.value != UpdateState.Idle) return
        val now = System.currentTimeMillis()
        if (!UpdateLogic.isCheckDue(prefs.getLong(KEY_LAST_CHECK, 0L), now)) return
        if (now - lastAttemptMs < RETRY_MS) return
        check(manual = false)
    }

    @Composable
    override fun settingRows(): List<SettingEntry> {
        val current by state.collectAsState()
        val auto by _auto.collectAsState()
        return listOf(
            SettingEntry(
                UpdateSettingId.Check, "Check for updates", SettingKind.Action,
                subtitle = when (val s = current) {
                    UpdateState.Checking -> "Checking…"
                    is UpdateState.Available -> "Version $versionName; ${s.release.version} is available"
                    else -> "Version $versionName"
                },
                keywords = "update updates upgrade new version release github",
                iconRes = R.drawable.ic_download,
            ),
            SettingEntry(
                UpdateSettingId.Auto, "Auto-check for updates", SettingKind.Toggle,
                subtitle = "Once a day, in the background",
                keywords = "update updates automatic background check",
                checked = auto,
            ),
            SettingEntry("header_updates", "Updates", SettingKind.Header),
        )
    }

    override fun onSettingClick(id: String): Boolean = when (id) {
        UpdateSettingId.Check -> {
            checkNow()
            true
        }
        UpdateSettingId.Auto -> {
            val on = !_auto.value
            _auto.value = on
            prefs.edit().putBoolean(KEY_AUTO, on).apply()
            true
        }
        else -> false
    }

    @Composable
    override fun Prompt() = UpdatePrompt(this)

    /** A check the user asked for: shows the prompt even for a version they dismissed earlier. */
    fun checkNow() {
        // While an update is on offer the prompt is already showing; only an idle updater checks.
        if (_state.value != UpdateState.Idle) return
        check(manual = true)
    }

    private fun check(manual: Boolean) {
        lastAttemptMs = System.currentTimeMillis()
        _state.value = UpdateState.Checking
        job = scope.launch {
            val release = runCatching { fetchLatest() }
            _state.value = UpdateState.Idle
            val result = release.getOrNull()
            if (release.isFailure) {
                if (manual) toast("Couldn't check for updates")
                return@launch
            }
            prefs.edit().putLong(KEY_LAST_CHECK, System.currentTimeMillis()).apply()
            val current = installed
            if (result != null && current != null && UpdateLogic.isNewer(current, result.version)) {
                if (manual) clearDismissed()
                if (manual || _dismissed.value != result.version.toString()) {
                    _state.value = UpdateState.Available(result)
                }
            } else if (manual) {
                toast("You're up to date ($versionName)")
            }
        }
    }

    /** "Later": hides the prompt and stays quiet about this version until a newer one or a manual check. */
    fun dismiss() {
        val s = _state.value as? UpdateState.Available ?: return
        _dismissed.value = s.release.version.toString()
        prefs.edit().putString(KEY_DISMISSED, s.release.version.toString()).apply()
        _state.value = UpdateState.Idle
    }

    private fun clearDismissed() {
        _dismissed.value = null
        prefs.edit().remove(KEY_DISMISSED).apply()
    }

    /** The prompt's Update action. */
    fun startUpdate() {
        val release = (_state.value as? UpdateState.Available)?.release ?: return
        if (!context.packageManager.canRequestPackageInstalls()) {
            toast("Allow Indexium to install apps, then tap Update again")
            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
            return
        }
        _state.value = UpdateState.Downloading(release, 0f)
        job = scope.launch {
            val file = runCatching { download(release) }.getOrNull()
            if (file == null) {
                toast("Download failed")
                _state.value = UpdateState.Available(release)
                return@launch
            }
            _state.value = UpdateState.Installing(release)
            val started = runCatching { install(file, release) }.isSuccess
            if (!started) onInstallFinished(false)
        }
    }

    /** Called by the receiver when the installer gives up; returns the prompt to its Update state. */
    fun onInstallFinished(success: Boolean, quiet: Boolean = false) {
        val release = when (val s = _state.value) {
            is UpdateState.Installing -> s.release
            is UpdateState.Downloading -> s.release
            else -> return
        }
        if (success) {
            _state.value = UpdateState.Idle
        } else {
            _state.value = UpdateState.Available(release)
            if (!quiet) toast("Couldn't install the update")
        }
    }

    private fun fetchLatest(): ReleaseInfo? {
        val conn = URL(LATEST_URL).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = TIMEOUT_MS
            conn.readTimeout = TIMEOUT_MS
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("User-Agent", "Indexium/$versionName")
            return when (conn.responseCode) {
                200 -> UpdateLogic.parseRelease(conn.inputStream.bufferedReader().use { it.readText() })
                404 -> null // no release published yet
                else -> error("GitHub answered ${conn.responseCode}")
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun download(release: ReleaseInfo): File {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val target = File(dir, release.apkName)
        val conn = URL(release.apkUrl).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = TIMEOUT_MS
            conn.readTimeout = TIMEOUT_MS
            conn.setRequestProperty("User-Agent", "Indexium/$versionName")
            check(conn.responseCode == 200) { "download answered ${conn.responseCode}" }
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: release.apkSize
            var done = 0L
            conn.inputStream.use { input ->
                target.outputStream().use { out ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        done += n
                        if (total > 0) {
                            val p = (done.toFloat() / total).coerceIn(0f, 1f)
                            _state.update { if (it is UpdateState.Downloading) it.copy(progress = p) else it }
                        }
                    }
                }
            }
            check(total <= 0 || done == total) { "incomplete download" }
        } catch (t: Throwable) {
            target.delete()
            throw t
        } finally {
            conn.disconnect()
        }
        // Make sure this is really an Indexium APK that is newer than what is installed.
        @Suppress("DEPRECATION")
        val archive = context.packageManager.getPackageArchiveInfo(target.path, 0)
        check(archive?.packageName == context.packageName) { "unexpected package" }
        return target
    }

    private fun install(file: File, release: ReleaseInfo) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(context.packageName)
        params.setSize(file.length())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val sessionId = installer.createSession(params)
        installer.openSession(sessionId).use { session ->
            file.inputStream().use { input ->
                session.openWrite("indexium-${release.version}.apk", 0, file.length()).use { out ->
                    input.copyTo(out)
                    session.fsync(out)
                }
            }
            val callback = PendingIntent.getBroadcast(
                context,
                sessionId,
                Intent(context, InstallResultReceiver::class.java).setPackage(context.packageName),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
            )
            session.commit(callback.intentSender)
        }
    }

    private fun toast(message: String) {
        main.post { Toast.makeText(context, message, Toast.LENGTH_SHORT).show() }
    }

    companion object {
        const val REPO = "PSYberition/indexium-launcher"
        const val LATEST_URL = "https://api.github.com/repos/$REPO/releases/latest"
        private const val TIMEOUT_MS = 15_000
        private const val RETRY_MS = 15L * 60 * 1000
        private const val KEY_LAST_CHECK = "last_check_ms"
        private const val KEY_AUTO = "auto_check"
        private const val KEY_DISMISSED = "dismissed_version"
    }
}

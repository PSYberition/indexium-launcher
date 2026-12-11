package com.psyberition.indexium.update

import org.json.JSONObject

/** A plain X.Y.Z version, compared numerically. */
data class Version(val major: Int, val minor: Int, val patch: Int) : Comparable<Version> {
    override fun compareTo(other: Version): Int =
        compareValuesBy(this, other, Version::major, Version::minor, Version::patch)

    override fun toString() = "$major.$minor.$patch"
}

/** The newest release as far as the checker cares: its version, notes and where to download it. */
data class ReleaseInfo(
    val version: Version,
    val tag: String,
    val notes: String,
    /** The release APK's browser_download_url, or the release page when the APK asset is missing. */
    val downloadUrl: String,
)

/** Pure rules of the updater (no Android types), so they can be unit tested on the JVM. */
object UpdateLogic {
    const val CHECK_INTERVAL_MS = 24L * 60 * 60 * 1000
    private val VERSION = Regex("""^[vV]?(\d+)\.(\d+)\.(\d+)$""")

    /** Parses "v1.2.3" or "1.2.3"; anything else (pre-release suffixes, short forms) is null. */
    fun parseVersion(text: String?): Version? {
        val m = VERSION.matchEntire(text?.trim().orEmpty()) ?: return null
        val (a, b, c) = m.destructured
        return runCatching { Version(a.toInt(), b.toInt(), c.toInt()) }.getOrNull()
    }

    fun isNewer(installed: Version, candidate: Version) = candidate > installed

    /** The auto-check runs when never done, or at least 24h after the last one (also if the clock moved back). */
    fun isCheckDue(lastCheckMs: Long, nowMs: Long): Boolean =
        lastCheckMs <= 0L || nowMs < lastCheckMs || nowMs - lastCheckMs >= CHECK_INTERVAL_MS

    /** The asset named exactly `indexium-X.Y.Z.apk` for [version], as (name, url, size). */
    fun selectAsset(assets: List<Asset>, version: Version): Asset? =
        assets.firstOrNull { it.name == "indexium-$version.apk" && it.url.startsWith("https://") }

    data class Asset(val name: String, val url: String, val size: Long)

    /** Reads a GitHub `releases/latest` response; null when it isn't a usable release. A release without
     *  the expected APK asset is still usable when it has a release page to link to. */
    fun parseRelease(json: String): ReleaseInfo? = runCatching {
        val root = JSONObject(json)
        if (root.optBoolean("draft") || root.optBoolean("prerelease")) return null
        val tag = root.optString("tag_name")
        val version = parseVersion(tag) ?: return null
        val array = root.optJSONArray("assets")
        val assets = if (array == null) emptyList() else (0 until array.length()).mapNotNull { i ->
            val a = array.optJSONObject(i) ?: return@mapNotNull null
            Asset(a.optString("name"), a.optString("browser_download_url"), a.optLong("size", -1L))
        }
        val apk = selectAsset(assets, version)
        val page = root.optString("html_url").takeIf { it.startsWith("https://") }
        val url = apk?.url ?: page ?: return null
        ReleaseInfo(version, tag, root.optString("body").trim(), url)
    }.getOrNull()

    /** Release notes cut down for the small prompt: no markdown markers, blank lines collapsed. */
    fun shortNotes(notes: String, maxChars: Int = 280): String {
        val lines = notes.lineSequence()
            .map { it.trim().trimStart('#', '*', '-', ' ').trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
        return if (lines.length <= maxChars) lines else lines.take(maxChars).trimEnd() + "…"
    }
}

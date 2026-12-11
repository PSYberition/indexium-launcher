package com.psyberition.indexium.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateLogicTest {
    private fun v(text: String) = UpdateLogic.parseVersion(text)!!

    @Test
    fun parsesTagsWithAndWithoutPrefix() {
        assertEquals(Version(0, 9, 0), UpdateLogic.parseVersion("v0.9.0"))
        assertEquals(Version(1, 12, 3), UpdateLogic.parseVersion("1.12.3"))
        assertNull(UpdateLogic.parseVersion("v1.2"))
        assertNull(UpdateLogic.parseVersion("v1.2.3-beta"))
        assertNull(UpdateLogic.parseVersion("latest"))
        assertNull(UpdateLogic.parseVersion(null))
    }

    @Test
    fun comparesNumericallyNotAlphabetically() {
        assertTrue(UpdateLogic.isNewer(v("0.9.0"), v("0.10.0")))
        assertTrue(UpdateLogic.isNewer(v("0.9.9"), v("1.0.0")))
        assertTrue(UpdateLogic.isNewer(v("0.9.0"), v("0.9.1")))
        assertFalse(UpdateLogic.isNewer(v("0.9.0"), v("0.9.0")))
        assertFalse(UpdateLogic.isNewer(v("0.10.0"), v("0.9.9")))
    }

    @Test
    fun picksTheExactlyNamedApk() {
        val assets = listOf(
            UpdateLogic.Asset("indexium-0.9.1.apk.sha256", "https://x/a", 1),
            UpdateLogic.Asset("indexium-0.9.0.apk", "https://x/old", 2),
            UpdateLogic.Asset("indexium-0.9.1.apk", "https://x/new", 3),
        )
        assertEquals("https://x/new", UpdateLogic.selectAsset(assets, v("0.9.1"))?.url)
        assertNull(UpdateLogic.selectAsset(assets, v("0.9.2")))
        assertNull(UpdateLogic.selectAsset(listOf(UpdateLogic.Asset("indexium-0.9.1.apk", "http://x/a", 3)), v("0.9.1")))
    }

    @Test
    fun parsesAReleaseResponse() {
        val json = """
            {"tag_name":"v0.9.1","draft":false,"prerelease":false,"body":"## 0.9.1\n- Fixes a bug",
             "assets":[{"name":"indexium-0.9.1.apk","size":4200,"browser_download_url":"https://github.com/x/y/releases/download/v0.9.1/indexium-0.9.1.apk"}]}
        """.trimIndent()
        val info = UpdateLogic.parseRelease(json)
        assertNotNull(info)
        assertEquals(Version(0, 9, 1), info!!.version)
        assertTrue(info.downloadUrl.endsWith("indexium-0.9.1.apk"))
    }

    @Test
    fun fallsBackToTheReleasePageWithoutTheApkAsset() {
        val page = "https://github.com/x/y/releases/tag/v0.9.1"
        val info = UpdateLogic.parseRelease(
            """{"tag_name":"v0.9.1","html_url":"$page","assets":[{"name":"other.apk","size":1,"browser_download_url":"https://x/a"}]}""",
        )
        assertEquals(page, info?.downloadUrl)
        val noAssets = UpdateLogic.parseRelease("""{"tag_name":"v0.9.1","html_url":"$page"}""")
        assertEquals(page, noAssets?.downloadUrl)
    }

    @Test
    fun rejectsUnusableReleases() {
        val asset = """"assets":[{"name":"indexium-0.9.1.apk","size":1,"browser_download_url":"https://x/a"}]"""
        assertNull(UpdateLogic.parseRelease("""{"tag_name":"v0.9.1","prerelease":true,$asset}"""))
        assertNull(UpdateLogic.parseRelease("""{"tag_name":"nightly",$asset}"""))
        assertNull(UpdateLogic.parseRelease("""{"tag_name":"v0.9.1","assets":[]}"""))
        assertNull(UpdateLogic.parseRelease("""{"tag_name":"v0.9.1","assets":[{"name":"other.apk","size":1,"browser_download_url":"https://x/a"}]}"""))
        assertNull(UpdateLogic.parseRelease("not json"))
    }

    @Test
    fun autoCheckRunsAtMostOncePerDay() {
        val day = UpdateLogic.CHECK_INTERVAL_MS
        assertTrue(UpdateLogic.isCheckDue(0, 1_000))
        assertFalse(UpdateLogic.isCheckDue(1_000, 1_000 + day - 1))
        assertTrue(UpdateLogic.isCheckDue(1_000, 1_000 + day))
        assertTrue(UpdateLogic.isCheckDue(5_000, 1_000))
    }

    @Test
    fun shortensReleaseNotes() {
        assertEquals("0.9.1\nFixes a bug", UpdateLogic.shortNotes("## 0.9.1\n\n- Fixes a bug\n"))
        assertTrue(UpdateLogic.shortNotes("x".repeat(500)).endsWith("…"))
    }
}

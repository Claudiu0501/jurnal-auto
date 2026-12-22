package dk.jurnalauto.domain

import dk.jurnalauto.update.UpdateCheckResult
import dk.jurnalauto.update.UpdateChecker
import dk.jurnalauto.update.UpdateTransport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateTest {
    @Test
    fun stripsLeadingVAndComparesNumerically() {
        assertTrue(SemanticVersion.parse("v1.10.0")!! > SemanticVersion.parse("1.9.0")!!)
        assertTrue(SemanticVersion.parse("1.7.0")!! > SemanticVersion.parse("v1.6.9")!!)
        assertEquals(0, SemanticVersion.parse("v1.7.0")!!.compareTo(SemanticVersion.parse("1.7.0")!!))
        assertTrue(SemanticVersion.parse("1.6.0")!! < SemanticVersion.parse("1.6.1")!!)
        assertTrue(SemanticVersion.isNewer("v1.10.0", "1.9.0"))
        assertFalse(SemanticVersion.isNewer("v1.7.0", "1.7.0"))
        assertFalse(SemanticVersion.isNewer("1.6.0", "v1.7.0"))
    }

    @Test
    fun parsesGithubReleaseAndPrefersApkAsset() {
        val release = GitHubReleaseParser.parse(
            """
            {
              "tag_name": "v1.8.0",
              "html_url": "https://github.com/Claudiu0501/jurnal-auto/releases/tag/v1.8.0",
              "assets": [
                {"name": "notes.txt", "browser_download_url": "https://example.com/notes.txt"},
                {"name": "JurnalAuto.apk", "browser_download_url": "https://github.com/Claudiu0501/jurnal-auto/releases/download/v1.8.0/JurnalAuto.apk"}
              ]
            }
            """.trimIndent(),
        )!!
        assertEquals("v1.8.0", release.tagName)
        assertEquals("v1.8.0", release.versionLabel)
        assertEquals(
            "https://github.com/Claudiu0501/jurnal-auto/releases/download/v1.8.0/JurnalAuto.apk",
            release.downloadUrl,
        )
    }

    @Test
    fun fallsBackToHtmlUrlWhenNoApkAssetExists() {
        val release = GitHubReleaseParser.parse(
            """
            {
              "tag_name": "v1.8.0",
              "html_url": "https://github.com/Claudiu0501/jurnal-auto/releases/tag/v1.8.0",
              "assets": []
            }
            """.trimIndent(),
        )!!
        assertEquals("https://github.com/Claudiu0501/jurnal-auto/releases/tag/v1.8.0", release.downloadUrl)
    }

    @Test
    fun checkerReportsNewerEqualAndNetworkFailure() {
        val newer = UpdateChecker(
            FakeTransport(
                200,
                """{"tag_name":"v1.10.0","html_url":"https://example.com/rel","assets":[{"name":"JurnalAuto.apk","browser_download_url":"https://example.com/JurnalAuto.apk"}]}""",
            ),
        ).check("1.9.0")
        assertTrue(newer is UpdateCheckResult.Available)
        assertEquals("v1.10.0", (newer as UpdateCheckResult.Available).update.versionLabel)

        val same = UpdateChecker(
            FakeTransport(200, """{"tag_name":"v1.7.0","html_url":"https://example.com/rel","assets":[]}"""),
        ).check("1.7.0")
        assertTrue(same is UpdateCheckResult.UpToDate)

        val failed = UpdateChecker(FakeTransport(500, "nope")).check("1.7.0")
        assertEquals(UpdateCheckResult.Failed, failed)
    }

    @Test
    fun automaticChecksAreThrottledToTwelveHours() {
        val now = 1_000_000L
        assertTrue(UpdateCheckThrottle.shouldRunAutomatic(now, 0L))
        assertFalse(UpdateCheckThrottle.shouldRunAutomatic(now, now - 60_000L))
        assertTrue(UpdateCheckThrottle.shouldRunAutomatic(now, now - UpdateCheckThrottle.INTERVAL_MS))
    }

    private class FakeTransport(
        private val code: Int,
        private val body: String,
    ) : UpdateTransport {
        override fun getLatestRelease(): Pair<Int, String> = code to body
    }
}

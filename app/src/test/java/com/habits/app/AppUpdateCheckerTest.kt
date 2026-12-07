package com.habits.app.domain.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AppUpdateCheckerTest {

    @Test
    fun versionComparisonHandlesPrefixesAndDebugSuffixes() {
        assertTrue(AppUpdateChecker.isNewerVersion("v1.0.4", "1.0.3"))
        assertTrue(AppUpdateChecker.isNewerVersion("1.1.0", "1.0.9-debug"))
        assertTrue(AppUpdateChecker.isNewerVersion("v2.0", "1.9.9"))
        assertFalse(AppUpdateChecker.isNewerVersion("v1.0.4", "1.0.4"))
        assertFalse(AppUpdateChecker.isNewerVersion("v1.0.3", "1.0.4"))
        assertFalse(AppUpdateChecker.isNewerVersion("", "1.0.4"))
    }

    @Test
    fun parsesLatestReleaseWithApkAssetOnlyWhenNewer() {
        val json = """
            {
              "tag_name": "v1.0.5",
              "name": "Habits v1.0.5",
              "draft": false,
              "html_url": "https://github.com/Debajit345/Habits/releases/tag/v1.0.5",
              "body": "- Added Liquid Glass shaders\n- Added GitHub update check",
              "assets": [
                {
                  "name": "checksums.txt",
                  "size": 128,
                  "browser_download_url": "https://example.com/checksums.txt"
                },
                {
                  "name": "Habits-v1.0.5-release.apk",
                  "size": 10485760,
                  "browser_download_url": "https://github.com/Debajit345/Habits/releases/download/v1.0.5/Habits-v1.0.5-release.apk"
                }
              ]
            }
        """.trimIndent()

        val newer = AppUpdateChecker.parseLatestReleaseJson(json, "1.0.4")
        assertNotNull(newer)
        assertEquals("v1.0.5", newer!!.tagName)
        assertEquals("1.0.5", newer.versionName)
        assertEquals(10485760L, newer.assetSizeBytes)
        assertTrue(newer.apkDownloadUrl.endsWith("Habits-v1.0.5-release.apk"))

        assertNull(AppUpdateChecker.parseLatestReleaseJson(json, "1.0.5"))
        assertNull(AppUpdateChecker.parseLatestReleaseJson(json, "1.0.6"))
    }

    @Test
    fun rejectsPrereleasesHttpAndUntrustedHosts() {
        val prereleaseJson = """
            {
              "tag_name": "v2.0.0",
              "draft": false,
              "prerelease": true,
              "assets": [
                {
                  "name": "Habits-v2.0.0-release.apk",
                  "size": 1000,
                  "browser_download_url": "https://github.com/Debajit345/Habits/releases/download/v2.0.0/Habits-v2.0.0-release.apk"
                }
              ]
            }
        """.trimIndent()
        assertNull(AppUpdateChecker.parseLatestReleaseJson(prereleaseJson, "1.0.0"))

        val evilHostJson = """
            {
              "tag_name": "v2.0.0",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "Habits-v2.0.0-release.apk",
                  "size": 1000,
                  "browser_download_url": "https://evil.example.com/Habits.apk"
                }
              ]
            }
        """.trimIndent()
        assertNull(AppUpdateChecker.parseLatestReleaseJson(evilHostJson, "1.0.0"))

        assertTrue(AppUpdateChecker.isTrustedGitHubUrl("https://objects.githubusercontent.com/github-production-release-asset/123"))
        assertFalse(AppUpdateChecker.isTrustedGitHubUrl("http://github.com/Debajit345/Habits/releases/download/v2.0/a.apk"))
        assertFalse(AppUpdateChecker.isTrustedGitHubUrl("https://github.com.evil.com/Habits.apk"))
        assertEquals("1.3.0", AppUpdateChecker.sanitizeVersionForFile("../1.3.0"))
    }
}

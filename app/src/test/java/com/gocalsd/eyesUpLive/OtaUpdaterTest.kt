package com.gocalsd.eyesUpLive

import com.gocalsd.eyesUpLive.settings.AppVersion
import com.gocalsd.eyesUpLive.settings.CurrentReleaseInfo
import com.gocalsd.eyesUpLive.settings.GitHubRelease
import com.gocalsd.eyesUpLive.settings.OtaUpdater
import com.gocalsd.eyesUpLive.settings.ReleaseAsset
import com.gocalsd.eyesUpLive.settings.UpdateCheckOutcome
import com.gocalsd.eyesUpLive.settings.VersionRelation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OtaUpdaterTest {

    @Test
    fun appVersion_parsesStandardAndPrefixedTags() {
        val v10 = AppVersion.parseOrNull("1.0")
        val v100 = AppVersion.parseOrNull("v1.0.0")
        val vBeta = AppVersion.parseOrNull("V2.4.1-beta.12+build42")

        assertNotNull(v10)
        assertNotNull(v100)
        assertNotNull(vBeta)
        assertEquals(0, v10!!.compareTo(v100!!))
        assertFalse(v10.isPreRelease)
        assertTrue(vBeta!!.isPreRelease)
        assertEquals("2.4.1-beta.12", vBeta.normalizedString)
    }

    @Test
    fun appVersion_returnsNullForInvalidInputs() {
        assertNull(AppVersion.parseOrNull(null))
        assertNull(AppVersion.parseOrNull(""))
        assertNull(AppVersion.parseOrNull("   "))
        assertNull(AppVersion.parseOrNull("v"))
        assertNull(AppVersion.parseOrNull("latest"))
        assertNull(AppVersion.parseOrNull("1..2"))
        assertNull(AppVersion.parseOrNull("1.2.3-"))
    }

    @Test
    fun appVersion_comparesNumericallyAndRespectsSemVerPrereleaseOrder() {
        val v10 = AppVersion.parseOrNull("1.0")!!
        val v101 = AppVersion.parseOrNull("v1.0.1")!!
        val v129 = AppVersion.parseOrNull("v1.2.9")!!
        val v1100 = AppVersion.parseOrNull("v1.10.0")!!
        val vAlpha = AppVersion.parseOrNull("v1.2.0-alpha.1")!!
        val vBeta2 = AppVersion.parseOrNull("v1.2.0-beta.2")!!
        val vBeta10 = AppVersion.parseOrNull("v1.2.0-beta.10")!!
        val vRc = AppVersion.parseOrNull("v1.2.0-rc.1")!!
        val vStable = AppVersion.parseOrNull("v1.2.0")!!
        val vNumericPre = AppVersion.parseOrNull("v1.2.0-1")!!

        assertTrue(v101 > v10)
        assertTrue(v1100 > v129)
        assertTrue(vNumericPre < vAlpha)
        assertTrue(vAlpha < vBeta2)
        assertTrue(vBeta2 < vBeta10)
        assertTrue(vBeta10 < vRc)
        assertTrue(vRc < vStable)
    }

    @Test
    fun appVersion_ignoresBuildMetadataInComparison() {
        val a = AppVersion.parseOrNull("1.5.0+101")!!
        val b = AppVersion.parseOrNull("v1.5.0+202")!!
        assertEquals(0, a.compareTo(b))
    }

    @Test
    fun parseReleasesJson_parsesGitHubPayloadAndSelectsApkAsset() {
        val payload = """
            [
              {
                "tag_name": "v1.2.0",
                "name": "Eyes Up Live 1.2.0",
                "body": "Added OTA updater.\nImproved shader glow.",
                "html_url": "https://github.com/rgocal/Eyes-Up-Live-Wallpaper/releases/tag/v1.2.0",
                "published_at": "2026-12-20T18:30:00Z",
                "draft": false,
                "prerelease": false,
                "assets": [
                  {
                    "name": "checksums.txt",
                    "browser_download_url": "https://github.com/rgocal/Eyes-Up-Live-Wallpaper/releases/download/v1.2.0/checksums.txt",
                    "size": 256,
                    "content_type": "text/plain",
                    "download_count": 15
                  },
                  {
                    "name": "EyesUpLive-v1.2.0-release.apk",
                    "browser_download_url": "https://github.com/rgocal/Eyes-Up-Live-Wallpaper/releases/download/v1.2.0/EyesUpLive-v1.2.0-release.apk",
                    "size": 8388608,
                    "content_type": "application/vnd.android.package-archive",
                    "download_count": 142
                  }
                ]
              },
              {
                "tag_name": "v1.0.0",
                "name": "",
                "body": null,
                "html_url": "https://github.com/rgocal/Eyes-Up-Live-Wallpaper/releases/tag/v1.0.0",
                "published_at": "2026-12-01T10:00:00Z",
                "draft": false,
                "prerelease": false,
                "assets": []
              }
            ]
        """.trimIndent()

        val releases = OtaUpdater.parseReleasesJson(payload)
        assertEquals(2, releases.size)

        val latest = releases[0]
        assertEquals("v1.2.0", latest.tagName)
        assertEquals("Eyes Up Live 1.2.0", latest.displayTitle)
        assertEquals("Added OTA updater.\nImproved shader glow.", latest.body)
        assertEquals("EyesUpLive-v1.2.0-release.apk", latest.apkAsset?.name)
        assertEquals(8388608L, latest.apkAsset?.sizeBytes)
        assertEquals(142L, latest.apkAsset?.downloadCount)
        assertEquals(142L, latest.totalDownloadCount)

        val older = releases[1]
        assertEquals("v1.0.0", older.displayTitle)
        assertEquals("", older.body)
        assertNull(older.apkAsset)
    }

    @Test
    fun evaluateReleases_filtersDraftsAndRespectsPrereleaseSetting() {
        val releases = listOf(
            GitHubRelease(
                tagName = "v2.0.0",
                name = "Draft 2.0",
                body = "",
                htmlUrl = "https://example.com/2.0",
                publishedAt = "2026-12-21T00:00:00Z",
                isDraft = true,
                isPrerelease = false,
                parsedVersion = AppVersion.parseOrNull("v2.0.0"),
                assets = emptyList(),
            ),
            GitHubRelease(
                tagName = "v1.3.0-beta.1",
                name = "Beta 1.3",
                body = "",
                htmlUrl = "https://example.com/1.3-beta",
                publishedAt = "2026-12-20T00:00:00Z",
                isDraft = false,
                isPrerelease = true,
                parsedVersion = AppVersion.parseOrNull("v1.3.0-beta.1"),
                assets = emptyList(),
            ),
            GitHubRelease(
                tagName = "v1.1.0",
                name = "Stable 1.1",
                body = "",
                htmlUrl = "https://example.com/1.1",
                publishedAt = "2026-12-19T00:00:00Z",
                isDraft = false,
                isPrerelease = false,
                parsedVersion = AppVersion.parseOrNull("v1.1.0"),
                assets = emptyList(),
            ),
            GitHubRelease(
                tagName = "v1.0.0",
                name = "Initial 1.0",
                body = "",
                htmlUrl = "https://example.com/1.0",
                publishedAt = "2026-12-10T00:00:00Z",
                isDraft = false,
                isPrerelease = false,
                parsedVersion = AppVersion.parseOrNull("v1.0.0"),
                assets = emptyList(),
            ),
        )

        val stableOnly = OtaUpdater.evaluateReleases(
            releases = releases,
            currentVersionName = "1.0",
            includePrereleases = false,
        )
        assertTrue(stableOnly is UpdateCheckOutcome.UpdateAvailable)
        stableOnly as UpdateCheckOutcome.UpdateAvailable
        assertEquals("v1.1.0", stableOnly.latestRelease.tagName)
        assertEquals(2, stableOnly.recentReleases.size)
        assertEquals(VersionRelation.NEWER, stableOnly.recentReleases[0].relationTo(stableOnly.currentVersion))
        assertEquals(VersionRelation.CURRENT, stableOnly.recentReleases[1].relationTo(stableOnly.currentVersion))

        val withPre = OtaUpdater.evaluateReleases(
            releases = releases,
            currentVersionName = "1.0",
            includePrereleases = true,
        )
        assertTrue(withPre is UpdateCheckOutcome.UpdateAvailable)
        withPre as UpdateCheckOutcome.UpdateAvailable
        assertEquals("v1.3.0-beta.1", withPre.latestRelease.tagName)
        assertEquals(3, withPre.recentReleases.size)
    }

    @Test
    fun evaluateReleases_reportsUpToDateAndNoReleasesCorrectly() {
        val v10Release = GitHubRelease(
            tagName = "v1.0.0",
            name = "1.0.0",
            body = "",
            htmlUrl = "https://example.com/1.0",
            publishedAt = "2026-12-10T00:00:00Z",
            isDraft = false,
            isPrerelease = false,
            parsedVersion = AppVersion.parseOrNull("v1.0.0"),
            assets = emptyList(),
        )
        val v09Release = v10Release.copy(
            tagName = "v0.9.0",
            name = "0.9.0",
            parsedVersion = AppVersion.parseOrNull("v0.9.0"),
        )

        val upToDate = OtaUpdater.evaluateReleases(
            releases = listOf(v10Release, v09Release),
            currentVersionName = "1.0",
            includePrereleases = false,
        )
        assertTrue(upToDate is UpdateCheckOutcome.UpToDate)
        assertEquals(VersionRelation.CURRENT, v10Release.relationTo(upToDate.currentVersion))
        assertEquals(VersionRelation.OLDER, v09Release.relationTo(upToDate.currentVersion))

        val empty = OtaUpdater.evaluateReleases(
            releases = emptyList(),
            currentVersionName = "1.0",
            includePrereleases = false,
        )
        assertTrue(empty is UpdateCheckOutcome.NoReleasesFound)
    }

    @Test
    fun formattingHelpers_formatDatesAndByteSizes() {
        assertEquals("2026-12-21", OtaUpdater.formatPublishedDate("2026-12-21T15:50:00Z"))
        assertEquals("", OtaUpdater.formatPublishedDate(""))
        assertEquals("512 KB", OtaUpdater.formatByteSize(512L * 1024L))
        assertEquals("8.0 MB", OtaUpdater.formatByteSize(8L * 1024L * 1024L))
        assertEquals("0", OtaUpdater.formatCount(0L))
        assertEquals("1,284", OtaUpdater.formatCount(1284L))
    }

    @Test
    fun findReleaseForVersion_andSingleReleaseJson_resolveCurrentReleaseDownloads() {
        val singlePayload = """
            {
              "tag_name": "v1.02",
              "name": "Eyes Up Live 1.02",
              "body": "",
              "html_url": "https://github.com/rgocal/Eyes-Up-Live-Wallpaper/releases/tag/v1.02",
              "published_at": "2026-12-22T15:00:00Z",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "EyesUpLive-v1.02-release.apk",
                  "browser_download_url": "https://github.com/rgocal/Eyes-Up-Live-Wallpaper/releases/download/v1.02/EyesUpLive-v1.02-release.apk",
                  "size": 7000000,
                  "content_type": "application/vnd.android.package-archive",
                  "download_count": 321
                }
              ]
            }
        """.trimIndent()

        val parsed = OtaUpdater.parseSingleReleaseJson(singlePayload)
        assertEquals(321L, parsed.totalDownloadCount)

        val matched = OtaUpdater.findReleaseForVersion(listOf(parsed), "1.02")
        assertNotNull(matched)
        assertEquals("v1.02", matched?.tagName)
        assertEquals(321L, matched?.totalDownloadCount)

        val outcome = OtaUpdater.evaluateReleases(
            releases = listOf(parsed),
            currentVersionName = "1.02",
            includePrereleases = false,
        )
        assertTrue(outcome is UpdateCheckOutcome.UpToDate)
        assertEquals(321L, outcome.currentRelease?.totalDownloadCount)
    }

    @Test
    fun buildShareReleasePayload_prefersCurrentReleaseDirectApkAndFallsBackGracefully() {
        val currentApkUrl = "https://github.com/rgocal/Eyes-Up-Live-Wallpaper/releases/download/1.05/app-release.apk"
        val olderApkUrl = "https://github.com/rgocal/Eyes-Up-Live-Wallpaper/releases/download/1.03/app-release.apk"
        val currentRelease = GitHubRelease(
            tagName = "1.05",
            name = "1.05 Release",
            body = "",
            htmlUrl = "https://github.com/rgocal/Eyes-Up-Live-Wallpaper/releases/tag/1.05",
            publishedAt = "2026-12-28T00:00:00Z",
            isDraft = false,
            isPrerelease = false,
            parsedVersion = AppVersion.parseOrNull("1.05"),
            assets = listOf(
                ReleaseAsset(
                    name = "app-release.apk",
                    downloadUrl = currentApkUrl,
                    sizeBytes = 8_000_000L,
                    contentType = "application/vnd.android.package-archive",
                ),
            ),
        )
        val latestPublished = currentRelease.copy(
            tagName = "1.03",
            name = "1.03 Release",
            htmlUrl = "https://github.com/rgocal/Eyes-Up-Live-Wallpaper/releases/tag/1.03",
            parsedVersion = AppVersion.parseOrNull("1.03"),
            assets = listOf(
                ReleaseAsset(
                    name = "app-release.apk",
                    downloadUrl = olderApkUrl,
                    sizeBytes = 7_500_000L,
                    contentType = "application/vnd.android.package-archive",
                ),
            ),
        )

        // 1. Current release loaded with APK asset -> direct APK download URL
        val directPayload = OtaUpdater.buildShareReleasePayload(
            currentVersionName = "1.05",
            currentReleaseInfo = CurrentReleaseInfo.Loaded(currentRelease),
            outcome = null,
        )
        assertTrue(directPayload.isDirectApk)
        assertEquals(currentApkUrl, directPayload.downloadUrl)
        assertTrue(directPayload.message.contains(currentApkUrl))
        assertEquals("Eyes Up Live (v1.05)", directPayload.subject)

        // 2. Installed build not yet published -> falls back to latest published direct APK
        val upToDateOutcome = OtaUpdater.evaluateReleases(
            releases = listOf(latestPublished),
            currentVersionName = "1.05",
            includePrereleases = false,
        )
        val fallbackApkPayload = OtaUpdater.buildShareReleasePayload(
            currentVersionName = "1.05",
            currentReleaseInfo = CurrentReleaseInfo.NotFound,
            outcome = upToDateOutcome,
        )
        assertTrue(fallbackApkPayload.isDirectApk)
        assertEquals(olderApkUrl, fallbackApkPayload.downloadUrl)
        assertEquals("Eyes Up Live (v1.03)", fallbackApkPayload.subject)

        // 3. Offline / unchecked with no releases -> falls back to GitHub latest release page
        val offlinePayload = OtaUpdater.buildShareReleasePayload(
            currentVersionName = "1.05",
            currentReleaseInfo = CurrentReleaseInfo.Unavailable,
            outcome = null,
        )
        assertFalse(offlinePayload.isDirectApk)
        assertEquals(OtaUpdater.LATEST_RELEASE_PAGE_URL, offlinePayload.downloadUrl)
        assertTrue(offlinePayload.message.contains(OtaUpdater.LATEST_RELEASE_PAGE_URL))
    }
}

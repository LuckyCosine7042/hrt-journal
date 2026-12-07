package org.localjournal.mobile

import org.junit.Assert.*
import org.junit.Test
import org.localjournal.mobile.updates.parseRelease

class UpdateAssetTest {
    private val apk = "https://github.com/team/app/releases/download/v2.5.0-1100926/app-debug.apk"
    private val hash = "a1".repeat(32)

    @Test fun publishedBuildTagsSelectAndroidAssetAndIgnoreCurrentBuild() {
        val json = """{"tag_name":"v2.5.0-1100926","html_url":"https://github.com/team/app/releases",
            "assets":[{"name":"notes.txt"},{"name":"app-debug.apk","browser_download_url":"$apk","digest":"sha256:$hash"}]}"""
        val release = requireNotNull(parseRelease(json, "2.1.1", 1100925))
        assertEquals(apk, release.apkUrl)
        assertEquals(hash, release.sha256)
        assertEquals(1100926, release.code)
        assertNull(parseRelease(json, "2.5.0", 1100926))
    }

    @Test fun unsafeDownloadsOrInvalidDigestsCannotBeInstalled() {
        val json = """{"versionName":"2.5.0","versionCode":1100926,"url":"$apk","apkUrl":"http://host/update.apk","sha256":"bad"}"""
        val release = requireNotNull(parseRelease(json, "2.1.1", 1100925))
        assertNull(release.apkUrl)
        assertNull(release.sha256)
    }

    @Test fun manifestServesLegacyAndInAppClientsWithSameAsset() {
        val json = """{"versionName":"2.5.0","versionCode":1100926,"url":"$apk","apkUrl":"$apk","sha256":"$hash"}"""
        val release = requireNotNull(parseRelease(json, "2.1.1", 1100925))
        assertEquals(release.url, release.apkUrl)
        assertEquals(hash, release.sha256)
    }
}

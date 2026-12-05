package org.localjournal.mobile

import org.junit.Assert.*
import org.junit.Test
import org.localjournal.mobile.hrt.LabHormone
import org.localjournal.mobile.hrt.convertHormone
import org.localjournal.mobile.updates.parseRelease
import org.localjournal.mobile.updates.updateEndpoint

class ReleaseAndHormoneConversionTest {
    @Test fun molecularMassConversionsMatchLabUnitsAndRoundTrip() {
        val estradiol = LabHormone.Estradiol.units
        val testosterone = LabHormone.Testosterone.units
        val progesterone = LabHormone.Progesterone.units

        val estradiolMolar = requireNotNull(convertHormone(100.0, estradiol[0], estradiol[1]))
        assertEquals(367.13, estradiolMolar, 0.01)
        assertEquals(100.0, convertHormone(estradiolMolar, estradiol[1], estradiol[0])!!, 1e-9)
        assertEquals(1.7336, convertHormone(50.0, testosterone[0], testosterone[1])!!, 0.0001)
        assertEquals(3.180, convertHormone(1.0, progesterone[0], progesterone[1])!!, 0.001)
    }

    @Test fun assayUnitsUseTheirOwnScalesAndRejectInvalidInput() {
        val prl = LabHormone.Prolactin.units
        assertEquals(212.0, convertHormone(10.0, prl[0], prl[1])!!, 1e-9)
        val fsh = LabHormone.Fsh.units
        assertEquals(6.0, convertHormone(6.0, fsh[0], fsh[1])!!, 1e-9)
        assertNull(convertHormone(-0.5, fsh[0], fsh[1]))
        assertNull(convertHormone(Double.NaN, fsh[0], fsh[1]))
    }

    @Test fun updateEndpointRequiresHttps() {
        val latest = "https://api.github.com/repos/team/journal/releases/latest"
        assertEquals(latest, updateEndpoint("https://github.com/team/journal")?.toString())
        assertEquals(latest, updateEndpoint("https://github.com/team/journal/releases")?.toString())
        assertEquals(latest, updateEndpoint("https://github.com/team/journal/releases/latest/")?.toString())
        assertNull(updateEndpoint("https://github.com/team/journal/issues"))
        assertNull(updateEndpoint("http://example.com/update.json"))
        assertNull(updateEndpoint("https://user:pass@example.com/releases.json"))
    }

    @Test fun updateOnlyNotifiesForNewerStableReleases() {
        val url = "https://example.com/release"
        assertNull(parseRelease("""{"versionName":"1.2.0","versionCode":1100911,"url":"$url"}""", "1.2.0", 1100911))
        assertEquals("1.3.0", parseRelease("""{"versionName":"1.3.0","versionCode":1100912,"url":"$url"}""", "1.2.0", 1100911)?.version)
        assertEquals("1.10.1", parseRelease("""{"tag_name":"v1.10.1","html_url":"$url"}""", "1.2.0", 1100911)?.version)
        assertNull(parseRelease("""{"tag_name":"v1.10.1-beta","prerelease":true,"html_url":"$url"}""", "1.2.0", 1100911))
        assertNull(parseRelease("""{"tag_name":"v1.1.9","html_url":"$url"}""", "1.2.0", 1100911))
        assertThrows(IllegalArgumentException::class.java) {
            parseRelease("""{"versionName":"1.3.0","versionCode":1100912,"url":"file:///tmp/journal.apk"}""", "1.2.0", 1100911)
        }
    }

    @Test fun releaseManifestOffersVersionTwoOnlyToOlderInstallations() {
        val url = "https://github.com/LuckyCosine7042/hrt-journal/releases/tag/v2.0.0-1100921"
        val manifest = """{"versionName":"2.0.0","versionCode":1100921,"url":"$url"}"""
        val release = parseRelease(manifest, "1.9.0", 1100920)
        assertEquals("2.0.0", release?.version)
        assertEquals(url, release?.url)
        assertNull(parseRelease(manifest, "2.0.0", 1100921))
    }
}

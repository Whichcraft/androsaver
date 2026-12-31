package com.androsaver

import java.net.URLDecoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IssueReportTest {
    private fun bodyOf(url: String) = URLDecoder.decode(url.substringAfter("&body="), "UTF-8")

    @Test
    fun theFormCarriesVersionDeviceAndAndroidVersion() {
        val url = IssueReport.url("2.31.1 (418) dev", "Amazon AFTKA", "9 (API 28)", null)
        assertTrue(url.startsWith("https://github.com/Whichcraft/androsaver/issues/new?title="))
        val body = bodyOf(url)
        assertTrue(body.contains("**App:** AndroSaver 2.31.1 (418) dev"))
        assertTrue(body.contains("**Device:** Amazon AFTKA"))
        assertTrue(body.contains("**Android:** 9 (API 28)"))
        assertFalse(body.contains("saved report"))
        assertFalse(url.contains(' '))
        assertFalse(url.contains('\n'))
    }

    @Test
    fun aShortReportIsIncludedWhole() {
        val body = bodyOf(IssueReport.url("1", "d", "a", "ANDROID PROCESS EXIT\nReason: LOW_MEMORY"))
        assertTrue(body.contains("ANDROID PROCESS EXIT\nReason: LOW_MEMORY"))
    }

    @Test
    fun aLongReportIsCutSoThatTheAddressStaysScannable() {
        val report = (1..400).joinToString("\n") { "at com.androsaver.Something.method$it(Something.kt:$it) & more" }
        val url = IssueReport.url("2.31.1 (418) dev", "Amazon AFTKA", "9 (API 28)", report)
        assertTrue(url.length <= IssueReport.MAX_URL_LENGTH)
        val body = bodyOf(url)
        assertTrue(body.contains("at com.androsaver.Something.method1("))
        assertFalse(body.contains("method400("))
        assertTrue(body.contains("**Device:** Amazon AFTKA"))
    }

    @Test
    fun withoutRoomForAnExcerptTheFormStillOpens() {
        val url = IssueReport.url("1", "d", "a", "x".repeat(5000), maxLength = 200)
        assertFalse(bodyOf(url).contains("saved report"))
        assertEquals(IssueReport.url("1", "d", "a", null), url)
    }

    @Test
    fun aCodeFenceInTheReportCannotCloseTheBlock() {
        val body = IssueReport.body("1", "d", "a", "before ``` after")
        assertEquals(2, Regex("```").findAll(body).count())
    }

    @Test
    fun theNewestReportComesFirstAndOldOnesAreLeftOut() {
        val day = 24L * 60 * 60 * 1000
        val now = 100 * day
        val digest = IssueReport.digest(listOf(
            "SOURCE FAILURE\nSynology NAS: NETWORK" to now - 60 * day,
            "PREVIOUS SESSION ENDED WITHOUT A CLEAN SHUTDOWN" to now - 2 * day,
            "LATEST RECOVERABLE FAILURE\n\nMode: slideshow" to now - 1000), now)!!
        assertTrue(digest.startsWith("LATEST RECOVERABLE FAILURE\nMode: slideshow\n---\nPREVIOUS SESSION"))
        assertFalse(digest.contains("Synology"))
        assertTrue(digest.endsWith("(older reports left out: 1)"))
        assertEquals(null, IssueReport.digest(listOf("old" to now - 8 * day), now))
        assertEquals(null, IssueReport.digest(emptyList(), now))
    }

    @Test
    fun aFailureReportKeepsItsCauseAndLosesItsBulk() {
        val report = "ANDROSAVER DEV ERROR — PERSISTENT\n\nTime: now\nMode: slideshow\nStage/effect: image load\n" +
            "Views: active=1, root=1920x1080\nIndices: current=3\n\nCause chain:\n0: java.io.IOException: HTTP 401\n\nStack trace:\n" +
            (1..40).joinToString("\n") { "\tat com.androsaver.Something.method$it(Something.kt:$it)" }
        val short = IssueReport.condense(report)
        assertTrue(short.startsWith("Time: now\nMode: slideshow\nStage/effect: image load\nCause chain:\n0: java.io.IOException: HTTP 401"))
        assertFalse(short.contains("Views:") || short.contains("Indices:") || short.contains("DEV ERROR"))
        assertTrue(short.contains("method6(") && !short.contains("method7("))
        // The cause of a typical failure fits into the address with room to spare.
        val url = IssueReport.url("2.33.0 (419) dev", "Xiaomi MiTV-AYFR0", "11 (API 30)", short)
        assertTrue(bodyOf(url).contains("java.io.IOException: HTTP 401"))
    }

    @Test
    fun aRootCauseRepeatedForEveryDecodePathIsKeptOnce() {
        val cause = "com.bumptech.glide.load.resource.bitmap.RecyclableBufferedInputStream\$InvalidMarkException: Mark has been invalidated"
        val report = "Image source: Device Photos\nAttempted image: IMG_0042.jpg\n  URL: content://media\n  Header names: none\n" +
            (1..4).joinToString("\n") { "Cause ($it of 4): Failed DecodePath\nThere was 1 root cause:\n$cause\n call GlideException#logRootCauses(String) for more detail" }
        val short = IssueReport.condense(report)
        assertEquals(1, Regex("InvalidMarkException").findAll(short).count())
        assertEquals(1, Regex("There was 1 root cause").findAll(short).count())
        assertTrue(short.startsWith("Image source: Device Photos\nAttempted image: IMG_0042.jpg\nCause (1 of 4)"))
        assertFalse(short.contains("logRootCauses") || short.contains("Header names") || short.contains("URL:"))
    }
}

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
}

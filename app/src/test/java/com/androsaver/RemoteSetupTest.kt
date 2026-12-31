package com.androsaver

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteSetupTest {
    private class Saved(val texts: Map<String, String> = emptyMap(), val switches: Map<String, Boolean> = emptyMap()) : RemoteSetup.State {
        override fun text(key: String) = texts[key]
        override fun switch(key: String, default: Boolean) = switches[key] ?: default
    }

    private val synology = RemoteSetup.source("synology")!!
    private val google = RemoteSetup.source("google")!!

    @Test
    fun everySourceHasItsOwnKeysAndAnUnknownOneIsRefused() {
        assertEquals(listOf("google", "onedrive", "dropbox", "immich", "nextcloud", "synology"), RemoteSetup.sources.map { it.id })
        val keys = RemoteSetup.sources.flatMap { source -> source.fields.map { it.key } }
        assertEquals(keys.size, keys.toSet().size)
        assertNull(RemoteSetup.source("weather"))
        assertNull(RemoteSetup.source(null))
    }

    @Test
    fun aCompleteFormIsAcceptedAndNormalised() {
        val outcome = RemoteSetup.changes(synology, mapOf(
            Prefs.SYNOLOGY_HOST to " nas.example ", Prefs.SYNOLOGY_PORT to "", Prefs.SYNOLOGY_USERNAME to " alice ",
            Prefs.SYNOLOGY_PASSWORD to " placeholder ", Prefs.SYNOLOGY_FOLDER to "photo/2024/",
            Prefs.SYNOLOGY_RECURSIVE to "1"), Saved())
        val changes = outcome.changes!!
        assertEquals("nas.example", changes.strings[Prefs.SYNOLOGY_HOST])
        assertEquals("5000", changes.strings[Prefs.SYNOLOGY_PORT])
        assertEquals("alice", changes.strings[Prefs.SYNOLOGY_USERNAME])
        // A password may begin or end with a space.
        assertEquals(" placeholder ", changes.strings[Prefs.SYNOLOGY_PASSWORD])
        assertEquals("/photo/2024", changes.strings[Prefs.SYNOLOGY_FOLDER])
        assertEquals(true, changes.switches[Prefs.SYNOLOGY_RECURSIVE])
        // An unticked box is not sent by a browser.
        assertEquals(false, changes.switches[Prefs.SYNOLOGY_USE_HTTPS])
        assertEquals(false, changes.switches[Prefs.SYNOLOGY_ALLOW_INSECURE])
    }

    @Test
    fun anEmptySecretKeepsTheSavedOneAndIsRequiredOnlyWithoutOne() {
        val form = mapOf(Prefs.GOOGLE_CLIENT_ID to "", Prefs.GOOGLE_CLIENT_SECRET to " new-value ", Prefs.GOOGLE_FOLDER_ID to "")
        val kept = RemoteSetup.changes(google, form, Saved(mapOf(Prefs.GOOGLE_CLIENT_ID to "saved-id"))).changes!!
        assertFalse(Prefs.GOOGLE_CLIENT_ID in kept.strings)
        assertEquals("new-value", kept.strings[Prefs.GOOGLE_CLIENT_SECRET])
        assertEquals("", kept.strings[Prefs.GOOGLE_FOLDER_ID])
        val missing = RemoteSetup.changes(google, form, Saved())
        assertNull(missing.changes)
        assertEquals("OAuth Client ID is required.", missing.error)
    }

    @Test
    fun wrongValuesAreNamed() {
        fun error(vararg pairs: Pair<String, String>) = RemoteSetup.changes(synology, mapOf(
            Prefs.SYNOLOGY_HOST to "nas", Prefs.SYNOLOGY_USERNAME to "alice", Prefs.SYNOLOGY_PASSWORD to "placeholder",
            Prefs.SYNOLOGY_FOLDER to "/photo") + pairs, Saved()).error
        assertNull(error())
        assertTrue(error(Prefs.SYNOLOGY_HOST to "http://nas")!!.startsWith("Host is not a valid"))
        assertTrue(error(Prefs.SYNOLOGY_HOST to "nas:5001")!!.startsWith("Host is not a valid"))
        assertEquals("Port must be a number from 1 to 65535.", error(Prefs.SYNOLOGY_PORT to "70000"))
        assertEquals("Port must be a number from 1 to 65535.", error(Prefs.SYNOLOGY_PORT to "abc"))
        assertEquals("User name is required.", error(Prefs.SYNOLOGY_USERNAME to "  "))
        assertEquals("Folder is required.", error(Prefs.SYNOLOGY_FOLDER to " / "))
        assertEquals("Password is too long.", error(Prefs.SYNOLOGY_PASSWORD to "x".repeat(RemoteSetup.MAX_VALUE_LENGTH + 1)))
    }

    @Test
    fun savedSecretsNeverAppearInThePageAndOtherValuesAreEscaped() {
        val state = Saved(
            mapOf(Prefs.NEXTCLOUD_PASSWORD to "saved-placeholder-value", Prefs.IMMICH_API_KEY to "saved-key-value",
                Prefs.GOOGLE_CLIENT_ID to "saved-client-value", Prefs.NEXTCLOUD_USERNAME to "a\"><script>x</script>",
                Prefs.NEXTCLOUD_HOST to "cloud.example"),
            mapOf(Prefs.NEXTCLOUD_RECURSIVE to true))
        val page = RemoteSetup.formsPage("token-value", state)
        assertFalse(page.contains("saved-placeholder-value") || page.contains("saved-key-value") || page.contains("saved-client-value"))
        assertFalse(page.contains("<script>"))
        assertTrue(page.contains("a&quot;&gt;&lt;script&gt;x&lt;/script&gt;"))
        assertTrue(page.contains("value=\"cloud.example\""))
        assertTrue(page.contains("saved; leave empty to keep"))
        assertTrue(page.contains("name=\"${Prefs.NEXTCLOUD_RECURSIVE}\" value=\"1\" checked"))
        // HTTPS is on until it is switched off; subfolders are off.
        assertTrue(page.contains("name=\"${Prefs.SYNOLOGY_USE_HTTPS}\" value=\"1\" checked"))
        assertFalse(page.contains("name=\"${Prefs.SYNOLOGY_RECURSIVE}\" value=\"1\" checked"))
        assertEquals(RemoteSetup.sources.size, Regex("name=\"t\" value=\"token-value\"").findAll(page).count())
    }

    @Test
    fun aRefusedFormKeepsWhatWasTypedExceptSecrets() {
        val page = RemoteSetup.formsPage("t", Saved(), "Synology NAS: Port must be a number.", good = false,
            submittedSource = "synology",
            submitted = mapOf(Prefs.SYNOLOGY_HOST to "nas.example", Prefs.SYNOLOGY_PASSWORD to "typed-placeholder"))
        assertTrue(page.contains("value=\"nas.example\""))
        assertFalse(page.contains("typed-placeholder"))
        assertTrue(page.contains("class=\"bad\""))
        // The unticked HTTPS box of the refused form stays unticked.
        assertFalse(page.contains("name=\"${Prefs.SYNOLOGY_USE_HTTPS}\" value=\"1\" checked"))
    }
}

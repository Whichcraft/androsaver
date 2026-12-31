package com.androsaver

import com.androsaver.auth.OneDriveAuthManager
import org.junit.Assert.assertEquals
import org.junit.Test

class OneDriveAuthScopeTest {
    @Test
    fun linkScopeIsOnlyRequestedWhenTheFeatureIsEnabled() {
        assertEquals("Files.Read offline_access", OneDriveAuthManager.scopeFor(false))
        assertEquals("Files.ReadWrite offline_access", OneDriveAuthManager.scopeFor(true))
    }
}

package com.androsaver

import android.content.Context
import com.androsaver.source.SourceIdentity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Removes offline copies that no source can show any more, after a sign-out,
 * an account or folder change, or a credential reset. Runs outside the screen
 * that asked for it, so leaving the screen does not cut it short.
 */
internal object SavedImageCleanup {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun request(context: Context) {
        val app = context.applicationContext
        scope.launch {
            try {
                ImageCache(app).clearStaleScopes(SourceIdentity.currentScopes(Prefs.get(app)))
            } catch (_: Throwable) {
                // An unreadable credential store or a busy cache: keep the copies.
            }
        }
    }
}

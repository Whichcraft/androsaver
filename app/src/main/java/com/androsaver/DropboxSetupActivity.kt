package com.androsaver

import com.androsaver.auth.OAuthAccounts
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.androsaver.auth.DropboxAuthManager
import com.androsaver.databinding.ActivityDropboxSetupBinding

class DropboxSetupActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDropboxSetupBinding
    private val authManager by lazy { DropboxAuthManager(this) }

    /** False when the saved values could not be read; nothing is written back then. */
    private var settingsLoaded = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDropboxSetupBinding.inflate(layoutInflater)
        setContentView(binding.root)

        loadSavedSettings()

        binding.authorizeButton.setOnClickListener { saveAndAuthorize() }
        binding.revokeButton.setOnClickListener { revokeAuth() }
    }

    /** Copies of a signed-out or replaced account, or of a former folder, are not shown again. */
    override fun onStop() {
        super.onStop()
        SavedImageCleanup.request(this)
    }

    override fun onResume() {
        super.onResume()
        updateAuthStatus()
    }

    /** A changed folder is kept without a new authorization. */
    override fun onPause() {
        if (!settingsLoaded) { super.onPause(); return }
        try {
            val prefs = com.androsaver.Prefs.get(this)
            val folder = binding.folderEdit.text.toString().trim()
            if ((prefs.getString(Prefs.DROPBOX_FOLDER, "") ?: "") != folder) {
                prefs.edit().putString(Prefs.DROPBOX_FOLDER, folder).apply()
            }
        } catch (_: Throwable) {
            // Secure preferences report their own failure state.
        }
        super.onPause()
    }

    private fun loadSavedSettings() {
        try {
            val prefs = com.androsaver.Prefs.get(this)
            binding.appKeyEdit.setText(prefs.getString(Prefs.DROPBOX_APP_KEY, ""))
            binding.appSecretEdit.setText(prefs.getString(Prefs.DROPBOX_APP_SECRET, ""))
            binding.folderEdit.setText(prefs.getString(Prefs.DROPBOX_FOLDER, ""))
            binding.recursiveSwitch.isChecked = prefs.getBoolean(Prefs.DROPBOX_RECURSIVE, false)
            // Set after the saved value, so loading it does not count as a change.
            binding.recursiveSwitch.setOnCheckedChangeListener { _, checked ->
                try { prefs.edit().putBoolean(Prefs.DROPBOX_RECURSIVE, checked).apply() } catch (_: Throwable) {
                    // Secure preferences report their own failure state.
                }
            }
            settingsLoaded = true
        } catch (_: Throwable) {
            Toast.makeText(this, R.string.credential_storage_failed, Toast.LENGTH_LONG).show()
            binding.authorizeButton.isEnabled = false
            binding.revokeButton.isEnabled = false
        }
    }

    private fun saveAndAuthorize() {
        val appKey    = binding.appKeyEdit.text.toString().trim()
        val appSecret = binding.appSecretEdit.text.toString().trim()
        if (appKey.isEmpty() || appSecret.isEmpty()) {
            Toast.makeText(this, R.string.dropbox_app_key_required, Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val saved = OAuthAccounts.invalidate("dropbox") {
                com.androsaver.Prefs.get(this).edit()
                .putString(Prefs.DROPBOX_APP_KEY,    appKey)
                .putString(Prefs.DROPBOX_APP_SECRET, appSecret)
                .putString(Prefs.DROPBOX_FOLDER,     binding.folderEdit.text.toString().trim())
                .commit()
            }
            if (!saved) throw IllegalStateException("Credential storage failed")
        } catch (_: Throwable) {
            Toast.makeText(this, R.string.credential_storage_failed, Toast.LENGTH_LONG).show()
            return
        }
        startActivity(Intent(this, DropboxAuthActivity::class.java))
    }

    private fun revokeAuth() {
        try {
            authManager.clearAuth()
        } catch (_: Throwable) {
            Toast.makeText(this, R.string.credential_storage_failed, Toast.LENGTH_LONG).show()
            return
        }
        updateAuthStatus()
        Toast.makeText(this, R.string.auth_revoked, Toast.LENGTH_SHORT).show()
    }

    private fun updateAuthStatus() {
        val authorized = try { authManager.isAuthorized() } catch (_: Throwable) {
            binding.revokeButton.isEnabled = false
            return
        }
        binding.authStatusText.text = if (authorized)
            getString(R.string.dropbox_authorized)
        else
            getString(R.string.dropbox_not_authorized)
        binding.revokeButton.isEnabled = authorized
    }
}

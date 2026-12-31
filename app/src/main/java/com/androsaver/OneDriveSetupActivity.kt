package com.androsaver

import com.androsaver.auth.OAuthAccounts
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.androsaver.auth.OneDriveAuthManager
import com.androsaver.databinding.ActivityOneDriveSetupBinding
import com.androsaver.source.OneDriveSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

class OneDriveSetupActivity : AppCompatActivity() {

    private lateinit var binding: ActivityOneDriveSetupBinding
    private val authManager by lazy { OneDriveAuthManager(this) }
    private val source by lazy { OneDriveSource(applicationContext) }
    private var countJob: Job? = null
    private var refreshing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityOneDriveSetupBinding.inflate(layoutInflater)
        setContentView(binding.root)

        loadSavedSettings()

        binding.folderEdit.setOnFocusChangeListener { _, hasFocus ->
            if (!hasFocus) saveFolder()
        }
        binding.recursiveSwitch.setOnCheckedChangeListener { _, checked ->
            savePreference { it.putBoolean(Prefs.ONEDRIVE_RECURSIVE, checked) }
            updateIndexCount()
        }
        binding.appLinkSwitch.setOnCheckedChangeListener { _, checked ->
            try {
                val prefs = Prefs.get(this)
                val hadToken = !prefs.getString(Prefs.ONEDRIVE_REFRESH_TOKEN, null).isNullOrEmpty()
                val granted = prefs.getString(Prefs.ONEDRIVE_AUTH_SCOPE, null) ?: OneDriveAuthManager.READ_SCOPE
                savePreference { it.putBoolean(Prefs.ONEDRIVE_APP_LINK_ENABLED, checked) }
                if (hadToken && granted != OneDriveAuthManager.scopeFor(checked)) {
                    requireReauthentication()
                }
            } catch (_: Throwable) {
                Toast.makeText(this, R.string.credential_storage_failed, Toast.LENGTH_LONG).show()
            }
        }
        binding.downloadQrSwitch.setOnCheckedChangeListener { _, checked ->
            savePreference { it.putBoolean(Prefs.ONEDRIVE_DOWNLOAD_QR_ENABLED, checked) }
        }
        binding.authorizeButton.setOnClickListener { saveAndAuthorize() }
        binding.revokeButton.setOnClickListener { revokeAuth() }
        binding.refreshIndexButton.setOnClickListener { refreshIndex() }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                OneDriveSource.indexUpdates.collect { updateIndexCount() }
            }
        }
    }

    /** Copies of a signed-out or replaced account, or of a former folder, are not shown again. */
    override fun onStop() {
        super.onStop()
        SavedImageCleanup.request(this)
    }

    override fun onResume() {
        super.onResume()
        ensureAuthorizationScope()
        updateAuthStatus()
    }

    override fun onPause() {
        saveFolder()
        super.onPause()
    }

    private fun loadSavedSettings() {
        try {
            val prefs = com.androsaver.Prefs.get(this)
            binding.clientIdEdit.setText(prefs.getString(Prefs.ONEDRIVE_CLIENT_ID, ""))
            binding.folderEdit.setText(prefs.getString(Prefs.ONEDRIVE_FOLDER, ""))
            binding.recursiveSwitch.isChecked = prefs.getBoolean(Prefs.ONEDRIVE_RECURSIVE, true)
            binding.appLinkSwitch.isChecked = prefs.getBoolean(Prefs.ONEDRIVE_APP_LINK_ENABLED, false)
            binding.downloadQrSwitch.isChecked = prefs.getBoolean(Prefs.ONEDRIVE_DOWNLOAD_QR_ENABLED, false)
        } catch (_: Throwable) {
            Toast.makeText(this, R.string.credential_storage_failed, Toast.LENGTH_LONG).show()
            binding.authorizeButton.isEnabled = false
            binding.revokeButton.isEnabled = false
            binding.refreshIndexButton.isEnabled = false
        }
    }

    private fun saveAndAuthorize() {
        val clientId = binding.clientIdEdit.text.toString().trim()
        if (clientId.isEmpty()) {
            Toast.makeText(this, R.string.onedrive_client_id_required, Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val saved = OAuthAccounts.invalidate("onedrive") {
                com.androsaver.Prefs.get(this).edit()
                .putString(Prefs.ONEDRIVE_CLIENT_ID, clientId)
                .putString(Prefs.ONEDRIVE_FOLDER, binding.folderEdit.text.toString().trim())
                .commit()
            }
            if (!saved) throw IllegalStateException("Credential storage failed")
        } catch (_: Throwable) {
            Toast.makeText(this, R.string.credential_storage_failed, Toast.LENGTH_LONG).show()
            return
        }
        startActivity(Intent(this, OneDriveAuthActivity::class.java))
    }

    private fun saveFolder() {
        val folder = binding.folderEdit.text.toString().trim()
        try {
            val prefs = Prefs.get(this)
            if (prefs.getString(Prefs.ONEDRIVE_FOLDER, "") != folder) {
                prefs.edit().putString(Prefs.ONEDRIVE_FOLDER, folder).apply()
                updateIndexCount()
            }
        } catch (_: Throwable) {
            // Secure preferences report their own failure state.
        }
    }

    private fun savePreference(block: (android.content.SharedPreferences.Editor) -> Unit) {
        try {
            val edit = Prefs.get(this).edit()
            block(edit)
            edit.apply()
        } catch (_: Throwable) {
            // Secure preferences report their own failure state.
        }
    }

    private fun ensureAuthorizationScope() {
        try {
            val prefs = Prefs.get(this)
            if (prefs.getString(Prefs.ONEDRIVE_REFRESH_TOKEN, null).isNullOrEmpty()) return
            val required = OneDriveAuthManager.scopeFor(prefs.getBoolean(Prefs.ONEDRIVE_APP_LINK_ENABLED, false))
            val granted = prefs.getString(Prefs.ONEDRIVE_AUTH_SCOPE, null) ?: OneDriveAuthManager.READ_SCOPE
            if (granted != required) requireReauthentication()
        } catch (_: Throwable) {
            // Secure preferences report their own failure state.
        }
    }

    private fun requireReauthentication() {
        try {
            authManager.clearAuth()
        } catch (_: Throwable) {
            Toast.makeText(this, R.string.credential_storage_failed, Toast.LENGTH_LONG).show()
            return
        }
        updateAuthStatus()
        Toast.makeText(this, R.string.onedrive_reauth_required, Toast.LENGTH_LONG).show()
    }

    private fun revokeAuth() {
        try {
            authManager.clearAuth()
        } catch (_: Throwable) {
            Toast.makeText(this, R.string.credential_storage_failed, Toast.LENGTH_LONG).show()
            return
        }
        updateAuthStatus()
        updateIndexCount()
        Toast.makeText(this, R.string.auth_revoked, Toast.LENGTH_SHORT).show()
    }

    private fun updateAuthStatus() {
        val authorized = try { authManager.isAuthorized() } catch (_: Throwable) {
            binding.revokeButton.isEnabled = false
            binding.refreshIndexButton.isEnabled = false
            return
        }
        binding.authStatusText.text = if (authorized)
            getString(R.string.onedrive_authorized)
        else
            getString(R.string.onedrive_not_authorized)
        binding.revokeButton.isEnabled = authorized && !refreshing
        binding.refreshIndexButton.isEnabled = authorized && !refreshing
    }

    private fun updateIndexCount() {
        countJob?.cancel()
        binding.indexCountText.setText(R.string.onedrive_index_loading)
        countJob = lifecycleScope.launch {
            try {
                val count = source.getCachedImageCount()
                binding.indexCountText.text = if (count == null) {
                    getString(R.string.onedrive_index_unavailable)
                } else if (count.noNewPhotos) {
                    getString(R.string.onedrive_index_count_unchanged, count.count)
                } else {
                    getString(R.string.onedrive_index_count, count.count)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("OneDriveSetup", "Failed to read indexed photo count", e)
                binding.indexCountText.setText(R.string.onedrive_index_count_failed)
            }
        }
    }

    private fun refreshIndex() {
        saveFolder()
        refreshing = true
        binding.clientIdEdit.isEnabled = false
        binding.folderEdit.isEnabled = false
        binding.recursiveSwitch.isEnabled = false
        binding.appLinkSwitch.isEnabled = false
        binding.downloadQrSwitch.isEnabled = false
        binding.authorizeButton.isEnabled = false
        updateAuthStatus()
        binding.indexUpdateText.setText(R.string.onedrive_index_updating)
        lifecycleScope.launch {
            try {
                withTimeout(60_000L) { source.refreshIndex() }
                binding.indexUpdateText.setText(R.string.onedrive_index_updated)
            } catch (e: TimeoutCancellationException) {
                Log.e("OneDriveSetup", "OneDrive index update timed out", e)
                binding.indexUpdateText.setText(R.string.onedrive_index_update_failed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("OneDriveSetup", "Failed to update OneDrive index", e)
                binding.indexUpdateText.setText(R.string.onedrive_index_update_failed)
            } finally {
                refreshing = false
                binding.clientIdEdit.isEnabled = true
                binding.folderEdit.isEnabled = true
                binding.recursiveSwitch.isEnabled = true
                binding.appLinkSwitch.isEnabled = true
                binding.downloadQrSwitch.isEnabled = true
                binding.authorizeButton.isEnabled = true
                updateAuthStatus()
                updateIndexCount()
            }
        }
    }
}

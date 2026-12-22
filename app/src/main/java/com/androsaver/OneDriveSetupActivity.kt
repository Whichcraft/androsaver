package com.androsaver

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.androsaver.auth.OneDriveAuthManager
import com.androsaver.databinding.ActivityOneDriveSetupBinding

class OneDriveSetupActivity : AppCompatActivity() {

    private lateinit var binding: ActivityOneDriveSetupBinding
    private val authManager by lazy { OneDriveAuthManager(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityOneDriveSetupBinding.inflate(layoutInflater)
        setContentView(binding.root)

        loadSavedSettings()

        binding.folderEdit.setOnFocusChangeListener { _, hasFocus ->
            if (!hasFocus) saveFolder()
        }
        binding.recursiveSwitch.setOnCheckedChangeListener { _, checked ->
            Prefs.get(this).edit().putBoolean(Prefs.ONEDRIVE_RECURSIVE, checked).apply()
        }
        binding.authorizeButton.setOnClickListener { saveAndAuthorize() }
        binding.revokeButton.setOnClickListener { revokeAuth() }
    }

    override fun onResume() {
        super.onResume()
        updateAuthStatus()
    }

    override fun onPause() {
        saveFolder()
        super.onPause()
    }

    private fun loadSavedSettings() {
        val prefs = com.androsaver.Prefs.get(this)
        binding.clientIdEdit.setText(prefs.getString(Prefs.ONEDRIVE_CLIENT_ID, ""))
        binding.folderEdit.setText(prefs.getString(Prefs.ONEDRIVE_FOLDER, ""))
        binding.recursiveSwitch.isChecked = prefs.getBoolean(Prefs.ONEDRIVE_RECURSIVE, true)
    }

    private fun saveAndAuthorize() {
        val clientId = binding.clientIdEdit.text.toString().trim()
        if (clientId.isEmpty()) {
            Toast.makeText(this, R.string.onedrive_client_id_required, Toast.LENGTH_SHORT).show()
            return
        }
        com.androsaver.Prefs.get(this).edit()
            .putString(Prefs.ONEDRIVE_CLIENT_ID, clientId)
            .putString(Prefs.ONEDRIVE_FOLDER, binding.folderEdit.text.toString().trim())
            .apply()
        startActivity(Intent(this, OneDriveAuthActivity::class.java))
    }

    private fun saveFolder() {
        val folder = binding.folderEdit.text.toString().trim()
        val prefs = Prefs.get(this)
        if (prefs.getString(Prefs.ONEDRIVE_FOLDER, "") != folder) {
            prefs.edit().putString(Prefs.ONEDRIVE_FOLDER, folder).apply()
        }
    }

    private fun revokeAuth() {
        authManager.clearAuth()
        updateAuthStatus()
        Toast.makeText(this, R.string.auth_revoked, Toast.LENGTH_SHORT).show()
    }

    private fun updateAuthStatus() {
        val authorized = authManager.isAuthorized()
        binding.authStatusText.text = if (authorized)
            getString(R.string.onedrive_authorized)
        else
            getString(R.string.onedrive_not_authorized)
        binding.revokeButton.isEnabled = authorized
    }
}

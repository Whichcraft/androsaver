package com.androsaver

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.androsaver.databinding.ActivitySynologySetupBinding
import com.androsaver.source.SynologySource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

class SynologySetupActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySynologySetupBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySynologySetupBinding.inflate(layoutInflater)
        setContentView(binding.root)

        loadSavedSettings()

        binding.testConnectionButton.setOnClickListener { testConnection() }
        binding.saveButton.setOnClickListener { saveSettings() }
    }

    /** Copies of a replaced server, account or folder are not shown again. */
    override fun onStop() {
        super.onStop()
        SavedImageCleanup.request(this)
    }

    private fun loadSavedSettings() {
        try {
            val prefs = com.androsaver.Prefs.get(this)
            binding.hostEdit.setText(prefs.getString(Prefs.SYNOLOGY_HOST, ""))
            binding.portEdit.setText(prefs.getString(Prefs.SYNOLOGY_PORT, "5000"))
            binding.usernameEdit.setText(prefs.getString(Prefs.SYNOLOGY_USERNAME, ""))
            binding.passwordEdit.setText(prefs.getString(Prefs.SYNOLOGY_PASSWORD, ""))
            binding.folderEdit.setText(prefs.getString(Prefs.SYNOLOGY_FOLDER, ""))
            binding.recursiveSwitch.isChecked = prefs.getBoolean(Prefs.SYNOLOGY_RECURSIVE, false)
            binding.httpsSwitch.isChecked = prefs.getBoolean(Prefs.SYNOLOGY_USE_HTTPS, true)
            binding.allowInsecureSwitch.isChecked = prefs.getBoolean(Prefs.SYNOLOGY_ALLOW_INSECURE, false)
        } catch (_: Throwable) {
            Toast.makeText(this, R.string.credential_storage_failed, Toast.LENGTH_LONG).show()
            binding.saveButton.isEnabled = false
            binding.testConnectionButton.isEnabled = false
        }
    }

    private fun validatedPort(): String? {
        val raw = binding.portEdit.text.toString().trim().ifEmpty { "5000" }
        val n = raw.toIntOrNull()
        if (n == null || n < 1 || n > 65535) {
            Toast.makeText(this, R.string.invalid_port, Toast.LENGTH_SHORT).show()
            return null
        }
        return raw
    }

    /**
     * A device token obtained on this screen but not saved yet, with the
     * server and account it belongs to.
     */
    private var registeredDevice: Pair<String, String>? = null

    private fun accountKey(host: String, port: String, username: String) = "$host:$port/$username"

    /** The token DSM gave this device for [account], from this screen or from an earlier save. */
    private fun deviceIdFor(account: String): String? {
        registeredDevice?.let { (key, id) -> if (key == account) return id }
        val prefs = com.androsaver.Prefs.get(this)
        val saved = accountKey(prefs.getString(Prefs.SYNOLOGY_HOST, "").orEmpty(),
            prefs.getString(Prefs.SYNOLOGY_PORT, "5000") ?: "5000", prefs.getString(Prefs.SYNOLOGY_USERNAME, "").orEmpty())
        return if (saved == account) prefs.getString(Prefs.SYNOLOGY_DEVICE_ID, null) else null
    }

    /**
     * Uses an entered 2-step code: it is valid once, so the field is emptied
     * and the device token DSM answers with is kept for the save.
     */
    private suspend fun registerDeviceIfCodeEntered(config: SynologySource.ConnectionConfig, account: String) {
        val code = binding.otpEdit.text.toString().trim()
        if (code.isEmpty()) return
        binding.otpEdit.setText("")
        val id = withTimeout(60_000L) { SynologySource(this@SynologySetupActivity).registerDevice(config, code) }
        registeredDevice = account to id
        Toast.makeText(this, R.string.synology_device_registered, Toast.LENGTH_LONG).show()
    }

    private fun currentConfig(port: String): SynologySource.ConnectionConfig? {
        val host = SourceSetupValidation.host(binding.hostEdit.text.toString()) ?: return null
        return SynologySource.ConnectionConfig(
        host = host,
        port = port,
        username = binding.usernameEdit.text.toString().trim(),
        password = binding.passwordEdit.text.toString(),
        useHttps = binding.httpsSwitch.isChecked,
        allowInsecure = binding.allowInsecureSwitch.isChecked,
        folder = binding.folderEdit.text.toString(),
        recursive = binding.recursiveSwitch.isChecked
        )
    }

    private fun saveSettings() {
        if (!validateRequired()) return
        val port = validatedPort() ?: return
        if (binding.otpEdit.text.toString().isNotBlank()) {
            // The code has to be used before it can be saved as a device token.
            val config = currentConfig(port) ?: return
            binding.saveButton.isEnabled = false
            binding.testStatus.visibility = View.VISIBLE
            binding.testStatus.text = getString(R.string.testing_connection)
            lifecycleScope.launch {
                try {
                    registerDeviceIfCodeEntered(config, accountKey(config.host, config.port, config.username))
                    binding.testStatus.visibility = View.GONE
                    storeSettings(port)
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    binding.testStatus.text = getString(R.string.connection_failed, e.message ?: "Unknown error")
                } finally {
                    binding.saveButton.isEnabled = true
                }
            }
            return
        }
        storeSettings(port)
    }

    private fun storeSettings(port: String) {
        // No default folder: shared folder names differ from NAS to NAS.
        val folder = SynologySource.folderPath(binding.folderEdit.text.toString())
        if (folder.isEmpty()) {
            Toast.makeText(this, R.string.synology_folder_required, Toast.LENGTH_LONG).show()
            return
        }
        val host = SourceSetupValidation.host(binding.hostEdit.text.toString()) ?: return
        // A token belongs to one account on one NAS; with another it is dropped.
        val deviceId = try { deviceIdFor(accountKey(host, port, binding.usernameEdit.text.toString().trim())) } catch (_: Throwable) { null }
        try { com.androsaver.Prefs.get(this).edit()
            .apply { if (deviceId != null) putString(Prefs.SYNOLOGY_DEVICE_ID, deviceId) else remove(Prefs.SYNOLOGY_DEVICE_ID) }
            .putString(Prefs.SYNOLOGY_HOST, host)
            .putString(Prefs.SYNOLOGY_PORT, port)
            .putString(Prefs.SYNOLOGY_USERNAME, binding.usernameEdit.text.toString().trim())
            .putString(Prefs.SYNOLOGY_PASSWORD, binding.passwordEdit.text.toString())
            .putString(Prefs.SYNOLOGY_FOLDER, folder)
            .putBoolean(Prefs.SYNOLOGY_RECURSIVE, binding.recursiveSwitch.isChecked)
            .putBoolean(Prefs.SYNOLOGY_USE_HTTPS, binding.httpsSwitch.isChecked)
            .putBoolean(Prefs.SYNOLOGY_ALLOW_INSECURE, binding.allowInsecureSwitch.isChecked)
            .apply {
                if (Prefs.get(this@SynologySetupActivity).getString(Prefs.SYNOLOGY_PASSWORD, null) != binding.passwordEdit.text.toString()) {
                    com.androsaver.source.SourceIdentity.rotate(this, "synology")
                }
            }
            .commit().also { if (!it) error("Credential storage failed") }
        } catch (_: Throwable) {
            Toast.makeText(this, R.string.credential_storage_failed, Toast.LENGTH_LONG).show()
            return
        }
        Toast.makeText(this, R.string.settings_saved, Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun testConnection() {
        if (!validateRequired()) return
        val port = validatedPort() ?: return
        val entered = currentConfig(port) ?: return
        val account = accountKey(entered.host, entered.port, entered.username)

        binding.testConnectionButton.isEnabled = false
        binding.testStatus.visibility = View.VISIBLE
        binding.testStatus.text = getString(R.string.testing_connection)

        lifecycleScope.launch {
            try {
                registerDeviceIfCodeEntered(entered, account)
                val config = entered.copy(deviceId = deviceIdFor(account))
                val photos = withTimeout(60_000L) { SynologySource(this@SynologySetupActivity).probeConnection(config) }
                binding.testStatus.text = getString(R.string.connection_transport_success, getString(
                    if (!config.useHttps) R.string.connection_http
                    else if (config.allowInsecure) R.string.connection_https_unverified
                    else R.string.connection_https_verified)) + "\n" + when {
                        photos == null -> getString(R.string.connection_folder_not_checked)
                        photos == 0 -> getString(R.string.connection_no_photos)
                        else -> getString(R.string.connection_photos_found, if (photos >= 2000) "2000+" else photos.toString())
                    }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                binding.testStatus.text = getString(R.string.connection_failed, e.message ?: "Unknown error")
            } finally {
                binding.testConnectionButton.isEnabled = true
            }
        }
    }

    private fun validateRequired(): Boolean {
        if (SourceSetupValidation.host(binding.hostEdit.text.toString()) == null ||
            !SourceSetupValidation.required(binding.usernameEdit.text.toString().trim(), binding.passwordEdit.text.toString())) {
            Toast.makeText(this, "Enter a valid host, username, and password.", Toast.LENGTH_SHORT).show()
            return false
        }
        return true
    }
}

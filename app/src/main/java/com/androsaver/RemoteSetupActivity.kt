package com.androsaver

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import com.androsaver.auth.OAuthAccounts
import com.androsaver.databinding.ActivityRemoteSetupBinding
import com.androsaver.source.SourceIdentity
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface

/**
 * "Set up from another device": shows an address and a PIN, and serves the
 * source forms to a browser in the home network for as long as this screen
 * is open, at most [OPEN_MS]. See [RemoteSetupServer] for the safeguards.
 */
class RemoteSetupActivity : AppCompatActivity() {
    private lateinit var binding: ActivityRemoteSetupBinding
    private val handler = Handler(Looper.getMainLooper())
    private var server: RemoteSetupServer? = null
    private val expire = Runnable { stopServer(getString(R.string.remote_setup_expired)) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRemoteSetupBinding.inflate(layoutInflater)
        setContentView(binding.root)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun onStart() {
        super.onStart()
        startServer()
    }

    /** The page is reachable only while this screen is in front. */
    override fun onStop() {
        stopServer(null)
        // Copies of a replaced server, account or folder are not shown again.
        SavedImageCleanup.request(this)
        super.onStop()
    }

    private fun startServer() {
        if (server != null) return
        val address = localAddress()
        if (address == null) {
            showClosed(getString(R.string.remote_setup_no_network))
            return
        }
        val pin = RemoteSetupServer.randomPin()
        val app = applicationContext
        val started = try {
            RemoteSetupServer(
                address, pin,
                state = {
                    val prefs = Prefs.get(app)
                    object : RemoteSetup.State {
                        override fun text(key: String) = prefs.getString(key, null)
                        override fun switch(key: String, default: Boolean) = prefs.getBoolean(key, default)
                    }
                },
                save = { source, changes -> store(source, changes) },
                onSaved = { source -> runOnUiThread { binding.statusText.text = getString(R.string.remote_setup_saved, source.title) } },
                onLocked = { runOnUiThread { stopServer(getString(R.string.remote_setup_locked)) } }
            ).also { it.start() }
        } catch (_: Exception) {
            showClosed(getString(R.string.remote_setup_no_network))
            return
        }
        server = started
        binding.codeContainer.visibility = View.VISIBLE
        binding.urlText.text = started.url
        binding.pinText.text = pin
        binding.statusText.text = getString(R.string.remote_setup_waiting)
        try {
            binding.qrImage.setImageBitmap(PhotoShare.qrBitmap(started.url, 480))
            binding.qrImage.visibility = View.VISIBLE
        } catch (_: Throwable) {
            // The address is on screen as text as well.
            binding.qrImage.visibility = View.GONE
        }
        handler.postDelayed(expire, OPEN_MS)
    }

    private fun stopServer(message: String?) {
        handler.removeCallbacks(expire)
        server?.close()
        server = null
        if (message != null) showClosed(message)
    }

    private fun showClosed(message: String) {
        binding.codeContainer.visibility = View.GONE
        binding.statusText.text = message
    }

    /** Runs on the server thread. Mirrors what the setup screens do when they save. */
    private fun store(source: RemoteSetup.Source, changes: RemoteSetup.Changes): Boolean = try {
        val prefs = Prefs.get(applicationContext)
        fun changed(key: String, default: String? = null) =
            changes.strings[key]?.let { it != prefs.getString(key, default) } == true
        val write = {
            val edit = prefs.edit()
            changes.strings.forEach { (key, value) -> edit.putString(key, value) }
            changes.switches.forEach { (key, value) -> edit.putBoolean(key, value) }
            when (source.id) {
                // New credentials mean another account: its offline copies get a new scope.
                "immich" -> if (changed(Prefs.IMMICH_API_KEY)) SourceIdentity.rotate(edit, "immich")
                "nextcloud" -> if (changed(Prefs.NEXTCLOUD_PASSWORD)) SourceIdentity.rotate(edit, "nextcloud")
                "synology" -> {
                    if (changed(Prefs.SYNOLOGY_PASSWORD)) SourceIdentity.rotate(edit, "synology")
                    // A 2-step device token belongs to one account on one NAS.
                    if (changed(Prefs.SYNOLOGY_HOST) || changed(Prefs.SYNOLOGY_PORT, "5000") ||
                        changed(Prefs.SYNOLOGY_USERNAME)) edit.remove(Prefs.SYNOLOGY_DEVICE_ID)
                }
            }
            edit.commit()
        }
        when (source.id) {
            // A sign-in that is under way with the old client must not be published.
            "google", "onedrive", "dropbox" -> OAuthAccounts.invalidate(source.id, write)
            else -> write()
        }
    } catch (_: Throwable) {
        false
    }

    /** The address of this device in the home network: IPv4, private range, interface up. */
    private fun localAddress(): InetAddress? = try {
        NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList() }
            .firstOrNull { it is Inet4Address && it.isSiteLocalAddress }
    } catch (_: Exception) {
        null
    }

    private companion object {
        const val OPEN_MS = 10L * 60 * 1000
    }
}

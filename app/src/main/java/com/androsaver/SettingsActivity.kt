package com.androsaver

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.text.method.LinkMovementMethod
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Button
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.core.content.ContextCompat
import androidx.core.text.HtmlCompat
import androidx.lifecycle.lifecycleScope
import androidx.preference.EditTextPreference
import androidx.preference.ListPreference
import androidx.preference.MultiSelectListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SwitchPreferenceCompat
import com.androsaver.auth.DropboxAuthManager
import com.androsaver.source.ImageItem
import com.androsaver.source.ImageSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Job

private fun configuredImageSources(context: android.content.Context): List<ImageSource> {
    return com.androsaver.source.ImageSourceRegistry.configured(context)
}

private suspend fun copyImageItemToPrivateStorage(
    context: android.content.Context,
    image: ImageItem
): String? {
    return StaticImageStore.copyItem(context, image)
}

class SettingsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        lifecycleScope.launch(Dispatchers.IO) {
            ProcessExitDiagnostics.collect(applicationContext)
            try { ImageCachePolicy.purgeLegacyDiskCache(applicationContext) }
            catch (error: kotlinx.coroutines.CancellationException) { throw error }
            catch (_: Exception) { }
        }
        try {
            PrefetchScheduler.schedule(this)
        } catch (e: Throwable) {
            if (BuildConfig.DEBUG_LOGGING) android.util.Log.e("SettingsActivity", "Prefetch scheduler failed", e)
        }
        if (savedInstanceState == null) {
            try {
                supportFragmentManager.beginTransaction()
                    .replace(R.id.settings_container, SettingsFragment())
                    .commitNow()
            } catch (e: Throwable) {
                if (BuildConfig.DEBUG_LOGGING) android.util.Log.e("SettingsActivity", "Failed to start settings fragment", e)
                supportFragmentManager.beginTransaction()
                    .replace(R.id.settings_container, StartupErrorFragment.newInstance("Settings failed to start", e))
                    .commitNowAllowingStateLoss()
            }
        }
    }

    // ── Main settings screen ──────────────────────────────────────────────────

    class StartupErrorFragment : Fragment() {
        override fun onCreateView(
            inflater: LayoutInflater,
            container: ViewGroup?,
            savedInstanceState: Bundle?
        ): View {
            val title = requireArguments().getString(ARG_TITLE).orEmpty()
            val details = requireArguments().getString(ARG_DETAILS).orEmpty()
            return TextView(requireContext()).apply {
                text = buildString {
                    append(title.ifBlank { "Settings failed to load" })
                    if (details.isNotBlank()) {
                        append("\n\n")
                        append(details)
                    }
                }
                setTextIsSelectable(true)
                setPadding(48, 48, 48, 48)
            }
        }

        companion object {
            private const val ARG_TITLE = "title"
            private const val ARG_DETAILS = "details"

            fun newInstance(title: String, throwable: Throwable): StartupErrorFragment {
                return StartupErrorFragment().apply {
                    arguments = Bundle().apply {
                        putString(ARG_TITLE, title)
                        putString(ARG_DETAILS, buildString {
                            append(throwable::class.java.name)
                            throwable.message?.takeIf { it.isNotBlank() }?.let {
                                append(": ")
                                append(it)
                            }
                            append("\n\n")
                            append(android.util.Log.getStackTraceString(throwable))
                        })
                    }
                }
            }
        }
    }

    class SettingsFragment : PreferenceFragmentCompat() {

        private var pendingUpdate: UpdateInfo? = null
        private var updateJob: kotlinx.coroutines.Job? = null
        private var staticPickerOpen = false
        private var locationDataDownloading = false

        private val staticImagePicker = registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->
            staticPickerOpen = false
            if (result.resultCode != android.app.Activity.RESULT_OK) return@registerForActivityResult
            val uri = result.data?.data ?: return@registerForActivityResult
            try {
                val flags = result.data?.flags?.and(
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                ) ?: Intent.FLAG_GRANT_READ_URI_PERMISSION
                requireContext().contentResolver.takePersistableUriPermission(uri, flags)
            } catch (_: SecurityException) {
                // Some providers do not offer persistable permissions; the URI can
                // still be used for the current session.
            }
            val appContext = requireContext().applicationContext
            viewLifecycleOwner.lifecycleScope.launch {
                try {
                    val localPath = withContext(Dispatchers.IO) {
                        StaticImageStore.copyUri(appContext, uri)
                    }
                    if (localPath == null) {
                        android.widget.Toast.makeText(
                            appContext, R.string.static_image_copy_failed, android.widget.Toast.LENGTH_LONG
                        ).show()
                        return@launch
                    }
                    updateStaticImageSummary()
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    android.widget.Toast.makeText(
                        appContext, R.string.static_image_copy_failed, android.widget.Toast.LENGTH_LONG
                    ).show()
                }
            }
        }

        private val audioPermissionLauncher = registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            updateAudioPermissionSummary()
            if (!granted) android.widget.Toast.makeText(
                requireContext(), R.string.audio_permission_denied, android.widget.Toast.LENGTH_LONG
            ).show()
        }

        private val photoLocationPermissionLauncher = registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            updatePhotoLocationPermission()
            if (!granted) android.widget.Toast.makeText(
                requireContext(), R.string.photo_location_permission_denied, android.widget.Toast.LENGTH_LONG
            ).show()
        }

        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            try {
                preferenceManager.preferenceDataStore = SecurePreferenceDataStore(requireContext())
                setPreferencesFromResource(R.xml.screensaver_preferences, rootKey)

                val prefs = Prefs.get(requireContext())
                val availableEffects = resources.getStringArray(R.array.viz_effect_values).toSet()
                val selectedEffects = com.androsaver.visualizer.VisualizerSelection.enabled(
                    prefs.getStringSet(Prefs.VIZ_ENABLED_MODES, null), prefs.getStringSet(Prefs.VIZ_KNOWN_MODES, null), availableEffects)
                prefs.edit().putStringSet(Prefs.VIZ_ENABLED_MODES, selectedEffects)
                    .putStringSet(Prefs.VIZ_KNOWN_MODES, availableEffects).apply()
                findPreference<MultiSelectListPreference>(Prefs.VIZ_ENABLED_MODES)?.values = selectedEffects
                // Shows a level converted from the former five-step setting, or 5.
                findPreference<ListPreference>(Prefs.VISUALIZER_INTENSITY_LEVEL)?.value =
                    Prefs.intensityLevel(prefs).toString()
                val currentMode = prefs.getString(Prefs.SCREENSAVER_MODE, Prefs.MODE_SLIDESHOW) ?: Prefs.MODE_SLIDESHOW
                updateModeVisibility(currentMode)
                cleanupLegacyStaticImageUrl()
                updateStaticImageSummary()

                findPreference<Preference>(Prefs.STATIC_IMAGE_URI)?.setOnPreferenceClickListener {
                    if (staticPickerOpen) return@setOnPreferenceClickListener true
                    staticPickerOpen = true
                    staticImagePicker.launch(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "image/*"
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
                    })
                    true
                }

                findPreference<ListPreference>(Prefs.SCREENSAVER_MODE)?.setOnPreferenceChangeListener { _, newValue ->
                    updateModeVisibility(newValue as String)
                    true
                }

                findPreference<Preference>("visualizer_audio_access")?.setOnPreferenceClickListener {
                    val requested = prefs.getBoolean("audio_permission_requested", false)
                    if (hasAudioPermission() || (requested && !shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO))) {
                        startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:${requireContext().packageName}")))
                    } else {
                        prefs.edit().putBoolean("audio_permission_requested", true).apply()
                        audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                    true
                }
                updateAudioPermissionSummary()

                findPreference<MultiSelectListPreference>(Prefs.VIZ_ENABLED_MODES)?.setOnPreferenceChangeListener { _, newValue ->
                    val selected = newValue as? Set<*> ?: emptySet<Any>()
                    if (selected.isEmpty()) {
                        Toast.makeText(requireContext(), "Select at least one visual effect.", Toast.LENGTH_SHORT).show()
                        false
                    } else true
                }

                configureWeatherPreference(Prefs.WEATHER_CITY)
                configureWeatherPreference(Prefs.WEATHER_API_KEY)
                configureColorPickerPreference(Prefs.STATIC_BACKGROUND_COLOR)
                configureColorPickerPreference(Prefs.SLIDESHOW_BACKGROUND_COLOR)
                configureBackgroundMode(Prefs.STATIC_BACKGROUND_MODE, Prefs.STATIC_BACKGROUND_COLOR)
                configureBackgroundMode(Prefs.SLIDESHOW_BACKGROUND_MODE, Prefs.SLIDESHOW_BACKGROUND_COLOR)
                findPreference<SwitchPreferenceCompat>(Prefs.WEATHER_ENABLED)
                    ?.setOnPreferenceChangeListener { _, newValue ->
                        updateWeatherSummary(enabled = newValue as Boolean)
                        true
                    }
                findPreference<SwitchPreferenceCompat>(Prefs.SHOW_PHOTO_DETAILS)
                    ?.setOnPreferenceChangeListener { _, newValue ->
                        val enabled = newValue as Boolean
                        updatePhotoLocationPermission(enabled)
                        if (enabled) requestPhotoLocationPermission()
                        true
                    }
                updateWeatherSummary()
                updatePhotoLocationPermission()
                if (BuildConfig.PLAY_STORE) findPreference<Preference>("about_app")?.isVisible = false
                // The performance box exists only in dev builds.
                findPreference<Preference>(Prefs.SHOW_PERFORMANCE_OVERLAY)?.isVisible = BuildConfig.DEBUG_LOGGING

            } catch (e: Throwable) {
                if (BuildConfig.DEBUG_LOGGING) android.util.Log.e("SettingsActivity", "Settings fragment failed to load", e)
                preferenceScreen = preferenceManager.createPreferenceScreen(requireContext()).apply {
                    addPreference(Preference(requireContext()).apply {
                        title = "Settings failed to load"
                        summary = e::class.java.name + ": " + (e.message ?: "see stack trace above")
                        isSelectable = false
                    })
                }
            }
        }

        override fun onResume() {
            super.onResume()
            try {
                updateSourcesSummary()
                updateStaticImageSummary()
                updateWeatherSummary()
                updateAboutVersion()
                updateAudioPermissionSummary()
                updatePhotoLocationPermission()
                checkForUpdates()
            } catch (e: Throwable) {
                if (BuildConfig.DEBUG_LOGGING) android.util.Log.e("SettingsActivity", "Settings fragment resume failed", e)
            }
        }

        override fun onPreferenceTreeClick(preference: Preference): Boolean {
            return when (preference.key) {
                "photo_location_permission" -> {
                    if (Prefs.get(requireContext()).getBoolean(Prefs.SHOW_PHOTO_DETAILS, false)) {
                        requestPhotoLocationPermission()
                    }
                    true
                }
                "photo_location_data" -> {
                    if (locationDataDownloading) return true
                    val context = requireContext()
                    if (PhotoLocationData.isInstalled(context)) {
                        showPhotoLocationAttribution()
                        return true
                    }
                    val appContext = context.applicationContext
                    locationDataDownloading = true
                    updatePhotoLocationData()
                    viewLifecycleOwner.lifecycleScope.launch {
                        var failure: Exception? = null
                        try {
                            PhotoLocationData.download(appContext)
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            locationDataDownloading = false
                            throw e
                        } catch (e: Exception) {
                            failure = e
                        }
                        locationDataDownloading = false
                        if (!isAdded) return@launch
                        updatePhotoLocationData()
                        val error = failure
                        if (error != null) {
                            if (BuildConfig.DEBUG_LOGGING) {
                                android.util.Log.e("SettingsActivity", "Location data download failed", error)
                            }
                            android.widget.Toast.makeText(
                                appContext, R.string.photo_location_data_failed, android.widget.Toast.LENGTH_LONG
                            ).show()
                        } else {
                            android.widget.Toast.makeText(
                                appContext, R.string.photo_location_data_downloaded, android.widget.Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                    true
                }
                "preview_screensaver" -> {
                    startActivity(Intent(requireContext(), PreviewActivity::class.java))
                    true
                }
                "image_sources" -> {
                    parentFragmentManager.beginTransaction()
                        .replace(R.id.settings_container, SourcesFragment())
                        .addToBackStack(null)
                        .commit()
                    true
                }
                "static_image_source_browser" -> {
                    parentFragmentManager.beginTransaction()
                        .replace(R.id.settings_container, StaticImageBrowserFragment())
                        .addToBackStack(null)
                        .commit()
                    true
                }
                "source_status" -> { showSourceStatus(); true }
                "saved_diagnostics" -> { showDiagnostics(); true }
                "saved_images" -> { showSavedImages(); true }
                "report_problem" -> { showProblemReportCode(); true }
                "reset_credentials" -> { confirmCredentialReset(); true }
                "about_app" -> {
                    if (updateJob?.isActive == true) return true
                    val update = pendingUpdate
                    if (update != null) {
                        findPreference<Preference>("about_app")?.summary = getString(R.string.update_downloading)
                        val appContext = requireContext().applicationContext
                        updateJob = viewLifecycleOwner.lifecycleScope.launch {
                            try {
                                UpdateInstaller.downloadAndInstall(appContext, update)
                            } catch (e: Exception) {
                                if (e is kotlinx.coroutines.CancellationException) throw e
                                if (BuildConfig.DEBUG_LOGGING) android.util.Log.e("SettingsActivity", "Update failed", e)
                                if (isAdded) {
                                    val message = if (e is UpdateStagingFullException) R.string.update_storage_full else R.string.update_failed_toast
                                    findPreference<Preference>("about_app")?.summary =
                                        getString(if (e is UpdateStagingFullException) R.string.update_storage_full else R.string.update_failed)
                                    android.widget.Toast.makeText(appContext, message, android.widget.Toast.LENGTH_LONG).show()
                                }
                                pendingUpdate = null
                            }
                        }
                    } else {
                        findPreference<Preference>("about_app")?.summary = getString(R.string.update_checking)
                        updateJob = viewLifecycleOwner.lifecycleScope.launch {
                            val update = UpdateChecker.checkForUpdate()
                            if (update != null) {
                                pendingUpdate = update
                                findPreference<Preference>("about_app")?.summary =
                                    getString(R.string.update_available, update.versionName)
                            } else {
                                updateAboutVersion()
                            }
                        }
                    }
                    true
                }
                else -> super.onPreferenceTreeClick(preference)
            }
        }

        private fun showSourceStatus() {
            val app = requireContext().applicationContext
            viewLifecycleOwner.lifecycleScope.launch {
                // Reading the sources needs the credential store, which can fail.
                val report = try { withContext(Dispatchers.IO) { SourceHealthStore.report(app) } }
                    catch (error: kotlinx.coroutines.CancellationException) { throw error }
                    catch (_: Exception) {
                        Toast.makeText(app, R.string.credential_storage_failed, Toast.LENGTH_LONG).show()
                        return@launch
                    }
                if (!isAdded) return@launch
                AlertDialog.Builder(requireContext()).setTitle(R.string.source_status).setMessage(report)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.retry_sources) { _, _ ->
                        val progress = AlertDialog.Builder(requireContext()).setMessage(R.string.checking_sources).setCancelable(false).create()
                        progress.show()
                        viewLifecycleOwner.lifecycleScope.launch {
                            try { SourceHealthStore.checkNow(app) }
                            catch (error: kotlinx.coroutines.CancellationException) { throw error }
                            catch (_: Exception) { Toast.makeText(app, R.string.source_check_failed, Toast.LENGTH_LONG).show() }
                            finally { progress.dismiss() }
                            if (isAdded) showSourceStatus()
                        }
                    }.show().findViewById<TextView>(android.R.id.message)?.setTextIsSelectable(true)
            }
        }

        private fun showDiagnostics() {
            val app = requireContext().applicationContext
            viewLifecycleOwner.lifecycleScope.launch {
                val file = java.io.File(app.noBackupFilesDir, "screensaver-postmortem.txt")
                val loaded = withContext(Dispatchers.IO) {
                    try { Result.success(ScreensaverPostmortem.readReports(file)) }
                    catch (error: kotlinx.coroutines.CancellationException) { throw error }
                    catch (error: Exception) { Result.failure<String?>(error) }
                }
                val report = loaded.getOrNull()
                if (!isAdded) return@launch
                val dialog = AlertDialog.Builder(requireContext())
                    .setTitle(R.string.saved_diagnostics)
                    .setMessage(if (loaded.isFailure) getString(R.string.diagnostics_read_failed) else report ?: getString(R.string.no_saved_diagnostics))
                    .setNegativeButton(android.R.string.cancel, null)
                if (report != null) {
                    dialog.setNeutralButton(R.string.copy_diagnostics) { _, _ ->
                        val clipboard = app.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("AndroSaver diagnostics", report))
                        Toast.makeText(app, R.string.diagnostics_copied, Toast.LENGTH_SHORT).show()
                    }
                    dialog.setPositiveButton(R.string.clear_diagnostics) { _, _ ->
                        viewLifecycleOwner.lifecycleScope.launch {
                            val cleared = withContext(Dispatchers.IO) { ScreensaverPostmortem.clearReports(file) }
                            Toast.makeText(app, if (cleared) R.string.diagnostics_cleared else R.string.diagnostics_clear_failed, Toast.LENGTH_LONG).show()
                        }
                    }
                }
                dialog.show().findViewById<TextView>(android.R.id.message)?.setTextIsSelectable(true)
            }
        }

        private fun showSavedImages() {
            val app = requireContext().applicationContext
            viewLifecycleOwner.lifecycleScope.launch {
                val cache = ImageCache(app)
                val usage = cache.sourceUsage().sortedBy { it.provider }
                if (!isAdded) return@launch
                if (usage.isEmpty()) {
                    AlertDialog.Builder(requireContext()).setTitle(R.string.saved_images)
                        .setMessage(R.string.no_saved_images).setPositiveButton(android.R.string.ok, null).show()
                    return@launch
                }
                val labels = usage.map { entry ->
                    val name = com.androsaver.source.SourceIdentity.providers[entry.provider] ?: getString(R.string.legacy_saved_images)
                    getString(R.string.source_cache_usage, name, entry.count, entry.bytes / (1024 * 1024))
                }.toTypedArray()
                AlertDialog.Builder(requireContext()).setTitle(R.string.saved_images)
                    .setItems(labels) { _, index ->
                        AlertDialog.Builder(requireContext()).setTitle(R.string.clear_saved_source)
                            .setMessage(getString(R.string.clear_saved_source_summary, labels[index]))
                            .setNegativeButton(android.R.string.cancel, null)
                            .setPositiveButton(R.string.clear_saved_source) { _, _ ->
                                viewLifecycleOwner.lifecycleScope.launch {
                                    val progress = AlertDialog.Builder(requireContext()).setMessage(R.string.clearing_saved_images)
                                        .setCancelable(false).create()
                                    progress.show()
                                    val message = try {
                                        if (cache.clearSource(usage[index].provider)) {
                                            com.bumptech.glide.Glide.get(app).clearMemory()
                                            R.string.saved_source_cleared
                                        } else R.string.saved_source_in_use
                                    } catch (error: kotlinx.coroutines.CancellationException) { throw error }
                                    catch (_: Exception) { R.string.saved_source_clear_failed }
                                    finally { progress.dismiss() }
                                    Toast.makeText(app, message, Toast.LENGTH_LONG).show()
                                }
                            }.show()
                    }.setNegativeButton(android.R.string.cancel, null).show()
            }
        }

        /**
         * A QR code for a pre-filled GitHub issue form. The app transmits
         * nothing; the phone that scans the code opens the form.
         */
        private fun showProblemReportCode() {
            val app = requireContext().applicationContext
            viewLifecycleOwner.lifecycleScope.launch {
                val bitmap = try {
                    withContext(Dispatchers.IO) {
                        val report = try {
                            IssueReport.digest(
                                ScreensaverPostmortem.reports(java.io.File(app.noBackupFilesDir, "screensaver-postmortem.txt"))
                                    .map { it.text to it.savedAt },
                                System.currentTimeMillis())
                        } catch (_: Exception) { null }
                        val channel = if (BuildConfig.IS_DEV) Prefs.UPDATE_CHANNEL_DEV else Prefs.UPDATE_CHANNEL_STABLE
                        val url = IssueReport.url(
                            "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) $channel",
                            "${Build.MANUFACTURER} ${Build.MODEL}",
                            "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})", report)
                        PhotoShare.qrBitmap(url, 720)
                    }
                } catch (error: kotlinx.coroutines.CancellationException) { throw error }
                catch (_: Throwable) { null }
                if (!isAdded) return@launch
                if (bitmap == null) {
                    Toast.makeText(app, R.string.report_problem_failed, Toast.LENGTH_LONG).show()
                    return@launch
                }
                val padding = (16 * resources.displayMetrics.density).toInt()
                val content = android.widget.LinearLayout(requireContext()).apply {
                    orientation = android.widget.LinearLayout.VERTICAL
                    gravity = android.view.Gravity.CENTER_HORIZONTAL
                    setPadding(padding, padding, padding, 0)
                    addView(android.widget.ImageView(requireContext()).apply {
                        setImageBitmap(bitmap)
                        setBackgroundColor(android.graphics.Color.WHITE)
                        adjustViewBounds = true
                        contentDescription = getString(R.string.report_problem)
                    }, android.widget.LinearLayout.LayoutParams((280 * resources.displayMetrics.density).toInt(),
                        (280 * resources.displayMetrics.density).toInt()))
                    addView(TextView(requireContext()).apply {
                        setText(R.string.report_problem_explanation)
                        setPadding(0, padding, 0, 0)
                    })
                }
                AlertDialog.Builder(requireContext()).setTitle(R.string.report_problem)
                    .setView(content).setPositiveButton(android.R.string.ok, null).show()
            }
        }

        private fun confirmCredentialReset() {
            AlertDialog.Builder(requireContext()).setTitle(R.string.reset_credentials)
                .setMessage(R.string.reset_credentials_confirm)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.reset_credentials_action) { _, _ ->
                    val app = requireContext().applicationContext
                    viewLifecycleOwner.lifecycleScope.launch {
                        val done = try {
                            withContext(Dispatchers.IO) { SecurePreferences.resetCredentials(app) }
                        } catch (error: kotlinx.coroutines.CancellationException) { throw error }
                        catch (_: Throwable) { false }
                        if (done) { SourceRefreshSignals.request(); SavedImageCleanup.request(app) }
                        Toast.makeText(app, if (done) R.string.reset_credentials_done else R.string.reset_credentials_failed,
                            Toast.LENGTH_LONG).show()
                        if (isAdded) try { updateSourcesSummary() } catch (_: Throwable) { }
                    }
                }.show()
        }

        private fun configureWeatherPreference(key: String) {
            findPreference<EditTextPreference>(key)?.apply {
                setOnBindEditTextListener { editText ->
                    editText.inputType = InputType.TYPE_CLASS_TEXT
                    editText.imeOptions = EditorInfo.IME_ACTION_DONE
                    editText.maxLines = 1
                }
                // The new value is stored only after this listener returns, so
                // the summary is refreshed afterwards.
                setOnPreferenceChangeListener { _, _ ->
                    this@SettingsFragment.view?.post { if (this@SettingsFragment.isAdded) updateWeatherSummary() }
                    true
                }
            }
        }

        private fun configureColorPickerPreference(key: String) {
            findPreference<Preference>(key)?.apply {
                updateColorPreferenceSummary(this, key)
                setOnPreferenceClickListener {
                    showColorPicker(key)
                    true
                }
            }
        }

        private fun configureBackgroundMode(modeKey: String, colorKey: String) {
            val modePreference = findPreference<ListPreference>(modeKey) ?: return
            val colorPreference = findPreference<Preference>(colorKey)
            fun updateVisibility(value: String?) {
                colorPreference?.isVisible = value != ImageBackground.AUTO
            }
            updateVisibility(Prefs.get(requireContext()).getString(modeKey, ImageBackground.AUTO))
            modePreference.setOnPreferenceChangeListener { _, newValue ->
                updateVisibility(newValue as? String)
                true
            }
        }

        private fun updateColorPreferenceSummary(preference: Preference, key: String) {
            val color = Prefs.get(requireContext()).getString(key, "#000000") ?: "#000000"
            preference.summary = "Selected color $color"
        }

        private fun showColorPicker(key: String) {
            val prefs = Prefs.get(requireContext())
            val initial = try {
                Color.parseColor(prefs.getString(key, "#000000") ?: "#000000")
            } catch (_: IllegalArgumentException) {
                Color.BLACK
            }
            val content = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(48, 8, 48, 0)
            }
            val preview = View(requireContext()).apply {
                setBackgroundColor(initial)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    72
                ).apply { bottomMargin = 16 }
            }
            content.addView(preview)
            val channels = arrayOf(
                "Red" to Color.red(initial),
                "Green" to Color.green(initial),
                "Blue" to Color.blue(initial)
            )
            val values = IntArray(3) { channels[it].second }
            channels.forEachIndexed { index, (label, value) ->
                content.addView(TextView(requireContext()).apply { text = label })
                content.addView(SeekBar(requireContext()).apply {
                    max = 255
                    progress = value
                    setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                        override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                            values[index] = progress
                            preview.setBackgroundColor(Color.rgb(values[0], values[1], values[2]))
                        }
                        override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                        override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
                    })
                })
            }
            AlertDialog.Builder(requireContext())
                .setTitle("Choose manual background color")
                .setView(content)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok) { _, _ ->
                    val value = "#%02X%02X%02X".format(values[0], values[1], values[2])
                    prefs.edit().putString(key, value).apply()
                    findPreference<Preference>(key)?.let { updateColorPreferenceSummary(it, key) }
                }
                .show()
        }

        private fun updateWeatherSummary(enabled: Boolean? = null) {
            val prefs = Prefs.get(requireContext())
            val isOn  = enabled ?: prefs.getBoolean(Prefs.WEATHER_ENABLED, false)
            val city  = prefs.getString(Prefs.WEATHER_CITY, "") ?: ""
            val key   = prefs.getString(Prefs.WEATHER_API_KEY, "") ?: ""
            val pref  = findPreference<SwitchPreferenceCompat>(Prefs.WEATHER_ENABLED) ?: return
            pref.summary = when {
                !isOn          -> "Display current temperature in the top-right corner"
                city.isBlank() -> "⚠ Enter a city name below"
                key.isBlank()  -> "⚠ API key required — free at openweathermap.org/api"
                else           -> "Showing weather for $city"
            }
        }

        private fun updateModeVisibility(mode: String) {
            val isSlideshow = mode == Prefs.MODE_SLIDESHOW
            val isStatic = mode == Prefs.MODE_STATIC
            val isVisualizer = mode == Prefs.MODE_VISUALIZER
            findPreference<Preference>("image_sources")?.isVisible = isSlideshow || isStatic
            findPreference<androidx.preference.PreferenceCategory>("cat_slideshow")?.isVisible = isSlideshow
            findPreference<androidx.preference.PreferenceCategory>("cat_static")?.isVisible = isStatic
            findPreference<androidx.preference.PreferenceCategory>("cat_visualizer")?.isVisible = isVisualizer
        }

        private fun updateStaticImageSummary(uri: Uri? = null) {
            val preference = findPreference<Preference>(Prefs.STATIC_IMAGE_URI) ?: return
            val prefs = Prefs.get(requireContext())
            val selected = uri?.lastPathSegment ?: prefs.getString(Prefs.STATIC_IMAGE_DISPLAY_NAME, null)
            preference.summary = selected ?: getString(R.string.static_image_not_selected)
        }

        private fun cleanupLegacyStaticImageUrl() {
            val prefs = Prefs.get(requireContext())
            val legacy = prefs.getString(Prefs.STATIC_IMAGE_URI, null)
            if (legacy?.startsWith("http://") == true || legacy?.startsWith("https://") == true) {
                prefs.edit().remove(Prefs.STATIC_IMAGE_URI).apply()
            }
        }

        private fun updateSourcesSummary() {
            val prefs = Prefs.get(requireContext())
            val summary = StringBuilder()

            fun appendSource(enabled: Boolean, name: String) {
                if (!enabled) return
                if (summary.isNotEmpty()) summary.append(", ")
                summary.append(name)
            }

            appendSource(prefs.getBoolean(Prefs.ENABLE_GOOGLE_DRIVE, false), "Google Drive")
            appendSource(prefs.getBoolean(Prefs.ENABLE_ONEDRIVE, false), "OneDrive")
            appendSource(prefs.getBoolean(Prefs.ENABLE_DROPBOX, false), "Dropbox")
            appendSource(prefs.getBoolean(Prefs.ENABLE_IMMICH, false), "Immich")
            appendSource(prefs.getBoolean(Prefs.ENABLE_NEXTCLOUD, false), "Nextcloud")
            appendSource(prefs.getBoolean(Prefs.ENABLE_SYNOLOGY, false), "Synology")
            appendSource(prefs.getBoolean(Prefs.ENABLE_LOCAL_STORAGE, false), "Device Photos")

            findPreference<Preference>("image_sources")?.summary =
                if (summary.isEmpty()) getString(R.string.sources_none_active) else summary.toString()
        }

        private fun updateAboutVersion() {
            val channel = if (BuildConfig.IS_DEV) Prefs.UPDATE_CHANNEL_DEV
                          else Prefs.UPDATE_CHANNEL_STABLE
            findPreference<Preference>("about_app")?.summary =
                getString(R.string.about_version_summary, BuildConfig.VERSION_NAME, channel)
        }

        private fun checkForUpdates() {
            if (BuildConfig.PLAY_STORE) return
            viewLifecycleOwner.lifecycleScope.launch {
                val update = UpdateChecker.checkForUpdate()
                if (update != null) {
                    pendingUpdate = update
                    findPreference<Preference>("about_app")?.summary =
                        getString(R.string.update_available, update.versionName)
                }
            }
        }

        private fun updateAudioPermissionSummary() {
            findPreference<Preference>("visualizer_audio_access")?.apply {
                setTitle(if (hasAudioPermission()) R.string.audio_access_granted else R.string.audio_access_enable)
                setSummary(if (hasAudioPermission()) R.string.audio_access_granted_summary else R.string.audio_access_enable_summary)
            }
        }

        private fun updatePhotoLocationPermission(
            photoDetails: Boolean = Prefs.get(requireContext()).getBoolean(Prefs.SHOW_PHOTO_DETAILS, false)
        ) {
            findPreference<Preference>("photo_location_permission")?.apply {
                // Only Device Photos are read through MediaStore; cloud photos need no permission.
                val available = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && devicePhotosEnabled()
                isVisible = available && photoDetails
                if (available) {
                    val granted = hasPhotoLocationPermission()
                    isEnabled = !granted
                    setSummary(if (granted) R.string.photo_location_permission_granted else R.string.photo_location_permission_summary)
                }
            }
            updatePhotoLocationData(photoDetails)
        }

        private fun updatePhotoLocationData(
            photoDetails: Boolean = Prefs.get(requireContext()).getBoolean(Prefs.SHOW_PHOTO_DETAILS, false)
        ) {
            findPreference<Preference>("photo_location_data")?.apply {
                val installed = PhotoLocationData.isInstalled(requireContext())
                isVisible = photoDetails || installed
                isEnabled = !locationDataDownloading
                isSelectable = !locationDataDownloading
                setSummary(when {
                    locationDataDownloading -> getString(R.string.photo_location_data_downloading)
                    installed -> getString(R.string.photo_location_data_installed)
                    else -> getString(
                        R.string.photo_location_data_summary,
                        android.text.format.Formatter.formatFileSize(requireContext(), PhotoLocationData.TOTAL_BYTES)
                    )
                })
            }
        }

        private fun showPhotoLocationAttribution() {
            val dialog = AlertDialog.Builder(requireContext())
                .setTitle(R.string.photo_location_data_attribution_title)
                .setMessage(
                    HtmlCompat.fromHtml(
                        getString(R.string.photo_location_data_attribution),
                        HtmlCompat.FROM_HTML_MODE_LEGACY
                    )
                )
                .setPositiveButton(android.R.string.ok, null)
                .create()
            dialog.setOnShowListener {
                dialog.findViewById<TextView>(android.R.id.message)?.movementMethod =
                    LinkMovementMethod.getInstance()
            }
            dialog.show()
        }

        private fun requestPhotoLocationPermission() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && devicePhotosEnabled() && !hasPhotoLocationPermission()) {
                photoLocationPermissionLauncher.launch(Manifest.permission.ACCESS_MEDIA_LOCATION)
            }
        }

        private fun devicePhotosEnabled() =
            Prefs.get(requireContext()).getBoolean(Prefs.ENABLE_LOCAL_STORAGE, false)

        private fun hasPhotoLocationPermission() =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || ContextCompat.checkSelfPermission(
                requireContext(), Manifest.permission.ACCESS_MEDIA_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

        private fun hasAudioPermission() =
            ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }

    class StaticImageBrowserFragment : Fragment() {

        private lateinit var list: android.widget.ListView
        private val rows = mutableListOf<BrowserRow>()
        private lateinit var adapter: android.widget.BaseAdapter
        private var saveJob: Job? = null
        private var remainingSources = 0

        private data class BrowserRow(
            val source: String? = null,
            val image: ImageItem? = null,
            val message: String? = null
        )

        private data class SourceLoadResult(
            val source: ImageSource,
            val images: List<ImageItem>?,
            val timedOut: Boolean = false,
            val failureKind: com.androsaver.source.ImageSourceResult.FailureKind? = null
        )

        override fun onCreateView(
            inflater: LayoutInflater,
            container: ViewGroup?,
            savedInstanceState: Bundle?
        ): View {
            list = android.widget.ListView(requireContext()).apply {
                setPadding(32, 24, 32, 24)
                dividerHeight = 12
                isFocusable = true
            }
            adapter = object : android.widget.BaseAdapter() {
                override fun getCount() = rows.size
                override fun getItem(position: Int) = rows[position]
                override fun getItemId(position: Int) = position.toLong()
                override fun getViewTypeCount() = 2
                override fun getItemViewType(position: Int) = if (rows[position].image == null) 0 else 1
                override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                    val row = rows[position]
                    if (row.image == null) {
                        return (convertView as? TextView ?: TextView(requireContext())).apply {
                            text = row.message ?: row.source
                            textSize = 19f
                            setPadding(0, 18, 0, 8)
                            isFocusable = false
                        }
                    }
                    return (convertView as? Button ?: Button(requireContext())).apply {
                        val image = row.image
                        text = image.name.ifBlank { image.url.substringAfterLast('/').substringBefore('?') }
                        contentDescription = "${row.source}: $text"
                        isAllCaps = false
                        isFocusable = true
                        setOnClickListener { selectImage(image) }
                    }
                }
            }
            list.adapter = adapter
            return list
        }

        override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
            super.onViewCreated(view, savedInstanceState)
            loadImages()
        }

        private fun loadImages() {
            rows.clear()
            rows.add(BrowserRow(source = getString(R.string.image_browser_loading)))
            adapter.notifyDataSetChanged()

            val appContext = requireContext().applicationContext
            val sources = configuredImageSources(appContext)
            remainingSources = sources.size
            if (sources.isEmpty()) {
                rows.clear()
                rows.add(BrowserRow(message = getString(R.string.image_browser_no_sources)))
                adapter.notifyDataSetChanged()
                return
            }
            sources.forEach { source ->
                viewLifecycleOwner.lifecycleScope.launch {
                    val result = try {
                        withContext(Dispatchers.IO) {
                            when (val outcome = kotlinx.coroutines.withTimeout(60_000L) { source.enumerate() }) {
                                is com.androsaver.source.ImageSourceResult.Success -> SourceLoadResult(source, outcome.items)
                                com.androsaver.source.ImageSourceResult.Empty -> SourceLoadResult(source, emptyList())
                                is com.androsaver.source.ImageSourceResult.Failure -> SourceLoadResult(source, null, failureKind = outcome.kind)
                            }
                        }
                    } catch (t: Throwable) {
                        if (t is kotlinx.coroutines.TimeoutCancellationException) {
                            SourceLoadResult(source, null, timedOut = true)
                        } else if (t is kotlinx.coroutines.CancellationException) {
                            throw t
                        } else {
                            if (BuildConfig.DEBUG_LOGGING) android.util.Log.w("SettingsActivity", "Image source failed: ${source.name}", t)
                            SourceLoadResult(source, null)
                        }
                    }
                    appendSourceResult(result)
                }
            }
        }

        private fun appendSourceResult(result: SourceLoadResult) {
            if (!isAdded) return
            rows.removeAll { it.message == getString(R.string.image_browser_loading) }
            remainingSources = (remainingSources - 1).coerceAtLeast(0)
            val message = when {
                result.timedOut -> getString(R.string.image_browser_source_timeout, result.source.name)
                result.failureKind == com.androsaver.source.ImageSourceResult.FailureKind.PERMISSION ->
                    getString(R.string.image_browser_source_permission, result.source.name)
                result.images == null -> getString(R.string.image_browser_source_failed, result.source.name)
                result.images.isEmpty() -> null
                else -> null
            }
            if (message != null) {
                rows.add(BrowserRow(message = message))
            } else if (!result.images.isNullOrEmpty()) {
                rows.add(BrowserRow(source = result.source.name))
                result.images.orEmpty().forEach { rows.add(BrowserRow(source = result.source.name, image = it)) }
            }
            rows.removeAll { it.message?.startsWith(getString(R.string.image_browser_limit_prefix)) == true }
            val imageCount = rows.count { it.image != null }
            if (imageCount > 0) {
                rows.add(BrowserRow(message = getString(R.string.image_browser_limit, imageCount)))
            }
            if (remainingSources == 0 && imageCount == 0 && rows.none { it.message == getString(R.string.image_browser_no_images) }) {
                rows.add(BrowserRow(message = getString(R.string.image_browser_no_images)))
            }
            adapter.notifyDataSetChanged()
            list.post { if (rows.size > 1) list.requestFocus() }
        }

        private fun selectImage(image: ImageItem) {
            if (saveJob?.isActive == true) return
            list.isEnabled = false
            Toast.makeText(requireContext(), getString(R.string.image_browser_saving, image.name.ifBlank { "image" }), Toast.LENGTH_SHORT).show()
            val appContext = requireContext().applicationContext
            saveJob = viewLifecycleOwner.lifecycleScope.launch {
                try {
                    val path = withContext(Dispatchers.IO) { copyImageItemToPrivateStorage(appContext, image) }
                    if (!isAdded) return@launch
                    if (path == null) {
                        Toast.makeText(requireContext(), R.string.image_browser_download_failed, Toast.LENGTH_LONG).show()
                        return@launch
                    }
                    Toast.makeText(requireContext(), R.string.image_browser_selected, Toast.LENGTH_SHORT).show()
                    parentFragmentManager.popBackStack()
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    if (isAdded) {
                        Toast.makeText(requireContext(), R.string.image_browser_download_failed, Toast.LENGTH_LONG).show()
                    }
                } finally {
                    if (isAdded) list.isEnabled = true
                }
            }
        }

    }

    // ── Image sources sub-screen ──────────────────────────────────────────────

    class SourcesFragment : PreferenceFragmentCompat() {

        private val storagePermission = if (Build.VERSION.SDK_INT >= 33)
            Manifest.permission.READ_MEDIA_IMAGES
        else
            Manifest.permission.READ_EXTERNAL_STORAGE

        private val storagePermissionLauncher = registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) findPreference<SwitchPreferenceCompat>(Prefs.ENABLE_LOCAL_STORAGE)?.isChecked = true
            else explainStorageDenial()
        }

        /**
         * The switch stays off after a denial. Once Android has stopped asking
         * (denied twice, or "do not ask again"), the request returns at once
         * without a dialog, so say where the permission can still be granted.
         * A request closed without an answer looks the same and gets the same hint.
         */
        private fun explainStorageDenial() {
            if (!isAdded) return
            if (shouldShowRequestPermissionRationale(storagePermission)) {
                Toast.makeText(requireContext(), R.string.device_photos_permission_needed, Toast.LENGTH_LONG).show()
                return
            }
            AlertDialog.Builder(requireContext()).setTitle(R.string.device_photos_permission_title)
                .setMessage(R.string.device_photos_permission_blocked)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.device_photos_open_settings) { _, _ ->
                    try {
                        startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            android.net.Uri.fromParts("package", requireContext().packageName, null)))
                    } catch (_: Exception) {
                        Toast.makeText(requireContext(), R.string.device_photos_settings_unavailable, Toast.LENGTH_LONG).show()
                    }
                }.show()
        }

        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            try {
                preferenceManager.preferenceDataStore = SecurePreferenceDataStore(requireContext())
                setPreferencesFromResource(R.xml.sources_preferences, rootKey)

                findPreference<SwitchPreferenceCompat>(Prefs.ENABLE_LOCAL_STORAGE)?.setOnPreferenceChangeListener { _, newValue ->
                    if (newValue == true && !hasStoragePermission()) {
                        storagePermissionLauncher.launch(storagePermission)
                        false  // revert; re-enabled if permission granted
                    } else true
                }
            } catch (e: Throwable) {
                if (BuildConfig.DEBUG_LOGGING) android.util.Log.e("SettingsActivity", "Sources fragment failed to load", e)
                preferenceScreen = preferenceManager.createPreferenceScreen(requireContext()).apply {
                    addPreference(Preference(requireContext()).apply {
                        title = "Image sources failed to load"
                        summary = e::class.java.name + ": " + (e.message ?: "see stack trace above")
                        isSelectable = false
                    })
                }
            }
        }

        override fun onResume() {
            super.onResume()
            try {
                updateGoogleDriveStatus()
                updateOneDriveStatus()
                updateDropboxStatus()
                updateImmichStatus()
                updateNextcloudStatus()
                updateSynologyStatus()
            } catch (e: Throwable) {
                if (BuildConfig.DEBUG_LOGGING) android.util.Log.e("SettingsActivity", "Sources fragment resume failed", e)
            }
        }

        override fun onPreferenceTreeClick(preference: Preference): Boolean {
            return when (preference.key) {
                "remote_setup" -> {
                    startActivity(Intent(requireContext(), RemoteSetupActivity::class.java))
                    true
                }
                "google_drive_setup" -> {
                    startActivity(Intent(requireContext(), GoogleDriveSetupActivity::class.java))
                    true
                }
                "onedrive_setup" -> {
                    startActivity(Intent(requireContext(), OneDriveSetupActivity::class.java))
                    true
                }
                "dropbox_setup" -> {
                    startActivity(Intent(requireContext(), DropboxSetupActivity::class.java))
                    true
                }
                "immich_setup" -> {
                    startActivity(Intent(requireContext(), ImmichSetupActivity::class.java))
                    true
                }
                "nextcloud_setup" -> {
                    startActivity(Intent(requireContext(), NextcloudSetupActivity::class.java))
                    true
                }
                "synology_setup" -> {
                    startActivity(Intent(requireContext(), SynologySetupActivity::class.java))
                    true
                }
                else -> super.onPreferenceTreeClick(preference)
            }
        }

        private fun updateGoogleDriveStatus() {
            val prefs = Prefs.get(requireContext())
            val authorized = !prefs.getString(Prefs.GOOGLE_REFRESH_TOKEN, null).isNullOrEmpty()
            findPreference<Preference>("google_drive_setup")?.summary = if (authorized)
                getString(R.string.google_drive_authorized) else getString(R.string.google_drive_not_authorized)
        }

        private fun updateOneDriveStatus() {
            val prefs = Prefs.get(requireContext())
            val authorized = !prefs.getString(Prefs.ONEDRIVE_REFRESH_TOKEN, null).isNullOrEmpty()
            findPreference<Preference>("onedrive_setup")?.summary = if (authorized)
                getString(R.string.onedrive_authorized) else getString(R.string.onedrive_not_authorized)
        }

        private fun updateDropboxStatus() {
            val authorized = DropboxAuthManager(requireContext()).isAuthorized()
            findPreference<Preference>("dropbox_setup")?.summary = if (authorized)
                getString(R.string.dropbox_authorized) else getString(R.string.dropbox_not_authorized)
        }

        private fun updateImmichStatus() {
            val prefs = Prefs.get(requireContext())
            val configured = !prefs.getString(Prefs.IMMICH_HOST, null).isNullOrEmpty() &&
                             !prefs.getString(Prefs.IMMICH_API_KEY, null).isNullOrEmpty()
            findPreference<Preference>("immich_setup")?.summary = if (configured)
                getString(R.string.immich_authorized) else getString(R.string.immich_not_authorized)
        }

        private fun updateNextcloudStatus() {
            val prefs = Prefs.get(requireContext())
            val configured = !prefs.getString(Prefs.NEXTCLOUD_HOST, null).isNullOrEmpty() &&
                             !prefs.getString(Prefs.NEXTCLOUD_USERNAME, null).isNullOrEmpty() &&
                             !prefs.getString(Prefs.NEXTCLOUD_PASSWORD, null).isNullOrEmpty()
            findPreference<Preference>("nextcloud_setup")?.summary = if (configured)
                getString(R.string.nextcloud_authorized) else getString(R.string.nextcloud_not_authorized)
        }

        private fun updateSynologyStatus() {
            val prefs = Prefs.get(requireContext())
            val configured = !prefs.getString(Prefs.SYNOLOGY_HOST, null).isNullOrEmpty() &&
                             !prefs.getString(Prefs.SYNOLOGY_USERNAME, null).isNullOrEmpty() &&
                             !prefs.getString(Prefs.SYNOLOGY_PASSWORD, null).isNullOrEmpty()
            findPreference<Preference>("synology_setup")?.summary = if (configured)
                getString(R.string.synology_authorized) else getString(R.string.synology_not_authorized)
        }

        private fun hasStoragePermission() =
            ContextCompat.checkSelfPermission(requireContext(), storagePermission) == PackageManager.PERMISSION_GRANTED
    }
}

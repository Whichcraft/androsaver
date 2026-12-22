package com.androsaver

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Matrix
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.ImageView
import androidx.preference.PreferenceManager
import com.androsaver.databinding.DreamLayoutBinding
import com.androsaver.source.DefaultImagesSource
import com.androsaver.source.DropboxSource
import com.androsaver.source.GoogleDriveSource
import com.androsaver.source.ImageItem
import com.androsaver.source.ImageSource
import com.androsaver.source.ImmichSource
import com.androsaver.source.LocalStorageSource
import com.androsaver.source.NextcloudSource
import com.androsaver.source.OneDriveSource
import com.androsaver.source.SynologySource
import com.androsaver.visualizer.VisualizerView
import androidx.exifinterface.media.ExifInterface
import com.bumptech.glide.Glide
import com.bumptech.glide.Priority
import com.bumptech.glide.RequestBuilder
import com.bumptech.glide.RequestManager
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.RequestOptions
import com.bumptech.glide.request.target.CustomTarget
import com.bumptech.glide.request.target.Target
import com.bumptech.glide.request.transition.Transition
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class ScreensaverEngine(
    private val context: Context,
    private val binding: DreamLayoutBinding,
    private val scope: CoroutineScope,
    private val onRequestFinish: () -> Unit
) {
    companion object {
        private const val TAG = "ScreensaverEngine"
        // Refresh image URLs 5 minutes before the Synology DSM session expires (~30 min).
        private const val IMAGE_REFRESH_INTERVAL_MS = 25 * 60 * 1000L
        // Genre → preferred visualizer mode names (ordered by priority).
        private val GENRE_MODES = mapOf(
            "electronic" to listOf("FlowField", "Fireworks", "Plasma", "Tunnel"),
            "rock"       to listOf("Branches", "TriFlux", "Nova"),
            "classical"  to listOf("Yantra", "Lissajous", "Spiral")
        )
        private val RANDOM_EFFECTS = listOf("crossfade","fade_black","slide_left","slide_right","zoom_in","zoom_out")
        val INTENSITY_STEPS = floatArrayOf(0.0f, 0.5f, 1.0f, 1.5f, 2.0f)
        // [startScale, endScale, startTxFrac, startTyFrac, endTxFrac, endTyFrac]
        // All presets end at (0,0) so the image is always centered at rest.
        // Scale 1.04 min → (1.04-1)/2 = 0.02 overhang per side; translations ≤ 0.015 to stay within bounds.
        private val KB_PRESETS = listOf(
            floatArrayOf(1.04f, 1.08f, -0.015f, -0.01f, 0f, 0f),  // zoom in,  upper-left  → center
            floatArrayOf(1.04f, 1.08f,  0.015f,  0.01f, 0f, 0f),  // zoom in,  lower-right → center
            floatArrayOf(1.08f, 1.04f,  0.015f, -0.01f, 0f, 0f),  // zoom out, upper-right → center
            floatArrayOf(1.08f, 1.04f, -0.015f,  0.01f, 0f, 0f)   // zoom out, lower-left  → center
        )
    }

    private val handler = Handler(Looper.getMainLooper())
    private val glide = Glide.with(context)
    private var startedAt = 0L
    private val imageItems = mutableListOf<ImageItem>()
    private val photoQueue = PhotoQueue<ImageItem>()
    private var displayedItem: ImageItem? = null
    private var imageGeneration = 0
    private var shareActive = false
    private var shareJob: Job? = null
    private var photoDetailsJob: Job? = null
    private var shareServer: PhotoDownloadServer? = null
    private var shareExpiry: Runnable? = null
    private var activeView = 1
    private val imageTargets = mutableMapOf<ImageView, CustomTarget<Drawable>>()
    private var pendingImageTarget: CustomTarget<Drawable>? = null
    private val prefetchTargets = mutableMapOf<ImageItem, Target<Drawable>>()
    private val prefetchRunnable = Runnable { prefetchImages() }
    private var slideshowRunnable: Runnable? = null
    private var imageRefreshRunnable: Runnable? = null
    private var retryRunnable: Runnable? = null
    private var consecutiveLoadFailures = 0
    private var visualizerView: VisualizerView? = null
    private var vizCycleRunnable: Runnable? = null
    private var vizCycleMs: Long = 0L
    private var genreDetectRunnable: Runnable? = null
    private var lastDetectedGenre = ""
    private var clockRunnable: Runnable? = null
    private var weatherRunnable: Runnable? = null
    private val kenBurnsAnimators = mutableMapOf<ImageView, ValueAnimator>()
    private val imageCache by lazy { ImageCache(context) }
    private val weatherFetcher by lazy { WeatherFetcher(context) }
    private val photoGeocoder by lazy {
        OfflineGeocoder({ context.assets.open("cities.bin") }, { context.assets.open("countries.bin") })
    }
    private val timeFmt  = SimpleDateFormat("HH:mm", Locale.getDefault())
    private val dateFmt  = SimpleDateFormat("EEE, d MMM", Locale.getDefault())

    fun start(prefs: SharedPreferences) {
        startedAt = SystemClock.elapsedRealtime()
        binding.imageView1.alpha = 1f
        binding.imageView2.alpha = 0f

        if (!checkSchedule(prefs)) {
            binding.root.setBackgroundColor(0xFF000000.toInt())
            handler.postDelayed({ onRequestFinish() }, 500)
            return
        }

        val mode = prefs.getString(Prefs.SCREENSAVER_MODE, Prefs.MODE_SLIDESHOW)
        if (mode == Prefs.MODE_VISUALIZER) {
            startVisualizerMode(prefs)
        } else {
            startSlideshowMode(prefs)
        }

        if (prefs.getBoolean(Prefs.SHOW_CLOCK, false)) startClock()
        if (prefs.getBoolean(Prefs.WEATHER_ENABLED, false)) startWeather(prefs)
    }

    /** Pause the visualizer audio + GL when the host goes to background (e.g. Home press). */
    fun pauseVisualizer() { visualizerView?.stopVisualizer() }

    /** Resume the visualizer audio + GL when the host comes back to foreground. */
    fun resumeVisualizer() { visualizerView?.startVisualizer() }

    fun stop() {
        closeShare(resumeSlideshow = false)
        hidePhotoDetails()
        stopSlideshow()
        stopImageRefresh()
        stopVisualizerMode()
        stopClock()
        stopWeather()
        kenBurnsAnimators.values.forEach { it.cancel() }
        kenBurnsAnimators.clear()
    }

    fun handleKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP ||
            event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN ||
            event.keyCode == KeyEvent.KEYCODE_VOLUME_MUTE) {
            return false
        }
        if (event.action != KeyEvent.ACTION_DOWN) return true
        if (shareActive) {
            if (event.keyCode == KeyEvent.KEYCODE_DPAD_LEFT || event.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                closeShare()
            } else {
                if (event.keyCode == KeyEvent.KEYCODE_BACK || isSelectKey(event.keyCode) ||
                    (event.keyCode == KeyEvent.KEYCODE_DPAD_DOWN && event.repeatCount == 0)) closeShare()
                return true
            }
        }
        val item = displayedItem
        if (event.keyCode == KeyEvent.KEYCODE_DPAD_DOWN && visualizerView == null) {
            if (item != null && event.repeatCount == 0 &&
                Prefs.get(context).getBoolean(Prefs.PHOTO_SHARING_ENABLED, false)) sharePhoto(item)
            return true
        }
        val vv = visualizerView
        if (vv != null) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_RIGHT -> { vv.nextMode(); resetIntensity(); resetVizCycleTimer() }
                KeyEvent.KEYCODE_DPAD_LEFT  -> { vv.previousMode(); resetIntensity(); resetVizCycleTimer() }
                KeyEvent.KEYCODE_DPAD_UP    -> adjustIntensity(+1)
                KeyEvent.KEYCODE_DPAD_DOWN  -> adjustIntensity(-1)
                else -> { onRequestFinish(); return true }
            }
        } else if (imageItems.isNotEmpty()) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_RIGHT -> slideshowSkip(+1)
                KeyEvent.KEYCODE_DPAD_LEFT  -> slideshowSkip(-1)
                else -> onRequestFinish()
            }
        } else {
            onRequestFinish()
        }
        return true
    }

    private fun isSelectKey(keyCode: Int) = keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
        keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER

    private fun sharePhoto(item: ImageItem) {
        shareActive = true
        imageGeneration++
        clearPendingImage()
        slideshowRunnable?.let(handler::removeCallbacks)
        retryRunnable?.let(handler::removeCallbacks)
        binding.shareOverlay.visibility = View.GONE
        binding.shareOverlay.bringToFront()
        binding.shareQr.visibility = View.GONE
        binding.shareText.visibility = View.GONE
        val expiry = Runnable { closeShare() }
        shareExpiry = expiry
        handler.postDelayed(expiry, 120_000L)
        shareJob = scope.launch {
            var file: File? = null
            var server: PhotoDownloadServer? = null
            try {
                file = File.createTempFile("photo-share-", ".tmp", context.cacheDir)
                val snapshot = file
                PhotoShare.copyOriginal(context, item, snapshot)
                val result = withContext(Dispatchers.IO) {
                    PhotoShare.start(context, snapshot, item.name) { downloadedServer ->
                        handler.post {
                            if (shareServer === downloadedServer) closeShare()
                        }
                    }.also { server = it.first }
                }
                shareServer = result.first
                server = null
                file = null
                binding.shareQr.setImageBitmap(result.second)
                binding.shareQr.visibility = View.VISIBLE
                binding.shareText.visibility = View.GONE
                binding.shareOverlay.visibility = View.VISIBLE
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to prepare photo sharing", e)
                binding.shareText.setText(R.string.share_failed)
                binding.shareText.visibility = View.VISIBLE
                binding.shareOverlay.visibility = View.VISIBLE
            } finally {
                server?.close()
                file?.delete()
            }
        }
    }

    fun closeShare(resumeSlideshow: Boolean = true) {
        if (!shareActive) return
        shareActive = false
        shareJob?.cancel()
        shareJob = null
        shareExpiry?.let(handler::removeCallbacks)
        shareExpiry = null
        shareServer?.close()
        shareServer = null
        binding.shareQr.setImageDrawable(null)
        binding.shareOverlay.visibility = View.GONE
        if (resumeSlideshow) scheduleNextSlide()
    }

    private fun showPhotoDetails(item: ImageItem) {
        photoDetailsJob?.cancel()
        binding.photoDate.visibility = View.GONE
        photoDetailsJob = scope.launch {
            var file: File? = null
            try {
                file = File.createTempFile("photo-details-", ".tmp", context.cacheDir)
                PhotoShare.copyOriginal(context, PhotoShare.withOriginalLocation(context, item), file)
                val date = withContext(Dispatchers.IO) { PhotoShare.photoDate(file) }
                val dateText = if (date != null) {
                    "${android.text.format.DateFormat.getDateFormat(context).format(date)} " +
                        android.text.format.DateFormat.getTimeFormat(context).format(date)
                } else {
                    context.getString(R.string.photo_date_unknown)
                }
                val coordinates = withContext(Dispatchers.IO) { PhotoShare.photoCoordinates(file) }
                val location = if (coordinates != null) {
                    try {
                        withContext(Dispatchers.IO) {
                            photoGeocoder.lookup(coordinates[0], coordinates[1])
                        } ?: context.getString(R.string.photo_location_unknown)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to look up photo location", e)
                        context.getString(R.string.photo_location_unknown)
                    }
                } else null
                binding.photoDate.text = listOfNotNull(dateText, location).joinToString("\n")
                binding.photoDate.visibility = View.VISIBLE
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to read photo details", e)
                binding.photoDate.setText(R.string.photo_date_unknown)
                binding.photoDate.visibility = View.VISIBLE
            } finally {
                file?.delete()
            }
        }
    }

    private fun hidePhotoDetails() {
        photoDetailsJob?.cancel()
        photoDetailsJob = null
        binding.photoDate.visibility = View.GONE
    }

    private fun slideshowSkip(delta: Int) {
        val item = (if (delta > 0) photoQueue.next() else photoQueue.previous()) ?: return
        slideshowRunnable?.let(handler::removeCallbacks)
        showImage(item)
    }

    // ── Schedule ──────────────────────────────────────────────────────────────

    private fun checkSchedule(prefs: SharedPreferences): Boolean {
        if (!prefs.getBoolean(Prefs.SCHEDULE_ENABLED, false)) return true
        val start = prefs.getString(Prefs.SCHEDULE_START_HR, "8")?.toIntOrNull() ?: 8
        val end   = prefs.getString(Prefs.SCHEDULE_END_HR, "22")?.toIntOrNull() ?: 22
        val hour  = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return if (start <= end) hour in start until end
        else hour >= start || hour < end
    }

    // ── Clock ─────────────────────────────────────────────────────────────────

    private fun startClock() {
        binding.clockContainer.visibility = View.VISIBLE
        clockRunnable = object : Runnable {
            override fun run() {
                val now = Date()
                binding.clockOverlay.text = "${timeFmt.format(now)}\n${dateFmt.format(now)}"
                val ms = System.currentTimeMillis()
                val delayToNextMin = 60_000L - (ms % 60_000L)
                handler.postDelayed(this, delayToNextMin)
            }
        }
        (clockRunnable as Runnable).run()
    }

    private fun stopClock() {
        clockRunnable?.let { handler.removeCallbacks(it) }
        clockRunnable = null
        binding.clockContainer.visibility = View.GONE
    }

    // ── Weather ───────────────────────────────────────────────────────────────

    private fun startWeather(prefs: SharedPreferences) {
        val city   = prefs.getString(Prefs.WEATHER_CITY, "") ?: ""
        val apiKey = prefs.getString(Prefs.WEATHER_API_KEY, "") ?: ""
        if (city.isBlank() || apiKey.isBlank()) return
        refreshWeather(city, apiKey)
        weatherRunnable = object : Runnable {
            override fun run() {
                refreshWeather(city, apiKey)
                handler.postDelayed(this, 30 * 60 * 1000L)
            }
        }
        handler.postDelayed(weatherRunnable!!, 30 * 60 * 1000L)
    }

    private fun refreshWeather(city: String, apiKey: String) {
        scope.launch {
            val data = weatherFetcher.getWeather(city, apiKey)
            if (data != null) {
                binding.weatherTemp.text = "%.0f°C".format(data.tempC)
                binding.weatherDesc.text = data.description
                binding.weatherWidget.visibility = View.VISIBLE
            } else {
                binding.weatherWidget.visibility = View.GONE
            }
        }
    }

    private fun stopWeather() {
        weatherRunnable?.let { handler.removeCallbacks(it) }
        weatherRunnable = null
        binding.weatherWidget.visibility = View.GONE
    }

    // ── Visualizer mode ───────────────────────────────────────────────────────

    private fun startVisualizerMode(prefs: SharedPreferences) {
        val modePref = prefs.getString(Prefs.VISUALIZER_MODE, "auto") ?: "auto"
        val vv = VisualizerView(context)
        visualizerView = vv

        val storedModes = prefs.getStringSet(Prefs.VIZ_ENABLED_MODES, null)
        if (!storedModes.isNullOrEmpty()) {
            // Auto-add any modes not present in the stored set (new effects added in a later version).
            // This ensures that after an update, freshly-added effects are navigable without requiring
            // the user to manually visit the Active Effects setting.
            val allNames = vv.renderer.modeNames.toSet()
            val newModes = allNames - storedModes
            val enabledModes: Set<String> = if (newModes.isEmpty()) storedModes
            else (storedModes + newModes).also {
                prefs.edit().putStringSet(Prefs.VIZ_ENABLED_MODES, it).apply()
            }
            vv.enabledModeNames = enabledModes
        }

        when (modePref) {
            "auto"   -> { /* start at index 0; nextMode() cycles enabled modes */ }
            "random" -> vv.randomMode()
            else     -> { /* off: stay on first enabled mode */ }
        }

        vv.renderer.beatGain = prefs.getString(Prefs.VISUALIZER_INTENSITY, "0.5")?.toFloatOrNull() ?: 0.5f
        val genre = prefs.getString(Prefs.AUDIO_GENRE, "any") ?: "any"
        if (genre == "auto") {
            vv.audio.applyGenreHint("any")
            lastDetectedGenre = ""
            genreDetectRunnable = object : Runnable {
                override fun run() {
                    val detected = vv.audio.detectGenre()
                    if (detected != null) {
                        vv.audio.applyGenreHint(detected)
                        if (detected != lastDetectedGenre && modePref == "auto") {
                            lastDetectedGenre = detected
                            val candidates = GENRE_MODES[detected]
                            if (!candidates.isNullOrEmpty()) {
                                val enabledNames = vv.enabledModeNames.ifEmpty {
                                    vv.renderer.modeNames.toSet()
                                }
                                val target = candidates.firstOrNull { it in enabledNames }
                                    ?: candidates.random()
                                vv.setMode(target)
                                resetVizCycleTimer()
                            }
                        }
                    }
                    handler.postDelayed(this, 30_000L)
                }
            }
            handler.postDelayed(genreDetectRunnable!!, 30_000L)
        } else {
            vv.audio.applyGenreHint(genre)
        }

        binding.visualizerContainer.addView(vv)
        binding.visualizerContainer.visibility = View.VISIBLE
        binding.imageView1.visibility = View.GONE
        binding.imageView2.visibility = View.GONE
        vv.startVisualizer()

        if (modePref == "auto" || modePref == "random") {
            vizCycleMs = prefs.getString(Prefs.VIZ_CYCLE_INTERVAL, "120000")?.toLongOrNull() ?: 120_000L
            if (vizCycleMs > 0L) {
                vizCycleRunnable = object : Runnable {
                    override fun run() {
                        if (modePref == "random") vv.randomMode() else vv.nextMode()
                        handler.postDelayed(this, vizCycleMs)
                    }
                }
                handler.postDelayed(vizCycleRunnable!!, vizCycleMs)
            }
        }
    }

    private fun resetVizCycleTimer() {
        val runnable = vizCycleRunnable ?: return
        handler.removeCallbacks(runnable)
        handler.postDelayed(runnable, vizCycleMs)
    }

    private fun stopVisualizerMode() {
        vizCycleRunnable?.let { handler.removeCallbacks(it) }
        vizCycleRunnable = null
        genreDetectRunnable?.let { handler.removeCallbacks(it) }
        genreDetectRunnable = null
        visualizerView?.let { vv ->
            vv.stopVisualizer()
            binding.visualizerContainer.removeView(vv)
        }
        visualizerView = null
        binding.visualizerContainer.visibility = View.GONE
    }

    // ── Slideshow mode ────────────────────────────────────────────────────────

    private fun startSlideshowMode(prefs: SharedPreferences) {
        binding.visualizerContainer.visibility = View.GONE
        binding.imageView1.visibility = View.VISIBLE
        binding.imageView2.visibility = View.VISIBLE
        loadImages(prefs)
    }

    private fun loadImages(prefs: SharedPreferences) {
        binding.statusText.visibility = View.VISIBLE
        binding.statusText.text = context.getString(R.string.loading_images)

        val sources = getConfiguredSources(prefs)
        if (sources.isEmpty()) {
            tryFallbackCache()
            return
        }

        scope.launch {
            val oneDrive = sources.filterIsInstance<OneDriveSource>().firstOrNull()
            val cacheStarted = SystemClock.elapsedRealtime()
            val cachedOneDrive = try {
                oneDrive?.getCachedImageUrls().orEmpty()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to read the OneDrive index", e)
                emptyList()
            }
            if (oneDrive != null && BuildConfig.DEBUG_LOGGING) {
                Log.d(TAG, "OneDrive index returned ${cachedOneDrive.size} images in ${SystemClock.elapsedRealtime() - cacheStarted} ms")
            }
            if (cachedOneDrive.isNotEmpty()) {
                binding.statusText.visibility = View.GONE
                imageItems.clear()
                imageItems.addAll(cachedOneDrive.shuffled())
                startSlideshow(prefs)
            }

            val remaining = if (cachedOneDrive.isNotEmpty()) sources.filter { it !== oneDrive } else sources
            if (remaining.isEmpty()) return@launch
            val items = mutableListOf<ImageItem>()
            val deferreds = remaining.map { src ->
                async {
                    try {
                        val started = SystemClock.elapsedRealtime()
                        val urls = withTimeoutOrNull(60_000L) { src.getImageUrls() }
                        if (BuildConfig.DEBUG_LOGGING) {
                            Log.d(TAG, "${src.name} returned ${urls?.size ?: 0} images in ${SystemClock.elapsedRealtime() - started} ms")
                        }
                        if (urls == null && BuildConfig.DEBUG_LOGGING) {
                            Log.w(TAG, "${src.name} timed out")
                        }
                        urls
                    } catch (e: Exception) {
                        if (BuildConfig.DEBUG_LOGGING) Log.e(TAG, "Error from ${src.name}", e)
                        null
                    }
                }
            }
            val results = deferreds.awaitAll()
            for (res in results) {
                if (res != null) items.addAll(res)
            }

            if (items.isEmpty()) {
                if (cachedOneDrive.isEmpty()) tryFallbackCache()
            } else {
                // Cache in background
                scope.launch(Dispatchers.IO) { imageCache.saveImages(items, "mixed") }
                binding.statusText.visibility = View.GONE
                imageItems.clear()
                imageItems.addAll((cachedOneDrive + items).shuffled())
                if (cachedOneDrive.isEmpty()) startSlideshow(prefs)
                else {
                    photoQueue.updatePool(imageItems)
                    schedulePrefetch()
                }
            }
        }
    }

    private fun tryFallbackCache() {
        val cached = imageCache.getCachedItems()
        if (cached.isNotEmpty()) {
            binding.statusText.text = context.getString(R.string.cache_fallback_notice)
            handler.postDelayed({ binding.statusText.visibility = View.GONE }, 3000)
            imageItems.clear()
            imageItems.addAll(cached.shuffled())
            startSlideshow(com.androsaver.Prefs.get(context))
        } else {
            binding.statusText.text = context.getString(R.string.no_images_found)
        }
    }

    private fun getConfiguredSources(prefs: SharedPreferences): List<ImageSource> = buildList {
        if (prefs.getBoolean(Prefs.ENABLE_GOOGLE_DRIVE, false)) add(GoogleDriveSource(context))
        if (prefs.getBoolean(Prefs.ENABLE_ONEDRIVE, false)) add(OneDriveSource(context))
        if (prefs.getBoolean(Prefs.ENABLE_DROPBOX, false)) add(DropboxSource(context))
        if (prefs.getBoolean(Prefs.ENABLE_IMMICH, false)) add(ImmichSource(context))
        if (prefs.getBoolean(Prefs.ENABLE_NEXTCLOUD, false)) add(NextcloudSource(context))
        if (prefs.getBoolean(Prefs.ENABLE_SYNOLOGY, false)) add(SynologySource(context))
        if (prefs.getBoolean(Prefs.ENABLE_LOCAL_STORAGE, false)) add(LocalStorageSource(context))
        // Bundled fallback — used automatically when nothing else is configured
        if (isEmpty()) add(DefaultImagesSource(context))
    }

    private fun startSlideshow(prefs: SharedPreferences) {
        photoQueue.updatePool(imageItems)
        slideshowRunnable = object : Runnable {
            override fun run() { showNextImage() }
        }
        showNextImage()
        scheduleImageRefresh(prefs)
    }

    private fun scheduleNextSlide() {
        val runnable = slideshowRunnable ?: return
        val duration = Prefs.get(context).getString(Prefs.SLIDE_DURATION, "10000")?.toLongOrNull() ?: 10_000L
        handler.removeCallbacks(runnable)
        handler.postDelayed(runnable, duration)
    }

    private fun stopSlideshow() {
        slideshowRunnable?.let { handler.removeCallbacks(it) }
        slideshowRunnable = null
        retryRunnable?.let { handler.removeCallbacks(it) }
        retryRunnable = null
        imageGeneration++
        handler.removeCallbacks(prefetchRunnable)
        clearPendingImage()
        prefetchTargets.values.forEach { glide.clear(it) }
        prefetchTargets.clear()
        imageTargets.values.toList().forEach { glide.clear(it) }
    }

    // ── Periodic image refresh ────────────────────────────────────────────────
    // Re-fetches all sources every 25 minutes so Synology SIDs (which expire at ~30 min)
    // and other session-scoped credentials stay fresh without any blackout.

    private fun scheduleImageRefresh(prefs: SharedPreferences) {
        imageRefreshRunnable = object : Runnable {
            override fun run() {
                scope.launch {
                    val sources = getConfiguredSources(prefs)
                    if (sources.isEmpty()) return@launch
                    val fresh = mutableListOf<ImageItem>()
                    val deferreds = sources.map { src ->
                        async {
                            try {
                                val urls = withTimeoutOrNull(60_000L) { src.getImageUrls() }
                                if (urls == null && BuildConfig.DEBUG_LOGGING) {
                                    Log.w(TAG, "Refresh: ${src.name} timed out")
                                }
                                urls
                            } catch (e: Exception) {
                                if (BuildConfig.DEBUG_LOGGING) Log.e(TAG, "Refresh error from ${src.name}", e)
                                null
                            }
                        }
                    }
                    val results = deferreds.awaitAll()
                    for (res in results) {
                        if (res != null) fresh.addAll(res)
                    }

                    if (fresh.isNotEmpty()) {
                        imageItems.clear()
                        imageItems.addAll(fresh.shuffled())
                        photoQueue.updatePool(imageItems)
                        schedulePrefetch()
                        scope.launch(Dispatchers.IO) { imageCache.saveImages(fresh, "mixed") }
                        if (BuildConfig.DEBUG_LOGGING) Log.d(TAG, "Image list refreshed: ${fresh.size} items")
                    }
                }
                handler.postDelayed(this, IMAGE_REFRESH_INTERVAL_MS)
            }
        }
        handler.postDelayed(imageRefreshRunnable!!, IMAGE_REFRESH_INTERVAL_MS)
    }

    private fun stopImageRefresh() {
        imageRefreshRunnable?.let { handler.removeCallbacks(it) }
        imageRefreshRunnable = null
    }

    private fun showNextImage() {
        val item = photoQueue.next() ?: return
        showImage(item)
    }

    private fun showImage(item: ImageItem) {
        retryRunnable?.let { handler.removeCallbacks(it) }
        retryRunnable = null
        val generation = ++imageGeneration
        clearPendingImage()

        val incoming = if (activeView == 1) binding.imageView2 else binding.imageView1
        val outgoing  = if (activeView == 1) binding.imageView1 else binding.imageView2

        val requestStarted = SystemClock.elapsedRealtime()
        val request = imageRequest(glide, item).listener(object : RequestListener<Drawable> {
            override fun onLoadFailed(
                e: GlideException?, model: Any?, target: Target<Drawable>, isFirstResource: Boolean
            ) = false

            override fun onResourceReady(
                resource: Drawable, model: Any, target: Target<Drawable>,
                dataSource: DataSource, isFirstResource: Boolean
            ): Boolean {
                if (generation == imageGeneration && BuildConfig.DEBUG_LOGGING) {
                    Log.d(TAG, "Photo loaded in ${SystemClock.elapsedRealtime() - requestStarted} ms from $dataSource")
                }
                return false
            }
        })
        val target = object : CustomTarget<Drawable>(
                binding.imageView1.width.takeIf { it > 0 } ?: context.resources.displayMetrics.widthPixels,
                binding.imageView1.height.takeIf { it > 0 } ?: context.resources.displayMetrics.heightPixels
            ) {
                override fun onResourceReady(resource: Drawable, transition: Transition<in Drawable>?) {
                    if (generation != imageGeneration || shareActive) return
                    pendingImageTarget = null
                    incoming.animate().setListener(null).cancel()
                    outgoing.animate().setListener(null).cancel()
                    outgoing.alpha = 1f
                    outgoing.translationX = 0f
                    outgoing.translationY = 0f
                    imageTargets[incoming]?.let { glide.clear(it) }
                    imageTargets[incoming] = this
                    if (displayedItem == null && BuildConfig.DEBUG_LOGGING) {
                        Log.d(TAG, "First photo displayed in ${SystemClock.elapsedRealtime() - startedAt} ms")
                    }
                    displayedItem = item
                    activeView = if (incoming === binding.imageView1) 1 else 2
                    consecutiveLoadFailures = 0
                    kenBurnsAnimators[incoming]?.cancel()
                    val prefs = Prefs.get(context)
                    val fitPhoto = prefs.getBoolean(Prefs.PHOTO_FIT_ENABLED, false)
                    incoming.scaleType = if (fitPhoto) ImageView.ScaleType.FIT_CENTER else ImageView.ScaleType.CENTER_CROP
                    incoming.background = if (fitPhoto) {
                        val width = incoming.width.takeIf { it > 0 } ?: context.resources.displayMetrics.widthPixels
                        val height = incoming.height.takeIf { it > 0 } ?: context.resources.displayMetrics.heightPixels
                        PhotoBackdrop.create(context.resources, resource, width, height)
                    } else {
                        null
                    }
                    incoming.setImageDrawable(resource)
                    if (!prefs.getBoolean(Prefs.KEN_BURNS_ENABLED, true)) {
                        incoming.scaleX = 1f
                        incoming.scaleY = 1f
                        incoming.translationX = 0f
                        incoming.translationY = 0f
                    } else {
                        startKenBurns(incoming, prefs, fitPhoto)
                    }
                    val effect = prefs.getString(Prefs.TRANSITION_EFFECT, "crossfade") ?: "crossfade"
                    applyTransition(incoming, outgoing, effect)
                    if (prefs.getBoolean(Prefs.SHOW_CLOCK, false)) showPhotoDetails(item)
                    else hidePhotoDetails()
                    scheduleNextSlide()
                    schedulePrefetch()
                }
                override fun onLoadCleared(placeholder: Drawable?) {
                    if (imageTargets[incoming] === this) {
                        imageTargets.remove(incoming)
                        kenBurnsAnimators[incoming]?.cancel()
                        incoming.setImageDrawable(null)
                        incoming.background = null
                    }
                }
                override fun onLoadFailed(errorDrawable: Drawable?) {
                    if (generation != imageGeneration || shareActive) return
                    pendingImageTarget = null
                    if (BuildConfig.DEBUG_LOGGING) Log.w(TAG, "Failed: ${item.url}")
                    consecutiveLoadFailures++
                    if (consecutiveLoadFailures < imageItems.size) {
                        val r = Runnable { showNextImage() }
                        retryRunnable = r
                        handler.postDelayed(r, 300L)
                    } else {
                        if (BuildConfig.DEBUG_LOGGING) Log.e(TAG, "All images failed to load")
                        consecutiveLoadFailures = 0
                        scheduleNextSlide()
                    }
                }
            }
        pendingImageTarget = target
        request.into(target)
        if (displayedItem != null) schedulePrefetch()
    }

    private fun imageRequest(glide: RequestManager, item: ImageItem): RequestBuilder<Drawable> {
        val request = glide.load(PhotoShare.model(item))
            .downsample(com.bumptech.glide.load.resource.bitmap.DownsampleStrategy.AT_MOST)
        if (Prefs.get(context).getBoolean(Prefs.PHOTO_FIT_ENABLED, false)) {
            request.disallowHardwareConfig()
        }
        return if (item.orientation != 0 && item.orientation != ExifInterface.ORIENTATION_NORMAL)
            request.apply(RequestOptions().transform(ExifRotationTransformation(item.orientation)))
        else
            request
    }

    private fun schedulePrefetch() {
        handler.removeCallbacks(prefetchRunnable)
        handler.post(prefetchRunnable)
    }

    private fun prefetchImages() {
        val upcoming = photoQueue.upcoming.take(10).toSet()
        val stale = prefetchTargets.keys - upcoming
        stale.forEach { item -> prefetchTargets.remove(item)?.let { glide.clear(it) } }
        val width = binding.imageView1.width.takeIf { it > 0 } ?: context.resources.displayMetrics.widthPixels
        val height = binding.imageView1.height.takeIf { it > 0 } ?: context.resources.displayMetrics.heightPixels
        val newItems = upcoming.filterNot { it in prefetchTargets }
        newItems.forEach { item ->
            prefetchTargets[item] = imageRequest(glide, item).priority(Priority.LOW).preload(width, height)
        }
        if (newItems.isNotEmpty() && BuildConfig.DEBUG_LOGGING) {
            Log.d(TAG, "Prefetch queued ${newItems.size} photos; ${upcoming.size} ahead")
        }
    }

    private fun clearPendingImage() {
        pendingImageTarget?.let { glide.clear(it) }
        pendingImageTarget = null
    }

    // ── Ken Burns ─────────────────────────────────────────────────────────────

    private fun startKenBurns(view: ImageView, prefs: SharedPreferences, fitPhoto: Boolean) {
        val durationMs = prefs.getString(Prefs.SLIDE_DURATION, "10000")?.toLongOrNull() ?: 10_000L
        val preset = KB_PRESETS.random()
        val startScale = preset[0]; val endScale = preset[1]
        val startTxFrac = preset[2]; val startTyFrac = preset[3]
        val endTxFrac   = preset[4]; val endTyFrac   = preset[5]
        view.scaleX = if (fitPhoto) 1f else startScale
        view.scaleY = view.scaleX
        view.translationX = 0f; view.translationY = 0f
        if (fitPhoto) view.scaleType = ImageView.ScaleType.MATRIX
        val matrix = Matrix()
        val anim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = durationMs
            interpolator = LinearInterpolator()
            addUpdateListener { va ->
                val t = va.animatedFraction
                val w = view.width.toFloat().takeIf { it > 0 } ?: 1280f
                val h = view.height.toFloat().takeIf { it > 0 } ?: 720f
                val scale = startScale + t * (endScale - startScale)
                val tx = (startTxFrac + t * (endTxFrac - startTxFrac)) * w
                val ty = (startTyFrac + t * (endTyFrac - startTyFrac)) * h
                if (fitPhoto) {
                    val drawable = view.drawable
                    matrix.setRectToRect(
                        RectF(0f, 0f, drawable.intrinsicWidth.toFloat(), drawable.intrinsicHeight.toFloat()),
                        RectF(0f, 0f, w, h),
                        Matrix.ScaleToFit.CENTER
                    )
                    matrix.postScale(scale, scale, w / 2f, h / 2f)
                    matrix.postTranslate(tx, ty)
                    view.imageMatrix = matrix
                } else {
                    view.scaleX = scale
                    view.scaleY = scale
                    view.translationX = tx
                    view.translationY = ty
                }
            }
        }
        kenBurnsAnimators[view] = anim
        anim.start()
    }

    // ── Intensity ─────────────────────────────────────────────────────────────

    private fun resetIntensity() {
        val vv = visualizerView ?: return
        val prefs = com.androsaver.Prefs.get(context)
        vv.renderer.beatGain = prefs.getString(Prefs.VISUALIZER_INTENSITY, "0.5")?.toFloatOrNull() ?: 0.5f
    }

    fun adjustIntensity(delta: Int) {
        val vv = visualizerView ?: return
        val current = vv.renderer.beatGain
        val idx = INTENSITY_STEPS.indexOfFirst { it >= current - 0.01f }.takeIf { it >= 0 } ?: 2
        val newIdx = (idx + delta).coerceIn(0, INTENSITY_STEPS.lastIndex)
        val newGain = INTENSITY_STEPS[newIdx]
        vv.renderer.beatGain = newGain
        com.androsaver.Prefs.get(context).edit()
            .putString(Prefs.VISUALIZER_INTENSITY, newGain.toString()).apply()
    }

    // ── Transitions ───────────────────────────────────────────────────────────

    private val transitionMs: Long get() =
        com.androsaver.Prefs.get(context)
            .getString(Prefs.TRANSITION_SPEED, "2000")?.toLongOrNull() ?: 2000L

    private fun applyTransition(incoming: ImageView, outgoing: ImageView, effect: String) {
        incoming.bringToFront()
        binding.clockContainer.bringToFront()
        binding.weatherWidget.bringToFront()
        incoming.translationX = 0f; incoming.translationY = 0f
        outgoing.translationX = 0f; outgoing.translationY = 0f
        val resolved = if (effect == "random") RANDOM_EFFECTS.random() else effect
        when (resolved) {
            "crossfade"   -> crossfade(incoming, outgoing)
            "fade_black"  -> fadeBlack(incoming, outgoing)
            "slide_left"  -> slide(incoming, outgoing, true)
            "slide_right" -> slide(incoming, outgoing, false)
            "zoom_in"     -> zoomIn(incoming, outgoing)
            "zoom_out"    -> zoomOut(incoming, outgoing)
            else          -> crossfade(incoming, outgoing)
        }
    }

    private fun crossfade(incoming: ImageView, outgoing: ImageView) {
        incoming.alpha = 0f
        incoming.animate().alpha(1f).setDuration(transitionMs).setListener(null).start()
        outgoing.animate().alpha(0f).setDuration(transitionMs).setListener(resetOnEnd(outgoing)).start()
    }

    private fun fadeBlack(incoming: ImageView, outgoing: ImageView) {
        val half = transitionMs / 2
        incoming.alpha = 0f
        outgoing.animate().alpha(0f).setDuration(half).setListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                kenBurnsAnimators[outgoing]?.cancel()
                outgoing.setImageDrawable(null); outgoing.background = null; outgoing.alpha = 0f
                incoming.animate().alpha(1f).setDuration(half).setListener(null).start()
            }
        }).start()
    }

    private fun slide(incoming: ImageView, outgoing: ImageView, fromRight: Boolean) {
        val w = context.resources.displayMetrics.widthPixels.toFloat()
        incoming.alpha = 1f; incoming.translationX = if (fromRight) w else -w
        incoming.animate().translationX(0f).setDuration(transitionMs).setListener(null).start()
        outgoing.animate().translationX(if (fromRight) -w else w).setDuration(transitionMs).setListener(resetOnEnd(outgoing)).start()
    }

    private fun zoomIn(incoming: ImageView, outgoing: ImageView) {
        incoming.alpha = 0f; incoming.scaleX = 0.85f; incoming.scaleY = 0.85f
        incoming.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(transitionMs).setListener(null).start()
        outgoing.animate().alpha(0f).setDuration(transitionMs).setListener(resetOnEnd(outgoing)).start()
    }

    private fun zoomOut(incoming: ImageView, outgoing: ImageView) {
        incoming.alpha = 0f
        incoming.animate().alpha(1f).setDuration(transitionMs).setListener(null).start()
        outgoing.animate().alpha(0f).scaleX(1.15f).scaleY(1.15f).setDuration(transitionMs).setListener(resetOnEnd(outgoing)).start()
    }

    private fun resetOnEnd(view: ImageView) = object : AnimatorListenerAdapter() {
        override fun onAnimationEnd(animation: Animator) {
            kenBurnsAnimators[view]?.cancel()
            view.setImageDrawable(null); view.alpha = 0f
            view.background = null
            view.translationX = 0f; view.translationY = 0f; view.scaleX = 1f; view.scaleY = 1f
        }
    }
}

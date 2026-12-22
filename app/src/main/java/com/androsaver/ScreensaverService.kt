package com.androsaver

import android.service.dreams.DreamService
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.WindowManager
import androidx.preference.PreferenceManager
import com.androsaver.databinding.DreamLayoutBinding
import com.bumptech.glide.Glide
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

class ScreensaverService : DreamService() {

    private lateinit var binding: DreamLayoutBinding
    private lateinit var engine: ScreensaverEngine
    private var scope: CoroutineScope? = null
    private var slideshow = false

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isFullscreen = true
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        binding = DreamLayoutBinding.inflate(LayoutInflater.from(this))
        setContentView(binding.root)

        val prefs = com.androsaver.Prefs.get(this)
        slideshow = prefs.getString(Prefs.SCREENSAVER_MODE, Prefs.MODE_SLIDESHOW) != Prefs.MODE_VISUALIZER
        isInteractive = true

        val s = CoroutineScope(Dispatchers.Main + SupervisorJob())
        scope = s
        engine = ScreensaverEngine(this, binding, s, onRequestFinish = { finish() })
        engine.start(prefs)
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        engine.resumeVisualizer()
    }

    override fun onDreamingStopped() {
        engine.closeShare()
        engine.pauseVisualizer()
        super.onDreamingStopped()
    }

    override fun onDetachedFromWindow() {
        engine.stop()
        scope?.cancel()
        scope = null
        super.onDetachedFromWindow()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean = engine.handleKeyEvent(event)

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (slideshow) {
            if (event.action == MotionEvent.ACTION_UP) finish()
            return true
        }
        return super.dispatchTouchEvent(event)
    }
}

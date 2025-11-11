/*****************************************************************************
 * MoflexPlayerActivity.kt
 *
 * Copyright © 2024 VLC authors and VideoLAN
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program; if not, write to the Free Software
 * Foundation, Inc., 51 Franklin Street, Fifth Floor, Boston MA 02110-1301, USA.
 */

package org.videolan.vlc.gui.moflex

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.os.CountDownTimer
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewParent
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import org.videolan.vlc.R
import org.videolan.vlc.gui.moflex.interfaces.OnAdClosedListener
import org.videolan.vlc.gui.moflex.utils.AdPerformanceTracker
import org.videolan.vlc.gui.moflex.utils.AdUnitRotation
import org.videolan.vlc.gui.moflex.utils.Credentials
import org.videolan.vlc.gui.moflex.utils.SharedWebViewHolder

/**
 * WebView-based video player activity for Moflex streaming
 * Supports YouTube and custom media URLs with ad integration
 *
 * Features:
 * - WebView-based playback
 * - Interstitial ads with countdown
 * - Screen lock functionality
 * - Memory cleanup (10-minute intervals)
 * - ANR watchdog monitoring
 * - Crash prevention and recovery
 * - WakeLock management
 */
class MoflexPlayerActivity : AppCompatActivity() {

    private var webView: WebView? = null
    private var playerContainer: FrameLayout? = null
    private var progressBar: ProgressBar? = null
    private var videoType: String? = null
    private var mediaUrl: String? = null
    private var isAdLoading = false
    private var lastAdLoadTime: Long = 0
    private var lastAdShowTime: Long = 0

    private var backButton: ImageButton? = null
    private var lockButton: ImageButton? = null
    private var isScreenLocked = false
    private var adCountdownContainer: FrameLayout? = null
    private var adCountdownText: TextView? = null
    private var adCountdownTimer: CountDownTimer? = null
    private var isAdCountdownVisible = false

    private val adInterval = Credentials.getPLAYER_ADS_DELAY() * 60 * 1000L // minutes to milliseconds

    private var mInterstitialAd: InterstitialAd? = null
    private var isBackButtonVisible = false
    private var backButtonTimer: CountDownTimer? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var adHandler: Handler? = null
    private var usingSharedWebView = false

    // Ad performance tracking
    private var adTracker: AdPerformanceTracker? = null

    // Memory cleanup
    private var memoryCleanupHandler: Handler? = null
    private var memoryCleanupRunnable: Runnable? = null

    // ANR monitoring
    private var anrWatchdogHandler: Handler? = null
    private var anrWatchdogRunnable: Runnable? = null
    @Volatile
    private var lastMainThreadCheckTime: Long = 0

    // Cast/metadata support
    private var movieTitle: String? = null
    private var posterPath: String? = null

    companion object {
        private const val TAG = "MoflexPlayerActivity"
        private const val MEMORY_CLEANUP_INTERVAL = 10 * 60 * 1000L // 10 minutes
        private const val ANR_WATCHDOG_INTERVAL = 5000L // 5 seconds

        /**
         * Start activity with full parameters
         */
        @JvmStatic
        fun start(
            context: Context,
            url: String,
            videoType: String,
            title: String? = null,
            posterPath: String? = null,
            useSharedWebView: Boolean = false
        ) {
            val intent = Intent(context, MoflexPlayerActivity::class.java).apply {
                putExtra("media_url", url)
                putExtra("video_type", videoType)
                putExtra("title", title)
                putExtra("poster_path", posterPath)
                putExtra("useSharedWebView", useSharedWebView)

                // Add FLAG_ACTIVITY_NEW_TASK if context is not an Activity
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(intent)
        }

        /**
         * Start activity with basic parameters
         */
        @JvmStatic
        fun start(context: Context, url: String, videoType: String) {
            start(context, url, videoType, null, null, false)
        }
    }

    @SuppressLint("SetJavaScriptEnabled", "AddJavascriptInterface")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_moflex_player)

        // Get data from intent
        mediaUrl = intent.getStringExtra("media_url")
        videoType = intent.getStringExtra("video_type")
        movieTitle = intent.getStringExtra("title")
        posterPath = intent.getStringExtra("poster_path")
        usingSharedWebView = intent.getBooleanExtra("useSharedWebView", false)

        adHandler = Handler(Looper.getMainLooper())

        // Initialize performance tracker (API 23+ only for AdMob)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            adTracker = AdPerformanceTracker.getInstance(this)
        }

        // Initialize memory cleanup handler
        memoryCleanupHandler = Handler(Looper.getMainLooper())
        setupPeriodicMemoryCleanup()

        // Initialize ANR watchdog
        anrWatchdogHandler = Handler(Looper.getMainLooper())
        startANRWatchdog()

        playerContainer = findViewById(R.id.playerContainer)
        progressBar = findViewById(R.id.progressBar)
        backButton = findViewById(R.id.backButton)
        backButton?.setOnClickListener { finish() }

        lockButton = findViewById(R.id.lockButton)
        lockButton?.setOnClickListener { toggleScreenLock() }

        val fallbackWebView = findViewById<WebView>(R.id.webView)

        if (usingSharedWebView) {
            playerContainer?.let { container ->
                SharedWebViewHolder.attachTo(this, container)
                webView = SharedWebViewHolder.get()
            } ?: run {
                usingSharedWebView = false
            }
        }

        if (webView == null) {
            // Shared instance not available, fall back to dedicated WebView
            webView = fallbackWebView
            usingSharedWebView = false
        }

        webView ?: throw IllegalStateException("MoflexPlayerActivity requires a WebView instance")

        if (usingSharedWebView) {
            playerContainer?.visibility = View.VISIBLE
        } else {
            playerContainer?.visibility = View.GONE
            webView?.visibility = View.VISIBLE
        }

        if (videoType != "short") {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }

        setupTouchListener()
        loadInterstitialAd()
        startPeriodicAdDisplay()
        setupWebView()
        setupControlBarView()
        if (!usingSharedWebView) {
            loadContent(videoType)
        }
        setupAdCountdownView()

        // Full screen mode
        window.setFlags(
            WindowManager.LayoutParams.FLAG_FULLSCREEN,
            WindowManager.LayoutParams.FLAG_FULLSCREEN
        )

        // Hide navigation bar and make it sticky
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        or View.SYSTEM_UI_FLAG_FULLSCREEN
                        or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                )

        // Prevent screen from sleeping
        val powerManager = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(
            PowerManager.FULL_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
            "VLC:MoflexWakeLock"
        )
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupControlBarView() {
        val controlBar = findViewById<LinearLayout>(R.id.control_bar) ?: return
        val webView = webView ?: return

        webView.setOnTouchListener { _, event ->
            // If screen is locked, consume all touch events
            if (isScreenLocked) {
                return@setOnTouchListener true
            }

            if (event.action == MotionEvent.ACTION_DOWN) {
                // Toggle controls visibility
                if (controlBar.visibility == View.VISIBLE) {
                    // Hide controls with animation
                    controlBar.animate()
                        .alpha(0f)
                        .setDuration(300)
                        .withEndAction {
                            controlBar.visibility = View.GONE
                        }
                        .start()
                } else {
                    // Show controls with animation
                    controlBar.alpha = 0f
                    controlBar.visibility = View.VISIBLE
                    controlBar.animate()
                        .alpha(1f)
                        .setDuration(300)
                        .start()
                }
            }

            // Return false to allow the WebView to also handle the event
            false
        }
    }

    override fun onResume() {
        super.onResume()

        wakeLock?.let {
            if (!it.isHeld) {
                it.acquire(10 * 60 * 1000L) // 10 minutes
            }
        }

        webView?.onResume()

        // Resume scheduling ads when app is in foreground
        startPeriodicAdDisplay()

        // Resume memory cleanup
        memoryCleanupHandler?.let { handler ->
            memoryCleanupRunnable?.let { runnable ->
                handler.removeCallbacks(runnable)
                handler.postDelayed(runnable, MEMORY_CLEANUP_INTERVAL)
                Log.d(TAG, "📅 Resumed periodic memory cleanup")
            }
        }
    }

    override fun onPause() {
        super.onPause()

        wakeLock?.let {
            if (it.isHeld) {
                it.release()
            }
        }

        webView?.onPause()
    }

    /**
     * ANR PREVENTION: Monitor main thread for blocking issues
     */
    private fun startANRWatchdog() {
        lastMainThreadCheckTime = System.currentTimeMillis()

        // Create a background thread to monitor main thread
        Thread({
            while (!isFinishing) {
                try {
                    Thread.sleep(ANR_WATCHDOG_INTERVAL)

                    // Post a task to main thread to update timestamp
                    runOnUiThread { lastMainThreadCheckTime = System.currentTimeMillis() }

                    // Wait a bit and check if main thread responded
                    Thread.sleep(1000)

                    val timeSinceLastCheck = System.currentTimeMillis() - lastMainThreadCheckTime
                    if (timeSinceLastCheck > 3000) {
                        // Main thread has been blocked for more than 3 seconds
                        Log.e(TAG, "⚠️ POTENTIAL ANR DETECTED! Main thread blocked for ${timeSinceLastCheck}ms")
                        logThreadDump()
                    }
                } catch (e: InterruptedException) {
                    break
                }
            }
        }, "ANR-Watchdog").start()

        Log.d(TAG, "📊 ANR Watchdog started - monitoring main thread responsiveness")
    }

    /**
     * Log thread dump when potential ANR detected
     */
    private fun logThreadDump() {
        try {
            val allThreads = Thread.getAllStackTraces()
            Log.e(TAG, "=== THREAD DUMP (Potential ANR) ===")
            allThreads.forEach { (thread, stackTrace) ->
                if (thread.name == "main") {
                    Log.e(TAG, "Main Thread State: ${thread.state}")
                    stackTrace.forEach { element ->
                        Log.e(TAG, "  at $element")
                    }
                    return@forEach
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error logging thread dump: ${e.message}")
        }
    }

    /**
     * Setup periodic memory cleanup to prevent renderer crashes
     */
    private fun setupPeriodicMemoryCleanup() {
        memoryCleanupRunnable = object : Runnable {
            override fun run() {
                try {
                    Log.d(TAG, "🧹 Running periodic memory cleanup to prevent crashes")

                    webView?.let { wv ->
                        if (!isFinishing) {
                            // Non-invasive memory cleanup
                            wv.clearCache(false) // Clear memory cache only
                            wv.clearFormData()

                            // Request garbage collection
                            System.gc()

                            Log.d(TAG, "✅ Memory cleanup completed successfully")
                        }
                    }

                    // Schedule next cleanup if activity is still alive
                    if (!isFinishing) {
                        memoryCleanupHandler?.postDelayed(this, MEMORY_CLEANUP_INTERVAL)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error during periodic memory cleanup: ${e.message}")
                }
            }
        }

        // Start first cleanup after 10 minutes
        memoryCleanupRunnable?.let {
            memoryCleanupHandler?.postDelayed(it, MEMORY_CLEANUP_INTERVAL)
        }
        Log.d(TAG, "📅 Scheduled periodic memory cleanup every 10 minutes")
    }

    override fun onDestroy() {
        // Clean up timers and handlers
        adHandler?.removeCallbacks(adRunnable)
        adCountdownTimer?.cancel()

        // Stop memory cleanup
        memoryCleanupHandler?.let { handler ->
            memoryCleanupRunnable?.let { runnable ->
                handler.removeCallbacks(runnable)
            }
        }

        // Clean up WebView to prevent memory leaks
        if (usingSharedWebView) {
            SharedWebViewHolder.get()?.let { shared ->
                // Stop any ongoing loading
                shared.stopLoading()

                // Load blank page to release resources
                shared.loadUrl("about:blank")

                // Remove from container and park for reuse
                val parent = shared.parent
                if (parent == playerContainer) {
                    SharedWebViewHolder.park(applicationContext)
                }

                // Clear WebView content when user exits video
                if (isFinishing) {
                    Log.d(TAG, "Activity finishing - clearing WebView to free memory")
                    SharedWebViewHolder.clear()
                }
            }
        } else {
            webView?.let { wv ->
                // Dedicated WebView: proper cleanup sequence
                wv.stopLoading()
                wv.loadUrl("about:blank")
                wv.clearHistory()
                wv.clearCache(true)
                wv.destroy()
            }
        }

        webView = null
        super.onDestroy()
    }

    private fun setupTouchListener() {
        // Touch handling is done in setupControlBarView
    }

    private fun loadContent(videoType: String?) {
        val webView = webView ?: run {
            Log.e(TAG, "Cannot load content - WebView is null")
            return
        }

        val htmlContent = when {
            videoType == "youtube" || videoType == "short" -> {
                // YouTube embed template
                """
                <!DOCTYPE html>
                <html>
                <head>
                    <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
                    <style>
                        body { margin: 0; padding: 0; background: #000; height: 100vh; overflow: hidden; }
                        iframe { width: 100%; height: 100%; border: none; }
                    </style>
                </head>
                <body>
                    <iframe
                        src="https://www.youtube.com/embed/$mediaUrl?autoplay=1&enablejsapi=1&controls=1&fs=1"
                        allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture"
                        allowfullscreen
                    ></iframe>
                </body>
                </html>
                """.trimIndent()
            }
            else -> {
                // Custom media player template
                """
                <!DOCTYPE html>
                <html>
                <head>
                    <meta charset="UTF-8">
                    <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
                    <style>
                        body { margin: 0; padding: 0; background: #000; height: 100vh; overflow: hidden; }
                        iframe { width: 100%; height: 100%; border: none; }
                    </style>
                </head>
                <body>
                    <iframe
                        src="$mediaUrl"
                        allowfullscreen
                        allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture"
                    ></iframe>
                </body>
                </html>
                """.trimIndent()
            }
        }

        try {
            webView.loadDataWithBaseURL(extractBaseUrl(mediaUrl), htmlContent, "text/html", "UTF-8", null)
        } catch (e: Exception) {
            Log.e(TAG, "Error loading content into WebView: ${e.message}", e)
        }
    }

    private fun setupAdCountdownView() {
        // Create countdown container
        adCountdownContainer = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.BOTTOM or Gravity.END
                leftMargin = 24
                bottomMargin = 24
            }
            setPadding(16, 8, 16, 8)
            setBackgroundColor(0xCC000000.toInt())
            visibility = View.GONE
        }

        // Create countdown text view
        adCountdownText = TextView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.CENTER
            }
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 14f
            text = "${getString(R.string.ad_will_play_in)}3"
        }

        adCountdownContainer?.addView(adCountdownText)

        // Add to root view
        val rootView = findViewById<FrameLayout>(android.R.id.content)
        rootView.addView(adCountdownContainer)
    }

    private fun showAdWithCountdown() {
        // Skip ads on API < 23
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.M) {
            return
        }

        if (mInterstitialAd == null) {
            loadInterstitialAd()
            return
        }

        // Show the countdown container
        adCountdownContainer?.visibility = View.VISIBLE
        isAdCountdownVisible = true

        // Start the countdown
        adCountdownTimer = object : CountDownTimer(3000, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                val secondsRemaining = (millisUntilFinished / 1000) + 1
                adCountdownText?.text = "${getString(R.string.ad_will_play_in)}$secondsRemaining"
            }

            override fun onFinish() {
                // Hide the countdown
                adCountdownContainer?.visibility = View.GONE
                isAdCountdownVisible = false

                // Show the ad
                mInterstitialAd?.show(this@MoflexPlayerActivity) ?: loadInterstitialAd()
            }
        }.start()
    }

    private val adRunnable = object : Runnable {
        override fun run() {
            showTimedInterstitialAd()
            // Schedule next ad
            adHandler?.postDelayed(this, adInterval)
        }
    }

    private fun startPeriodicAdDisplay() {
        // Remove any existing callbacks
        adHandler?.removeCallbacks(adRunnable)
        // Start periodic display
        adHandler?.postDelayed(adRunnable, adInterval)
    }

    private fun showTimedInterstitialAd() {
        // Don't interrupt user if they're actively interacting
        if (isUserInteracting()) {
            Log.d(TAG, "User interacting - delaying ad for 30 seconds")
            adHandler?.postDelayed(adRunnable, 30000)
            return
        }

        // Show ad immediately without countdown for better experience
        if (mInterstitialAd != null) {
            showInterstitialAd(OnAdClosedListener {
                Log.d(TAG, "Periodic ad completed successfully")
            })
        } else {
            loadInterstitialAd()
        }
    }

    private fun isUserInteracting(): Boolean {
        return isBackButtonVisible || isAdCountdownVisible || adCountdownTimer != null
    }

    private fun setupWebView() {
        val webView = webView ?: run {
            Log.e(TAG, "setupWebView called but webView is null")
            return
        }

        // Only setup clients if not using shared WebView
        if (!usingSharedWebView) {
            val webSettings = webView.settings
            webSettings.javaScriptEnabled = true
            webSettings.domStorageEnabled = true
            webSettings.allowFileAccess = true
            webSettings.mediaPlaybackRequiresUserGesture = false
            webSettings.useWideViewPort = true
            webSettings.loadWithOverviewMode = true
            webSettings.allowContentAccess = true
            webSettings.allowFileAccessFromFileURLs = true
            webSettings.allowUniversalAccessFromFileURLs = true
            webSettings.setSupportMultipleWindows(true)
            webSettings.javaScriptCanOpenWindowsAutomatically = true
            webSettings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            webSettings.userAgentString = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/91.0.4472.124 Safari/537.36"

            @Suppress("DEPRECATION")
            webSettings.setRenderPriority(WebSettings.RenderPriority.HIGH)
            webSettings.layoutAlgorithm = WebSettings.LayoutAlgorithm.TEXT_AUTOSIZING
            @Suppress("DEPRECATION")
            webSettings.setEnableSmoothTransition(true)

            webView.webViewClient = VideoWebViewClient(this)
            webView.webChromeClient = VideoWebChromeClient()

            webView.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        } else {
            // Even for shared WebView, set our crash handler
            webView.webViewClient = VideoWebViewClient(this)
            webView.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        }
    }

    /**
     * Static WebViewClient to avoid memory leaks
     */
    private class VideoWebViewClient(activity: MoflexPlayerActivity) : WebViewClient() {
        private val activityRef = java.lang.ref.WeakReference(activity)

        override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
            url?.let { view?.loadUrl(it) }
            return true
        }

        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            super.onPageStarted(view, url, favicon)
            Log.d(TAG, "Loading started: $url")
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            super.onPageFinished(view, url)
            Log.d(TAG, "Loading finished: $url")
        }

        @Deprecated("Deprecated in Java")
        override fun onReceivedError(view: WebView?, errorCode: Int, description: String?, failingUrl: String?) {
            Log.e(TAG, "Error: $description")
        }

        override fun onRenderProcessGone(view: WebView?, detail: android.webkit.RenderProcessGoneDetail?): Boolean {
            // CRITICAL FIX: Handle WebView renderer crashes gracefully
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O && detail != null) {
                Log.e(TAG, "⚠️ WebView render process crashed - " +
                        "didCrash: ${detail.didCrash()}, " +
                        "rendererPriority: ${detail.rendererPriorityAtExit()}")
            } else {
                Log.e(TAG, "⚠️ WebView render process crashed (details unavailable on API < 26)")
            }

            // Remove crashed WebView from parent
            view?.let { wv ->
                (wv.parent as? ViewGroup)?.let { parent ->
                    try {
                        parent.removeView(wv)
                    } catch (e: Exception) {
                        Log.e(TAG, "Error removing crashed WebView: ${e.message}")
                    }
                }

                // Destroy corrupted WebView
                try {
                    wv.destroy()
                } catch (e: Exception) {
                    Log.e(TAG, "Error destroying crashed WebView: ${e.message}")
                }
            }

            // Destroy shared instance if applicable
            try {
                SharedWebViewHolder.destroy()
            } catch (e: Exception) {
                Log.e(TAG, "Error destroying shared WebView: ${e.message}")
            }

            // Show user-friendly error
            activityRef.get()?.let { activity ->
                if (!activity.isFinishing) {
                    activity.runOnUiThread {
                        try {
                            Toast.makeText(
                                activity,
                                "Video player crashed due to memory issues. Please try again.",
                                Toast.LENGTH_LONG
                            ).show()

                            Handler(Looper.getMainLooper()).postDelayed({
                                if (!activity.isFinishing) {
                                    activity.finish()
                                }
                            }, 2000)
                        } catch (e: Exception) {
                            Log.e(TAG, "Error showing crash toast: ${e.message}")
                            activity.finish()
                        }
                    }
                }
            }

            // Return true to indicate we handled the crash
            Log.i(TAG, "✅ Crash handled gracefully - app will not crash")
            return true
        }
    }

    /**
     * Static WebChromeClient
     */
    private class VideoWebChromeClient : WebChromeClient() {
        override fun onProgressChanged(view: WebView?, newProgress: Int) {
            Log.d(TAG, "Loading progress: $newProgress%")
        }
    }

    private fun loadInterstitialAd() {
        // AdMob requires API 23+, skip on older devices
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.M) {
            Log.w(TAG, "AdMob requires API 23+, skipping ads on API ${android.os.Build.VERSION.SDK_INT}")
            return
        }

        // Don't load if ad exists, is loading, or too soon since last load
        if (mInterstitialAd != null || isAdLoading ||
            System.currentTimeMillis() - lastAdLoadTime < Credentials.MIN_AD_LOAD_INTERVAL) {
            return
        }

        Log.d(TAG, "Loading ad with fallback system")
        isAdLoading = true
        lastAdLoadTime = System.currentTimeMillis()

        try {
            AdUnitRotation.loadOptimalWithFallback(this, "MoflexPlayerActivity",
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(interstitialAd: InterstitialAd) {
                        isAdLoading = false
                        mInterstitialAd = interstitialAd
                        setupFullScreenContentCallback(interstitialAd)

                        adTracker?.trackAdLoad("MoflexPlayer_Optimal", "MoflexPlayerActivity", true)
                        Log.i(TAG, "✅ Ad loaded successfully with fallback system")
                    }

                    override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                        isAdLoading = false
                        mInterstitialAd = null

                        adTracker?.trackAdLoad("MoflexPlayer_Optimal", "MoflexPlayerActivity", false)
                        Log.e(TAG, "❌ All fallback units failed: ${loadAdError.code} - ${loadAdError.message}")
                    }
                }
            )

            adTracker?.trackAdRequest("MoflexPlayer_Optimal", "MoflexPlayerActivity")
        } catch (e: OutOfMemoryError) {
            Log.e(TAG, "Out of memory while loading ad: ${e.message}")
            isAdLoading = false
            System.gc()
        } catch (e: Exception) {
            Log.e(TAG, "Error loading ad: ${e.message}")
            isAdLoading = false
        }
    }

    private fun setupFullScreenContentCallback(interstitialAd: InterstitialAd) {
        interstitialAd.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                mInterstitialAd = null
                // Don't close activity - user wants to continue watching
                Handler(Looper.getMainLooper()).postDelayed({
                    if (!isFinishing) {
                        loadInterstitialAd()
                    }
                }, Credentials.MIN_AD_LOAD_INTERVAL)
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                mInterstitialAd = null
                Log.w(TAG, "Ad failed to show: ${adError.message}")
            }
        }
    }

    fun showInterstitialAd(onAdClosedListener: OnAdClosedListener) {
        // Check if enough time has passed since last ad show
        if (System.currentTimeMillis() - lastAdShowTime < Credentials.MIN_AD_SHOW_INTERVAL) {
            onAdClosedListener.onAdClosed()
            return
        }

        mInterstitialAd?.let { ad ->
            ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdDismissedFullScreenContent() {
                    mInterstitialAd = null
                    lastAdShowTime = System.currentTimeMillis()
                    onAdClosedListener.onAdClosed()

                    Handler(Looper.getMainLooper()).postDelayed({
                        if (!isFinishing) {
                            loadInterstitialAd()
                        }
                    }, Credentials.MIN_AD_LOAD_INTERVAL)
                }

                override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                    mInterstitialAd = null
                    Log.w(TAG, "Ad failed to show: ${adError.message}")
                    onAdClosedListener.onAdClosed()
                    if (!isFinishing) {
                        loadInterstitialAd()
                    }
                }
            }

            try {
                ad.show(this)
                Log.d(TAG, "Attempting to show interstitial ad immediately")
            } catch (e: Exception) {
                Log.e(TAG, "Exception showing ad: ${e.message}")
                adTracker?.trackAdShow("MoflexPlayer_Optimal", "MoflexPlayerActivity", false)
                onAdClosedListener.onAdClosed()
                if (!isFinishing) {
                    loadInterstitialAd()
                }
            }
        } ?: run {
            Log.w(TAG, "No ad available - continuing playback and loading for next time")
            onAdClosedListener.onAdClosed()
            if (!isAdLoading && !isFinishing) {
                loadInterstitialAd()
            }
        }
    }

    private fun toggleScreenLock() {
        isScreenLocked = !isScreenLocked

        val controlBar = findViewById<LinearLayout>(R.id.control_bar)

        if (isScreenLocked) {
            // Lock the screen
            lockButton?.setImageResource(R.drawable.ic_moflex_lock)

            // Keep control bar visible so user can unlock
            controlBar?.let {
                it.visibility = View.VISIBLE
                it.alpha = 1f
            }
        } else {
            // Unlock the screen
            lockButton?.setImageResource(R.drawable.ic_moflex_lock_open)
        }
    }

    private fun extractBaseUrl(url: String?): String? {
        if (url.isNullOrEmpty()) return null

        return try {
            val uri = Uri.parse(url)
            val scheme = uri.scheme  // "http" or "https"
            val host = uri.host      // domain

            if (scheme != null && host != null) {
                val port = uri.port
                if (port != -1) {
                    "$scheme://$host:$port"
                } else {
                    "$scheme://$host"
                }
            } else {
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing URL: ${e.message}")
            null
        }
    }
}

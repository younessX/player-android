/*****************************************************************************
 * MoflexPreviewDialog.kt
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

import android.app.Dialog
import android.content.DialogInterface
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewParent
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.fragment.app.DialogFragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import org.videolan.vlc.R
import org.videolan.vlc.gui.moflex.interfaces.OnAdClosedListener
import org.videolan.vlc.gui.moflex.utils.AdUnitRotation
import org.videolan.vlc.gui.moflex.utils.Credentials
import org.videolan.vlc.gui.moflex.utils.SharedWebViewHolder

/**
 * Dialog for previewing and selecting video sources
 * Shows embedded WebView preview with server/plugin selection
 */
class MoflexPreviewDialog : DialogFragment() {

    // UI Components
    private var previewContainer: FrameLayout? = null
    private var sharedWebView: WebView? = null
    private var previewProgressBar: ProgressBar? = null
    private var fullScreenButton: Button? = null
    private var closeButton: ImageView? = null
    private var statusText: TextView? = null

    // Server selection
    private var serverCard: View? = null
    private var serverRecyclerView: RecyclerView? = null
    private var serverLeftArrow: ImageView? = null
    private var serverRightArrow: ImageView? = null

    // Ad integration
    private var mInterstitialAd: InterstitialAd? = null
    private var isAdLoading = false
    private var lastAdLoadTime: Long = 0
    private var lastAdShowTime: Long = 0

    // Content data
    private var mediaUrl: String? = null
    private var contentType: String? = null  // "movie" or "series"
    private var contentId: Int = 0
    private var title: String? = null
    private var posterPath: String? = null

    // For series
    private var season: String? = null
    private var episode: String? = null

    // Server/provider selection
    private var servers: List<ServerOption>? = null
    private var selectedServerIndex: Int = 0
    private var serverAdapter: ServerAdapter? = null

    // Track if we're launching full-screen to prevent stopping WebView
    private var isLaunchingFullScreen = false

    companion object {
        private const val TAG = "MoflexPreviewDialog"

        private const val ARG_MEDIA_URL = "media_url"
        private const val ARG_CONTENT_TYPE = "content_type"
        private const val ARG_CONTENT_ID = "content_id"
        private const val ARG_TITLE = "title"
        private const val ARG_POSTER_PATH = "poster_path"
        private const val ARG_SEASON = "season"
        private const val ARG_EPISODE = "episode"
        private const val ARG_SERVERS = "servers"

        /**
         * Create new instance for movie preview
         */
        @JvmStatic
        fun newInstanceForMovie(
            mediaUrl: String,
            movieId: Int,
            title: String?,
            posterPath: String?,
            servers: ArrayList<ServerOption>? = null
        ): MoflexPreviewDialog {
            return MoflexPreviewDialog().apply {
                arguments = Bundle().apply {
                    putString(ARG_MEDIA_URL, mediaUrl)
                    putString(ARG_CONTENT_TYPE, "movie")
                    putInt(ARG_CONTENT_ID, movieId)
                    putString(ARG_TITLE, title)
                    putString(ARG_POSTER_PATH, posterPath)
                    putParcelableArrayList(ARG_SERVERS, servers)
                }
            }
        }

        /**
         * Create new instance for series preview
         */
        @JvmStatic
        fun newInstanceForSeries(
            mediaUrl: String,
            seriesId: Int,
            season: String,
            episode: String,
            title: String?,
            posterPath: String?,
            servers: ArrayList<ServerOption>? = null
        ): MoflexPreviewDialog {
            return MoflexPreviewDialog().apply {
                arguments = Bundle().apply {
                    putString(ARG_MEDIA_URL, mediaUrl)
                    putString(ARG_CONTENT_TYPE, "series")
                    putInt(ARG_CONTENT_ID, seriesId)
                    putString(ARG_SEASON, season)
                    putString(ARG_EPISODE, episode)
                    putString(ARG_TITLE, title)
                    putString(ARG_POSTER_PATH, posterPath)
                    putParcelableArrayList(ARG_SERVERS, servers)
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setStyle(STYLE_NO_TITLE, R.style.Theme_VLC)

        // Extract arguments
        arguments?.let {
            mediaUrl = it.getString(ARG_MEDIA_URL)
            contentType = it.getString(ARG_CONTENT_TYPE)
            contentId = it.getInt(ARG_CONTENT_ID)
            title = it.getString(ARG_TITLE)
            posterPath = it.getString(ARG_POSTER_PATH)
            season = it.getString(ARG_SEASON)
            episode = it.getString(ARG_EPISODE)
            servers = it.getParcelableArrayList(ARG_SERVERS)
        }

        // Load ad if API 23+
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            loadInterstitialAd()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.dialog_moflex_preview, container, false)

        // Initialize views
        previewContainer = view.findViewById(R.id.previewContainer)
        previewProgressBar = view.findViewById(R.id.previewProgressBar)
        fullScreenButton = view.findViewById(R.id.fullScreenButton)
        closeButton = view.findViewById(R.id.closeButton)
        statusText = view.findViewById(R.id.statusText)
        serverCard = view.findViewById(R.id.serverCard)
        serverRecyclerView = view.findViewById(R.id.serverRecyclerView)
        serverLeftArrow = view.findViewById(R.id.serverLeftArrow)
        serverRightArrow = view.findViewById(R.id.serverRightArrow)

        // Setup click listeners
        setupClickListeners()

        // Setup server selection if servers provided
        setupServerSelection()

        // Attach shared WebView and load preview
        attachSharedWebViewToPreview()

        return view
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.let {
            it.setLayout(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            it.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        }
    }

    override fun onResume() {
        super.onResume()
        attachSharedWebViewToPreview()
    }

    override fun onDestroyView() {
        parkSharedWebViewIfIdle()
        previewContainer = null
        previewProgressBar = null
        super.onDestroyView()
    }

    override fun onDismiss(dialog: DialogInterface) {
        parkSharedWebViewIfIdle()
        super.onDismiss(dialog)

        // Finish the activity when dialog is dismissed to return to Moflex app
        Log.d(TAG, "🔙 Dialog dismissed - finishing activity to return to Moflex app")
        activity?.finish()
    }

    /**
     * Setup click listeners for UI components
     */
    private fun setupClickListeners() {
        closeButton?.setOnClickListener {
            dismiss()
        }

        fullScreenButton?.setOnClickListener {
            launchFullScreen()
        }
    }

    /**
     * Setup server selection RecyclerView
     */
    private fun setupServerSelection() {
        Log.d(TAG, "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
        Log.d(TAG, "🔧 Setting up server selection")
        Log.d(TAG, "  Servers field: ${servers?.size ?: "null"}")

        val serverList = servers
        if (serverList.isNullOrEmpty()) {
            // No servers provided, hide the server selection card
            Log.w(TAG, "⚠️ No servers provided - hiding server card")
            serverCard?.visibility = View.GONE
            return
        }

        Log.d(TAG, "✅ Servers available: ${serverList.size}")
        serverList.forEachIndexed { index, server ->
            Log.d(TAG, "  [$index] ${server.name}")
        }

        // Show server selection card
        val card = serverCard
        if (card == null) {
            Log.e(TAG, "❌ serverCard is NULL!")
            return
        }

        card.visibility = View.VISIBLE
        Log.d(TAG, "📺 Server card visibility set to VISIBLE")

        // Force layout on card
        card.requestLayout()

        // Log card dimensions after layout
        card.post {
            Log.d(TAG, "📐 Server card dimensions: ${card.width}x${card.height}")
            Log.d(TAG, "📐 Server card visibility: ${card.visibility}")

            if (card.width == 0 || card.height == 0) {
                Log.e(TAG, "❌ Server card has ZERO dimensions! Parent dialog might have layout issues")
                Log.d(TAG, "   Card layoutParams: ${card.layoutParams?.width}x${card.layoutParams?.height}")
            }
        }

        // Setup RecyclerView
        if (serverRecyclerView == null) {
            Log.e(TAG, "❌ serverRecyclerView is NULL!")
        } else {
            Log.d(TAG, "✅ serverRecyclerView found")
        }

        serverRecyclerView?.apply {
            // Ensure visibility
            visibility = View.VISIBLE

            // Set layout manager first
            val layoutMgr = LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false)
            layoutManager = layoutMgr

            // Create and set adapter
            serverAdapter = ServerAdapter(serverList, selectedServerIndex) { server, index ->
                onServerSelected(server, index)
            }
            adapter = serverAdapter
            Log.d(TAG, "♻️ RecyclerView adapter set with ${serverList.size} items")

            // Setup scroll listener to update arrow visibility
            addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                    updateArrowVisibility()
                }
            })

            // Force measure and layout
            requestLayout()

            // Log dimensions and setup arrows after layout
            post {
                Log.d(TAG, "📐 RecyclerView dimensions: ${width}x${height}")
                Log.d(TAG, "📐 RecyclerView visibility: $visibility")
                Log.d(TAG, "📐 RecyclerView child count: ${childCount}")
                Log.d(TAG, "📐 RecyclerView adapter item count: ${adapter?.itemCount}")

                // Setup arrow visibility after layout
                updateArrowVisibility()
            }
        }

        // Setup arrow click listeners
        setupArrowListeners()

        Log.d(TAG, "✅ Server selection setup complete with ${serverList.size} servers")
        Log.d(TAG, "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
    }

    /**
     * Setup click listeners for navigation arrows
     */
    private fun setupArrowListeners() {
        serverLeftArrow?.setOnClickListener {
            // Click on previous provider
            val serverList = servers
            if (serverList != null && selectedServerIndex > 0) {
                val previousIndex = selectedServerIndex - 1
                val previousServer = serverList[previousIndex]
                Log.d(TAG, "⬅️ Auto-clicking previous provider: ${previousServer.name}")

                // Simulate click on the previous provider
                serverAdapter?.setSelectedPosition(previousIndex)
                onServerSelected(previousServer, previousIndex)

                // Scroll to show the selected item
                serverRecyclerView?.smoothScrollToPosition(previousIndex)
            }
        }

        serverRightArrow?.setOnClickListener {
            // Click on next provider
            val serverList = servers
            if (serverList != null && selectedServerIndex < serverList.size - 1) {
                val nextIndex = selectedServerIndex + 1
                val nextServer = serverList[nextIndex]
                Log.d(TAG, "➡️ Auto-clicking next provider: ${nextServer.name}")

                // Simulate click on the next provider
                serverAdapter?.setSelectedPosition(nextIndex)
                onServerSelected(nextServer, nextIndex)

                // Scroll to show the selected item
                serverRecyclerView?.smoothScrollToPosition(nextIndex)
            }
        }
    }

    /**
     * Update arrow visibility based on scroll position
     */
    private fun updateArrowVisibility() {
        val recyclerView = serverRecyclerView ?: return
        val layoutManager = recyclerView.layoutManager as? LinearLayoutManager ?: return

        // Get scroll positions
        val firstVisiblePosition = layoutManager.findFirstCompletelyVisibleItemPosition()
        val lastVisiblePosition = layoutManager.findLastCompletelyVisibleItemPosition()
        val itemCount = recyclerView.adapter?.itemCount ?: 0

        // Hide left arrow if at start
        serverLeftArrow?.visibility = if (firstVisiblePosition == 0) {
            View.GONE
        } else {
            View.VISIBLE
        }

        // Hide right arrow if at end
        serverRightArrow?.visibility = if (lastVisiblePosition == itemCount - 1) {
            View.GONE
        } else {
            View.VISIBLE
        }

        Log.d(TAG, "🔄 Arrow visibility updated - Left: ${serverLeftArrow?.visibility}, Right: ${serverRightArrow?.visibility}")
    }

    /**
     * Handle server selection
     */
    private fun onServerSelected(server: ServerOption, index: Int) {
        if (index == selectedServerIndex) {
            Log.d(TAG, "Server already selected: ${server.name}")
            return
        }

        Log.d(TAG, "Switching to server: ${server.name}")
        selectedServerIndex = index
        mediaUrl = server.mediaUrl

        // Reload content with new server URL
        loadContent(server.mediaUrl)
    }

    /**
     * Attach shared WebView to preview container
     */
    private fun attachSharedWebViewToPreview() {
        if (previewContainer == null || !isAdded) return

        try {
            sharedWebView = SharedWebViewHolder.obtain(requireContext())
            previewContainer?.let { container ->
                SharedWebViewHolder.attachTo(requireContext(), container)
                container.visibility = View.VISIBLE
            }

            sharedWebView?.let { wv ->
                configurePreviewWebView(wv)
                wv.onResume()
                wv.resumeTimers()
            }

            // Load the media URL
            mediaUrl?.let { loadContent(it) }

            previewProgressBar?.visibility = View.GONE
        } catch (e: Exception) {
            Log.e(TAG, "Failed to attach shared WebView to preview", e)
        }
    }

    /**
     * Configure WebView for preview playback
     */
    private fun configurePreviewWebView(webView: WebView) {
        webView.webViewClient = PreviewWebViewClient(this)
        webView.webChromeClient = PreviewWebChromeClient()
    }

    /**
     * Load media content into WebView
     */
    private fun loadContent(mediaUrl: String) {
        val htmlContent = """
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

        try {
            sharedWebView?.loadDataWithBaseURL(
                extractBaseUrl(mediaUrl),
                htmlContent,
                "text/html",
                "UTF-8",
                null
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error loading content into WebView: ${e.message}", e)
        }
    }

    /**
     * Park shared WebView when idle to allow reuse
     */
    private fun parkSharedWebViewIfIdle() {
        val webView = SharedWebViewHolder.get() ?: return

        val parent = webView.parent
        if (parent == previewContainer || parent == null) {
            // If we're launching full-screen, DON'T stop the WebView!
            // Just detach it so full-screen can take over seamlessly
            if (!isLaunchingFullScreen) {
                webView.stopLoading()
                webView.onPause()
                webView.pauseTimers()
            } else {
                Log.d(TAG, "🎬 Transitioning to full-screen - keeping WebView alive")
            }

            // Park for reuse (will be picked up by fullscreen activity)
            SharedWebViewHolder.park(requireContext().applicationContext)
        }

        sharedWebView = null
    }

    /**
     * Launch full screen player
     */
    private fun launchFullScreen() {
        // Show ad if available
        if (mInterstitialAd != null && canShowAd()) {
            showInterstitialAd {
                startFullScreenPlayer()
            }
        } else {
            startFullScreenPlayer()
        }
    }

    /**
     * Start full screen player activity
     */
    private fun startFullScreenPlayer() {
        // Set flag to prevent stopping WebView during transition
        isLaunchingFullScreen = true

        mediaUrl?.let { url ->
            MoflexPlayerActivity.start(
                context = requireContext(),
                url = url,
                videoType = contentType ?: "movie",
                title = title,
                posterPath = posterPath,
                useSharedWebView = true  // Continue seamlessly from preview
            )
        }
        dismiss()
    }

    /**
     * Load interstitial ad
     */
    private fun loadInterstitialAd() {
        // AdMob requires API 23+
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.M) {
            return
        }

        // Don't load if already loading or too soon
        if (isAdLoading || mInterstitialAd != null ||
            System.currentTimeMillis() - lastAdLoadTime < Credentials.MIN_AD_LOAD_INTERVAL) {
            return
        }

        Log.d(TAG, "Loading interstitial ad")
        isAdLoading = true
        lastAdLoadTime = System.currentTimeMillis()

        try {
            AdUnitRotation.loadOptimalWithFallback(
                requireActivity(),
                "MoflexPreviewDialog",
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(interstitialAd: InterstitialAd) {
                        isAdLoading = false
                        mInterstitialAd = interstitialAd
                        setupFullScreenContentCallback(interstitialAd)
                        Log.i(TAG, "✅ Ad loaded successfully")
                    }

                    override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                        isAdLoading = false
                        mInterstitialAd = null
                        Log.e(TAG, "❌ Ad failed to load: ${loadAdError.code} - ${loadAdError.message}")
                    }
                }
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error loading ad: ${e.message}")
            isAdLoading = false
        }
    }

    /**
     * Setup full screen content callback for ad
     */
    private fun setupFullScreenContentCallback(interstitialAd: InterstitialAd) {
        interstitialAd.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                mInterstitialAd = null
                // Reload ad for next time
                Handler(Looper.getMainLooper()).postDelayed({
                    if (isAdded) {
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

    /**
     * Show interstitial ad
     */
    private fun showInterstitialAd(onAdClosed: OnAdClosedListener) {
        if (!canShowAd()) {
            onAdClosed.onAdClosed()
            return
        }

        mInterstitialAd?.let { ad ->
            ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdDismissedFullScreenContent() {
                    mInterstitialAd = null
                    lastAdShowTime = System.currentTimeMillis()
                    onAdClosed.onAdClosed()

                    Handler(Looper.getMainLooper()).postDelayed({
                        if (isAdded) {
                            loadInterstitialAd()
                        }
                    }, Credentials.MIN_AD_LOAD_INTERVAL)
                }

                override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                    mInterstitialAd = null
                    Log.w(TAG, "Ad failed to show: ${adError.message}")
                    onAdClosed.onAdClosed()
                    if (isAdded) {
                        loadInterstitialAd()
                    }
                }
            }

            try {
                ad.show(requireActivity())
                Log.d(TAG, "Showing interstitial ad")
            } catch (e: Exception) {
                Log.e(TAG, "Exception showing ad: ${e.message}")
                onAdClosed.onAdClosed()
            }
        } ?: run {
            Log.w(TAG, "No ad available")
            onAdClosed.onAdClosed()
        }
    }

    /**
     * Check if enough time has passed to show another ad
     */
    private fun canShowAd(): Boolean {
        return System.currentTimeMillis() - lastAdShowTime >= Credentials.MIN_AD_SHOW_INTERVAL
    }

    /**
     * Extract base URL from media URL
     */
    private fun extractBaseUrl(url: String?): String? {
        if (url.isNullOrEmpty()) return null

        return try {
            val uri = Uri.parse(url)
            val scheme = uri.scheme
            val host = uri.host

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

    /**
     * Static WebViewClient to avoid memory leaks
     */
    private class PreviewWebViewClient(dialog: MoflexPreviewDialog) : WebViewClient() {
        private val dialogRef = java.lang.ref.WeakReference(dialog)

        override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
            url?.let { view?.loadUrl(it) }
            return true
        }

        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            super.onPageStarted(view, url, favicon)
            dialogRef.get()?.previewProgressBar?.visibility = View.VISIBLE
            Log.d(TAG, "Loading started: $url")
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            super.onPageFinished(view, url)
            dialogRef.get()?.previewProgressBar?.visibility = View.GONE
            Log.d(TAG, "Loading finished: $url")
        }

        @Deprecated("Deprecated in Java")
        override fun onReceivedError(
            view: WebView?,
            errorCode: Int,
            description: String?,
            failingUrl: String?
        ) {
            Log.e(TAG, "Error: $description")
        }

        override fun onRenderProcessGone(
            view: WebView?,
            detail: android.webkit.RenderProcessGoneDetail?
        ): Boolean {
            // Handle WebView renderer crashes gracefully
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O && detail != null) {
                Log.e(TAG, "⚠️ WebView render process crashed - " +
                        "didCrash: ${detail.didCrash()}, " +
                        "rendererPriority: ${detail.rendererPriorityAtExit()}")
            } else {
                Log.e(TAG, "⚠️ WebView render process crashed")
            }

            // Remove and destroy crashed WebView
            view?.let { wv ->
                (wv.parent as? ViewGroup)?.removeView(wv)
                try {
                    wv.destroy()
                } catch (e: Exception) {
                    Log.e(TAG, "Error destroying crashed WebView: ${e.message}")
                }
            }

            // Destroy shared instance
            try {
                SharedWebViewHolder.destroy()
            } catch (e: Exception) {
                Log.e(TAG, "Error destroying shared WebView: ${e.message}")
            }

            // Show error and close dialog
            dialogRef.get()?.let { dialog ->
                if (dialog.isAdded) {
                    dialog.activity?.runOnUiThread {
                        android.widget.Toast.makeText(
                            dialog.requireContext(),
                            "Preview crashed. Please try again.",
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                        dialog.dismiss()
                    }
                }
            }

            return true  // Handled gracefully
        }
    }

    /**
     * Static WebChromeClient
     */
    private class PreviewWebChromeClient : WebChromeClient() {
        override fun onProgressChanged(view: WebView?, newProgress: Int) {
            Log.d(TAG, "Loading progress: $newProgress%")
        }
    }
}

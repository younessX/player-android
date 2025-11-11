/*****************************************************************************
 * SharedWebViewHolder.kt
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

package org.videolan.vlc.gui.moflex.utils

import android.content.Context
import android.content.MutableContextWrapper
import android.os.Build
import android.util.Log
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView

/**
 * Manages a singleton WebView instance for video playback to enable smooth
 * preview-to-fullscreen transitions while preventing memory leaks.
 *
 * MEMORY MANAGEMENT:
 * - Provides clear() to remove accumulated DOM/JavaScript between videos
 * - Provides destroy() to free all WebView resources
 * - Provides destroyIfIdle() for automatic cleanup during low memory
 *
 * Best Practices Applied:
 * - Proper lifecycle management
 * - Memory leak prevention
 * - Aggressive cleanup on low memory
 * - Always uses application context to avoid Activity leaks
 */
object SharedWebViewHolder {
    private const val TAG = "SharedWebViewHolder"
    private var sWebView: WebView? = null
    private var lastUsedTime: Long = 0
    private const val IDLE_TIMEOUT_MS = 5 * 60 * 1000L // 5 minutes

    @Synchronized
    fun obtain(context: Context?): WebView? {
        if (context == null) {
            Log.e(TAG, "obtain() called with null context")
            return null
        }

        if (sWebView == null) {
            try {
                // Important: base context is application so we don't leak Activities.
                val appContext = context.applicationContext ?: context

                val mctx = MutableContextWrapper(appContext)
                sWebView = WebView(mctx)
                configure(sWebView)
                Log.d(TAG, "Created new shared WebView instance")
            } catch (e: Exception) {
                Log.e(TAG, "Error creating WebView: ${e.message}", e)
                sWebView = null
                return null
            }
        }

        // Validate WebView is still usable
        if (!isWebViewValid(sWebView)) {
            Log.w(TAG, "WebView became invalid, recreating")
            sWebView = null
            return obtain(context) // Recursive call to recreate
        }

        setBaseContext(context)
        lastUsedTime = System.currentTimeMillis() // Track usage for idle detection
        return sWebView
    }

    @Synchronized
    fun attachTo(context: Context?, container: ViewGroup?) {
        if (container == null) {
            Log.e(TAG, "attachTo() called with null container")
            return
        }

        val wv = obtain(context) ?: run {
            Log.e(TAG, "Failed to obtain WebView for attachment")
            return
        }

        try {
            val parent = wv.parent as? ViewGroup
            parent?.removeView(wv)

            container.addView(wv, ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            ))
            Log.d(TAG, "WebView attached to container successfully")
        } catch (e: Exception) {
            Log.e(TAG, "Error attaching WebView to container: ${e.message}", e)
        }
    }

    @Synchronized
    fun get(): WebView? = sWebView

    @Synchronized
    fun park(appContext: Context?) {
        if (sWebView == null) return
        setBaseContext(appContext)
        val parent = sWebView?.parent as? ViewGroup
        parent?.removeView(sWebView)
        // Keep the instance alive for later reuse (no destroy here).
        lastUsedTime = System.currentTimeMillis()
    }

    /**
     * Clear WebView content to free memory while keeping the instance alive.
     * This removes accumulated DOM, JavaScript contexts, and cache.
     * Call this between videos to prevent memory accumulation.
     *
     * WHEN TO USE:
     * - After user finishes watching a video
     * - When system signals low memory (onTrimMemory)
     * - Before loading a new video
     */
    @Synchronized
    fun clear() {
        if (sWebView == null) {
            Log.d(TAG, "clear() called but WebView is null - nothing to clear")
            return
        }

        if (!isWebViewValid(sWebView)) {
            Log.w(TAG, "clear() called but WebView is invalid - destroying instead")
            destroy()
            return
        }

        try {
            Log.d(TAG, "Clearing WebView content to free memory")

            sWebView?.let { webView ->
                // Stop any ongoing loading to prevent crashes
                webView.stopLoading()

                // Load blank page to clear DOM tree
                webView.loadUrl("about:blank")

                // Clear all cached content
                webView.clearHistory()
                webView.clearCache(true)  // true = also clear disk cache
                webView.clearFormData()
            }

            Log.d(TAG, "WebView cleared successfully")
        } catch (e: Exception) {
            Log.e(TAG, "Error clearing WebView: ${e.message}", e)
            // If clearing fails, WebView might be corrupted - destroy it
            Log.w(TAG, "Destroying corrupted WebView")
            destroy()
        }
    }

    /**
     * Destroy the WebView if it has been idle for too long.
     * Call this from Application.onTrimMemory() when system needs memory.
     *
     * WHEN TO USE:
     * - ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN (app backgrounded)
     * - ComponentCallbacks2.TRIM_MEMORY_BACKGROUND (system needs memory)
     */
    @Synchronized
    fun destroyIfIdle() {
        if (sWebView == null) {
            Log.d(TAG, "destroyIfIdle() called but WebView already null")
            return
        }

        val idleTime = System.currentTimeMillis() - lastUsedTime
        if (idleTime > IDLE_TIMEOUT_MS) {
            Log.d(TAG, "WebView idle for ${idleTime / 1000}s - destroying to free memory")
            destroy()
        } else {
            Log.d(TAG, "WebView not idle enough (${idleTime / 1000}s) - keeping alive")
        }
    }

    /**
     * Completely destroy the WebView and free all resources.
     * This is irreversible - a new WebView will be created on next obtain().
     *
     * WHEN TO USE:
     * - ComponentCallbacks2.TRIM_MEMORY_COMPLETE (system critically low on memory)
     * - App is being destroyed
     * - WebView has been idle for extended period
     */
    @Synchronized
    fun destroy() {
        if (sWebView == null) {
            Log.d(TAG, "destroy() called but WebView already null")
            return
        }

        try {
            Log.d(TAG, "Destroying WebView to free memory")

            sWebView?.let { webView ->
                // Remove from parent if attached
                val parent = webView.parent as? ViewGroup
                parent?.removeView(webView)

                // Proper WebView destruction sequence
                webView.stopLoading()
                webView.clearHistory()
                webView.clearCache(true)
                webView.loadUrl("about:blank")
                webView.onPause()
                webView.removeAllViews()
                webView.destroyDrawingCache()
                webView.destroy()
            }

            sWebView = null
            lastUsedTime = 0

            Log.d(TAG, "WebView destroyed successfully")
        } catch (e: Exception) {
            Log.e(TAG, "Error destroying WebView: ${e.message}", e)
            // Ensure reference is cleared even if destroy fails
            sWebView = null
            lastUsedTime = 0
        }
    }

    /**
     * Update the WebView's context wrapper.
     * IMPORTANT: Always uses application context to prevent Activity leaks.
     *
     * @param ctx Any context - will be converted to application context
     */
    private fun setBaseContext(ctx: Context?) {
        if (sWebView == null) {
            Log.d(TAG, "setBaseContext() called but WebView is null")
            return
        }

        if (ctx == null) {
            Log.w(TAG, "setBaseContext() called with null context - ignoring")
            return
        }

        val current = sWebView?.context
        if (current is MutableContextWrapper) {
            // CRITICAL: Always use application context to avoid Activity leaks
            val appContext = ctx.applicationContext
            if (appContext != null) {
                current.setBaseContext(appContext)
                Log.d(TAG, "WebView context updated to application context")
            } else {
                Log.w(TAG, "Application context is null - using provided context")
                current.setBaseContext(ctx)
            }
        }
    }

    private fun configure(wv: WebView?) {
        if (wv == null) {
            Log.e(TAG, "configure() called with null WebView")
            return
        }

        try {
            val s = wv.settings
            s.javaScriptEnabled = true
            s.domStorageEnabled = true
            s.allowFileAccess = true
            s.mediaPlaybackRequiresUserGesture = false
            s.useWideViewPort = true
            s.loadWithOverviewMode = true
            s.allowContentAccess = true
            s.allowFileAccessFromFileURLs = true
            s.allowUniversalAccessFromFileURLs = true
            s.setSupportMultipleWindows(true)
            s.javaScriptCanOpenWindowsAutomatically = true
            s.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW

            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true)

            wv.isFocusable = true
            wv.isFocusableInTouchMode = true

            // Set renderer priority to reduce crash risk
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                wv.setRendererPriorityPolicy(
                    WebView.RENDERER_PRIORITY_IMPORTANT,
                    true  // waivedWhenNotVisible - reduce priority when not visible
                )
            }

            Log.d(TAG, "WebView configured successfully with crash prevention settings")
        } catch (e: Exception) {
            Log.e(TAG, "Error configuring WebView: ${e.message}", e)
        }
    }

    /**
     * Check if WebView is in a valid state.
     * WebView can become invalid after being destroyed or if there's a Chrome crash.
     */
    private fun isWebViewValid(webView: WebView?): Boolean {
        if (webView == null) {
            return false
        }

        return try {
            // Try to access WebView settings - this will fail if WebView is destroyed
            val settings = webView.settings
            if (settings == null) {
                Log.w(TAG, "WebView settings are null - WebView is invalid")
                return false
            }

            // Check if WebView is destroyed by trying to get context
            if (webView.context == null) {
                Log.w(TAG, "WebView context is null - WebView is invalid")
                return false
            }

            true
        } catch (e: Exception) {
            Log.w(TAG, "WebView validation failed: ${e.message}")
            false
        }
    }
}

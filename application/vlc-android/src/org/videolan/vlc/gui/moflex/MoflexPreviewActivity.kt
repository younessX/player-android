/*****************************************************************************
 * MoflexPreviewActivity.kt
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

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import org.videolan.vlc.R

/**
 * Activity wrapper for MoflexPreviewDialog
 * Allows external apps to launch the preview dialog via Intent
 *
 * Intent Extras:
 * - EXTRA_MEDIA_URL: String (required) - URL of the media to preview
 * - EXTRA_CONTENT_TYPE: String (optional) - "movie" or "series" (default: "movie")
 * - EXTRA_CONTENT_ID: Int (optional) - TMDB ID
 * - EXTRA_TITLE: String (optional) - Content title
 * - EXTRA_POSTER_PATH: String (optional) - Poster image path
 * - EXTRA_SEASON: String (optional, for series) - Season number
 * - EXTRA_EPISODE: String (optional, for series) - Episode number
 *
 * Usage from external app:
 * ```
 * Intent intent = new Intent(Intent.ACTION_VIEW);
 * intent.setComponent(new ComponentName(
 *     "org.videolan.vlc",
 *     "org.videolan.vlc.gui.moflex.MoflexPreviewActivity"
 * ));
 * intent.putExtra("media_url", "https://example.com/video");
 * intent.putExtra("content_type", "movie");
 * intent.putExtra("title", "Movie Title");
 * startActivity(intent);
 * ```
 */
class MoflexPreviewActivity : AppCompatActivity() {

    companion object {
        private const val TAG = "MoflexPreviewActivity"

        // Intent extras
        const val EXTRA_MEDIA_URL = "media_url"
        const val EXTRA_CONTENT_TYPE = "content_type"
        const val EXTRA_CONTENT_ID = "content_id"
        const val EXTRA_TITLE = "title"
        const val EXTRA_POSTER_PATH = "poster_path"
        const val EXTRA_SEASON = "season"
        const val EXTRA_EPISODE = "episode"
        const val EXTRA_SERVER_NAMES = "server_names"
        const val EXTRA_SERVER_URLS = "server_urls"

        /**
         * Launch preview for a movie
         */
        @JvmStatic
        fun launchForMovie(
            context: Context,
            mediaUrl: String,
            movieId: Int = 0,
            title: String? = null,
            posterPath: String? = null
        ) {
            val intent = Intent(context, MoflexPreviewActivity::class.java).apply {
                putExtra(EXTRA_MEDIA_URL, mediaUrl)
                putExtra(EXTRA_CONTENT_TYPE, "movie")
                putExtra(EXTRA_CONTENT_ID, movieId)
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_POSTER_PATH, posterPath)
            }
            context.startActivity(intent)
        }

        /**
         * Launch preview for a series episode
         */
        @JvmStatic
        fun launchForSeries(
            context: Context,
            mediaUrl: String,
            seriesId: Int = 0,
            season: String,
            episode: String,
            title: String? = null,
            posterPath: String? = null
        ) {
            val intent = Intent(context, MoflexPreviewActivity::class.java).apply {
                putExtra(EXTRA_MEDIA_URL, mediaUrl)
                putExtra(EXTRA_CONTENT_TYPE, "series")
                putExtra(EXTRA_CONTENT_ID, seriesId)
                putExtra(EXTRA_SEASON, season)
                putExtra(EXTRA_EPISODE, episode)
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_POSTER_PATH, posterPath)
            }
            context.startActivity(intent)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Use transparent theme for dialog-only activity
        setTheme(R.style.Theme_VLC_Transparent)

        // Extract intent data
        val mediaUrl = intent.getStringExtra(EXTRA_MEDIA_URL)
        val contentType = intent.getStringExtra(EXTRA_CONTENT_TYPE) ?: "movie"
        val contentId = intent.getIntExtra(EXTRA_CONTENT_ID, 0)
        val title = intent.getStringExtra(EXTRA_TITLE)
        val posterPath = intent.getStringExtra(EXTRA_POSTER_PATH)
        val season = intent.getStringExtra(EXTRA_SEASON)
        val episode = intent.getStringExtra(EXTRA_EPISODE)

        // Extract server lists and build ServerOption objects
        val serverNames = intent.getStringArrayListExtra(EXTRA_SERVER_NAMES)
        val serverUrls = intent.getStringArrayListExtra(EXTRA_SERVER_URLS)
        val servers = buildServerList(serverNames, serverUrls)

        Log.d(TAG, "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
        Log.d(TAG, "📱 MoflexPreviewActivity received intent")
        Log.d(TAG, "  Media URL: $mediaUrl")
        Log.d(TAG, "  Content Type: $contentType")
        Log.d(TAG, "  Title: $title")
        Log.d(TAG, "  Server Names: ${serverNames?.size ?: 0} items")
        Log.d(TAG, "  Server URLs: ${serverUrls?.size ?: 0} items")
        if (serverNames != null) {
            serverNames.forEachIndexed { index, name ->
                Log.d(TAG, "    [$index] $name")
            }
        }
        Log.d(TAG, "  Built servers: ${servers?.size ?: 0} items")

        // Validate required data
        if (mediaUrl.isNullOrEmpty()) {
            Log.e(TAG, "Missing required media URL")
            Toast.makeText(this, "Error: No media URL provided", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        // Create and show the preview dialog
        showPreviewDialog(
            mediaUrl = mediaUrl,
            contentType = contentType,
            contentId = contentId,
            title = title,
            posterPath = posterPath,
            season = season,
            episode = episode,
            servers = servers
        )
    }

    /**
     * Show the preview dialog based on content type
     */
    private fun showPreviewDialog(
        mediaUrl: String,
        contentType: String,
        contentId: Int,
        title: String?,
        posterPath: String?,
        season: String?,
        episode: String?,
        servers: ArrayList<ServerOption>?
    ) {
        val dialog = if (contentType == "series" && season != null && episode != null) {
            // Series preview
            MoflexPreviewDialog.newInstanceForSeries(
                mediaUrl = mediaUrl,
                seriesId = contentId,
                season = season,
                episode = episode,
                title = title,
                posterPath = posterPath,
                servers = servers
            )
        } else {
            // Movie preview (default)
            MoflexPreviewDialog.newInstanceForMovie(
                mediaUrl = mediaUrl,
                movieId = contentId,
                title = title,
                posterPath = posterPath,
                servers = servers
            )
        }

        // Show the dialog
        try {
            dialog.show(supportFragmentManager, "moflex_preview")
            Log.i(TAG, "✅ Preview dialog shown successfully")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error showing preview dialog: ${e.message}", e)
            Toast.makeText(this, "Error loading preview", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    override fun onResume() {
        super.onResume()

        // If no dialog is showing, finish the activity
        val dialog = supportFragmentManager.findFragmentByTag("moflex_preview")
        if (dialog == null && !isFinishing) {
            // Dialog was dismissed or never shown, finish the activity
            finish()
        }
    }

    /**
     * Build ServerOption list from separate name and URL lists
     */
    private fun buildServerList(
        names: ArrayList<String>?,
        urls: ArrayList<String>?
    ): ArrayList<ServerOption>? {
        if (names == null || urls == null || names.size != urls.size) {
            Log.w(TAG, "Server names and URLs mismatch or null")
            return null
        }

        if (names.isEmpty()) {
            return null
        }

        val servers = ArrayList<ServerOption>()
        for (i in names.indices) {
            servers.add(ServerOption(names[i], urls[i]))
        }

        Log.d(TAG, "Built ${servers.size} server options")
        return servers
    }
}

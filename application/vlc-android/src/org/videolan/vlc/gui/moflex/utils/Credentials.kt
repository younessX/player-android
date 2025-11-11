/*****************************************************************************
 * Credentials.kt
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

/**
 * Simplified credentials object for Moflex player
 * Contains only ad-related configuration needed for video playback
 *
 * Note: This is a simplified version. The original Moflex app includes
 * Firebase, API keys, and plugin management which are not needed for VLC integration.
 */
object Credentials {

    // Ad timing constraints
    const val MIN_AD_LOAD_INTERVAL = 15000L  // 15 seconds between ad loads
    const val MIN_AD_SHOW_INTERVAL = 10000L  // 10 seconds between ad shows

    // Interstitial Ad Unit IDs (rotation for better fill rates)
    const val INTERSTITIAL_AD_UID = "ca-app-pub-1971995577828255/8996553304"
    const val INTERSTITIAL_AD_UID1 = "ca-app-pub-1971995577828255/5057308291"
    const val INTERSTITIAL_AD_UID2 = "ca-app-pub-1971995577828255/4211130483"
    const val INTERSTITIAL_AD_UID3 = "ca-app-pub-1971995577828255/5903486102"
    const val INTERSTITIAL_AD_UID4 = "ca-app-pub-1971995577828255/3401483831"
    const val INTERSTITIAL_AD_UID5 = "ca-app-pub-1971995577828255/9399097734"

    // All ad unit IDs in a list for easy rotation
    val ALL_INTERSTITIAL_AD_UNITS = listOf(
        INTERSTITIAL_AD_UID,
        INTERSTITIAL_AD_UID1,
        INTERSTITIAL_AD_UID2,
        INTERSTITIAL_AD_UID3,
        INTERSTITIAL_AD_UID4,
        INTERSTITIAL_AD_UID5
    )

    // Player ad delay (in minutes)
    // Can be made configurable via SharedPreferences if needed
    private var playerAdsDelay: Int = 15  // 15 minutes default

    /**
     * Get the delay between ads during video playback (in minutes)
     */
    fun getPLAYER_ADS_DELAY(): Int = playerAdsDelay

    /**
     * Set the delay between ads during video playback (in minutes)
     * This can be called to update the delay dynamically
     */
    fun setPLAYER_ADS_DELAY(delayMinutes: Int) {
        playerAdsDelay = delayMinutes
    }
}

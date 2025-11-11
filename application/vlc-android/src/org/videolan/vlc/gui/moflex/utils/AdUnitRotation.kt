/*****************************************************************************
 * AdUnitRotation.kt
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

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback

/**
 * Smart Ad Unit Rotation System with Fallbacks
 * Dramatically improves ad fill rates by trying multiple ad units when primary ones fail
 */
object AdUnitRotation {
    private const val TAG = "AdUnitRotation"

    // Fallback chains - each primary unit has backup units to try
    private val AD_UNIT_FALLBACKS = arrayOf(
        // Format: {primary_unit, fallback1, fallback2}
        arrayOf(Credentials.INTERSTITIAL_AD_UID, Credentials.INTERSTITIAL_AD_UID1, Credentials.INTERSTITIAL_AD_UID2),
        arrayOf(Credentials.INTERSTITIAL_AD_UID1, Credentials.INTERSTITIAL_AD_UID3, Credentials.INTERSTITIAL_AD_UID4),
        arrayOf(Credentials.INTERSTITIAL_AD_UID2, Credentials.INTERSTITIAL_AD_UID5, Credentials.INTERSTITIAL_AD_UID),
        arrayOf(Credentials.INTERSTITIAL_AD_UID3, Credentials.INTERSTITIAL_AD_UID1, Credentials.INTERSTITIAL_AD_UID2),
        arrayOf(Credentials.INTERSTITIAL_AD_UID4, Credentials.INTERSTITIAL_AD_UID5, Credentials.INTERSTITIAL_AD_UID),
        arrayOf(Credentials.INTERSTITIAL_AD_UID5, Credentials.INTERSTITIAL_AD_UID2, Credentials.INTERSTITIAL_AD_UID3)
    )

    /**
     * Get fallback ad units for a primary unit
     */
    fun getFallbackUnits(primaryUnit: String): Array<String> {
        for (fallbacks in AD_UNIT_FALLBACKS) {
            if (fallbacks[0] == primaryUnit) {
                return fallbacks
            }
        }
        // If no specific fallbacks found, return primary only
        return arrayOf(primaryUnit)
    }

    /**
     * Load ad with automatic fallback to other units if primary fails
     * This dramatically improves fill rates
     * Google automatically handles personalized/non-personalized ads based on consent
     * Requires API 23+
     */
    fun loadWithFallback(
        context: Context,
        primaryUnit: String,
        finalCallback: InterstitialAdLoadCallback
    ) {
        // AdMob requires API 23+
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.M) {
            Log.w(TAG, "AdMob requires API 23+, skipping ad load on API ${android.os.Build.VERSION.SDK_INT}")
            finalCallback.onAdFailedToLoad(LoadAdError(0, "API level too low for AdMob", "", null, null))
            return
        }
        // ALWAYS load ads - Google handles personalization automatically
        // Log consent status for debugging
        if (context is Activity) {
            if (ConsentManager.canRequestAds(context)) {
                Log.d(TAG, "Loading interstitial ads - personalized ads allowed")
            } else {
                Log.d(TAG, "Loading interstitial ads - non-personalized/limited ads only")
            }
        }

        val units = getFallbackUnits(primaryUnit)
        Log.i(TAG, "Starting fallback chain for $primaryUnit with ${units.size} units")
        loadAdWithUnits(context, units, 0, finalCallback)
    }

    /**
     * Recursively try ad units until one succeeds or all fail
     */
    private fun loadAdWithUnits(
        context: Context,
        units: Array<String>,
        index: Int,
        finalCallback: InterstitialAdLoadCallback
    ) {
        if (index >= units.size) {
            // All units failed - call final callback with failure
            Log.e(TAG, "All ${units.size} fallback units failed")
            finalCallback.onAdFailedToLoad(LoadAdError(0, "All fallback units failed", "", null, null))
            return
        }

        val currentUnit = units[index]
        Log.d(TAG, "Trying ad unit ${index + 1}/${units.size}: $currentUnit")

        InterstitialAd.load(context, currentUnit, AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    Log.i(TAG, "✅ SUCCESS: Loaded with unit $currentUnit (attempt ${index + 1})")
                    finalCallback.onAdLoaded(ad)
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w(TAG, "❌ FAILED: Unit $currentUnit failed (error: ${error.code}), trying next...")
                    // Try next unit in the chain
                    loadAdWithUnits(context, units, index + 1, finalCallback)
                }
            })
    }

    /**
     * Get optimal ad unit for specific activity type
     * Different activities get different primary units for better performance
     */
    fun getOptimalAdUnitForActivity(activityType: String): String {
        return when (activityType.lowercase()) {
            "movie", "movieactivity" -> Credentials.INTERSTITIAL_AD_UID3
            "series", "seriesactivity" -> Credentials.INTERSTITIAL_AD_UID2
            "actor", "actoractivity" -> Credentials.INTERSTITIAL_AD_UID1
            "videoplayer", "videoplayeractivity", "moflexplayeractivity" -> Credentials.INTERSTITIAL_AD_UID5
            "plugin", "pluginactivity" -> Credentials.INTERSTITIAL_AD_UID4
            else -> Credentials.INTERSTITIAL_AD_UID // Default fallback
        }
    }

    /**
     * Enhanced version that combines activity optimization with fallback
     * IMPORTANT: Always loads ads - Google handles personalization automatically
     * Requires API 23+
     */
    fun loadOptimalWithFallback(
        context: Context,
        activityType: String,
        callback: InterstitialAdLoadCallback
    ) {
        // AdMob requires API 23+
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.M) {
            Log.w(TAG, "AdMob requires API 23+, skipping optimal ad load")
            callback.onAdFailedToLoad(LoadAdError(0, "API level too low for AdMob", "", null, null))
            return
        }
        // ALWAYS load ads - Google handles personalization automatically
        // Log consent status for debugging
        if (context is Activity) {
            if (ConsentManager.canRequestAds(context)) {
                Log.d(TAG, "Loading optimal ads for $activityType - personalized ads allowed")
            } else {
                Log.d(TAG, "Loading optimal ads for $activityType - non-personalized/limited ads only")
            }
        }

        val optimalUnit = getOptimalAdUnitForActivity(activityType)
        Log.i(TAG, "Loading optimal ad for $activityType using unit: $optimalUnit")
        loadWithFallback(context, optimalUnit, callback)
    }
}

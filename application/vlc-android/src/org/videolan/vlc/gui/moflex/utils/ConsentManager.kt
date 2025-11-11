/*****************************************************************************
 * ConsentManager.kt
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
import android.util.Log
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdView
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform

/**
 * GDPR consent manager using Google's User Messaging Platform (UMP)
 * Handles consent gathering for personalized ads
 */
object ConsentManager {
    private const val TAG = "ConsentManager"

    /**
     * Callback for when consent gathering is complete
     */
    fun interface ReadyCallback {
        fun onReadyForAds()
    }

    /**
     * Gather user consent for ads (GDPR compliance)
     * Requires API 23+ (UMP SDK requirement)
     */
    fun gatherConsent(activity: Activity, onReady: ReadyCallback) {
        // UMP SDK requires API 23+
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.M) {
            Log.w(TAG, "UMP SDK requires API 23+, skipping consent on API ${android.os.Build.VERSION.SDK_INT}")
            onReady.onReadyForAds()
            return
        }

        val consentInfo = UserMessagingPlatform.getConsentInformation(activity)

        Log.d(TAG, "Starting consent gathering process")

        val params = ConsentRequestParameters.Builder()
            .setTagForUnderAgeOfConsent(false)
            .build()

        consentInfo.requestConsentInfoUpdate(
            activity,
            params,
            {
                Log.d(TAG, "Consent info update successful")

                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { formError ->
                    if (formError != null) {
                        Log.w(TAG, "Consent form error: ${formError.message}")
                    } else {
                        Log.d(TAG, "Consent form completed successfully")
                    }

                    if (consentInfo.canRequestAds()) {
                        Log.d(TAG, "Consent gathered - ready for ads")
                    } else {
                        Log.d(TAG, "Consent not granted - limited ads")
                    }
                    onReady.onReadyForAds()
                }
            },
            { formError ->
                Log.w(TAG, "Consent info update failed: ${formError.message}")
                onReady.onReadyForAds()
            }
        )
    }

    /**
     * Check if privacy options should be shown to user
     * Requires API 23+
     */
    fun isPrivacyOptionsRequired(activity: Activity): Boolean {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.M) {
            return false
        }
        return UserMessagingPlatform.getConsentInformation(activity)
            .privacyOptionsRequirementStatus ==
                ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    }

    /**
     * Show privacy options form
     * Requires API 23+
     */
    fun showPrivacyOptions(activity: Activity) {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.M) {
            Log.w(TAG, "UMP SDK requires API 23+")
            return
        }
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { formError ->
            if (formError != null) {
                Log.w(TAG, "Privacy options error: ${formError.message}")
            }
        }
    }

    /**
     * Check if we can request personalized ads
     * Requires API 23+
     */
    fun canRequestAds(activity: Activity): Boolean {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.M) {
            return true // Assume consent on older devices
        }
        return UserMessagingPlatform.getConsentInformation(activity).canRequestAds()
    }

    /**
     * Helper method to safely load banner ads (Google handles personalization automatically)
     * Requires API 23+
     */
    fun loadBannerAdSafely(activity: Activity?, adView: AdView?) {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.M) {
            Log.w(TAG, "AdMob requires API 23+")
            return
        }
        if (activity == null) {
            Log.w(TAG, "Activity is null - cannot load banner ad")
            return
        }

        if (adView == null) {
            Log.w(TAG, "AdView is null - cannot load banner ad")
            return
        }

        // ALWAYS load ads - Google automatically serves:
        // - Personalized ads (if consent given)
        // - Non-personalized ads (if consent denied)
        // - Limited ads (if minimal consent)
        adView.visibility = android.view.View.VISIBLE
        val adRequest = AdRequest.Builder().build()
        adView.loadAd(adRequest)

        if (canRequestAds(activity)) {
            Log.d(TAG, "Banner ad loaded - personalized ads allowed")
        } else {
            Log.d(TAG, "Banner ad loaded - non-personalized/limited ads only")
        }
    }
}

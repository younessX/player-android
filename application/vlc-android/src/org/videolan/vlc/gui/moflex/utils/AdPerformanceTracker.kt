/*****************************************************************************
 * AdPerformanceTracker.kt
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
import android.content.SharedPreferences
import android.util.Log
import com.google.android.gms.ads.AdValue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Advanced Ad Performance Tracking System
 * Tracks ad requests, loads, shows, and revenue to identify optimization opportunities
 */
class AdPerformanceTracker private constructor(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val TAG = "AdPerformance"
        private const val PREFS_NAME = "ad_performance_v2"

        @Volatile
        private var instance: AdPerformanceTracker? = null

        fun getInstance(context: Context): AdPerformanceTracker {
            return instance ?: synchronized(this) {
                instance ?: AdPerformanceTracker(context.applicationContext).also { instance = it }
            }
        }
    }

    // === TRACKING METHODS ===

    fun trackAdRequest(adUnit: String, activity: String) {
        increment("${adUnit}_requests")
        increment("${activity}_requests")
        increment("total_requests")

        Log.d(TAG, "📊 AD REQUEST: $activity -> $adUnit")
    }

    fun trackAdLoad(adUnit: String, activity: String, success: Boolean) {
        if (success) {
            increment("${adUnit}_loads_success")
            increment("${activity}_loads_success")
            increment("total_loads_success")
            Log.d(TAG, "✅ AD LOADED: $activity -> $adUnit")
        } else {
            increment("${adUnit}_loads_failed")
            increment("${activity}_loads_failed")
            increment("total_loads_failed")
            Log.w(TAG, "❌ AD LOAD FAILED: $activity -> $adUnit")
        }

        increment("${adUnit}_loads_total")
        increment("${activity}_loads_total")
        increment("total_loads_total")
    }

    fun trackAdShow(adUnit: String, activity: String, success: Boolean) {
        if (success) {
            increment("${adUnit}_shows_success")
            increment("${activity}_shows_success")
            increment("total_shows_success")
            Log.d(TAG, "🎯 AD SHOWN: $activity -> $adUnit")
        } else {
            increment("${adUnit}_shows_failed")
            increment("${activity}_shows_failed")
            increment("total_shows_failed")
            Log.w(TAG, "💥 AD SHOW FAILED: $activity -> $adUnit")
        }

        increment("${adUnit}_shows_total")
        increment("${activity}_shows_total")
        increment("total_shows_total")
    }

    fun trackAdRevenue(adUnit: String, activity: String, adValue: AdValue?) {
        adValue?.let {
            val revenueMicros = it.valueMicros
            addRevenue("${adUnit}_revenue", revenueMicros)
            addRevenue("${activity}_revenue", revenueMicros)
            addRevenue("total_revenue", revenueMicros)

            Log.i(TAG, "💰 AD REVENUE: $activity -> $adUnit = $${revenueMicros / 1000000.0}")
        }
    }

    fun trackFallbackUsed(primaryUnit: String, usedUnit: String, activity: String) {
        increment("${primaryUnit}_fallback_used")
        increment("total_fallbacks_used")

        val fallbackKey = "${primaryUnit}_to_${usedUnit}_fallbacks"
        increment(fallbackKey)

        Log.i(TAG, "🔄 FALLBACK USED: $activity -> $primaryUnit fell back to $usedUnit")
    }

    // === HELPER METHODS ===

    private fun increment(key: String) {
        prefs.edit().putInt(key, prefs.getInt(key, 0) + 1).apply()
    }

    private fun addRevenue(key: String, micros: Long) {
        val current = prefs.getLong(key, 0L)
        prefs.edit().putLong(key, current + micros).apply()
    }

    // === ANALYTICS METHODS ===

    fun getLoadRate(adUnit: String): Double {
        val requests = prefs.getInt("${adUnit}_requests", 0)
        val loads = prefs.getInt("${adUnit}_loads_success", 0)
        return if (requests > 0) loads.toDouble() / requests * 100 else 0.0
    }

    fun getShowRate(adUnit: String): Double {
        val loads = prefs.getInt("${adUnit}_loads_success", 0)
        val shows = prefs.getInt("${adUnit}_shows_success", 0)
        return if (loads > 0) shows.toDouble() / loads * 100 else 0.0
    }

    fun getOverallShowRate(adUnit: String): Double {
        val requests = prefs.getInt("${adUnit}_requests", 0)
        val shows = prefs.getInt("${adUnit}_shows_success", 0)
        return if (requests > 0) shows.toDouble() / requests * 100 else 0.0
    }

    fun getRevenue(key: String): Double {
        val micros = prefs.getLong("${key}_revenue", 0L)
        return micros / 1000000.0 // Convert micros to dollars
    }

    // === REPORTING ===

    fun printPerformanceReport() {
        Log.i(TAG, "=== AD PERFORMANCE REPORT ===")
        Log.i(TAG, "Generated: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())}")

        // Overall stats
        printOverallStats()

        // Per ad unit stats
        printAdUnitStats()

        // Per activity stats
        printActivityStats()

        // Fallback usage
        printFallbackStats()

        Log.i(TAG, "========================")
    }

    private fun printOverallStats() {
        val totalRequests = prefs.getInt("total_requests", 0)
        val totalLoads = prefs.getInt("total_loads_success", 0)
        val totalShows = prefs.getInt("total_shows_success", 0)
        val totalRevenue = getRevenue("total")

        val loadRate = if (totalRequests > 0) totalLoads.toDouble() / totalRequests * 100 else 0.0
        val showRate = if (totalLoads > 0) totalShows.toDouble() / totalLoads * 100 else 0.0
        val overallRate = if (totalRequests > 0) totalShows.toDouble() / totalRequests * 100 else 0.0

        Log.i(TAG, "📊 OVERALL PERFORMANCE:")
        Log.i(TAG, "  Requests: $totalRequests")
        Log.i(TAG, "  Loads: $totalLoads (${String.format("%.1f%%", loadRate)})")
        Log.i(TAG, "  Shows: $totalShows (${String.format("%.1f%%", showRate)})")
        Log.i(TAG, "  Overall Show Rate: ${String.format("%.3f%%", overallRate)} 🎯")
        Log.i(TAG, "  Revenue: $${String.format("%.4f", totalRevenue)} 💰")
    }

    private fun printAdUnitStats() {
        Log.i(TAG, "📈 AD UNIT PERFORMANCE:")
        val adUnits = Credentials.ALL_INTERSTITIAL_AD_UNITS

        adUnits.forEachIndexed { i, unit ->
            val requests = prefs.getInt("${unit}_requests", 0)
            val loads = prefs.getInt("${unit}_loads_success", 0)
            val shows = prefs.getInt("${unit}_shows_success", 0)
            val revenue = getRevenue(unit)

            if (requests > 0) {
                val overallRate = shows.toDouble() / requests * 100
                Log.i(TAG, "  Unit$i: $requests→$loads→$shows " +
                        "(${String.format("%.2f%%", overallRate)}) $${String.format("%.3f", revenue)}")
            }
        }
    }

    private fun printActivityStats() {
        Log.i(TAG, "🏃 ACTIVITY PERFORMANCE:")
        val activities = arrayOf("MovieActivity", "SeriesActivity", "ActorActivity",
                                "MoflexPlayerActivity", "BotActivity")

        for (activity in activities) {
            val requests = prefs.getInt("${activity}_requests", 0)
            val shows = prefs.getInt("${activity}_shows_success", 0)

            if (requests > 0) {
                val rate = shows.toDouble() / requests * 100
                Log.i(TAG, "  $activity: $requests→$shows (${String.format("%.2f%%", rate)})")
            }
        }
    }

    private fun printFallbackStats() {
        val totalFallbacks = prefs.getInt("total_fallbacks_used", 0)
        if (totalFallbacks > 0) {
            Log.i(TAG, "🔄 FALLBACK USAGE: $totalFallbacks fallbacks used")
        }
    }

    fun resetStats() {
        Log.i(TAG, "🧹 Clearing all performance data")
        prefs.edit().clear().apply()
    }

    // === OPTIMIZATION SUGGESTIONS ===

    fun suggestOptimizations() {
        Log.i(TAG, "🔍 OPTIMIZATION SUGGESTIONS:")

        // Check overall performance
        val totalRequests = prefs.getInt("total_requests", 0)
        val totalShows = prefs.getInt("total_shows_success", 0)

        if (totalRequests > 100) {
            val overallRate = totalShows.toDouble() / totalRequests * 100

            when {
                overallRate < 5.0 -> {
                    Log.w(TAG, "🚨 CRITICAL: Overall show rate is ${String.format("%.2f%%", overallRate)} - Check error handling!")
                }
                overallRate < 20.0 -> {
                    Log.w(TAG, "⚠️  LOW: Show rate is ${String.format("%.2f%%", overallRate)} - Consider more fallback units")
                }
                overallRate > 50.0 -> {
                    Log.i(TAG, "✅ GOOD: Show rate is ${String.format("%.2f%%", overallRate)} - Well optimized!")
                }
            }
        }

        // Check which ad units perform worst
        checkWorstPerformingUnits()
    }

    private fun checkWorstPerformingUnits() {
        val adUnits = Credentials.ALL_INTERSTITIAL_AD_UNITS

        for (unit in adUnits) {
            val requests = prefs.getInt("${unit}_requests", 0)
            val shows = prefs.getInt("${unit}_shows_success", 0)

            if (requests > 10) { // Only analyze units with meaningful data
                val rate = shows.toDouble() / requests * 100

                if (rate < 10.0) {
                    Log.w(TAG, "⚠️  Unit $unit has low show rate: ${String.format("%.1f%%", rate)}")
                }
            }
        }
    }
}

/*****************************************************************************
 * ServerOption.kt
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

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * Represents a streaming server/provider option
 * Used for displaying and selecting between different video sources
 */
@Parcelize
data class ServerOption(
    val name: String,      // Display name (e.g., "VidLink", "Upstream")
    val mediaUrl: String   // Media URL for this server
) : Parcelable
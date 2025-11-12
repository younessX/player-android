/*****************************************************************************
 * ServerAdapter.kt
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

import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import org.videolan.vlc.R

/**
 * Adapter for displaying server/provider options in a horizontal list
 */
class ServerAdapter(
    private val servers: List<ServerOption>,
    private var selectedPosition: Int = 0,
    private val onServerSelected: (ServerOption, Int) -> Unit
) : RecyclerView.Adapter<ServerAdapter.ServerViewHolder>() {

    companion object {
        private const val TAG = "ServerAdapter"
    }

    init {
        Log.d(TAG, "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
        Log.d(TAG, "🔨 ServerAdapter created")
        Log.d(TAG, "  Server count: ${servers.size}")
        Log.d(TAG, "  Selected position: $selectedPosition")
        servers.forEachIndexed { index, server ->
            Log.d(TAG, "  [$index] ${server.name}")
        }
        Log.d(TAG, "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ServerViewHolder {
        Log.d(TAG, "🏗️ onCreateViewHolder called")
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_server_chip, parent, false)
        Log.d(TAG, "✅ View inflated successfully")
        return ServerViewHolder(view)
    }

    override fun onBindViewHolder(holder: ServerViewHolder, position: Int) {
        val server = servers[position]
        val isSelected = position == selectedPosition
        Log.d(TAG, "🔗 onBindViewHolder: position=$position, server=${server.name}, selected=$isSelected")

        holder.bind(server, isSelected) {
            // Update selection
            val previousPosition = selectedPosition
            selectedPosition = position

            Log.d(TAG, "👆 Server clicked: ${server.name}")

            // Notify changes for smooth animation
            notifyItemChanged(previousPosition)
            notifyItemChanged(selectedPosition)

            // Trigger callback
            onServerSelected(server, position)
        }
    }

    override fun getItemCount(): Int {
        Log.d(TAG, "📊 getItemCount called: ${servers.size}")
        return servers.size
    }

    /**
     * Update selected server position
     */
    fun setSelectedPosition(position: Int) {
        if (position in servers.indices && position != selectedPosition) {
            val previousPosition = selectedPosition
            selectedPosition = position
            notifyItemChanged(previousPosition)
            notifyItemChanged(selectedPosition)
        }
    }

    class ServerViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val serverName: TextView = itemView.findViewById(R.id.serverName)
        private val container: View = itemView

        fun bind(server: ServerOption, isSelected: Boolean, onClick: () -> Unit) {
            serverName.text = server.name

            // Apply selected/unselected styling
            val context = itemView.context
            if (isSelected) {
                container.setBackgroundResource(R.drawable.server_chip_selected)
                serverName.setTextColor(ContextCompat.getColor(context, R.color.white))
            } else {
                container.setBackgroundResource(R.drawable.server_chip_unselected)
                serverName.setTextColor(ContextCompat.getColor(context, R.color.grey400))
            }

            // Set click listener
            container.setOnClickListener { onClick() }
        }
    }
}
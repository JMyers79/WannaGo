package com.example.wannago.ui.map

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.wannago.R
import com.example.wannago.data.SavedLocation
import com.example.wannago.databinding.ItemLocationBinding
import java.text.DateFormat

class LocationAdapter(
    private val onLocationClicked: (SavedLocation) -> Unit
) : ListAdapter<SavedLocation, LocationAdapter.LocationViewHolder>(DiffCallback) {

    inner class LocationViewHolder(
        private val binding: ItemLocationBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(location: SavedLocation) {
            val context = binding.root.context
            binding.txtCoordinates.text =
                context.getString(R.string.lat_lng_format, location.latitude, location.longitude)

            val created = location.createdAt?.toDate()
            binding.txtAdded.text = if (created != null) {
                context.getString(
                    R.string.added_on,
                    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(created)
                )
            } else {
                ""
            }

            binding.root.setOnClickListener { onLocationClicked(location) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): LocationViewHolder {
        val binding = ItemLocationBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return LocationViewHolder(binding)
    }

    override fun onBindViewHolder(holder: LocationViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    private object DiffCallback : DiffUtil.ItemCallback<SavedLocation>() {
        override fun areItemsTheSame(oldItem: SavedLocation, newItem: SavedLocation) =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: SavedLocation, newItem: SavedLocation) =
            oldItem == newItem
    }
}

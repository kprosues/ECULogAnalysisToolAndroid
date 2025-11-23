package com.eculoganalysis.tool.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.eculoganalysis.tool.R

data class DisplayEvent(
    val time: Double,
    val duration: Double,
    val title: String,
    val subtitle: String,
    val details: String
)

class EventTableAdapter(
    private val onEventSelected: (DisplayEvent) -> Unit
) : ListAdapter<DisplayEvent, EventTableAdapter.EventViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): EventViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_event, parent, false)
        return EventViewHolder(view, onEventSelected)
    }

    override fun onBindViewHolder(holder: EventViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class EventViewHolder(
        itemView: View,
        private val onEventSelected: (DisplayEvent) -> Unit
    ) : RecyclerView.ViewHolder(itemView) {
        private val title: TextView = itemView.findViewById(R.id.eventTitle)
        private val subtitle: TextView = itemView.findViewById(R.id.eventSubtitle)
        private val details: TextView = itemView.findViewById(R.id.eventDetails)

        fun bind(event: DisplayEvent) {
            title.text = event.title
            subtitle.text = event.subtitle
            details.text = event.details
            itemView.setOnClickListener { onEventSelected(event) }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<DisplayEvent>() {
        override fun areItemsTheSame(oldItem: DisplayEvent, newItem: DisplayEvent): Boolean =
            oldItem.time == newItem.time && oldItem.duration == newItem.duration

        override fun areContentsTheSame(oldItem: DisplayEvent, newItem: DisplayEvent): Boolean =
            oldItem == newItem
    }
}


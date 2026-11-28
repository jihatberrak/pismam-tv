package com.pismam.tv

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.pismam.tv.data.MediaEntry
import com.pismam.tv.net.LocalMedia
import java.util.Collections

data class VideoItem(val name: String, var selected: Boolean, var size: Long = 0L)

/**
 * Medya listesi. Solda işaret kutusu (oynatılsın mı), sağda ▲ ▼ ile sıra.
 * Oynatma sırası, listede işaretli öğelerin yukarıdan aşağıya sırasıdır.
 */
class VideoAdapter(private val items: MutableList<VideoItem>) :
    RecyclerView.Adapter<VideoAdapter.Holder>() {

    class Holder(view: View) : RecyclerView.ViewHolder(view) {
        val check: CheckBox = view.findViewById(R.id.itemCheck)
        val name: TextView = view.findViewById(R.id.itemName)
        val up: Button = view.findViewById(R.id.itemUp)
        val down: Button = view.findViewById(R.id.itemDown)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
        Holder(LayoutInflater.from(parent.context).inflate(R.layout.item_video, parent, false))

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = items[position]
        val entry = MediaEntry(item.name, item.size)

        // Oynatma sırası numarası (sadece işaretliler için)
        val order = items.take(position + 1).count { it.selected }
        val kind = if (entry.isImage) "resim" else "video"
        val size = if (item.size > 0) ", ${LocalMedia.format(item.size)}" else ""
        val label = "${item.name} ($kind$size)"
        holder.name.text = if (item.selected) "$order. $label" else label

        holder.check.setOnCheckedChangeListener(null)
        holder.check.isChecked = item.selected
        holder.check.setOnCheckedChangeListener { _, checked ->
            val pos = holder.bindingAdapterPosition
            if (pos != RecyclerView.NO_POSITION) {
                items[pos].selected = checked
                notifyDataSetChanged()
            }
        }

        holder.up.isEnabled = position > 0
        holder.up.setOnClickListener {
            val pos = holder.bindingAdapterPosition
            if (pos > 0) {
                Collections.swap(items, pos, pos - 1)
                notifyDataSetChanged()
            }
        }

        holder.down.isEnabled = position < items.size - 1
        holder.down.setOnClickListener {
            val pos = holder.bindingAdapterPosition
            if (pos != RecyclerView.NO_POSITION && pos < items.size - 1) {
                Collections.swap(items, pos, pos + 1)
                notifyDataSetChanged()
            }
        }
    }
}

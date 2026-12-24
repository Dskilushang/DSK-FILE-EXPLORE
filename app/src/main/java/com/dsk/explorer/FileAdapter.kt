package com.dsk.explorer

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Adaptateur natif de la liste des fichiers. */
class FileAdapter(
    private val listener: OnFileActionListener
) : RecyclerView.Adapter<FileAdapter.ViewHolder>() {

    interface OnFileActionListener {
        fun onFileClick(entry: FileEntry)
        fun onFileLongClick(entry: FileEntry)
    }

    private var entries: List<FileEntry> = emptyList()
    private var selectionMode: Boolean = false
    private val selectedUris: MutableSet<String> = mutableSetOf()

    fun submitList(newEntries: List<FileEntry>) {
        entries = newEntries
        notifyDataSetChanged()
    }

    fun setSelectionMode(enabled: Boolean) {
        selectionMode = enabled
        if (!enabled) selectedUris.clear()
        notifyDataSetChanged()
    }

    fun isSelectionMode(): Boolean = selectionMode

    fun toggleSelection(entry: FileEntry) {
        if (selectedUris.contains(entry.uriString)) {
            selectedUris.remove(entry.uriString)
        } else {
            selectedUris.add(entry.uriString)
        }
        notifyDataSetChanged()
    }

    fun select(entry: FileEntry) {
        selectedUris.add(entry.uriString)
        notifyDataSetChanged()
    }

    fun clearSelection() {
        selectedUris.clear()
        notifyDataSetChanged()
    }

    fun selectedEntries(): List<FileEntry> =
        entries.filter { selectedUris.contains(it.uriString) }

    fun selectedCount(): Int = selectedUris.size

    fun isSelected(entry: FileEntry): Boolean = selectedUris.contains(entry.uriString)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_file, parent, false)
        return ViewHolder(view)
    }

    override fun getItemCount(): Int = entries.size

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val entry = entries[position]
        holder.bind(entry, selectionMode, isSelected(entry))
        holder.itemView.setOnClickListener { listener.onFileClick(entry) }
        holder.itemView.setOnLongClickListener {
            listener.onFileLongClick(entry)
            true
        }
    }

    class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val icon: ImageView = itemView.findViewById(R.id.itemIcon)
        private val name: TextView = itemView.findViewById(R.id.itemName)
        private val subtitle: TextView = itemView.findViewById(R.id.itemSubtitle)
        private val check: CheckBox = itemView.findViewById(R.id.itemCheck)

        fun bind(entry: FileEntry, selectionMode: Boolean, selected: Boolean) {
            name.text = entry.name
            subtitle.text = subtitleFor(entry)
            icon.setImageResource(iconFor(entry))
            check.visibility = if (selectionMode) View.VISIBLE else View.GONE
            check.isChecked = selected
            val bg = if (selected) R.color.colorSelected else android.R.color.transparent
            itemView.setBackgroundColor(
                ContextCompat.getColor(itemView.context, bg)
            )
        }

        private fun iconFor(entry: FileEntry): Int {
            if (entry.isDirectory) return R.drawable.ic_folder
            val mime = entry.mimeType ?: ""
            if (mime.startsWith("image/")) return R.drawable.ic_image
            return R.drawable.ic_file
        }

        private fun subtitleFor(entry: FileEntry): String {
            if (entry.isDirectory) return "Dossier"
            val size = formatSize(entry.size)
            val date = if (entry.lastModified > 0) {
                SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE)
                    .format(Date(entry.lastModified))
            } else {
                ""
            }
            return if (date.isNotEmpty()) "$size • $date" else size
        }

        private fun formatSize(bytes: Long): String {
            if (bytes < 0) return "—"
            if (bytes < 1024) return "$bytes o"
            val kb = bytes / 1024.0
            if (kb < 1024) return String.format(Locale.FRANCE, "%.1f Ko", kb)
            val mb = kb / 1024.0
            if (mb < 1024) return String.format(Locale.FRANCE, "%.1f Mo", mb)
            val gb = mb / 1024.0
            return String.format(Locale.FRANCE, "%.2f Go", gb)
        }
    }
}

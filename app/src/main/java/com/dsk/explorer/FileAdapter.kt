package com.dsk.explorer

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Liste des fichiers, en mode liste ou grille, avec sélection multiple.
 * Les icônes sont des emojis, comme dans le prototype explor.html.
 */
class FileAdapter(
    private val onOpen: (FileEntry) -> Unit,
    private val onLongPress: (FileEntry) -> Unit
) : RecyclerView.Adapter<FileAdapter.Holder>() {

    private val items = mutableListOf<FileEntry>()
    private val selected = linkedSetOf<String>()
    private val dateFormat = SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE)

    var viewMode: ViewMode = ViewMode.LIST
        set(value) {
            if (field != value) {
                field = value
                notifyDataSetChanged()
            }
        }

    fun submit(newItems: List<FileEntry>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    fun selectedCount(): Int = selected.size

    fun selectedEntries(): List<FileEntry> =
        items.filter { selected.contains(it.doc.uri.toString()) }

    fun isSelected(entry: FileEntry): Boolean = selected.contains(entry.doc.uri.toString())

    fun toggle(entry: FileEntry) {
        val key = entry.doc.uri.toString()
        val index = items.indexOf(entry)
        if (!selected.add(key)) selected.remove(key)
        if (index >= 0) notifyItemChanged(index)
    }

    fun clearSelection() {
        if (selected.isEmpty()) return
        selected.clear()
        notifyDataSetChanged()
    }

    fun selectAll() {
        items.forEach { selected.add(it.doc.uri.toString()) }
        notifyDataSetChanged()
    }

    override fun getItemViewType(position: Int): Int =
        if (viewMode == ViewMode.GRID) TYPE_GRID else TYPE_LIST

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val layout = if (viewType == TYPE_GRID) R.layout.item_file_grid else R.layout.item_file
        val view = LayoutInflater.from(parent.context).inflate(layout, parent, false)
        return Holder(view)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: Holder, position: Int) {
        holder.bind(items[position], isSelected(items[position]))
    }

    inner class Holder(view: View) : RecyclerView.ViewHolder(view) {
        private val root: View = view.findViewById(R.id.rowRoot)
        private val icon: TextView = view.findViewById(R.id.itemIcon)
        private val name: TextView = view.findViewById(R.id.itemName)
        private val sub: TextView = view.findViewById(R.id.itemSub)
        private val more: TextView? = view.findViewById(R.id.itemMore)

        fun bind(entry: FileEntry, isSelected: Boolean) {
            icon.text = iconFor(entry)
            name.text = entry.name
            sub.text = subtitleFor(entry)

            root.setBackgroundResource(
                if (isSelected) R.drawable.bg_row_selected else R.drawable.bg_row
            )

            root.setOnClickListener { onOpen(entry) }
            root.setOnLongClickListener {
                onLongPress(entry)
                true
            }
            more?.setOnClickListener { onLongPress(entry) }
        }

        private fun subtitleFor(entry: FileEntry): String {
            if (entry.isDirectory) return itemView.context.getString(R.string.folder_label)
            val size = formatSize(entry.size)
            val date = if (entry.lastModified > 0L) {
                dateFormat.format(Date(entry.lastModified))
            } else {
                ""
            }
            return if (date.isEmpty()) size else "$size • $date"
        }
    }

    companion object {
        private const val TYPE_LIST = 0
        private const val TYPE_GRID = 1

        fun iconFor(entry: FileEntry): String {
            if (entry.isDirectory) return "📁"
            val lower = entry.name.lowercase(Locale.FRANCE)
            return when {
                lower.endsWith(".zip") || lower.endsWith(".rar") ||
                    lower.endsWith(".7z") || lower.endsWith(".tar") ||
                    lower.endsWith(".gz") -> "🗜️"
                lower.endsWith(".apk") || lower.endsWith(".apks") -> "📦"
                lower.endsWith(".jpg") || lower.endsWith(".jpeg") ||
                    lower.endsWith(".png") || lower.endsWith(".gif") ||
                    lower.endsWith(".webp") || lower.endsWith(".bmp") -> "🖼️"
                lower.endsWith(".pdf") || lower.endsWith(".doc") ||
                    lower.endsWith(".docx") || lower.endsWith(".txt") ||
                    lower.endsWith(".md") -> "📄"
                lower.endsWith(".mp3") || lower.endsWith(".wav") ||
                    lower.endsWith(".ogg") || lower.endsWith(".flac") -> "🎵"
                lower.endsWith(".mp4") || lower.endsWith(".mkv") ||
                    lower.endsWith(".avi") || lower.endsWith(".mov") -> "🎬"
                else -> "📃"
            }
        }

        fun formatSize(bytes: Long): String {
            if (bytes <= 0L) return "0 o"
            val units = arrayOf("o", "Ko", "Mo", "Go", "To")
            var value = bytes.toDouble()
            var index = 0
            while (value >= 1024.0 && index < units.size - 1) {
                value /= 1024.0
                index++
            }
            return if (index == 0) {
                "${value.toInt()} ${units[index]}"
            } else {
                String.format(Locale.FRANCE, "%.1f %s", value, units[index])
            }
        }
    }
}

/** Liste des éléments de la corbeille, avec bouton « Restaurer ». */
class TrashAdapter(
    private val onRestore: (TrashEntry) -> Unit
) : RecyclerView.Adapter<TrashAdapter.Holder>() {

    private val items = mutableListOf<TrashEntry>()

    fun submit(newItems: List<TrashEntry>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_trash, parent, false)
        return Holder(view)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: Holder, position: Int) {
        holder.bind(items[position])
    }

    inner class Holder(view: View) : RecyclerView.ViewHolder(view) {
        private val icon: TextView = view.findViewById(R.id.trashIcon)
        private val name: TextView = view.findViewById(R.id.trashName)
        private val sub: TextView = view.findViewById(R.id.trashSub)
        private val restore: TextView = view.findViewById(R.id.trashRestore)

        fun bind(entry: TrashEntry) {
            icon.text = if (entry.isDirectory) "📁" else "🗑️"
            name.text = entry.name
            sub.text = if (entry.isDirectory) {
                itemView.context.getString(R.string.folder_label)
            } else {
                FileAdapter.formatSize(entry.size)
            }
            restore.setOnClickListener { onRestore(entry) }
        }
    }
}

/** Grille de catégories de l'accueil (Images, Vidéos, Audio, APP, …). */
class CategoryAdapter(
    private val items: List<CategoryItem>,
    private val onClick: (CategoryItem) -> Unit
) : RecyclerView.Adapter<CategoryAdapter.Holder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_category, parent, false)
        return Holder(view)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: Holder, position: Int) {
        holder.bind(items[position])
    }

    inner class Holder(view: View) : RecyclerView.ViewHolder(view) {
        private val icon: TextView = view.findViewById(R.id.catIcon)
        private val label: TextView = view.findViewById(R.id.catLabel)

        fun bind(item: CategoryItem) {
            icon.text = item.emoji
            icon.backgroundTintList = ColorStateList.valueOf(
                ContextCompat.getColor(itemView.context, item.colorRes)
            )
            label.text = item.label
            itemView.setOnClickListener { onClick(item) }
        }
    }
}

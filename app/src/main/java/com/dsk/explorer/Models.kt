package com.dsk.explorer

import androidx.documentfile.provider.DocumentFile

/** Une entrée affichée dans la liste (dossier ou fichier). */
data class FileEntry(
    val document: DocumentFile,
    val name: String,
    val isDirectory: Boolean,
    val size: Long,
    val lastModified: Long,
    val mimeType: String?,
    val uriString: String
)

/** Mode du presse-papiers interne. */
enum class ClipboardMode { COPY, CUT }

/** Presse-papiers interne : éléments copiés ou coupés. */
data class Clipboard(
    val mode: ClipboardMode,
    val items: List<DocumentFile>
)

/** Limites de la recherche récursive (voir README). */
object SearchLimits {
    const val MAX_RESULTS = 300
    const val MAX_FOLDERS_VISITED = 1500
}

package com.dsk.explorer

import androidx.documentfile.provider.DocumentFile

/** Les quatre sections de la barre de navigation basse du prototype. */
enum class Section { HOME, FILES, TOOLS, NETWORK }

/** Affichage en liste ou en grille (bouton « Grille » / « Liste »). */
enum class ViewMode { LIST, GRID }

/** Critère de tri. Les dossiers restent toujours en premier. */
enum class SortMode { NAME, SIZE, DATE }

enum class ClipboardMode { COPY, CUT }

/** Un élément réel du stockage, converti depuis un DocumentFile. */
data class FileEntry(
    val doc: DocumentFile,
    val name: String,
    val isDirectory: Boolean,
    val size: Long,
    val lastModified: Long,
    val hidden: Boolean
)

/** Presse-papiers interne (copier / couper). */
data class Clipboard(
    val entries: List<DocumentFile>,
    val mode: ClipboardMode
)

/**
 * Un onglet de la barre d'onglets (« Stockage », « Téléchargements », + Onglet).
 * Chaque onglet garde son propre dossier courant et son historique de navigation.
 */
data class FolderTab(
    var id: Long,
    var title: String,
    var dir: DocumentFile,
    var path: String,
    val stack: MutableList<DocumentFile> = mutableListOf()
)

/** Élément présent dans le dossier .corbeille. */
data class TrashEntry(
    val doc: DocumentFile,
    val name: String,
    val isDirectory: Boolean,
    val size: Long
)

object Limits {
    /** Nombre maximum de résultats de recherche. */
    const val MAX_RESULTS = 300

    /** Nombre maximum de dossiers visités pendant une recherche. */
    const val MAX_DIRECTORIES = 1500

    /** Dossier de corbeille créé à la racine du dossier autorisé. */
    const val TRASH_DIR = ".corbeille"
}

/** Type de catégorie affichée sur l'accueil (comme dans EX File Explorer). */
enum class CategoryKind {
    IMAGES, VIDEOS, AUDIO, APPS, DOCUMENTS, ARCHIVES,
    TRASH, TOOLS, NETWORK, UNSUPPORTED
}

/** Une tuile de la grille « Catégories » de l'accueil. */
data class CategoryItem(
    val label: String,
    val emoji: String,
    val colorRes: Int,
    val kind: CategoryKind
)

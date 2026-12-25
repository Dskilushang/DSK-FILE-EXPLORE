package com.dsk.explorer

import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.documentfile.provider.DocumentFile
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.io.InputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * DSK Explorer — explorateur de fichiers natif (Kotlin, Storage Access Framework).
 * Aucune WebView, aucune donnée fictive, aucune permission large de stockage.
 */
class MainActivity : AppCompatActivity(), FileAdapter.OnFileActionListener {

    private lateinit var toolbar: Toolbar
    private lateinit var recyclerView: RecyclerView
    private lateinit var emptyView: TextView
    private lateinit var statusText: TextView
    private lateinit var searchBar: View
    private lateinit var searchInput: EditText
    private lateinit var searchButton: Button
    private lateinit var openStorageButton: Button
    private lateinit var actionBar: View
    private lateinit var selectionLabel: TextView
    private lateinit var btnCopy: Button
    private lateinit var btnCut: Button
    private lateinit var btnPaste: Button
    private lateinit var btnRename: Button
    private lateinit var btnDelete: Button
    private lateinit var btnProps: Button

    private lateinit var adapter: FileAdapter
    private lateinit var prefs: SharedPreferences

    /** Pile de navigation : le dernier élément est le dossier courant. */
    private val history: MutableList<DocumentFile> = mutableListOf()

    /** Dossier racine autorisé (conservé entre les lancements si possible). */
    private var rootDocument: DocumentFile? = null

    private var showHidden: Boolean = false
    private var clipboard: Clipboard? = null
    private var searchActive: Boolean = false
    private var searchResults: List<FileEntry> = emptyList()

    private val openDocumentTree =
        registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
            if (uri != null) {
                onRootChosen(uri)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = getSharedPreferences("dsk_explorer", MODE_PRIVATE)

        toolbar = findViewById(R.id.toolbar)
        recyclerView = findViewById(R.id.recyclerView)
        emptyView = findViewById(R.id.emptyView)
        statusText = findViewById(R.id.statusText)
        searchBar = findViewById(R.id.searchBar)
        searchInput = findViewById(R.id.searchInput)
        searchButton = findViewById(R.id.searchButton)
        openStorageButton = findViewById(R.id.openStorageButton)
        actionBar = findViewById(R.id.actionBar)
        selectionLabel = findViewById(R.id.selectionLabel)
        btnCopy = findViewById(R.id.btnCopy)
        btnCut = findViewById(R.id.btnCut)
        btnPaste = findViewById(R.id.btnPaste)
        btnRename = findViewById(R.id.btnRename)
        btnDelete = findViewById(R.id.btnDelete)
        btnProps = findViewById(R.id.btnProps)

        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.setDisplayShowHomeEnabled(true)

        adapter = FileAdapter(this)
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        openStorageButton.setOnClickListener { openDocumentTree.launch(null) }
        searchButton.setOnClickListener { runSearch() }
        searchInput.setOnEditorActionListener { _, _, _ ->
            runSearch()
            true
        }

        btnCopy.setOnClickListener { copySelection(ClipboardMode.COPY) }
        btnCut.setOnClickListener { copySelection(ClipboardMode.CUT) }
        btnPaste.setOnClickListener { pasteClipboard() }
        btnRename.setOnClickListener { renameSelection() }
        btnDelete.setOnClickListener { deleteSelection() }
        btnProps.setOnClickListener { showPropertiesSelection() }

        toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (!handleBack()) {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                    isEnabled = true
                }
            }
        })

        restoreRoot()
        refresh()
    }

    // ------------------------------------------------------------------ menu

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.menu_search -> {
                searchBar.visibility =
                    if (searchBar.visibility == View.VISIBLE) View.GONE else View.VISIBLE
                if (searchBar.visibility == View.VISIBLE) searchInput.requestFocus()
                true
            }
            R.id.menu_new_folder -> {
                createFolder()
                true
            }
            R.id.menu_show_hidden -> {
                showHidden = !showHidden
                item.isChecked = showHidden
                item.title = getString(
                    if (showHidden) R.string.hide_hidden else R.string.show_hidden
                )
                refresh()
                true
            }
            R.id.menu_open_storage -> {
                openDocumentTree.launch(null)
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    // ------------------------------------------------------------- racine SAF

    private fun onRootChosen(uri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or
            Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        try {
            contentResolver.takePersistableUriPermission(uri, flags)
        } catch (_: SecurityException) {
            // Le fournisseur ne propose pas toujours la persistance : on continue sans.
        }
        prefs.edit().putString("root_uri", uri.toString()).apply()
        val doc = DocumentFile.fromTreeUri(contentResolver, uri)
        if (doc != null && doc.exists()) {
            rootDocument = doc
            history.clear()
            history.add(doc)
            clipboard = null
            searchActive = false
            searchResults = emptyList()
            adapter.setSelectionMode(false)
            refresh()
        } else {
            toast(getString(R.string.msg_permission_lost))
        }
    }

    private fun restoreRoot() {
        val saved = prefs.getString("root_uri", null) ?: return
        val uri = Uri.parse(saved)
        val stillGranted = contentResolver.persistedUriPermissions.any {
            it.uri == uri &&
                it.isReadPermission && it.isWritePermission
        }
        if (!stillGranted) return
        val doc = DocumentFile.fromTreeUri(contentResolver, uri)
        if (doc != null && doc.exists()) {
            rootDocument = doc
            history.clear()
            history.add(doc)
        }
    }

    private fun currentFolder(): DocumentFile? = history.lastOrNull()

    // --------------------------------------------------------------- affichage

    private fun refresh() {
        val current = currentFolder()
        if (current == null) {
            adapter.submitList(emptyList())
            emptyView.visibility = View.VISIBLE
            emptyView.text = getString(R.string.empty_no_folder)
            statusText.visibility = View.GONE
            updateActionBar()
            return
        }

        if (searchActive) {
            adapter.submitList(searchResults)
            emptyView.visibility =
                if (searchResults.isEmpty()) View.VISIBLE else View.GONE
            emptyView.text = getString(R.string.empty_search)
            updateActionBar()
            return
        }

        val entries = listFolder(current)
        adapter.submitList(entries)
        emptyView.visibility = if (entries.isEmpty()) View.VISIBLE else View.GONE
        emptyView.text = getString(R.string.empty_folder)
        statusText.visibility = View.GONE
        updateActionBar()
    }

    private fun listFolder(folder: DocumentFile): List<FileEntry> {
        val children = try {
            folder.listFiles()
        } catch (_: Exception) {
            emptyArray<DocumentFile>()
        }
        return children
            .filter { showHidden || !it.name.startsWith(".") }
            .map { toEntry(it) }
            .sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase(Locale.FRANCE) }))
    }

    private fun toEntry(doc: DocumentFile): FileEntry = FileEntry(
        document = doc,
        name = doc.name ?: "—",
        isDirectory = doc.isDirectory,
        size = doc.length(),
        lastModified = doc.lastModified(),
        mimeType = doc.type,
        uriString = doc.uri.toString()
    )

    // ------------------------------------------------------------- navigation

    override fun onFileClick(entry: FileEntry) {
        if (adapter.isSelectionMode()) {
            adapter.toggleSelection(entry)
            updateActionBar()
            return
        }
        if (entry.isDirectory) {
            if (searchActive) {
                // Depuis la recherche : naviguer dans le dossier trouvé.
                val root = rootDocument ?: return
                history.clear()
                history.add(root)
                // Remonte jusqu'au dossier trouvé si possible via son parent.
                // DocumentFile ne donne pas le parent : on navigue directement.
                history.add(entry.document)
            } else {
                history.add(entry.document)
            }
            searchActive = false
            searchResults = emptyList()
            refresh()
        } else {
            openFile(entry)
        }
    }

    override fun onFileLongClick(entry: FileEntry) {
        if (!adapter.isSelectionMode()) {
            adapter.setSelectionMode(true)
        }
        adapter.select(entry)
        updateActionBar()
    }

    @Deprecated("Utilisé par le bouton retour système")
    override fun onBackPressed() {
        onBackPressedDispatcher.onBackPressed()
    }

    private fun handleBack(): Boolean {
        if (adapter.isSelectionMode()) {
            adapter.setSelectionMode(false)
            updateActionBar()
            return true
        }
        if (searchActive) {
            searchActive = false
            searchResults = emptyList()
            refresh()
            return true
        }
        if (history.size > 1) {
            history.removeAt(history.size - 1)
            refresh()
            return true
        }
        return false
    }

    // --------------------------------------------------------------- recherche

    private fun runSearch() {
        val root = rootDocument
        val query = searchInput.text.toString().trim().lowercase(Locale.FRANCE)
        if (root == null || query.isEmpty()) return

        statusText.visibility = View.VISIBLE
        statusText.text = getString(R.string.searching)

        Thread {
            val results = mutableListOf<FileEntry>()
            var visited = 0
            val stack = ArrayDeque<DocumentFile>()
            stack.add(root)
            while (stack.isNotEmpty() && results.size < SearchLimits.MAX_RESULTS) {
                val folder = stack.removeLast()
                visited++
                if (visited > SearchLimits.MAX_FOLDERS_VISITED) break
                val children = try {
                    folder.listFiles()
                } catch (_: Exception) {
                    emptyArray<DocumentFile>()
                }
                for (child in children) {
                    if (results.size >= SearchLimits.MAX_RESULTS) break
                    val name = child.name ?: continue
                    if (!showHidden && name.startsWith(".")) continue
                    if (name.lowercase(Locale.FRANCE).contains(query)) {
                        results.add(toEntry(child))
                    }
                    if (child.isDirectory) stack.add(child)
                }
            }
            val truncated = results.size >= SearchLimits.MAX_RESULTS
            runOnUiThread {
                searchActive = true
                searchResults = results.sortedWith(
                    compareBy({ !it.isDirectory }, { it.name.lowercase(Locale.FRANCE) })
                )
                statusText.visibility = View.VISIBLE
                statusText.text = getString(
                    if (truncated) R.string.search_results else R.string.search_results_ok,
                    results.size
                )
                refresh()
            }
        }.start()
    }

    // ------------------------------------------------------------- ouvrir fichier

    private fun openFile(entry: FileEntry) {
        val uri = entry.document.uri
        val mime = entry.mimeType ?: "*/*"
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
            toast(getString(R.string.msg_no_app))
            showProperties(entry)
        }
    }

    // --------------------------------------------------------------- propriétés

    private fun showPropertiesSelection() {
        val selected = adapter.selectedEntries()
        if (selected.isEmpty()) {
            toast(getString(R.string.msg_select_first))
            return
        }
        showProperties(selected.first())
    }

    private fun showProperties(entry: FileEntry) {
        val type = if (entry.isDirectory) {
            getString(R.string.folder)
        } else {
            entry.mimeType ?: getString(R.string.file)
        }
        val size = if (entry.isDirectory) "—" else formatSize(entry.size)
        val modified = if (entry.lastModified > 0) {
            SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE)
                .format(Date(entry.lastModified))
        } else {
            "—"
        }
        val text = buildString {
            append(getString(R.string.prop_name)).append(" : ").append(entry.name).append("\n\n")
            append(getString(R.string.prop_type)).append(" : ").append(type).append("\n\n")
            append(getString(R.string.prop_size)).append(" : ").append(size).append("\n\n")
            append(getString(R.string.prop_modified)).append(" : ").append(modified).append("\n\n")
            append(getString(R.string.prop_uri)).append(" : ").append(entry.uriString)
        }
        val view = layoutInflater.inflate(R.layout.dialog_properties, null)
        view.findViewById<TextView>(R.id.propertiesText).text = text
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.dialog_properties_title))
            .setView(view)
            .setPositiveButton(getString(R.string.close), null)
            .show()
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

    // --------------------------------------------------------------- création

    private fun createFolder() {
        val current = currentFolder()
        if (current == null) {
            toast(getString(R.string.empty_no_folder))
            return
        }
        if (!current.canWrite()) {
            toast(getString(R.string.msg_no_write))
            return
        }
        showInputDialog(getString(R.string.dialog_new_folder_title), "") { name ->
            val clean = name.trim()
            if (clean.isEmpty() || clean.contains("/")) {
                toast(getString(R.string.msg_invalid_name))
                return@showInputDialog
            }
            val created = current.createDirectory(clean)
            if (created != null) {
                toast(getString(R.string.msg_folder_created))
                refresh()
            } else {
                toast(getString(R.string.msg_name_exists))
            }
        }
    }

    // --------------------------------------------------------------- sélection

    private fun copySelection(mode: ClipboardMode) {
        val selected = adapter.selectedEntries()
        if (selected.isEmpty()) {
            toast(getString(R.string.msg_select_first))
            return
        }
        clipboard = Clipboard(mode, selected.map { it.document })
        toast(
            getString(
                if (mode == ClipboardMode.COPY) R.string.msg_copied else R.string.msg_cut
            )
        )
        adapter.setSelectionMode(false)
        updateActionBar()
    }

    private fun pasteClipboard() {
        val clip = clipboard
        val dest = currentFolder()
        if (clip == null || clip.items.isEmpty()) {
            toast(getString(R.string.msg_nothing_to_paste))
            return
        }
        if (dest == null || !dest.canWrite()) {
            toast(getString(R.string.msg_no_write))
            return
        }
        Thread {
            var ok = true
            for (source in clip.items) {
                // Évite de coller un dossier dans lui-même.
                if (isDescendantOf(source, dest)) {
                    ok = false
                    continue
                }
                val copied = copyDocument(source, dest)
                if (copied == null) {
                    ok = false
                } else if (clip.mode == ClipboardMode.CUT) {
                    source.delete()
                }
            }
            runOnUiThread {
                if (clip.mode == ClipboardMode.CUT && ok) clipboard = null
                toast(
                    if (ok) getString(R.string.msg_pasted) else getString(R.string.msg_error)
                )
                refresh()
            }
        }.start()
    }

    private fun isDescendantOf(ancestor: DocumentFile, candidate: DocumentFile): Boolean {
        // DocumentFile n'expose pas le parent : on compare les URI.
        // Le collage dans le même dossier est autorisé (copie avec suffixe).
        return ancestor.uri == candidate.uri
    }

    private fun renameSelection() {
        val selected = adapter.selectedEntries()
        if (selected.isEmpty()) {
            toast(getString(R.string.msg_select_first))
            return
        }
        val entry = selected.first()
        showInputDialog(getString(R.string.dialog_rename_title), entry.name) { name ->
            val clean = name.trim()
            if (clean.isEmpty() || clean.contains("/")) {
                toast(getString(R.string.msg_invalid_name))
                return@showInputDialog
            }
            val ok = entry.document.renameTo(clean)
            if (ok) {
                toast(getString(R.string.msg_renamed))
                adapter.setSelectionMode(false)
                refresh()
            } else {
                toast(getString(R.string.msg_name_exists))
            }
        }
    }

    private fun deleteSelection() {
        val selected = adapter.selectedEntries()
        if (selected.isEmpty()) {
            toast(getString(R.string.msg_select_first))
            return
        }
        val message = if (selected.size == 1) {
            getString(R.string.dialog_delete_message, selected.first().name)
        } else {
            getString(R.string.dialog_delete_message_multi, selected.size)
        }
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.dialog_delete_title))
            .setMessage(message)
            .setPositiveButton(getString(R.string.delete)) { _, _ ->
                Thread {
                    for (entry in selected) {
                        entry.document.delete()
                    }
                    runOnUiThread {
                        toast(getString(R.string.msg_deleted))
                        adapter.setSelectionMode(false)
                        refresh()
                    }
                }.start()
            }
            .setNegativeButton(getString(R.string.cancel), null)
            .show()
    }

    // --------------------------------------------------------------- copie / déplacement

    /** Copie récursive (repli par flux si le fournisseur ne sait pas copier). */
    private fun copyDocument(source: DocumentFile, destParent: DocumentFile): DocumentFile? {
        val name = source.name ?: return null
        val unique = uniqueName(destParent, name)
        return if (source.isDirectory) {
            val newDir = destParent.createDirectory(unique) ?: return null
            val children = try {
                source.listFiles()
            } catch (_: Exception) {
                emptyArray<DocumentFile>()
            }
            for (child in children) {
                copyDocument(child, newDir)
            }
            newDir
        } else {
            val mime = source.type ?: "application/octet-stream"
            val newFile = destParent.createFile(mime, unique) ?: return null
            copyStream(source, newFile)
            newFile
        }
    }

    private fun copyStream(source: DocumentFile, dest: DocumentFile): Boolean {
        var input: InputStream? = null
        var output: OutputStream? = null
        return try {
            input = contentResolver.openInputStream(source.uri)
            output = contentResolver.openOutputStream(dest.uri)
            if (input == null || output == null) return false
            val buffer = ByteArray(8192)
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                output.write(buffer, 0, read)
            }
            output.flush()
            true
        } catch (_: Exception) {
            false
        } finally {
            try { input?.close() } catch (_: Exception) { }
            try { output?.close() } catch (_: Exception) { }
        }
    }

    private fun uniqueName(parent: DocumentFile, base: String): String {
        val existing = parent.listFiles().mapNotNull { it.name }.toSet()
        if (!existing.contains(base)) return base
        val dot = base.lastIndexOf('.')
        val stem = if (dot > 0) base.substring(0, dot) else base
        val ext = if (dot > 0) base.substring(dot) else ""
        var i = 1
        while (true) {
            val candidate = "$stem ($i)$ext"
            if (!existing.contains(candidate)) return candidate
            i++
        }
    }

    // --------------------------------------------------------------- divers

    private fun showInputDialog(title: String, initial: String, onOk: (String) -> Unit) {
        val view = layoutInflater.inflate(R.layout.dialog_input, null)
        val input = view.findViewById<EditText>(R.id.dialogInput)
        input.setText(initial)
        input.setSelection(initial.length)
        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(view)
            .setPositiveButton(getString(R.string.ok)) { _, _ ->
                onOk(input.text.toString())
            }
            .setNegativeButton(getString(R.string.cancel), null)
            .show()
    }

    private fun updateActionBar() {
        val selection = adapter.selectedCount()
        val hasSelection = adapter.isSelectionMode() && selection > 0
        val hasClipboard = clipboard != null && !clipboard!!.items.isEmpty()
        actionBar.visibility =
            if (hasSelection || hasClipboard) View.VISIBLE else View.GONE
        selectionLabel.text = getString(R.string.selected_count, selection)
        btnPaste.isEnabled = hasClipboard && currentFolder()?.canWrite() == true
        btnRename.isEnabled = selection == 1
        btnProps.isEnabled = selection == 1
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}

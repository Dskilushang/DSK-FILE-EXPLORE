package com.dsk.explorer

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.io.File
import java.net.Inet4Address
import java.net.NetworkInterface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    // ---------- préférences ----------
    private lateinit var prefs: SharedPreferences

    // ---------- adaptateurs ----------
    private lateinit var adapter: FileAdapter
    private lateinit var trashAdapter: TrashAdapter

    // ---------- vues ----------
    private lateinit var headerTitle: TextView
    private lateinit var btnHidden: TextView
    private lateinit var btnViewMode: TextView
    private lateinit var btnNewFolder: TextView
    private lateinit var btnSearch: TextView
    private lateinit var btnCancel: TextView

    private lateinit var sectionHome: View
    private lateinit var sectionFiles: View
    private lateinit var sectionTools: View
    private lateinit var sectionNetwork: View

    private lateinit var navHome: View
    private lateinit var navFiles: View
    private lateinit var navTools: View
    private lateinit var navNetwork: View
    private lateinit var navHomeLabel: TextView
    private lateinit var navFilesLabel: TextView
    private lateinit var navToolsLabel: TextView
    private lateinit var navNetworkLabel: TextView

    private lateinit var storageBar: ProgressBar
    private lateinit var storageText: TextView
    private lateinit var storagePercent: TextView
    private lateinit var analyserCard: View
    private lateinit var categoryList: RecyclerView
    private lateinit var btnAllFiles: TextView
    private lateinit var allFilesState: TextView
    private lateinit var homePathText: TextView

    private lateinit var tabsContainer: LinearLayout
    private lateinit var btnGoUp: TextView
    private lateinit var pathText: TextView
    private lateinit var recyclerView: RecyclerView
    private lateinit var emptyView: View
    private lateinit var emptyText: TextView
    private lateinit var btnOpenStorage: TextView

    private lateinit var actionBarScroll: View
    private lateinit var actionBar: LinearLayout

    private lateinit var trashTitle: TextView
    private lateinit var trashEmptyText: TextView
    private lateinit var trashList: RecyclerView
    private lateinit var btnEmptyTrash: TextView

    private lateinit var ipText: TextView

    // ---------- état ----------
    private var rootDir: DocumentFile? = null
    private val tabs = mutableListOf<FolderTab>()
    private var activeTab = 0
    private var section = Section.HOME
    private var viewMode = ViewMode.LIST
    private var sortMode = SortMode.NAME
    private var showHidden = false
    private var clipboard: Clipboard? = null

    /** Nom de la recherche en cours, ou null si l'on affiche un dossier. */
    private var searchQuery: String? = null

    private val openTreeLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri != null) onTreeChosen(uri)
        }

    private val storagePermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                openAllFiles()
            } else {
                toastMsg(getString(R.string.msg_all_files_refused))
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        bindViews()
        setupRecycler()
        setupHeader()
        setupBottomNav()
        setupHome()
        setupTools()
        setupNetwork()
        setupBackHandling()

        restoreRoot()

        showSection(Section.HOME)
        refreshStorage()
        refreshTrash()

        if (rootDir == null && !isAllFilesGranted()) {
            showAccessChoice()
        }

    }

    override fun onStart() {
        super.onStart()
        refreshStorage()
        refreshAllFilesState()
    }

    // =====================================================================
    // Liaison des vues
    // =====================================================================

    private fun bindViews() {
        headerTitle = findViewById(R.id.headerTitle)
        btnHidden = findViewById(R.id.btnHidden)
        btnViewMode = findViewById(R.id.btnViewMode)
        btnNewFolder = findViewById(R.id.btnNewFolder)
        btnSearch = findViewById(R.id.btnSearch)
        btnCancel = findViewById(R.id.btnCancel)

        sectionHome = findViewById(R.id.sectionHome)
        sectionFiles = findViewById(R.id.sectionFiles)
        sectionTools = findViewById(R.id.sectionTools)
        sectionNetwork = findViewById(R.id.sectionNetwork)

        navHome = findViewById(R.id.navHome)
        navFiles = findViewById(R.id.navFiles)
        navTools = findViewById(R.id.navTools)
        navNetwork = findViewById(R.id.navNetwork)
        navHomeLabel = findViewById(R.id.navHomeLabel)
        navFilesLabel = findViewById(R.id.navFilesLabel)
        navToolsLabel = findViewById(R.id.navToolsLabel)
        navNetworkLabel = findViewById(R.id.navNetworkLabel)

        storageBar = findViewById(R.id.storageBar)
        storageText = findViewById(R.id.storageText)
        storagePercent = findViewById(R.id.storagePercent)
        analyserCard = findViewById(R.id.analyserCard)
        categoryList = findViewById(R.id.categoryList)
        btnAllFiles = findViewById(R.id.btnAllFiles)
        allFilesState = findViewById(R.id.allFilesState)
        homePathText = findViewById(R.id.homePathText)

        tabsContainer = findViewById(R.id.tabsContainer)
        btnGoUp = findViewById(R.id.btnGoUp)
        pathText = findViewById(R.id.pathText)
        recyclerView = findViewById(R.id.recyclerView)
        emptyView = findViewById(R.id.emptyView)
        emptyText = findViewById(R.id.emptyText)
        btnOpenStorage = findViewById(R.id.btnOpenStorage)

        actionBarScroll = findViewById(R.id.actionBarScroll)
        actionBar = findViewById(R.id.actionBar)

        trashTitle = findViewById(R.id.trashTitle)
        trashEmptyText = findViewById(R.id.trashEmptyText)
        trashList = findViewById(R.id.trashList)
        btnEmptyTrash = findViewById(R.id.btnEmptyTrash)

        ipText = findViewById(R.id.ipText)
    }

    private fun setupRecycler() {
        adapter = FileAdapter(
            onOpen = { entry -> onEntryClicked(entry) },
            onLongPress = { entry ->
                adapter.toggle(entry)
                updateHeader()
            }
        )
        recyclerView.adapter = adapter
        recyclerView.setHasFixedSize(false)
        applyLayoutManager()

        trashAdapter = TrashAdapter { entry -> restoreFromTrash(entry) }
        trashList.adapter = trashAdapter
        trashList.layoutManager = LinearLayoutManager(this)
    }

    private fun applyLayoutManager() {
        recyclerView.layoutManager = if (viewMode == ViewMode.GRID) {
            GridLayoutManager(this, 2)
        } else {
            LinearLayoutManager(this)
        }
    }

    // =====================================================================
    // En-tête et barre d'actions
    // =====================================================================

    private fun setupHeader() {
        btnHidden.setOnClickListener {
            showHidden = !showHidden
            searchQuery = null
            loadCurrent()
        }
        btnViewMode.setOnClickListener {
            viewMode = if (viewMode == ViewMode.LIST) ViewMode.GRID else ViewMode.LIST
            adapter.viewMode = viewMode
            applyLayoutManager()
            updateHeader()
        }
        btnNewFolder.setOnClickListener { askNewFolder() }
        btnSearch.setOnClickListener { askSearch() }
        btnCancel.setOnClickListener {
            adapter.clearSelection()
            updateHeader()
        }
    }

    private fun updateHeader() {
        val selectedCount = adapter.selectedCount()
        val fileActionsVisible = section == Section.FILES && selectedCount == 0
        val visible = if (fileActionsVisible) View.VISIBLE else View.GONE

        btnHidden.visibility = visible
        btnViewMode.visibility = visible
        btnNewFolder.visibility = visible
        btnSearch.visibility = visible
        btnCancel.visibility = if (selectedCount > 0) View.VISIBLE else View.GONE

        headerTitle.text = if (selectedCount > 0) {
            getString(R.string.selected_count, selectedCount)
        } else {
            getString(R.string.app_name)
        }

        btnHidden.text = getString(
            if (showHidden) R.string.header_hidden_on else R.string.header_hidden
        )
        btnViewMode.text = getString(
            if (viewMode == ViewMode.LIST) R.string.header_grid else R.string.header_list
        )

        updateActionBar(selectedCount)
    }

    private fun updateActionBar(selectedCount: Int) {
        val clip = clipboard
        if (selectedCount == 0 && clip == null) {
            actionBarScroll.visibility = View.GONE
            actionBar.removeAllViews()
            return
        }

        actionBarScroll.visibility = View.VISIBLE
        actionBar.removeAllViews()

        if (selectedCount > 0) {
            addAction(getString(R.string.action_copy), R.drawable.bg_button) {
                takeClipboard(ClipboardMode.COPY)
            }
            addAction(getString(R.string.action_cut), R.drawable.bg_button) {
                takeClipboard(ClipboardMode.CUT)
            }
            if (selectedCount == 1) {
                addAction(getString(R.string.action_rename), R.drawable.bg_button) {
                    askRename()
                }
            }
            addAction(getString(R.string.action_trash), R.drawable.bg_button_danger) {
                moveSelectionToTrash()
            }
            addAction(getString(R.string.action_delete), R.drawable.bg_button_danger) {
                confirmDelete()
            }
            addAction(getString(R.string.action_properties), R.drawable.bg_button) {
                showProperties(null)
            }
        }

        if (clip != null) {
            addAction(getString(R.string.action_paste, clip.entries.size), R.drawable.bg_button_primary) {
                pasteClipboard()
            }
        }
    }

    private fun addAction(label: String, backgroundRes: Int, onClick: () -> Unit) {
        val button = TextView(this)
        button.text = label
        button.textSize = 13f
        button.typeface = Typeface.create(button.typeface, Typeface.BOLD)
        button.setTextColor(ContextCompat.getColor(this, R.color.text))
        button.setBackgroundResource(backgroundRes)
        button.setPadding(dp(12), dp(8), dp(12), dp(8))
        button.isClickable = true
        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        params.marginEnd = dp(8)
        button.layoutParams = params
        button.setOnClickListener { onClick() }
        actionBar.addView(button)
    }

    // =====================================================================
    // Sections et navigation basse
    // =====================================================================

    private fun setupBottomNav() {
        navHome.setOnClickListener { showSection(Section.HOME) }
        navFiles.setOnClickListener { showSection(Section.FILES) }
        navTools.setOnClickListener {
            refreshTrash()
            showSection(Section.TOOLS)
        }
        navNetwork.setOnClickListener { showSection(Section.NETWORK) }
    }

    private fun showSection(newSection: Section) {
        section = newSection

        sectionHome.visibility = if (newSection == Section.HOME) View.VISIBLE else View.GONE
        sectionFiles.visibility = if (newSection == Section.FILES) View.VISIBLE else View.GONE
        sectionTools.visibility = if (newSection == Section.TOOLS) View.VISIBLE else View.GONE
        sectionNetwork.visibility = if (newSection == Section.NETWORK) View.VISIBLE else View.GONE

        styleNavItem(navHome, navHomeLabel, newSection == Section.HOME)
        styleNavItem(navFiles, navFilesLabel, newSection == Section.FILES)
        styleNavItem(navTools, navToolsLabel, newSection == Section.TOOLS)
        styleNavItem(navNetwork, navNetworkLabel, newSection == Section.NETWORK)

        if (newSection != Section.FILES) {
            adapter.clearSelection()
            actionBarScroll.visibility = View.GONE
        } else {
            updateTabs()
            if (!tabs.isEmpty()) loadCurrent()
        }

        updateHeader()
    }

    private fun styleNavItem(container: View, label: TextView, active: Boolean) {
        container.setBackgroundColor(
            ContextCompat.getColor(
                this,
                if (active) R.color.primary_soft else android.R.color.transparent
            )
        )
        label.setTextColor(
            ContextCompat.getColor(this, if (active) R.color.text else R.color.muted)
        )
    }

    // =====================================================================
    // Accueil
    // =====================================================================

    // =====================================================================
    // Mode « Accès à tous les fichiers » (comme EX File Explorer)
    // =====================================================================

    private fun isAllFilesGranted(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun refreshAllFilesState() {
        val granted = isAllFilesGranted()
        allFilesState.text = getString(
            if (granted) R.string.all_files_granted else R.string.all_files_not_granted
        )
        btnAllFiles.text = getString(
            if (granted) R.string.all_files_open else R.string.all_files_grant
        )
    }

    private fun requestAllFiles() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val direct = Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:" + packageName)
            )
            try {
                startActivity(direct)
            } catch (e: Exception) {
                try {
                    startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                } catch (e2: Exception) {
                    toastMsg(getString(R.string.msg_error))
                }
            }
        } else {
            storagePermissionLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    /** Ouvre tout le stockage partagé, sans passer par le sélecteur de dossier. */
    private fun openAllFiles() {
        if (!isAllFilesGranted()) {
            refreshAllFilesState()
            requestAllFiles()
            return
        }

        val rootFile = Environment.getExternalStorageDirectory()
        if (rootFile == null || !rootFile.canRead()) {
            toastMsg(getString(R.string.msg_error))
            return
        }

        val root = DocumentFile.fromFile(rootFile)
        rootDir = root
        prefs.edit().putString(KEY_ROOT_URI, "file://" + rootFile.absolutePath).apply()

        val name = root.name ?: getString(R.string.tab_default)
        tabs.clear()
        tabs.add(FolderTab(id = 0L, title = name, dir = root, path = name))
        activeTab = 0
        clipboard = null
        searchQuery = null

        showSection(Section.FILES)
        loadCurrent()
        updateTabs()
        refreshAllFilesState()
    }

    private fun setupHome() {
        findViewById<TextView>(R.id.homeOpenStorage).setOnClickListener { openStorage() }
        findViewById<View>(R.id.storageCard).setOnClickListener { openRoot() }
        analyserCard.setOnClickListener { showStorageAnalysis() }

        btnAllFiles.setOnClickListener {
            if (isAllFilesGranted()) openAllFiles() else requestAllFiles()
        }

        categoryList.layoutManager = GridLayoutManager(this, 4)
        categoryList.adapter = CategoryAdapter(buildCategories()) { item ->
            onCategoryClicked(item)
        }
    }

    /** Tuiles de l'accueil, comme dans EX File Explorer. */
    private fun buildCategories(): List<CategoryItem> = listOf(
        CategoryItem(getString(R.string.cat_label_images), "🖼️", R.color.cat_images, CategoryKind.IMAGES),
        CategoryItem(getString(R.string.cat_label_videos), "🎬", R.color.cat_videos, CategoryKind.VIDEOS),
        CategoryItem(getString(R.string.cat_label_audio), "🎵", R.color.cat_audio, CategoryKind.AUDIO),
        CategoryItem(getString(R.string.cat_label_apps), "🤖", R.color.cat_apps, CategoryKind.APPS),
        CategoryItem(getString(R.string.cat_label_cleaner), "🧹", R.color.cat_cleaner, CategoryKind.UNSUPPORTED),
        CategoryItem(getString(R.string.cat_label_hidden_videos), "🎭", R.color.cat_hidden_media, CategoryKind.UNSUPPORTED),
        CategoryItem(getString(R.string.cat_label_hidden_images), "🎨", R.color.cat_hidden_media, CategoryKind.UNSUPPORTED),
        CategoryItem(getString(R.string.cat_label_new_files), "📥", R.color.cat_new_files, CategoryKind.UNSUPPORTED),
        CategoryItem(getString(R.string.cat_label_archives), "🗜️", R.color.cat_archives, CategoryKind.ARCHIVES),
        CategoryItem(getString(R.string.cat_label_remote), "📡", R.color.cat_remote, CategoryKind.UNSUPPORTED),
        CategoryItem(getString(R.string.cat_label_cloud), "☁️", R.color.cat_cloud, CategoryKind.UNSUPPORTED),
        CategoryItem(getString(R.string.cat_label_docs), "📄", R.color.cat_docs, CategoryKind.DOCUMENTS),
        CategoryItem(getString(R.string.cat_label_lan), "🌐", R.color.cat_lan, CategoryKind.NETWORK),
        CategoryItem(getString(R.string.cat_label_ftp), "🔌", R.color.cat_ftp, CategoryKind.NETWORK),
        CategoryItem(getString(R.string.cat_label_trash), "🗑️", R.color.cat_trash, CategoryKind.TRASH),
        CategoryItem(getString(R.string.cat_label_tools), "🧰", R.color.cat_tools, CategoryKind.TOOLS)
    )

    private fun onCategoryClicked(item: CategoryItem) {
        when (item.kind) {
            CategoryKind.TRASH -> {
                refreshTrash()
                showSection(Section.TOOLS)
            }
            CategoryKind.TOOLS -> showSection(Section.TOOLS)
            CategoryKind.NETWORK -> showSection(Section.NETWORK)
            CategoryKind.UNSUPPORTED -> AlertDialog.Builder(this)
                .setTitle(item.label)
                .setMessage(
                    getString(R.string.msg_not_available, item.label) + "\n\n" +
                        "Raison : cette fonction d'EX File Explorer n'a pas d'équivalent " +
                        "accessible par le Storage Access Framework. Elle sera étudiée " +
                        "au cas par cas plutôt que simulée."
                )
                .setPositiveButton(R.string.close, null)
                .show()
            else -> openCategoryType(item.kind, item.label)
        }
    }

    /** Analyse le dossier courant et n'affiche que les fichiers d'un type. */
    private fun openCategoryType(kind: CategoryKind, title: String) {
        val start = currentDir() ?: rootDir
        if (start == null) {
            openStorage()
            return
        }
        toastMsg(getString(R.string.msg_scan_category))

        Thread {
            val matches = ArrayList<FileEntry>()
            val queue = ArrayDeque<DocumentFile>()
            queue.addLast(start)
            var visited = 0

            while (queue.isNotEmpty() && matches.size < Limits.MAX_RESULTS) {
                val dir = queue.removeFirst()
                visited++
                if (visited > Limits.MAX_DIRECTORIES) break

                val children = try {
                    dir.listFiles()
                } catch (e: Exception) {
                    emptyArray<DocumentFile>()
                }

                for (child in children) {
                    if (child.isDirectory) {
                        queue.addLast(child)
                        continue
                    }
                    val name = child.name ?: continue
                    if (name.startsWith(".") && !showHidden) continue
                    if (matchesCategory(kind, name)) {
                        matches.add(toEntry(child))
                        if (matches.size >= Limits.MAX_RESULTS) break
                    }
                }
            }

            runOnUiThread {
                showSection(Section.FILES)
                adapter.clearSelection()
                adapter.submit(matches)
                pathText.text = title + " — " + matches.size
                btnGoUp.visibility = View.GONE
                if (matches.isEmpty()) {
                    showEmpty(getString(R.string.msg_results, 0), withButton = false)
                } else {
                    showEmpty(null, withButton = false)
                }
                updateHeader()
            }
        }.start()
    }

    private fun matchesCategory(kind: CategoryKind, name: String): Boolean {
        val lower = name.lowercase(Locale.FRANCE)
        return when (kind) {
            CategoryKind.IMAGES -> listOf(".jpg", ".jpeg", ".png", ".gif", ".webp", ".bmp")
                .any { lower.endsWith(it) }
            CategoryKind.VIDEOS -> listOf(".mp4", ".mkv", ".avi", ".mov", ".3gp", ".webm")
                .any { lower.endsWith(it) }
            CategoryKind.AUDIO -> listOf(".mp3", ".wav", ".ogg", ".flac", ".m4a", ".aac")
                .any { lower.endsWith(it) }
            CategoryKind.APPS -> lower.endsWith(".apk")
            CategoryKind.DOCUMENTS -> listOf(
                ".pdf", ".doc", ".docx", ".txt", ".md", ".xls", ".xlsx",
                ".ppt", ".pptx", ".csv"
            ).any { lower.endsWith(it) }
            CategoryKind.ARCHIVES -> listOf(".zip", ".rar", ".7z", ".tar", ".gz")
                .any { lower.endsWith(it) }
            else -> false
        }
    }

    /** Analyseur de fichiers : chiffres réels du stockage interne. */
    private fun showStorageAnalysis() {
        val message = try {
            val stat = StatFs(Environment.getDataDirectory().absolutePath)
            val total = stat.blockCountLong * stat.blockSizeLong
            val free = stat.availableBlocksLong * stat.blockSizeLong
            val used = (total - free).coerceAtLeast(0L)
            val percent = if (total > 0L) ((used * 100L) / total).toInt() else 0
            getString(
                R.string.analyser_dialog,
                FileAdapter.formatSize(used),
                FileAdapter.formatSize(free),
                FileAdapter.formatSize(total),
                percent
            )
        } catch (e: Exception) {
            getString(R.string.msg_error)
        }

        AlertDialog.Builder(this)
            .setTitle(R.string.analyser_title)
            .setMessage(message)
            .setPositiveButton(R.string.close, null)
            .show()
    }

    private fun refreshStorage() {
        try {
            val stat = StatFs(Environment.getDataDirectory().absolutePath)
            val total = stat.blockCountLong * stat.blockSizeLong
            val free = stat.availableBlocksLong * stat.blockSizeLong
            val used = (total - free).coerceAtLeast(0L)
            val percent = if (total > 0L) ((used * 100L) / total).toInt() else 0
            storageBar.progress = percent
            storagePercent.text = percent.toString() + " %"
            storageText.text = getString(
                R.string.storage_usage,
                FileAdapter.formatSize(used),
                FileAdapter.formatSize(total)
            )
        } catch (e: Exception) {
            storageBar.progress = 0
            storageText.text = "—"
        }
    }

    private fun openCategory(vararg names: String) {
        val root = rootDir
        if (root == null) {
            openStorage()
            return
        }
        val found = names.firstNotNullOfOrNull { root.findFile(it) }
        if (found == null || !found.isDirectory) {
            toastMsg(getString(R.string.msg_error))
            return
        }
        val tab = currentTab()
        if (tab == null) {
            tabs.clear()
            tabs.add(
                FolderTab(
                    id = 0L,
                    title = found.name ?: getString(R.string.tab_default),
                    dir = found,
                    path = pathOf(root, found)
                )
            )
            activeTab = 0
        } else {
            tab.stack.clear()
            tab.stack.add(root)
            tab.dir = found
            tab.title = found.name ?: tab.title
            tab.path = pathOf(root, found)
        }
        searchQuery = null
        showSection(Section.FILES)
        loadCurrent()
        updateTabs()
    }

    private fun openRoot() {
        val root = rootDir
        if (root == null) {
            openStorage()
            return
        }
        val tab = currentTab()
        if (tab == null) {
            tabs.clear()
            tabs.add(
                FolderTab(
                    id = 0L,
                    title = root.name ?: getString(R.string.tab_default),
                    dir = root,
                    path = root.name ?: getString(R.string.tab_default)
                )
            )
            activeTab = 0
        } else {
            tab.stack.clear()
            tab.dir = root
            tab.title = root.name ?: getString(R.string.tab_default)
            tab.path = root.name ?: getString(R.string.tab_default)
        }
        searchQuery = null
        showSection(Section.FILES)
        loadCurrent()
        updateTabs()
    }

    // =====================================================================
    // Ouverture du stockage (SAF)
    // =====================================================================

    private fun openStorage() {
        try {
            openTreeLauncher.launch(null)
        } catch (e: Exception) {
            toastMsg(getString(R.string.msg_error))
        }
    }

    private fun onTreeChosen(uri: Uri) {
        try {
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        } catch (e: SecurityException) {
            // Certains fournisseurs n'autorisent pas la persistance : on continue quand même.
        }

        val dir = DocumentFile.fromTreeUri(this, uri) ?: run {
            toastMsg(getString(R.string.msg_error))
            return
        }
        if (!dir.exists()) {
            toastMsg(getString(R.string.msg_error))
            return
        }

        rootDir = dir
        prefs.edit().putString(KEY_ROOT_URI, uri.toString()).apply()

        val name = dir.name ?: getString(R.string.tab_default)
        tabs.clear()
        tabs.add(FolderTab(id = 0L, title = name, dir = dir, path = name))
        activeTab = 0
        clipboard = null
        searchQuery = null

        showSection(Section.FILES)
        loadCurrent()
        updateTabs()
    }

    private fun restoreRoot() {
        val saved = prefs.getString(KEY_ROOT_URI, null) ?: return
        val uri = try {
            Uri.parse(saved)
        } catch (e: Exception) {
            return
        }

        if (uri.scheme == "file") {
            // Racine ouverte en mode « Accès à tous les fichiers ».
            if (!isAllFilesGranted()) return
            val path = uri.path ?: return
            val file = File(path)
            if (!file.exists() || !file.canRead()) return
            val dir = DocumentFile.fromFile(file)
            rootDir = dir
            val name = dir.name ?: getString(R.string.tab_default)
            tabs.clear()
            tabs.add(FolderTab(id = 0L, title = name, dir = dir, path = name))
            activeTab = 0
            homePathText.text = name
            return
        }

        val hasPermission = try {
            contentResolver.persistedUriPermissions.any {
                it.uri == uri && it.isReadPermission
            }
        } catch (e: Exception) {
            false
        }
        if (!hasPermission) return

        val dir = DocumentFile.fromTreeUri(this, uri) ?: return
        if (!dir.exists() || !dir.canRead()) return

        rootDir = dir
        val name = dir.name ?: getString(R.string.tab_default)
        tabs.clear()
        tabs.add(FolderTab(id = 0L, title = name, dir = dir, path = name))
        activeTab = 0
        homePathText.text = name
    }

    // =====================================================================
    // Chargement et navigation
    // =====================================================================

    private fun currentTab(): FolderTab? = tabs.getOrNull(activeTab)

    private fun currentDir(): DocumentFile? = currentTab()?.dir

    private fun loadCurrent() {
        val dir = currentDir()
        if (dir == null || !dir.exists() || !dir.canRead()) {
            adapter.clearSelection()
            adapter.submit(emptyList())
            pathText.text = getString(R.string.no_root_short)
            homePathText.text = getString(R.string.no_root_short)
            btnGoUp.visibility = View.GONE
            showEmpty(getString(R.string.empty_no_root), withButton = true)
            updateHeader()
            updateTabs()
            return
        }

        val collected = ArrayList<FileEntry>()
        try {
            dir.listFiles().forEach { child ->
                val entry = toEntry(child)
                if (showHidden || !entry.hidden) collected.add(entry)
            }
        } catch (e: Exception) {
            toastMsg(getString(R.string.msg_error))
        }

        collected.sortWith(entryComparator())

        adapter.clearSelection()
        adapter.submit(collected)

        val tab = currentTab()
        val path = tab?.path ?: (dir.name ?: "")
        pathText.text = path
        homePathText.text = path
        btnGoUp.visibility = if (tab != null && tab.stack.isNotEmpty()) View.VISIBLE else View.GONE

        if (collected.isEmpty()) {
            showEmpty(getString(R.string.empty_folder), withButton = false)
        } else {
            showEmpty(null, withButton = false)
        }

        updateHeader()
        updateTabs()
    }

    private fun toEntry(doc: DocumentFile): FileEntry {
        val name = doc.name ?: "(sans nom)"
        val isDirectory = doc.isDirectory
        val size = if (isDirectory) 0L else doc.length()
        val modified = doc.lastModified()
        return FileEntry(
            doc = doc,
            name = name,
            isDirectory = isDirectory,
            size = size,
            lastModified = modified,
            hidden = name.startsWith(".")
        )
    }

    private fun entryComparator(): Comparator<FileEntry> {
        return Comparator { a, b ->
            if (a.isDirectory != b.isDirectory) {
                if (a.isDirectory) -1 else 1
            } else {
                when (sortMode) {
                    SortMode.SIZE -> b.size.compareTo(a.size)
                    SortMode.DATE -> b.lastModified.compareTo(a.lastModified)
                    SortMode.NAME -> a.name.compareTo(b.name, ignoreCase = true)
                }
            }
        }
    }

    private fun onEntryClicked(entry: FileEntry) {
        if (adapter.selectedCount() > 0) {
            adapter.toggle(entry)
            updateHeader()
            return
        }
        if (entry.isDirectory) enterDirectory(entry) else openFile(entry)
    }

    private fun enterDirectory(entry: FileEntry) {
        val tab = currentTab() ?: return
        tab.stack.add(tab.dir)
        tab.dir = entry.doc
        tab.title = entry.name
        tab.path = "${tab.path} / ${entry.name}"
        searchQuery = null
        loadCurrent()
        pathText.text = tab.path
    }

    private fun goUp() {
        val tab = currentTab() ?: return
        if (tab.stack.isEmpty()) return
        val parent = tab.stack.removeAt(tab.stack.size - 1)
        val segments = tab.path.split(" / ").filter { it.isNotEmpty() }
        tab.path = if (segments.size > 1) {
            segments.dropLast(1).joinToString(" / ")
        } else {
            segments.firstOrNull() ?: (parent.name ?: "")
        }
        tab.dir = parent
        tab.title = parent.name ?: getString(R.string.tab_default)
        searchQuery = null
        loadCurrent()
    }

    private fun pathOf(root: DocumentFile, child: DocumentFile): String {
        val rootName = root.name ?: getString(R.string.tab_default)
        val childName = child.name ?: ""
        return if (childName.isEmpty() || childName == rootName) {
            rootName
        } else {
            "$rootName / $childName"
        }
    }

    private fun showEmpty(message: String?, withButton: Boolean) {
        if (message == null) {
            emptyView.visibility = View.GONE
            recyclerView.visibility = View.VISIBLE
            return
        }
        emptyView.visibility = View.VISIBLE
        recyclerView.visibility = View.GONE
        emptyText.text = message
        btnOpenStorage.visibility = if (withButton) View.VISIBLE else View.GONE
    }

    // =====================================================================
    // Onglets
    // =====================================================================

    private fun updateTabs() {
        tabsContainer.removeAllViews()
        tabs.forEachIndexed { index, tab ->
            tabsContainer.addView(
                makeChip(tab.title, index == activeTab) { switchTab(index) }
            )
        }
        tabsContainer.addView(
            makeChip(getString(R.string.tabs_add), false) { addTab() }
        )
    }

    private fun makeChip(label: String, active: Boolean, onClick: () -> Unit): TextView {
        val chip = TextView(this)
        chip.text = label
        chip.textSize = 13f
        chip.typeface = Typeface.create(chip.typeface, Typeface.BOLD)
        chip.setTextColor(
            ContextCompat.getColor(this, if (active) R.color.text else R.color.muted)
        )
        chip.setBackgroundResource(
            if (active) R.drawable.bg_chip_active else R.drawable.bg_chip
        )
        chip.setPadding(dp(12), dp(6), dp(12), dp(6))
        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        params.marginEnd = dp(6)
        chip.layoutParams = params
        chip.isClickable = true
        chip.setOnClickListener { onClick() }
        return chip
    }

    private fun switchTab(index: Int) {
        if (index !in tabs.indices) return
        activeTab = index
        searchQuery = null
        loadCurrent()
        updateTabs()
    }

    private fun addTab() {
        val root = rootDir
        if (root == null) {
            openStorage()
            return
        }
        val name = root.name ?: getString(R.string.tab_default)
        tabs.add(
            FolderTab(
                id = System.currentTimeMillis(),
                title = "Onglet ${tabs.size + 1}",
                dir = root,
                path = name
            )
        )
        activeTab = tabs.size - 1
        loadCurrent()
        updateTabs()
    }

    // =====================================================================
    // Recherche récursive
    // =====================================================================

    private fun askSearch() {
        if (currentDir() == null) {
            toastMsg(getString(R.string.msg_no_storage))
            return
        }
        val input = EditText(this)
        input.hint = getString(R.string.dialog_search_hint)
        input.inputType = InputType.TYPE_CLASS_TEXT
        input.setTextColor(ContextCompat.getColor(this, R.color.text))

        AlertDialog.Builder(this)
            .setTitle(R.string.dialog_search_title)
            .setView(wrap(input))
            .setPositiveButton(R.string.ok) { _, _ ->
                val query = input.text.toString().trim()
                if (query.isNotEmpty()) startSearch(query)
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun startSearch(query: String) {
        val start = currentDir() ?: return
        searchQuery = query
        toastMsg(getString(R.string.msg_searching))

        Thread {
            val results = ArrayList<FileEntry>()
            val queue = ArrayDeque<DocumentFile>()
            queue.addLast(start)
            var visited = 0
            var truncated = false

            while (queue.isNotEmpty() && results.size < Limits.MAX_RESULTS) {
                val current = queue.removeFirst()
                visited++
                if (visited > Limits.MAX_DIRECTORIES) break

                val children = try {
                    current.listFiles()
                } catch (e: Exception) {
                    emptyArray<DocumentFile>()
                }

                for (child in children) {
                    val entry = toEntry(child)
                    if (entry.name.contains(query, ignoreCase = true) &&
                        (showHidden || !entry.hidden)
                    ) {
                        results.add(entry)
                        if (results.size >= Limits.MAX_RESULTS) {
                            truncated = true
                            break
                        }
                    }
                    if (entry.isDirectory) queue.addLast(entry.doc)
                }
            }

            runOnUiThread {
                adapter.clearSelection()
                adapter.submit(results)
                pathText.text = getString(R.string.msg_results, results.size)
                btnGoUp.visibility = View.GONE
                if (results.isEmpty()) {
                    showEmpty(getString(R.string.msg_results, 0), withButton = false)
                } else {
                    showEmpty(null, withButton = false)
                }
                updateHeader()
                toastMsg(
                    getString(
                        if (truncated) R.string.msg_results_limit else R.string.msg_results,
                        results.size
                    )
                )
            }
        }.start()
    }

    // =====================================================================
    // Presse-papiers, copie, déplacement
    // =====================================================================

    private fun takeClipboard(mode: ClipboardMode) {
        val selected = adapter.selectedEntries()
        if (selected.isEmpty()) {
            toastMsg(getString(R.string.msg_select_first))
            return
        }
        clipboard = Clipboard(selected.map { it.doc }, mode)
        adapter.clearSelection()
        toastMsg(
            getString(
                if (mode == ClipboardMode.COPY) R.string.msg_copied else R.string.msg_cut
            )
        )
        updateHeader()
    }

    private fun pasteClipboard() {
        val clip = clipboard
        if (clip == null) {
            toastMsg(getString(R.string.msg_nothing_to_paste))
            return
        }
        val target = currentDir()
        if (target == null) {
            toastMsg(getString(R.string.msg_no_storage))
            return
        }
        if (!target.canWrite()) {
            toastMsg(getString(R.string.msg_no_write))
            return
        }

        var copied = 0
        clip.entries.forEach { doc ->
            val newDoc = copyDocument(doc, target)
            if (newDoc != null) {
                copied++
                if (clip.mode == ClipboardMode.CUT) doc.delete()
            }
        }

        if (clip.mode == ClipboardMode.CUT) clipboard = null
        toastMsg(
            getString(if (copied > 0) R.string.msg_pasted else R.string.msg_paste_failed)
        )
        loadCurrent()
    }

    private fun copyDocument(source: DocumentFile, targetDir: DocumentFile): DocumentFile? {
        return try {
            val name = uniqueName(targetDir, source.name ?: "element")
            if (source.isDirectory) {
                val newDir = targetDir.createDirectory(name) ?: return null
                source.listFiles().forEach { child -> copyDocument(child, newDir) }
                newDir
            } else {
                val mime = source.type ?: "application/octet-stream"
                val newFile = targetDir.createFile(mime, name) ?: return null
                val input = contentResolver.openInputStream(source.uri)
                val output = contentResolver.openOutputStream(newFile.uri)
                if (input != null && output != null) {
                    input.use { inputStream ->
                        output.use { outputStream ->
                            inputStream.copyTo(outputStream)
                        }
                    }
                    newFile
                } else {
                    newFile.delete()
                    null
                }
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun uniqueName(dir: DocumentFile, wanted: String): String {
        if (dir.findFile(wanted) == null) return wanted
        val dot = wanted.lastIndexOf('.')
        val base = if (dot > 0) wanted.substring(0, dot) else wanted
        val extension = if (dot > 0) wanted.substring(dot) else ""
        var index = 1
        while (index < 1000) {
            val candidate = "$base ($index)$extension"
            if (dir.findFile(candidate) == null) return candidate
            index++
        }
        return "$base (${System.currentTimeMillis()})$extension"
    }

    // =====================================================================
    // Renommer, supprimer, propriétés
    // =====================================================================

    private fun askRename() {
        val entry = adapter.selectedEntries().singleOrNull()
        if (entry == null) {
            toastMsg(getString(R.string.msg_select_first))
            return
        }
        val input = EditText(this)
        input.setText(entry.name)
        input.setSelection(entry.name.length)
        input.setTextColor(ContextCompat.getColor(this, R.color.text))

        AlertDialog.Builder(this)
            .setTitle(R.string.dialog_rename_title)
            .setView(wrap(input))
            .setPositiveButton(R.string.ok) { _, _ ->
                val newName = input.text.toString().trim()
                when {
                    newName.isEmpty() -> toastMsg(getString(R.string.msg_invalid_name))
                    newName == entry.name -> Unit
                    currentDir()?.findFile(newName) != null ->
                        toastMsg(getString(R.string.msg_name_exists))
                    entry.doc.renameTo(newName) -> {
                        toastMsg(getString(R.string.msg_renamed))
                        adapter.clearSelection()
                        loadCurrent()
                    }
                    else -> toastMsg(getString(R.string.msg_rename_failed))
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun confirmDelete() {
        val selected = adapter.selectedEntries()
        if (selected.isEmpty()) {
            toastMsg(getString(R.string.msg_select_first))
            return
        }
        val message = if (selected.size == 1) {
            getString(R.string.dialog_delete_message, selected[0].name)
        } else {
            getString(R.string.dialog_delete_message_multi, selected.size)
        }

        AlertDialog.Builder(this)
            .setTitle(R.string.dialog_delete_title)
            .setMessage(message)
            .setPositiveButton(R.string.action_delete) { _, _ ->
                var deleted = 0
                selected.forEach { if (it.doc.delete()) deleted++ }
                toastMsg(
                    getString(
                        if (deleted == selected.size) R.string.msg_deleted
                        else R.string.msg_delete_failed
                    )
                )
                adapter.clearSelection()
                loadCurrent()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showProperties(entry: FileEntry?) {
        val target = entry ?: adapter.selectedEntries().firstOrNull()
        if (target == null) {
            toastMsg(getString(R.string.msg_select_first))
            return
        }

        val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE)
        val type = if (target.isDirectory) {
            getString(R.string.folder_label)
        } else {
            target.doc.type ?: "—"
        }
        val size = if (target.isDirectory) "—" else FileAdapter.formatSize(target.size)
        val modified = if (target.lastModified > 0L) {
            dateFormat.format(Date(target.lastModified))
        } else {
            "—"
        }

        val rows = listOf(
            getString(R.string.prop_name) to target.name,
            getString(R.string.prop_type) to type,
            getString(R.string.prop_size) to size,
            getString(R.string.prop_modified) to modified,
            getString(R.string.prop_uri) to target.doc.uri.toString()
        )

        val container = LinearLayout(this)
        container.orientation = LinearLayout.VERTICAL
        container.setPadding(dp(20), dp(8), dp(20), 0)

        rows.forEach { row ->
            val key = TextView(this)
            key.text = row.first
            key.textSize = 12f
            key.setTextColor(ContextCompat.getColor(this, R.color.muted))

            val value = TextView(this)
            value.text = row.second
            value.textSize = 13f
            value.setTextColor(ContextCompat.getColor(this, R.color.text))
            value.setPadding(0, dp(2), 0, dp(10))

            container.addView(key)
            container.addView(value)
        }

        AlertDialog.Builder(this)
            .setTitle(R.string.dialog_properties_title)
            .setView(container)
            .setPositiveButton(R.string.close, null)
            .show()
    }

    private fun openFile(entry: FileEntry) {
        val rawUri = entry.doc.uri
        val uri = if (rawUri.scheme == "file") {
            val path = rawUri.path
            if (path == null) {
                toastMsg(getString(R.string.msg_error))
                return
            }
            try {
                FileProvider.getUriForFile(this, packageName + ".fileprovider", File(path))
            } catch (e: Exception) {
                toastMsg(getString(R.string.msg_error))
                return
            }
        } else {
            rawUri
        }

        val intent = Intent(Intent.ACTION_VIEW)
        intent.setDataAndType(uri, entry.doc.type ?: "*/*")
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            toastMsg(getString(R.string.msg_no_app))
            showProperties(entry)
        } catch (e: Exception) {
            toastMsg(getString(R.string.msg_error))
        }
    }

    // =====================================================================
    // Création de dossier
    // =====================================================================

    private fun askNewFolder() {
        val dir = currentDir()
        if (dir == null) {
            openStorage()
            return
        }
        if (!dir.canWrite()) {
            toastMsg(getString(R.string.msg_no_write))
            return
        }

        val input = EditText(this)
        input.hint = getString(R.string.dialog_name_hint)
        input.inputType = InputType.TYPE_CLASS_TEXT
        input.setTextColor(ContextCompat.getColor(this, R.color.text))

        AlertDialog.Builder(this)
            .setTitle(R.string.dialog_new_folder_title)
            .setView(wrap(input))
            .setPositiveButton(R.string.ok) { _, _ ->
                val name = input.text.toString().trim()
                when {
                    name.isEmpty() -> toastMsg(getString(R.string.msg_invalid_name))
                    dir.findFile(name) != null -> toastMsg(getString(R.string.msg_name_exists))
                    dir.createDirectory(name) != null -> {
                        toastMsg(getString(R.string.msg_folder_created))
                        loadCurrent()
                    }
                    else -> toastMsg(getString(R.string.msg_create_failed))
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    // =====================================================================
    // Corbeille (dossier .corbeille à la racine du dossier autorisé)
    // =====================================================================

    private fun setupTools() {
        btnEmptyTrash.setOnClickListener { emptyTrash() }
        findViewById<TextView>(R.id.btnTestFolder).setOnClickListener { createTestFolder() }
        findViewById<TextView>(R.id.btnExtractApk).setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle(R.string.apk_manager)
                .setMessage(
                    "L'extraction des APK installés n'est pas possible sans root : " +
                        "Android interdit la lecture de /data/app pour les autres applications.\n\n" +
                        "Votre prototype prévoyait cette fonction ; elle est donc volontairement " +
                        "absente plutôt que simulée."
                )
                .setPositiveButton(R.string.close, null)
                .show()
        }
    }

    /** Crée un dossier Test_DSK pour essayer sans risque sur de vrais fichiers. */
    private fun createTestFolder() {
        val root = rootDir
        if (root == null) {
            toastMsg(getString(R.string.msg_no_storage))
            return
        }
        val folder = root.findFile(TEST_FOLDER) ?: root.createDirectory(TEST_FOLDER)
        if (folder == null) {
            toastMsg(getString(R.string.msg_create_failed))
            return
        }
        toastMsg(getString(R.string.msg_test_created))

        tabs.clear()
        tabs.add(
            FolderTab(
                id = 0L,
                title = folder.name ?: TEST_FOLDER,
                dir = folder,
                path = (root.name ?: "") + " / " + (folder.name ?: TEST_FOLDER)
            )
        )
        activeTab = 0
        showSection(Section.FILES)
        loadCurrent()
        updateTabs()
    }

    /** Premier lancement : proposer explicitement les deux modes d'accès. */
    private fun showAccessChoice() {
        AlertDialog.Builder(this)
            .setTitle(R.string.access_title)
            .setMessage(R.string.access_message)
            .setPositiveButton(R.string.access_full) { _, _ -> requestAllFiles() }
            .setNeutralButton(R.string.access_folder) { _, _ -> openStorage() }
            .setNegativeButton(R.string.access_later, null)
            .show()
    }

    private fun trashDirectory(): DocumentFile? {
        val root = rootDir ?: return null
        val existing = root.findFile(Limits.TRASH_DIR)
        if (existing != null && existing.isDirectory) return existing
        return root.createDirectory(Limits.TRASH_DIR)
    }

    private fun moveSelectionToTrash() {
        val selected = adapter.selectedEntries()
        if (selected.isEmpty()) {
            toastMsg(getString(R.string.msg_select_first))
            return
        }
        val trash = trashDirectory()
        if (trash == null) {
            toastMsg(getString(R.string.msg_trash_failed))
            return
        }

        var moved = 0
        selected.forEach { entry ->
            val copy = copyDocument(entry.doc, trash)
            if (copy != null) {
                if (entry.doc.delete()) {
                    moved++
                } else {
                    copy.delete()
                }
            }
        }

        toastMsg(
            getString(if (moved > 0) R.string.msg_trashed else R.string.msg_trash_failed)
        )
        adapter.clearSelection()
        loadCurrent()
        refreshTrash()
    }

    private fun refreshTrash() {
        val trash = rootDir?.findFile(Limits.TRASH_DIR)
        val items = ArrayList<TrashEntry>()
        if (trash != null && trash.isDirectory) {
            try {
                trash.listFiles().forEach { child ->
                    items.add(
                        TrashEntry(
                            doc = child,
                            name = child.name ?: "?",
                            isDirectory = child.isDirectory,
                            size = if (child.isDirectory) 0L else child.length()
                        )
                    )
                }
            } catch (e: Exception) {
                // ignoré : corbeille illisible
            }
        }

        trashAdapter.submit(items)
        trashTitle.text = getString(R.string.trash_title, items.size)
        trashEmptyText.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
        btnEmptyTrash.visibility = if (items.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun restoreFromTrash(entry: TrashEntry) {
        val target = rootDir
        if (target == null) {
            toastMsg(getString(R.string.msg_no_storage))
            return
        }
        val restored = copyDocument(entry.doc, target)
        if (restored != null && entry.doc.delete()) {
            toastMsg(getString(R.string.msg_restored))
            refreshTrash()
            loadCurrent()
        } else {
            toastMsg(getString(R.string.msg_error))
        }
    }

    private fun emptyTrash() {
        val trash = rootDir?.findFile(Limits.TRASH_DIR) ?: return
        val count = try {
            trash.listFiles().size
        } catch (e: Exception) {
            0
        }
        if (count == 0) {
            toastMsg(getString(R.string.trash_empty))
            return
        }

        AlertDialog.Builder(this)
            .setTitle(R.string.empty_trash)
            .setMessage(getString(R.string.trash_count_message, count))
            .setPositiveButton(R.string.action_delete) { _, _ -> performEmptyTrash() }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun performEmptyTrash() {
        val trash = rootDir?.findFile(Limits.TRASH_DIR) ?: return
        try {
            trash.listFiles().forEach { it.delete() }
            toastMsg(getString(R.string.msg_trash_emptied))
        } catch (e: Exception) {
            toastMsg(getString(R.string.msg_error))
        }
        refreshTrash()
    }

    // =====================================================================
    // Réseau
    // =====================================================================

    private fun setupNetwork() {
        ipText.text = getString(R.string.ip_address, localIp())

        findViewById<TextView>(R.id.btnFtp).setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle(R.string.ftp_title)
                .setMessage(getString(R.string.ftp_unsupported, localIp()))
                .setPositiveButton(R.string.close, null)
                .show()
        }
    }

    private fun localIp(): String {
        return try {
            NetworkInterface.getNetworkInterfaces().toList()
                .flatMap { it.inetAddresses.toList() }
                .filter { !it.isLoopbackAddress && it is Inet4Address }
                .mapNotNull { it.hostAddress }
                .firstOrNull { it.isNotEmpty() }
                ?: getString(R.string.ip_unknown)
        } catch (e: Exception) {
            getString(R.string.ip_unknown)
        }
    }

    // =====================================================================
    // Retour système
    // =====================================================================

    private fun setupBackHandling() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    adapter.selectedCount() > 0 -> {
                        adapter.clearSelection()
                        updateHeader()
                    }
                    searchQuery != null -> {
                        searchQuery = null
                        loadCurrent()
                    }
                    section != Section.FILES -> showSection(Section.FILES)
                    currentTab()?.stack?.isNotEmpty() == true -> goUp()
                    else -> {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                    }
                }
            }
        })
    }

    // =====================================================================
    // Utilitaires
    // =====================================================================

    private fun wrap(view: View): View {
        val container = FrameLayout(this)
        container.setPadding(dp(20), dp(8), dp(20), 0)
        container.addView(view)
        return container
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun toastMsg(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun toastMsg(resId: Int) {
        toastMsg(getString(resId))
    }

    companion object {
        private const val PREFS = "dsk_explorer"
        private const val KEY_ROOT_URI = "root_uri"
        private const val TEST_FOLDER = "Test_DSK"
    }
}

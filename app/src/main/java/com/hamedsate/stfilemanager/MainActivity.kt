package com.hamedsate.stfilemanager

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.hamedsate.stfilemanager.ui.theme.STFileManagerTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            STFileManagerTheme {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl
                ) {
                    FileManagerScreen()
                }
            }
        }
    }
}

private data class StorageSnapshot(
    val totalBytes: Long,
    val freeBytes: Long
) {
    val usedBytes: Long get() = (totalBytes - freeBytes).coerceAtLeast(0)
    val usedRatio: Float get() =
        if (totalBytes > 0) usedBytes.toFloat() / totalBytes.toFloat() else 0f
}

private data class CategoryShortcut(
    val title: String,
    val icon: ImageVector
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FileManagerScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val root = remember { Environment.getExternalStorageDirectory().canonicalFile }

    var hasAccess by remember { mutableStateOf(hasFileAccess(context)) }
    var refreshToken by remember { mutableIntStateOf(0) }
    var currentDirectory by remember { mutableStateOf(root) }
    val backStack = remember { mutableStateListOf<File>() }
    var searchText by remember { mutableStateOf("") }
    var activeCategory by remember { mutableStateOf("همه") }
    var sortMode by remember { mutableStateOf("نام") }
    var showHidden by remember { mutableStateOf(false) }
    var files by remember { mutableStateOf<List<File>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showCreateFolder by remember { mutableStateOf(false) }
    var folderName by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<File?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<File?>(null) }
    var detailsTarget by remember { mutableStateOf<File?>(null) }
    var pendingFile by remember { mutableStateOf<File?>(null) }
    var pendingMove by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var showAndroidDataNote by remember { mutableStateOf(false) }
    var showDeviceTools by remember { mutableStateOf(false) }
    var showStorageAnalysis by remember { mutableStateOf(false) }
    var showAssistant by remember { mutableStateOf(false) }

    val legacyPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasAccess = hasFileAccess(context)
        refreshToken++
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasAccess = hasFileAccess(context)
                refreshToken++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun requestStorageAccess() {
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                val appSettings = Intent(
                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:${context.packageName}")
                )
                try {
                    context.startActivity(appSettings)
                } catch (_: Exception) {
                    try {
                        context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                    } catch (_: Exception) {
                        Toast.makeText(context, "صفحه مجوز حافظه باز نشد", Toast.LENGTH_LONG).show()
                    }
                }
            }
            Build.VERSION.SDK_INT <= Build.VERSION_CODES.P -> {
                legacyPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.READ_EXTERNAL_STORAGE,
                        Manifest.permission.WRITE_EXTERNAL_STORAGE
                    )
                )
            }
            else -> {
                Toast.makeText(
                    context,
                    "مدیریت کامل حافظه در Android 10 با این روش در دسترس نیست؛ Android 11 یا جدیدتر لازم است.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    fun refreshFiles() {
        refreshToken++
    }

    val isRoot = currentDirectory.canonicalFile == root.canonicalFile
    val isGlobalSearch = searchText.isNotBlank() || activeCategory != "همه"

    LaunchedEffect(
        hasAccess, currentDirectory.absolutePath, searchText,
        activeCategory, showHidden, refreshToken
    ) {
        if (!hasAccess) {
            files = emptyList()
            return@LaunchedEffect
        }

        isLoading = true
        val folder = currentDirectory
        val query = searchText.trim()
        val category = activeCategory
        val includeHidden = showHidden

        files = withContext(Dispatchers.IO) {
            runCatching {
                if (query.isNotBlank() || category != "همه") {
                    root.walkTopDown()
                        .onEnter { directory ->
                            val path = directory.absolutePath
                            !isRestrictedPath(path) &&
                                (includeHidden || directory == root || !directory.name.startsWith("."))
                        }
                        .filter { file ->
                            !isRestrictedPath(file.absolutePath) &&
                                (includeHidden || !file.name.startsWith(".")) &&
                                (query.isBlank() || file.name.contains(query, ignoreCase = true)) &&
                                if (category == "پوشه‌ها") file.isDirectory && file != root
                                else file.isFile && matchesCategory(file, category)
                        }
                        .take(500)
                        .toList()
                } else {
                    folder.listFiles()?.filter { file ->
                        (includeHidden || !file.name.startsWith(".")) &&
                            !isRestrictedPath(file.absolutePath)
                    }?.toList().orEmpty()
                }
            }.getOrDefault(emptyList())
        }

        files = when (sortMode) {
            "اندازه" -> files.sortedWith(
                compareByDescending<File> { it.isDirectory }.thenByDescending { it.length() }
            )
            "تاریخ" -> files.sortedWith(
                compareByDescending<File> { it.isDirectory }.thenByDescending { it.lastModified() }
            )
            else -> files.sortedWith(
                compareByDescending<File> { it.isDirectory }
                    .thenBy { it.name.lowercase(Locale.getDefault()) }
            )
        }
        isLoading = false
    }

    val storageSnapshot = remember(refreshToken, hasAccess) {
        runCatching {
            val stats = StatFs(root.absolutePath)
            StorageSnapshot(stats.totalBytes, stats.availableBytes)
        }.getOrNull()
    }

    fun notifyChanged(message: String) {
        refreshFiles()
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    fun executeFileOperation(
        successMessage: String,
        failureMessage: String,
        onSuccess: () -> Unit = {},
        operation: () -> Boolean
    ) {
        if (isBusy) return
        scope.launch {
            isBusy = true
            val result = withContext(Dispatchers.IO) {
                runCatching(operation).getOrDefault(false)
            }
            isBusy = false
            if (result) {
                onSuccess()
                notifyChanged(successMessage)
            } else {
                Toast.makeText(context, failureMessage, Toast.LENGTH_LONG).show()
                refreshFiles()
            }
        }
    }

    fun openItem(file: File) {
        if (file.isDirectory) {
            if (isRestrictedPath(file.absolutePath)) {
                showAndroidDataNote = true
                return
            }
            backStack.add(currentDirectory)
            currentDirectory = file
            activeCategory = "همه"
            searchText = ""
            return
        }

        try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeTypeFor(file))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "باز کردن فایل با"))
        } catch (_: Exception) {
            Toast.makeText(context, "برنامه‌ای برای بازکردن این فایل پیدا نشد", Toast.LENGTH_SHORT).show()
        }
    }

    fun shareItem(file: File) {
        if (!file.isFile) return
        try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeTypeFor(file)
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "اشتراک‌گذاری فایل"))
        } catch (_: Exception) {
            Toast.makeText(context, "اشتراک‌گذاری فایل ممکن نشد", Toast.LENGTH_SHORT).show()
        }
    }

    BackHandler(enabled = hasAccess && !isRoot) {
        currentDirectory = backStack.removeAt(backStack.lastIndex)
        activeCategory = "همه"
        searchText = ""
        refreshFiles()
    }

    if (!hasAccess) {
        StoragePermissionScreen(
            isAndroid10 = Build.VERSION.SDK_INT == Build.VERSION_CODES.Q,
            isSpecialAccess = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R,
            onRequestAccess = { requestStorageAccess() }
        )
        return
    }

    if (showDeviceTools) {
        DeviceToolsScreen(onBack = { showDeviceTools = false })
        return
    }

    if (showStorageAnalysis) {
        StorageAnalysisScreen(onBack = { showStorageAnalysis = false })
        return
    }

    if (showAssistant) {
        AssistantScreen(
            onBack = { showAssistant = false },
            onOpenStorageAnalysis = { showAssistant = false; showStorageAnalysis = true }
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            if (isRoot) "مدیر فایل ST" else currentDirectory.name,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (isRoot) "حافظه داخلی" else currentDirectory.absolutePath,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = {
                        when {
                            backStack.isNotEmpty() -> currentDirectory = backStack.removeAt(backStack.lastIndex)
                            !isRoot -> currentDirectory = root
                            searchText.isNotBlank() || activeCategory != "همه" -> {
                                searchText = ""
                                activeCategory = "همه"
                            }
                            else -> Toast.makeText(context, "در صفحه اصلی هستید", Toast.LENGTH_SHORT).show()
                        }
                        refreshFiles()
                    }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "بازگشت")
                    }
                },
                actions = {
                    IconButton(onClick = { showAssistant = true }) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = "دستیار هوش مصنوعی ST")
                    }
                    if (pendingFile != null) {
                        IconButton(
                            enabled = !isBusy,
                            onClick = {
                                val source = pendingFile
                                if (source != null) {
                                    executeFileOperation(
                                        if (pendingMove) "انتقال انجام شد" else "کپی انجام شد",
                                        "عملیات انجام نشد. مقصد ممکن است اجازه نوشتن نداشته باشد.",
                                        onSuccess = { pendingFile = null }
                                    ) {
                                        if (pendingMove) StorageFileOps.move(source, currentDirectory)
                                        else StorageFileOps.copy(source, currentDirectory)
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Default.ContentPaste, contentDescription = "چسباندن")
                        }
                    }
                    IconButton(onClick = { showCreateFolder = true }) {
                        Icon(Icons.Default.CreateNewFolder, contentDescription = "پوشه جدید")
                    }
                    Box {
                        IconButton(onClick = { showSortMenu = true }) {
                            Icon(Icons.Default.Sort, contentDescription = "مرتب‌سازی")
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            listOf("نام", "اندازه", "تاریخ").forEach { mode ->
                                DropdownMenuItem(
                                    text = { Text(if (sortMode == mode) "✓ $mode" else mode) },
                                    onClick = {
                                        sortMode = mode
                                        showSortMenu = false
                                        refreshFiles()
                                    }
                                )
                            }
                        }
                    }
                    Box {
                        IconButton(onClick = { showMoreMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "بیشتر")
                        }
                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(if (showHidden) "مخفی‌کردن فایل‌های مخفی" else "نمایش فایل‌های مخفی") },
                                onClick = {
                                    showHidden = !showHidden
                                    showMoreMenu = false
                                    refreshFiles()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("حافظه داخلی") },
                                leadingIcon = { Icon(Icons.Default.Storage, null) },
                                onClick = {
                                    currentDirectory = root
                                    backStack.clear()
                                    activeCategory = "همه"
                                    searchText = ""
                                    showMoreMenu = false
                                    refreshFiles()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("بازبینی مجوز حافظه") },
                                leadingIcon = { Icon(Icons.Default.Storage, null) },
                                onClick = {
                                    showMoreMenu = false
                                    requestStorageAccess()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("دستیار هوش مصنوعی ST") },
                                leadingIcon = { Icon(Icons.Default.AutoAwesome, null) },
                                onClick = { showMoreMenu = false; showAssistant = true }
                            )
                            DropdownMenuItem(
                                text = { Text("تحلیل حافظه ST") },
                                leadingIcon = { Icon(Icons.Default.Storage, null) },
                                onClick = { showMoreMenu = false; showStorageAnalysis = true }
                            )
                            DropdownMenuItem(
                                text = { Text("ابزارهای گوشی و چیدمان خانه") },
                                leadingIcon = { Icon(Icons.Default.Storage, null) },
                                onClick = { showMoreMenu = false; showDeviceTools = true }
                            )
                            DropdownMenuItem(
                                text = { Text("درباره برنامه") },
                                leadingIcon = { Icon(Icons.Default.Info, null) },
                                onClick = { showMoreMenu = false; showAbout = true }
                            )
                        }
                    }
                }
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = searchText,
                onValueChange = { searchText = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("جست‌وجو در حافظه") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                shape = RoundedCornerShape(18.dp),
                trailingIcon = {
                    if (searchText.isNotEmpty()) {
                        TextButton(onClick = { searchText = "" }) { Text("پاک") }
                    }
                }
            )

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = activeCategory == "همه",
                    onClick = { activeCategory = "همه"; searchText = "" },
                    label = { Text("همه") }
                )
                FilterChip(
                    selected = activeCategory == "پوشه‌ها",
                    onClick = { activeCategory = "پوشه‌ها"; searchText = "" },
                    label = { Text("پوشه‌ها") }
                )
                FilterChip(
                    selected = activeCategory == "تصاویر",
                    onClick = { currentDirectory = root; activeCategory = "تصاویر"; searchText = "" },
                    label = { Text("تصاویر") }
                )
                FilterChip(
                    selected = activeCategory == "ویدئوها",
                    onClick = { currentDirectory = root; activeCategory = "ویدئوها"; searchText = "" },
                    label = { Text("ویدئو") }
                )
            }

            Spacer(Modifier.height(6.dp))
            if (isBusy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isRoot && searchText.isBlank() && activeCategory == "همه") {
                    item {
                        StorageSummaryCard(
                            snapshot = storageSnapshot,
                            onClick = {
                                activeCategory = "همه"
                                currentDirectory = root
                                refreshFiles()
                            }
                        )
                    }
                    item {
                        Text(
                            "دسته‌بندی فایل‌ها",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                        )
                        val shortcuts = listOf(
                            CategoryShortcut("تصاویر", Icons.Default.Image),
                            CategoryShortcut("ویدئوها", Icons.Default.Movie),
                            CategoryShortcut("صوت", Icons.Default.MusicNote),
                            CategoryShortcut("اسناد", Icons.Default.Description),
                            CategoryShortcut("دریافت‌ها", Icons.Default.Download),
                            CategoryShortcut("فشرده", Icons.Default.Archive),
                            CategoryShortcut("نصب‌ها", Icons.Default.Android),
                            CategoryShortcut("همه فایل‌ها", Icons.Default.FolderOpen)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            shortcuts.chunked(4).forEach { rowItems ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    rowItems.forEach { shortcut ->
                                        CategoryTile(
                                            item = shortcut,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                currentDirectory = root
                                                activeCategory = if (shortcut.title == "همه فایل‌ها") "همه" else shortcut.title
                                                searchText = ""
                                            }
                                        )
                                    }
                                    repeat(4 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                    item {
                        Text(
                            "پوشه‌های حافظه داخلی",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                        )
                    }
                } else {
                    item {
                        Text(
                            if (isGlobalSearch) "نتایج جست‌وجو" else "محتویات پوشه",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    }
                }

                if (isLoading) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(30.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                } else if (files.isEmpty()) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(30.dp), contentAlignment = Alignment.Center) {
                            Text(
                                if (searchText.isNotBlank() || activeCategory != "همه") "فایلی پیدا نشد"
                                else "این پوشه خالی است",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(files, key = { it.absolutePath }) { file ->
                        FileRow(
                            file = file,
                            onOpen = { openItem(file) },
                            onCopy = {
                                pendingFile = file
                                pendingMove = false
                                Toast.makeText(context, "به پوشه مقصد برو و چسباندن را بزن", Toast.LENGTH_SHORT).show()
                            },
                            onMove = {
                                pendingFile = file
                                pendingMove = true
                                Toast.makeText(context, "به پوشه مقصد برو و چسباندن را بزن", Toast.LENGTH_SHORT).show()
                            },
                            onRename = {
                                renameTarget = file
                                renameText = file.name
                            },
                            onDelete = { deleteTarget = file },
                            onDetails = { detailsTarget = file },
                            onShare = { shareItem(file) },
                            onExtract = {
                                executeFileOperation(
                                    "فایل ZIP استخراج شد",
                                    "استخراج ناموفق بود. ممکن است فایل خراب یا بیش از حد بزرگ باشد."
                                ) {
                                    StorageFileOps.extractZip(file, currentDirectory)
                                }
                            },
                            onCompress = {
                                executeFileOperation(
                                    "فایل ZIP ساخته شد",
                                    "فشرده‌سازی انجام نشد"
                                ) {
                                    StorageFileOps.createZip(file, currentDirectory)
                                }
                            },
                            onRestricted = { showAndroidDataNote = true }
                        )
                    }
                }
                item { Spacer(Modifier.height(20.dp)) }
            }
        }
    }

    if (showCreateFolder) {
        AlertDialog(
            onDismissRequest = { showCreateFolder = false },
            title = { Text("ساخت پوشه جدید") },
            text = {
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    label = { Text("نام پوشه") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = folderName.trim()
                    val valid = name.isNotEmpty() && !name.contains('/') && !name.contains('\\')
                    showCreateFolder = false
                    executeFileOperation("پوشه ساخته شد", "ساخت پوشه ممکن نشد") {
                        valid && File(currentDirectory, name).let { !it.exists() && it.mkdir() }
                    }
                    folderName = ""
                }) { Text("ساختن") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFolder = false }) { Text("انصراف") }
            }
        )
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("تغییر نام") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("نام جدید") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val newName = renameText.trim()
                    val valid = newName.isNotBlank() && !newName.contains('/') && !newName.contains('\\')
                    val parent = target.parentFile
                    val targetFile = if (parent != null) File(parent, newName) else null
                    val canRename = valid && targetFile != null &&
                        (!targetFile.exists() || targetFile.canonicalFile == target.canonicalFile)
                    renameTarget = null
                    executeFileOperation("نام تغییر کرد", "تغییر نام انجام نشد") {
                        canRename && targetFile != null && target.renameTo(targetFile)
                    }
                }) { Text("ذخیره") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("انصراف") }
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("حذف مورد") },
            text = { Text("«${target.name}» حذف شود؟ این کار قابل بازگشت نیست.") },
            confirmButton = {
                TextButton(onClick = {
                    deleteTarget = null
                    executeFileOperation("حذف انجام شد", "حذف انجام نشد") {
                        StorageFileOps.delete(target)
                    }
                }) { Text("حذف") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("انصراف") }
            }
        )
    }

    detailsTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { detailsTarget = null },
            title = { Text("جزئیات فایل") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("نام: ${target.name}")
                    Text("مسیر: ${target.absolutePath}")
                    Text("نوع: ${if (target.isDirectory) "پوشه" else mimeTypeFor(target)}")
                    if (target.isFile) Text("حجم: ${formatBytes(target.length())}")
                    Text(
                        "آخرین تغییر: ${if (target.lastModified() > 0) DateFormat.getDateTimeInstance().format(Date(target.lastModified())) else "نامشخص"}"
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { detailsTarget = null }) { Text("بستن") }
            }
        )
    }

    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            title = { Text("درباره مدیر فایل ST") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("نسخه 1.2.0")
                    Text("مدیر فایل محلی با طراحی الهام‌گرفته از فایل‌منیجرهای مدرن.")
                    Text("مجوز مدیریت همه فایل‌ها فقط برای مرور، جست‌وجو، کپی، انتقال، تغییر نام و حذف فایل‌های حافظه مشترک استفاده می‌شود.")
                    Text("فایل‌ها به سرور ارسال نمی‌شوند و برنامه مجوز اینترنت ندارد.")
                    Text("محدودیت اندروید: دسترسی به Android/data و Android/obb در نسخه‌های جدید اندروید توسط خود سیستم‌عامل محدود شده است.")
                }
            },
            confirmButton = {
                TextButton(onClick = { showAbout = false }) { Text("متوجه شدم") }
            }
        )
    }

    if (showAndroidDataNote) {
        AlertDialog(
            onDismissRequest = { showAndroidDataNote = false },
            title = { Text("محدودیت سیستم‌عامل") },
            text = {
                Text("اندروید در نسخه‌های جدید دسترسی مستقیم به پوشه‌های Android/data و Android/obb را محدود می‌کند. این محدودیت از سمت سیستم‌عامل است و حتی با مجوز مدیریت همه فایل‌ها نیز ممکن است قابل عبور نباشد.")
            },
            confirmButton = {
                TextButton(onClick = { showAndroidDataNote = false }) { Text("باشه") }
            }
        )
    }
}

@Composable
private fun StoragePermissionScreen(
    isAndroid10: Boolean,
    isSpecialAccess: Boolean,
    onRequestAccess: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        androidx.compose.foundation.Image(
            painter = painterResource(id = R.drawable.ic_launcher_foreground),
            contentDescription = "آیکون مدیر فایل ST",
            modifier = Modifier.size(112.dp)
        )
        Spacer(Modifier.height(22.dp))
        Text(
            "برای مدیریت حافظه، اجازه لازم است",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(10.dp))
        Text(
            if (isAndroid10) {
                "مدیریت کامل همه فایل‌ها در Android 10 با محدودیت‌های ذخیره‌سازی این نسخه سازگار نیست. برای تجربه کامل، Android 11 یا جدیدتر لازم است."
            } else {
                "مدیر فایل ST برای نمایش پوشه‌ها، جست‌وجو، کپی، انتقال و مدیریت فایل‌ها به دسترسی حافظه نیاز دارد. مجوز فقط روی همین دستگاه استفاده می‌شود و محتوای فایل‌ها جایی ارسال نمی‌شود."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(22.dp))
        Button(
            onClick = onRequestAccess,
            enabled = !isAndroid10,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("فعال‌کردن دسترسی حافظه")
        }
        Spacer(Modifier.height(12.dp))
        Text(
            if (isSpecialAccess) {
                "در صفحه تنظیمات، گزینه «Allow access to manage all files» را برای ST File Manager فعال کن و به برنامه برگرد."
            } else {
                "در پنجره بعدی اجازه خواندن و نوشتن حافظه را تأیید کن."
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StorageSummaryCard(snapshot: StorageSnapshot?, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(44.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Storage,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                    Text("حافظه داخلی", fontWeight = FontWeight.SemiBold)
                    Text(
                        "فضای ذخیره‌سازی دستگاه",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text("بازکردن", color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelMedium)
            }
            Spacer(Modifier.height(16.dp))
            if (snapshot != null && snapshot.totalBytes > 0) {
                LinearProgressIndicator(
                    progress = { snapshot.usedRatio.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "${formatBytes(snapshot.usedBytes)} استفاده‌شده از ${formatBytes(snapshot.totalBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "${formatBytes(snapshot.freeBytes)} فضای خالی",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                Text("اطلاعات حافظه در دسترس نیست")
            }
        }
    }
}

@Composable
private fun CategoryTile(
    item: CategoryShortcut,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(42.dp).clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(item.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(8.dp))
            Text(item.title, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

@Composable
private fun FileRow(
    file: File,
    onOpen: () -> Unit,
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onDetails: () -> Unit,
    onShare: () -> Unit,
    onExtract: () -> Unit,
    onCompress: () -> Unit,
    onRestricted: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val blocked = isRestrictedPath(file.absolutePath)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(17.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable {
                if (blocked) onRestricted() else onOpen()
            }.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    fileIcon(file),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(
                    file.name.ifBlank { "بدون نام" },
                    maxLines = 1,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    if (file.isDirectory) "پوشه"
                    else "${formatBytes(file.length())} • ${formatDate(file.lastModified())}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "عملیات فایل")
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("بازکردن") },
                        leadingIcon = { Icon(Icons.Default.FolderOpen, null) },
                        onClick = { menuExpanded = false; if (blocked) onRestricted() else onOpen() }
                    )
                    DropdownMenuItem(
                        text = { Text("جزئیات") },
                        leadingIcon = { Icon(Icons.Default.Info, null) },
                        onClick = { menuExpanded = false; onDetails() }
                    )
                    DropdownMenuItem(
                        text = { Text("تغییر نام") },
                        leadingIcon = { Icon(Icons.Default.DriveFileRenameOutline, null) },
                        onClick = { menuExpanded = false; onRename() }
                    )
                    DropdownMenuItem(
                        text = { Text("کپی") },
                        leadingIcon = { Icon(Icons.Default.ContentPaste, null) },
                        onClick = { menuExpanded = false; onCopy() }
                    )
                    DropdownMenuItem(
                        text = { Text("انتقال") },
                        leadingIcon = { Icon(Icons.Default.DriveFileMove, null) },
                        onClick = { menuExpanded = false; onMove() }
                    )
                    if (file.isFile) {
                        DropdownMenuItem(
                            text = { Text("اشتراک‌گذاری") },
                            leadingIcon = { Icon(Icons.Default.Share, null) },
                            onClick = { menuExpanded = false; onShare() }
                        )
                        DropdownMenuItem(
                            text = { Text("فشرده‌سازی ZIP") },
                            leadingIcon = { Icon(Icons.Default.Archive, null) },
                            onClick = { menuExpanded = false; onCompress() }
                        )
                    } else {
                        DropdownMenuItem(
                            text = { Text("فشرده‌سازی پوشه به ZIP") },
                            leadingIcon = { Icon(Icons.Default.Archive, null) },
                            onClick = { menuExpanded = false; onCompress() }
                        )
                    }
                    if (file.isFile && file.extension.equals("zip", ignoreCase = true)) {
                        DropdownMenuItem(
                            text = { Text("استخراج ZIP") },
                            leadingIcon = { Icon(Icons.Default.Unarchive, null) },
                            onClick = { menuExpanded = false; onExtract() }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("حذف") },
                        leadingIcon = { Icon(Icons.Default.Delete, null) },
                        onClick = { menuExpanded = false; onDelete() }
                    )
                }
            }
        }
    }
}

private fun hasFileAccess(context: Context): Boolean {
    return when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> Environment.isExternalStorageManager()
        Build.VERSION.SDK_INT <= Build.VERSION_CODES.P -> {
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(
                    context, Manifest.permission.WRITE_EXTERNAL_STORAGE
                ) == PackageManager.PERMISSION_GRANTED
        }
        else -> false
    }
}

private fun isRestrictedPath(path: String): Boolean {
    val normalized = path.replace('\\', '/')
    return normalized.contains("/Android/data/") ||
        normalized.endsWith("/Android/data") ||
        normalized.contains("/Android/obb/") ||
        normalized.endsWith("/Android/obb")
}

private fun matchesCategory(file: File, category: String): Boolean {
    val ext = file.extension.lowercase()
    return when (category) {
        "همه" -> true
        "پوشه‌ها" -> file.isDirectory
        "تصاویر" -> ext in setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "avif")
        "ویدئوها" -> ext in setOf("mp4", "mkv", "avi", "mov", "webm", "3gp", "m4v")
        "صوت" -> ext in setOf("mp3", "wav", "aac", "ogg", "m4a", "flac", "wma")
        "اسناد" -> ext in setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "rtf", "csv")
        "دریافت‌ها" -> file.absolutePath.replace('\\', '/').contains("/Download/")
        "فشرده" -> ext in setOf("zip", "rar", "7z", "tar", "gz")
        "نصب‌ها" -> ext in setOf("apk", "apks", "xapk")
        else -> true
    }
}

private fun fileIcon(file: File): ImageVector {
    if (file.isDirectory) return Icons.Default.Folder
    return when (file.extension.lowercase()) {
        "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "avif" -> Icons.Default.Image
        "mp4", "mkv", "avi", "mov", "webm", "3gp", "m4v" -> Icons.Default.Movie
        "mp3", "wav", "aac", "ogg", "m4a", "flac", "wma" -> Icons.Default.MusicNote
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "rtf", "csv" -> Icons.Default.Description
        "zip", "rar", "7z", "tar", "gz" -> Icons.Default.Archive
        "apk", "apks", "xapk" -> Icons.Default.Android
        else -> Icons.Default.InsertDriveFile
    }
}

private fun mimeTypeFor(file: File): String {
    return when (file.extension.lowercase()) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "gif" -> "image/gif"
        "webp" -> "image/webp"
        "mp4", "m4v" -> "video/mp4"
        "mkv" -> "video/x-matroska"
        "mp3" -> "audio/mpeg"
        "wav" -> "audio/wav"
        "pdf" -> "application/pdf"
        "txt" -> "text/plain"
        "zip" -> "application/zip"
        "apk" -> "application/vnd.android.package-archive"
        else -> "*/*"
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val units = listOf("KB", "MB", "GB", "TB")
    var value = bytes / 1024.0
    var index = 0
    while (value >= 1024 && index < units.lastIndex) {
        value /= 1024.0
        index++
    }
    return String.format(Locale.US, "%.1f %s", value, units[index])
}

private fun formatDate(time: Long): String {
    return if (time > 0) DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(time)) else "تاریخ نامشخص"
}

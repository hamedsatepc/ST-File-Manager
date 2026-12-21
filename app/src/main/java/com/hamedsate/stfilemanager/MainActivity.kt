package com.hamedsate.stfilemanager

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sort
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import com.hamedsate.stfilemanager.ui.theme.STFileManagerTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.rgb(16, 14, 21)),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.rgb(16, 14, 21))
        )
        setContent {
            STFileManagerTheme {
                FileManagerScreen()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FileManagerScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preferences = remember {
        context.getSharedPreferences("st_file_manager", android.content.Context.MODE_PRIVATE)
    }
    val savedUri = remember { preferences.getString("tree_uri", null)?.let(Uri::parse) }

    var currentDirectory by remember {
        mutableStateOf(savedUri?.let { DocumentFile.fromTreeUri(context, it) })
    }
    val backStack = remember { mutableStateListOf<DocumentFile>() }
    var files by remember { mutableStateOf<List<DocumentFile>>(emptyList()) }
    var searchText by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf("همه") }
    var sortMode by remember { mutableStateOf("نام") }
    var showHidden by remember { mutableStateOf(false) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(false) }
    var showCreateFolder by remember { mutableStateOf(false) }
    var folderName by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<DocumentFile?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<DocumentFile?>(null) }
    var detailsTarget by remember { mutableStateOf<DocumentFile?>(null) }
    var pendingFile by remember { mutableStateOf<DocumentFile?>(null) }
    var pendingMove by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
                preferences.edit().putString("tree_uri", uri.toString()).apply()
                currentDirectory = DocumentFile.fromTreeUri(context, uri)
                backStack.clear()
                searchText = ""
                refreshKey++
            } catch (_: SecurityException) {
                Toast.makeText(context, "دسترسی به پوشه داده نشد", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(currentDirectory, refreshKey) {
        isLoading = true
        files = withContext(Dispatchers.IO) {
            runCatching { currentDirectory?.listFiles()?.toList().orEmpty() }
                .getOrDefault(emptyList())
        }
        isLoading = false
    }

    val visibleFiles = remember(files, searchText, activeFilter, sortMode, showHidden) {
        val filtered = files.filter { file ->
            val name = file.name.orEmpty()
            val isHidden = name.startsWith(".")
            val matchesHidden = showHidden || !isHidden
            val matchesSearch = name.contains(searchText.trim(), ignoreCase = true)
            val matchesCategory = when (activeFilter) {
                "پوشه‌ها" -> file.isDirectory
                "همه" -> true
                else -> !file.isDirectory && matchesFilter(file, activeFilter)
            }
            matchesHidden && matchesSearch && matchesCategory
        }

        when (sortMode) {
            "اندازه" -> filtered.sortedWith(
                compareByDescending<DocumentFile> { it.isDirectory }
                    .thenByDescending { it.length() }
            )
            "تاریخ" -> filtered.sortedWith(
                compareByDescending<DocumentFile> { it.isDirectory }
                    .thenByDescending { it.lastModified() }
            )
            else -> filtered.sortedWith(
                compareByDescending<DocumentFile> { it.isDirectory }
                    .thenBy { it.name.orEmpty().lowercase(Locale.getDefault()) }
            )
        }
    }

    fun notifyChanged(message: String) {
        refreshKey++
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    fun openFile(file: DocumentFile) {
        try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(file.uri, file.type ?: FileOperations.mimeFromName(file.name.orEmpty()))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "باز کردن فایل با"))
        } catch (_: Exception) {
            Toast.makeText(context, "برنامه‌ای برای باز کردن این فایل پیدا نشد", Toast.LENGTH_SHORT).show()
        }
    }

    fun shareFile(file: DocumentFile) {
        try {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = file.type ?: FileOperations.mimeFromName(file.name.orEmpty())
                putExtra(Intent.EXTRA_STREAM, file.uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(sendIntent, "اشتراک‌گذاری فایل"))
        } catch (_: Exception) {
            Toast.makeText(context, "اشتراک‌گذاری این فایل ممکن نیست", Toast.LENGTH_SHORT).show()
        }
    }

    fun runBackgroundOperation(successText: String, failureText: String, onSuccess: () -> Unit = {}, operation: () -> Boolean) {
        scope.launch {
            isBusy = true
            val result = withContext(Dispatchers.IO) { runCatching(operation).getOrDefault(false) }
            isBusy = false
            if (result) {
                onSuccess()
                notifyChanged(successText)
            } else {
                refreshKey++
                Toast.makeText(context, failureText, Toast.LENGTH_LONG).show()
            }
        }
    }

    BackHandler(enabled = backStack.isNotEmpty()) {
        currentDirectory = backStack.removeAt(backStack.lastIndex)
        refreshKey++
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("ST FILE MANAGER", fontWeight = FontWeight.Bold)
                        Text(
                            currentDirectory?.name ?: "مدیریت فایل‌ها",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    if (backStack.isNotEmpty()) {
                        IconButton(onClick = {
                            currentDirectory = backStack.removeAt(backStack.lastIndex)
                            refreshKey++
                        }) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "بازگشت")
                        }
                    }
                },
                actions = {
                    if (pendingFile != null && currentDirectory != null) {
                        IconButton(
                            enabled = !isBusy,
                            onClick = {
                                val source = pendingFile
                                val destination = currentDirectory
                                if (source != null && destination != null) {
                                    runBackgroundOperation(
                                        if (pendingMove) "انتقال انجام شد" else "کپی انجام شد",
                                        "عملیات انجام نشد؛ ممکن است پوشه مقصد اجازه نوشتن نداشته باشد",
                                        onSuccess = { pendingFile = null }
                                    ) {
                                        FileOperations.transfer(
                                            context.contentResolver, source, destination, pendingMove
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Default.ContentPaste, contentDescription = "چسباندن")
                        }
                    }
                    IconButton(onClick = { folderPicker.launch(null) }) {
                        Icon(Icons.Default.FolderOpen, contentDescription = "انتخاب پوشه")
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
                                    onClick = { sortMode = mode; showSortMenu = false }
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
                                text = { Text(if (showHidden) "مخفی کردن فایل‌های مخفی" else "نمایش فایل‌های مخفی") },
                                onClick = { showHidden = !showHidden; showMoreMenu = false }
                            )
                            DropdownMenuItem(
                                text = { Text("درباره برنامه") },
                                leadingIcon = { Icon(Icons.Default.Info, null) },
                                onClick = { showAbout = true; showMoreMenu = false }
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
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(22.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.size(48.dp).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Folder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Column(Modifier.padding(start = 12.dp).weight(1f)) {
                        Text(
                            currentDirectory?.name ?: "فضای ذخیره‌سازی",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            if (currentDirectory == null) "برای شروع یک پوشه انتخاب کن"
                            else "${visibleFiles.size} مورد در این پوشه",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        sortMode,
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = searchText,
                onValueChange = { searchText = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("جست‌وجو در نام فایل‌ها") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                shape = RoundedCornerShape(16.dp)
            )

            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("همه", "پوشه‌ها", "تصاویر", "ویدئو", "صوت", "اسناد", "ZIP")) { category ->
                    FilterChip(
                        selected = activeFilter == category,
                        onClick = { activeFilter = category },
                        label = { Text(category) }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            Spacer(Modifier.height(8.dp))

            if (currentDirectory == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.FolderOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text("هنوز پوشه‌ای انتخاب نشده")
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "با انتخاب پوشه، دسترسی فقط به همان مسیر داده می‌شود.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { folderPicker.launch(null) }) {
                            Text("انتخاب پوشه")
                        }
                    }
                }
            } else if (isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (visibleFiles.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        if (searchText.isNotBlank()) "نتیجه‌ای پیدا نشد" else "موردی برای نمایش وجود ندارد",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    items(visibleFiles, key = { it.uri.toString() }) { file ->
                        FileRow(
                            file = file,
                            onOpen = {
                                if (file.isDirectory) {
                                    currentDirectory?.let { backStack.add(it) }
                                    currentDirectory = file
                                    searchText = ""
                                    activeFilter = "همه"
                                } else {
                                    openFile(file)
                                }
                            },
                            onRename = {
                                renameTarget = file
                                renameText = file.name.orEmpty()
                            },
                            onCopy = {
                                pendingFile = file
                                pendingMove = false
                                Toast.makeText(context, "به پوشه مقصد برو و دکمه چسباندن را بزن", Toast.LENGTH_SHORT).show()
                            },
                            onMove = {
                                pendingFile = file
                                pendingMove = true
                                Toast.makeText(context, "به پوشه مقصد برو و دکمه چسباندن را بزن", Toast.LENGTH_SHORT).show()
                            },
                            onDelete = { deleteTarget = file },
                            onDetails = { detailsTarget = file },
                            onShare = { shareFile(file) },
                            onExtract = {
                                val target = currentDirectory
                                if (target != null) {
                                    runBackgroundOperation(
                                        "استخراج فایل ZIP انجام شد",
                                        "استخراج ناموفق بود؛ فایل ممکن است خراب یا بیش از حد بزرگ باشد"
                                    ) {
                                        FileOperations.extractZip(context.contentResolver, file, target)
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (isBusy) {
        Box(
            modifier = Modifier.fillMaxSize().background(
                MaterialTheme.colorScheme.background.copy(alpha = 0.55f)
            ),
            contentAlignment = Alignment.Center
        ) {
            Card(shape = RoundedCornerShape(18.dp)) {
                Row(
                    modifier = Modifier.padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                    Text("در حال انجام عملیات…", modifier = Modifier.padding(start = 12.dp))
                }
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
                    singleLine = true,
                    label = { Text("نام پوشه") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = folderName.trim()
                    val validName = name.isNotEmpty() && !name.contains('/') && !name.contains('\\')
                    val success = validName && currentDirectory?.findFile(name) == null &&
                        currentDirectory?.createDirectory(name) != null
                    folderName = ""
                    showCreateFolder = false
                    notifyChanged(if (success) "پوشه ساخته شد" else "نام پوشه نامعتبر است یا ساخت آن انجام نشد")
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
                    singleLine = true,
                    label = { Text("نام جدید") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = renameText.trim()
                    val valid = name.isNotBlank() && !name.contains('/') && !name.contains('\\')
                    val parent = currentDirectory
                    val existing = parent?.findFile(name)
                    val collision = existing != null && existing.uri != target.uri
                    val success = valid && !collision && target.renameTo(name)
                    renameTarget = null
                    notifyChanged(if (success) "نام تغییر کرد" else "تغییر نام انجام نشد")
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
                    runBackgroundOperation("حذف انجام شد", "حذف انجام نشد") {
                        target.delete()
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
            title = { Text("جزئیات") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("نام: ${target.name ?: "بدون نام"}")
                    Text("نوع: ${if (target.isDirectory) "پوشه" else target.type ?: FileOperations.mimeFromName(target.name.orEmpty())}")
                    if (!target.isDirectory) Text("حجم: ${formatSize(target.length())}")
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
                    Text("نسخه 1.1.0")
                    Text("یک فایل‌منیجر سبک با رابط فارسی و تم بنفش تیره.")
                    Text("برای حفظ حریم خصوصی، برنامه اینترنت و مجوز دسترسی گسترده به حافظه درخواست نمی‌کند. فقط پوشه‌ای که خودت انتخاب می‌کنی در دسترس برنامه قرار می‌گیرد.")
                    TextButton(onClick = { showPrivacy = true; showAbout = false }) {
                        Text("سیاست حریم خصوصی")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAbout = false }) { Text("بستن") }
            }
        )
    }

    if (showPrivacy) {
        AlertDialog(
            onDismissRequest = { showPrivacy = false },
            title = { Text("حریم خصوصی") },
            text = {
                Text(
                    "مدیر فایل ST حساب کاربری یا سرویس ابری ندارد. برنامه اطلاعات فایل‌ها را به سرور ارسال نمی‌کند و برای کارکرد خود به اینترنت نیاز ندارد. دسترسی فایل فقط از طریق انتخاب پوشه توسط کاربر و مجوز سیستم‌عامل انجام می‌شود. انتخاب پوشه و نشانی آن برای حفظ دسترسی در خود دستگاه ذخیره می‌شود. با پاک کردن داده‌های برنامه می‌توان این دسترسی ذخیره‌شده را حذف کرد."
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacy = false }) { Text("متوجه شدم") }
            }
        )
    }
}

@Composable
private fun FileRow(
    file: DocumentFile,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit,
    onDetails: () -> Unit,
    onShare: () -> Unit,
    onExtract: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val icon = fileIcon(file)
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(42.dp).clip(RoundedCornerShape(13.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(
                    file.name ?: "بدون نام",
                    maxLines = 1,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    if (file.isDirectory) "پوشه"
                    else "${formatSize(file.length())}  •  ${if (file.lastModified() > 0) DateFormat.getDateInstance().format(Date(file.lastModified())) else "فایل"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "عملیات")
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text(if (file.isDirectory) "باز کردن پوشه" else "باز کردن فایل") },
                        leadingIcon = { Icon(Icons.Default.FolderOpen, null) },
                        onClick = { menuExpanded = false; onOpen() }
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
                    if (!file.isDirectory) {
                        DropdownMenuItem(
                            text = { Text("اشتراک‌گذاری") },
                            leadingIcon = { Icon(Icons.Default.Share, null) },
                            onClick = { menuExpanded = false; onShare() }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("کپی") },
                        leadingIcon = { Icon(Icons.Default.InsertDriveFile, null) },
                        onClick = { menuExpanded = false; onCopy() }
                    )
                    DropdownMenuItem(
                        text = { Text("انتقال") },
                        leadingIcon = { Icon(Icons.Default.DriveFileMove, null) },
                        onClick = { menuExpanded = false; onMove() }
                    )
                    if (!file.isDirectory && file.name.orEmpty().endsWith(".zip", ignoreCase = true)) {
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

private fun matchesFilter(file: DocumentFile, filter: String): Boolean {
    val extension = file.name.orEmpty().substringAfterLast('.', "").lowercase()
    return when (filter) {
        "تصاویر" -> extension in setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic")
        "ویدئو" -> extension in setOf("mp4", "mkv", "avi", "mov", "webm", "3gp")
        "صوت" -> extension in setOf("mp3", "wav", "aac", "ogg", "m4a", "flac")
        "اسناد" -> extension in setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "rtf")
        "ZIP" -> extension == "zip"
        else -> true
    }
}

private fun fileIcon(file: DocumentFile): ImageVector {
    if (file.isDirectory) return Icons.Default.Folder
    val extension = file.name.orEmpty().substringAfterLast('.', "").lowercase()
    return when (extension) {
        "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic" -> Icons.Default.Image
        "mp4", "mkv", "avi", "mov", "webm", "3gp" -> Icons.Default.Movie
        "mp3", "wav", "aac", "ogg", "m4a", "flac" -> Icons.Default.MusicNote
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt" -> Icons.Default.Description
        "zip", "rar", "7z" -> Icons.Default.Archive
        else -> Icons.Default.InsertDriveFile
    }
}

private fun formatSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024) return String.format(Locale.US, "%.1f MB", mb)
    return String.format(Locale.US, "%.2f GB", mb / 1024.0)
}

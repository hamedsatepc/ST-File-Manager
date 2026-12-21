package com.hamedsate.stfilemanager

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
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
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { STFileManagerTheme { FileManagerScreen() } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FileManagerScreen() {
    val context = LocalContext.current
    val preferences = remember {
        context.getSharedPreferences("st_file_manager", android.content.Context.MODE_PRIVATE)
    }
    val savedUri = remember { preferences.getString("tree_uri", null)?.let(Uri::parse) }

    var currentDirectory by remember {
        mutableStateOf(savedUri?.let { DocumentFile.fromTreeUri(context, it) })
    }
    val backStack = remember { mutableStateListOf<DocumentFile>() }
    var searchText by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf("همه") }
    var sortMode by remember { mutableStateOf("نام") }
    var refreshKey by remember { mutableIntStateOf(0) }
    var showCreateFolder by remember { mutableStateOf(false) }
    var folderName by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<DocumentFile?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<DocumentFile?>(null) }
    var pendingFile by remember { mutableStateOf<DocumentFile?>(null) }
    var pendingMove by remember { mutableStateOf(false) }
    val snackbarState = remember { SnackbarHostState() }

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
                refreshKey++
            } catch (_: SecurityException) {
                Toast.makeText(context, "دسترسی به پوشه داده نشد", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val visibleFiles = remember(currentDirectory, searchText, activeFilter, sortMode, refreshKey) {
        val files = currentDirectory?.listFiles()?.toList().orEmpty().filter { file ->
            val name = file.name.orEmpty()
            name.contains(searchText.trim(), ignoreCase = true) && matchesFilter(file, activeFilter)
        }
        when (sortMode) {
            "اندازه" -> files.sortedByDescending { it.length() }
            "تاریخ" -> files.sortedByDescending { it.lastModified() }
            else -> files.sortedWith(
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
                setDataAndType(file.uri, file.type ?: "application/octet-stream")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "باز کردن فایل با"))
        } catch (_: Exception) {
            Toast.makeText(context, "برنامه‌ای برای باز کردن این فایل پیدا نشد", Toast.LENGTH_SHORT).show()
        }
    }

    BackHandler(enabled = backStack.isNotEmpty()) {
        currentDirectory = backStack.removeAt(backStack.lastIndex)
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
                        }) { Icon(Icons.Default.ArrowBack, contentDescription = "بازگشت") }
                    }
                },
                actions = {
                    IconButton(onClick = { folderPicker.launch(null) }) {
                        Icon(Icons.Default.FolderOpen, contentDescription = "انتخاب پوشه")
                    }
                    IconButton(onClick = { showCreateFolder = true }) {
                        Icon(Icons.Default.CreateNewFolder, contentDescription = "پوشه جدید")
                    }
                    IconButton(onClick = {
                        sortMode = when (sortMode) {
                            "نام" -> "اندازه"
                            "اندازه" -> "تاریخ"
                            else -> "نام"
                        }
                    }) { Icon(Icons.Default.Sort, contentDescription = "مرتب‌سازی: $sortMode") }
                    if (pendingFile != null) {
                        IconButton(onClick = {
                            val source = pendingFile
                            val target = currentDirectory
                            if (source != null && target != null) {
                                val success = FileOperations.copyOrMove(
                                    context.contentResolver, source, target, pendingMove
                                )
                                if (success) {
                                    pendingFile = null
                                    notifyChanged(if (pendingMove) "فایل منتقل شد" else "فایل کپی شد")
                                } else {
                                    Toast.makeText(context, "عملیات انجام نشد", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }) { Icon(Icons.Default.ContentPaste, contentDescription = "چسباندن فایل") }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarState) },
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
                    Text(sortMode, color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelMedium)
                }
            }

            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = searchText,
                onValueChange = { searchText = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("جست‌وجو در نام فایل‌ها") },
                leadingIcon = { Icon(Icons.Default.Sort, contentDescription = null) },
                shape = RoundedCornerShape(16.dp)
            )

            Spacer(Modifier.height(10.dp))
            androidx.compose.foundation.lazy.LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(listOf("همه", "تصاویر", "ویدئو", "صوت", "اسناد", "ZIP")) { category ->
                    FilterChip(
                        selected = activeFilter == category,
                        onClick = { activeFilter = category },
                        label = { Text(category) }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            Spacer(Modifier.height(6.dp))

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
                        Button(onClick = { folderPicker.launch(null) }) { Text("انتخاب پوشه") }
                    }
                }
            } else if (visibleFiles.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        if (searchText.isNotBlank()) "نتیجه‌ای پیدا نشد" else "این پوشه خالی است",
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
                                } else openFile(file)
                            },
                            onRename = {
                                renameTarget = file
                                renameText = file.name.orEmpty()
                            },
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
                            onDelete = { deleteTarget = file },
                            onExtract = {
                                val target = currentDirectory
                                val success = target != null &&
                                    FileOperations.extractZip(context.contentResolver, file, target)
                                notifyChanged(if (success) "فایل فشرده استخراج شد" else "استخراج انجام نشد")
                            }
                        )
                    }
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
                    if (name.isNotEmpty() && currentDirectory?.createDirectory(name) != null) {
                        notifyChanged("پوشه ساخته شد")
                    }
                    folderName = ""
                    showCreateFolder = false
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
                    val success = renameText.isNotBlank() && target.renameTo(renameText.trim())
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
            title = { Text("حذف فایل") },
            text = { Text("«${target.name}» حذف شود؟ این کار قابل بازگشت نیست.") },
            confirmButton = {
                TextButton(onClick = {
                    val success = target.delete()
                    deleteTarget = null
                    notifyChanged(if (success) "حذف شد" else "حذف انجام نشد")
                }) { Text("حذف") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("انصراف") }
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
                    if (file.isDirectory) "پوشه" else formatSize(file.length()),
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
                        text = { Text("تغییر نام") },
                        leadingIcon = { Icon(Icons.Default.DriveFileRenameOutline, null) },
                        onClick = { menuExpanded = false; onRename() }
                    )
                    if (!file.isDirectory) {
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
                        if (file.name.orEmpty().endsWith(".zip", ignoreCase = true)) {
                            DropdownMenuItem(
                                text = { Text("استخراج ZIP") },
                                leadingIcon = { Icon(Icons.Default.Unarchive, null) },
                                onClick = { menuExpanded = false; onExtract() }
                            )
                        }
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
    if (filter == "همه" || file.isDirectory) return true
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

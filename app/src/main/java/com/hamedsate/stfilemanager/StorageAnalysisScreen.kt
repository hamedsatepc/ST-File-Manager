package com.hamedsate.stfilemanager

import android.os.Environment
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun StorageAnalysisScreen(onBack: () -> Unit) {
    androidx.activity.compose.BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val root = remember { Environment.getExternalStorageDirectory().canonicalFile }
    var report by remember { mutableStateOf<StorageAnalysisReport?>(null) }
    var scanning by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun scan() {
        if (scanning) return
        scanning = true
        error = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { StorageAnalyzer.analyze(root) }
            }
            result.onSuccess { report = it }
                .onFailure { error = it.message ?: "اسکن حافظه انجام نشد" }
            scanning = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("تحلیل حافظه ST", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "بازگشت")
                    }
                },
                actions = {
                    IconButton(enabled = !scanning, onClick = ::scan) {
                        Icon(Icons.Default.Refresh, contentDescription = "اسکن مجدد")
                    }
                }
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("بررسی محلی حافظه", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "فایل‌های حجیم و نسخه‌های تکراری شناسایی می‌شوند. هیچ فایلی حذف یا تغییر داده نمی‌شود.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = ::scan, enabled = !scanning, modifier = Modifier.fillMaxWidth()) {
                            if (scanning) {
                                CircularProgressIndicator()
                            } else {
                                Text(if (report == null) "شروع اسکن" else "اسکن دوباره")
                            }
                        }
                    }
                }
            }
            if (scanning) {
                item { Text("در حال بررسی فایل‌ها…", color = MaterialTheme.colorScheme.secondary) }
            }
            error?.let { message ->
                item { Text(message, color = MaterialTheme.colorScheme.error) }
            }
            report?.let { result ->
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("نتیجه اسکن", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("تعداد فایل‌های بررسی‌شده: ${result.scannedFiles}")
                            Text("حجم کل بررسی‌شده: ${formatStorageBytes(result.scannedBytes)}")
                            Text("گروه فایل‌های تکراری: ${result.duplicateGroups.size}")
                            if (result.unreadableEntries > 0) Text("موارد غیرقابل‌خواندن: ${result.unreadableEntries}")
                            if (result.wasTruncated) Text(
                                "اسکن به‌دلیل محدودیت تعداد فایل یا عمق پوشه کامل نشده است.",
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }
                item {
                    Text("بزرگ‌ترین فایل‌ها", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                if (result.largestFiles.isEmpty()) {
                    item { Text("فایلی برای نمایش پیدا نشد.") }
                } else {
                    items(result.largestFiles, key = { it.file.absolutePath }) { entry ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(entry.file.name, fontWeight = FontWeight.SemiBold)
                                Text(entry.file.parent ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(formatStorageBytes(entry.sizeBytes), color = MaterialTheme.colorScheme.secondary)
                            }
                        }
                    }
                }
                item {
                    Divider()
                    Text("فایل‌های تکراری", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                if (result.duplicateGroups.isEmpty()) {
                    item { Text("فایل تکراریِ یکسانی پیدا نشد.") }
                } else {
                    items(result.duplicateGroups, key = { it.sha256 }) { group ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text("${group.files.size} نسخه یکسان • ${formatStorageBytes(group.sizeBytes)}", fontWeight = FontWeight.SemiBold)
                                group.files.forEach { file ->
                                    Text(file.absolutePath, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
            item {
                Spacer(Modifier.height(8.dp))
                Text(
                    "نکته: اسکن فقط به فایل‌هایی دسترسی دارد که اندروید و مجوز فعلی برنامه اجازه می‌دهند. این ابزار فعلاً فقط گزارش می‌دهد و حذف خودکار ندارد.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun formatStorageBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val units = listOf("KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var index = -1
    do {
        value /= 1024.0
        index++
    } while (value >= 1024.0 && index < units.lastIndex)
    return String.format(Locale.US, "%.1f %s", value, units[index.coerceAtMost(units.lastIndex)])
}

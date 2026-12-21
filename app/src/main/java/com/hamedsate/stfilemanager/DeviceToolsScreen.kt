package com.hamedsate.stfilemanager

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
fun DeviceToolsScreen(onBack: () -> Unit) {
    androidx.activity.compose.BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var cacheBytes by remember { mutableStateOf(ownCacheSize(context)) }
    var cleaning by remember { mutableStateOf(false) }
    var showCacheConfirm by remember { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }
    val tiles = remember { mutableStateListOf("فضای ذخیره‌سازی", "پاک‌سازی کش ST", "وضعیت RAM", "تنظیمات برنامه‌ها") }
    val ram = remember {
        val info = ActivityManager.MemoryInfo()
        (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(info)
        info
    }
    Scaffold(
        topBar = { TopAppBar(title = { Text("ابزارهای گوشی", fontWeight = FontWeight.Bold) }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "بازگشت") } }) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("مدیریت و نگهداری دستگاه", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("بررسی حافظه، پاک‌سازی فایل‌های موقت ST و دسترسی به تنظیمات رسمی اندروید.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item { ToolCard(Icons.Default.Storage, "فضای ذخیره‌سازی", "برای مشاهده فضای مصرف‌شده و مدیریت حافظه از ابزار خود اندروید استفاده کن.", "بازکردن تنظیمات حافظه") { openStorageSettings(context) } }
            item { ToolCard(Icons.Default.CleaningServices, "پاک‌سازی حافظه پنهان", "حجم کش خود ST: ${formatToolBytes(cacheBytes)}. فقط فایل‌های موقت این برنامه حذف می‌شوند.", if (cleaning) "در حال پاک‌سازی…" else "پاک‌سازی کش ST") { showCacheConfirm = true } }
            item { ToolCard(Icons.Default.Memory, "وضعیت RAM", "RAM آزاد: ${formatToolBytes(ram.availMem)} از ${formatToolBytes(ram.totalMem)}. خالی‌کردن اجباری RAM معمولاً سرعت پایدار ایجاد نمی‌کند.", "راهنمای بهینه‌سازی") { showInfo = true } }
            item { ToolCard(Icons.Default.Settings, "مدیریت برنامه‌ها", "مجوزها و مصرف حافظه هر برنامه را از تنظیمات اندروید بررسی کن.", "تنظیمات برنامه‌ها") { openAppSettings(context) } }
            item {
                Divider()
                Text("ویرایش چیدمان صفحه خانه ST", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("ترتیب میان‌برهای این صفحه را با فلش‌ها جابه‌جا کن. این قابلیت صفحه خانه داخل ST را مرتب می‌کند، نه لانچر اصلی گوشی.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            itemsIndexed(tiles, key = { _, value -> value }) { index, value ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(value, modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
                        IconButton(enabled = index > 0, onClick = { val v = tiles.removeAt(index); tiles.add(index - 1, v) }) { Icon(Icons.Default.KeyboardArrowUp, "بالا") }
                        IconButton(enabled = index < tiles.lastIndex, onClick = { val v = tiles.removeAt(index); tiles.add(index + 1, v) }) { Icon(Icons.Default.KeyboardArrowDown, "پایین") }
                    }
                }
            }
            item { Text("محدودیت اندروید: برنامه‌های معمولی نمی‌توانند کش همه برنامه‌ها را یک‌جا پاک کنند یا فرکانس CPU را افزایش دهند. برای پاک‌سازی کش برنامه‌های دیگر، تنظیمات همان برنامه را باز کن.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
    if (showCacheConfirm) AlertDialog(
        onDismissRequest = { showCacheConfirm = false },
        title = { Text("پاک‌کردن کش ST؟") },
        text = { Text("فقط فایل‌های موقت داخلی ST حذف می‌شوند؛ فایل‌های شخصی و کش برنامه‌های دیگر دست‌نخورده می‌مانند.") },
        confirmButton = { Button(enabled = !cleaning, onClick = { showCacheConfirm = false; cleaning = true; scope.launch { withContext(Dispatchers.IO) { clearOwnCache(context) }; cacheBytes = ownCacheSize(context); cleaning = false } }) { Text("پاک‌سازی") } },
        dismissButton = { TextButton(onClick = { showCacheConfirm = false }) { Text("انصراف") } }
    )
    if (showInfo) AlertDialog(onDismissRequest = { showInfo = false }, title = { Text("بهینه‌سازی امن") }, text = { Text("فضای خالی کافی نگه دار، برنامه‌های غیرضروری را از تنظیمات بررسی کن و در صورت کندی گوشی را راه‌اندازی مجدد کن. ابزارهای RAM Booster معمولاً سود پایداری ندارند.") }, confirmButton = { TextButton(onClick = { showInfo = false }) { Text("متوجه شدم") } })
}

@Composable
private fun ToolCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, description: String, action: String, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary); Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) { Text(action) }
        }
    }
}

private fun ownCacheSize(context: Context): Long = listOfNotNull(context.cacheDir, context.externalCacheDir).sumOf { directoryBytes(it) }
private fun directoryBytes(file: File): Long = if (!file.exists()) 0L else if (file.isFile) file.length() else file.listFiles()?.sumOf { directoryBytes(it) } ?: 0L
private fun clearOwnCache(context: Context) { listOfNotNull(context.cacheDir, context.externalCacheDir).forEach { dir -> dir.listFiles()?.forEach { it.deleteRecursively() } } }
private fun openStorageSettings(context: Context) { runCatching { context.startActivity(Intent("android.settings.INTERNAL_STORAGE_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure { openAppSettings(context) } }
private fun openAppSettings(context: Context) { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
private fun formatToolBytes(bytes: Long): String { if (bytes < 1024) return "$bytes B"; val units = listOf("KB", "MB", "GB", "TB"); var value = bytes / 1024.0; var index = 0; while (value >= 1024 && index < units.lastIndex) { value /= 1024; index++ }; return String.format(Locale.US, "%.1f %s", value, units[index]) }
package com.hamedsate.stfilemanager

import android.app.ActivityManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private data class OfflineChatMessage(
    val id: Long,
    val role: String,
    val text: String
)

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun AssistantScreen(
    onBack: () -> Unit,
    onOpenStorageAnalysis: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val aiSession = remember { OfflineAiSession(context) }

    var modelInstalled by remember { mutableStateOf(OfflineModelInstaller.isInstalled(context)) }
    var preparing by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableStateOf(0f) }
    var downloadedText by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var modelReady by remember { mutableStateOf(false) }
    var generating by remember { mutableStateOf(false) }
    var input by remember { mutableStateOf("") }
    var downloadJob by remember { mutableStateOf<Job?>(null) }

    val memoryManager = remember { context.getSystemService(ActivityManager::class.java) }
    val lowRamDevice = remember { memoryManager?.isLowRamDevice == true }

    val chat = remember {
        mutableStateListOf(
            OfflineChatMessage(
                id = 1L,
                role = "assistant",
                text = "سلام! من ST AI هستم و روی همین گوشی اجرا می‌شوم. پس از دریافت مدل، برای پاسخ دادن به اینترنت یا کلید API نیاز ندارم."
            )
        )
    }

    suspend fun prepareModel() {
        if (preparing || modelReady) return
        preparing = true
        statusMessage = null
        val result = runCatching { aiSession.initialize() }
        result.onSuccess {
            modelReady = true
            statusMessage = null
        }.onFailure {
            statusMessage = it.message ?: "راه‌اندازی مدل ناموفق بود."
            modelReady = false
        }
        preparing = false
    }

    fun startDownload() {
        if (downloading || preparing) return
        downloading = true
        downloadProgress = 0f
        downloadedText = "در حال اتصال به مخزن مدل…"
        statusMessage = null
        downloadJob = scope.launch {
            val result = runCatching {
                OfflineModelInstaller.download(context) { received, total ->
                    if (total > 0L) downloadProgress = received.toFloat() / total.toFloat()
                    downloadedText = "${OfflineModelInstaller.formatBytes(received)} از ${if (total > 0L) OfflineModelInstaller.formatBytes(total) else "در حال دریافت"}"
                }
            }
            result.onSuccess {
                modelInstalled = true
                downloadedText = "مدل با موفقیت دریافت شد."
            }.onFailure {
                statusMessage = it.message ?: "دریافت مدل ناموفق بود."
            }
            downloading = false
            downloadJob = null
            if (modelInstalled) prepareModel()
        }
    }

    fun leaveScreen() {
        if (generating || preparing) return
        if (downloading) {
            downloadJob?.cancel()
            downloadJob = null
        }
        scope.launch {
            runCatching { aiSession.close() }
            onBack()
        }
    }

    LaunchedEffect(Unit) {
        if (modelInstalled) prepareModel()
    }

    LaunchedEffect(chat.size) {
        if (chat.isNotEmpty()) listState.animateScrollToItem(chat.lastIndex)
    }

    androidx.activity.compose.BackHandler(enabled = !generating && !preparing, onBack = ::leaveScreen)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("ST AI آفلاین", fontWeight = FontWeight.Bold)
                        Text(
                            when {
                                modelReady -> "مدل محلی آماده است • بدون اینترنت"
                                preparing -> "در حال آماده‌سازی مدل روی گوشی…"
                                downloading -> "در حال دریافت یک‌باره مدل"
                                modelInstalled -> "مدل دریافت شده؛ آماده راه‌اندازی"
                                else -> "دستیار هوشمند محلی"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = ::leaveScreen, enabled = !generating && !preparing) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "بازگشت")
                    }
                }
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Text("Qwen3 • 0.6B • نسخه فشرده", fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "مدل حدود ۳۲۸ مگابایت است. فقط برای دانلود اولیه اینترنت لازم داری؛ بعد از آن پردازش پیام‌ها کاملاً روی گوشی انجام می‌شود.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (lowRamDevice) {
                        Text(
                            "هشدار: گوشی در گروه دستگاه‌های کم‌رم شناسایی شده و ممکن است اجرای مدل با کندی یا کمبود حافظه روبه‌رو شود.",
                            color = MaterialTheme.colorScheme.tertiary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (!modelInstalled) {
                        Button(
                            onClick = ::startDownload,
                            enabled = !downloading,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null)
                            Text("  دریافت مدل آفلاین (حدود ۳۲۸ مگابایت)")
                        }
                    } else if (!modelReady) {
                        Button(
                            onClick = { scope.launch { prepareModel() } },
                            enabled = !preparing && !downloading,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (preparing) CircularProgressIndicator()
                            else Text("راه‌اندازی دستیار آفلاین")
                        }
                    }
                    if (downloading) {
                        LinearProgressIndicator(
                            progress = downloadProgress,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(downloadedText, style = MaterialTheme.typography.labelSmall)
                        TextButton(onClick = { downloadJob?.cancel() }) { Text("لغو دانلود") }
                    }
                    if (preparing) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator()
                            Text("مدل در حال بارگذاری است؛ ممکن است کمی طول بکشد.")
                        }
                    }
                    statusMessage?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedButton(
                        onClick = onOpenStorageAnalysis,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("بازکردن تحلیل حافظه ST")
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(chat, key = { it.id }) { message ->
                    val fromUser = message.role == "user"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (fromUser) Arrangement.End else Arrangement.Start
                    ) {
                        Card(
                            modifier = Modifier.fillMaxWidth(0.90f),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (fromUser) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surface
                            )
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    if (fromUser) "شما" else "ST AI",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(message.text.ifBlank { if (generating && !fromUser) "در حال فکر کردن…" else "" })
                            }
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    enabled = modelReady && !generating,
                    placeholder = { Text(if (modelReady) "پیامت را بنویس…" else "ابتدا مدل آفلاین را آماده کن") },
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                )
                IconButton(
                    enabled = modelReady && input.isNotBlank() && !generating,
                    onClick = {
                        val prompt = input.trim()
                        if (prompt.isNotEmpty()) {
                            input = ""
                            val userId = System.currentTimeMillis()
                            val replyId = userId + 1L
                            chat.add(OfflineChatMessage(userId, "user", prompt))
                            chat.add(OfflineChatMessage(replyId, "assistant", ""))
                            generating = true
                            scope.launch {
                                val result = runCatching {
                                    aiSession.generate(prompt) { part ->
                                        val index = chat.indexOfFirst { it.id == replyId }
                                        if (index >= 0) {
                                            chat[index] = chat[index].copy(text = chat[index].text + part)
                                        }
                                    }
                                }
                                result.onFailure { error ->
                                    val index = chat.indexOfFirst { it.id == replyId }
                                    if (index >= 0) {
                                        chat[index] = chat[index].copy(
                                            text = error.message ?: "تولید پاسخ انجام نشد."
                                        )
                                    }
                                }
                                generating = false
                            }
                        }
                    }
                ) {
                    Icon(Icons.Default.Send, contentDescription = "ارسال پیام", tint = MaterialTheme.colorScheme.primary)
                }
            }
            Text(
                "حریم خصوصی: پیام‌ها برای تولید پاسخ به اینترنت ارسال نمی‌شوند. تاریخچه چت فعلاً فقط تا وقتی این صفحه باز است نگهداری می‌شود.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

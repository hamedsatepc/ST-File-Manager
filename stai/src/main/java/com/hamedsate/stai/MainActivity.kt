package com.hamedsate.stai

import android.app.ActivityManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF55F5D0),
                    secondary = Color(0xFFFF4FD8),
                    tertiary = Color(0xFFFFD34E),
                    background = Color(0xFF100B19),
                    surface = Color(0xFF1B1025),
                    surfaceVariant = Color(0xFF30203D)
                )
            ) {
                StAiScreen(onExit = { finish() })
            }
        }
    }
}

private data class ChatItem(
    val id: Long,
    val role: String,
    val text: String
)

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun StAiScreen(onExit: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val session = remember { OfflineAiSession(context) }

    var modelInstalled by remember { mutableStateOf(OfflineModelInstaller.isInstalled(context)) }
    var preparing by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableStateOf(0f) }
    var downloadStatus by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var modelReady by remember { mutableStateOf(false) }
    var generating by remember { mutableStateOf(false) }
    var input by remember { mutableStateOf("") }
    var downloadJob by remember { mutableStateOf<Job?>(null) }

    val activityManager = remember { context.getSystemService(ActivityManager::class.java) }
    val isLowRamDevice = remember { activityManager?.isLowRamDevice == true }

    val chat = remember {
        mutableStateListOf(
            ChatItem(
                1L,
                "assistant",
                "سلام! من ST AI هستم. مدل من روی همین گوشی اجرا می‌شود. برای پاسخ‌گویی به اینترنت یا کلید API نیاز ندارم."
            )
        )
    }

    suspend fun prepareModel() {
        if (preparing || modelReady) return
        preparing = true
        errorMessage = null
        val result = runCatching { session.initialize() }
        result.onSuccess {
            modelReady = true
        }.onFailure {
            errorMessage = it.message ?: "راه‌اندازی مدل ناموفق بود."
        }
        preparing = false
    }

    fun startDownload() {
        if (downloading || preparing) return
        downloading = true
        downloadProgress = 0f
        downloadStatus = "در حال اتصال به مخزن مدل…"
        errorMessage = null
        downloadJob = scope.launch {
            val result = runCatching {
                OfflineModelInstaller.download(context) { received, total ->
                    if (total > 0L) downloadProgress = received.toFloat() / total.toFloat()
                    downloadStatus =
                        "${OfflineModelInstaller.formatBytes(received)} از " +
                        if (total > 0L) OfflineModelInstaller.formatBytes(total) else "در حال دریافت"
                }
            }
            result.onSuccess {
                modelInstalled = true
                downloadStatus = "مدل با موفقیت دریافت شد."
            }.onFailure {
                errorMessage = it.message ?: "دریافت مدل ناموفق بود."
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
            runCatching { session.close() }
            onExit()
        }
    }

    LaunchedEffect(Unit) {
        if (modelInstalled) prepareModel()
    }
    LaunchedEffect(chat.size) {
        if (chat.isNotEmpty()) listState.animateScrollToItem(chat.lastIndex)
    }
    BackHandler(enabled = !generating && !preparing, onBack = ::leaveScreen)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("ST AI", fontWeight = FontWeight.Bold)
                        Text(
                            when {
                                modelReady -> "آفلاین • مدل آماده است"
                                preparing -> "در حال بارگذاری مدل روی گوشی…"
                                downloading -> "در حال دریافت یک‌باره مدل"
                                modelInstalled -> "مدل دریافت شده • آماده راه‌اندازی"
                                else -> "دستیار هوش مصنوعی مستقل"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Text("Qwen3 • 0.6B • مدل محلی", fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "حجم مدل حدود ۳۲۸ مگابایت است. اینترنت فقط برای دانلود اولیه لازم است؛ بعد از آن گفت‌وگو روی گوشی انجام می‌شود.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isLowRamDevice) {
                        Text(
                            "هشدار: گوشی در گروه دستگاه‌های کم‌رم قرار دارد و ممکن است نتواند مدل را بارگذاری کند.",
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
                            Text("  دریافت مدل آفلاین")
                        }
                    } else if (!modelReady) {
                        Button(
                            onClick = { scope.launch { prepareModel() } },
                            enabled = !preparing && !downloading,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (preparing) CircularProgressIndicator()
                            else Text("راه‌اندازی ST AI")
                        }
                    }
                    if (downloading) {
                        LinearProgressIndicator(
                            progress = downloadProgress,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(downloadStatus, style = MaterialTheme.typography.labelSmall)
                        TextButton(onClick = { downloadJob?.cancel() }) {
                            Text("لغو دانلود")
                        }
                    }
                    if (preparing) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator()
                            Text("مدل در حال آماده‌سازی است…")
                        }
                    }
                    errorMessage?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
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
                androidx.compose.material3.OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    enabled = modelReady && !generating,
                    placeholder = { Text(if (modelReady) "پیامت را بنویس…" else "ابتدا مدل را دریافت و آماده کن") },
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                )
                IconButton(
                    enabled = modelReady && input.isNotBlank() && !generating,
                    onClick = {
                        val prompt = input.trim()
                        if (prompt.isNotEmpty()) {
                            input = ""
                            val id = System.currentTimeMillis()
                            val replyId = id + 1L
                            chat.add(ChatItem(id, "user", prompt))
                            chat.add(ChatItem(replyId, "assistant", ""))
                            generating = true
                            scope.launch {
                                val result = runCatching {
                                    session.generate(prompt) { part ->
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
                                            text = error.message ?: "تولید پاسخ ناموفق بود."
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
                "حریم خصوصی: پس از دریافت مدل، متن گفتگو از دستگاه خارج نمی‌شود. دستیار به فایل‌های گوشی دسترسی ندارد.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

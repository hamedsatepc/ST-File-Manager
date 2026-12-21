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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class AssistantChatItem(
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
    androidx.activity.compose.BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var savedConfig by remember { mutableStateOf(AssistantConfigStore.load(context)) }
    var showSettings by remember { mutableStateOf(savedConfig == null) }
    var baseUrl by remember { mutableStateOf(savedConfig?.baseUrl ?: "https://api.openai.com/v1") }
    var model by remember { mutableStateOf(savedConfig?.model.orEmpty()) }
    var apiKey by remember { mutableStateOf("") }
    var settingsMessage by remember { mutableStateOf<String?>(null) }
    var testingConnection by remember { mutableStateOf(false) }
    var input by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    val chat = remember {
        mutableStateListOf(
            AssistantChatItem(
                id = 1L,
                role = "assistant",
                text = "سلام! من دستیار هوشمند ST هستم. می‌توانم درباره مدیریت فایل‌ها راهنمایی کنم، گزارش حافظه را به‌صورت محلی تحلیل کنم و به پرسش‌های عمومی پاسخ بدهم. برای گفت‌وگوی آنلاین، اتصال یک سرویس سازگار با API چت را در تنظیمات وارد کن."
            )
        )
    }

    LaunchedEffect(chat.size) {
        if (chat.isNotEmpty()) listState.animateScrollToItem(chat.lastIndex)
    }

    fun activeConfig(): AiProviderConfig? = savedConfig?.takeIf { it.isReady }

    fun sendMessage() {
        val prompt = input.trim()
        if (prompt.isBlank() || sending) return
        input = ""
        chat.add(AssistantChatItem(System.currentTimeMillis(), "user", prompt))
        sending = true
        scope.launch {
            val result = runCatching {
                if (isLocalStorageQuestion(prompt)) {
                    withContext(Dispatchers.IO) { buildLocalStorageAnswer() }
                } else {
                    val config = activeConfig()
                        ?: throw IllegalStateException("برای پاسخ هوشمند آنلاین، از دکمه تنظیمات اتصال AI را پیکربندی کن.")
                    val history = chat
                        .filter { it.role == "user" || it.role == "assistant" }
                        .takeLast(16)
                        .map { AiChatMessage(it.role, it.text) }
                    withContext(Dispatchers.IO) {
                        AiChatClient.complete(config, history, ST_ASSISTANT_SYSTEM_PROMPT)
                    }
                }
            }
            result.onSuccess { answer ->
                chat.add(AssistantChatItem(System.currentTimeMillis() + 1, "assistant", answer))
            }.onFailure { error ->
                chat.add(
                    AssistantChatItem(
                        System.currentTimeMillis() + 2,
                        "assistant",
                        error.message ?: "ارتباط با دستیار انجام نشد."
                    )
                )
            }
            sending = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("ST AI Assistant", fontWeight = FontWeight.Bold)
                        Text(
                            if (savedConfig?.isReady == true) "اتصال AI پیکربندی شده" else "حالت محلی • اتصال آنلاین تنظیم نشده",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "بازگشت")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        baseUrl = savedConfig?.baseUrl ?: "https://api.openai.com/v1"
                        model = savedConfig?.model.orEmpty()
                        apiKey = ""
                        settingsMessage = null
                        showSettings = true
                    }) {
                        Icon(Icons.Default.Settings, contentDescription = "تنظیمات هوش مصنوعی")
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
                    Text("دستیار فایل و هوش مصنوعی", fontWeight = FontWeight.Bold)
                    Text(
                        "درخواست‌هایی مثل «فایل‌های حجیم را پیدا کن» روی خود گوشی تحلیل می‌شوند. چت عمومی به سرویس آنلاین انتخابی تو وصل می‌شود.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(onClick = onOpenStorageAnalysis, modifier = Modifier.fillMaxWidth()) {
                        Text("بازکردن تحلیل کامل حافظه")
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
                                Text(message.text, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
                if (sending) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator()
                            Text("در حال دریافت پاسخ…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    enabled = !sending,
                    placeholder = { Text("از ST AI چیزی بپرس…") },
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                )
                IconButton(enabled = input.isNotBlank() && !sending, onClick = ::sendMessage) {
                    Icon(Icons.Default.Send, contentDescription = "ارسال پیام", tint = MaterialTheme.colorScheme.primary)
                }
            }
            Text(
                "حریم خصوصی: در حالت آنلاین، متن پیام‌ها برای سرویس انتخابی ارسال می‌شود. فایل‌ها و محتوای آن‌ها بدون اقدام و اجازه جداگانه ارسال نمی‌شوند.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (showSettings) {
        AlertDialog(
            onDismissRequest = { showSettings = false },
            title = { Text("اتصال سرویس هوش مصنوعی") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "هر سرویس سازگار با قالب Chat Completions می‌تواند متصل شود. کلید API با Android Keystore رمزنگاری و فقط روی همین دستگاه نگهداری می‌شود.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = baseUrl,
                        onValueChange = { baseUrl = it },
                        label = { Text("آدرس پایه HTTPS") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
                    )
                    OutlinedTextField(
                        value = model,
                        onValueChange = { model = it },
                        label = { Text("نام مدل") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        label = { Text(if (savedConfig?.isReady == true) "کلید جدید (خالی = حفظ کلید قبلی)" else "کلید API") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                    )
                    settingsMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    Button(onClick = {
                        val keyToSave = apiKey.ifBlank { savedConfig?.apiKey.orEmpty() }
                        val config = AiProviderConfig(baseUrl.trim(), model.trim(), keyToSave)
                        runCatching {
                            AiChatClient.validateEndpoint(config.baseUrl)
                            require(config.model.isNotBlank()) { "نام مدل را وارد کن." }
                            require(config.apiKey.isNotBlank()) { "کلید API را وارد کن." }
                            AssistantConfigStore.save(context, config)
                        }.onSuccess {
                            savedConfig = config
                            apiKey = ""
                            settingsMessage = null
                            showSettings = false
                        }.onFailure {
                            settingsMessage = it.message ?: "ذخیره تنظیمات انجام نشد."
                        }
                    }) { Text("ذخیره امن") }
                    Spacer(Modifier.height(4.dp))
                    TextButton(
                        enabled = !testingConnection && (savedConfig?.isReady == true || apiKey.isNotBlank()),
                        onClick = {
                            testingConnection = true
                            val testConfig = AiProviderConfig(
                                baseUrl.trim(),
                                model.trim(),
                                apiKey.ifBlank { savedConfig?.apiKey.orEmpty() }
                            )
                            scope.launch {
                                val result = runCatching {
                                    withContext(Dispatchers.IO) {
                                        AiChatClient.complete(
                                            testConfig,
                                            listOf(AiChatMessage("user", "فقط بنویس: اتصال برقرار است.")),
                                            ST_ASSISTANT_SYSTEM_PROMPT
                                        )
                                    }
                                }
                                settingsMessage = result.fold(
                                    onSuccess = { "اتصال موفق بود." },
                                    onFailure = { it.message ?: "اتصال ناموفق بود." }
                                )
                                testingConnection = false
                            }
                        }
                    ) {
                        Text(if (testingConnection) "در حال آزمایش…" else "آزمایش اتصال")
                    }
                    if (savedConfig?.isReady == true) {
                        TextButton(onClick = {
                            AssistantConfigStore.clear(context)
                            savedConfig = null
                            apiKey = ""
                            settingsMessage = "تنظیمات اتصال حذف شد."
                        }) { Text("حذف تنظیمات اتصال") }
                    }
                }
            },
            dismissButton = { TextButton(onClick = { showSettings = false }) { Text("بستن") } }
        )
    }
}

private const val ST_ASSISTANT_SYSTEM_PROMPT = """
You are ST AI, a precise and helpful Android file-management assistant.
Answer in the language used by the user. Be concise but explain important steps.
You can explain file operations and analyze local storage summaries when provided.
Never claim that you have changed, moved, deleted, uploaded, or opened a file unless the app confirms that operation.
Never ask the user to paste passwords, private keys, or sensitive file contents into chat.
Do not request or expose file contents unless the user explicitly chooses to share them.
For destructive operations, explain the impact and require explicit confirmation through the app UI.
"""

private fun isLocalStorageQuestion(text: String): Boolean {
    val value = text.lowercase()
    val terms = listOf("فایل حجیم", "فایل بزرگ", "فایل تکراری", "تحلیل حافظه", "فضای حافظه", "حافظه گوشی", "چه چیزی فضا", "چی فضا")
    return terms.any(value::contains)
}

private fun buildLocalStorageAnswer(): String {
    val root = Environment.getExternalStorageDirectory().canonicalFile
    val report = StorageAnalyzer.analyze(root, largestLimit = 8, maxFiles = 12_000, maxDepth = 14)
    return buildString {
        appendLine("گزارش محلی حافظه آماده شد.")
        appendLine("تعداد فایل‌های بررسی‌شده: ${report.scannedFiles}")
        appendLine("حجم مجموع فایل‌های بررسی‌شده: ${formatAssistantBytes(report.scannedBytes)}")
        appendLine("گروه فایل‌های تکراری: ${report.duplicateGroups.size}")
        appendLine()
        appendLine("بزرگ‌ترین فایل‌ها:")
        report.largestFiles.forEachIndexed { index, entry ->
            appendLine("${index + 1}. ${entry.file.name} — ${formatAssistantBytes(entry.sizeBytes)}")
        }
        if (report.wasTruncated) appendLine("\nتوجه: اسکن به محدودیت تعداد یا عمق رسید و کامل نبود.")
        if (report.unreadableEntries > 0) appendLine("موارد غیرقابل‌خواندن: ${report.unreadableEntries}")
        appendLine("\nاین اطلاعات فقط روی دستگاه تحلیل شد و به سرویس آنلاین فرستاده نشد.")
    }
}

private fun formatAssistantBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val units = listOf("KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var index = -1
    do {
        value /= 1024.0
        index++
    } while (value >= 1024.0 && index < units.lastIndex)
    return String.format(java.util.Locale.US, "%.1f %s", value, units[index.coerceAtMost(units.lastIndex)])
}

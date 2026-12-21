package com.hamedsate.stfilemanager

import android.content.Context
import android.os.StatFs
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.ThinkingConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.coroutines.coroutineContext

object OfflineModelInstaller {
    const val MODEL_SIZE_HINT_BYTES = 328L * 1024L * 1024L
    private const val MIN_MODEL_BYTES = 300L * 1024L * 1024L
    private const val MIN_FREE_BYTES = 500L * 1024L * 1024L
    private const val MODEL_FILE_NAME = "Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm"
    private const val MODEL_URL =
        "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/main/Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm?download=true"

    fun modelFile(context: Context): File =
        File(File(context.filesDir, "offline-models"), MODEL_FILE_NAME)

    fun isInstalled(context: Context): Boolean = isValidModelFile(modelFile(context))

    internal fun isValidModelFile(file: File): Boolean =
        file.isFile && file.length() >= MIN_MODEL_BYTES

    /**
     * Downloads the public model once. The downloaded model is kept in app-private storage,
     * so normal inference does not need an internet connection.
     */
    suspend fun download(
        context: Context,
        onProgress: suspend (downloadedBytes: Long, totalBytes: Long) -> Unit
    ) = withContext(Dispatchers.IO) {
        val target = modelFile(context)
        val directory = target.parentFile ?: error("مسیر ذخیره مدل در دسترس نیست.")
        if (!directory.exists() && !directory.mkdirs()) {
            error("پوشه ذخیره مدل ساخته نشد.")
        }

        val available = StatFs(context.filesDir.absolutePath).availableBytes
        if (available < MIN_FREE_BYTES) {
            error("برای دریافت مدل حداقل ۵۰۰ مگابایت فضای خالی لازم است.")
        }

        val partial = File(directory, "$MODEL_FILE_NAME.part")
        partial.delete()

        val connection = (URL(MODEL_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 60_000
            requestMethod = "GET"
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "ST-File-Manager-Offline-AI/1.5")
        }

        try {
            val status = connection.responseCode
            if (status !in 200..299) {
                error("دریافت مدل ناموفق بود (HTTP $status). اتصال اینترنت یا دسترسی به Hugging Face را بررسی کن.")
            }

            val totalBytes = connection.contentLengthLong
            if (totalBytes > 0 && totalBytes < MIN_MODEL_BYTES) {
                error("فایل دریافتی کوچک‌تر از اندازه مورد انتظار مدل است.")
            }

            var downloaded = 0L
            var lastProgressAt = 0L
            val jobContext = coroutineContext

            BufferedInputStream(connection.inputStream).use { input ->
                FileOutputStream(partial).buffered().use { output ->
                    val buffer = ByteArray(256 * 1024)
                    while (true) {
                        jobContext.ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        downloaded += count

                        val now = System.currentTimeMillis()
                        if (now - lastProgressAt >= 250L) {
                            lastProgressAt = now
                            withContext(Dispatchers.Main) {
                                onProgress(downloaded, totalBytes)
                            }
                        }
                    }
                    output.flush()
                }
            }

            if (downloaded < MIN_MODEL_BYTES) {
                error("دانلود ناقص است؛ فایل مدل کامل دریافت نشد.")
            }
            if (totalBytes > 0 && downloaded != totalBytes) {
                error("حجم فایل دریافتی با اندازه اعلام‌شده سرور مطابقت ندارد.")
            }

            if (target.exists() && !target.delete()) {
                error("نسخه قبلی مدل حذف نشد.")
            }
            if (!partial.renameTo(target)) {
                error("ذخیره نهایی مدل انجام نشد.")
            }
            withContext(Dispatchers.Main) {
                onProgress(downloaded, if (totalBytes > 0) totalBytes else downloaded)
            }
        } catch (error: Throwable) {
            partial.delete()
            throw error
        } finally {
            connection.disconnect()
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val units = listOf("KB", "MB", "GB")
        var value = bytes.toDouble()
        var index = 0
        while (value >= 1024.0 && index < units.lastIndex) {
            value /= 1024.0
            index++
        }
        return String.format(Locale.US, "%.1f %s", value, units[index])
    }
}

class OfflineAiSession(context: Context) {
    private val appContext = context.applicationContext
    private val mutex = Mutex()
    private var engine: Engine? = null
    private var conversation: Conversation? = null

    suspend fun initialize() = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (conversation != null) return@withContext
            val model = OfflineModelInstaller.modelFile(appContext)
            require(OfflineModelInstaller.isInstalled(appContext)) {
                "مدل هوش مصنوعی هنوز دریافت نشده است."
            }

            val newEngine = Engine(
                EngineConfig(
                    modelPath = model.absolutePath,
                    backend = Backend.CPU(threadCount = 2),
                    maxNumTokens = 2048,
                    cacheDir = appContext.cacheDir.absolutePath
                )
            )

            try {
                newEngine.initialize()
                val newConversation = newEngine.createConversation(
                    ConversationConfig(
                        systemInstruction = Contents.of(
                            """
                            تو دستیار هوش مصنوعی ST هستی. با کاربر به فارسی روان و صمیمی صحبت کن، مگر اینکه زبان دیگری بخواهد.
                            پاسخ‌ها را روشن، کاربردی و متناسب با یک مدل کوچک ارائه بده. اگر چیزی را نمی‌دانی، صادقانه بگو.
                            ادعا نکن که به اینترنت، فایل‌ها یا اطلاعات زنده دسترسی داری. هیچ عملیاتی روی فایل‌ها انجام نمی‌دهی.
                            جواب‌ها را معمولاً کوتاه و مفید نگه دار و از ساختن اطلاعات و منبع جعلی خودداری کن.
                            """.trimIndent()
                        ),
                        samplerConfig = SamplerConfig(topK = 20, topP = 0.9, temperature = 0.7),
                        maxOutputToken = 192,
                        thinkingConfig = ThinkingConfig(enableThinking = false, thinkingTokenBudget = 0)
                    )
                )
                engine = newEngine
                conversation = newConversation
            } catch (error: Throwable) {
                runCatching { newEngine.close() }
                throw error
            }
        }
    }

    suspend fun generate(
        prompt: String,
        onText: suspend (String) -> Unit
    ) = mutex.withLock {
        val activeConversation = conversation
            ?: error("مدل هنوز آماده نیست. ابتدا آن را راه‌اندازی کن.")

        activeConversation.sendMessageStream(
            prompt,
            maxOutputToken = 192,
            thinkingConfig = ThinkingConfig(enableThinking = false, thinkingTokenBudget = 0)
        ).collect { message ->
            val text = message.toString()
            if (text.isNotEmpty()) onText(text)
        }
    }

    suspend fun close() = mutex.withLock {
        withContext(Dispatchers.IO) {
            runCatching { conversation?.close() }
            conversation = null
            runCatching { engine?.close() }
            engine = null
        }
    }
}

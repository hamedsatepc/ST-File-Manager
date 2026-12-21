package com.hamedsate.stfilemanager

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

data class AiChatMessage(
    val role: String,
    val content: String
)

object AiChatClient {
    private const val CONNECT_TIMEOUT_MS = 20_000
    private const val READ_TIMEOUT_MS = 60_000
    private const val MAX_MESSAGES = 20
    private const val MAX_MESSAGE_CHARS = 12_000

    fun validateEndpoint(baseUrl: String): String {
        val trimmed = baseUrl.trim().trimEnd('/')
        require(trimmed.isNotBlank()) { "آدرس سرویس AI را وارد کن." }
        val uri = URI(trimmed)
        require(uri.scheme.equals("https", ignoreCase = true)) {
            "برای محافظت از کلید API فقط آدرس HTTPS پذیرفته می‌شود."
        }
        require(!uri.host.isNullOrBlank() && uri.userInfo == null && uri.fragment == null) {
            "آدرس سرویس معتبر نیست."
        }
        return when {
            trimmed.endsWith("/chat/completions", ignoreCase = true) -> trimmed
            trimmed.endsWith("/v1", ignoreCase = true) -> "$trimmed/chat/completions"
            else -> "$trimmed/v1/chat/completions"
        }
    }

    fun complete(
        config: AiProviderConfig,
        conversation: List<AiChatMessage>,
        systemPrompt: String
    ): String {
        require(config.isReady) { "ابتدا تنظیمات اتصال هوش مصنوعی را کامل کن." }
        val endpoint = validateEndpoint(config.baseUrl)
        val messages = JSONArray().put(
            JSONObject().put("role", "system").put("content", systemPrompt)
        )
        conversation.takeLast(MAX_MESSAGES).forEach { message ->
            val role = message.role.takeIf { it == "user" || it == "assistant" }
                ?: throw IllegalArgumentException("Invalid chat role")
            messages.put(
                JSONObject().put("role", role).put("content", message.content.take(MAX_MESSAGE_CHARS))
            )
        }

        val requestBody = JSONObject()
            .put("model", config.model.trim())
            .put("messages", messages)
            .put("temperature", 0.4)
            .put("stream", false)
            .toString()
            .toByteArray(Charsets.UTF_8)

        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            doOutput = true
            doInput = true
            instanceFollowRedirects = false
            setRequestProperty("Authorization", "Bearer ${config.apiKey}")
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
        }

        return try {
            connection.outputStream.use { it.write(requestBody) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val responseText = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                val detail = runCatching {
                    JSONObject(responseText).optJSONObject("error")?.optString("message")
                }.getOrNull().orEmpty().take(500)
                throw IllegalStateException(
                    if (detail.isBlank()) "سرویس AI پاسخ خطا داد (HTTP $status)." else "خطای سرویس AI: $detail"
                )
            }

            val response = JSONObject(responseText)
            val choices = response.optJSONArray("choices")
                ?: throw IllegalStateException("ساختار پاسخ سرویس AI قابل‌فهم نیست.")
            val content = choices.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content")
                ?.trim()
            content?.takeIf { it.isNotBlank() }
                ?: throw IllegalStateException("پاسخ خالی از سرویس AI دریافت شد.")
        } finally {
            connection.disconnect()
        }
    }
}
